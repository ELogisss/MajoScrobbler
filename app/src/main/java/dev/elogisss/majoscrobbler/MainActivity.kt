package dev.elogisss.majoscrobbler

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.ui.AppRoot
import dev.elogisss.majoscrobbler.ui.MajoScrobblerNavHost
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = LocalContext.current.applicationContext as MajoScrobblerApp
            val appearanceFlow = remember(app) { app.container.appearanceRepository.options }
            val appearance by appearanceFlow.collectAsStateWithLifecycle(
                initialValue = AppearanceOptions(),
            )
            MajoScrobblerTheme(options = appearance) {
                var showBottomBar by remember { mutableStateOf(false) }
                AppRoot(options = appearance, showBottomBar = showBottomBar) {
                    MajoScrobblerRoot(
                        onMainNavigationVisibilityChanged = { showBottomBar = it },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MajoScrobblerRoot(onMainNavigationVisibilityChanged: (Boolean) -> Unit) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as MajoScrobblerApp
    val settings = remember { app.container.settingsRepository }
    val onboardingCompleted by settings.onboardingCompleted
        .collectAsStateWithLifecycle(initialValue = null)

    val completed = onboardingCompleted
    if (completed == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        MajoScrobblerNavHost(
            startWithOnboarding = !completed,
            onMainNavigationVisibilityChanged = onMainNavigationVisibilityChanged,
        )
    }
}
