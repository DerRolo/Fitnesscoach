package de.fitnesscoach.feature.recap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Inhalt der Teilen-Karte (bereits übersetzt und formatiert). */
data class RecapCard(
    val title: String,
    val stats: List<Pair<String, String>>,   // (Wert, Beschriftung)
    val lines: List<String>,
    val footer: String,
)

/** Zeichnet die Teilen-Karte als PNG in den Cache und gibt eine teilbare Uri zurück. */
object RecapImage {
    private const val W = 1080
    private const val H = 1440
    private const val BG = "#0B1A1D"
    private const val ACCENT = "#5FD0DC"
    private const val TEXT = "#E6FBFF"
    private const val DIM = "#8FA5A8"

    fun save(ctx: Context, card: RecapCard): android.net.Uri {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawColor(Color.parseColor(BG))

        fun paint(size: Float, color: String, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = Color.parseColor(color)
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        var y = 160f
        cv.drawText("FITNESSCOACH", 80f, y, paint(40f, ACCENT, true))
        y += 130f
        cv.drawText(card.title, 80f, y, paint(96f, TEXT, true))
        y += 140f
        card.stats.forEach { (value, label) ->
            cv.drawText(value, 80f, y, paint(110f, TEXT, true))
            y += 56f
            cv.drawText(label, 84f, y, paint(38f, DIM))
            y += 96f
        }
        y += 20f
        card.lines.forEach { line ->
            cv.drawText(line, 80f, y, paint(46f, ACCENT, true))
            y += 80f
        }
        cv.drawText(card.footer, 80f, H - 90f, paint(34f, DIM))

        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "rueckblick.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    }
}
