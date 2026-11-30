package com.vesper.player

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.vesper.player.data.preferences.FeedPreferencesRepository
import com.vesper.player.ui.VesperApp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var feedPreferencesRepository: FeedPreferencesRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        var onboardingCompleted by mutableStateOf<Boolean?>(null)
        splashScreen.setKeepOnScreenCondition { onboardingCompleted == null }

        lifecycleScope.launch {
            onboardingCompleted = feedPreferencesRepository.onboardingCompleted.first()
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            val completed = onboardingCompleted
            if (completed != null) {
                VesperApp(startInOnboarding = !completed)
            }
        }
    }
}
