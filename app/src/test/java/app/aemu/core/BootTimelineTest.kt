/* Added for AEmulator Plus, 2026-12-13. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BootTimelineTest {
    private var clock = 0L
    private val timeline = BootTimeline { clock }

    @Test fun stagesAreMeasuredFromBootStartAndBetweenStages() {
        clock = 500; timeline.mark("surfaceflinger")
        clock = 3_000; timeline.mark("zygote")
        clock = 9_000; timeline.mark("boot_completed")

        assertEquals(
            listOf(BootTimeline.Stage("surfaceflinger", 500), BootTimeline.Stage("zygote", 2_500), BootTimeline.Stage("boot_completed", 6_000)),
            timeline.gaps(0),
        )
        assertEquals("boot_completed 6.0 s, zygote 2.5 s, surfaceflinger 0.5 s", timeline.summary(0))
    }

    @Test fun preparationIsTheGapBeforeTheFirstProcess() {
        clock = 4_000; timeline.mark("surfaceflinger")
        assertEquals(listOf(BootTimeline.Stage("surfaceflinger", 3_000)), timeline.gaps(1_000))
    }

    @Test fun aRestartedProcessDoesNotMoveTheNumbers() {
        clock = 1_000; timeline.mark("zygote")
        clock = 5_000; timeline.mark("zygote") // watchdog restart during the same boot
        assertEquals(listOf(BootTimeline.Mark("zygote", 1_000)), timeline.marks())
    }

    @Test fun summaryShowsTheSlowestStagesAndIsCapped() {
        var at = 0L
        for (i in 1..7) {
            at += i * 1_000L // stages that take 1 s, 2 s, ... 7 s
            clock = at
            timeline.mark("stage$i")
        }
        val summary = timeline.summary(0, maxStages = 3)
        assertEquals("stage7 7.0 s, stage6 6.0 s, stage5 5.0 s", summary)
        assertEquals(3, summary.split(',').size)
    }

    @Test fun aNewBootStartsWithAnEmptyTimeline() {
        clock = 1_000; timeline.mark("zygote")
        timeline.clear()
        assertTrue(timeline.marks().isEmpty())
        assertEquals("", timeline.summary(0))
    }

    @Test fun emptyTimelineHasNothingToReport() {
        assertEquals("", timeline.summary(0))
        assertTrue(timeline.gaps(0).isEmpty())
    }

    @Test fun aClockThatWentBackwardsCannotProduceANegativeStage() {
        clock = 1_000; timeline.mark("zygote")
        // bootAt is newer than the mark (a restarted boot): the gap is clamped, never negative
        assertEquals(listOf(BootTimeline.Stage("zygote", 0)), timeline.gaps(5_000))
    }
}
