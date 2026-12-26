package de.fitnesscoach.feature.recap

import android.content.Context
import de.fitnesscoach.R
import de.fitnesscoach.domain.RecapPeriod
import de.fitnesscoach.domain.RecapRange
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Überschrift eines Zeitraums, z. B. „Dezember 2026“, „Q4 2026“, „2. Halbjahr 2026“ oder „2026“. */
fun recapTitle(ctx: Context, period: RecapPeriod, r: RecapRange, lang: String): String {
    val locale = if (lang == "de") Locale.GERMANY else Locale.US
    return when (period) {
        RecapPeriod.MONTH -> r.start.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
        RecapPeriod.QUARTER -> ctx.getString(R.string.recap_quarter, (r.start.monthValue - 1) / 3 + 1, r.start.year)
        RecapPeriod.HALF -> ctx.getString(R.string.recap_half, (r.start.monthValue - 1) / 6 + 1, r.start.year)
        RecapPeriod.YEAR -> r.start.year.toString()
    }
}
