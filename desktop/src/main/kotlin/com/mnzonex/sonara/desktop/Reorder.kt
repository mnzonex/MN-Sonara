package com.mnzonex.sonara.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

/** A list whose rows follow the mouse while dragged by the handle; other rows slide out of the way. */
@Composable
internal fun <T> ReorderList(
    items: List<T>,
    key: (T) -> String,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    row: @Composable (T) -> Unit
) {
    var dragged by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    var expected by remember { mutableIntStateOf(-1) }
    val move by rememberUpdatedState(onMove)

    fun settle() {
        val layout = state.layoutInfo
        val me = layout.visibleItemsInfo.firstOrNull { it.key == dragged } ?: return
        // Wait for the list to lay out the previous swap before making another.
        if (expected >= 0 && me.index != expected) return
        expected = -1
        val centre = me.offset + offset + me.size / 2f
        val other = layout.visibleItemsInfo.firstOrNull {
            it.key != dragged && centre >= it.offset && centre <= it.offset + it.size
        } ?: return
        val newTop = if (other.index > me.index) other.offset + other.size - me.size else other.offset
        offset += me.offset - newTop
        expected = other.index
        val first = state.firstVisibleItemIndex
        val scroll = state.firstVisibleItemScrollOffset
        move(me.index, other.index)
        // Stops the list jumping when the top row takes part in the swap.
        if (me.index == first || other.index == first) state.requestScrollToItem(first, scroll)
    }

    LaunchedEffect(dragged) {
        while (dragged != null) {
            val layout = state.layoutInfo
            layout.visibleItemsInfo.firstOrNull { it.key == dragged }?.let { me ->
                val top = me.offset + offset
                val step = when {
                    top < layout.viewportStartOffset -> -10f
                    top + me.size > layout.viewportEndOffset -> 10f
                    else -> 0f
                }
                if (step != 0f) { offset += state.scrollBy(step); settle() }
            }
            delay(16L)
        }
    }

    LazyColumn(modifier, state) {
        itemsIndexed(items, key = { _, item -> key(item) }) { _, item ->
            val id = key(item)
            val active = dragged == id
            val lift by animateFloatAsState(if (active) 1.02f else 1f)
            Row(
                (if (active) Modifier.zIndex(1f) else Modifier.animateItem())
                    .graphicsLayer { translationY = if (active) offset else 0f; scaleX = lift; scaleY = lift },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) { row(item) }
                Box(
                    Modifier.size(36.dp).pointerInput(id) {
                        detectDragGestures(
                            onDragStart = { dragged = id; offset = 0f; expected = -1 },
                            onDragEnd = { dragged = null; offset = 0f },
                            onDragCancel = { dragged = null; offset = 0f }
                        ) { change, amount -> change.consume(); offset += amount.y; settle() }
                    },
                    contentAlignment = Alignment.Center
                ) { SonaraGlyph("queue", androidx.compose.ui.graphics.Color(0xFFABA6C8), 19.dp) }
            }
        }
    }
}
