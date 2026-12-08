package app.aemu.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.json.JSONObject

class VmAutomationPlanTest {
    @Test fun roundTripsPlanAndStepDefinitions() {
        val original = VmAutomationPlan(
            name = "Compatibility smoke",
            repeat = 2,
            steps = listOf(
                VmAutomationStep("version", VmAutomationAction.SHELL, "getprop ro.build.version.sdk"),
                VmAutomationStep("launch", VmAutomationAction.LAUNCH_APP, "com.android.settings/.Settings"),
                VmAutomationStep("tap", VmAutomationAction.TAP, "100,200"),
                VmAutomationStep("assert", VmAutomationAction.ASSERT_CONTAINS, "getprop ro.product.model", "Pixel")
            )
        )
        val restored = VmAutomationPlan.fromJson(JSONObject(original.toJson().toString()))
        assertEquals(original, restored)
        assertEquals(4, restored.steps.size)
    }

    @Test fun validatesPackageComponentsAndGuestPaths() {
        assertNotNull(VmAutomationPlan.packageName("com.example.app"))
        assertNull(VmAutomationPlan.packageName("com..example"))
        assertNotNull(VmAutomationPlan.componentName("com.example.app/.MainActivity"))
        assertNotNull(VmAutomationPlan.componentName("com.example.app/com.example.app.MainActivity"))
        assertNull(VmAutomationPlan.componentName("com.example.app"))
        assertNull(VmAutomationPlan.componentName("com.example.app/../../shell"))
        assertNotNull(VmAutomationPlan.guestPath("/data/local/tmp/test.apk"))
        assertNull(VmAutomationPlan.guestPath("../../data/local/tmp/test.apk"))
        assertNull(VmAutomationPlan.guestPath("/data/local/tmp/../system/build.prop"))
    }

    @Test fun rejectsDuplicateIdsInvalidCoordinatesAndUnsafePlanSizes() {
        val duplicate = VmAutomationPlan("duplicate", listOf(
            VmAutomationStep("same", VmAutomationAction.SHELL, "getprop"),
            VmAutomationStep("same", VmAutomationAction.SHELL, "id")
        ))
        assertFails { duplicate.validate() }

        val badTap = VmAutomationPlan("tap", listOf(VmAutomationStep("tap", VmAutomationAction.TAP, "1,2,3")))
        assertFails { badTap.validate() }

        val badRepeat = VmAutomationPlan("repeat", listOf(VmAutomationStep("wait", VmAutomationAction.WAIT, "1")), repeat = 11)
        assertFails { badRepeat.validate() }

        val missingExpected = VmAutomationPlan("assert", listOf(
            VmAutomationStep("assert", VmAutomationAction.ASSERT_CONTAINS, "getprop", "")
        ))
        assertFails { missingExpected.validate() }
    }

    @Test fun validatesPermissionInspectionAgainstAnExplicitPackage() {
        VmAutomationPlan("permission audit", listOf(
            VmAutomationStep("permissions", VmAutomationAction.DUMP_PERMISSIONS, "com.example.app")
        )).validate()
        assertFails {
            VmAutomationPlan("bad permission audit", listOf(
                VmAutomationStep("permissions", VmAutomationAction.DUMP_PERMISSIONS, "com.example;id")
            )).validate()
        }
    }

    @Test fun acceptsBoundedWaitAndTextInput() {
        VmAutomationPlan("simple", listOf(
            VmAutomationStep("wait", VmAutomationAction.WAIT, "0"),
            VmAutomationStep("text", VmAutomationAction.INPUT_TEXT, "hello world")
        )).validate()
        assertTrue(VmAutomationPlan.point("1,2")?.size == 2)
        assertNull(VmAutomationPlan.point("1,not-a-number"))
    }

    private fun assertFails(block: () -> Unit) {
        try { block(); fail("Expected IllegalArgumentException") }
        catch (_: IllegalArgumentException) { }
    }
}
