package com.example.lusic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.core.net.toUri
import kotlin.time.Duration.Companion.milliseconds
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import com.example.lusic.ui.theme.LusicTheme
import com.example.lusic.ui.theme.glass
import com.example.lusic.ui.theme.card
import com.example.lusic.ui.theme.appBackground
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var player by mutableStateOf<MediaController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        Settings.load(this)
        Store.load(this)
        Coil.setImageLoader(
            ImageLoader.Builder(applicationContext)
                .crossfade(180)
                .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.20).build() }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("lusic_image_cache"))
                        .maxSizeBytes(80L * 1024L * 1024L)
                        .build()
                }
                .build()
        )
        val future = MediaController.Builder(this,
            SessionToken(this, ComponentName(this, PlayerService::class.java))).buildAsync()
        future.addListener({
            if (!isDestroyed) {
                player = future.get().also { Preview.main = it }
                handleWidgetAction(intent.action)
            }
        }, ContextCompat.getMainExecutor(this))
        setContent { LusicTheme { App(player); Splash(player != null) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleWidgetAction(intent.action)
    }

    private fun handleWidgetAction(action: String?) {
        val controller = player ?: return
        when (action) {
            Widgets.ACTION_TOGGLE -> if (controller.isPlaying) controller.pause() else controller.play()
            Widgets.ACTION_NEXT -> controller.seekToNext()
            Widgets.ACTION_PREVIOUS -> controller.seekToPrevious()
        }
    }

    override fun onStop() {
        Preview.stop(resumeMain = false)
        super.onStop()
    }

    override fun onDestroy() {
        Preview.main = null
        player?.release()
        super.onDestroy()
    }
}

private fun item(t: Track): MediaItem {
    val uri = Uri.fromFile(Store.file(t.id))
    return MediaItem.Builder().setMediaId(t.id).setUri(uri)
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist)
            .setArtworkUri(t.cover.toUri()).build())
        .build()
}

fun play(player: Player?, track: Track, list: List<Track>) = Store.download(track) {
    Preview.stop(resumeMain = false)
    Store.played(track)
    val queue = list.filter { Store.file(it.id).exists() }
    player?.run {
        setMediaItems(queue.map(::item), queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0), 0L)
        prepare()
        play()
    }
}

private fun time(s: Long) = "%d:%02d".format(s / 60, s % 60)

@Composable
private fun Btn(icon: ImageVector, label: String, tint: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) =
    IconButton(onClick, modifier = Modifier.size(44.dp)) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
    }

@Composable
private fun Heart(t: Track) {
    val on = Store.liked(t.id)
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    Box(Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
    Btn(if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (on) tr("Retirer le like") else tr("Liker"),
        if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) {
        if (!on) scope.launch { scale.snapTo(0.5f); scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f)) }
        Store.toggle(LIKED, t)
    }
    }
}

