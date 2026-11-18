package com.pixelquota.widget

data class Window(val remaining: Int? = null, val resetSeconds: Long? = null) {
    fun percent() = remaining?.let { "$it%" } ?: "--"

    fun countdown(nowSeconds: Long): String {
        val seconds = (resetSeconds ?: return "--") - nowSeconds
        return when {
            seconds <= 0 -> "--"
            seconds >= 86_400 -> "${seconds / 86_400}d"
            seconds >= 3600 -> "${seconds / 3600}h"
            else -> "${(seconds / 60).coerceAtLeast(1)}m"
        }
    }
}

data class Snapshot(
    val weekly: Window = Window(),
    val fiveHours: Window = Window(),
    val sampledAt: Long? = null
)

enum class Indicator { NONE, DEMO, STALE, UNAVAILABLE }

data class WidgetFace(
    val week: String, val five: String,
    val weekRemaining: Int?, val fiveRemaining: Int?,
    val weekReset: String, val fiveReset: String,
    val indicator: Indicator
)

fun Snapshot.face(now: Long, demo: Boolean): WidgetFace {
    val indicator = when {
        demo -> Indicator.DEMO
        sampledAt == null -> Indicator.UNAVAILABLE
        now - sampledAt >= 45 * 60 ||
            listOf(weekly, fiveHours).any { it.resetSeconds?.let { reset -> reset <= now } == true } -> Indicator.STALE
        else -> Indicator.NONE
    }
    return WidgetFace(weekly.percent(), fiveHours.percent(), weekly.remaining, fiveHours.remaining,
        weekly.countdown(now), fiveHours.countdown(now), indicator)
}
