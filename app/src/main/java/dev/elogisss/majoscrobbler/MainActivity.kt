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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.detection.ListenerRebinder
import dev.elogisss.majoscrobbler.detection.ScrobbleStatusNotifier
import dev.elogisss.majoscrobbler.ui.AppRoot
import dev.elogisss.majoscrobbler.ui.MajoScrobblerNavHost
import dev.elogisss.majoscrobbler.ui.appearance.TextScaleRecommendationGate
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        ListenerRebinder.from(this).ensureConnected()
        // Por si se concedió el permiso de notificaciones fuera de la app.
        ScrobbleStatusNotifier.refresh(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ScrobbleStatusNotifier.start(applicationContext)
        setContent {
            val app = LocalContext.current.applicationContext as MajoScrobblerApp
            val systemDensity = LocalDensity.current
            val appearanceFlow = remember(app) { app.container.appearanceRepository.options }
            val appearanceState by appearanceFlow.collectAsStateWithLifecycle(
                initialValue = null,
            )
            val appearance = appearanceState ?: AppearanceOptions()
            MajoScrobblerTheme(options = appearance) {
                var showBottomBar by remember { mutableStateOf(false) }
                AppRoot(options = appearance, showBottomBar = showBottomBar) {
                    MajoScrobblerRoot(
                        appearance = appearance,
                        appearanceLoaded = appearanceState != null,
                        systemDensity = systemDensity,
                        onMainNavigationVisibilityChanged = { showBottomBar = it },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MajoScrobblerRoot(
    appearance: AppearanceOptions,
    appearanceLoaded: Boolean,
    systemDensity: Density,
    onMainNavigationVisibilityChanged: (Boolean) -> Unit,
) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as MajoScrobblerApp
    val settings = remember { app.container.settingsRepository }
    val onboardingCompleted by settings.onboardingCompleted
        .collectAsStateWithLifecycle(initialValue = null)

    val completed = onboardingCompleted
    if (completed == null || !appearanceLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LoadingIndicator(color = MaterialTheme.colorScheme.primary)
        }
    } else {
        TextScaleRecommendationGate(
            appearance = appearance,
            systemDensity = systemDensity,
        ) {
            MajoScrobblerNavHost(
                startWithOnboarding = !completed,
                onMainNavigationVisibilityChanged = onMainNavigationVisibilityChanged,
            )
        }
    }
}
