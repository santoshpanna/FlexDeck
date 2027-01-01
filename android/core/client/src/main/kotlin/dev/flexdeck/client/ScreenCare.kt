package dev.flexdeck.client

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Looking after a screen that is never off: a slow pixel shift against
 * burn-in, and a dim window at night. Read from the profile's `screen`.
 */
data class ScreenCare(
    val shift: Boolean = false,
    val dim: Boolean = false,
    /** Minutes after midnight. */
    val dimFrom: Int = 0,
    val dimTo: Int = 0,
    /** Brightness while dimmed, 1–100. */
    val dimLevel: Int = 10,
    val saverAfter: Int = 0,
    val saverStyle: String = STYLE_CLOCK,
    val saverLevel: Int = 5,
    val saverWhenLost: Boolean = false,
) {
    /** Whether `minute` (after midnight) falls in the dim window; it may span midnight. */
    fun dimmedAt(minute: Int): Boolean {
        if (!dim || dimFrom == dimTo) return false
        return if (dimFrom < dimTo) minute in dimFrom until dimTo else minute >= dimFrom || minute < dimTo
    }

    fun toJson(): JsonObject = buildJsonObject {
        if (shift) put("shift", true)
        if (dim) put("dim", true)
        if (dimFrom != 0) put("dimFrom", dimFrom)
        if (dimTo != 0) put("dimTo", dimTo)
        if (dimLevel != 10) put("dimLevel", dimLevel)
        if (saverAfter != 0) put("saverAfter", saverAfter)
        if (saverStyle != STYLE_CLOCK) put("saverStyle", saverStyle)
        if (saverLevel != 5) put("saverLevel", saverLevel)
        if (saverWhenLost) put("saverWhenLost", true)
    }

    companion object {
        /** How long the deck stays in one place, in milliseconds. */
        const val SHIFT_MS = 120_000L

        const val STYLE_CLOCK = "clock"
        const val STYLE_MARK = "mark"
        const val STYLE_DRIFT = "drift"
        val STYLES = listOf(STYLE_CLOCK, STYLE_MARK, STYLE_DRIFT)
        val SAVER_AFTER_CHOICES = listOf(0, 1, 5, 15, 30)

        /** A square walk around the centre: never more than one step from it. */
        private val PATTERN = listOf(0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)

        /** Where the deck sits at `nowMs`, in steps of `step` pixels. */
        fun offset(nowMs: Long, step: Float): Pair<Float, Float> {
            val (x, y) = PATTERN[((nowMs / SHIFT_MS) % PATTERN.size).toInt()]
            return x * step to y * step
        }

        fun read(screen: JsonObject?): ScreenCare {
            fun text(key: String) = (screen?.get(key) as? JsonPrimitive)?.content
            fun number(key: String) = text(key)?.toIntOrNull() ?: 0
            return ScreenCare(
                shift = text("shift") == "true",
                dim = text("dim") == "true",
                dimFrom = number("dimFrom").coerceIn(0, 1439),
                dimTo = number("dimTo").coerceIn(0, 1439),
                dimLevel = number("dimLevel").takeIf { it > 0 }?.coerceIn(1, 100) ?: 10,
                saverAfter = number("saverAfter").coerceIn(0, 240),
                saverStyle = text("saverStyle")?.takeIf { it in STYLES } ?: STYLE_CLOCK,
                saverLevel = number("saverLevel").takeIf { it > 0 }?.coerceIn(1, 100) ?: 5,
                saverWhenLost = text("saverWhenLost") == "true",
            )
        }
    }
}
