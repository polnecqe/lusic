package com.example.lusic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LyricLine(val timeMs: Long, val text: String)

/** Paroles synchronisées récupérées depuis lrclib.net (format LRC), avec repli sur les paroles simples. */
object Lyrics {
    data class Result(val synced: List<LyricLine>, val plain: String?)

    suspend fun fetch(track: Track): Result? = withContext(Dispatchers.IO) {
        try {
            val artist = URLEncoder.encode(track.artist, "UTF-8")
            val title = URLEncoder.encode(track.title, "UTF-8")
            val connection = (URL("https://lrclib.net/api/get?artist_name=$artist&track_name=$title")
                .openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
            }
            if (connection.responseCode != 200) return@withContext null
            val json = JSONObject(connection.inputStream.bufferedReader().readText())
            val synced = json.optString("syncedLyrics").takeIf { it.isNotBlank() }?.let { parseLrc(it) }.orEmpty()
            val plain = json.optString("plainLyrics").takeIf { it.isNotBlank() }
            if (synced.isEmpty() && plain == null) null else Result(synced, plain)
        } catch (e: Exception) {
            null
        }
    }

    fun parseLrc(lrc: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        val stamp = Regex("\\[(\\d{1,2}):(\\d{2}(?:[.,]\\d{1,3})?)\\]")
        lrc.lineSequence().forEach { line ->
            val matches = stamp.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(stamp, "").trim()
            matches.forEach { m ->
                val minutes = m.groupValues[1].toLongOrNull() ?: 0L
                val seconds = m.groupValues[2].replace(',', '.').toDoubleOrNull() ?: 0.0
                result += LyricLine((minutes * 60_000 + seconds * 1000).toLong(), text)
            }
        }
        return result.sortedBy { it.timeMs }
    }
}

@Composable
fun LyricsView(player: Player?, track: Track, modifier: Modifier = Modifier) {
    var result by remember(track.id) { mutableStateOf<Lyrics.Result?>(null) }
    var loading by remember(track.id) { mutableStateOf(true) }
    LaunchedEffect(track.id) {
        loading = true
        result = Lyrics.fetch(track)
        loading = false
    }
    var position by remember(track.id) { mutableLongStateOf(0L) }
    LaunchedEffect(player, track.id) {
        while (true) {
            position = player?.currentPosition ?: 0L
            delay(250)
        }
    }

    when {
        loading -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        result == null -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(tr("Aucune parole disponible"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        result!!.synced.isNotEmpty() -> {
            val lines = result!!.synced
            val activeIndex = lines.indexOfLast { it.timeMs <= position }.coerceAtLeast(0)
            val listState = rememberLazyListState()
            LaunchedEffect(activeIndex) { listState.animateScrollToItem(activeIndex.coerceIn(0, lines.lastIndex), 128) }
            LazyColumn(state = listState, modifier = modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                itemsIndexed(lines) { index, line ->
                    Text(line.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        style = if (index == activeIndex) MaterialTheme.typography.titleMedium
                        else MaterialTheme.typography.bodyMedium,
                        color = if (index == activeIndex) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        else -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(result!!.plain.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}
