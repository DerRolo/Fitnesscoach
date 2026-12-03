package de.fitnesscoach.feature.health

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.fitnesscoach.FitnessApp
import de.fitnesscoach.R
import de.fitnesscoach.core.designsystem.Dim
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FitnessTheme
import de.fitnesscoach.core.designsystem.PrimaryButton
import de.fitnesscoach.core.settings.AppSettings

/**
 * Wird von Health Connect geöffnet („Warum braucht die App diese Daten?“).
 * Pflicht, damit Health Connect den Berechtigungs-Dialog zeigt.
 */
class HealthPrivacyActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as FitnessApp).container
        setContent {
            val settings: AppSettings? by container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
            val s = settings ?: return@setContent
            FitnessTheme(s.theme) {
                val c = Fc.colors
                Column(
                    Modifier.fillMaxSize().background(c.background).systemBarsPadding().verticalScroll(rememberScrollState()).padding(Dim.pad),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(stringResource(R.string.hc_privacy_title), color = c.text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.hc_privacy_text), color = c.text, fontSize = 17.sp)
                    PrimaryButton(stringResource(R.string.close)) { finish() }
                }
            }
        }
    }
}
