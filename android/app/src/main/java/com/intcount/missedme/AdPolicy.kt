package com.intcount.missedme

/**
 * Decides when a full-screen ad may appear between levels. New players see none, and there is
 * always a gap after the last full-screen ad, because too many ads make players uninstall.
 */
class AdPolicy {
    private var lastAdAt: Long? = null

    /** Call when any full-screen ad closes, rewarded ones included. */
    fun onAdClosed(nowMs: Long) {
        lastAdAt = nowMs
    }

    fun mayShowInterstitial(finishedLevel: Int, nowMs: Long): Boolean {
        if (finishedLevel < FIRST_LEVEL_WITH_AD) return false
        val last = lastAdAt ?: return true
        return nowMs - last >= MIN_GAP_MS
    }

    companion object {
        const val FIRST_LEVEL_WITH_AD = 3
        const val MIN_GAP_MS = 75_000L
    }
}
