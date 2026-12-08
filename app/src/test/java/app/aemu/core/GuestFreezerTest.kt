package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

/** The /proc side of [GuestFreezer] (pure parsing) and the freeze/thaw policy itself, with a fake signal. */
class GuestFreezerTest {

    private fun procTree(vararg rows: Triple<Int, Int, String>): java.io.File {
        val root = Files.createTempDirectory("guest-freezer-proc").toFile()
        for ((pid, ppid, name) in rows) {
            val dir = java.io.File(root, pid.toString())
            dir.mkdirs()
            // the real layout: "pid (comm) state ppid ..."; comm may itself contain spaces and parentheses
            java.io.File(dir, "stat").writeText("$pid ($name) S $ppid 1 1 0 -1 4194560")
        }
        return root
    }

    @Test fun readsParentOfEveryProcess() {
        val proc = procTree(
            Triple(100, 1, "init"),
            Triple(200, 100, "qemu-arm"),
            Triple(300, 200, "system_server"),
        )
        assertEquals(mapOf(100 to 1, 200 to 100, 300 to 200), procParents(proc))
    }

    @Test fun executableNameWithSpacesAndParenthesesIsSkippedOver() {
        val proc = procTree(Triple(42, 7, "a) b (c"))
        assertEquals(mapOf(42 to 7), procParents(proc))
    }

    @Test fun vanishedProcessesAreIgnored() {
        val proc = procTree(Triple(11, 1, "init"))
        // a directory without a readable stat, as left behind while a process exits
        java.io.File(proc, "12").mkdirs()
        assertEquals(mapOf(11 to 1), procParents(proc))
    }

    @Test fun descendantsAreParentsFirstAndRootsExcluded() {
        val proc = procTree(
            Triple(100, 1, "vm"),
            Triple(200, 100, "qemu-arm"),
            Triple(300, 100, "qemu-arm"),
            Triple(400, 200, "app"),
            Triple(500, 300, "app"),
            Triple(900, 1, "other machine"),
        )
        assertEquals(listOf(200, 300, 400, 500), descendantsOf(listOf(100), procParents(proc)).toList())
    }

    @Test fun severalRootsAreWalkedOnceEach() {
        val proc = procTree(
            Triple(100, 1, "vm"),
            Triple(200, 100, "guest-init"),
            Triple(300, 1, "reparented"),
            Triple(400, 300, "child"),
        )
        assertEquals(listOf(200, 400), descendantsOf(listOf(100, 300), procParents(proc)).toList())
    }

    /** The policy: stop the whole tree except this process, once; resume everything on thaw, children first. */
    @Test fun freezeStopsEveryProcessOnceAndThawResumesThem() {
        val tree = listOf(200, 300, 400)
        val signals = ArrayList<Pair<Int, Int>>()
        val freezer = GuestFreezer(
            pids = { tree },
            log = {},
            signal = { pid, sig -> signals += pid to sig; true },
            self = { 100 },
            stopSignal = 19,
            continueSignal = 18,
        )
        assertEquals(3, freezer.freeze())
        assertTrue(freezer.active)
        assertEquals(3, freezer.count)
        assertEquals(listOf(200 to 19, 300 to 19, 400 to 19), signals) // 19 = SIGSTOP

        assertEquals(0, freezer.freeze()) // already stopped: a second event must not re-scan
        assertEquals(3, signals.size)

        assertEquals(3, freezer.thaw())
        assertFalse(freezer.active)
        assertEquals(listOf(400 to 18, 300 to 18, 200 to 18), signals.drop(3)) // 18 = SIGCONT
    }

    @Test fun nothingIsStoppedWhenTheMachineHasNoProcesses() {
        val freezer = GuestFreezer(pids = { emptyList() }, log = {}, signal = { _, _ -> true }, self = { 100 })
        assertEquals(0, freezer.freeze())
        assertFalse(freezer.active)
        assertEquals(0, freezer.thaw()) // safe when nothing was frozen
    }

    @Test fun thisProcessAndPidOneAreNeverSignalled() {
        val signals = ArrayList<Int>()
        val freezer = GuestFreezer(
            pids = { listOf(1, 100, 200) },
            log = {},
            signal = { pid, _ -> signals += pid; true },
            self = { 100 },
        )
        freezer.freeze()
        assertEquals(listOf(200), signals)
    }

    @Test fun aProcessThatDiedBeforeItCouldBeStoppedIsNotCounted() {
        val signals = ArrayList<Pair<Int, Int>>()
        val freezer = GuestFreezer(
            pids = { listOf(200, 300) },
            log = {},
            signal = { pid, sig -> signals += pid to sig; pid != 300 }, // 300 already gone
            self = { 100 },
            stopSignal = 19,
            continueSignal = 18,
        )
        assertEquals(1, freezer.freeze())
        assertEquals(1, freezer.count)
        // the second pass asks again: 300 still fails, 200 is not signalled twice
        assertEquals(listOf(200 to 19, 300 to 19, 300 to 19), signals)
        freezer.thaw()
        assertEquals(listOf(200 to 19, 300 to 19, 300 to 19, 200 to 18), signals)
    }

    @Test fun settingsRoundTripAndOldImagesKeepTheDefault() {
        val off = VmSettings(pauseWhenHidden = false)
        assertEquals(false, VmSettings.fromJson(off.toJson()).pauseWhenHidden)
        assertEquals(true, VmSettings.fromJson(VmSettings().toJson()).pauseWhenHidden)
        // a file written before the setting existed: machines pause while hidden after the update
        val old = VmSettings().toJson().apply { remove("pauseWhenHidden") }
        assertEquals(true, VmSettings.fromJson(old).pauseWhenHidden)
    }
}
