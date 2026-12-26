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
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.fitnesscoach.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Gruppen im Optionen-Reiter (Reihenfolge = Anzeige-Reihenfolge). */
enum class SettingCategory(@StringRes val title: Int, val ownScreen: Boolean = false) {
    TRAINING(R.string.settings_cat_training),
    SOUND(R.string.settings_cat_sound),
    SUGGESTIONS(R.string.settings_cat_suggestions),
    DATA(R.string.data),
    UPDATES(R.string.settings_cat_updates),
    /** eigener Screen „Health Connect“ (Optionen → Health Connect) */
    HEALTH(R.string.health_connect, ownScreen = true),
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
    PHOTO_IMAGES("f_photo_images", false, SettingCategory.TRAINING, R.string.f_photo_images, R.string.f_photo_images_desc),
    KEEP_SCREEN_ON("f_keep_screen", false, SettingCategory.TRAINING, R.string.f_keep_screen, R.string.f_keep_screen_desc),
    AUTO_REST("f_auto_rest", true, SettingCategory.SOUND, R.string.f_auto_rest),
    VIBRATE_REST("f_vibrate", true, SettingCategory.SOUND, R.string.f_vibrate),
    SUG_CARDS("f_sug_cards", true, SettingCategory.SUGGESTIONS, R.string.f_sug_cards, R.string.f_sug_cards_desc),
    SUG_STREAK("f_sug_streak", true, SettingCategory.SUGGESTIONS, R.string.f_sug_streak),
    SUG_MUSCLE("f_sug_muscle", true, SettingCategory.SUGGESTIONS, R.string.f_sug_muscle),
    SUG_STAGNATION("f_sug_stagnation", true, SettingCategory.SUGGESTIONS, R.string.f_sug_stagnation),
    COMEBACK_OFFER("f_comeback", true, SettingCategory.SUGGESTIONS, R.string.f_comeback, R.string.f_comeback_desc),
    DELOAD_OFFER("f_deload", true, SettingCategory.SUGGESTIONS, R.string.f_deload, R.string.f_deload_desc),
    COMEBACK_IN_STATS("f_comeback_stats", false, SettingCategory.SUGGESTIONS, R.string.f_comeback_stats),
    REMINDERS("f_reminders", true, SettingCategory.SUGGESTIONS, R.string.f_reminders, R.string.f_reminders_desc),
    REMINDER_STREAK("f_rem_streak", true, SettingCategory.SUGGESTIONS, R.string.f_rem_streak),
    REMINDER_BREAK("f_rem_break", true, SettingCategory.SUGGESTIONS, R.string.f_rem_break),
    REMINDER_PAUSED("f_rem_paused", true, SettingCategory.SUGGESTIONS, R.string.f_rem_paused),
    SHARED_WEEK("f_shared_week", false, SettingCategory.TRAINING, R.string.f_shared_week, R.string.f_shared_week_desc),
    SYNC_WIFI_ONLY("f_sync_wifi", false, SettingCategory.DATA, R.string.f_sync_wifi),
    RECAPS("f_recaps", true, SettingCategory.TRAINING, R.string.f_recaps, R.string.f_recaps_desc),
    RECAP_NOTIFY("f_recap_notify", true, SettingCategory.TRAINING, R.string.f_recap_notify, R.string.f_recap_notify_desc),
    HC_BACKGROUND("f_hc_background", false, SettingCategory.HEALTH, R.string.f_hc_background, R.string.f_hc_background_desc),
    HC_READ_WEIGHT("f_hc_read_weight", false, SettingCategory.HEALTH, R.string.f_hc_read_weight, R.string.f_hc_read_weight_desc),
    HC_WRITE_WEIGHT("f_hc_write_weight", false, SettingCategory.HEALTH, R.string.f_hc_write_weight, R.string.f_hc_write_weight_desc),
    HC_WRITE_WORKOUTS("f_hc_write_workouts", false, SettingCategory.HEALTH, R.string.f_hc_write_workouts, R.string.f_hc_write_workouts_desc),
    HC_READ_HEART_RATE("f_hc_read_hr", false, SettingCategory.HEALTH, R.string.f_hc_read_hr, R.string.f_hc_read_hr_desc),
    HC_READ_STEPS("f_hc_read_steps", false, SettingCategory.HEALTH, R.string.f_hc_read_steps, R.string.f_hc_read_steps_desc),
    AUTO_UPDATE_CHECK("f_update_check", true, SettingCategory.UPDATES, R.string.f_update_check),
}

