package de.fitnesscoach.feature.common

import de.fitnesscoach.core.designsystem.dialogEdge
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import de.fitnesscoach.data.exercisedb.ExerciseCatalog
import de.fitnesscoach.feature.exercises.EquipmentIcon

/** Ausrüstungs-Raster (3 Spalten, Icon + Name) – Studio, Plan, Generator. */
@Composable
fun EquipmentGrid(selected: Set<String>, onToggle: (String) -> Unit) {
    val c = Fc.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ExerciseCatalog.EQUIPMENT.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { k ->
                    val on = k in selected
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(Dim.fieldRadius))
                            .background(if (on) c.accent.copy(alpha = 0.25f) else c.field)
                            .border(2.dp, if (on) c.accent else c.field, RoundedCornerShape(Dim.fieldRadius))
                            .clickable { onToggle(k) }.heightIn(min = 76.dp).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(36.dp)) { EquipmentIcon(k) }
                        Text(Labels.equipment(k), fontSize = 12.sp, color = c.text, maxLines = 2)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Ausrüstung wählen. Leere Auswahl beim Speichern = alles.
 * [reset] = optionaler dritter Knopf (z. B. „Wie Studio“).
 */
@Composable
fun EquipmentDialog(
    title: String,
    initial: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    reset: Pair<String, () -> Unit>? = null,
) {
    val c = Fc.colors
    var selected by remember { mutableStateOf(initial) }
    val all = ExerciseCatalog.EQUIPMENT.toSet()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.raised, modifier = Modifier.dialogEdge(),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(if (selected.size == all.size) R.string.select_none else R.string.select_all),
                    color = c.accent, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).clickable { selected = if (selected.size == all.size) emptySet() else all }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                )
                EquipmentGrid(selected) { k -> selected = if (k in selected) selected - k else selected + k }
            }
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                Button(
                    onClick = { onSave(if (selected.size == all.size) emptySet() else selected) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
                ) { Text(stringResource(R.string.save)) }
                reset?.let { (label, action) -> TextButton(onClick = action) { Text(label) } }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
