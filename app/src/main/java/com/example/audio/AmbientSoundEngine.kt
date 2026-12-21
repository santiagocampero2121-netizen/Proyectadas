package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "AmbientSoundEngine"
private const val SAMPLE_RATE = 22050
private const val BUFFER_FRAMES = 2048

/**
 * Synthesizes a soft, copyright-free nocturnal ambience (slow melancholic minor chords + gentle rain)
 * directly in memory so users have uninterrupted background audio while reading inside the app.
 */
class AmbientSoundEngine(private val scope: CoroutineScope) {
    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    val isRunning: Boolean
        get() = playJob?.isActive == true

    // Warm melancholic progression: Am -> Fmaj7 -> Dm7 -> Em7 (in Hz)
    private val chords: List<DoubleArray> = listOf(
        doubleArrayOf(220.00, 261.63, 329.63, 392.00), // Am7
        doubleArrayOf(174.61, 220.00, 261.63, 329.63), // Fmaj7
        doubleArrayOf(146.83, 220.00, 261.63, 349.23), // Dm7
        doubleArrayOf(164.81, 196.00, 246.94, 329.63)  // Em7
    )

    fun start() {
        if (isRunning) return
        playJob = scope.launch(Dispatchers.IO) {
            try {
                val minBufBytes = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferSizeBytes = maxOf(minBufBytes, BUFFER_FRAMES * 2 * 2)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSizeBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack = track
                track.play()

                val pcm = ShortArray(BUFFER_FRAMES)
                val phases = DoubleArray(4)
                val chordDurationSamples = SAMPLE_RATE * 6L
                var sampleIndex = 0L

                // Simple one-pole low-pass filter state for gentle soft rain texture
                var lp1 = 0.0
                var lp2 = 0.0

                while (isActive) {
                    val chordIdx = ((sampleIndex / chordDurationSamples) % chords.size).toInt()
                    val posInChord = (sampleIndex % chordDurationSamples).toDouble() / chordDurationSamples.toDouble()
                    val freqs = chords[chordIdx]

                    // Smooth fade-in/out envelope per chord to eliminate clicks
                    val envelope = sin(posInChord * PI).coerceIn(0.0, 1.0)
                    val masterFade = (sampleIndex.toDouble() / (SAMPLE_RATE * 1.5)).coerceIn(0.0, 1.0)

                    for (i in 0 until BUFFER_FRAMES) {
                        var pad = 0.0
                        val localPos = ((sampleIndex + i) % chordDurationSamples).toDouble() / chordDurationSamples.toDouble()
                        val env = sin(localPos * PI)
                        val padEnv = env * env // extra velvety attack & decay

                        for (n in freqs.indices) {
                            phases[n] += (2.0 * PI * freqs[n]) / SAMPLE_RATE
                            if (phases[n] > 2.0 * PI) phases[n] -= 2.0 * PI
                            pad += sin(phases[n]) * 0.25
                        }

                        // Soft warm filtered rain hiss
                        val white = (Random.nextDouble() * 2.0 - 1.0)
                        lp1 = lp1 * 0.94 + white * 0.06
                        lp2 = lp2 * 0.88 + lp1 * 0.12
                        val rain = lp2 * 0.22

                        val mix = ((pad * padEnv * 0.22) + rain) * masterFade * (0.85 + 0.15 * envelope)
                        val clamped = (mix * Short.MAX_VALUE * 0.55).toInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        pcm[i] = clamped.toShort()
                    }

                    track.write(pcm, 0, pcm.size)
                    sampleIndex += BUFFER_FRAMES
                }
            } catch (e: Exception) {
                Log.e(TAG, "Ambient audio loop error", e)
            } finally {
                releaseTrack()
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        releaseTrack()
    }

    private fun releaseTrack() {
        try {
            audioTrack?.apply {
                if (playState == AudioTrack.PLAYSTATE_PLAYING) {
                    stop()
                }
                release()
            }
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }
}
