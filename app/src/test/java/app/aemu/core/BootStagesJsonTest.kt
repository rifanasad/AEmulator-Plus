/* Added for AEmulator Plus, 2026-12-14. GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BootStagesJsonTest {
    private fun image(stages: String) = GuestImage(
        id = "t", name = "t", release = "4.4", api = 19, brand = "", model = "", skin = "", engine = Engine.KK,
        bootclasspath = "", exports = emptyMap(), dirs = emptyList(), services = emptyList(), sdcardPath = "",
        settings = VmSettings(), createdAt = 0, bootStages = stages,
    )

    @Test fun theStageBreakdownSurvivesTheImageJson() {
        val stages = "boot_completed 18.2 s, zygote 9.4 s, surfaceflinger 3.0 s"
        assertEquals(stages, GuestImage.fromJson(image(stages).toJson()).bootStages)
    }

    @Test fun anImageSavedBeforeThisFieldHasNoStages() {
        val old = image("zygote 9.4 s").toJson().apply { remove("bootStages") }
        assertEquals("", GuestImage.fromJson(old).bootStages)
        assertEquals("", GuestImage.fromJson(image("").toJson()).bootStages)
    }
}
