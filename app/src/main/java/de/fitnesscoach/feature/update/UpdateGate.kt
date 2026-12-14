package de.fitnesscoach.feature.update

import de.fitnesscoach.core.designsystem.dialogEdge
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
import androidx.compose.ui.unit.sp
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
    /** Bestätigungs-Dialog von Android, der aus dem Vordergrund gestartet werden soll */
    val confirm = MutableStateFlow<android.content.Intent?>(null)
    /** Fehler der Installation (Grund + Text von Android) */
    val result = MutableStateFlow<Pair<InstallResult, String>?>(null)
    @Volatile var dialogVisible = false
    fun offer(info: UpdateInfo) { offered.value = info; result.value = null }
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

    val failure by UpdateState.result.collectAsStateWithLifecycle()
    val confirm by UpdateState.confirm.collectAsStateWithLifecycle()
    var installing by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(confirm) {
        confirm?.let { runCatching { context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }; UpdateState.confirm.value = null }
    }
    LaunchedEffect(failure) { if (failure != null) installing = false }

    val info = offered ?: run { UpdateState.dialogVisible = false; return }
    UpdateState.dialogVisible = true
    val busy = progress >= 0 || installing
    val close = { UpdateState.offered.value = null; UpdateState.result.value = null; UpdateState.dialogVisible = false }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        containerColor = c.raised, modifier = Modifier.dialogEdge(),
        title = { Text(stringResource(R.string.update_available, info.version), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (progress >= 0) {
                    LinearProgressIndicator(progress = { progress }, color = c.accent)
                    Text(stringResource(R.string.downloading), color = c.textDim)
                }
                if (installing) {
                    LinearProgressIndicator(color = c.accent)
                    Text(stringResource(R.string.update_installing), color = c.textDim)
                }
                if (error) Text(stringResource(R.string.update_failed), color = c.danger)
                failure?.let { (r, msg) ->
                    Text(stringResource(R.string.update_not_installed), color = c.danger, fontWeight = FontWeight.Bold)
                    Text(stringResource(r.text), color = c.text)
                    if (msg.isNotBlank()) Text(msg, color = c.textDim, fontSize = 12.sp)
                }
                if (failure == null) Text(info.notes.replace("###", "").replace("##", "").trim(), color = c.text)
            }
        },
        confirmButton = {
            val f = failure?.first
            if (f == InstallResult.SIGNATURE || f == InstallResult.NOT_NEWER) {
                // einmalig von Hand: Release-Seite öffnen
                Button(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(container.updates.releasesUrl))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }) { Text(stringResource(R.string.update_open_github)) }
            } else Button(enabled = !busy, onClick = {
                if (!container.updates.canInstall()) {
                    container.updates.openInstallPermissionSettings()
                } else {
                    val retry = failure != null // zweiter Versuch → System-Installer statt Session
                    progress = 0f; error = false; UpdateState.result.value = null
                    scope.launch {
                        val apk = container.updates.download(info) { p -> progress = p }
                        progress = -1f
                        if (apk == null) { error = true; return@launch }
                        when (container.updates.precheck(apk)) {
                            UpdateManager.Precheck.SIGNATURE_MISMATCH -> UpdateState.result.value = InstallResult.SIGNATURE to ""
                            UpdateManager.Precheck.NOT_NEWER -> UpdateState.result.value = InstallResult.NOT_NEWER to ""
                            UpdateManager.Precheck.INVALID -> error = true
                            UpdateManager.Precheck.OK -> {
                                if (retry) {
                                    runCatching { container.updates.installWithSystemInstaller(apk) }
                                        .onFailure { e -> UpdateState.result.value = InstallResult.FAILED to (e.message ?: "") }
                                    return@launch
                                }
                                installing = true
                                runCatching { container.updates.install(apk) }
                                    .onFailure { e -> installing = false; UpdateState.result.value = InstallResult.FAILED to (e.message ?: "") }
                            }
                        }
                    }
                }
            }) { Text(stringResource(if (failure != null) R.string.retry else R.string.install)) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { close() }) { Text(stringResource(if (failure != null) R.string.close else R.string.later)) }
        },
    )
}
