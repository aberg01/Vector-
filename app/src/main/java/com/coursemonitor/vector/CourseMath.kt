package com.coursemonitor.vector

/** Navigation helpers: bearings in degrees, 0 = north, clockwise. */
object CourseMath {

    fun shortestSignedAngleDegrees(current: Float, target: Float): Float {
        var delta = target - current
        while (delta > 180f) delta -= 360f
        while (delta < -180f) delta += 360f
        return delta
    }

    fun normalizeDegrees(angle: Float): Float {
        var a = angle % 360f
        if (a < 0f) a += 360f
        return a
    }
}
