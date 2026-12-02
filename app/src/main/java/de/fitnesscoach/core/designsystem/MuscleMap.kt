package de.fitnesscoach.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Eigene, vereinfachte Muskelkarte (vorne + hinten). Koordinaten in einem 100 × 200 Raster je Seite.
 * Eine Fläche pro Muskelgruppe der Übungsdatenbank.
 */
enum class BodySide { FRONT, BACK }

private data class Region(val muscle: String, val side: BodySide, val cx: Float, val cy: Float, val rx: Float, val ry: Float)

private val REGIONS: List<Region> = buildList {
    fun both(m: String, s: BodySide, dx: Float, cy: Float, rx: Float, ry: Float) {
        add(Region(m, s, 50 - dx, cy, rx, ry)); add(Region(m, s, 50 + dx, cy, rx, ry))
    }
    // vorne
    add(Region("neck", BodySide.FRONT, 50f, 30f, 5f, 4f))
    both("shoulders", BodySide.FRONT, 19f, 42f, 7f, 7f)
    both("chest", BodySide.FRONT, 8.5f, 50f, 8f, 7f)
    add(Region("abdominals", BodySide.FRONT, 50f, 78f, 8f, 17f))
    both("biceps", BodySide.FRONT, 25f, 60f, 4.5f, 9f)
    both("forearms", BodySide.FRONT, 29f, 83f, 4f, 10f)
    both("abductors", BodySide.FRONT, 15f, 104f, 4f, 7f)
    both("adductors", BodySide.FRONT, 4f, 116f, 3.5f, 9f)
    both("quadriceps", BodySide.FRONT, 10f, 128f, 6.5f, 19f)
    both("calves", BodySide.FRONT, 10f, 168f, 4.5f, 13f)
    // hinten
    add(Region("neck", BodySide.BACK, 50f, 30f, 5f, 4f))
    both("traps", BodySide.BACK, 7f, 38f, 8f, 6f)
    both("shoulders", BodySide.BACK, 19f, 42f, 7f, 7f)
    add(Region("middle back", BodySide.BACK, 50f, 54f, 7f, 8f))
    both("lats", BodySide.BACK, 11f, 64f, 6f, 13f)
    add(Region("lower back", BodySide.BACK, 50f, 86f, 7f, 8f))
    both("triceps", BodySide.BACK, 25f, 60f, 4.5f, 9f)
    both("forearms", BodySide.BACK, 29f, 83f, 4f, 10f)
    both("glutes", BodySide.BACK, 8f, 104f, 8f, 8f)
    both("hamstrings", BodySide.BACK, 10f, 132f, 6.5f, 17f)
    both("calves", BodySide.BACK, 10f, 168f, 5f, 13f)
}

private fun DrawScope.body(scale: Float, ox: Float, color: Color) {
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) = drawRoundRect(
        color, topLeft = Offset(ox + x * scale, y * scale), size = Size(w * scale, h * scale),
        cornerRadius = CornerRadius(r * scale, r * scale),
    )
    drawCircle(color, radius = 9f * scale, center = Offset(ox + 50f * scale, 14f * scale))
    rr(44f, 24f, 12f, 10f, 3f)          // Hals
    rr(30f, 34f, 40f, 66f, 10f)         // Rumpf
    rr(19f, 36f, 11f, 30f, 5f); rr(70f, 36f, 11f, 30f, 5f)     // Oberarme
    rr(22f, 70f, 10f, 28f, 5f); rr(68f, 70f, 10f, 28f, 5f)     // Unterarme
    drawCircle(color, 4.5f * scale, Offset(ox + 27f * scale, 102f * scale)); drawCircle(color, 4.5f * scale, Offset(ox + 73f * scale, 102f * scale))
    rr(32f, 96f, 36f, 16f, 7f)          // Becken
    rr(32f, 106f, 16f, 44f, 7f); rr(52f, 106f, 16f, 44f, 7f)   // Oberschenkel
    rr(34f, 152f, 12f, 34f, 6f); rr(54f, 152f, 12f, 34f, 6f)   // Unterschenkel
    rr(33f, 186f, 13f, 6f, 3f); rr(54f, 186f, 13f, 6f, 3f)     // Füße
}

/**
 * @param target Zielmuskeln (hell), [helper] Hilfsmuskeln (gedämpft).
 * @param onTap bei Bearbeitung: liefert den getippten Muskel.
 */
@Composable
fun MuscleMap(
    target: Collection<String>,
    helper: Collection<String> = emptyList(),
    modifier: Modifier = Modifier,
    sides: List<BodySide> = listOf(BodySide.FRONT, BodySide.BACK),
    onTap: ((String) -> Unit)? = null,
) {
    val c = Fc.colors
    val base = if (c.isDark) Color(0xFF2A2A2A) else Color(0xFFDADDE0)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        sides.forEach { side ->
            Canvas(
                Modifier.weight(1f).aspectRatio(0.5f).then(
                    if (onTap != null) Modifier.pointerInput(side) {
                        detectTapGestures { p ->
                            val scale = size.height / 200f
                            val ox = (size.width - 100f * scale) / 2f
                            val x = (p.x - ox) / scale
                            val y = p.y / scale
                            REGIONS.filter { it.side == side }.minByOrNull { r ->
                                val dx = (x - r.cx) / r.rx; val dy = (y - r.cy) / r.ry
                                dx * dx + dy * dy
                            }?.let { r ->
                                val dx = (x - r.cx) / r.rx; val dy = (y - r.cy) / r.ry
                                if (dx * dx + dy * dy < 2.5f) onTap(r.muscle)
                            }
                        }
                    } else Modifier
                )
            ) {
                val scale = size.height / 200f
                val ox = (size.width - 100f * scale) / 2f
                body(scale, ox, base)
                REGIONS.filter { it.side == side }.forEach { r ->
                    val col = when (r.muscle) {
                        in target -> c.muscleTarget
                        in helper -> c.muscleHelper
                        else -> c.muscleOff
                    }
                    drawOval(
                        col, topLeft = Offset(ox + (r.cx - r.rx) * scale, (r.cy - r.ry) * scale),
                        size = Size(2 * r.rx * scale, 2 * r.ry * scale),
                    )
                }
            }
        }
    }
}

/** Welche Seite zeigt die Zielmuskeln am besten (für kleine Symbole)? */
fun bestSide(primary: Collection<String>): BodySide {
    val front = REGIONS.filter { it.side == BodySide.FRONT && it.muscle in primary }.size
    val back = REGIONS.filter { it.side == BodySide.BACK && it.muscle in primary }.size
    return if (back > front) BodySide.BACK else BodySide.FRONT
}
