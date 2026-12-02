package de.fitnesscoach.feature.setup

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import androidx.work.WorkManager
import de.fitnesscoach.BuildConfig
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.designsystem.SecondaryButton
import de.fitnesscoach.core.designsystem.SegmentTabs
import de.fitnesscoach.core.settings.ThemeMode
import de.fitnesscoach.data.exercisedb.ImageDownloadWorker
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSettings
import de.fitnesscoach.feature.settings.RepoDialog
import kotlinx.coroutines.launch

/** Ersteinrichtung: eine Entscheidung pro Seite, große Bilder (SPEC 3). */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val c = Fc.colors
    val container = LocalContainer.current
    val settings = LocalSettings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var studioName by rememberSaveable { mutableStateOf("") }
    var repoDialog by remember { mutableStateOf(false) }
    val defaultStudio = stringResource(R.string.default_studio_name)
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val lastStep = 4

    Column(Modifier.fillMaxSize().padding(Dim.pad)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..lastStep).forEach { i ->
                Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(if (i <= step) c.accent else c.field))
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (step) {
                0 -> {
                    StepIcon(Icons.Filled.Language)
                    StepTitle(stringResource(R.string.setup_welcome))
                    StepText(stringResource(R.string.setup_language))
                    SegmentTabs(listOf("Deutsch", "English"), if (settings.language == "de") 0 else 1) { i ->
                        val lang = if (i == 0) "de" else "en"
                        scope.launch {
                            container.settings.setLanguage(lang)
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
                        }
                    }
                }
                1 -> {
                    StepIcon(Icons.Filled.Storage)
                    StepTitle(stringResource(R.string.setup_storage_title))
                    StepText(stringResource(R.string.setup_storage_text))
                    PrimaryButton(stringResource(R.string.connect_github)) { repoDialog = true }
                    if (settings.dataRepo.isNotBlank()) Text("✓ " + settings.dataRepo, color = c.positive, fontWeight = FontWeight.Bold)
                    SecondaryButton(stringResource(R.string.local_only), Modifier.fillMaxWidth()) { step++ }
                }
                2 -> {
                    StepIcon(Icons.Filled.CloudDownload)
                    StepTitle(stringResource(R.string.setup_images_title))
                    StepText(stringResource(R.string.setup_images_text))
                    val infos by remember { WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(ImageDownloadWorker.WORK_NAME) }
                        .collectAsStateWithLifecycle(initialValue = emptyList())
                    val info = infos.firstOrNull()
                    val done = info?.progress?.getInt(ImageDownloadWorker.KEY_DONE, 0) ?: 0
                    val total = info?.progress?.getInt(ImageDownloadWorker.KEY_TOTAL, 0) ?: 0
                    when {
                        info?.state == WorkInfo.State.SUCCEEDED || container.catalog.imagesComplete() ->
                            Text("✓ " + stringResource(R.string.images_complete), color = c.positive, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        info != null && !info.state.isFinished -> {
                            LinearProgressIndicator(progress = { if (total > 0) done.toFloat() / total else 0f }, color = c.accent, modifier = Modifier.fillMaxWidth())
                            Text(stringResource(R.string.downloading_n_of, done, total), color = c.textDim)
                            StepText(stringResource(R.string.setup_images_background))
                        }
                        else -> PrimaryButton(stringResource(R.string.download_images)) { ImageDownloadWorker.start(context) }
                    }
                }
                3 -> {
                    StepIcon(Icons.Filled.FitnessCenter)
                    StepTitle(stringResource(R.string.setup_studio_title))
                    StepText(stringResource(R.string.setup_studio_text))
                    OutlinedTextField(studioName, { studioName = it }, placeholder = { Text(defaultStudio) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                else -> {
                    StepIcon(Icons.Filled.Palette)
                    StepTitle(stringResource(R.string.appearance))
                    val modes = listOf(ThemeMode.SYSTEM, ThemeMode.DARK, ThemeMode.LIGHT)
                    SegmentTabs(
                        listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_dark), stringResource(R.string.theme_light)),
                        modes.indexOf(settings.theme),
                    ) { i -> scope.launch { container.settings.setTheme(modes[i]) } }
                    Spacer(Modifier.height(16.dp))
                    StepIcon(Icons.Filled.NotificationsActive)
                    StepText(stringResource(R.string.setup_permissions_text))
                    if (Build.VERSION.SDK_INT >= 33) {
                        SecondaryButton(stringResource(R.string.allow_notifications), Modifier.fillMaxWidth()) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (BuildConfig.UPDATE_REPO.isNotBlank() && !container.updates.canInstall()) {
                        SecondaryButton(stringResource(R.string.allow_updates), Modifier.fillMaxWidth()) { container.updates.openInstallPermissionSettings() }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (step > 0) SecondaryButton(stringResource(R.string.back), Modifier.weight(1f)) { step-- }
            Box(Modifier.weight(2f)) {
                PrimaryButton(stringResource(if (step == lastStep) R.string.finish_setup else R.string.next)) {
                    if (step == 2 && !container.catalog.imagesComplete()) ImageDownloadWorker.start(context)
                    if (step < lastStep) step++ else scope.launch {
                        if (container.repo.dao.studiosOnce().isEmpty()) container.repo.createStudio(studioName.ifBlank { defaultStudio })
                        container.settings.setSetupDone(true)
                        onDone()
                    }
                }
            }
        }
    }
    if (repoDialog) RepoDialog(onDismiss = { repoDialog = false })
}

@Composable private fun StepIcon(icon: ImageVector) {
    val c = Fc.colors
    Box(Modifier.size(120.dp).clip(CircleShape).background(c.card), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = c.accent, modifier = Modifier.size(64.dp))
    }
}

@Composable private fun StepTitle(t: String) =
    Text(t, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = Fc.colors.text, textAlign = TextAlign.Center)

@Composable private fun StepText(t: String) =
    Text(t, color = Fc.colors.textDim, fontSize = 17.sp, textAlign = TextAlign.Center)
