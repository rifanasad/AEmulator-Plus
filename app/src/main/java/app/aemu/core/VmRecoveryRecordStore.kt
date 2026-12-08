package app.aemu.core

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Durable intent for one VM process slot. The record is not a machine snapshot: it only
 * lets a sticky foreground Keeper reconstruct the VM after Android recreates its process.
 */
internal object VmRecoveryRecordStore {
    private fun directory(ctx: Context) = File(ctx.filesDir, "slots").apply { mkdirs() }
    private fun file(ctx: Context, slot: Int) = File(directory(ctx), "slot$slot.runtime.json")

    @Synchronized
    fun saveRequest(ctx: Context, slot: Int, imageId: String, title: String, recovery: Boolean, lowPower: Boolean) {
        require(slot in 0 until VmSlots.COUNT)
        require(imageId.matches(Regex("[A-Za-z0-9_-]{1,64}")))
        val old = read(ctx, slot)
        val state = if (old?.imageId == imageId) old.copy(
            title = title,
            recovery = recovery,
            lowPower = lowPower
        ) else VmRecoveryState(imageId, title, recovery, lowPower)
        write(ctx, slot, state)
    }

    @Synchronized
    fun read(ctx: Context, slot: Int): VmRecoveryState? {
        if (slot !in 0 until VmSlots.COUNT) return null
        val f = file(ctx, slot)
        if (!f.isFile || f.length() > 16 * 1024) return null
        return runCatching {
            val o = JSONObject(f.readText())
            val id = o.optString("imageId", "")
            if (!id.matches(Regex("[A-Za-z0-9_-]{1,64}"))) return@runCatching null
            VmRecoveryState(
                imageId = id,
                title = o.optString("title", "Android").take(160),
                recovery = o.optBoolean("recovery", false),
                lowPower = o.optBoolean("lowPower", false),
                attempts = o.optInt("attempts", 0).coerceIn(0, VmRecoveryPolicy.MAX_ATTEMPTS),
                windowStartedAt = o.optLong("windowStartedAt", 0L).coerceAtLeast(0L),
                lastAttemptAt = o.optLong("lastAttemptAt", 0L).coerceAtLeast(0L)
            )
        }.getOrNull()
    }

    @Synchronized
    fun beginRecovery(ctx: Context, slot: Int, now: Long = System.currentTimeMillis()): VmRecoveryState? {
        val current = read(ctx, slot) ?: return null
        val next = VmRecoveryPolicy.nextAttempt(current, now) ?: return null
        write(ctx, slot, next)
        return next
    }

    @Synchronized
    fun markStable(ctx: Context, slot: Int, imageId: String, now: Long = System.currentTimeMillis()) {
        val current = read(ctx, slot) ?: return
        if (current.imageId == imageId) write(ctx, slot, VmRecoveryPolicy.stable(current, now))
    }

    @Synchronized
    fun clear(ctx: Context, slot: Int, imageId: String? = null) {
        if (slot !in 0 until VmSlots.COUNT) return
        val f = file(ctx, slot)
        val current = read(ctx, slot) ?: return
        if (imageId == null || current.imageId == imageId) runCatching { f.delete() }
    }

    private fun write(ctx: Context, slot: Int, state: VmRecoveryState) {
        val f = file(ctx, slot)
        val tmp = File(f.parentFile, f.name + ".tmp")
        val o = JSONObject()
            .put("imageId", state.imageId)
            .put("title", state.title)
            .put("recovery", state.recovery)
            .put("lowPower", state.lowPower)
            .put("attempts", state.attempts.coerceIn(0, VmRecoveryPolicy.MAX_ATTEMPTS))
            .put("windowStartedAt", state.windowStartedAt.coerceAtLeast(0L))
            .put("lastAttemptAt", state.lastAttemptAt.coerceAtLeast(0L))
        tmp.writeText(o.toString())
        check(tmp.renameTo(f) || run {
            f.delete()
            tmp.renameTo(f)
        }) { "Cannot write VM recovery record" }
    }
}
