package de.fitnesscoach.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.settings.Feature
import de.fitnesscoach.core.util.now
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Gefundenes Update, das als Pop-up angeboten wird. */
object UpdateState {
    val offered = MutableStateFlow<UpdateInfo?>(null)
    fun offer(info: UpdateInfo) { offered.value = info }
}

private const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L

/** Prüft beim Start (max. alle 6 h) und zeigt „Update verfügbar – Installieren / Später“. */
@Composable
fun UpdateGate() {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val scope = rememberCoroutineScope()
    val offered by UpdateState.offered.collectAsStateWithLifecycle()
    var progress by remember { mutableFloatStateOf(-1f) }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (settings.setupDone && settings.on(Feature.AUTO_UPDATE_CHECK) && container.updates.enabled &&
            now() - settings.lastUpdateCheck > CHECK_INTERVAL_MS
        ) {
            container.settings.setLastUpdateCheck(now())
            container.updates.check()?.let { UpdateState.offer(it) }
        }
    }

    val info = offered ?: return
    AlertDialog(
        onDismissRequest = { if (progress < 0) UpdateState.offered.value = null },
        containerColor = c.card,
        title = { Text(stringResource(R.string.update_available, info.version), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (progress >= 0) {
                    LinearProgressIndicator(progress = { progress }, color = c.accent)
                    Text(stringResource(R.string.downloading), color = c.textDim)
                }
                if (error) Text(stringResource(R.string.update_failed), color = c.danger)
                Text(info.notes.replace("###", "").replace("##", "").trim(), color = c.text)
            }
        },
        confirmButton = {
            Button(enabled = progress < 0, onClick = {
                if (!container.updates.canInstall()) {
                    container.updates.openInstallPermissionSettings()
                } else {
                    progress = 0f; error = false
                    scope.launch {
                        val f = container.updates.download(info) { p -> progress = p }
                        if (f == null) { error = true; progress = -1f }
                        else { container.updates.install(f); progress = -1f; UpdateState.offered.value = null }
                    }
                }
            }) { Text(stringResource(R.string.install)) }
        },
        dismissButton = {
            TextButton(enabled = progress < 0, onClick = { UpdateState.offered.value = null }) { Text(stringResource(R.string.later)) }
        },
    )
}
