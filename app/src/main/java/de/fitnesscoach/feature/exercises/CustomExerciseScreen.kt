package de.fitnesscoach.feature.exercises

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.designsystem.MuscleMap
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.feature.nav.LocalContainer
import kotlinx.coroutines.launch

/** Eigene Übung: Muskeln auf der Karte antippen (1× Ziel, 2× Hilfe, 3× aus). */
@Composable
fun CustomExerciseScreen(nav: NavHostController) {
    val c = Fc.colors
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    var nameDe by rememberSaveable { mutableStateOf("") }
    var nameEn by rememberSaveable { mutableStateOf("") }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var instructions by rememberSaveable { mutableStateOf("") }
    val muscleState = remember { mutableStateMapOf<String, Int>() } // 1 = Ziel, 2 = Hilfe

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.custom_exercise), onBack = { nav.popBackStack() })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OutlinedTextField(nameDe, { nameDe = it }, label = { Text(stringResource(R.string.name_de)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                OutlinedTextField(nameEn, { nameEn = it }, label = { Text(stringResource(R.string.name_en_optional)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                        container.repo.createCustomExercise(
                            nameDe.trim(), nameEn.trim(), equipment,
                            muscleState.filterValues { it == 1 }.keys.toList(),
                            muscleState.filterValues { it == 2 }.keys.toList(),
                            instructions.trim(),
                        )
                        nav.popBackStack()
                    }
                }
            }
        }
    }
}
