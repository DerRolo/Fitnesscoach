package de.fitnesscoach.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Einheitliche Wisch-Belegung (AI_RULES §4.2):
 * links = Entfernen (mit Rückgängig beim Aufrufer), rechts = Aktionsmenü.
 * Während der Scroll-Sperre deaktiviert.
 */
@Composable
fun SwipeRow(
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val locked = LocalScrollLock.current
    val c = Fc.colors
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val offset = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 96.dp.toPx() }
    Box(modifier) {
        val o = offset.value
        if (o != 0f) {
            Box(
                Modifier.matchParentSize()
                    .background(if (o < 0) c.danger else c.accent, RoundedCornerShape(Dim.cardRadius))
                    .padding(horizontal = 24.dp),
                contentAlignment = if (o < 0) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Icon(if (o < 0) Icons.Filled.Delete else Icons.Filled.MoreHoriz, null, tint = c.onAccent)
            }
        }
        Box(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .pointerInput(locked, onRemove != null, onMenu != null) {
                    if (locked) return@pointerInput
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            val t = total
                            scope.launch {
                                if (t < -threshold && onRemove != null) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onRemove() }
                                else if (t > threshold && onMenu != null) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onMenu() }
                                offset.animateTo(0f)
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    ) { change, amount ->
                        val next = total + amount
                        val allowed = (next < 0 && onRemove != null) || (next > 0 && onMenu != null)
                        if (!allowed) return@detectHorizontalDragGestures
                        change.consume()
                        total = next
                        scope.launch { offset.snapTo(total.coerceIn(-threshold * 1.6f, threshold * 1.6f)) }
                    }
                }
        ) { content() }
    }
}
