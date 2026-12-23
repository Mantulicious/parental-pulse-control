package com.mantulicious.parentalpulsecontrol.monitoring

import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/** Demo readings: one rise and fall every 30 s, about 90 to 210 BPM, with a little beat-to-beat wobble. */
class MockHeartRateSource(private val listener: HeartRateListener) : HeartRateSource {
    private val handler = Handler(Looper.getMainLooper())
    private var second = 0

    private val tick = object : Runnable {
        override fun run() {
            listener.onBpm(reading(second++))
            handler.postDelayed(this, 1000)
        }
    }

    override fun start() {
        listener.onConnection("connected")
        handler.post(tick)
    }

    override fun stop() = handler.removeCallbacks(tick)

    companion object {
        private val WOBBLE = intArrayOf(0, 3, -2, 2, -3)

        /** Starts at the bottom of the wave so monitoring does not open with an alarm. */
        @JvmStatic
        fun reading(second: Int): Int =
            (150 - 60 * cos(2 * PI * (second % 30) / 30)).roundToInt() + WOBBLE[second % WOBBLE.size]
    }
}
