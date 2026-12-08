package app.aemu.core

import org.json.JSONArray
import org.json.JSONObject
import android.content.Context
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class VmAutomationAction {
    SHELL,
    INSTALL_APK,
    LAUNCH_APP,
    TAP,
    SWIPE,
    INPUT_TEXT,
    WAIT,
    ASSERT_CONTAINS,
    ASSERT_PACKAGE,
    DUMP_PERMISSIONS,
    RESET_APP_DATA,
    SCREENSHOT,
    COLLECT_LOGS
}

data class VmAutomationStep(
    val id: String,
    val action: VmAutomationAction,
    val value: String = "",
    val expected: String = "",
    val timeoutMs: Long = 30_000L
) {
    fun toJson() = JSONObject()
        .put("id", id)
        .put("action", action.name)
        .put("value", value)
        .put("expected", expected)
        .put("timeoutMs", timeoutMs)

    companion object {
        fun fromJson(o: JSONObject): VmAutomationStep {
            val action = runCatching { VmAutomationAction.valueOf(o.optString("action", "")) }
                .getOrElse { throw IllegalArgumentException("Unknown action: ${o.optString("action")}") }
            return VmAutomationStep(
                id = o.optString("id", ""),
                action = action,
                value = o.optString("value", ""),
                expected = o.optString("expected", ""),
                timeoutMs = o.optLong("timeoutMs", 30_000L)
            )
        }
    }
}

data class VmAutomationPlan(
    val name: String,
    val steps: List<VmAutomationStep>,
    val repeat: Int = 1
) {
    fun validate() {
        require(name.isNotBlank() && name.length <= 80) { "Plan name must contain 1–80 characters" }
        require(steps.isNotEmpty() && steps.size <= MAX_STEPS) { "Plan must contain 1–$MAX_STEPS steps" }
        require(repeat in 1..MAX_REPEATS) { "Repeat must be between 1 and $MAX_REPEATS" }
        val ids = HashSet<String>()
        steps.forEachIndexed { index, step ->
            require(step.id.matches(Regex("[A-Za-z0-9_-]{1,32}"))) { "Step ${index + 1}: invalid id" }
            require(ids.add(step.id)) { "Duplicate step id: ${step.id}" }
            require(step.value.length <= MAX_TEXT && step.expected.length <= MAX_TEXT) { "Step ${step.id}: input is too long" }
            require(step.timeoutMs in 1_000L..120_000L) { "Step ${step.id}: timeout must be 1–120 seconds" }
            when (step.action) {
                VmAutomationAction.INSTALL_APK -> require(guestPath(step.value) != null) { "Step ${step.id}: use an absolute guest APK path" }
                VmAutomationAction.LAUNCH_APP ->
                    require(componentName(step.value) != null) { "Step ${step.id}: use package/class component syntax" }
                VmAutomationAction.ASSERT_PACKAGE, VmAutomationAction.DUMP_PERMISSIONS, VmAutomationAction.RESET_APP_DATA ->
                    require(packageName(step.value) != null) { "Step ${step.id}: invalid package name" }
                VmAutomationAction.TAP -> require(point(step.value)?.size == 2) { "Step ${step.id}: tap needs x,y" }
                VmAutomationAction.SWIPE -> require(point(step.value)?.size == 5) { "Step ${step.id}: swipe needs x1,y1,x2,y2,durationMs" }
                VmAutomationAction.WAIT -> require(step.value.toLongOrNull() in 0L..60_000L) { "Step ${step.id}: wait must be 0–60000 ms" }
                VmAutomationAction.SHELL -> require(step.value.isNotBlank()) { "Step ${step.id}: command is empty" }
                VmAutomationAction.ASSERT_CONTAINS -> {
                    require(step.value.isNotBlank()) { "Step ${step.id}: command is empty" }
                    require(step.expected.isNotEmpty()) { "Step ${step.id}: expected text is empty" }
                }
                VmAutomationAction.INPUT_TEXT -> require(step.value.isNotEmpty()) { "Step ${step.id}: text is empty" }
                VmAutomationAction.SCREENSHOT, VmAutomationAction.COLLECT_LOGS -> Unit
            }
        }
    }

    fun toJson(): JSONObject = JSONObject()
        .put("version", 1)
        .put("name", name)
        .put("repeat", repeat)
        .put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })

    companion object {
        const val MAX_STEPS = 64
        const val MAX_REPEATS = 10
        const val MAX_TEXT = 4_096

        fun fromJson(o: JSONObject): VmAutomationPlan {
            require(o.optInt("version", 1) == 1) { "Unsupported test-plan version" }
            val a = o.optJSONArray("steps") ?: throw IllegalArgumentException("Plan has no steps array")
            require(a.length() <= MAX_STEPS) { "Plan has too many steps" }
            val plan = VmAutomationPlan(
                name = o.optString("name", "Untitled test"),
                steps = List(a.length()) { VmAutomationStep.fromJson(a.getJSONObject(it)) },
                repeat = o.optInt("repeat", 1)
            )
            plan.validate()
            return plan
        }

        fun sample(): VmAutomationPlan = VmAutomationPlan(
            name = "Android smoke test",
            steps = listOf(
                VmAutomationStep("build-props", VmAutomationAction.SHELL, "getprop ro.build.version.sdk"),
                VmAutomationStep("screenshot", VmAutomationAction.SCREENSHOT),
                VmAutomationStep("collect-logs", VmAutomationAction.COLLECT_LOGS)
            )
        )

        fun packageName(value: String): String? =
            value.takeIf { it.length <= 255 && it.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) }

        fun componentName(value: String): String? {
            val parts = value.split('/', limit = 2)
            if (parts.size != 2 || packageName(parts[0]) == null) return null
            val cls = parts[1]
            if (!cls.matches(Regex("\\.?[A-Za-z0-9_.$]+"))) return null
            return value
        }

        fun guestPath(value: String): String? {
            if (!value.startsWith("/") || value.length > 240 || value.any { it.isWhitespace() || it == '\u0000' }) return null
            val parts = value.split('/').filter { it.isNotEmpty() }
            if (parts.isEmpty() || parts.any { it == "." || it == ".." }) return null
            if (!value.matches(Regex("/[A-Za-z0-9_./-]+"))) return null
            return value
        }

        fun point(value: String): List<Int>? {
            val p = value.split(',').map { it.trim().toIntOrNull() ?: return null }
            if (p.any { it !in 0..100_000 }) return null
            return p
        }
    }
}

