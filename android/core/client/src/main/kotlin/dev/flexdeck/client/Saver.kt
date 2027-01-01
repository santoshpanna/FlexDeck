package dev.flexdeck.client

enum class SaverMode { OFF, IDLE, LOST }

object Saver {
    const val LOST_RETRY_CEILING_MS = 10_000L

    fun mode(connected: Boolean, charging: Boolean, idleMillis: Long, care: ScreenCare): SaverMode = when {
        !connected -> if (charging && care.saverWhenLost) SaverMode.LOST else SaverMode.OFF
        care.saverAfter > 0 && idleMillis >= care.saverAfter * 60_000L -> SaverMode.IDLE
        else -> SaverMode.OFF
    }

    fun idleDueIn(idleMillis: Long, care: ScreenCare): Long? =
        if (care.saverAfter > 0) (care.saverAfter * 60_000L - idleMillis).coerceAtLeast(0) else null

    fun keepScreenOn(connected: Boolean, charging: Boolean, care: ScreenCare): Boolean =
        connected || (charging && care.saverWhenLost)
}
