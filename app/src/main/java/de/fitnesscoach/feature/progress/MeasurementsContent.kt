package de.fitnesscoach.feature.progress

import de.fitnesscoach.core.designsystem.fadingEdges
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.ChartPoint
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FcCard
import de.fitnesscoach.core.designsystem.LineChart
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.designsystem.TextInputDialog
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.core.util.NumberParser
import de.fitnesscoach.core.util.now
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.nav.LocalSnackbar
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.TimeUnit

/** Körpermaße (SPEC 7.5). Schlüssel werden so in der Datenbank gespeichert. */
enum class MeasureKind(val key: String, val label: Int, val unit: String) {
    CHEST("chest", R.string.m_chest, "cm"),
    WAIST("waist", R.string.m_waist, "cm"),
    HIPS("hips", R.string.m_hips, "cm"),
    ARM("arm", R.string.m_arm, "cm"),
    THIGH("thigh", R.string.m_thigh, "cm"),
    CALF("calf", R.string.m_calf, "cm"),
    NECK("neck", R.string.m_neck, "cm"),
    BODYFAT("bodyfat", R.string.m_bodyfat, "%"),
}

private val M_RANGES = listOf(90, 180, 365, 0)

@Composable
fun MeasurementsContent(modifier: Modifier) {
    val c = Fc.colors
    val container = LocalContainer.current
    val lang = LocalSettings.current.language
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val removedText = stringResource(R.string.entry_removed)
    val undoText = stringResource(R.string.undo)
    val all by container.repo.dao.measurements().collectAsStateWithLifecycle(initialValue = emptyList())
    var kindIdx by rememberSaveable { mutableIntStateOf(1) }
    var range by rememberSaveable { mutableIntStateOf(3) }
    var add by remember { mutableStateOf(false) }
    val kind = MeasureKind.entries[kindIdx]
    val entries = all.filter { it.kind == kind.key }
    val days = M_RANGES[range]
    val shown = if (days == 0) entries else entries.filter { it.dateMs >= now() - TimeUnit.DAYS.toMillis(days.toLong()) }
    val df = DateFormat.getDateInstance(DateFormat.MEDIUM)

    LockedLazyColumn(modifier, contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            val scroll = rememberScrollState()
            Row(Modifier.fillMaxWidth().fadingEdges(scroll).horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MeasureKind.entries.forEachIndexed { i, k ->
                    val sel = i == kindIdx
                    val has = all.any { it.kind == k.key }
                    Text(
                        stringResource(k.label) + if (has) " •" else "",
                        color = if (sel) c.onAccent else c.text, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (sel) c.accent else c.card)
                            .clickable { kindIdx = i }.heightIn(min = 44.dp).padding(horizontal = 16.dp, vertical = 11.dp),
                    )
                }
            }
        }
        item {
            FcCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.current_value), color = c.textDim)
                            Text(entries.lastOrNull()?.let { "${Fmt.num1(it.value, lang)} ${kind.unit}" } ?: "–", color = c.text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        }
                        if (entries.size >= 2) Column(Modifier.weight(1f)) {
                            val d = entries.last().value - entries.first().value
                            Text(stringResource(R.string.change_since, df.format(Date(entries.first().dateMs))), color = c.textDim)
                            Text((if (d > 0) "+" else "") + "${Fmt.num1(d, lang)} ${kind.unit}", color = c.accent, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                        }
                    }
                    if (shown.size >= 2) LineChart(shown.map { ChartPoint(it.dateMs, it.value) }, yFormat = { Fmt.num1(it, lang) })
                    else Text(stringResource(R.string.measure_need_two), color = c.textDim)
                    SegmentTabs(listOf("3M", "6M", "1J", stringResource(R.string.all)), range) { range = it }
                }
            }
        }
        item { PrimaryButton(stringResource(R.string.add_measurement, stringResource(kind.label))) { add = true } }
        items(entries.reversed(), key = { it.id }) { e ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(df.format(Date(e.dateMs)), color = c.text, modifier = Modifier.weight(1f))
                Text("${Fmt.num1(e.value, lang)} ${kind.unit}", color = c.accent, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = c.textDim, modifier = Modifier.padding(start = 12.dp).clickable {
                    scope.launch {
                        container.repo.deleteMeasurement(e.id)
                        if (snackbar.showSnackbar(removedText, undoText, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                            container.repo.restoreMeasurement(e.id)
                        }
                    }
                })
            }
        }
    }
    if (add) TextInputDialog(
        stringResource(R.string.add_measurement, stringResource(kind.label)) + " (${kind.unit})",
        entries.lastOrNull()?.let { Fmt.num(it.value, lang) } ?: "", stringResource(R.string.save),
        onConfirm = { t -> NumberParser.parseDouble(t)?.takeIf { it > 0 }?.let { v -> scope.launch { container.repo.addMeasurement(kind.key, v) } }; add = false },
        onDismiss = { add = false },
    )
}