data class VmAutomationStepResult(
    val iteration: Int,
    val stepId: String,
    val action: String,
    val success: Boolean,
    val durationMs: Long,
    val output: String
) {
    fun toJson() = JSONObject()
        .put("iteration", iteration)
        .put("stepId", stepId)
        .put("action", action)
        .put("success", success)
        .put("durationMs", durationMs)
        .put("output", output)
}

data class VmAutomationResult(
    val planName: String,
    val startedAt: Long,
    val finishedAt: Long,
    val cancelled: Boolean,
    val steps: List<VmAutomationStepResult>,
    val report: File?
) {
    val passed get() = !cancelled && steps.isNotEmpty() && steps.all { it.success }
    fun summary(): String {
        val ok = steps.count { it.success }
        val failed = steps.size - ok
        return "$planName: $ok passed, $failed failed${if (cancelled) ", cancelled" else ""}"
    }
}

sealed interface VmAutomationEvent {
    data class PlanStarted(val name: String, val totalSteps: Int) : VmAutomationEvent
    data class StepStarted(val iteration: Int, val step: VmAutomationStep) : VmAutomationEvent
    data class StepFinished(val result: VmAutomationStepResult) : VmAutomationEvent
    data class PlanFinished(val result: VmAutomationResult) : VmAutomationEvent
}

/**
 * Executes reproducible checks inside one guest. Shell commands run as the same privileged guest shell
 * exposed by ADB; APKs must already be pushed to a guest path with adb push.
 */
