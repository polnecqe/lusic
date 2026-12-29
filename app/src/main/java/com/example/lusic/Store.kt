package com.example.lusic

import android.content.Context
import android.widget.Toast
import android.util.AtomicFile
import androidx.compose.runtime.*
import org.foss.youtube.next.YoutubeDL
import org.foss.youtube.next.YoutubeDLRequest
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Track(val id: String, val title: String, val artist: String, val seconds: Int, val album: String = "") {
    val cover get() = "https://i.ytimg.com/vi/$id/mqdefault.jpg"
}

data class HistoryEntry(val trackId: String, val timestamp: Long, val positionMs: Long = 0L)

const val LIKED = "Titres likés"

object Store {
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var ready = false

    var tracks by mutableStateOf(mapOf<String, Track>())
    var playlists by mutableStateOf(mapOf(LIKED to listOf<String>()))
    var recent by mutableStateOf(listOf<String>())
    var history by mutableStateOf(listOf<HistoryEntry>())
        private set
    val progress = mutableStateMapOf<String, Float>()

    private val saved get() = File(app.filesDir, "library.json")
    private val musicDir get() = File(app.filesDir, "music")

    // Les identifiants externes ne sont jamais utilisés tels quels comme chemins de fichiers.
    private val safeId = Regex("^[A-Za-z0-9_-]{6,32}$")
    private fun validId(id: String) = safeId.matches(id)
    fun file(id: String): File {
        require(validId(id)) { "Identifiant de morceau invalide" }
        return File(musicDir, "$id.m4a").canonicalFile.also {
            require(it.parentFile == musicDir.canonicalFile) { "Chemin de fichier invalide" }
        }
    }
    private var removed by mutableIntStateOf(0)
    fun downloaded(id: String): Boolean { removed; progress[id]; return file(id).exists() }
    fun removeDownload(id: String) { file(id).delete(); removed++ }

    fun load(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        if (!saved.exists()) return
        runCatching {
            val root = JSONObject(saved.readText())
            val t = root.getJSONObject("tracks")
            tracks = t.keys().asSequence().filter(::validId).mapNotNull { id ->
                runCatching {
                    val o = t.getJSONObject(id)
                    id to Track(id, o.optString("title").take(200), o.optString("artist").take(200),
                        o.optInt("seconds", 0).coerceIn(0, 24 * 60 * 60), o.optString("album").take(200))
                }.getOrNull()
            }.toMap()
            root.optJSONArray("recent")?.let { a ->
                recent = List(a.length()) { a.optString(it) }.filter(::validId).take(12)
            }
            root.optJSONArray("history")?.let { a ->
                val entries = mutableListOf<HistoryEntry>()
                for (i in 0 until a.length()) {
                    val o = a.optJSONObject(i) ?: continue
                    val id = o.optString("trackId")
                    if (validId(id)) entries += HistoryEntry(id, o.optLong("timestamp"), o.optLong("positionMs"))
                }
                history = entries.take(200)
            }
            val p = root.getJSONObject("playlists")
            playlists = p.keys().asSequence().filter { it.isNotBlank() && it.length <= 60 }.associateWith { name ->
                val a = p.optJSONArray(name) ?: JSONArray()
                List(a.length()) { a.optString(it) }.filter(::validId).distinct().take(500)
            }.ifEmpty { mapOf(LIKED to emptyList()) }
        }.onFailure { saved.copyTo(File(app.filesDir, "library.bak"), true) }
    }

    private fun save() {
        val t = JSONObject()
        tracks.values.forEach {
            t.put(it.id, JSONObject().put("title", it.title).put("artist", it.artist).put("seconds", it.seconds)
                .put("album", it.album))
        }
        val p = JSONObject()
        playlists.forEach { (name, ids) -> p.put(name, JSONArray(ids)) }
        val h = JSONArray()
        history.forEach { h.put(JSONObject().put("trackId", it.trackId).put("timestamp", it.timestamp).put("positionMs", it.positionMs)) }
        runCatching {
            val payload = JSONObject().put("tracks", t).put("playlists", p)
                .put("recent", JSONArray(recent.filter(::validId)))
                .put("history", h).toString()
            val atomic = AtomicFile(saved)
            var output: java.io.FileOutputStream? = null
            try {
                val stream = atomic.startWrite()
                output = stream
                stream.write(payload.toByteArray(Charsets.UTF_8))
                atomic.finishWrite(stream)
                output = null
            } catch (error: Throwable) {
                output?.let { atomic.failWrite(it) }
                throw error
            }
        }.onFailure { message("Enregistrement de la bibliothèque impossible") }
    }

    fun message(text: String) = Toast.makeText(app, text, Toast.LENGTH_LONG).show()

    private val lock = Mutex()

    private suspend fun engine() = lock.withLock {
        if (!ready) {
            YoutubeDL.initializeLib(app)
            // Mise à jour automatique ; sans réseau, on garde la version incluse
            runCatching { withContext(Dispatchers.IO) { YoutubeDL.updateYoutubeDL(app) } }
            ready = true
        }
    }

    /** Format de flux selon la qualité audio choisie dans les réglages. */
    private val audioFormat get() = when (Settings.audioQuality) {
        "low" -> "worstaudio[ext=m4a]/worstaudio/bestaudio[abr<=96]/bestaudio"
        "medium" -> "bestaudio[abr<=160][ext=m4a]/bestaudio[abr<=160]/bestaudio"
        else -> "bestaudio[ext=m4a]/bestaudio"
    }

