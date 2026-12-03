package de.fitnesscoach.feature.exercises

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.ExerciseImage
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.MuscleMap
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.util.newId
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Eigene Übung anlegen/bearbeiten: Foto, Vergleichsübung, Muskeln antippen (1× Ziel, 2× Hilfe, 3× aus). */
@Composable
fun CustomExerciseScreen(nav: NavHostController, editId: String?) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var nameDe by rememberSaveable { mutableStateOf("") }
    var nameEn by rememberSaveable { mutableStateOf("") }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var instructions by rememberSaveable { mutableStateOf("") }
    var imagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var compareId by rememberSaveable { mutableStateOf<String?>(null) }
    var showImage by rememberSaveable { mutableStateOf(true) }
    var loaded by rememberSaveable { mutableStateOf(editId == null) }
    val muscleState = remember { mutableStateMapOf<String, Int>() } // 1 = Ziel, 2 = Hilfe
    val all by container.catalog.all.collectAsStateWithLifecycle()

    // vorhandene eigene Übung laden
    LaunchedEffect(editId, all) {
        if (!loaded && editId != null) {
            val e = all.firstOrNull { it.id == editId } ?: return@LaunchedEffect
            nameDe = e.nameDe; nameEn = e.nameEn; equipment = e.equipment
            instructions = e.instructionsDe.joinToString("\n")
            imagePath = e.customImage; compareId = e.compareId; showImage = e.showImage
            e.primary.forEach { muscleState[it] = 1 }; e.secondary.forEach { muscleState[it] = 2 }
            loaded = true
        }
    }
    // Ergebnis der Vergleichsübung-Auswahl
    val handle = nav.currentBackStackEntry?.savedStateHandle
    val picked by (handle?.getStateFlow<String?>("compareId", null) ?: kotlinx.coroutines.flow.MutableStateFlow<String?>(null)).collectAsStateWithLifecycle()
    LaunchedEffect(picked) {
        val id = picked ?: return@LaunchedEffect
        compareId = id
        catalogPrefill(container.catalog, id, muscleState) { eq -> if (equipment == null) equipment = eq }
        handle?.set("compareId", null)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val target = File(container.catalog.customImageDir(), "img_${newId()}.jpg")
            withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
            }
            imagePath = target.absolutePath
        }
    }
    val compare = compareId?.let { container.catalog.get(it) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.custom_exercise), onBack = { nav.popBackStack() })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(110.dp).clip(RoundedCornerShape(Dim.cardRadius)).background(c.card)
                            .clickable { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            imagePath != null -> AsyncImage(File(imagePath!!), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            compare != null && showImage -> ExerciseImage(compare, container.catalog, Modifier.fillMaxSize(), forcePhoto = true)
                            else -> Icon(Icons.Filled.AddAPhoto, stringResource(R.string.photo), tint = c.textDim, modifier = Modifier.size(40.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        OutlinedTextField(nameDe, { nameDe = it }, label = { Text(stringResource(R.string.name_de)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(nameEn, { nameEn = it }, label = { Text(stringResource(R.string.name_en_optional)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card)
                        .clickable { nav.navigate(Routes.picker(PickerMode.PICK_COMPARE, "x")) }.heightIn(min = 60.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.compare_exercise), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(compare?.name(lang) ?: stringResource(R.string.choose), color = c.accent)
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.show_image), color = c.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    Switch(showImage, { showImage = it }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent))
                }
            }
            item { SectionTitle(stringResource(R.string.equipment)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExerciseCatalog.EQUIPMENT.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { k ->
                                val on = equipment == k
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(Dim.fieldRadius))
                                        .background(if (on) c.accent.copy(alpha = 0.25f) else c.card)
                                        .border(2.dp, if (on) c.accent else c.card, RoundedCornerShape(Dim.fieldRadius))
                                        .clickable { equipment = if (on) null else k }.heightIn(min = 90.dp).padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(Modifier.size(44.dp)) { EquipmentIcon(k) }
                                    Text(Labels.equipment(k), color = c.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.musculature)) }
            item { Text(stringResource(R.string.tap_muscles_hint), color = c.textDim) }
            item {
                MuscleMap(
                    target = muscleState.filterValues { it == 1 }.keys,
                    helper = muscleState.filterValues { it == 2 }.keys,
                    modifier = Modifier.fillMaxWidth().height(360.dp),
                    onTap = { m ->
                        val next = ((muscleState[m] ?: 0) + 1) % 3
                        if (next == 0) muscleState.remove(m) else muscleState[m] = next
                    },
                )
            }
            item { SectionTitle(stringResource(R.string.execution)) }
            item {
                OutlinedTextField(instructions, { instructions = it }, placeholder = { Text(stringResource(R.string.execution_hint)) }, minLines = 4, modifier = Modifier.fillMaxWidth())
            }
            item {
                PrimaryButton(stringResource(R.string.save), enabled = nameDe.isNotBlank()) {
                    scope.launch {
                        container.repo.saveCustomExercise(
                            editId, nameDe.trim(), nameEn.trim(), equipment,
                            muscleState.filterValues { it == 1 }.keys.toList(),
                            muscleState.filterValues { it == 2 }.keys.toList(),
                            instructions.trim(), imagePath, compareId, showImage,
                        )
                        nav.popBackStack()
                    }
                }
            }
        }
    }
}

private fun catalogPrefill(catalog: ExerciseCatalog, id: String, muscles: MutableMap<String, Int>, setEquipment: (String?) -> Unit) {
    val e = catalog.get(id) ?: return
    if (muscles.isEmpty()) {
        e.primary.forEach { muscles[it] = 1 }
        e.secondary.forEach { muscles[it] = 2 }
    }
    setEquipment(e.equipment)
}
