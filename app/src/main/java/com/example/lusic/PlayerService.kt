package com.example.lusic

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlayerService : MediaSessionService() {
    private var session: MediaSession? = null
    private var player: ExoPlayer? = null
    private var fadePlayer: ExoPlayer? = null
    private var settingsJob: Job? = null
    private var fadeJob: Job? = null
    private var fadingFrom = -1
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val fadeDurationMs = 3000L

    private val widgetActions = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Widgets.ACTION_TOGGLE -> if (player?.isPlaying == true) player?.pause() else player?.play()
                Widgets.ACTION_NEXT -> player?.seekToNext()
                Widgets.ACTION_PREVIOUS -> player?.seekToPrevious()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        this.player = player
        // Second player pour le fondu enchaîné, sur la même session audio que le principal.
        val fadePlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, false)
            .build()
        fadePlayer.audioSessionId = player.audioSessionId
        this.fadePlayer = fadePlayer
        session = MediaSession.Builder(this, player).setCallback(object : MediaSession.Callback {
            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>
            ) = Futures.immediateFuture(
                mediaItems.map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }.toMutableList()
            )
        }).build()

        ContextCompat.registerReceiver(this, widgetActions, IntentFilter().apply {
            addAction(Widgets.ACTION_TOGGLE)
            addAction(Widgets.ACTION_NEXT)
            addAction(Widgets.ACTION_PREVIOUS)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                stopFade()
                Widgets.update(this@PlayerService, player)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                Widgets.update(this@PlayerService, player)
            }
        })

        settingsJob = serviceScope.launch {
            snapshotFlow { Triple(Settings.crossfade, Settings.loudnessNormalization, Settings.equalizerPreset) }
                .collect {
                    AudioFx.apply(player)
                }
        }

        serviceScope.launch {
            while (isActive) {
                maybeStartFade()
                delay(200)
            }
        }
    }

    /** Fondu enchaîné : le titre suivant démarre en fondu entrant sur le second player quelques
     *  secondes avant la fin du titre courant, pendant que ce dernier fait un fondu sortant. */
    private fun maybeStartFade() {
        val p = player ?: return
        val fade = fadePlayer ?: return
        if (!Settings.crossfade || !p.isPlaying || fadingFrom == p.currentMediaItemIndex) return
        val duration = p.duration
        if (duration == C.TIME_UNSET) return
        val remaining = duration - p.currentPosition
        if (remaining !in 1..fadeDurationMs) return
        val nextIndex = p.currentMediaItemIndex + 1
        if (nextIndex >= p.mediaItemCount) return
        val item = p.getMediaItemAt(nextIndex)
        val uri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri ?: return
        fadingFrom = p.currentMediaItemIndex
        fade.setMediaItem(MediaItem.Builder().setUri(uri).build())
        fade.volume = 0f
        fade.prepare()
        fade.play()
        fadeJob = serviceScope.launch {
            val steps = 30
            for (i in 1..steps) {
                val t = i.toFloat() / steps
                p.volume = 1f - t
                fade.volume = t
                delay(fadeDurationMs / steps)
            }
        }
    }

    private fun stopFade() {
        fadeJob?.cancel()
        fadingFrom = -1
        player?.volume = 1f
        fadePlayer?.pause()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        settingsJob?.cancel()
        fadeJob?.cancel()
        serviceScope.cancel()
        runCatching { unregisterReceiver(widgetActions) }
        AudioFx.release()
        session?.run { player?.release(); release() }
        fadePlayer?.release()
        player = null
        fadePlayer = null
        session = null
        super.onDestroy()
    }
}