    suspend fun streamUrl(id: String): String = withContext(Dispatchers.IO) {
        require(validId(id)) { "Identifiant de morceau invalide" }
        engine()
        val request = YoutubeDLRequest("https://www.youtube.com/watch?v=$id")
        request.addOption("-f", audioFormat)
        request.addOption("--get-url")
        YoutubeDL.execute(request).out.trim().lineSequence().first()
    }

    suspend fun search(query: String): List<Track> = withContext(Dispatchers.IO) {
        val safeQuery = query.trim().replace(Regex("[\\u0000-\\u001F]"), " ").take(100)
        require(safeQuery.isNotBlank()) { "Recherche vide" }
        val request = YoutubeDLRequest("ytsearch15:$safeQuery")
        request.addOption("--flat-playlist")
        request.addOption("--dump-single-json")
        engine()
        val entries = JSONObject(YoutubeDL.execute(request).out).getJSONArray("entries")
        (0 until entries.length()).mapNotNull { index ->
            runCatching {
                val o = entries.getJSONObject(index)
                val id = o.optString("id")
                if (!validId(id)) return@runCatching null
                Track(id, o.optString("title").take(200),
                    o.optString("channel", o.optString("uploader")).take(200),
                    o.optDouble("duration", 0.0).toInt().coerceIn(0, 24 * 60 * 60),
                    o.optString("album").take(200))
            }.getOrNull()
        }
    }

    fun download(track: Track, then: () -> Unit = {}) {
        require(validId(track.id)) { "Identifiant de morceau invalide" }
        tracks = tracks + (track.id to track.copy(title = track.title.take(200), artist = track.artist.take(200),
            seconds = track.seconds.coerceIn(0, 24 * 60 * 60), album = track.album.take(200)))
        save()
        if (track.id in progress) return
        if (file(track.id).exists()) return then()
        progress[track.id] = 0f
        musicDir.mkdirs()
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val request = YoutubeDLRequest("https://www.youtube.com/watch?v=${track.id}")
                    request.addOption("-f", audioFormat)
                    request.addOption("-x")
                    request.addOption("--audio-format", "m4a")
                    request.addOption("-o", File(app.filesDir, "music/%(id)s.%(ext)s").absolutePath)
                    engine()
                    YoutubeDL.execute(request, UUID.nameUUIDFromBytes(track.id.toByteArray())) { percent, _, _ ->
                        scope.launch { if (track.id in progress) progress[track.id] = percent.coerceIn(0f, 100f) / 100f }
                    }
                }
            }
            progress.remove(track.id)
            result.onSuccess { then() }.onFailure { message(tr("Téléchargement impossible : ") + it.message) }
        }
    }

    fun played(track: Track) {
        recent = (listOf(track.id) + (recent - track.id)).take(12)
        history = (listOf(HistoryEntry(track.id, System.currentTimeMillis())) + history).take(200)
        save()
    }

    fun liked(id: String) = id in playlists[LIKED].orEmpty()

    fun toggle(name: String, track: Track) {
        if (!validId(track.id) || name.isBlank() || name.length > 60) return
        val ids = playlists[name].orEmpty()
        val adding = track.id !in ids
        playlists = playlists + (name to if (adding) ids + track.id else ids - track.id)
        tracks = tracks + (track.id to track)
        save()
        if (adding) download(track)
    }

    fun create(name: String) {
        val safeName = name.trim().take(60)
        if (safeName.isBlank() || safeName in playlists) return
        playlists = playlists + (safeName to emptyList())
        save()
    }

    fun delete(name: String) {
        playlists = playlists - name
        save()
    }

    // ---- Gestion de l'espace de stockage ----

    fun downloadSize(id: String): Long = if (file(id).exists()) file(id).length() else 0L

    fun totalDownloadSize(): Long {
        removed
        return tracks.keys.sumOf { downloadSize(it) }
    }

    fun downloadedTracks(): List<Track> {
        removed
        return tracks.values.filter { file(it.id).exists() }
    }

    /** Supprime les téléchargements les plus petits hors playlists/recents pour libérer la moitié de l'espace. */
    fun freeSpace(): Long {
        val keep = playlists.values.flatten().toSet() + recent.toSet()
        val candidates = downloadedTracks().filter { it.id !in keep }.sortedBy { downloadSize(it.id) }
        var freed = 0L
        var target = totalDownloadSize() / 2
        for (t in candidates) {
            if (target <= 0) break
            val size = downloadSize(t.id)
            removeDownload(t.id)
            freed += size
            target -= size
        }
        return freed
    }

    // ---- Groupements bibliothèques ----

    fun artists(): Map<String, List<Track>> = tracks.values.groupBy { it.artist.ifBlank { "?" } }
        .toList().sortedBy { it.first }.toMap()

    fun albums(): Map<String, List<Track>> = tracks.values.groupBy { it.album.ifBlank { it.artist.ifBlank { "?" } } }
        .toList().sortedBy { it.first }.toMap()

    // ---- Protection des données ----

    fun clearListeningHistory() {
        history = emptyList()
        recent = emptyList()
        save()
    }

    /** Supprime la bibliothèque, l'historique et tous les téléchargements de l'appareil. */
    fun clearAllData() {
        tracks = emptyMap()
        playlists = mapOf(LIKED to emptyList())
        recent = emptyList()
        history = emptyList()
        progress.clear()
        runCatching { saved.delete() }
        runCatching { musicDir.deleteRecursively() }
        Settings.saveHistory(emptyList())
        message(tr("Données supprimées"))
    }
}
