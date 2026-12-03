package de.fitnesscoach.feature.home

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.ScreenHeader
import de.fitnesscoach.core.designsystem.SectionTitle
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.LocalSnackbar
import de.fitnesscoach.feature.nav.Routes
import kotlinx.coroutines.launch

/**
 * Archiv (SPEC 4.4): archivierte Pläne und Studios – nichts wird gelöscht.
 * Antippen holt zurück; ein Plan kommt in sein Studio (archiviertes Studio kommt mit).
 */
@Composable
fun ArchiveScreen(nav: NavHostController) {
    val c = Fc.colors
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val dao = container.repo.dao
    val plans by dao.archivedPlans().collectAsStateWithLifecycle(initialValue = emptyList())
    val studios by dao.archivedStudios().collectAsStateWithLifecycle(initialValue = emptyList())
    val allStudios by dao.studios().collectAsStateWithLifecycle(initialValue = emptyList())
    val names = (allStudios + studios).associate { it.id to it.name }
    val restoredText = stringResource(R.string.restored)
    var deleteId by remember { mutableStateOf<de.fitnesscoach.data.db.PlanEntity?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.archive_title), onBack = { nav.popBackStack() })
        LockedLazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (plans.isEmpty() && studios.isEmpty()) item { Text(stringResource(R.string.archive_empty), color = c.textDim, fontSize = 17.sp) }
            if (plans.isNotEmpty()) item { SectionTitle(stringResource(R.string.plans)) }
            items(plans, key = { "p_" + it.id }) { p ->
                ArchiveRow(Icons.AutoMirrored.Filled.ListAlt, p.name, names[p.studioId], onDelete = { deleteId = p }) {
                    scope.launch {
                        container.repo.restorePlan(p.id)
                        snackbar.showSnackbar(restoredText.format(p.name))
                    }
                }
            }
            if (studios.isNotEmpty()) item { SectionTitle(stringResource(R.string.studios)) }
            items(studios, key = { "s_" + it.id }) { s ->
                ArchiveRow(Icons.Filled.FitnessCenter, s.name, null) {
                    scope.launch {
                        container.repo.restoreStudio(s.id)
                        snackbar.showSnackbar(restoredText.format(s.name))
                        nav.popBackStack(Routes.MAIN, false)
                    }
                }
            }
        }
    }
    deleteId?.let { p ->
        de.fitnesscoach.core.designsystem.ConfirmDialog(
            title = stringResource(R.string.delete_plan_q, p.name), text = stringResource(R.string.delete_plan_forever_text),
            confirm = stringResource(R.string.delete_forever), dismiss = stringResource(R.string.cancel), danger = true,
            onConfirm = { deleteId = null; scope.launch { container.repo.deletePlan(p.id) } },
            onDismiss = { deleteId = null },
        )
    }
}

@Composable
private fun ArchiveRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?, onDelete: (() -> Unit)? = null, onRestore: () -> Unit) {
    val c = Fc.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dim.cardRadius)).background(c.card).clickable(onClick = onRestore)
            .heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = c.textDim, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            title + (sub?.let { "  ·  $it" } ?: ""), color = c.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (onDelete != null) {
            androidx.compose.material3.IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, stringResource(R.string.delete), tint = c.danger, modifier = Modifier.size(26.dp))
            }
        }
        Icon(Icons.Filled.Unarchive, stringResource(R.string.restore_from_archive), tint = c.accent, modifier = Modifier.size(28.dp))
    }
}
