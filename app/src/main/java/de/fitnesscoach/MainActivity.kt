package de.fitnesscoach

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import de.fitnesscoach.core.designsystem.Fc
import de.fitnesscoach.core.designsystem.FitnessTheme
import de.fitnesscoach.core.settings.AppSettings
import de.fitnesscoach.feature.nav.AppRoot
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : AppCompatActivity() {
    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { (application as FitnessApp).container.repo.pauseIfIdle() }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        de.fitnesscoach.feature.recap.RecapLink.set(intent.getStringExtra(de.fitnesscoach.feature.recap.RecapLink.EXTRA))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        de.fitnesscoach.feature.recap.RecapLink.set(intent?.getStringExtra(de.fitnesscoach.feature.recap.RecapLink.EXTRA))
        val container = (application as FitnessApp).container
        // Sprache: Standard Deutsch (Optionen → Sprache)
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            val lang = runBlocking { container.settings.current().language }
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
        }
        setContent {
            val settings: AppSettings? by container.settings.flow.collectAsStateWithLifecycle(initialValue = null)
            val s = settings ?: return@setContent
            FitnessTheme(s.theme) {
                Box(Modifier.fillMaxSize().background(Fc.colors.background).systemBarsPadding()) {
                    AppRoot(container, s)
                }
            }
        }
    }
}