@Composable
private fun PreviewCover(t: Track, modifier: Modifier) {
    val context = LocalContext.current
    val active = Preview.id == t.id
    Box(modifier.clip(RoundedCornerShape(12.dp))
        .bounceClick(tr("Écouter un extrait")) { Preview.toggle(context, t) },
        contentAlignment = Alignment.Center) {
        AsyncImage(t.cover, tr("Écouter un extrait") + " : " + t.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.size(30.dp).background(Color.Black.copy(alpha = .6f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (active) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, Modifier.size(20.dp), tint = Color.White)
            if (active) {
                if (Preview.progress == 0f) CircularProgressIndicator(Modifier.fillMaxSize(), strokeWidth = 2.dp)
                else CircularProgressIndicator({ Preview.progress }, Modifier.fillMaxSize(), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
fun TrackRow(t: Track, onAdd: () -> Unit, onClick: () -> Unit) {
    val p = Store.progress[t.id]
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).card(22).clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        PreviewCover(t, Modifier.size(58.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                color = if (Preview.main?.currentMediaItem?.mediaId == t.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Text("${t.artist}, ${time(t.seconds.toLong())}", maxLines = 1,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (p != null) LinearProgressIndicator({ p }, Modifier.fillMaxWidth().padding(top = 4.dp))
        }
        if (Store.downloaded(t.id)) Icon(Icons.Rounded.DownloadDone, tr("Téléchargé"), Modifier.size(16.dp))
        Heart(t)
        var menu by remember { mutableStateOf(false) }
        Box {
            Btn(Icons.Rounded.MoreVert, tr("Plus d'options")) { menu = true }
            DropdownMenu(menu, { menu = false }) {
                fun queue(next: Boolean) = Store.download(t) {
                    Preview.main?.run {
                        val at = if (next && mediaItemCount > 0) currentMediaItemIndex + 1 else mediaItemCount
                        addMediaItem(at, item(t))
                        prepare()
                    }
                }
                DropdownMenuItem({ Text(tr("Lire ensuite")) }, { menu = false; queue(true) })
                DropdownMenuItem({ Text(tr("Ajouter à la file")) }, { menu = false; queue(false) })
                DropdownMenuItem({ Text(tr("Ajouter à une playlist")) }, { menu = false; onAdd() })
                if (Store.downloaded(t.id)) DropdownMenuItem({ Text(tr("Supprimer le téléchargement")) }, {
                    menu = false
                    Preview.main?.run { for (i in mediaItemCount - 1 downTo 0) if (getMediaItemAt(i).mediaId == t.id) removeMediaItem(i) }
                    Store.removeDownload(t.id)
                })
            }
        }
    }
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)

@Composable
fun Cover(t: Track?, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center) {
        if (t == null) Icon(Icons.Rounded.MusicNote, null)
        else AsyncImage(t.cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

private fun tracksOf(ids: List<String>?) = ids.orEmpty().mapNotNull { Store.tracks[it] }

@Composable
private fun Shelf(title: String, list: List<Track>, onClick: (Track) -> Unit) {
    if (list.isEmpty()) return
    Title(title)
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(list) { t ->
            Column(Modifier.width(144.dp).bounceClick { onClick(t) }) {
                PreviewCover(t, Modifier.size(144.dp))
                Text(t.title, Modifier.padding(top = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun shown(name: String) = if (name == LIKED) tr(name) else name

private val moods = listOf("Rap français" to 0xFFB8432F, "Pop" to 0xFF7B3FA0, "Électro" to 0xFF1F6F8B,
    "Rock" to 0xFF8C2F4B, "Lo-fi pour travailler" to 0xFF2F7D5B, "Jazz" to 0xFF8A6A1F)

@Composable
private fun BrandHeader() {
    var settings by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).card(32).padding(8.dp)) {
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.lusic_icon), null, Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
            Text("LUSIC", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
        }
        Box(Modifier.align(Alignment.CenterEnd)) { Btn(Icons.Rounded.Settings, tr("Réglages")) { settings = true } }
    }
    if (settings) SettingsDialog { settings = false }
}

@Composable
private fun HomeHero(onDiscover: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .bounceClick(onClick = onDiscover).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF651C54), Color(0xFFB52C50), Color(0xFFFF783F))))
            .padding(20.dp)
    ) {
        Column {
            Text(tr("TA MUSIQUE. TES RÈGLES."), style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = .8f), fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            Text(tr("Trouve le son\nqui te ressemble."), style = MaterialTheme.typography.headlineMedium,
                color = Color.White, fontWeight = FontWeight.Black, lineHeight = 34.sp)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("Explorer les titres"), color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = Color.White)
            }
        }
        Icon(Icons.Rounded.GraphicEq, null, tint = Color.White.copy(alpha = .13f),
            modifier = Modifier.align(Alignment.BottomEnd).size(112.dp))
    }
}

@Composable
private fun App(player: MediaController?) {
    var tab by remember { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<String?>(null) }
    var full by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf<Track?>(null) }
    var creating by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(listOf<Track>()) }
    var loading by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<Track?>(null) }
    var playing by remember { mutableStateOf(false) }
    var done by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(player) {
        while (true) {
            current = player?.currentMediaItem?.mediaId?.let { Store.tracks[it] }
            playing = player?.isPlaying == true
            done = player?.run { currentPosition.toFloat() / duration.coerceAtLeast(1L) } ?: 0f
            tick++
            delay(250.milliseconds)
        }
    }
    BackHandler(full || open != null) { if (full) full = false else open = null }

    var toDelete by remember { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current

    fun search(text: String) {
        query = text
        keyboard?.hide()
        if (text.isNotBlank()) Settings.searched(text.trim())
        if (text.isBlank() || loading) return
        scope.launch {
            loading = true
            runCatching { Store.search(text) }.onSuccess { results = it }
                .onFailure { Store.message(tr("Recherche impossible : ") + it.message) }
            loading = false
        }
    }

    val backdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(appBackground())) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AnimatedContent(tab to open, label = "page", transitionSpec = {
                val forward = targetState.first * 2 + (if (targetState.second != null) 1 else 0) >
                    initialState.first * 2 + (if (initialState.second != null) 1 else 0)
                (fadeIn(tween(220)) + slideInHorizontally(tween(300)) { if (forward) it / 6 else -it / 6 }) togetherWith
                    fadeOut(tween(120))
            }) { (page, name) ->
            Column(Modifier.fillMaxSize()) {
            if (name != null) {
                when {
                    name == "@artists" -> ArtistsPage { open = "@artist:$it" }
                    name == "@albums" -> AlbumsPage { open = "@album:$it" }
                    name == "@history" -> HistoryPage(player, { adding = it })
                    name == "@downloads" -> DownloadsPage(player, { adding = it })
                    name.startsWith("@artist:") -> {
                        val artist = name.removePrefix("@artist:")
                        GroupDetailPage(artist, Store.artists()[artist].orEmpty(), player, { adding = it })
                    }
                    name.startsWith("@album:") -> {
                        val album = name.removePrefix("@album:")
                        GroupDetailPage(album, Store.albums()[album].orEmpty(), player, { adding = it })
                    }
                    else -> {
                val list = tracksOf(Store.playlists[name])
                Row(Modifier.fillMaxWidth().padding(12.dp).card(30).padding(16.dp),
                    verticalAlignment = Alignment.Bottom) {
                    Cover(list.firstOrNull(), Modifier.size(120.dp))
                    Column(Modifier.weight(1f)) {
                        Title(shown(name))
                        Text(tr("Titres : ") + list.size, Modifier.padding(start = 16.dp))
                    }
                    if (name != LIKED) Btn(Icons.Rounded.Delete, tr("Supprimer la playlist")) { toDelete = name }
                }
                if (list.isEmpty()) Text(tr("Ajoute des titres depuis la recherche."), Modifier.padding(16.dp))
                else Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    fun start(mix: Boolean) {
                        player?.shuffleModeEnabled = mix
                        val ready = list.filter { Store.file(it.id).exists() }.ifEmpty { list }
                        play(player, if (mix) ready.random() else ready.first(), list)
                    }
                    Button({ start(false) }) { Text(tr("Lecture")) }
                    OutlinedButton({ start(true) }) { Text(tr("Aléatoire")) }
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 200.dp)) { items(list, key = { it.id }) { t -> Box(Modifier.animateItem()) { TrackRow(t, { adding = t }) { play(player, t, list) } } } }
                    }
                }
            } else if (page == 0) {
                val recent = tracksOf(Store.recent)
                val liked = tracksOf(Store.playlists[LIKED])
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    BrandHeader()
                    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                    Title(if (hour in 5..17) tr("Bonjour") else tr("Bonsoir"))
                    HomeHero { tab = 1; open = null }
                    for (pair in Store.playlists.keys.take(6).chunked(2)) Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
                        for (n in pair) Row(Modifier.weight(1f).bounceClick { open = n }.clip(RoundedCornerShape(20.dp))
                            .card(20),
                            verticalAlignment = Alignment.CenterVertically) {
                            Cover(tracksOf(Store.playlists[n]).firstOrNull(), Modifier.size(56.dp))
                            Text(shown(n), Modifier.padding(8.dp), maxLines = 2, fontWeight = FontWeight.Bold)
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Shelf(tr("Écoutés récemment"), recent) { play(player, it, recent) }
                    Shelf(tr("Tes coups de cœur"), liked.asReversed()) { play(player, it, liked) }
                    if (recent.isEmpty()) TextButton({ tab = 1 }, Modifier.padding(16.dp)) { Text(tr("Trouve ton premier titre")) }
                    Spacer(Modifier.height(200.dp))
                }
            } else if (page == 1) {
                if (results.isEmpty()) LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(16.dp, 88.dp, 16.dp, 200.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (Settings.history.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Recherches récentes"), Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                TextButton({ Settings.saveHistory(emptyList()) }) { Text(tr("Effacer")) }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(Settings.history) { q -> AssistChip({ search(q) }, { Text(q) }) }
                            }
                        }
                    }
                    gridItems(moods) { (mood, color) ->
                        Box(Modifier.height(108.dp).bounceClick { search(tr(mood)) }.clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(Color(color), Color(color).copy(alpha = .45f))))
                            .padding(14.dp)) {
                            Text(tr(mood), fontWeight = FontWeight.Black, color = Color.White)
                            Icon(Icons.Rounded.MusicNote, null, Modifier.align(Alignment.BottomEnd).size(48.dp).rotate(18f),
                                tint = Color.White.copy(alpha = .3f))
                        }
                    }
                } else LazyColumn(contentPadding = PaddingValues(top = 80.dp, bottom = 200.dp)) {
                    item { Text(tr("Touche une pochette pour écouter 10 secondes."), Modifier.padding(16.dp, 8.dp),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(results) { t -> TrackRow(t, { adding = t }) { play(player, t, results) } } }
            } else {
                BrandHeader()
                Title(tr("Bibliothèque"))
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip({ open = "@artists" }, { Text(tr("Artistes")) })
                    AssistChip({ open = "@albums" }, { Text(tr("Albums")) })
                    AssistChip({ open = "@history" }, { Text(tr("Historique d'écoute")) })
                    AssistChip({ open = "@downloads" }, { Text(tr("Téléchargements")) })
                }
                if (Store.playlists.values.all { it.isEmpty() }) {
                    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.LibraryMusic, null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(tr("Ta bibliothèque commence ici"), fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                        Text(tr("Ajoute tes titres favoris et crée tes premières playlists."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button({ tab = 1 }, Modifier.padding(top = 12.dp)) { Text(tr("Découvrir de la musique")) }
                    }
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 200.dp)) {
                    items(Store.playlists.keys.toList(), key = { it }) { n ->
                        ListItem({ Text(shown(n), fontWeight = FontWeight.SemiBold) }, Modifier.animateItem().bounceClick { open = n }.padding(horizontal = 12.dp, vertical = 4.dp).card(24),
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            supportingContent = { Text(tr("Titres : ") + Store.playlists[n]?.size) },
                            leadingContent = { Cover(tracksOf(Store.playlists[n]).firstOrNull(), Modifier.size(56.dp)) })
                    }
                    item { Button({ creating = true }, Modifier.padding(16.dp)) { Text(tr("Créer une playlist")) } }
                }
            }
            }
            }
        }
        }
        AnimatedVisibility(tab == 1 && open == null, enter = slideInVertically { -it }, exit = slideOutVertically { -it * 2 }) {
        Column(Modifier.statusBarsPadding().padding(16.dp, 8.dp)) {
            OutlinedTextField(query, { query = it; if (it.isEmpty()) results = emptyList() },
                Modifier.fillMaxWidth().liquid(backdrop),
                placeholder = { Text(tr("Titre ou artiste")) }, singleLine = true, shape = CircleShape,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Color.Transparent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { search(query) }))
            if (loading) Equalizer(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp))
        }
        }
        Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(14.dp, 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimatedVisibility(current != null, enter = expandVertically() + slideInVertically { it }, exit = shrinkVertically()) {
            current?.let { t ->
                Column(Modifier.liquid(backdrop, 24).clickable { full = true }.pointerInput(player) {
                    var total = 0f
                    detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
                        if (total < -100) player?.seekToNext() else if (total > 100) player?.seekToPrevious()
                    }) { _, drag -> total += drag }
                }) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Cover(t, Modifier.size(44.dp))
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                            Text(t.artist, maxLines = 1, style = MaterialTheme.typography.bodySmall)
                        }
                        Heart(t)
                        Btn(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, tr("Lecture ou pause")) {
                            if (playing) player?.pause() else player?.play()
                        }
                    }
                    LinearProgressIndicator({ done }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(2.dp))
                }
            }
            }
            NavPill(backdrop, tab) { tab = it; open = null }
        }
        AnimatedVisibility(full && current != null,
            enter = slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it },
            exit = slideOutVertically(tween(250)) { it }) {
        Box(Modifier.fillMaxSize().background(appBackground())
            .pointerInput(Unit) { detectTapGestures { } }.systemBarsPadding()) {
            current?.let { Full(player, it, playing, tick) { full = false } }
        }
        }
    }

    toDelete?.let { n ->
        AlertDialog({ toDelete = null }, title = { Text(tr("Supprimer") + " « " + shown(n) + " » ?") },
            text = { Text(tr("Les titres téléchargés restent sur le téléphone.")) },
            confirmButton = { TextButton({ Store.delete(n); open = null; toDelete = null }) { Text(tr("Supprimer")) } },
            dismissButton = { TextButton({ toDelete = null }) { Text(tr("Annuler")) } })
    }

    adding?.let { t ->
        AlertDialog({ adding = null }, title = { Text(tr("Ajouter à une playlist")) }, text = {
            LazyColumn {
                items(Store.playlists.keys.toList()) { n ->
                    Row(Modifier.fillMaxWidth().clickable { Store.toggle(n, t) }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(t.id in Store.playlists[n].orEmpty(), { Store.toggle(n, t) })
                        Text(shown(n))
                    }
                }
            }
        }, confirmButton = { TextButton({ adding = null }) { Text(tr("Terminé")) } },
            dismissButton = { TextButton({ creating = true }) { Text(tr("Nouvelle playlist")) } })
    }

    if (creating) {
        var name by remember { mutableStateOf("") }
        AlertDialog({ creating = false }, title = { Text(tr("Nouvelle playlist")) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(tr("Nom")) }) },
            confirmButton = { TextButton({ Store.create(name.trim()); creating = false }) { Text(tr("Créer")) } })
    }
}

