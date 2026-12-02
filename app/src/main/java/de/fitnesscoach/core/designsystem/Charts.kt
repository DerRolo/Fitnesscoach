package de.fitnesscoach.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

data class ChartPoint(val x: Long, val y: Double, val highlight: Boolean = false, val dim: Boolean = false)

/**
 * Einheitliches Liniendiagramm der App (AI_RULES §2): X = Datum, Y = Wert.
 * [target] zeichnet eine gestrichelte Ziellinie (z. B. Zielgewicht).
 */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier.fillMaxWidth().height(240.dp),
    target: Double? = null,
    yFormat: (Double) -> String = { "%.0f".format(it) },
    onTap: ((Int) -> Unit)? = null,
) {
    val c = Fc.colors
    val tm = rememberTextMeasurer()
    val df = SimpleDateFormat("dd.MM.", Locale.getDefault())
    val labelStyle = TextStyle(color = c.textDim, fontSize = 11.sp)
    Canvas(
        modifier.then(
            if (onTap != null && points.isNotEmpty()) Modifier.pointerInput(points) {
                detectTapGestures { p ->
                    val left = 48.dp.toPx(); val right = size.width - 12.dp.toPx()
                    val minX = points.minOf { it.x }; val maxX = points.maxOf { it.x }
                    val spanX = max(1L, maxX - minX).toFloat()
                    val idx = points.indices.minByOrNull { i ->
                        val px = if (points.size == 1) (left + right) / 2 else left + (points[i].x - minX) / spanX * (right - left)
                        abs(px - p.x)
                    }
                    if (idx != null) onTap(idx)
                }
            } else Modifier
        )
    ) {
        val left = 48.dp.toPx(); val right = size.width - 12.dp.toPx()
        val top = 12.dp.toPx(); val bottom = size.height - 24.dp.toPx()
        if (points.isEmpty()) return@Canvas
        val ys = points.map { it.y } + listOfNotNull(target)
        var minY = ys.min(); var maxY = ys.max()
        if (maxY - minY < 1e-6) { minY -= 1; maxY += 1 }
        val pad = (maxY - minY) * 0.1
        minY -= pad; maxY += pad
        val minX = points.minOf { it.x }; val maxX = points.maxOf { it.x }
        val spanX = max(1L, maxX - minX).toFloat()
        fun px(x: Long) = if (points.size == 1) (left + right) / 2 else left + (x - minX) / spanX * (right - left)
        fun py(y: Double) = (bottom - (y - minY) / (maxY - minY) * (bottom - top)).toFloat()

        // Gitter + Y-Beschriftung
        repeat(4) { i ->
            val v = minY + (maxY - minY) * i / 3
            val y = py(v)
            drawLine(c.field, Offset(left, y), Offset(right, y), 1.dp.toPx())
            drawText(tm, yFormat(v), Offset(0f, y - 8.dp.toPx()), labelStyle)
        }
        // X-Beschriftung: erstes, mittleres, letztes Datum
        listOf(minX, (minX + maxX) / 2, maxX).distinct().forEach { x ->
            val t = df.format(Date(x))
            drawText(tm, t, Offset((px(x) - 16.dp.toPx()).coerceIn(left - 10f, right - 40.dp.toPx()), bottom + 6.dp.toPx()), labelStyle)
        }
        target?.let { tv ->
            drawLine(c.positive, Offset(left, py(tv)), Offset(right, py(tv)), 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(px(p.x), py(p.y)) else path.lineTo(px(p.x), py(p.y)) }
        drawPath(path, c.accent, style = Stroke(3.dp.toPx()))
        points.forEach { p ->
            val o = Offset(px(p.x), py(p.y))
            drawCircle(if (p.dim) c.textDim else c.accent, if (p.highlight) 7.dp.toPx() else 4.5.dp.toPx(), o)
            if (p.highlight) drawCircle(Color(0xFFFFC107), 3.dp.toPx(), o)
        }
    }
}

/** Einfaches Balkendiagramm (Wochenübersicht). */
@Composable
fun BarChart(values: List<Double>, labels: List<String>, modifier: Modifier = Modifier.fillMaxWidth().height(180.dp), valueFormat: (Double) -> String = { "%.0f".format(it) }) {
    val c = Fc.colors
    val tm = rememberTextMeasurer()
    val style = TextStyle(color = c.textDim, fontSize = 10.sp)
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val bottom = size.height - 20.dp.toPx()
        val top = 16.dp.toPx()
        val maxV = values.max().coerceAtLeast(1e-6)
        val slot = size.width / values.size
        values.forEachIndexed { i, v ->
            val h = ((v / maxV) * (bottom - top)).toFloat()
            val x = i * slot + slot * 0.18f
            drawRoundRect(
                if (i == values.lastIndex) c.accent else c.accent.copy(alpha = 0.5f),
                Offset(x, bottom - h), Size(slot * 0.64f, h.coerceAtLeast(2f)),
                androidx.compose.ui.geometry.CornerRadius(6f, 6f),
            )
            if (v > 0 && values.size <= 12) drawText(tm, valueFormat(v), Offset(x, (bottom - h - 14.dp.toPx()).coerceAtLeast(0f)), style)
            labels.getOrNull(i)?.let { if (values.size <= 12 || i % 2 == 0) drawText(tm, it, Offset(x, bottom + 4.dp.toPx()), style) }
        }
    }
}

/** Waagerechte Balken (z. B. Muskelverteilung). */
@Composable
fun HBar(fraction: Float, modifier: Modifier = Modifier.fillMaxWidth().height(14.dp)) {
    val c = Fc.colors
    Canvas(modifier) {
        drawRoundRect(c.field, Offset.Zero, size, androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2))
        drawRoundRect(c.accent, Offset.Zero, Size(size.width * fraction.coerceIn(0f, 1f), size.height), androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2))
    }
}
