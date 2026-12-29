package com.example.lusic

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.lusic.ui.theme.card
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SortMode { DEFAULT, TITLE, ARTIST }

fun sortTracks(list: List<Track>, mode: SortMode): List<Track> = when (mode) {
    SortMode.TITLE -> list.sortedBy { it.title.lowercase() }
    SortMode.ARTIST -> list.sortedWith(compareBy<Track> { it.artist.lowercase() }.thenBy { it.title.lowercase() })
    SortMode.DEFAULT -> list
}

@Composable
fun SortButton(mode: SortMode, onChange: (SortMode) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton({ menu = true }) { Icon(Icons.Rounded.Sort, tr("Trier")) }
        DropdownMenu(menu, { menu = false }) {
            SortMode.entries.forEach { m ->
                DropdownMenuItem(
                    text = {
                        Text(when (m) {
                            SortMode.DEFAULT -> tr("Défaut")
                            SortMode.TITLE -> tr("Trier par titre")
                            SortMode.ARTIST -> tr("Trier par artiste")
                        })
                    },
                    onClick = { onChange(m); menu = false },
                    trailingIcon = { if (m == mode) Icon(Icons.Rounded.Check, null) }
                )
            }
        }
    }
}

@Composable
fun ArtistsPage(onOpen: (String) -> Unit) {
    val artists = Store.artists()
    if (artists.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            Text(tr("Artistes"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 200.dp)) {
        items(artists.keys.toList(), key = { it }) { artist ->
            val list = artists[artist].orEmpty()
            ListItem(
                headlineContent = { Text(artist, fontWeight = FontWeight.SemiBold) },
                supportingContent = { Text(tr("Titres : ") + list.size) },
                leadingContent = { Cover(list.firstOrNull(), Modifier.size(56.dp)) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).card(24)
                    .clickable { onOpen(artist) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
    }
}

@Composable
fun AlbumsPage(onOpen: (String) -> Unit) {
    val albums = Store.albums()
    if (albums.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            Text(tr("Albums"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 200.dp)) {
        items(albums.keys.toList(), key = { it }) { album ->
            val list = albums[album].orEmpty()
            ListItem(
                headlineContent = { Text(album, fontWeight = FontWeight.SemiBold) },
                supportingContent = { Text(tr("Titres : ") + list.size) },
                leadingContent = { Cover(list.firstOrNull(), Modifier.size(56.dp)) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).card(24)
                    .clickable { onOpen(album) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
    }
}

@Composable
fun GroupDetailPage(title: String, list: List<Track>, player: Player?, onAdd: (Track) -> Unit) {
    var sortMode by remember(title) { mutableStateOf(SortMode.DEFAULT) }
    val sorted = sortTracks(list, sortMode)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(12.dp).card(30).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Cover(list.firstOrNull(), Modifier.size(80.dp))
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(tr("Titres : ") + list.size)
            }
            SortButton(sortMode) { sortMode = it }
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button({ sorted.firstOrNull()?.let { play(player, it, sorted) } }) { Text(tr("Lecture")) }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 200.dp)) {
            items(sorted, key = { it.id }) { t ->
                TrackRow(t, { onAdd(t) }, { play(player, t, sorted) })
            }
        }
    }
}

@Composable
fun HistoryPage(player: Player?, onAdd: (Track) -> Unit) {
    val entries = Store.history.mapNotNull { e -> Store.tracks[e.trackId]?.let { e to it } }
    if (entries.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
            Text(tr("Historique d'écoute"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val dayFormat = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    val grouped = entries.groupBy { dayFormat.format(Date(it.first.timestamp)) }
    LazyColumn(contentPadding = PaddingValues(bottom = 200.dp)) {
        grouped.forEach { (day, dayEntries) ->
            item(key = "day-$day") {
                Text(day, Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            }
            items(dayEntries, key = { "${it.first.trackId}-${it.first.timestamp}" }) { (entry, track) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).card(22)
                    .clickable { play(player, track, listOf(track)) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Cover(track, Modifier.size(48.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold)
                        Text("${track.artist} · ${timeFormat.format(Date(entry.timestamp))}", maxLines = 1,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ onAdd(track) }) {
                        Icon(Icons.Rounded.PlaylistAdd, tr("Ajouter à une playlist"))
                    }
                }
            }
        }
    }
}

fun formatSize(bytes: Long): String = when {
    bytes >= 1_000_000 -> "%.1f Mo".format(bytes / 1_000_000.0)
    bytes >= 1_000 -> "%.0f Ko".format(bytes / 1_000.0)
    else -> "$bytes o"
}

@Composable
fun DownloadsPage(player: Player?, onAdd: (Track) -> Unit) {
    val tracks = Store.downloadedTracks()
    val total = Store.totalDownloadSize()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Espace utilisé") + " : " + formatSize(total), Modifier.weight(1f),
                fontWeight = FontWeight.Bold)
            Button({ Store.freeSpace() }) { Text(tr("Libérer de l'espace")) }
        }
        if (tracks.isEmpty()) {
            Text(tr("Téléchargements"), Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 200.dp)) {
            items(tracks, key = { it.id }) { t ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).card(22)
                    .clickable { play(player, t, tracks) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Cover(t, Modifier.size(48.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold)
                        Text("${t.artist} · ${formatSize(Store.downloadSize(t.id))}", maxLines = 1,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton({ onAdd(t) }) {
                        Icon(Icons.Rounded.PlaylistAdd, tr("Ajouter à une playlist"))
                    }
                    IconButton({ Store.removeDownload(t.id) }) {
                        Icon(Icons.Rounded.Delete, tr("Supprimer le téléchargement"))
                    }
                }
            }
        }
    }
}
