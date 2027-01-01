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
import kotlinx.coroutines.flow.Flow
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

/** Conexión del servicio con margen inicial para que Android lo enlace. */
internal enum class ScrobblerConnectionState { CHECKING, CONNECTED, DISCONNECTED }

@OptIn(ExperimentalCoroutinesApi::class)
internal fun scrobblerConnectionState(
    connected: Flow<Boolean>,
    graceMs: Long = CONNECT_GRACE_MS,
): Flow<ScrobblerConnectionState> = connected.transformLatest { value ->
    if (value) {
        emit(ScrobblerConnectionState.CONNECTED)
    } else {
        // Emite de inmediato para que la pantalla de estado no se quede en blanco; el aviso de
        // desconectado espera al margen de enlace.
        emit(ScrobblerConnectionState.CHECKING)
        delay(graceMs)
        emit(ScrobblerConnectionState.DISCONNECTED)
    }
}

internal fun scrobblerStatusProblem(
    accessGranted: Boolean,
    connection: ScrobblerConnectionState,
    serverConfigured: Boolean,
): ScrobblerProblem? = when {
    !accessGranted -> ScrobblerProblem.NO_ACCESS
    connection == ScrobblerConnectionState.CHECKING -> null
    else -> scrobblerProblem(
        accessGranted = accessGranted,
        connected = connection == ScrobblerConnectionState.CONNECTED,
        serverConfigured = serverConfigured,
    )
}

/** Estado del scrobbler compartido por el aviso global y el submenú de Ajustes. */
@OptIn(ExperimentalCoroutinesApi::class)
class ScrobblerStatusViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = (application as MajoScrobblerApp).container.settingsRepository
    private val permissions = MutableStateFlow(readPermissions())
    private val dismissed = MutableStateFlow(false)

    private val connected = scrobblerConnectionState(ScrobblerRuntime.connected)

    val uiState: StateFlow<ScrobblerStatusUiState> = combine(
        permissions,
        connected,
        settings.serverUrl.map { it.isNotBlank() },
        settings.statusNotificationEnabled,
        dismissed,
    ) { (access, battery), connection, server, notification, isDismissed ->
        ScrobblerStatusUiState(
            loaded = true,
            problem = scrobblerStatusProblem(access, connection, server),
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
}

private const val CONNECT_GRACE_MS = 5_000L
