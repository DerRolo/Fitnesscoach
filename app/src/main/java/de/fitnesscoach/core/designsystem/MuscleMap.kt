package de.fitnesscoach.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Muskel-Männchen (vorne + hinten) mit Intensitätsfärbung.
 * Polygone: siehe MuscleShapes.kt (MIT-Lizenz). Raster je Seite 100 × 220.
 */
enum class BodySide { FRONT, BACK }

/** Zuordnung Polygon-Region → Muskelgruppen der Übungsdatenbank. Erste = Hauptmuskel der Region. */
object MuscleRegions {
    private val MAP: Map<String, List<String>> = mapOf(
        "chest" to listOf("chest"),
        "abs" to listOf("abdominals"),
        "obliques" to listOf("abdominals"),
        "biceps" to listOf("biceps"),
        "triceps" to listOf("triceps"),
        "neck" to listOf("neck"),
        "front_deltoids" to listOf("shoulders"),
        "back_deltoids" to listOf("shoulders"),
        "abductors" to listOf("adductors"),      // Innenseite Oberschenkel (vorne)
        "abductor" to listOf("adductors"),       // Innenseite Oberschenkel (hinten)
        "quadriceps" to listOf("quadriceps"),
        "calves" to listOf("calves"),
        "left_soleus" to listOf("calves"),
        "right_soleus" to listOf("calves"),
        "forearm" to listOf("forearms"),
        "trapezius" to listOf("traps"),
        "upper_back" to listOf("lats", "middle back"),
        "lower_back" to listOf("lower back"),
        "gluteal" to listOf("glutes", "abductors"),
        "hamstring" to listOf("hamstrings"),
    )

    /** Muskelgruppen einer Region (leer = neutral, z. B. Kopf, Knie). */
    fun muscles(region: String): List<String> = MAP[region].orEmpty()

    /** Alle wählbaren Regionen (eine Region kann vorne und hinten vorkommen). */
    val selectable: Set<String> get() = MAP.keys
}

private val cache = HashMap<Shape, Path>()
private fun Shape.path(): Path = cache.getOrPut(this) {
    Path().apply {
        moveTo(points[0], points[1])
        var i = 2
        while (i + 1 < points.size) { lineTo(points[i], points[i + 1]); i += 2 }
        close()
    }
}

