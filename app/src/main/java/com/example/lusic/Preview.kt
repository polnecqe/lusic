package com.example.lusic

import androidx.core.net.toUri
import kotlin.time.Duration.Companion.milliseconds
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.*
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.*

/** Extrait de 10 secondes, lu en ligne sans rien enregistrer. */
object Preview {
    var id by mutableStateOf<String?>(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var main: Player? = null

    private val scope = MainScope()
    private var job: Job? = null
    private var extract: ExoPlayer? = null
    private var resume = false

    fun toggle(context: Context, track: Track) {
        val same = id == track.id
        val wasPlaying = resume || main?.isPlaying == true
        stop(resumeMain = same)
        if (same) return
        resume = wasPlaying
        main?.pause()
        id = track.id
        val app = context.applicationContext
        job = scope.launch {
            try {
                val file = Store.file(track.id)
                val uri = if (file.exists()) Uri.fromFile(file) else Store.streamUrl(track.id).toUri()
                val start = if (track.seconds >= 45) 30_000L else 0L
                val clip = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(start).setEndPositionMs(start + 10_000).build()
                val p = ExoPlayer.Builder(app).setAudioAttributes(AudioAttributes.DEFAULT, true).build()
                extract = p
                p.setMediaItem(MediaItem.Builder().setUri(uri).setClippingConfiguration(clip).build())
                p.prepare()
                p.play()
                while (p.playWhenReady && p.playbackState != Player.STATE_ENDED && p.playerError == null) {
                    progress = (p.currentPosition / 10_000f).coerceIn(0f, 1f)
                    delay(100.milliseconds)
                }
                if (p.playerError != null) Store.message(tr("Extrait indisponible"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Store.message(tr("Extrait indisponible") + " : " + e.message)
            }
            stop()
        }
    }

    fun stop(resumeMain: Boolean = true) {
        job?.cancel()
        extract?.release()
        extract = null
        id = null
        progress = 0f
        if (resume && resumeMain) main?.play()
        resume = false
    }
}
