package de.fitnesscoach.core.designsystem

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fitnesscoach.R
import de.fitnesscoach.core.ui.guarded

/** Haupt-Knopf: Pille, volle Breite, Akzentfarbe (DESIGN.md). */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = Fc.colors
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().height(Dim.primaryButton),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
    ) {
        if (icon != null) { Icon(icon, null); Spacer(Modifier.width(8.dp)) }
        Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

/** Zweiter Knopf (grau). */
@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, color: Color? = null, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = Fc.colors
    Button(
        onClick = onClick, modifier = modifier.height(Dim.touch), shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = c.field, contentColor = color ?: c.text),
    ) {
        if (icon != null) { Icon(icon, null); Spacer(Modifier.width(6.dp)) }
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun FcCard(modifier: Modifier = Modifier, padding: Dp = Dim.pad, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val c = Fc.colors
    val click = onClick?.let { guarded(it) }
    Box(
        modifier
            .clip(RoundedCornerShape(Dim.cardRadius))
            .background(c.card)
            .then(if (click != null) Modifier.clickable(onClick = click) else Modifier)
            .padding(padding)
    ) { content() }
}

/** Info-Kachel: Icon + großer Wert. */
@Composable
fun InfoTile(icon: ImageVector, value: String, modifier: Modifier = Modifier) {
    val c = Fc.colors
    Row(
        modifier.clip(RoundedCornerShape(Dim.fieldRadius)).background(c.field).heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.textDim, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text, maxLines = 1)
    }
}

enum class ChipTone { POSITIVE, ACCENT, NEUTRAL }

@Composable
fun StatusChip(text: String, tone: ChipTone) {
    val c = Fc.colors
    val (bg, fg) = when (tone) {
        ChipTone.POSITIVE -> c.positive to c.onPositive
        ChipTone.ACCENT -> c.accent to c.onAccent
        ChipTone.NEUTRAL -> c.field to c.text
    }
    Text(
        text, color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

/** Pille mit Icon + Text (Aktions-Chips). */
@Composable
fun ActionChip(text: String?, icon: ImageVector, color: Color? = null, onClick: () -> Unit) {
    val c = Fc.colors
    val click = guarded(onClick)
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.card).clickable(onClick = click)
            .heightIn(min = Dim.touch).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconSwap(icon) { Icon(it, null, tint = color ?: c.textDim) }
        if (text != null) {
            Spacer(Modifier.width(8.dp))
            Text(text, color = color ?: c.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun ChipBar(content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Row(
        Modifier.fillMaxWidth().fadingEdges(scroll).horizontalScroll(scroll).padding(horizontal = Dim.pad),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

/** Segment-Reiter: 2–3 Segmente in einer grauen Pille. */
@Composable
fun SegmentTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = Fc.colors
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card).padding(4.dp)) {
        labels.forEachIndexed { i, l ->
            // Breite nach Textlänge, damit lange Wörter nicht umbrechen
            Box(
                Modifier.weight(maxOf(4, l.length).toFloat()).clip(RoundedCornerShape(12.dp))
                    .background(if (i == selected) c.field else Color.Transparent)
                    .clickable { onSelect(i) }.heightIn(min = 48.dp).padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    l, color = if (i == selected) c.text else c.textDim, fontSize = if (labels.size > 3) 15.sp else 17.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Kopfzeile eines Unter-Screens: runder Zurück-Knopf + Titel + optionale Aktionen. */
@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    val c = Fc.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(c.card).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = c.text)
        }
        Spacer(Modifier.width(14.dp))
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

@Composable
fun MoreButton(onClick: () -> Unit) {
    val click = guarded(onClick)
    IconButton(onClick = click, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Filled.MoreHoriz, stringResource(R.string.actions), tint = Fc.colors.text)
    }
}

/** Streak-Flamme: orange = diese Woche schon trainiert, grau = noch offen. */
@Composable
fun StreakFlame(weeks: Int, currentWeekDone: Boolean) {
    val c = Fc.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.card).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.LocalFireDepartment, null, tint = if (currentWeekDone) Color(0xFFFF8A00) else c.textDim, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(6.dp))
        Text("$weeks", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = c.text)
    }
}

enum class SyncState { LOCAL, OK, PENDING, SYNCING }

/** Sync-Indikator (AI_RULES §7): grau lokal, grün ok, rot ausstehend, drehender Pfeil = läuft. */
@Composable
fun SyncDot(state: SyncState, onClick: () -> Unit) {
    val c = Fc.colors
    val color = when (state) {
        SyncState.LOCAL -> c.textDim
        SyncState.OK -> c.positive
        SyncState.PENDING, SyncState.SYNCING -> c.danger
    }
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        if (state == SyncState.SYNCING) {
            val rot by rememberInfiniteTransition(label = "sync").animateFloat(
                0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart), label = "rot",
            )
            Icon(Icons.Filled.Sync, null, tint = color, modifier = Modifier.size(30.dp).rotate(rot))
        }
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
    }
}

