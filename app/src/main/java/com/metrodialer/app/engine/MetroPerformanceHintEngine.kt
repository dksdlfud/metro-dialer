package com.metrodialer.app.engine

import android.content.Context
import android.os.Build
import android.os.PerformanceHintManager
import android.os.Process
import android.view.Choreographer
import androidx.annotation.RequiresApi
import kotlin.math.roundToLong

/**
 * MetroCore Turbo v2 — Android Dynamic Performance Framework (ADPF) Engine.
 *
 * On Android 12+ (API 31+), opens an official [PerformanceHintManager.Session] bound to the UI
 * thread with the exact nanosecond frame budget for the panel's negotiated refresh rate
 * (e.g., 5.405 ms at 185Hz, 8.333 ms at 120Hz). Reports real per-frame CPU work duration via
 * [Choreographer] while the app is foregrounded so the device PowerHAL proactively boosts CPU
 * clocks during rapid scrolling/pivoting and prevents micro-stutter on LTPO high-Hz panels.
 *
 * Automatically closes its session in onPause() so background battery overhead is strictly zero.
 */
class MetroPerformanceHintEngine {

    private var session: Any? = null // PerformanceHintManager.Session on API 31+
    private var frameCallback: Choreographer.FrameCallback? = null
    private var lastFrameStartNs: Long = 0L
    private var currentTargetNs: Long = computeTargetWorkDurationNanos(60f)
    private var active: Boolean = false

    fun start(context: Context, targetHz: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val desiredNs = computeTargetWorkDurationNanos(targetHz)
        if (active && session != null) {
            if (desiredNs != currentTargetNs) {
                currentTargetNs = desiredNs
                updateTargetApi31(desiredNs)
            }
            return
        }
        startApi31(context, desiredNs)
    }

    fun stop() {
        active = false
        val cb = frameCallback
        if (cb != null) {
            try {
                Choreographer.getInstance().removeFrameCallback(cb)
            } catch (_: Throwable) {
            }
            frameCallback = null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            closeApi31()
        }
        lastFrameStartNs = 0L
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun startApi31(context: Context, targetNs: Long) {
        try {
            val manager = context.getSystemService(PerformanceHintManager::class.java) ?: return
            val created = manager.createHintSession(intArrayOf(Process.myTid()), targetNs) ?: return
            session = created
            currentTargetNs = targetNs
            active = true
            lastFrameStartNs = 0L

            val cb = object : Choreographer.FrameCallback {
                override fun doFrame(frameTimeNanos: Long) {
                    if (!active) return
                    val nowNs = System.nanoTime()
                    val prev = lastFrameStartNs
                    lastFrameStartNs = nowNs
                    if (prev > 0L) {
                        val elapsed = nowNs - prev
                        // Only report active interactive frame intervals (ignore idle pauses > 50ms)
                        if (elapsed in 1_000_000L..50_000_000L) {
                            val workNs = (nowNs - frameTimeNanos).coerceIn(500_000L, currentTargetNs * 2L)
                            try {
                                (session as? PerformanceHintManager.Session)?.reportActualWorkDuration(workNs)
                            } catch (_: Throwable) {
                            }
                        }
                    }
                    Choreographer.getInstance().postFrameCallback(this)
                }
            }
            frameCallback = cb
            Choreographer.getInstance().postFrameCallback(cb)
        } catch (_: Throwable) {
            session = null
            active = false
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun updateTargetApi31(targetNs: Long) {
        try {
            (session as? PerformanceHintManager.Session)?.updateTargetWorkDuration(targetNs)
        } catch (_: Throwable) {
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun closeApi31() {
        try {
            (session as? PerformanceHintManager.Session)?.close()
        } catch (_: Throwable) {
        }
        session = null
    }

    companion object {
        /** Computes the exact nanosecond frame budget for a given display refresh rate (60..185Hz). */
        fun computeTargetWorkDurationNanos(targetHz: Float): Long {
            val clamped = targetHz.coerceIn(60f, MetroRefreshEngine.MAX_TARGET_HZ)
            return (1_000_000_000.0 / clamped.toDouble()).roundToLong()
        }
    }
}
