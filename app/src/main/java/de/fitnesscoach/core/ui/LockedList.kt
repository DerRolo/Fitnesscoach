package de.fitnesscoach.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fitnesscoach.core.designsystem.Fc
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/** true, solange eine Liste scrollt (und 250 ms danach) → keine Element-Aktionen (AI_RULES §4.3). */
val LocalScrollLock = compositionLocalOf { false }

/** Klick-Aktion, die während der Scroll-Sperre ignoriert wird. */
@Composable
fun guarded(action: () -> Unit): () -> Unit {
    val locked = LocalScrollLock.current
    return { if (!locked) action() }
}

/**
 * Jede scrollbare Liste der App nutzt diese Komponente: Scroll-Sperre + greifbare Scrollbar.
 * @param bubble optionaler Text für die Scrollbar-Blase (z. B. Anfangsbuchstabe) zum Index.
 */
@Composable
fun LockedLazyColumn(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    bubble: ((Int) -> String?)? = null,
    content: LazyListScope.() -> Unit,
) {
    var locked by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collectLatest { scrolling ->
            if (scrolling) locked = true else { delay(250); locked = false }
        }
    }
    CompositionLocalProvider(LocalScrollLock provides locked) {
        Box(modifier) {
            LazyColumn(
                state = state, modifier = Modifier.fillMaxSize(), contentPadding = contentPadding,
                verticalArrangement = verticalArrangement, content = content,
            )
            VerticalScrollbar(state, Modifier.align(Alignment.CenterEnd).padding(vertical = 8.dp), bubble)
        }
    }
}

@Composable
private fun VerticalScrollbar(state: LazyListState, modifier: Modifier, bubble: ((Int) -> String?)?) {
    val info = state.layoutInfo
    val total = info.totalItemsCount
    val visible = info.visibleItemsInfo.size
    if (total == 0 || visible >= total) return
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val minThumb = with(LocalDensity.current) { 48.dp.toPx() }
    val c = Fc.colors
    BoxWithConstraints(modifier.fillMaxHeight().width(28.dp)) {
        val h = constraints.maxHeight.toFloat()
        val thumbH = max(h * visible / total, minThumb).coerceAtMost(h)
        val range = (h - thumbH).coerceAtLeast(1f)
        val frac = (state.firstVisibleItemIndex.toFloat() / (total - visible).coerceAtLeast(1)).coerceIn(0f, 1f)
        val y = if (dragging) dragY else range * frac
        val show = dragging || state.isScrollInProgress
        AnimatedVisibility(visible = show, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(0, y.roundToInt()) }
                        .padding(end = 4.dp)
                        .width(if (dragging) 10.dp else 6.dp)
                        .size(width = if (dragging) 10.dp else 6.dp, height = with(LocalDensity.current) { thumbH.toDp() })
                        .background(c.accent.copy(alpha = if (dragging) 1f else 0.6f), RoundedCornerShape(5.dp))
                )
                if (dragging && bubble != null) {
                    bubble(state.firstVisibleItemIndex)?.let { label ->
                        Box(
                            Modifier.align(Alignment.TopEnd)
                                .offset { IntOffset(-120, y.roundToInt()) }
                                .size(56.dp)
                                .background(c.accent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = c.onAccent, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        // Griff-Fläche nur aktiv, solange die Scrollbar sichtbar ist (sonst blockiert sie Tipps am rechten Rand)
        if (show) Box(
            Modifier.fillMaxSize().pointerInput(total, visible) {
                detectVerticalDragGestures(
                    onDragStart = { o -> dragging = true; dragY = (o.y - thumbH / 2).coerceIn(0f, range) },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, delta ->
                    change.consume()
                    dragY = (dragY + delta).coerceIn(0f, range)
                    val target = ((dragY / range) * (total - visible)).roundToInt().coerceIn(0, total - 1)
                    scope.launch { state.scrollToItem(target) }
                }
            }
        ) {}
    }
}
