/* Added for AEmulator Plus, 2026-12-14. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseRegistryTest {
    @Test fun onlyMarkerFilesCount() {
        assertEquals(
            setOf("abc123", "def456"),
            PauseRegistry.parsePausedIds(listOf("abc123.paused", "def456.paused", "other.txt", ".paused", "nopaused", "dir")),
        )
        assertTrue(PauseRegistry.parsePausedIds(emptyList()).isEmpty())
    }

    @Test fun markAndClearRoundTripOnDisk() {
        val dir = Files.createTempDirectory("pause-registry").toFile()
        val registry = PauseRegistry(dir)
        assertTrue(PauseRegistry.pausedIds(dir).isEmpty()) // nothing yet
        registry.mark("abc123")
        assertEquals(setOf("abc123"), PauseRegistry.pausedIds(dir))
        assertTrue(File(dir, "abc123.paused").isFile)
        registry.clear("abc123")
        assertTrue(PauseRegistry.pausedIds(dir).isEmpty())
        // clearing a machine that was never marked is harmless (boot/stop call it unconditionally)
        registry.clear("never-marked")
        dir.deleteRecursively()
    }

    @Test fun aMissingDirectoryMeansNothingIsPaused() {
        assertTrue(PauseRegistry.pausedIds(File("/nonexistent/aemu-pause")).isEmpty())
    }
}
