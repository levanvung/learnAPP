package com.lockvocab.enzh.ui

import kotlin.math.abs

internal enum class Swipe { PREVIOUS, NEXT, UNLOCK, NOTIFICATIONS, NONE }

// Deltas are in dp. Decide scroll ownership at DOWN, not after a scroll reaches its end.
internal fun classifySwipe(dx: Float, dy: Float, up: Boolean, down: Boolean, horizontal: Boolean): Swipe {
    val x = abs(dx)
    val y = abs(dy)
    return when {
        horizontal && x >= 54f && x > y * 1.5f -> if (dx < 0) Swipe.NEXT else Swipe.PREVIOUS
        up && dy <= -55f && y > x * 1.5f -> Swipe.UNLOCK
        down && dy >= 60f && y > x * 1.5f -> Swipe.NOTIFICATIONS
        else -> Swipe.NONE
    }
}
