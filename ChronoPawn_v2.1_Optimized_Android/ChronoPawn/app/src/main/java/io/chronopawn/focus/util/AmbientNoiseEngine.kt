package io.chronopawn.focus.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean

enum class NoiseMode(val label: String) {
    OFF("静音"),
    RAIN_PINK("细雨粉噪"),
    DEEP_BROWN("深海棕噪")
}

/**
 * 零音频资源、零联网的纯算法离线白噪音合成器。
 * 使用 Paul Kellet 粉红噪声滤波器与积分棕噪声滤波器，柔和护耳。
 */
class AmbientNoiseEngine {

    private val running = AtomicBoolean(false)
    private var workerThread: Thread? = null
    @Volatile
    private var currentMode: NoiseMode = NoiseMode.OFF

    fun setMode(mode: NoiseMode) {
        currentMode = mode
        if (mode == NoiseMode.OFF) {
            stop()
        } else if (!running.get()) {
            start()
        }
    }

    private fun start() {
        if (!running.compareAndSet(false, true)) return
        workerThread = Thread {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null) {
                running.set(false)
                return@Thread
            }

            val buffer = ShortArray(1024)
            val rnd = Random()
            var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
            var brown = 0.0

            runCatching {
                track.play()
                while (running.get() && currentMode != NoiseMode.OFF) {
                    val mode = currentMode
                    for (i in buffer.indices) {
                        val white = rnd.nextDouble() * 2.0 - 1.0
                        val sample = if (mode == NoiseMode.RAIN_PINK) {
                            b0 = 0.99886 * b0 + white * 0.0555179
                            b1 = 0.99332 * b1 + white * 0.0750759
                            b2 = 0.96900 * b2 + white * 0.1538520
                            b3 = 0.86650 * b3 + white * 0.3104856
                            b4 = 0.55000 * b4 + white * 0.5329522
                            b5 = -0.7616 * b5 - white * 0.0168980
                            val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
                            b6 = white * 0.115926
                            (pink * 0.045).coerceIn(-0.6, 0.6)
                        } else {
                            brown = (brown + 0.02 * white) / 1.02
                            (brown * 1.4).coerceIn(-0.6, 0.6)
                        }
                        buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(buffer, 0, buffer.size)
                }
                track.stop()
            }
            runCatching { track.release() }
            running.set(false)
        }.apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        currentMode = NoiseMode.OFF
        workerThread?.interrupt()
        workerThread = null
    }
}
