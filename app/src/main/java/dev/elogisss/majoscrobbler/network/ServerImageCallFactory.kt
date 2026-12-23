package dev.elogisss.majoscrobbler.network

import okhttp3.Authenticator
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** Cliente limpio para imágenes externas: sin interceptores, cabeceras, cookies ni credenciales. */
object ExternalImageHttpClient {
    fun create(): OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .cookieJar(CookieJar.NO_COOKIES)
        .authenticator(Authenticator.NONE)
        .build()
}

/** `true` si [url] coincide en esquema, host y puerto con la URL base del servidor. */
fun isSameServerOrigin(url: HttpUrl, baseUrl: String?): Boolean {
    val base = baseUrl?.trim()?.toHttpUrlOrNull() ?: return false
    return url.scheme.equals(base.scheme, ignoreCase = true) &&
        url.host.equals(base.host, ignoreCase = true) &&
        url.port == base.port
}

/**
 * Decide con qué cliente descarga Coil cada imagen:
 * - mismo origen que el servidor: cliente compartido (puede llevar cabeceras de proxy);
 * - otro host: solo `https`, cliente limpio y sin ninguna cabecera de la petición original.
 */
class ServerImageCallFactory(
    private val baseUrlProvider: () -> String,
    private val serverClient: OkHttpClient,
    private val externalClient: OkHttpClient,
) : Call.Factory {
    override fun newCall(request: Request): Call {
        if (isSameServerOrigin(request.url, baseUrlProvider())) {
            return serverClient.newCall(request)
        }
        require(request.url.isHttps) { "External images must use https" }
        val cleanRequest = request.newBuilder()
            .headers(Headers.headersOf())
            .build()
        return externalClient.newCall(cleanRequest)
    }
}
