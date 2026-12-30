package com.ag.sampleadsfirstflow.effect.record

/** Elapsed recording time without the paused stretches. Thread-safe. */
class RecordingClock {
    private var startedNs = 0L
    private var pausedAtNs = -1L
    private var pausedTotalNs = 0L

    @Synchronized
    fun start(nowNs: Long) {
        startedNs = nowNs
        pausedAtNs = -1L
        pausedTotalNs = 0L
    }

    @Synchronized
    fun pause(nowNs: Long) {
        if (pausedAtNs < 0) pausedAtNs = nowNs
    }

    @Synchronized
    fun resume(nowNs: Long) {
        if (pausedAtNs < 0) return
        pausedTotalNs += nowNs - pausedAtNs
        pausedAtNs = -1L
    }

    @get:Synchronized
    val isPaused: Boolean get() = pausedAtNs >= 0

    @Synchronized
    fun elapsedNs(nowNs: Long): Long =
        ((if (pausedAtNs >= 0) pausedAtNs else nowNs) - startedNs - pausedTotalNs).coerceAtLeast(0L)
}
