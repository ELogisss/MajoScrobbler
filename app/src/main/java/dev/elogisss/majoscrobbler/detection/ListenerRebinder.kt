package dev.elogisss.majoscrobbler.detection

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService

/**
 * Recupera el servicio de escucha cuando Android no lo vuelve a enlazar (p. ej. tras actualizar
 * la app): el permiso sigue concedido, pero no llega ningún evento de reproducción.
 */
internal class ListenerRebinder(
    private val isAccessGranted: () -> Boolean,
    private val isConnected: () -> Boolean,
    private val requestRebind: () -> Unit,
    private val toggleComponent: () -> Unit,
    private val schedule: (delayMs: Long, action: () -> Unit) -> Unit,
) {
    private var pending = false

    /** Pide el reenlace y, si no basta, reinicia el componente. [onFinished] se llama siempre. */
    fun ensureConnected(onFinished: () -> Unit = {}) {
        if (pending || isConnected() || !isAccessGranted()) {
            onFinished()
            return
        }
        pending = true
        requestRebind()
        schedule(REBIND_TIMEOUT_MS) {
            pending = false
            if (!isConnected() && isAccessGranted()) {
                toggleComponent()
                requestRebind()
            }
            onFinished()
        }
    }

    companion object {
        const val REBIND_TIMEOUT_MS = 3_000L

        /** Lo actualiza [ScrobbleDetectionService] al conectarse y desconectarse. */
        @Volatile
        var connected: Boolean = false

        private var instance: ListenerRebinder? = null

        /** Instancia del proceso; usar solo desde el hilo principal. */
        fun from(context: Context): ListenerRebinder =
            instance ?: create(context.applicationContext).also { instance = it }

        private fun create(context: Context): ListenerRebinder {
            val component = ComponentName(context, ScrobbleDetectionService::class.java)
            val handler = Handler(Looper.getMainLooper())
            return ListenerRebinder(
                isAccessGranted = {
                    Settings.Secure.getString(
                        context.contentResolver,
                        "enabled_notification_listeners",
                    )?.split(':')?.any { ComponentName.unflattenFromString(it) == component } == true
                },
                isConnected = { connected },
                requestRebind = { NotificationListenerService.requestRebind(component) },
                toggleComponent = {
                    val packages = context.packageManager
                    packages.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                    packages.setComponentEnabledSetting(
                        component,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                },
                schedule = { delayMs, action -> handler.postDelayed(action, delayMs) },
            )
        }
    }
}
