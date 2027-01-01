package dev.elogisss.majoscrobbler.backup

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import dev.elogisss.majoscrobbler.MAIN_APP_ID
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import kotlinx.coroutines.runBlocking

private const val METHOD_EXPORT = "export"
private const val KEY_YAML = "yaml"
private const val AUTHORITY = "$MAIN_APP_ID.config"

/**
 * Entrega la configuración (incluida la API key) a otra app firmada con la misma clave.
 * Es de solo lectura. `readPermission` no protege `call()`, así que la firma se comprueba aquí.
 */
class ConfigShareProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        if (method != METHOD_EXPORT || context.packageName != MAIN_APP_ID) return null
        val signatures = context.packageManager.checkSignatures(Binder.getCallingUid(), Process.myUid())
        if (signatures != PackageManager.SIGNATURE_MATCH) {
            throw SecurityException("Firma distinta")
        }
        val app = context.applicationContext as MajoScrobblerApp
        val yaml = runBlocking { app.container.backupManager.exportYaml(includeApiKey = true) }
        return Bundle().apply { putString(KEY_YAML, yaml) }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}

/** Lee la configuración de la app normal; `null` si no está, es antigua o la firma no coincide. */
fun readMainAppConfig(context: Context): String? = runCatching {
    val packages = context.packageManager
    // Evita aceptar configuración de otra app que haya tomado la misma authority.
    val provider = packages.resolveContentProvider(AUTHORITY, 0)
    val trusted = provider?.packageName == MAIN_APP_ID &&
        packages.checkSignatures(context.packageName, MAIN_APP_ID) == PackageManager.SIGNATURE_MATCH
    if (!trusted) return null
    context.contentResolver
        .call(Uri.parse("content://$AUTHORITY"), METHOD_EXPORT, null, null)
        ?.getString(KEY_YAML)
}.getOrNull()
