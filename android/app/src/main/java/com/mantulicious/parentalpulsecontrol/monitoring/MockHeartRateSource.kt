package com.mantulicious.parentalpulsecontrol.monitoring

import android.os.Handler
import android.os.Looper

/** Demo readings: ramps 85..195 BPM and back at 3 BPM per second. */
class MockHeartRateSource(private val listener: HeartRateListener) : HeartRateSource {
    private val handler = Handler(Looper.getMainLooper())
    private var bpm = 85
    private var step = 3

    private val tick = object : Runnable {
        override fun run() {
            listener.onBpm(bpm)
            if (bpm + step > 195 || bpm + step < 85) step = -step
            bpm += step
            handler.postDelayed(this, 1000)
        }
    }

    override fun start() {
        listener.onConnection("connected")
        handler.post(tick)
    }

    override fun stop() = handler.removeCallbacks(tick)
}
