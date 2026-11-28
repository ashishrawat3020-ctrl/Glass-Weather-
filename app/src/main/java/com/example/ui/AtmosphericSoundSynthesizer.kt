package com.example.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import java.util.Random

object AtmosphericSoundSynthesizer {
    private const val TAG = "SoundSynthesizer"
    private val lock = Any()
    private var isPlaying = false
    private var activeType: String = ""
    private var synthThread: Thread? = null

    fun startSynthesizer(type: String) {
        synchronized(lock) {
            val normalizedType = type.trim().lowercase()
            if (isPlaying && activeType == normalizedType) {
                return
            }
            activeType = normalizedType
            isPlaying = true
            
            if (synthThread == null || !synthThread!!.isAlive) {
                synthThread = Thread {
                    runSynthLoop()
                }.apply {
                    isDaemon = true
                    name = "AtmosphericSoundSynth"
                    start()
                }
            }
        }
    }

    fun stopSynthesizer() {
        synchronized(lock) {
            isPlaying = false
            activeType = ""
        }
    }

    private fun runSynthLoop() {
        var lastType = ""
        var track: AudioTrack? = null
        val sampleRate = 22050
        val bufferSize = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (bufferSize <= 0) {
            Log.e(TAG, "Invalid buffer size: $bufferSize")
            return
        }

        val buffer = ShortArray(bufferSize)
        val random = Random()
        var phase = 0.0
        var consecutiveFailures = 0

        try {
            while (true) {
                var targetType = ""
                var shouldPlay = false

                synchronized(lock) {
                    shouldPlay = isPlaying
                    targetType = activeType
                }

                if (!shouldPlay || targetType.isEmpty()) {
                    break
                }

                // Recreate track if type changed
                if (targetType != lastType || track == null) {
                    track?.let { safeReleaseTrack(it) }
                    track = null
                    lastType = targetType

                    var success = false
                    try {
                        val localTrack = AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            .setAudioFormat(
                                AudioFormat.Builder()
                                    .setSampleRate(sampleRate)
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build()
                            )
                            .setBufferSizeInBytes(bufferSize)
                            .setTransferMode(AudioTrack.MODE_STREAM)
                            .build()

                        if (localTrack.state == AudioTrack.STATE_INITIALIZED) {
                            localTrack.play()
                            track = localTrack
                            success = true
                            consecutiveFailures = 0
                        } else {
                            Log.e(TAG, "AudioTrack state not initialized")
                            try { localTrack.release() } catch (e: Throwable) {}
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error creating AudioTrack for type: $targetType", e)
                    }

                    if (!success) {
                        consecutiveFailures++
                        if (consecutiveFailures >= 3) {
                            Log.e(TAG, "AudioTrack failed to initialize 3 consecutive times. Disabling sound synthesizer to prevent ANR.")
                            synchronized(lock) {
                                isPlaying = false
                                activeType = ""
                            }
                            break
                        } else {
                            Log.w(TAG, "AudioTrack init failed. Retrying in 3 seconds (Attempt $consecutiveFailures/3)...")
                            try {
                                Thread.sleep(3000L)
                            } catch (e: InterruptedException) {
                                break
                            }
                            continue
                        }
                    }
                }

                if (track != null) {
                    var isTrackReady = false
                    try {
                        isTrackReady = track.state == AudioTrack.STATE_INITIALIZED
                    } catch (t: Throwable) {
                        Log.e(TAG, "Failed to inspect track state", t)
                    }

                    if (isTrackReady) {
                        // Generate audio block based on current targetType
                        for (i in buffer.indices) {
                            var sample = 0.0
                            when (targetType) {
                                "rainy" -> {
                                    val whiteNoise = random.nextGaussian() * 0.12
                                    val raindropClick = if (random.nextFloat() < 0.003f) {
                                        (random.nextFloat() * 0.7)
                                    } else 0.0
                                    sample = whiteNoise + raindropClick
                                }
                                "stormy" -> {
                                    phase += 2.0 * Math.PI * (45.0 + random.nextFloat() * 12.0) / sampleRate
                                    val lowRumble = Math.sin(phase) * 0.25
                                    val windNoise = random.nextGaussian() * 0.08
                                    val lightningCrack = if (random.nextFloat() < 0.00015f) {
                                        (random.nextFloat() * 0.9)
                                    } else 0.0
                                    sample = lowRumble + windNoise + lightningCrack
                                }
                                "snowy", "cloudy" -> {
                                    phase += 2.0 * Math.PI * (115.0 + Math.sin(phase * 0.04) * 45.0) / sampleRate
                                    val windHum = Math.sin(phase) * 0.14
                                    val softMuffling = random.nextGaussian() * 0.04
                                    sample = windHum + softMuffling
                                }
                                "sunny", "clear" -> {
                                    phase += 2.0 * Math.PI * 220.0 / sampleRate
                                    val fundamental = Math.sin(phase) * 0.12
                                    val subFifth = Math.sin(phase * 1.5) * 0.06
                                    sample = fundamental + subFifth
                                }
                                else -> {
                                    phase += 2.0 * Math.PI * 180.0 / sampleRate
                                    sample = Math.sin(phase) * 0.05
                                }
                            }
                            sample = sample.coerceIn(-1.0, 1.0)
                            buffer[i] = (sample * 32767.0).toInt().toShort()
                        }

                        try {
                            val written = track.write(buffer, 0, buffer.size)
                            if (written <= 0) {
                                Log.w(TAG, "AudioTrack write returned: $written")
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error writing to AudioTrack", e)
                            track?.let { safeReleaseTrack(it) }
                            track = null
                        }
                    } else {
                        // Track is present but not initialized/usable
                        track?.let { safeReleaseTrack(it) }
                        track = null
                    }
                }

                // Throttle execution
                try {
                    Thread.sleep(15L)
                } catch (e: InterruptedException) {
                    break
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Fatal exception in runSynthLoop", t)
        } finally {
            track?.let { safeReleaseTrack(it) }
            synchronized(lock) {
                if (synthThread == Thread.currentThread()) {
                    synthThread = null
                }
            }
        }
    }

    private fun safeReleaseTrack(t: AudioTrack) {
        try {
            var isInitialized = false
            try {
                isInitialized = t.state == AudioTrack.STATE_INITIALIZED
            } catch (ex: Throwable) {}

            if (isInitialized) {
                try {
                    t.stop()
                } catch (ex: Throwable) {}
            }
        } catch (ex: Throwable) {}

        try {
            t.release()
        } catch (ex: Throwable) {}
    }
}
