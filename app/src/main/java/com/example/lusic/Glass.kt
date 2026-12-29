package com.example.lusic

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/** Verre liquide : flou dès Android 12, réfraction dès Android 13. */
@Composable
fun Modifier.liquid(backdrop: Backdrop, radius: Int = 30): Modifier {
    val dark = MaterialTheme.colorScheme.background.red < 0.5f
    // Sans flou (avant Android 12), la teinte est plus opaque pour rester lisible
    val alpha = if (Build.VERSION.SDK_INT < 31) 0.94f else if (dark) 0.38f else 0.55f
    val tint = (if (dark) Color(0xFF16171F) else Color.White).copy(alpha = alpha)
    return drawBackdrop(
        backdrop = backdrop,
        shape = { RoundedCornerShape(radius.dp) },
        effects = {
            vibrancy()
            blur(6.dp.toPx())
            lens(14.dp.toPx(), 28.dp.toPx())
        },
        onDrawSurface = { drawRect(tint) }
    )
}

@Composable
fun NavPill(backdrop: Backdrop, selected: Int, select: (Int) -> Unit) {
    val items = listOf("Accueil" to Icons.Rounded.Home, "Recherche" to Icons.Rounded.Search,
        "Bibliothèque" to Icons.Rounded.LibraryMusic)
    val position by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.75f, stiffness = 380f), label = "nav")
    val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = .1f)
    Row(Modifier.fillMaxWidth().liquid(backdrop, 36).padding(6.dp).drawBehind {
        val w = size.width / items.size
        drawRoundRect(highlight, Offset(position * w, 0f), Size(w, size.height), CornerRadius(size.height / 2))
    }) {
        items.forEachIndexed { i, (label, icon) ->
            val on = i == selected
            val color by animateColorAsState(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, label = "color")
            Column(Modifier.weight(1f).clip(RoundedCornerShape(30.dp))
                .clickable { select(i) }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, tint = color)
                Text(tr(label), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
            }
        }
    }
}
