package de.fitnesscoach.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.Labels
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.data.db.StudioEntity
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.domain.TrainingMath
import de.fitnesscoach.feature.exercises.EquipmentIcon
import de.fitnesscoach.feature.nav.LocalSettings

/** Verfügbare Ausrüstung + Gewichtsschritte je Studio (SPEC 4.1, 9.4). */
@Composable
fun StudioEquipmentDialog(s: StudioEntity, onSave: (Set<String>, Map<String, Double>) -> Unit, onDismiss: () -> Unit) {
    val c = Fc.colors
    val lang = LocalSettings.current.language
    var selected by remember {
        mutableStateOf(s.equipment.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet().ifEmpty { ExerciseCatalog.EQUIPMENT.toSet() })
    }
    val stepKeys = listOf("barbell", "e-z curl bar", "dumbbell", "cable", "machine", "kettlebells")
    val steps = remember {
        mutableStateMapOf<String, Double>().apply {
            val parsed = TrainingMath.parseSteps(s.steps)
            stepKeys.forEach { put(it, parsed[it] ?: TrainingMath.defaultStep(it)) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.card,
        title = { Text(stringResource(R.string.studio_equipment), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExerciseCatalog.EQUIPMENT.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { k ->
                            val on = k in selected
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(Dim.fieldRadius))
                                    .background(if (on) c.accent.copy(alpha = 0.25f) else c.field)
                                    .border(2.dp, if (on) c.accent else c.field, RoundedCornerShape(Dim.fieldRadius))
                                    .clickable { selected = if (on) selected - k else selected + k }.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(Modifier.size(36.dp)) { EquipmentIcon(k) }
                                Text(Labels.equipment(k), fontSize = 12.sp, color = c.text, maxLines = 2)
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(stringResource(R.string.weight_steps), color = c.text, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                stepKeys.forEach { k ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Labels.equipment(k), color = c.text, modifier = Modifier.weight(1f))
                        IconButton(onClick = { steps[k] = ((steps[k] ?: 2.5) - 0.25).coerceAtLeast(0.25) }) { Icon(Icons.Filled.Remove, null, tint = c.text) }
                        Text("${Fmt.num(steps[k] ?: 2.5, lang)} kg", color = c.text, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { steps[k] = ((steps[k] ?: 2.5) + 0.25).coerceAtMost(20.0) }) { Icon(Icons.Filled.Add, null, tint = c.text) }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val eq = if (selected.size == ExerciseCatalog.EQUIPMENT.size) emptySet() else selected
                onSave(eq, steps.toMap())
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
