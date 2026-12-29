package com.example.lusic

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import java.util.Locale

object Settings {
    private lateinit var prefs: SharedPreferences
    var theme by mutableStateOf("dark")
        private set
    var language by mutableStateOf("auto")
        private set
    var history by mutableStateOf(listOf<String>())
        private set

    fun searched(query: String) = saveHistory((listOf(query) + (history - query)).take(8))
    fun saveHistory(list: List<String>) {
        history = list
        if (::prefs.isInitialized) prefs.edit().putString("history", list.joinToString("\n")).apply()
    }

    fun load(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        theme = prefs.getString("theme", "dark")?.takeIf { it in setOf("auto", "dark", "light") } ?: "dark"
        history = prefs.getString("history", "").orEmpty().split("\n").filter { it.isNotBlank() }.take(8)
        language = prefs.getString("language", "auto")?.takeIf { it in setOf("auto", "fr", "en", "es", "de") } ?: "auto"
    }

    fun chooseTheme(value: String) {
        if (value !in setOf("auto", "dark", "light")) return
        theme = value
        prefs.edit().putString("theme", value).apply()
    }
    fun chooseLanguage(value: String) {
        if (value !in setOf("auto", "fr", "en", "es", "de")) return
        language = value
        prefs.edit().putString("language", value).apply()
    }
}

/** Le texte français sert de clé ; ordre des traductions : anglais, espagnol, allemand. */
fun tr(fr: String): String {
    val code = if (Settings.language == "auto") Locale.getDefault().language else Settings.language
    if (code == "fr") return fr
    val column = when (code) { "es" -> 1; "de" -> 2; else -> 0 }
    return texts[fr]?.split("|")?.getOrNull(column) ?: fr
}

private val texts = mapOf(
    "Lire ensuite" to "Play next|Reproducir a continuación|Als Nächstes spielen",
    "Ajouter à la file" to "Add to queue|Añadir a la cola|Zur Warteschlange",
    "Supprimer le téléchargement" to "Remove download|Eliminar descarga|Download entfernen",
    "Minuterie" to "Sleep timer|Temporizador|Sleeptimer",
    "Désactiver" to "Off|Desactivar|Aus",
    "Recherches récentes" to "Recent searches|Búsquedas recientes|Letzte Suchen",
    "Effacer" to "Clear|Borrar|Löschen",
    "Plus d'options" to "More options|Más opciones|Mehr Optionen",
    "Téléchargé" to "Downloaded|Descargado|Heruntergeladen",
    "Retirer le like" to "Unlike|Quitar me gusta|Gefällt mir entfernen",
    "Liker" to "Like|Me gusta|Gefällt mir",
    "Écouter un extrait" to "Play a preview|Escuchar un fragmento|Hörprobe abspielen",
    "Ajouter à une playlist" to "Add to playlist|Añadir a una lista|Zur Playlist hinzufügen",
    "Titres likés" to "Liked songs|Canciones que te gustan|Lieblingssongs",
    "Rap français" to "French rap|Rap francés|Französischer Rap",
    "Électro" to "Electro|Electrónica|Elektro",
    "Lo-fi pour travailler" to "Lo-fi for work|Lo-fi para trabajar|Lo-Fi zum Arbeiten",
    "TA MUSIQUE. TES RÈGLES." to "YOUR MUSIC. YOUR RULES.|TU MÚSICA. TUS REGLAS.|DEINE MUSIK. DEINE REGELN.",
    "Trouve le son\nqui te ressemble." to "Find the sound\nthat fits you.|Encuentra el sonido\nque te define.|Finde den Sound,\nder zu dir passt.",
    "Explorer les titres" to "Explore songs|Explorar canciones|Songs entdecken",
    "Recherche impossible : " to "Search failed: |Error de búsqueda: |Suche fehlgeschlagen: ",
    "Lecture ou pause" to "Play or pause|Reproducir o pausar|Abspielen oder pausieren",
    "Accueil" to "Home|Inicio|Start",
    "Recherche" to "Search|Buscar|Suche",
    "Bibliothèque" to "Library|Biblioteca|Bibliothek",
    "Titres : " to "Songs: |Canciones: |Songs: ",
    "Supprimer la playlist" to "Delete playlist|Eliminar lista|Playlist löschen",
    "Ajoute des titres depuis la recherche." to "Add songs from search.|Añade canciones desde la búsqueda.|Füge Songs über die Suche hinzu.",
    "Lecture" to "Play|Reproducir|Abspielen",
    "Aléatoire" to "Shuffle|Aleatorio|Zufall",
    "Bonjour" to "Hello|Hola|Hallo",
    "Bonsoir" to "Good evening|Buenas noches|Guten Abend",
    "Écoutés récemment" to "Recently played|Escuchado recientemente|Zuletzt gehört",
    "Tes coups de cœur" to "Your favorites|Tus favoritos|Deine Favoriten",
    "Trouve ton premier titre" to "Find your first song|Busca tu primera canción|Finde deinen ersten Song",
    "Titre ou artiste" to "Song or artist|Canción o artista|Titel oder Künstler",
    "Touche une pochette pour écouter 10 secondes." to "Tap a cover to hear 10 seconds.|Toca una portada para oír 10 segundos.|Tippe auf ein Cover für 10 Sekunden.",
    "Ta bibliothèque commence ici" to "Your library starts here|Tu biblioteca empieza aquí|Deine Bibliothek beginnt hier",
    "Ajoute tes titres favoris et crée tes premières playlists." to "Add favorites and create your first playlists.|Añade favoritos y crea tus primeras listas.|Speichere Favoriten und erstelle Playlists.",
    "Découvrir de la musique" to "Discover music|Descubrir música|Musik entdecken",
    "Créer une playlist" to "Create playlist|Crear lista|Playlist erstellen",
    "Les titres téléchargés restent sur le téléphone." to "Downloaded songs stay on your phone.|Las descargas siguen en el teléfono.|Downloads bleiben auf dem Handy.",
    "Supprimer" to "Delete|Eliminar|Löschen",
    "Annuler" to "Cancel|Cancelar|Abbrechen",
    "Terminé" to "Done|Listo|Fertig",
    "Nouvelle playlist" to "New playlist|Nueva lista|Playlist erstellen",
    "Nom" to "Name|Nombre|Name",
    "Créer" to "Create|Crear|Erstellen",
    "Réduire" to "Minimize|Minimizar|Minimieren",
    "File d'attente" to "Queue|Cola|Warteschlange",
    "Précédent" to "Previous|Anterior|Zurück",
    "Suivant" to "Next|Siguiente|Weiter",
    "Répéter" to "Repeat|Repetir|Wiederholen",
    "Téléchargement impossible : " to "Download failed: |Error de descarga: |Download fehlgeschlagen: ",
    "Extrait indisponible" to "Preview unavailable|Fragmento no disponible|Hörprobe nicht verfügbar",
    "Réglages" to "Settings|Ajustes|Einstellungen",
    "Thème" to "Theme|Tema|Design",
    "Langue" to "Language|Idioma|Sprache",
    "Automatique" to "Automatic|Automático|Automatisch",
    "Sombre" to "Dark|Oscuro|Dunkel",
    "Clair" to "Light|Claro|Hell",
    "Apparence" to "Appearance|Apariencia|Darstellung",
    "Préférences" to "Preferences|Preferencias|Einstellungen",
    "Confidentialité" to "Privacy|Privacidad|Datenschutz",
    "Les réglages sont enregistrés sur cet appareil." to "Settings are stored on this device.|Los ajustes se guardan en este dispositivo.|Einstellungen werden auf diesem Gerät gespeichert.",
    "Historique de recherche" to "Search history|Historial de búsqueda|Suchverlauf",
    "Effacer l'historique" to "Clear history|Borrar historial|Suchverlauf löschen"
)

