package dev.elogisss.majoscrobbler.network

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Compara el origen (esquema, host y puerto) de dos URLs de servidor. */
object ServerOrigin {
    /**
     * `true` si las URLs cambian de esquema, host o puerto. Una URL nueva válida con la anterior
     * vacía o inválida también cuenta como cambio; una URL nueva vacía o inválida no.
     */
    fun changed(previous: String, next: String): Boolean {
        val newUrl = next.trim().toHttpUrlOrNull() ?: return false
        val oldUrl = previous.trim().toHttpUrlOrNull() ?: return true
        return oldUrl.scheme != newUrl.scheme ||
            oldUrl.host != newUrl.host ||
            oldUrl.port != newUrl.port
    }
}
