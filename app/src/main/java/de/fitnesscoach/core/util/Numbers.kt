package de.fitnesscoach.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Zahlen-Eingabe: Komma UND Punkt werden als Dezimaltrenner akzeptiert. */
object NumberParser {
    fun parseDouble(text: String): Double? {
        val t = text.trim().replace(" ", "").replace(',', '.')
        if (t.isEmpty()) return null
        // "12." oder ".5" tolerieren
        val fixed = when {
            t == "." -> return null
            t.endsWith(".") -> t.dropLast(1)
            t.startsWith(".") -> "0$t"
            else -> t
        }
        return fixed.toDoubleOrNull()
    }

    fun parseInt(text: String): Int? = parseDouble(text)?.let { it.roundToLong().toInt() }
}

/** Einheiten: intern immer kg. */
object Units {
    const val KG_PER_LB = 0.45359237
    fun lbToKg(lb: Double) = lb * KG_PER_LB
    fun kgToLb(kg: Double) = kg / KG_PER_LB
}

enum class WeightUnit { KG, LBS }

object Fmt {
    private fun symbols(lang: String) = DecimalFormatSymbols(if (lang == "de") Locale.GERMANY else Locale.US)

    /** 35 → "35", 32.5 → "32,5", 32.25 → "32,25" */
    fun num(v: Double, lang: String): String {
        val df = DecimalFormat("0.##", symbols(lang))
        return df.format(if (abs(v) < 0.005) 0.0 else v)
    }

    /** immer eine Nachkommastelle: "35,0" */
    fun num1(v: Double, lang: String): String = DecimalFormat("0.0", symbols(lang)).format(v)

    /** große Zahlen mit Tausenderpunkt: 12.345 */
    fun big(v: Double, lang: String): String = DecimalFormat("#,##0", symbols(lang)).format(v)

    fun duration(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return "%02d:%02d:%02d".format(h, m, s)
    }

    fun mmss(sec: Long): String {
        val s = sec.coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
}
