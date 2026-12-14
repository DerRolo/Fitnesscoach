package de.fitnesscoach.feature.common

import de.fitnesscoach.core.designsystem.dialogEdge
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.SheetAction
import de.fitnesscoach.core.designsystem.ActionSheet
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.core.util.now
import de.fitnesscoach.feature.nav.LocalContainer
import kotlinx.coroutines.delay

/** Aktuelle Zeit, die sich alle [ms] aktualisiert (für laufende Uhren). */
@Composable
fun ticker(ms: Long = 250): Long {
    val t by produceState(now()) { while (true) { value = now(); delay(ms) } }
    return t
}

data class StepperSpec(val label: String, val value: Int, val min: Int, val max: Int, val step: Int = 1, val format: (Int) -> String = { it.toString() })

/** Dialog mit großen −/+ Reglern (Sätze, Wdh.-Bereich, Pause …). */
@Composable
fun StepperDialog(title: String, specs: List<StepperSpec>, onConfirm: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    val c = Fc.colors
    val values = remember { specs.map { mutableIntStateOf(it.value) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.raised, modifier = Modifier.dialogEdge(),
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                specs.forEachIndexed { i, s ->
                    Text(s.label, color = c.textDim, fontSize = 15.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RoundIcon(Icons.Filled.Remove) { values[i].intValue = (values[i].intValue - s.step).coerceAtLeast(s.min) }
                        Text(s.format(values[i].intValue), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = c.text, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        RoundIcon(Icons.Filled.Add) { values[i].intValue = (values[i].intValue + s.step).coerceAtMost(s.max) }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(values.map { it.intValue }) }, modifier = Modifier.heightIn(min = 52.dp)) { Text(stringResource(R.string.apply), fontSize = 17.sp) } },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 52.dp)) { Text(stringResource(R.string.cancel), fontSize = 17.sp) } },
    )
}

@Composable
fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val c = Fc.colors
    Box(Modifier.size(56.dp).clip(CircleShape).background(c.field).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = c.text)
    }
}

/** Pausentimer-Pille oben rechts. Tippen: laufend → Menü (+15 s, −15 s, überspringen), sonst Start. */
@Composable
fun RestPill(key: String, name: String, defaultSec: Int) {
    val c = Fc.colors
    val container = LocalContainer.current
    val rest by container.restTimer.state.collectAsStateWithLifecycle()
    val t = ticker()
    var menu by remember { mutableStateOf(false) }
    val entry = rest.of(key)
    val running = entry != null
    val label = if (entry != null) Fmt.mmss(entry.remainingSec(t)) else Fmt.mmss(defaultSec.toLong())
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(if (running) c.accent else c.card)
            .clickable { if (running) menu = true else container.restTimer.start(key, name, defaultSec) }
            .heightIn(min = 52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Timer, null, tint = if (running) c.onAccent else c.textDim)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = if (running) c.onAccent else c.text)
    }
    if (menu) {
        ActionSheet(
            title = stringResource(R.string.rest_timer),
            actions = listOf(
                SheetAction("+15 s", Icons.Filled.Add) { container.restTimer.add(key, 15) },
                SheetAction("−15 s", Icons.Filled.Remove) { container.restTimer.add(key, -15) },
                SheetAction(stringResource(R.string.skip), Icons.Filled.Timer) { container.restTimer.skip(key) },
            ),
            onDismiss = { menu = false },
        )
    }
}

fun Context.str(id: Int, vararg args: Any): String = getString(id, *args)

