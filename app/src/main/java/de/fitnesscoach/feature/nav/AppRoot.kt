package de.fitnesscoach.feature.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.fitnesscoach.AppContainer
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.settings.AppSettings
import de.fitnesscoach.feature.exercises.CustomExerciseScreen
import de.fitnesscoach.feature.exercises.ExerciseBrowserScreen
import de.fitnesscoach.feature.exercises.ExerciseInfoScreen
import de.fitnesscoach.feature.exercises.PickerMode
import de.fitnesscoach.feature.home.HomeScreen
import de.fitnesscoach.feature.progress.ProgressScreen
import de.fitnesscoach.feature.settings.ChangelogScreen
import de.fitnesscoach.feature.settings.SettingsScreen
import de.fitnesscoach.feature.setup.SetupScreen
import de.fitnesscoach.feature.summary.CycleSummaryScreen
import de.fitnesscoach.feature.summary.SummaryScreen
import de.fitnesscoach.feature.update.UpdateGate
import de.fitnesscoach.feature.workout.ExerciseScreen
import de.fitnesscoach.feature.workout.WorkoutOverviewScreen

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("no container") }
val LocalSettings = staticCompositionLocalOf { AppSettings() }
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

object Routes {
    const val SETUP = "setup"
    const val MAIN = "main"
    fun workout(sessionId: String) = "workout/$sessionId"
    fun exercise(sessionId: String, seId: String) = "exercise/$sessionId/$seId"
    fun summary(sessionId: String, fresh: Boolean) = "summary/$sessionId?fresh=$fresh"
    fun cycle(cycleId: String) = "cycle/$cycleId"
    fun picker(mode: PickerMode, target: String) = "picker/${mode.name}/$target"
    fun info(exerciseId: String, tab: Int = 0) = "info/${android.net.Uri.encode(exerciseId)}?tab=$tab"
    fun progressExercise(exerciseId: String) = "progress/${android.net.Uri.encode(exerciseId)}"
    fun generator(studioId: String) = "generator/$studioId"
    fun adjust(studioId: String, cycleId: String) = "adjust/$studioId/$cycleId"
    fun customEdit(id: String?) = if (id == null) "custom" else "custom?id=${android.net.Uri.encode(id)}"
    const val CUSTOM = "custom"
    const val CHANGELOG = "changelog"
    const val HEALTH = "health"
    const val ARCHIVE = "archive"
    fun settingsSection(name: String) = "settings/$name"
}

@Composable
fun AppRoot(container: AppContainer, settings: AppSettings) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val pendingRecap by de.fitnesscoach.feature.recap.RecapLink.pending.collectAsState()
    LaunchedEffect(pendingRecap) {
        pendingRecap?.let { route ->
            nav.navigate(route)
            de.fitnesscoach.feature.recap.RecapLink.clear()
        }
    }
    CompositionLocalProvider(
        LocalContainer provides container, LocalSettings provides settings, LocalSnackbar provides snackbar,
        de.fitnesscoach.core.designsystem.LocalPhotoImages provides settings.on(de.fitnesscoach.core.settings.Feature.PHOTO_IMAGES),
    ) {
        Box(Modifier.fillMaxSize().background(Fc.colors.background)) {
            NavHost(nav, startDestination = if (settings.setupDone) Routes.MAIN else Routes.SETUP) {
                composable(Routes.SETUP) {
                    SetupScreen(onDone = { nav.navigate(Routes.MAIN) { popUpTo(Routes.SETUP) { inclusive = true } } })
                }
                composable(Routes.MAIN) { MainTabs(nav) }
                composable("workout/{sid}", arguments = listOf(navArgument("sid") { type = NavType.StringType })) { e ->
                    WorkoutOverviewScreen(nav, e.arguments?.getString("sid").orEmpty())
                }
                composable("exercise/{sid}/{se}") { e ->
                    ExerciseScreen(nav, e.arguments?.getString("sid").orEmpty(), e.arguments?.getString("se").orEmpty())
                }
                composable(
                    "summary/{sid}?fresh={fresh}",
                    arguments = listOf(navArgument("fresh") { type = NavType.BoolType; defaultValue = false }),
                ) { e ->
                    SummaryScreen(nav, e.arguments?.getString("sid").orEmpty(), e.arguments?.getBoolean("fresh") ?: false)
                }
                composable("cycle/{cid}") { e -> CycleSummaryScreen(nav, e.arguments?.getString("cid").orEmpty()) }
                composable("picker/{mode}/{target}") { e ->
                    val mode = runCatching { PickerMode.valueOf(e.arguments?.getString("mode").orEmpty()) }.getOrDefault(PickerMode.BROWSE)
                    ExerciseBrowserScreen(nav, mode, e.arguments?.getString("target").orEmpty())
                }
                composable(
                    "info/{ex}?tab={tab}",
                    arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 }),
                ) { e ->
                    ExerciseInfoScreen(nav, e.arguments?.getString("ex").orEmpty(), e.arguments?.getInt("tab") ?: 0)
                }
                composable(
                    "custom?id={id}",
                    arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
                ) { e -> CustomExerciseScreen(nav, e.arguments?.getString("id")) }
                composable("progress/{ex}") { e -> de.fitnesscoach.feature.progress.ExerciseProgressScreen(nav, e.arguments?.getString("ex").orEmpty()) }
                composable("generator/{sid}") { e -> de.fitnesscoach.feature.generator.GeneratorScreen(nav, e.arguments?.getString("sid").orEmpty()) }
                composable("adjust/{sid}/{cid}") { e ->
                    de.fitnesscoach.feature.generator.AdjustPlanScreen(nav, e.arguments?.getString("sid").orEmpty(), e.arguments?.getString("cid").orEmpty())
                }
                composable(Routes.CHANGELOG) { ChangelogScreen(nav) }
                composable(Routes.HEALTH) { de.fitnesscoach.feature.health.HealthScreen(nav) }
                composable(Routes.ARCHIVE) { de.fitnesscoach.feature.home.ArchiveScreen(nav) }
                composable("recap/{period}/{anchor}") { e ->
                    de.fitnesscoach.feature.recap.RecapScreen(nav, e.arguments?.getString("period").orEmpty(), e.arguments?.getString("anchor").orEmpty())
                }
                composable("settings/{section}") { e -> de.fitnesscoach.feature.settings.SettingsSectionScreen(nav, e.arguments?.getString("section").orEmpty()) }
            }
            UpdateGate()
        }
    }
}

private data class Tab(val label: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
private fun MainTabs(nav: NavHostController) {
    val c = Fc.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        Tab(R.string.tab_training, Icons.Filled.FitnessCenter),
        Tab(R.string.tab_exercises, Icons.Filled.ViewList),
        Tab(R.string.tab_progress, Icons.Filled.Insights),
        Tab(R.string.tab_settings, Icons.Filled.Settings),
    )
    Scaffold(
        containerColor = c.background,
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
        bottomBar = {
            NavigationBar(containerColor = c.card) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(t.icon, null) },
                        label = { Text(stringResource(t.label), fontWeight = FontWeight.SemiBold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = c.accent, selectedTextColor = c.accent, indicatorColor = c.field,
                            unselectedIconColor = c.textDim, unselectedTextColor = c.textDim,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            de.fitnesscoach.core.designsystem.FitnessBackground(LocalSettings.current.background)
            when (tab) {
                0 -> HomeScreen(nav)
                1 -> ExerciseBrowserScreen(nav, PickerMode.BROWSE, "")
                2 -> ProgressScreen(nav)
                else -> SettingsScreen(nav)
            }
        }
    }
}