@Composable
private fun SettingsSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .padding(vertical = 5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)) {
                Icon(icon, null, Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(title, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
        }
        Column(content = content)
    }
}

@Composable
private fun SettingsChoice(icon: ImageVector, title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
        else RadioButton(false, onClick = onClick)
    }
}

@Composable
fun SettingsDialog(close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        icon = {
            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .14f)) {
                Icon(Icons.Rounded.Tune, null, Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.primary)
            }
        },
        title = { Text(tr("Réglages"), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 510.dp).verticalScroll(rememberScrollState())) {
                SettingsSection(tr("Apparence"), Icons.Rounded.Palette) {
                    SettingsChoice(Icons.Rounded.BrightnessAuto, tr("Automatique"), Settings.theme == "auto") { Settings.chooseTheme("auto") }
                    SettingsChoice(Icons.Rounded.DarkMode, tr("Sombre"), Settings.theme == "dark") { Settings.chooseTheme("dark") }
                    SettingsChoice(Icons.Rounded.LightMode, tr("Clair"), Settings.theme == "light") { Settings.chooseTheme("light") }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                SettingsSection(tr("Préférences"), Icons.Rounded.Tune) {
                    listOf(
                        Triple("auto", tr("Automatique"), Icons.Rounded.Language),
                        Triple("fr", "Français", Icons.Rounded.Translate),
                        Triple("en", "English", Icons.Rounded.Translate),
                        Triple("es", "Español", Icons.Rounded.Translate),
                        Triple("de", "Deutsch", Icons.Rounded.Translate)
                    ).forEach { (code, name, icon) ->
                        SettingsChoice(icon, name, Settings.language == code) { Settings.chooseLanguage(code) }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                SettingsSection(tr("Confidentialité"), Icons.Rounded.Shield) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Text(tr("Les réglages sont enregistrés sur cet appareil."), Modifier.padding(start = 12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { Settings.saveHistory(emptyList()) }
                        .padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DeleteSweep, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(tr("Effacer l'historique"), Modifier.weight(1f).padding(start = 12.dp))
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(onClick = close, shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                Text(tr("Terminé"), Modifier.padding(start = 6.dp))
            }
        },
        shape = RoundedCornerShape(30.dp)
    )
}
