package com.coursemonitor.vector

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat

/**
 * Distinct vibration patterns so course corrections are distinguishable by touch alone.
 */
class HapticController(context: Context) {

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = ContextCompat.getSystemService(context, VibratorManager::class.java)
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ContextCompat.getSystemService(context, Vibrator::class.java)
        }

    private fun canVibrate(): Boolean = vibrator?.hasVibrator() == true

    private fun vibrate(timings: LongArray, repeat: Int = -1) {
        if (!canVibrate()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(timings, repeat)
            vibrator?.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(timings, repeat)
        }
    }

    /** Soft confirmation: you are within the course corridor. */
    fun onCourseHeartbeat() {
        vibrate(longArrayOf(0L, 35L))
    }

    /** Target bearing is to the right — double bump. */
    fun courseBiasRight() {
        vibrate(longArrayOf(0L, 45L, 70L, 55L))
    }

    /** Target bearing is to the left — one longer pulse. */
    fun courseBiasLeft() {
        vibrate(longArrayOf(0L, 140L))
    }

    /** Height or speed off target — triple tick (different from course). */
    fun auxiliaryWarning() {
        vibrate(longArrayOf(0L, 30L, 40L, 30L, 40L, 30L))
    }

    fun cancel() {
        vibrator?.cancel()
    }
}
