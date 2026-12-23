package com.mantulicious.parentalpulsecontrol.monitoring

enum class WarningState { UNAVAILABLE, NORMAL, WARNING, MAXIMUM }

class WarningEngine(private var maxBpm: Int, private var margin: Int) {
    companion object {
        private const val HYSTERESIS = 3

        fun isValid(maxBpm: Int, margin: Int) =
            maxBpm in 60..250 && (margin == 20 || margin == 30) && margin < maxBpm
    }

    var state = WarningState.UNAVAILABLE
        private set
    private var alerted = WarningState.NORMAL
    private var atMaximum = false // survives a stale reading, so a short dropout does not re-notify

    fun configure(maxBpm: Int, margin: Int) {
        this.maxBpm = maxBpm
        this.margin = margin
        alerted = WarningState.NORMAL
        atMaximum = false
    }

    /**
     * Returns the level to notify about, or null when no new alert is due. The maximum alerts every time
     * the rate climbs back to it; the early warning only again after falling below the hysteresis.
     */
    fun update(bpm: Int): WarningState? {
        val warningBpm = maxBpm - margin
        state = when {
            bpm >= maxBpm -> WarningState.MAXIMUM
            bpm >= warningBpm -> WarningState.WARNING
            else -> WarningState.NORMAL
        }
        if (bpm < warningBpm - HYSTERESIS) alerted = WarningState.NORMAL
        val reachedMaximum = state == WarningState.MAXIMUM && !atMaximum
        atMaximum = state == WarningState.MAXIMUM
        if (!reachedMaximum && state <= alerted) return null
        alerted = state
        return state
    }

    /** Reading went stale: keeps the alert latch so a short dropout does not re-notify. */
    fun unavailable() {
        state = WarningState.UNAVAILABLE
    }

    /** Sensor disconnected: forget everything. */
    fun reset() {
        unavailable()
        alerted = WarningState.NORMAL
        atMaximum = false
    }
}
