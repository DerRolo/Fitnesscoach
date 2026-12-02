package de.fitnesscoach.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import de.fitnesscoach.core.settings.Background

/** Eigene, gezeichnete Fitness-Hintergründe (keine fremden Bilder, SPEC 15). Dezent, damit Text lesbar bleibt. */
@Composable
fun FitnessBackground(bg: Background, modifier: Modifier = Modifier.fillMaxSize()) {
    if (bg == Background.NONE) return
    val c = Fc.colors
    Canvas(modifier) {
        val a = if (c.isDark) 1f else 0.55f
        when (bg) {
            Background.PULSE -> pulse(c.accent, a)
            Background.STEEL -> steel(a, c.isDark)
            Background.SUNRISE -> sunrise(a)
            Background.FOREST -> forest(a)
            Background.NONE -> Unit
        }
    }
}

private fun DrawScope.pulse(accent: Color, a: Float) {
    drawRect(Brush.radialGradient(listOf(accent.copy(alpha = 0.28f * a), Color.Transparent), Offset(size.width * 0.85f, size.height * 0.1f), size.width * 0.9f))
    drawRect(Brush.radialGradient(listOf(Color(0xFF7C4DFF).copy(alpha = 0.18f * a), Color.Transparent), Offset(0f, size.height * 0.9f), size.width))
    val y = size.height * 0.32f
    val p = Path().apply {
        moveTo(0f, y)
        val w = size.width
        lineTo(w * 0.30f, y); lineTo(w * 0.36f, y - 60f); lineTo(w * 0.42f, y + 90f); lineTo(w * 0.48f, y - 140f)
        lineTo(w * 0.54f, y + 40f); lineTo(w * 0.58f, y); lineTo(w, y)
    }
    drawPath(p, accent.copy(alpha = 0.22f * a), style = Stroke(width = 6f))
}

private fun DrawScope.steel(a: Float, dark: Boolean) {
    val base = if (dark) Color(0xFF2B3440) else Color(0xFFB8C4CF)
    drawRect(Brush.linearGradient(listOf(base.copy(alpha = 0.55f * a), Color.Transparent, base.copy(alpha = 0.35f * a)), Offset.Zero, Offset(size.width, size.height)))
    // Hantelscheiben-Kreise
    listOf(Offset(size.width * 0.9f, size.height * 0.15f) to 220f, Offset(size.width * 0.05f, size.height * 0.75f) to 300f).forEach { (o, r) ->
        drawCircle(base.copy(alpha = 0.35f * a), r, o, style = Stroke(40f))
        drawCircle(base.copy(alpha = 0.25f * a), r * 0.35f, o, style = Stroke(18f))
    }
}

private fun DrawScope.sunrise(a: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFFF7A45).copy(alpha = 0.30f * a), Color(0xFFFFC371).copy(alpha = 0.10f * a), Color.Transparent)))
    drawCircle(Color(0xFFFFB347).copy(alpha = 0.25f * a), size.width * 0.35f, Offset(size.width * 0.5f, size.height * 0.05f))
}

private fun DrawScope.forest(a: Float) {
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF1B5E20).copy(alpha = 0.30f * a))))
    val h = size.height
    val w = size.width
    val m = Path().apply {
        moveTo(0f, h); lineTo(0f, h * 0.78f); lineTo(w * 0.25f, h * 0.62f); lineTo(w * 0.45f, h * 0.74f)
        lineTo(w * 0.7f, h * 0.55f); lineTo(w, h * 0.72f); lineTo(w, h); close()
    }
    drawPath(m, Color(0xFF2E7D32).copy(alpha = 0.25f * a))
    drawRect(Color.Transparent, Offset.Zero, Size(0f, 0f))
}
