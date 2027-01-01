package dev.elogisss.majoscrobbler.detection

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reenlaza el servicio de escucha tras actualizar la app, sin esperar a que se abra. */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val result = goAsync()
        ListenerRebinder.from(context).ensureConnected { result.finish() }
    }
}
