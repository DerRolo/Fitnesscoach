package de.fitnesscoach.data.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import de.fitnesscoach.core.util.newId
import de.fitnesscoach.core.util.now
import de.fitnesscoach.data.db.AppDatabase
import de.fitnesscoach.data.db.CustomExerciseEntity
import de.fitnesscoach.data.db.PlanEntity
import de.fitnesscoach.data.db.PlanExerciseEntity
import de.fitnesscoach.data.db.SessionStatus
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Austauschformat für einen einzelnen Plan (SPEC 13.4) – enthält keine Trainingsdaten. */
@Serializable
data class SharedPlan(
    val format: String = FORMAT,
    val version: Int = 1,
    val name: String,
    val goal: String,
    val exercises: List<SharedPlanExercise>,
    /** eigene Übungen des Plans (ohne Foto) */
    val customExercises: List<CustomExerciseEntity> = emptyList(),
    /** eigene Plan-Ausrüstung (leer = wie Studio) */
    val equipment: String = "",
) {
    companion object { const val FORMAT = "fitnesscoach-plan" }
}

@Serializable
data class SharedPlanExercise(
    val exerciseId: String,
    val sets: Int,
    val repMin: Int,
    val repMax: Int,
    val restSec: Int,
    val warmupSets: Int = 0,
    val inputUnit: String = "KG",
    val weightHint: String = "",
    val note: String = "",
)

class PlanFormatException : Exception("Keine Fitnesscoach-Plan-Datei")

/**
 * Plan teilen / importieren (A8) und Satz-Export als CSV.
 * Geteilt wird nur die Plan-Struktur – keine Gewichte, keine Historie, keine persönlichen Daten.
 */
class PlanShare(private val context: Context, private val db: AppDatabase, private val catalog: ExerciseCatalog) {
    private val dao = db.dao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    suspend fun export(planId: String): SharedPlan? {
        val p = dao.plan(planId) ?: return null
        val pes = dao.planExercisesOnce(planId)
        val customIds = pes.map { it.exerciseId }.toSet()
        return SharedPlan(
            name = p.name, goal = p.goal, equipment = p.equipment,
            exercises = pes.map {
                SharedPlanExercise(
                    it.exerciseId, it.sets, it.repMin, it.repMax, it.restSec, it.warmupSets,
                    // Gerätestufen gelten nur im eigenen Studio
                    if (it.inputUnit == "LEVEL") "KG" else it.inputUnit, it.weightHint, it.note,
                )
            },
            customExercises = dao.allCustom().filter { it.id in customIds }.map { it.copy(imagePath = null) },
        )
    }

    /** Teilen-Dialog des Systems mit der Plan-Datei öffnen. */
    suspend fun shareIntent(planId: String): Intent? {
        val plan = export(planId) ?: return null
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, safeName(plan.name) + ".fcplan.json").apply { writeText(json.encodeToString(SharedPlan.serializer(), plan)) }
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, plan.name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, plan.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Plan-Datei lesen und als neuen Plan im Studio anlegen. Gibt den Plannamen zurück. */
    suspend fun import(uri: Uri, studioId: String): String {
        val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }
            ?: throw PlanFormatException()
        val plan = runCatching { json.decodeFromString(SharedPlan.serializer(), text) }.getOrNull()
        if (plan == null || plan.format != SharedPlan.FORMAT) throw PlanFormatException()
        val t = now()
        db.withTransaction {
            val existingCustom = dao.allCustom().map { it.id }.toSet()
            plan.customExercises.filter { it.id !in existingCustom }.forEach { dao.upsertCustomExercise(it.copy(imagePath = null, updatedAt = t)) }
            val planId = newId()
            dao.upsertPlan(PlanEntity(planId, studioId, plan.name, dao.plansOnce(studioId).size, plan.goal, createdAt = t, updatedAt = t, equipment = plan.equipment))
            plan.exercises.forEachIndexed { i, e ->
                dao.upsertPlanExercise(
                    PlanExerciseEntity(
                        id = newId(), planId = planId, exerciseId = e.exerciseId, sortOrder = i, sets = e.sets.coerceIn(1, 20),
                        repMin = e.repMin, repMax = e.repMax, restSec = e.restSec, inputUnit = e.inputUnit,
                        warmupSets = e.warmupSets, note = e.note, updatedAt = t, weightHint = e.weightHint,
                    )
                )
            }
        }
        return plan.name
    }

    /** Alle erledigten Sätze als CSV (Semikolon, für Excel/LibreOffice); mit studioId nur dieses Studio. */
    suspend fun writeCsv(uri: Uri, lang: String, studioId: String? = null) = withContext(Dispatchers.IO) {
        val sessions = dao.allSessions().filter { it.status == SessionStatus.FINISHED && (studioId == null || it.studioId == studioId) }.sortedBy { it.startedAt }
        val studios = dao.allStudios().associate { it.id to it.name }
        val ses = dao.allSessionExercises().groupBy { it.sessionId }
        val sets = dao.allSets().groupBy { it.sessionExerciseId }
        val de = lang == "de"
        val num = DecimalFormat("0.##", DecimalFormatSymbols(if (de) Locale.GERMANY else Locale.US))
        val dateF = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val timeF = SimpleDateFormat("HH:mm", Locale.US)
        fun cell(s: String) = if (s.any { it == ';' || it == '"' || it == '\n' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
        val header = if (de) listOf("Datum", "Uhrzeit", "Studio", "Plan", "Übung", "Übungs-ID", "Satz", "Aufwärmsatz", "Wiederholungen", "Gewicht (kg)", "RIR", "Art", "Dauer (min)", "Ø Puls", "Max Puls")
        else listOf("Date", "Time", "Studio", "Plan", "Exercise", "Exercise ID", "Set", "Warm-up", "Reps", "Weight (kg)", "RIR", "Type", "Duration (min)", "Avg HR", "Max HR")
        val sb = StringBuilder("﻿") // BOM, damit Excel Umlaute richtig zeigt
        sb.append(header.joinToString(";")).append("\r\n")
        sessions.forEach { s ->
            val d = Date(s.startedAt)
            val kind = when {
                s.isDeload -> if (de) "Leichte Woche" else "Deload"
                s.comeback > 0 -> if (de) "Wiedereinstieg" else "Comeback"
                else -> if (de) "Normal" else "Normal"
            }
            ses[s.id].orEmpty().sortedBy { it.sortOrder }.forEach { se ->
                val name = catalog.get(se.exerciseId)?.name(lang) ?: se.exerciseId
                var n = 0
                sets[se.id].orEmpty().filter { it.done }.sortedBy { it.idx }.forEach { st ->
                    if (!st.isWarmup) n++
                    sb.append(
                        listOf(
                            dateF.format(d), timeF.format(d), studios[s.studioId] ?: "", s.planName, name, se.exerciseId,
                            if (st.isWarmup) "" else n.toString(), if (st.isWarmup) "1" else "0", st.reps.toString(), num.format(st.weightKg),
                            st.rir?.toString() ?: "", kind, (s.activeMillis / 60_000).toString(), s.avgHr?.toString() ?: "", s.maxHr?.toString() ?: "",
                        ).joinToString(";") { cell(it) }
                    ).append("\r\n")
                }
            }
        }
        context.contentResolver.openOutputStream(uri)?.use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
    }

    private fun safeName(s: String) = s.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifBlank { "Plan" }.take(40)
}
