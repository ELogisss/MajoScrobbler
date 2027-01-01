package dev.elogisss.majoscrobbler.ui.status

import android.app.Application
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.detection.ScrobblerProblem
import dev.elogisss.majoscrobbler.detection.ScrobblerRuntime
import dev.elogisss.majoscrobbler.detection.isNotificationAccessGranted
import dev.elogisss.majoscrobbler.detection.scrobblerProblem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScrobblerStatusUiState(
    val loaded: Boolean = false,
    val problem: ScrobblerProblem? = null,
    val accessGranted: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val notificationEnabled: Boolean = false,
    /** Aviso descartado; solo vive lo que vive la actividad. */
    val dismissed: Boolean = false,
)

/** Estado del scrobbler compartido por el aviso global y el submenú de Ajustes. */
@OptIn(ExperimentalCoroutinesApi::class)
class ScrobblerStatusViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = (application as MajoScrobblerApp).container.settingsRepository
    private val permissions = MutableStateFlow(readPermissions())
    private val dismissed = MutableStateFlow(false)

    // Margen para que Android enlace el servicio antes de avisar de que está desconectado.
    private val connected = ScrobblerRuntime.connected.transformLatest { value ->
        if (!value) delay(CONNECT_GRACE_MS)
        emit(value)
    }

    val uiState: StateFlow<ScrobblerStatusUiState> = combine(
        permissions,
        connected,
        settings.serverUrl.map { it.isNotBlank() },
        settings.statusNotificationEnabled,
        dismissed,
    ) { (access, battery), isConnected, server, notification, isDismissed ->
        ScrobblerStatusUiState(
            loaded = true,
            problem = scrobblerProblem(access, isConnected, server),
            accessGranted = access,
            batteryUnrestricted = battery,
            notificationEnabled = notification,
            dismissed = isDismissed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScrobblerStatusUiState())

    /** Relee permisos; Android no avisa cuando cambian. */
    fun refresh() = permissions.update { readPermissions() }

    fun dismiss() {
        dismissed.value = true
    }

    fun setNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setStatusNotificationEnabled(enabled) }
    }

    private fun readPermissions(): Pair<Boolean, Boolean> {
        val context = getApplication<Application>()
        val power = context.getSystemService(PowerManager::class.java)
        return isNotificationAccessGranted(context) to
            (power?.isIgnoringBatteryOptimizations(context.packageName) == true)
    }

    private companion object {
        const val CONNECT_GRACE_MS = 5_000L
    }
}
