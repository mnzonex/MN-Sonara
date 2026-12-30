package com.mnzonex.sonara.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Grid (default) or list for Library, Favourites and Downloads; remembered between starts. */
internal object LibraryView {
    private val preferences = java.util.prefs.Preferences.userRoot().node("com/mnzonex/sonara/view")
    var grid by mutableStateOf(preferences.getBoolean("grid", true))
        private set

    fun toggle() {
        grid = !grid
        preferences.putBoolean("grid", grid)
    }
}

/** Shows the icon of the view a click will switch to. */
@Composable
internal fun ViewToggle(grid: Boolean, onClick: () -> Unit) {
    IconButton(onClick, Modifier.semantics { contentDescription = if (grid) "Show as list" else "Show as grid" }) {
        Canvas(Modifier.size(20.dp)) {
            val u = size.width / 20f
            val round = CornerRadius(1.5f * u)
            if (grid) for (i in 0..2) {
                val y = (2 + i * 6.5f) * u
                drawRoundRect(Color.White, Offset(u, y), Size(3 * u, 3 * u), round)
                drawRoundRect(Color.White, Offset(6 * u, y), Size(13 * u, 3 * u), round)
            } else for (column in 0..1) for (row in 0..1) {
                drawRoundRect(Color.White, Offset((1 + column * 10) * u, (1 + row * 10) * u), Size(8 * u, 8 * u), round)
            }
        }
    }
}