/** Schieberegler-Einstellungen. */
enum class Level(
    val key: String, val default: Int, val category: SettingCategory, @StringRes val title: Int,
    val min: Int = 0, val max: Int = 100, val suffix: String = " %",
) {
    GET_READY_VOLUME("l_get_ready", 50, SettingCategory.SOUND, R.string.l_get_ready),
    REST_END_VOLUME("l_rest_end", 50, SettingCategory.SOUND, R.string.l_rest_end),
    COMEBACK_DAYS("l_comeback_days", 14, SettingCategory.SUGGESTIONS, R.string.l_comeback_days, 7, 60, " d"),
    DELOAD_WEEKS("l_deload_weeks", 6, SettingCategory.SUGGESTIONS, R.string.l_deload_weeks, 3, 16, " W"),
    REMINDER_HOUR("l_reminder_hour", 18, SettingCategory.SUGGESTIONS, R.string.l_reminder_hour, 6, 22, ":00"),
    /** Wochenziel bei gemeinsamer Trainingswoche über alle Studios. */
    SHARED_WEEK_TARGET("l_shared_week_target", 3, SettingCategory.TRAINING, R.string.l_shared_week_target, 1, 14, ""),
}

/** Hintergrund-Motive (eigene Grafiken, SPEC 15). */
enum class Background { NONE, PULSE, STEEL, SUNRISE, FOREST }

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
    val targetWeightKg: Double? = null,
    val background: Background = Background.NONE,
    /** offene Wiedereinstiegs-Faktoren, z. B. "0.9" */
    val comebackQueue: List<Double> = emptyList(),
    val comebackDaysOff: Int = 0,
    val dismissedCards: Set<String> = emptySet(),
    val lastBreakReminder: Long = 0L,
    /** leichte Woche aktiv bis (0 = keine) */
    val deloadUntil: Long = 0L,
    /** Beginn der letzten leichten Woche bzw. „Später“-Zeitpunkt – ab hier wird neu gezählt */
    val lastDeloadAt: Long = 0L,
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
        val targetWeight = stringPreferencesKey("target_weight")
        val background = stringPreferencesKey("background")
        val comebackQueue = stringPreferencesKey("comeback_queue")
        val comebackDays = intPreferencesKey("comeback_days_off")
        val dismissed = stringSetPreferencesKey("dismissed_cards")
        val lastBreakReminder = longPreferencesKey("last_break_reminder")
        val deloadUntil = longPreferencesKey("deload_until")
        val lastDeloadAt = longPreferencesKey("last_deload_at")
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
            targetWeightKg = p[K.targetWeight]?.toDoubleOrNull(),
            background = p[K.background]?.let { runCatching { Background.valueOf(it) }.getOrNull() } ?: Background.NONE,
            comebackQueue = p[K.comebackQueue].orEmpty().split(';').mapNotNull { it.toDoubleOrNull() },
            comebackDaysOff = p[K.comebackDays] ?: 0,
            dismissedCards = p[K.dismissed] ?: emptySet(),
            lastBreakReminder = p[K.lastBreakReminder] ?: 0L,
            deloadUntil = p[K.deloadUntil] ?: 0L,
            lastDeloadAt = p[K.lastDeloadAt] ?: 0L,
        )
    }

    suspend fun current(): AppSettings = flow.first()

    suspend fun setFeature(f: Feature, value: Boolean) = context.dataStore.edit { it[booleanPreferencesKey(f.key)] = value }
    suspend fun setLevel(l: Level, value: Int) = context.dataStore.edit { it[intPreferencesKey(l.key)] = value.coerceIn(l.min, l.max) }
    suspend fun setTargetWeight(kg: Double?) = context.dataStore.edit { if (kg == null) it.remove(K.targetWeight) else it[K.targetWeight] = kg.toString() }
    suspend fun setBackground(b: Background) = context.dataStore.edit { it[K.background] = b.name }
    suspend fun setComebackQueue(q: List<Double>, daysOff: Int) = context.dataStore.edit {
        it[K.comebackQueue] = q.joinToString(";"); it[K.comebackDays] = daysOff
    }
    suspend fun setDeload(until: Long, lastAt: Long) = context.dataStore.edit { it[K.deloadUntil] = until; it[K.lastDeloadAt] = lastAt }
    suspend fun dismissCard(key: String) = context.dataStore.edit { it[K.dismissed] = (it[K.dismissed] ?: emptySet()) + key }
    suspend fun setLastBreakReminder(t: Long) = context.dataStore.edit { it[K.lastBreakReminder] = t }
    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[K.language] = lang }
    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[K.theme] = mode.name }
    suspend fun setSetupDone(done: Boolean) = context.dataStore.edit { it[K.setupDone] = done }
    suspend fun setActiveStudio(id: String?) = context.dataStore.edit { if (id == null) it.remove(K.activeStudio) else it[K.activeStudio] = id }
    suspend fun setLastUpdateCheck(t: Long) = context.dataStore.edit { it[K.lastUpdateCheck] = t }
    suspend fun setDataRepo(repo: String) = context.dataStore.edit { it[K.dataRepo] = repo }
}
