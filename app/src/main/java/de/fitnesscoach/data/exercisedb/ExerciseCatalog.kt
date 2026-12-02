package de.fitnesscoach.data.exercisedb

import android.content.Context
import de.fitnesscoach.data.db.CustomExerciseEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class ExerciseJson(
    val id: String,
    val name: String,
    val force: String? = null,
    val level: String? = null,
    val mechanic: String? = null,
    val equipment: String? = null,
    val primary: List<String> = emptyList(),
    val secondary: List<String> = emptyList(),
    val category: String? = null,
    val images: List<String> = emptyList(),
    val instructions: List<String> = emptyList(),
)

@Serializable
private data class ExerciseDeJson(val name: String, val instructions: List<String> = emptyList())

/** Eine Übung (aus der Datenbank oder eigene). */
data class Exercise(
    val id: String,
    val nameEn: String,
    val nameDe: String,
    val force: String?,
    val level: String?,
    val mechanic: String?,
    val equipment: String?,
    val primary: List<String>,
    val secondary: List<String>,
    val category: String,
    val images: List<String>,
    val instructionsEn: List<String>,
    val instructionsDe: List<String>,
    val custom: Boolean = false,
    /** eigenes Foto (absoluter Pfad) */
    val customImage: String? = null,
    val compareId: String? = null,
    val showImage: Boolean = true,
) {
    fun name(lang: String) = if (lang == "de") nameDe.ifBlank { nameEn } else nameEn.ifBlank { nameDe }
    fun instructions(lang: String) = if (lang == "de" && instructionsDe.isNotEmpty()) instructionsDe else instructionsEn.ifEmpty { instructionsDe }
    val isBodyweight get() = equipment == "body only" || equipment == null && category != "cardio"
}

class ExerciseCatalog(private val context: Context, customFlow: Flow<List<CustomExerciseEntity>>) {
    private val scope = CoroutineScope(Dispatchers.Default)
    private val builtIn = MutableStateFlow<List<Exercise>>(emptyList())

    val all: StateFlow<List<Exercise>> = combine(builtIn, customFlow) { b, c ->
        val byIdB = b.associateBy { it.id }
        b + c.map { it.toExercise(it.compareId?.let { id -> byIdB[id] }) }
    }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private var byId: Map<String, Exercise> = emptyMap()

    init {
        scope.launch {
            builtIn.value = load()
        }
        scope.launch { all.collect { list -> byId = list.associateBy { it.id } } }
    }

    fun get(id: String): Exercise? = byId[id] ?: all.value.firstOrNull { it.id == id }

    private fun load(): List<Exercise> {
        val json = Json { ignoreUnknownKeys = true }
        val enText = context.assets.open("exercisedb/exercises_en.json").bufferedReader().use { it.readText() }
        val deText = context.assets.open("exercisedb/exercises_de.json").bufferedReader().use { it.readText() }
        val en = json.decodeFromString<List<ExerciseJson>>(enText)
        val de = json.decodeFromString<Map<String, ExerciseDeJson>>(deText)
        return en.map { e ->
            val d = de[e.id]
            Exercise(
                id = e.id, nameEn = e.name, nameDe = d?.name ?: e.name,
                force = e.force, level = e.level, mechanic = e.mechanic, equipment = e.equipment,
                primary = e.primary, secondary = e.secondary, category = e.category ?: "strength",
                images = e.images, instructionsEn = e.instructions, instructionsDe = d?.instructions ?: emptyList(),
            )
        }
    }

    // ---------- Bilder ----------
    fun imageDir(): File = File(context.filesDir, "exercise_images")
    fun imageFile(relPath: String): File = File(imageDir(), relPath)
    fun customImageDir(): File = File(context.filesDir, "custom_images").apply { mkdirs() }
    fun allImagePaths(): List<String> = builtIn.value.flatMap { it.images }
    fun imagesComplete(): Boolean {
        val paths = allImagePaths()
        return paths.isNotEmpty() && paths.all { imageFile(it).exists() }
    }

    companion object {
        const val IMAGE_BASE_URL = "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/exercises/"
        val EQUIPMENT = listOf(
            "barbell", "dumbbell", "e-z curl bar", "cable", "machine", "kettlebells",
            "bands", "medicine ball", "exercise ball", "foam roll", "body only", "other",
        )
        val MUSCLES = listOf(
            "chest", "shoulders", "biceps", "triceps", "forearms", "abdominals", "lats", "middle back",
            "lower back", "traps", "neck", "glutes", "quadriceps", "hamstrings", "adductors", "abductors", "calves",
        )
    }
}

private fun CustomExerciseEntity.toExercise(compare: Exercise?) = Exercise(
    id = id, nameEn = nameEn, nameDe = nameDe, mechanic = mechanic ?: compare?.mechanic,
    equipment = equipment,
    primary = primaryMuscles.split(',').map { it.trim() }.filter { it.isNotEmpty() },
    secondary = secondaryMuscles.split(',').map { it.trim() }.filter { it.isNotEmpty() },
    category = category, images = if (showImage && imagePath == null) compare?.images.orEmpty() else emptyList(),
    instructionsEn = instructions.lines().filter { it.isNotBlank() },
    instructionsDe = instructions.lines().filter { it.isNotBlank() },
    custom = true,
    customImage = if (showImage) imagePath else null,
    compareId = compareId,
    showImage = showImage,
    force = compare?.force, level = compare?.level,
)
