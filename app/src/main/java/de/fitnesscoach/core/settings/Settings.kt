package de.fitnesscoach.core.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.fitnesscoach.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Gruppen im Optionen-Reiter (Reihenfolge = Anzeige-Reihenfolge). */
enum class SettingCategory(@StringRes val title: Int) {
    TRAINING(R.string.settings_cat_training),
    SOUND(R.string.settings_cat_sound),
    UPDATES(R.string.settings_cat_updates),
}

/**
 * Zentrale Registry aller abschaltbaren Funktionen (AI_RULES §5).
 * Neue optionale Funktion ⇒ hier eintragen ⇒ erscheint automatisch in den Optionen.
 */
enum class Feature(
    val key: String,
    val default: Boolean,
    val category: SettingCategory,
    @StringRes val title: Int,
    @StringRes val desc: Int? = null,
) {
    SUGGESTIONS("f_suggestions", true, SettingCategory.TRAINING, R.string.f_suggestions, R.string.f_suggestions_desc),
    RIR_COLUMN("f_rir_column", true, SettingCategory.TRAINING, R.string.f_rir_column, R.string.f_rir_column_desc),
    RIR_AUTO_ASK("f_rir_auto", false, SettingCategory.TRAINING, R.string.f_rir_auto, R.string.f_rir_auto_desc),
    SHOW_LBS("f_show_lbs", true, SettingCategory.TRAINING, R.string.f_show_lbs),
    SHOW_IMAGES("f_show_images", true, SettingCategory.TRAINING, R.string.f_show_images),
    KEEP_SCREEN_ON("f_keep_screen", false, SettingCategory.TRAINING, R.string.f_keep_screen, R.string.f_keep_screen_desc),
    AUTO_REST("f_auto_rest", true, SettingCategory.SOUND, R.string.f_auto_rest),
    VIBRATE_REST("f_vibrate", true, SettingCategory.SOUND, R.string.f_vibrate),
    AUTO_UPDATE_CHECK("f_update_check", true, SettingCategory.UPDATES, R.string.f_update_check),
}

/** Schieberegler-Einstellungen (0–100). */
enum class Level(val key: String, val default: Int, val category: SettingCategory, @StringRes val title: Int) {
    GET_READY_VOLUME("l_get_ready", 50, SettingCategory.SOUND, R.string.l_get_ready),
    REST_END_VOLUME("l_rest_end", 50, SettingCategory.SOUND, R.string.l_rest_end),
}

enum class ThemeMode { SYSTEM, DARK, LIGHT }

data class AppSettings(
    val features: Map<Feature, Boolean> = Feature.entries.associateWith { it.default },
    val levels: Map<Level, Int> = Level.entries.associateWith { it.default },
    val language: String = "de",
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val setupDone: Boolean = false,
    val activeStudioId: String? = null,
    val lastUpdateCheck: Long = 0L,
    val dataRepo: String = "",
) {
    fun on(f: Feature): Boolean = features[f] ?: f.default
    fun level(l: Level): Int = levels[l] ?: l.default
}

class SettingsRepository(private val context: Context) {
    private object K {
        val language = stringPreferencesKey("language")
        val theme = stringPreferencesKey("theme")
        val setupDone = booleanPreferencesKey("setup_done")
        val activeStudio = stringPreferencesKey("active_studio")
        val lastUpdateCheck = longPreferencesKey("last_update_check")
        val dataRepo = stringPreferencesKey("data_repo")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            features = Feature.entries.associateWith { p[booleanPreferencesKey(it.key)] ?: it.default },
            levels = Level.entries.associateWith { p[intPreferencesKey(it.key)] ?: it.default },
            language = p[K.language] ?: "de",
            theme = p[K.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            setupDone = p[K.setupDone] ?: false,
            activeStudioId = p[K.activeStudio],
            lastUpdateCheck = p[K.lastUpdateCheck] ?: 0L,
            dataRepo = p[K.dataRepo] ?: "",
        )
    }

    suspend fun current(): AppSettings = flow.first()

    suspend fun setFeature(f: Feature, value: Boolean) = context.dataStore.edit { it[booleanPreferencesKey(f.key)] = value }
    suspend fun setLevel(l: Level, value: Int) = context.dataStore.edit { it[intPreferencesKey(l.key)] = value.coerceIn(0, 100) }
    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[K.language] = lang }
    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[K.theme] = mode.name }
    suspend fun setSetupDone(done: Boolean) = context.dataStore.edit { it[K.setupDone] = done }
    suspend fun setActiveStudio(id: String?) = context.dataStore.edit { if (id == null) it.remove(K.activeStudio) else it[K.activeStudio] = id }
    suspend fun setLastUpdateCheck(t: Long) = context.dataStore.edit { it[K.lastUpdateCheck] = t }
    suspend fun setDataRepo(repo: String) = context.dataStore.edit { it[K.dataRepo] = repo }
}
