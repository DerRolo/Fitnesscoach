package de.fitnesscoach.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fitnesscoach.core.settings.ThemeMode

/** Design-Tokens (docs/DESIGN.md). Features nutzen nur diese Werte. */
@Immutable
data class FcColors(
    val background: Color,
    val card: Color,
    val field: Color,
    val accent: Color,
    val onAccent: Color,
    val positive: Color,
    val onPositive: Color,
    val danger: Color,
    val onDanger: Color,
    /** Dialoge/Menüs: eine Stufe heller als Karten (Tiefe im Dunkelmodus über Flächen statt Schatten). */
    val raised: Color,
    /** Feine Rahmen/Trennlinien: halbtransparent, passt auf jede Fläche. */
    val hairline: Color,
    val text: Color,
    val textDim: Color,
    val muscleTarget: Color,
    val muscleHelper: Color,
    val muscleOff: Color,
    val isDark: Boolean,
)

private val DarkFc = FcColors(
    background = Color(0xFF0B0B0B), card = Color(0xFF1E1E1E), field = Color(0xFF2C2C2C),
    accent = Color(0xFF5FD0DC), onAccent = Color(0xFF06262A), positive = Color(0xFF22C55E),
    onPositive = Color(0xFF052E16), danger = Color(0xFFE5737F), onDanger = Color(0xFF2A0A0E),
    raised = Color(0xFF262626), hairline = Color.White.copy(alpha = 0.10f), text = Color(0xFFF2F2F2), textDim = Color(0xFF9A9A9A),
    muscleTarget = Color(0xFF5FD0DC), muscleHelper = Color(0xFF3B7F87), muscleOff = Color(0xFF3A3A3A),
    isDark = true,
)

private val LightFc = FcColors(
    background = Color(0xFFF4F5F6), card = Color(0xFFFFFFFF), field = Color(0xFFE9ECEE),
    accent = Color(0xFF15737D), onAccent = Color(0xFFFFFFFF), positive = Color(0xFF15803D),
    onPositive = Color(0xFFFFFFFF), danger = Color(0xFFB8323F), onDanger = Color(0xFFFFFFFF),
    raised = Color(0xFFFFFFFF), hairline = Color.Black.copy(alpha = 0.10f),
    text = Color(0xFF111111), textDim = Color(0xFF636363),
    muscleTarget = Color(0xFF1FA3B2), muscleHelper = Color(0xFF8FD3DB), muscleOff = Color(0xFFD5D9DC),
    isDark = false,
)

object Dim {
    val touch = 56.dp
    val primaryButton = 64.dp
    val cardRadius = 24.dp
    val fieldRadius = 16.dp
    val pad = 16.dp
    val gap = 12.dp
    /** Innenabstand kleiner Karten (Übungszeile); innerer Radius = cardRadius - innerPad. */
    val innerPad = 12.dp
}

val LocalFc = staticCompositionLocalOf { DarkFc }

object Fc {
    val colors: FcColors @Composable get() = LocalFc.current
}

@Composable
fun FitnessTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val fc = if (dark) DarkFc else LightFc
    val scheme = if (dark) darkColorScheme(
        primary = fc.accent, onPrimary = fc.onAccent, background = fc.background, surface = fc.card,
        surfaceVariant = fc.field, onBackground = fc.text, onSurface = fc.text, onSurfaceVariant = fc.textDim,
        error = fc.danger, secondary = fc.accent, surfaceContainer = fc.card, surfaceContainerHigh = fc.field,
    ) else lightColorScheme(
        primary = fc.accent, onPrimary = fc.onAccent, background = fc.background, surface = fc.card,
        surfaceVariant = fc.field, onBackground = fc.text, onSurface = fc.text, onSurfaceVariant = fc.textDim,
        error = fc.danger, secondary = fc.accent, surfaceContainer = fc.card, surfaceContainerHigh = fc.field,
    )
    val typo = Typography(
        headlineLarge = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold),
        headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 17.sp),
        bodyMedium = TextStyle(fontSize = 15.sp),
        labelLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    )
    CompositionLocalProvider(LocalFc provides fc) {
        MaterialTheme(
            colorScheme = scheme, typography = typo,
            shapes = Shapes(
                small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(Dim.fieldRadius),
                large = RoundedCornerShape(Dim.cardRadius), extraLarge = RoundedCornerShape(28.dp),
            ),
            content = content,
        )
    }
}
