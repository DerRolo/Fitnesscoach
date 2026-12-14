package de.fitnesscoach.core.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import de.fitnesscoach.data.exercisedb.Exercise
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.core.ui.guarded
import kotlinx.coroutines.delay

/** Fotos (true) oder Muskel-Männchen (false) als Übungsbild – Option „Übungsfotos“. */
val LocalPhotoImages = staticCompositionLocalOf { false }

/**
 * Übungsbild: je nach Option Muskel-Männchen (Standard) oder Foto aus dem lokalen Speicher.
 * animate = große Darstellung (Fotos: Start-/Endposition im Wechsel; Männchen: vorne + hinten).
 * forcePhoto = immer Foto (z. B. Anleitung).
 */
@Composable
fun ExerciseImage(
    exercise: Exercise?, catalog: ExerciseCatalog, modifier: Modifier = Modifier, animate: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop, forcePhoto: Boolean = false,
) {
    val c = Fc.colors
    val figure = !forcePhoto && !LocalPhotoImages.current && exercise != null && exercise.customImage == null &&
        (exercise.primary.isNotEmpty() || exercise.secondary.isNotEmpty())
    if (figure) {
        val ex = exercise!!
        val intensity = remember(ex.id) {
            buildMap { ex.secondary.forEach { put(it, 0.3f) }; ex.primary.forEach { put(it, 1f) } }
        }
        Box(modifier.background(c.card).padding(if (animate) 12.dp else 4.dp), contentAlignment = Alignment.Center) {
            MuscleHeatMap(
                intensity, Modifier.fillMaxSize(),
                sides = if (animate) listOf(BodySide.FRONT, BodySide.BACK) else listOf(bestSide(ex.primary.ifEmpty { ex.secondary })),
            )
        }
        return
    }
    val images = (exercise?.customImage?.let { listOf(java.io.File(it)) } ?: exercise?.images.orEmpty().map { catalog.imageFile(it) })
        .filter { it.exists() }
    // Katalogfotos haben weißen Hintergrund: mit der Fläche multiplizieren, dann verschwindet das Weiß.
    // Im Dunkelmodus liegt das Foto auf einer gedämpft hellen Fläche (dunkel × Foto wäre fast schwarz).
    val catalogPhoto = images.isNotEmpty() && exercise?.customImage == null
    val surface = if (!catalogPhoto) (if (c.isDark) Color(0xFF2A2A2A) else Color(0xFFE4E7EA))
        else if (c.isDark) Color(0xFFC4C9CD) else Color(0xFFE4E7EA)
    val photoFilter = if (catalogPhoto) ColorFilter.tint(surface, BlendMode.Multiply) else null
    Box(modifier.background(surface), contentAlignment = Alignment.Center) {
        if (images.isEmpty()) {
            Icon(Icons.Filled.FitnessCenter, null, tint = c.textDim, modifier = Modifier.size(36.dp))
        } else if (!animate || images.size < 2) {
            AsyncImage(model = images.first(), contentDescription = null, contentScale = contentScale, colorFilter = photoFilter, modifier = Modifier.fillMaxSize())
        } else {
            var idx by remember { mutableIntStateOf(0) }
            LaunchedEffect(exercise?.id) { while (true) { delay(1200); idx = (idx + 1) % images.size } }
            Crossfade(targetState = idx, label = "img") { i ->
                AsyncImage(model = images[i], contentDescription = null, contentScale = contentScale, colorFilter = photoFilter, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** Übungszeile (DESIGN.md): Bild + Muskel-Symbol, Name, Ausrüstung, Zusatzzeile, rechts optional. */
@Composable
fun ExerciseRow(
    exercise: Exercise?,
    catalog: ExerciseCatalog,
    lang: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null,
    done: Boolean = false,
    imageSize: Dp = 84.dp,
    badge: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = Fc.colors
    val click = onClick?.let { guarded(it) }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card)
            .then(if (click != null) Modifier.clickable(onClick = click) else Modifier)
            .padding(Dim.innerPad)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(imageSize)) {
                ExerciseImage(exercise, catalog, Modifier.fillMaxSize().clip(RoundedCornerShape(Dim.cardRadius - Dim.innerPad)))
                if (done) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(Dim.cardRadius - Dim.innerPad)).background(c.accent.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(44.dp))
                    }
                } else if (exercise != null && exercise.primary.isNotEmpty() && (LocalPhotoImages.current || exercise.customImage != null)) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(imageSize * 0.42f)
                            .clip(RoundedCornerShape(10.dp)).background(c.card).border(1.dp, c.hairline, RoundedCornerShape(10.dp)).padding(2.dp)
                    ) {
                        MuscleMap(exercise.primary, emptyList(), Modifier.fillMaxSize(), sides = listOf(bestSide(exercise.primary)))
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (badge != null) SmallBadge(badge)
                Text(exercise?.name(lang) ?: "?", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle ?: Labels.equipment(exercise?.equipment), fontSize = 16.sp, color = c.textDim, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            trailing?.invoke()
        }
        if (detail != null) {
            Text(detail, color = c.textDim, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp, start = 4.dp))
        }
    }
}

@Composable
fun SmallBadge(text: String) {
    val c = Fc.colors
    Text(
        text, color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 2.dp).clip(RoundedCornerShape(6.dp)).background(c.accent.copy(alpha = 0.15f)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

