package de.fitnesscoach.feature.exercises

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import de.fitnesscoach.core.designsystem.Fc

/** Eigene, einfache Geräte-Piktogramme (keine fremden Grafiken). */
@Composable
fun EquipmentIcon(key: String, modifier: Modifier = Modifier.fillMaxSize()) {
    val col = Fc.colors.text
    val acc = Fc.colors.accent
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.06f)
        fun plate(x: Float, ph: Float) = drawRoundRect(acc, Offset(x, (h - ph) / 2), Size(w * 0.1f, ph), CornerRadius(w * 0.03f))
        when (key) {
            "barbell", "e-z curl bar" -> {
                drawLine(col, Offset(w * 0.05f, h / 2), Offset(w * 0.95f, h / 2 + if (key == "e-z curl bar") 0f else 0f), w * 0.05f)
                plate(w * 0.15f, h * 0.55f); plate(w * 0.75f, h * 0.55f)
            }
            "dumbbell" -> {
                drawLine(col, Offset(w * 0.25f, h / 2), Offset(w * 0.75f, h / 2), w * 0.07f)
                plate(w * 0.2f, h * 0.45f); plate(w * 0.7f, h * 0.45f)
            }
            "kettlebells" -> {
                drawCircle(acc, w * 0.28f, Offset(w / 2, h * 0.62f))
                drawArc(col, 200f, 140f, false, Offset(w * 0.3f, h * 0.12f), Size(w * 0.4f, h * 0.4f), style = s)
            }
            "cable" -> {
                drawRect(col, Offset(w * 0.2f, h * 0.08f), Size(w * 0.6f, h * 0.84f), style = s)
                drawLine(acc, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.7f), w * 0.04f)
                drawCircle(acc, w * 0.08f, Offset(w * 0.5f, h * 0.74f))
            }
            "machine" -> {
                drawRect(col, Offset(w * 0.15f, h * 0.1f), Size(w * 0.25f, h * 0.8f), style = s)
                drawRoundRect(acc, Offset(w * 0.45f, h * 0.55f), Size(w * 0.4f, h * 0.12f), CornerRadius(w * 0.04f))
                drawRoundRect(acc, Offset(w * 0.45f, h * 0.2f), Size(w * 0.1f, h * 0.35f), CornerRadius(w * 0.04f))
            }
            "bands" -> drawOval(acc, Offset(w * 0.15f, h * 0.25f), Size(w * 0.7f, h * 0.5f), style = s)
            "medicine ball", "exercise ball" -> drawCircle(acc, w * 0.35f, Offset(w / 2, h / 2), style = if (key == "medicine ball") androidx.compose.ui.graphics.drawscope.Fill else s)
            "foam roll" -> drawRoundRect(acc, Offset(w * 0.1f, h * 0.35f), Size(w * 0.8f, h * 0.3f), CornerRadius(h * 0.15f))
            "body only" -> {
                drawCircle(col, w * 0.1f, Offset(w / 2, h * 0.18f))
                drawLine(acc, Offset(w / 2, h * 0.3f), Offset(w / 2, h * 0.62f), w * 0.08f)
                drawLine(acc, Offset(w * 0.25f, h * 0.4f), Offset(w * 0.75f, h * 0.4f), w * 0.06f)
                drawLine(acc, Offset(w / 2, h * 0.62f), Offset(w * 0.32f, h * 0.92f), w * 0.07f)
                drawLine(acc, Offset(w / 2, h * 0.62f), Offset(w * 0.68f, h * 0.92f), w * 0.07f)
            }
            else -> drawCircle(col, w * 0.08f, Offset(w / 2, h / 2))
        }
    }
}
