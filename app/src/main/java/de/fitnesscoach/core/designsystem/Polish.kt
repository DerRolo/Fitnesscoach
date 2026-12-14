package de.fitnesscoach.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Feine Kante um Dialoge (Tiefe im Dunkelmodus über Flächen + Kante statt Schatten). */
@Composable
fun Modifier.dialogEdge(): Modifier = border(1.dp, Fc.colors.hairline, AlertDialogDefaults.shape)

/** Waagerechte Leisten: Rand weich ausblenden, nur auf der Seite, wo noch Inhalt kommt. Vor horizontalScroll/LazyRow setzen. */
fun Modifier.fadingEdges(state: ScrollableState, width: Dp = 24.dp): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val w = width.toPx()
            if (state.canScrollBackward) drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = w),
                size = Size(w, size.height), blendMode = BlendMode.DstIn,
            )
            if (state.canScrollForward) drawRect(
                Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - w, endX = size.width),
                topLeft = Offset(size.width - w, 0f), size = Size(w, size.height), blendMode = BlendMode.DstIn,
            )
        }

/**
 * Icon-Wechsel (Haken ↔ Schloss, Stern, Pfeil): altes Icon blendet aus und schrumpft auf 0,8, das neue kommt umgekehrt, 200 ms.
 * Ohne Weichzeichnen: Blur gibt es erst ab Android 12. „Animationen entfernen“ im System macht den Wechsel sofort.
 */
@Composable
fun <T> IconSwap(target: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) =
    AnimatedContent(
        target, modifier, contentAlignment = Alignment.Center, label = "iconSwap",
        transitionSpec = {
            (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.8f)) togetherWith
                (fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.8f))
        },
    ) { content(it) }