private fun Shape.contains(x: Float, y: Float): Boolean {
    var inside = false
    val n = points.size / 2
    var j = n - 1
    for (i in 0 until n) {
        val xi = points[2 * i]; val yi = points[2 * i + 1]
        val xj = points[2 * j]; val yj = points[2 * j + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

/** Region an einer Position im 100×220-Raster (exakter Treffer, sonst nächste Region in der Nähe). */
private fun hitRegion(side: BodySide, x: Float, y: Float): String? {
    val shapes = SHAPES.filter { it.side == side && MuscleRegions.muscles(it.region).isNotEmpty() }
    shapes.firstOrNull { it.contains(x, y) }?.let { return it.region }
    return shapes.minByOrNull { s ->
        var best = Float.MAX_VALUE
        var i = 0
        while (i + 1 < s.points.size) {
            val dx = s.points[i] - x; val dy = s.points[i + 1] - y
            best = minOf(best, dx * dx + dy * dy); i += 2
        }
        best
    }?.takeIf { s ->
        var best = Float.MAX_VALUE
        var i = 0
        while (i + 1 < s.points.size) {
            val dx = s.points[i] - x; val dy = s.points[i + 1] - y
            best = minOf(best, dx * dx + dy * dy); i += 2
        }
        best < 16f
    }?.region
}

/**
 * Muskel-Männchen mit Intensität je Muskelgruppe (0 … 1).
 * @param zoomable Finger-Zoom (Plan-Generator).
 * @param selectedRegion Region, die zusätzlich umrandet wird.
 * @param onTapRegion liefert die getippte Region (siehe [MuscleRegions]).
 */
@Composable
fun MuscleHeatMap(
    intensity: Map<String, Float>,
    modifier: Modifier = Modifier,
    sides: List<BodySide> = listOf(BodySide.FRONT, BodySide.BACK),
    zoomable: Boolean = false,
    selectedRegion: String? = null,
    onTapRegion: ((String) -> Unit)? = null,
) {
    val c = Fc.colors
    val neutral = if (c.isDark) Color(0xFF4A4A4A) else Color(0xFFC4CACF)
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val zoomGesture = Modifier.pointerInput(Unit) {
        // Zwei Finger = zoomen; gezoomt mit einem Finger verschieben. Sonst bleibt Scrollen/Tippen frei.
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var moved = 0f
            do {
                val event = awaitPointerEvent()
                val fingers = event.changes.count { it.pressed }
                val z = event.calculateZoom()
                val p = event.calculatePan()
                moved += p.getDistance()
                if (fingers >= 2 || (zoom > 1f && moved > viewConfiguration.touchSlop)) {
                    zoom = (zoom * z).coerceIn(1f, 4f)
                    pan = if (zoom == 1f) Offset.Zero else pan + p
                    event.changes.forEach { if (it.pressed) it.consume() }
                }
            } while (event.changes.any { it.pressed })
        }
    }
    Box(modifier.clipToBounds().then(if (zoomable) zoomGesture else Modifier)) {
        Row(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y
            },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sides.forEach { side ->
                Canvas(
                    Modifier.weight(1f).aspectRatio(100f / 220f).then(
                        if (onTapRegion != null) Modifier.pointerInput(side, onTapRegion) {
                            detectTapGestures { p ->
                                val s = minOf(size.width / 100f, size.height / 220f)
                                val ox = (size.width - 100f * s) / 2f
                                val oy = (size.height - 220f * s) / 2f
                                hitRegion(side, (p.x - ox) / s, (p.y - oy) / s)?.let(onTapRegion)
                            }
                        } else Modifier
                    )
                ) {
                    val s = minOf(size.width / 100f, size.height / 220f)
                    val ox = (size.width - 100f * s) / 2f
                    val oy = (size.height - 220f * s) / 2f
                    withTransform({ translate(ox, oy); scale(s, s, Offset.Zero) }) {
                    SHAPES.filter { it.side == side }.forEach { shape ->
                        val muscles = MuscleRegions.muscles(shape.region)
                        val level = muscles.maxOfOrNull { intensity[it] ?: 0f } ?: 0f
                        val col = when {
                            muscles.isEmpty() -> neutral
                            level <= 0f -> c.muscleOff
                            else -> lerp(c.muscleHelper, c.muscleTarget, level.coerceIn(0f, 1f))
                        }
                        drawPath(shape.path(), col)
                        if (shape.region == selectedRegion) drawPath(shape.path(), c.text, style = Stroke(width = 1.2f))
                    }
                    }
                }
            }
        }
    }
}

/**
 * Einfache Variante: Zielmuskeln (voll) und Hilfsmuskeln (gedämpft).
 * @param onTap liefert die Hauptmuskelgruppe der getippten Region.
 */
@Composable
fun MuscleMap(
    target: Collection<String>,
    helper: Collection<String> = emptyList(),
    modifier: Modifier = Modifier,
    sides: List<BodySide> = listOf(BodySide.FRONT, BodySide.BACK),
    onTap: ((String) -> Unit)? = null,
) {
    val intensity = remember(target, helper) {
        buildMap {
            helper.forEach { put(it, 0.25f) }
            target.forEach { put(it, 1f) }
        }
    }
    MuscleHeatMap(
        intensity, modifier, sides,
        onTapRegion = onTap?.let { cb -> { r: String -> MuscleRegions.muscles(r).firstOrNull()?.let(cb) } },
    )
}

/**
 * Intensität je Muskelgruppe aus (Muskeln, Sätze): Zielmuskel zählt voll, Hilfsmuskel halb.
 * Ergebnis normiert auf den stärksten Muskel = 1.
 */
fun muscleLoad(items: List<Triple<List<String>, List<String>, Int>>): Map<String, Float> {
    val raw = HashMap<String, Float>()
    items.forEach { (primary, secondary, sets) ->
        val n = sets.coerceAtLeast(1).toFloat()
        primary.forEach { raw[it] = (raw[it] ?: 0f) + n }
        secondary.forEach { raw[it] = (raw[it] ?: 0f) + n * 0.5f }
    }
    val max = raw.values.maxOrNull() ?: return emptyMap()
    return raw.mapValues { (it.value / max).coerceIn(0.15f, 1f) }
}

/** Welche Seite zeigt die Zielmuskeln am besten (für kleine Symbole)? */
fun bestSide(primary: Collection<String>): BodySide {
    fun count(side: BodySide) = SHAPES.count { it.side == side && MuscleRegions.muscles(it.region).any { m -> m in primary } }
    return if (count(BodySide.BACK) > count(BodySide.FRONT)) BodySide.BACK else BodySide.FRONT
}
