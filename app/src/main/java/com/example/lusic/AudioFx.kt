package com.example.lusic

import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import androidx.media3.exoplayer.ExoPlayer

/** Effets audio appliqués à la session audio du player : égaliseur et normalisation du volume. */
object AudioFx {
    /** Gains par bande en dB ; les clés sont les libellés affichés (traduits via tr). */
    val presets = linkedMapOf(
        "Plat" to floatArrayOf(0f, 0f, 0f, 0f, 0f),
        "Rock" to floatArrayOf(4f, 2f, -1f, 2f, 4f),
        "Pop" to floatArrayOf(-1f, 2f, 4f, 2f, -1f),
        "Jazz" to floatArrayOf(3f, 1f, 2f, 1f, 3f),
        "Classique" to floatArrayOf(4f, 3f, 0f, 3f, 4f)
    )

    private var equalizer: Equalizer? = null
    private var enhancer: LoudnessEnhancer? = null
    private var currentSession = -1

    @Synchronized
    fun apply(player: ExoPlayer?) {
        val session = player?.audioSessionId ?: return
        if (session != currentSession) {
            release()
            currentSession = session
            try {
                equalizer = Equalizer(0, session).apply { enabled = true }
                enhancer = LoudnessEnhancer(session)
            } catch (e: Exception) {
                release()
                return
            }
        }
        applyPreset(Settings.equalizerPreset)
        try {
            enhancer?.enabled = Settings.loudnessNormalization
        } catch (e: Exception) {
        }
    }

    fun applyPreset(name: String) {
        val gains = presets[name] ?: return
        val eq = equalizer ?: return
        try {
            val range = eq.bandLevelRange
            val count = eq.numberOfBands.toInt().coerceAtMost(gains.size)
            for (i in 0 until count) {
                val minDb = range[0] / 20f
                val maxDb = range[1] / 20f
                val db = gains[i].coerceIn(minDb, maxDb)
                eq.setBandLevel(i.toShort(), (db * 20).toInt().toShort())
            }
        } catch (e: Exception) {
        }
    }

    @Synchronized
    fun release() {
        try {
            equalizer?.release()
        } catch (e: Exception) {
        }
        try {
            enhancer?.release()
        } catch (e: Exception) {
        }
        equalizer = null
        enhancer = null
        currentSession = -1
    }
}