class VmAutomationRunner(
    private val vm: GuestVm,
    private val outputDirectory: File,
    private val onEvent: (VmAutomationEvent) -> Unit = {}
) {
    private val cancelled = AtomicBoolean(false)
    private val running = AtomicBoolean(false)
    private val marker = "__AEMU_TEST_RC_${UUID.randomUUID().toString().replace("-", "")}__"

    private fun emit(event: VmAutomationEvent) { runCatching { onEvent(event) } }

    fun cancel() { cancelled.set(true) }
    val isRunning get() = running.get()

    fun run(plan: VmAutomationPlan): VmAutomationResult {
        plan.validate()
        check(running.compareAndSet(false, true)) { "A test plan is already running" }
        cancelled.set(false)
        val started = System.currentTimeMillis()
        val results = ArrayList<VmAutomationStepResult>()
        emit(VmAutomationEvent.PlanStarted(plan.name, plan.steps.size * plan.repeat))
        try {
            for (iteration in 1..plan.repeat) {
                for (step in plan.steps) {
                    if (cancelled.get()) break
                    emit(VmAutomationEvent.StepStarted(iteration, step))
                    val stepStart = System.currentTimeMillis()
                    val execution = runCatching { execute(step) }
                    val result = VmAutomationStepResult(
                        iteration = iteration,
                        stepId = step.id,
                        action = step.action.name,
                        success = execution.getOrNull()?.first ?: false,
                        durationMs = System.currentTimeMillis() - stepStart,
                        output = (execution.getOrNull()?.second ?: (execution.exceptionOrNull()?.message ?: "Step failed")).take(64 * 1024)
                    )
                    results += result
                    emit(VmAutomationEvent.StepFinished(result))
                    if (!result.success) break
                }
                if (cancelled.get() || results.lastOrNull()?.success == false) break
            }
        } finally {
            running.set(false)
        }
        val finished = System.currentTimeMillis()
        val report = writeReport(plan, started, finished, results, cancelled.get())
        return VmAutomationResult(plan.name, started, finished, cancelled.get(), results, report).also {
            emit(VmAutomationEvent.PlanFinished(it))
        }
    }

    private fun execute(step: VmAutomationStep): Pair<Boolean, String> {
        if (cancelled.get()) return false to "Cancelled"
        return when (step.action) {
            VmAutomationAction.WAIT -> {
                val duration = step.value.toLong()
                var elapsed = 0L
                while (elapsed < duration && !cancelled.get()) {
                    val n = minOf(100L, duration - elapsed)
                    Thread.sleep(n)
                    elapsed += n
                }
                (!cancelled.get()) to if (cancelled.get()) "Cancelled" else "Waited ${duration}ms"
            }
            VmAutomationAction.SHELL -> shell(step.value, step.timeoutMs)
            VmAutomationAction.ASSERT_CONTAINS -> {
                val (ok, out) = shell(step.value, step.timeoutMs)
                (ok && out.contains(step.expected)) to out
            }
            VmAutomationAction.ASSERT_PACKAGE -> {
                val (ok, out) = shell("pm path ${quote(step.value)}", step.timeoutMs)
                (ok && out.lineSequence().any { it.trim().startsWith("package:") }) to out
            }
            VmAutomationAction.DUMP_PERMISSIONS ->
                shell("dumpsys package ${quote(step.value)}", step.timeoutMs).let { (ok, out) ->
                    val permissionLines = out.lineSequence().filter { line ->
                        val lower = line.lowercase()
                        "permission" in lower || "granted=" in lower || "flags=[" in lower
                    }.joinToString("\\n")
                    ok to (permissionLines.ifBlank { out })
                }
            VmAutomationAction.RESET_APP_DATA ->
                shell("pm clear ${quote(step.value)}", step.timeoutMs).let { result ->
                    (result.first && result.second.contains("Success")) to result.second
                }
            VmAutomationAction.INSTALL_APK ->
                shell("pm install -r ${quote(VmAutomationPlan.guestPath(step.value)!!)}", step.timeoutMs)
            VmAutomationAction.LAUNCH_APP ->
                shell("am start -W -n ${quote(step.value)}", step.timeoutMs).let { result ->
                    (result.first && !result.second.contains("Error:")) to result.second
                }
            VmAutomationAction.TAP -> {
                val p = VmAutomationPlan.point(step.value)!!
                shell("input tap ${p[0]} ${p[1]}", step.timeoutMs)
            }
            VmAutomationAction.SWIPE -> {
                val p = VmAutomationPlan.point(step.value)!!
                shell("input swipe ${p[0]} ${p[1]} ${p[2]} ${p[3]} ${p[4]}", step.timeoutMs)
            }
            VmAutomationAction.INPUT_TEXT -> {
                val text = step.value.map { ch -> when {
                    ch == ' ' -> "%s"
                    ch.code in 33..126 && ch !in setOf('\\', '\"', '\'', '&', '|', ';', '$', '<', '>', '(', ')') -> ch.toString()
                    else -> return false to "Only printable basic ASCII text is supported"
                } }.joinToString("")
                shell("input text ${quote(text)}", step.timeoutMs)
            }
            VmAutomationAction.SCREENSHOT -> {
                val path = "/sdcard/aemu-test-${marker.removePrefix("__AEMU_TEST_RC_").removeSuffix("__")}.png"
                shell("mkdir -p /sdcard/AEmulatorTests && screencap -p /sdcard/AEmulatorTests/${File(path).name} && test -s /sdcard/AEmulatorTests/${File(path).name}", step.timeoutMs)
                    .let { it.first to (it.second + "\nScreenshot: /sdcard/AEmulatorTests/${File(path).name}") }
            }
            VmAutomationAction.COLLECT_LOGS -> {
                val name = "aemu-test-${marker.removePrefix("__AEMU_TEST_RC_").removeSuffix("__")}.logcat.txt"
                shell("mkdir -p /sdcard/AEmulatorTests && logcat -d -v threadtime -t 3000 > /sdcard/AEmulatorTests/$name && test -s /sdcard/AEmulatorTests/$name", step.timeoutMs)
                    .let { it.first to (it.second + "\nLogcat: /sdcard/AEmulatorTests/$name") }
            }
        }
    }

    private fun shell(command: String, timeoutMs: Long): Pair<Boolean, String> {
        if (cancelled.get()) return false to "Cancelled"
        val wrapped = "$command\n__aemu_test_rc=\$?; printf '\\n$marker%d\\n' \"\$__aemu_test_rc\""
        val raw = vm.guestShell(wrapped, timeoutMs)
        val match = Regex("(?m)^" + Regex.escape(marker) + "(\\d+)\\s*$").find(raw)
        if (match == null) return false to raw
        val out = raw.removeRange(match.range).trim()
        val code = match.groupValues[1].toIntOrNull() ?: -1
        return (code == 0) to out
    }

    private fun quote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private fun writeReport(
        plan: VmAutomationPlan,
        started: Long,
        finished: Long,
        results: List<VmAutomationStepResult>,
        isCancelled: Boolean
    ): File? = runCatching {
        outputDirectory.mkdirs()
        val report = File(outputDirectory, "test-run-${started}.json")
        val json = JSONObject()
            .put("version", 1)
            .put("imageId", vm.img.id)
            .put("androidApi", vm.img.api)
            .put("engine", vm.engine.id)
            .put("plan", plan.toJson())
            .put("startedAt", started)
            .put("finishedAt", finished)
            .put("cancelled", isCancelled)
            .put("passed", !isCancelled && results.isNotEmpty() && results.all { it.success })
            .put("steps", JSONArray().apply { results.forEach { put(it.toJson()) } })
        val tmp = File(outputDirectory, report.name + ".tmp")
        tmp.writeText(json.toString(2))
        check(tmp.renameTo(report) || run { report.delete(); tmp.renameTo(report) })
        report
    }.getOrNull()
}


/** Saves a reusable test plan privately with the VM it targets. */
object VmAutomationPlanStore {
    private fun file(ctx: Context, imageId: String): File {
        require(imageId.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "Invalid VM image id" }
        return File(ctx.filesDir, "vm-tests/$imageId/plan.json")
    }

    fun load(ctx: Context, imageId: String): VmAutomationPlan? =
        runCatching { VmAutomationPlan.fromJson(JSONObject(file(ctx, imageId).readText())) }.getOrNull()

    fun save(ctx: Context, imageId: String, plan: VmAutomationPlan) {
        plan.validate()
        val target = file(ctx, imageId)
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(plan.toJson().toString(2))
        check(tmp.renameTo(target) || run { target.delete(); tmp.renameTo(target) }) {
            "Cannot save automation plan"
        }
    }
}
