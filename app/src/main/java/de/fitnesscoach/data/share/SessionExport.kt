package de.fitnesscoach.data.share

import android.content.Context
import android.net.Uri
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.db.SessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Ein einzelnes Training als TCX-Datei. Strava und Garmin Connect können diese Datei importieren
 * (Strava: Hochladen im Web, Garmin Connect: Import im Web). Die App lädt nichts selbst hoch.
 * Enthalten sind Startzeit, Dauer, Ø- und Max-Puls. Einzelne Sätze stehen nicht drin.
 */
class SessionExport(private val context: Context, db: AppDatabase) {
    private val dao = db.dao()

    /** TCX-Inhalt für ein Training, null wenn es das Training nicht (mehr) gibt. */
    suspend fun build(sessionId: String): String? = dao.sessionOnce(sessionId)?.let { toTcx(it) }

    /** Schreibt das Training in die vom Nutzer gewählte Datei. */
    suspend fun writeTcx(sessionId: String, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val xml = build(sessionId) ?: return@withContext false
        context.contentResolver.openOutputStream(uri)?.use { it.write(xml.toByteArray(Charsets.UTF_8)) } != null
    }

    companion object {
        fun toTcx(s: SessionEntity): String {
            val utc = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val start = utc.format(Date(s.startedAt))
            // Aktive Zeit bevorzugen (Pausen raus), sonst Gesamtdauer; mindestens eine Minute
            val rawMillis = if (s.activeMillis > 0) s.activeMillis else (s.endedAt ?: s.startedAt) - s.startedAt
            val seconds = rawMillis.coerceAtLeast(60_000L) / 1000
            val hr = buildString {
                s.avgHr?.let { append("        <AverageHeartRateBpm><Value>$it</Value></AverageHeartRateBpm>\n") }
                s.maxHr?.let { append("        <MaximumHeartRateBpm><Value>$it</Value></MaximumHeartRateBpm>\n") }
            }
            return buildString {
                append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
                append("<TrainingCenterDatabase xmlns=\"http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2\">\n")
                append("  <Activities>\n")
                append("    <Activity Sport=\"Other\">\n")
                append("      <Id>$start</Id>\n")
                append("      <Lap StartTime=\"$start\">\n")
                append("        <TotalTimeSeconds>$seconds</TotalTimeSeconds>\n")
                append("        <DistanceMeters>0</DistanceMeters>\n")
                append("        <Calories>0</Calories>\n")
                append(hr)
                append("        <Intensity>Active</Intensity>\n")
                append("        <TriggerMethod>Manual</TriggerMethod>\n")
                append("      </Lap>\n")
                append("      <Notes>${escape(s.planName)}</Notes>\n")
                append("    </Activity>\n")
                append("  </Activities>\n")
                append("</TrainingCenterDatabase>\n")
            }
        }

        private fun escape(x: String) = x.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    }
}