@Composable
private fun Full(player: Player?, t: Track, playing: Boolean, tick: Int, close: () -> Unit) {
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) {
            angle.animateTo(angle.value + 360f, tween(8000, easing = LinearEasing))
        }
    }
    val zoom by animateFloatAsState(if (playing) 1f else 0.88f, spring(dampingRatio = 0.6f), label = "zoom")
    val position = key(tick) { player?.currentPosition ?: 0L }
    val duration = key(tick) { player?.duration?.coerceAtLeast(1L) ?: 1L }
    val shuffle = key(tick) { player?.shuffleModeEnabled == true }
    val repeatMode = key(tick) { player?.repeatMode ?: Player.REPEAT_MODE_OFF }
    val repeat = repeatMode != Player.REPEAT_MODE_OFF
    val accent = MaterialTheme.colorScheme.primary
    val plain = MaterialTheme.colorScheme.onSurface

    var queue by remember { mutableStateOf(false) }
    var timer by remember { mutableStateOf(false) }
    var showLyrics by remember(t.id) { mutableStateOf(false) }
    if (timer) SleepDialog(player) { timer = false }
    val glass = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().layerBackdrop(glass).background(appBackground())) {
            AsyncImage(t.cover, null, Modifier.fillMaxSize().blur(60.dp).alpha(0.35f), contentScale = ContentScale.Crop)
        }
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Btn(Icons.Rounded.KeyboardArrowDown, tr("Réduire"), onClick = close)
                Row {
                    Btn(Icons.Rounded.Subtitles, tr("Paroles"), if (showLyrics) accent else plain) { showLyrics = !showLyrics }
                    Btn(Icons.Rounded.Bedtime, tr("Minuterie")) { timer = true }
                    Btn(Icons.AutoMirrored.Rounded.QueueMusic, tr("File d'attente")) { queue = !queue }
                }
            }
            if (showLyrics) LyricsView(player, t, Modifier.weight(1f)) else if (queue) LazyColumn(Modifier.weight(1f)) {
                items(List(player?.mediaItemCount ?: 0) { it }) { i ->
                    val m = player?.getMediaItemAt(i)
                    Text(
                        m?.mediaMetadata?.title?.toString().orEmpty(),
                        Modifier.fillMaxWidth().clickable { player?.seekTo(i, 0L); player?.play() }
                            .padding(vertical = 14.dp),
                        color = if (m?.mediaId == t.id) accent else plain, maxLines = 1
                    )
                }
            } else
                Box(
                    Modifier.weight(1f).aspectRatio(1f, true),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer { rotationZ = angle.value; scaleX = zoom; scaleY = zoom }.clip(CircleShape)
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        for (size in listOf(0.9f, 0.78f, 0.66f)) Box(
                            Modifier.fillMaxSize(size).border(1.dp, Color(0xFF333333), CircleShape)
                        )
                        AnimatedContent(t.id, label = "cover", transitionSpec = {
                            fadeIn(tween(400)) togetherWith fadeOut(tween(400))
                        }) {
                            AsyncImage(
                                t.cover,
                                null,
                                Modifier.fillMaxSize(0.55f).clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            Column(Modifier.padding(top = 16.dp).liquid(glass, 32).padding(16.dp)) {
            Row(Modifier, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        t.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2
                    )
                    Text(t.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Heart(t)
            }
            Slider(
                (position.toFloat() / duration).coerceIn(0f, 1f),
                { player?.seekTo((it * duration).toLong()) })
            Row(
                Modifier.fillMaxWidth(),
                Arrangement.SpaceBetween
            ) { Text(time(position / 1000)); Text(time(duration / 1000)) }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                Btn(
                    Icons.Rounded.Shuffle,
                    tr("Aléatoire"),
                    if (shuffle) accent else plain
                ) { player?.shuffleModeEnabled = !shuffle }
                Btn(Icons.Rounded.SkipPrevious, tr("Précédent")) { player?.seekToPrevious() }
                FilledIconButton(
                    { if (playing) player?.pause() else player?.play() },
                    Modifier.size(72.dp)
                ) {
                    Icon(
                        if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        tr("Lecture ou pause"),
                        Modifier.size(40.dp)
                    )
                }
                Btn(Icons.Rounded.SkipNext, tr("Suivant")) { player?.seekToNext() }
                Btn(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    tr("Répéter"),
                    if (repeat) accent else plain
                ) {
                    player?.repeatMode = when (repeatMode) {
                        Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                        Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                }
            }
            }
        }
    }
}
