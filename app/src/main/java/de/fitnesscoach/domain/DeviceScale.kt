package de.fitnesscoach.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/** Gerätestufen ↔ kg (SPEC 9.5). Tabelle hat Vorrang, sonst lineare Regel. */
object DeviceScale {
    fun parse(levels: String): Map<Int, Double> = levels.split(';').mapNotNull { p ->
        val kv = p.split(':')
        if (kv.size == 2) {
            val l = kv[0].trim().toIntOrNull()
            val kg = kv[1].trim().replace(',', '.').toDoubleOrNull()
            if (l != null && kg != null) l to kg else null
        } else null
    }.toMap()

    fun format(m: Map<Int, Double>): String = m.toSortedMap().entries.joinToString(";") { "${it.key}:${it.value}" }

    fun kgFor(level: Double, startKg: Double, stepKg: Double, table: Map<Int, Double>): Double {
        val l = level.roundToInt()
        table[l]?.let { return it }
        if (table.size >= 2) {
            // zwischen bekannten Punkten linear interpolieren
            val keys = table.keys.sorted()
            val lo = keys.lastOrNull { it <= l }
            val hi = keys.firstOrNull { it >= l }
            if (lo != null && hi != null && lo != hi) {
                val a = table.getValue(lo); val b = table.getValue(hi)
                return a + (b - a) * (l - lo) / (hi - lo)
            }
        }
        return startKg + l * stepKg
    }

    /** Nächstliegende Stufe für ein Zielgewicht. */
    fun levelFor(kg: Double, startKg: Double, stepKg: Double, table: Map<Int, Double>, maxLevel: Int = 40): Int =
        (0..maxLevel).minByOrNull { abs(kgFor(it.toDouble(), startKg, stepKg, table) - kg) } ?: 0
}

/**
 * Was ein Gerät im Studio hergibt: Bereich und Schrittweite (SPEC 9.5).
 * [levelKgs] = alle möglichen kg-Werte, wenn das Gerät in Stufen eingestellt wird.
 */
data class WeightGrid(val step: Double, val min: Double? = null, val max: Double? = null, val levelKgs: List<Double> = emptyList()) {
    /** Nächster tatsächlich einstellbarer Wert. */
    fun snap(kg: Double): Double {
        if (kg <= 0.0 && (min == null || min <= 0.0)) return 0.0
        if (levelKgs.isNotEmpty()) return levelKgs.minByOrNull { abs(it - kg) } ?: kg
        val base = min ?: 0.0
        val s = if (step > 0) step else 1.0
        var v = base + ((kg - base) / s).let { kotlin.math.round(it) } * s
        if (min != null) v = maxOf(v, min)
        if (max != null) v = minOf(v, max)
        return (v * 1000).roundToInt() / 1000.0
    }
}
