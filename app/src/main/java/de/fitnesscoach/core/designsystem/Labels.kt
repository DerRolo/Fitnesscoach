package de.fitnesscoach.core.designsystem

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.fitnesscoach.R

/** Übersetzte Bezeichnungen für Schlüssel aus der Übungsdatenbank. */
object Labels {
    @StringRes fun muscleRes(key: String): Int? = when (key) {
        "abdominals" -> R.string.muscle_abdominals
        "abductors" -> R.string.muscle_abductors
        "adductors" -> R.string.muscle_adductors
        "biceps" -> R.string.muscle_biceps
        "calves" -> R.string.muscle_calves
        "chest" -> R.string.muscle_chest
        "forearms" -> R.string.muscle_forearms
        "glutes" -> R.string.muscle_glutes
        "hamstrings" -> R.string.muscle_hamstrings
        "lats" -> R.string.muscle_lats
        "lower back" -> R.string.muscle_lower_back
        "middle back" -> R.string.muscle_middle_back
        "neck" -> R.string.muscle_neck
        "quadriceps" -> R.string.muscle_quadriceps
        "shoulders" -> R.string.muscle_shoulders
        "traps" -> R.string.muscle_traps
        "triceps" -> R.string.muscle_triceps
        else -> null
    }

    @StringRes fun equipmentRes(key: String?): Int = when (key) {
        "barbell" -> R.string.eq_barbell
        "dumbbell" -> R.string.eq_dumbbell
        "e-z curl bar" -> R.string.eq_ez_bar
        "cable" -> R.string.eq_cable
        "machine" -> R.string.eq_machine
        "kettlebells" -> R.string.eq_kettlebell
        "bands" -> R.string.eq_bands
        "medicine ball" -> R.string.eq_medicine_ball
        "exercise ball" -> R.string.eq_exercise_ball
        "foam roll" -> R.string.eq_foam_roll
        "body only" -> R.string.eq_body_only
        else -> R.string.eq_other
    }

    @StringRes fun levelRes(key: String?): Int = when (key) {
        "beginner" -> R.string.level_beginner
        "intermediate" -> R.string.level_intermediate
        "expert" -> R.string.level_expert
        else -> R.string.unknown
    }

    @StringRes fun categoryRes(key: String?): Int = when (key) {
        "strength" -> R.string.cat_strength
        "stretching" -> R.string.cat_stretching
        "plyometrics" -> R.string.cat_plyometrics
        "powerlifting" -> R.string.cat_powerlifting
        "olympic weightlifting" -> R.string.cat_olympic
        "strongman" -> R.string.cat_strongman
        "cardio" -> R.string.cat_cardio
        else -> R.string.unknown
    }

    @Composable fun muscle(key: String): String = muscleRes(key)?.let { stringResource(it) } ?: key
    @Composable fun equipment(key: String?): String = stringResource(equipmentRes(key))
}
