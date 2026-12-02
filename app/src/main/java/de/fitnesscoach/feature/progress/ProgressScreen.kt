package de.fitnesscoach.feature.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FcCard
import de.fitnesscoach.core.ui.LockedLazyColumn
import de.fitnesscoach.core.util.Fmt
import de.fitnesscoach.feature.nav.LocalContainer
import de.fitnesscoach.feature.nav.Routes
import java.text.DateFormat
import java.util.Date

/** Reiter Fortschritt – 1.0: Trainingshistorie. Diagramme folgen mit 1.2 (SPEC 16). */
@Composable
fun ProgressScreen(nav: NavHostController) {
    val c = Fc.colors
    val container = LocalContainer.current
    val sessions by container.repo.dao.finishedSessions().collectAsStateWithLifecycle(initialValue = emptyList())
    val months = remember(sessions) { sessions.map { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it.startedAt)) } }
    Column(Modifier.fillMaxSize()) {
        Text(stringResource(R.string.tab_progress), style = androidx.compose.material3.MaterialTheme.typography.headlineMedium, color = c.text,
            modifier = Modifier.padding(horizontal = Dim.pad, vertical = 10.dp))
        LockedLazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(Dim.pad), verticalArrangement = Arrangement.spacedBy(10.dp),
            bubble = { i -> months.getOrNull(i - 1)?.takeLast(4) },
        ) {
            item {
                Text(stringResource(R.string.charts_coming), color = c.textDim, fontSize = 15.sp)
            }
            if (sessions.isEmpty()) item {
                Text(stringResource(R.string.no_trainings_yet), color = c.textDim, fontSize = 17.sp, modifier = Modifier.padding(top = 24.dp))
            }
            items(sessions, key = { it.id }) { s ->
                FcCard(Modifier.fillMaxWidth(), onClick = { nav.navigate(Routes.summary(s.id, fresh = false)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.planName, color = c.text, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                            Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.startedAt)), color = c.textDim)
                        }
                        Text(Fmt.duration(s.activeMillis), color = c.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
