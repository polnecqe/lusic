package com.example.lusic

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.snapshotFlow
import kotlinx.coroutines.launch

class PlayerService : MediaSessionService() {
    private var session: MediaSession? = null
    private var player: ExoPlayer? = null
    private var settingsJob: Job? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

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
                Widgets.update(this@PlayerService, player)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                Widgets.update(this@PlayerService, player)
            }
        })

        settingsJob = serviceScope.launch {
            snapshotFlow { Triple(Settings.crossfade, Settings.loudnessNormalization, Settings.equalizerPreset) }
                .collect {
                    player.setCrossfadeEnabled(Settings.crossfade)
                    AudioFx.apply(player)
                }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        settingsJob?.cancel()
        serviceScope.cancel()
        runCatching { unregisterReceiver(widgetActions) }
        AudioFx.release()
        session?.run { player?.release(); release() }
        player = null
        session = null
        super.onDestroy()
    }
}
