package de.fitnesscoach.feature.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.data.health.HealthStatus
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/**
 * Optionen → Health Connect (Aufbau wie in anderen Fitness-Apps):
 * Zugriff verwalten · Alle aktivieren · Hintergrund-Abgleich · Von Health Connect übernehmen · In Health Connect speichern.
 * Die Schalter stehen in der Feature-Registry (Kategorie HEALTH).
 */
@Composable
fun HealthScreen(nav: NavHostController) {
    val c = Fc.colors
    val container = LocalContainer.current
    val health = container.health
    val settings = LocalSettings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui by health.ui.collectAsStateWithLifecycle()
    var pending by remember { mutableStateOf<List<Feature>>(emptyList()) }

    LaunchedEffect(Unit) { health.refresh() }

    // Berechtigungen anfragen; danach nur die Schalter einschalten, deren Rechte erteilt wurden
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        scope.launch {
            pending.filter { f -> health.permissionsFor(f).all { it in granted } || f == Feature.HC_BACKGROUND }
                .forEach { container.settings.setFeature(it, true) }
            pending = emptyList()
            health.refresh()
            health.applySettings()
            health.schedule()
        }
    }

    fun enable(features: List<Feature>) {
        val need = features.flatMap { health.permissionsFor(it) }.toSet() - ui.granted
        if (need.isEmpty()) {
            scope.launch {
                features.forEach { container.settings.setFeature(it, true) }
                health.applySettings(); health.schedule()
            }
        } else {
            pending = features
            runCatching { launcher.launch(need) }
        }
    }

    fun toggle(f: Feature, on: Boolean) {
        if (on) enable(listOf(f)) else scope.launch { container.settings.setFeature(f, false); health.applySettings() }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.health_connect), onBack = { nav.popBackStack() })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(stringResource(R.string.hc_title), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text)
                Text(stringResource(R.string.hc_intro), color = c.textDim, fontSize = 16.sp)
            }
            when (ui.status) {
                HealthStatus.NOT_INSTALLED, HealthStatus.NEEDS_UPDATE -> {
                    item {
                        Text(
                            stringResource(if (ui.status == HealthStatus.NEEDS_UPDATE) R.string.hc_needs_update else R.string.hc_not_installed),
                            color = c.danger, fontSize = 16.sp,
                        )
                    }
                    item { PrimaryButton(stringResource(R.string.hc_install)) { runCatching { context.startActivity(health.storeIntent()) } } }
                }
                else -> {
                    item {
                        Group {
                            NavLine(Icons.Filled.Settings, stringResource(R.string.hc_manage)) { runCatching { context.startActivity(health.manageIntent()) } }
                            NavLine(Icons.Filled.ToggleOn, stringResource(R.string.hc_enable_all)) {
                                enable(
                                    listOf(
                                        Feature.HC_READ_WEIGHT, Feature.HC_READ_HEART_RATE, Feature.HC_READ_STEPS,
                                        Feature.HC_WRITE_WEIGHT, Feature.HC_WRITE_WORKOUTS,
                                    )
                                )
                            }
                        }
                    }
                    item { SectionTitle(stringResource(R.string.hc_section_background)) }
                    item { Group { SwitchLine(Icons.Filled.Sync, Feature.HC_BACKGROUND, settings.on(Feature.HC_BACKGROUND)) { toggle(Feature.HC_BACKGROUND, it) } } }
                    item { SectionTitle(stringResource(R.string.hc_section_read)) }
                    item {
                        Group {
                            SwitchLine(Icons.Filled.MonitorWeight, Feature.HC_READ_WEIGHT, settings.on(Feature.HC_READ_WEIGHT) && health.readWeight in ui.granted) {
                                toggle(Feature.HC_READ_WEIGHT, it)
                            }
                            SwitchLine(Icons.Filled.Favorite, Feature.HC_READ_HEART_RATE, settings.on(Feature.HC_READ_HEART_RATE) && health.readHeartRate in ui.granted) {
                                toggle(Feature.HC_READ_HEART_RATE, it)
                            }
                            SwitchLine(Icons.AutoMirrored.Filled.DirectionsWalk, Feature.HC_READ_STEPS, settings.on(Feature.HC_READ_STEPS) && health.readSteps in ui.granted) {
                                toggle(Feature.HC_READ_STEPS, it)
                            }
                        }
                    }
                    item { SectionTitle(stringResource(R.string.hc_section_write)) }
                    item {
                        Group {
                            SwitchLine(Icons.Filled.FitnessCenter, Feature.HC_WRITE_WORKOUTS, settings.on(Feature.HC_WRITE_WORKOUTS) && health.writeExercise in ui.granted) {
                                toggle(Feature.HC_WRITE_WORKOUTS, it)
                            }
                            SwitchLine(Icons.Filled.MonitorWeight, Feature.HC_WRITE_WEIGHT, settings.on(Feature.HC_WRITE_WEIGHT) && health.writeWeight in ui.granted) {
                                toggle(Feature.HC_WRITE_WEIGHT, it)
                            }
                        }
                    }
                    item {
                        Group {
                            NavLine(
                                Icons.Filled.Sync, stringResource(R.string.hc_sync_now),
                                when {
                                    ui.message.isNotBlank() -> ui.message
                                    ui.lastRun > 0 -> stringResource(
                                        R.string.last_sync,
                                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ui.lastRun)),
                                    )
                                    else -> null
                                },
                            ) { scope.launch { health.syncNow() } }
                        }
                    }
                    item { Text(stringResource(R.string.hc_note), color = c.textDim, fontSize = 14.sp) }
                }
            }
        }
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    val c = Fc.colors
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card)) { content() }
}

@Composable
private fun NavLine(icon: ImageVector, title: String, subtitle: String? = null, onClick: () -> Unit) {
    val c = Fc.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = c.text, fontSize = 18.sp)
            if (subtitle != null) Text(subtitle, color = c.textDim, fontSize = 14.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.textDim)
    }
}

@Composable
private fun SwitchLine(icon: ImageVector, f: Feature, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Fc.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.text, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(f.title), color = c.text, fontSize = 18.sp)
            f.desc?.let { Text(stringResource(it), color = c.textDim, fontSize = 14.sp) }
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = c.accent))
    }
}
