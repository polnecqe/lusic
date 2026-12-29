package com.example.lusic

import kotlin.time.Duration.Companion.minutes
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.media3.common.Player
import kotlinx.coroutines.*

object SleepTimer {
    var minutes by mutableIntStateOf(0)
        private set
    private var job: Job? = null
    private val scope = MainScope()

    fun set(value: Int, player: Player?) {
        job?.cancel()
        minutes = value
        if (value > 0) job = scope.launch {
            delay(value.minutes)
            Preview.stop(resumeMain = false)
            player?.pause()
            minutes = 0
        }
    }
}

@Composable
fun SleepDialog(player: Player?, close: () -> Unit) {
    AlertDialog(close, title = { Text(tr("Minuterie")) }, text = {
        Column {
            listOf(0, 15, 30, 60).forEach { m ->
                TextButton({ SleepTimer.set(m, player); close() }) {
                    Text((if (m == 0) tr("Désactiver") else "$m min") + if (SleepTimer.minutes == m) "  ✓" else "")
                }
            }
        }
    }, confirmButton = {})
}