/** Bestätigungsdialog: die Aktion steht im Knopf (AI_RULES §4.5). */
@Composable
fun ConfirmDialog(title: String, text: String?, confirm: String, dismiss: String, danger: Boolean = false, onConfirm: () -> Unit, onDismiss: () -> Unit, extra: Pair<String, () -> Unit>? = null) {
    val c = Fc.colors
    if (extra == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title, fontWeight = FontWeight.Bold) },
            text = { if (text != null) Text(text) },
            confirmButton = {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = if (danger) c.danger else c.accent, contentColor = if (danger) c.onDanger else c.onAccent),
                    modifier = Modifier.heightIn(min = 52.dp),
                ) { Text(confirm, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 52.dp)) { Text(dismiss, fontSize = 17.sp) } },
            containerColor = c.raised, modifier = Modifier.dialogEdge(),
        )
        return
    }
    // Drei Möglichkeiten: Knöpfe untereinander in voller Breite (sonst verrutschen sie ineinander)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { if (text != null) Text(text) },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = if (danger) c.danger else c.accent, contentColor = if (danger) c.onDanger else c.onAccent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(confirm, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = extra.second,
                    colors = ButtonDefaults.buttonColors(containerColor = c.field, contentColor = c.text),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(extra.first, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(dismiss, fontSize = 17.sp) }
            }
        },
        containerColor = c.raised, modifier = Modifier.dialogEdge(),
    )
}

/** Texteingabe-Dialog (Umbenennen, Notiz …). */
@Composable
fun TextInputDialog(title: String, initial: String, confirm: String, singleLine: Boolean = true, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = singleLine, minLines = if (singleLine) 1 else 4, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { Button(onClick = { onConfirm(text.trim()) }, enabled = !singleLine || text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        containerColor = Fc.colors.raised, modifier = Modifier.dialogEdge(),
    )
}

data class SheetAction(val label: String, val icon: ImageVector, val danger: Boolean = false, val onClick: () -> Unit)

/** Einheitliches Aktionsmenü (AI_RULES §4.4): Bottom-Sheet mit großen Icon-Knöpfen im Raster. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit, header: (@Composable () -> Unit)? = null) {
    val c = Fc.colors
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background) {
        Column(Modifier.padding(horizontal = Dim.pad).padding(bottom = 24.dp)) {
            if (header != null) header() else Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = c.text)
            Spacer(Modifier.height(16.dp))
            actions.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { a ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(Dim.fieldRadius)).background(c.card)
                                .clickable { onDismiss(); a.onClick() }.padding(vertical = 16.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(a.icon, null, tint = if (a.danger) c.danger else c.accent, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(a.label, color = if (a.danger) c.danger else c.text, textAlign = TextAlign.Center, fontSize = 15.sp, maxLines = 2)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = androidx.compose.material3.MaterialTheme.typography.titleMedium, color = Fc.colors.text, modifier = modifier.padding(vertical = 8.dp))
}

@Composable
fun DashedBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = Fc.colors
    Box(modifier.border(BorderStroke(2.dp, c.textDim.copy(alpha = 0.6f)), RoundedCornerShape(Dim.cardRadius)).padding(12.dp)) { content() }
}

val Padding = PaddingValues(horizontal = Dim.pad)
