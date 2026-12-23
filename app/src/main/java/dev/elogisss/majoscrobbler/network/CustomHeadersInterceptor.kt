package dev.elogisss.majoscrobbler.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Añade las cabeceras personalizadas solo a peticiones que coinciden con la URL del servidor
 * (esquema, host y puerto). En cualquier otro destino las elimina para que OkHttp no las
 * reenvíe al seguir una redirección a otro host.
 */
class CustomHeadersInterceptor(
    private val baseUrlProvider: () -> String,
    private val headersProvider: () -> List<CustomHeader>,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val baseUrl = baseUrlProvider().trim().toHttpUrlOrNull()
        val headers = headersProvider()
        val originalCookies = request.headers("Cookie")
        val builder = request.newBuilder()

        // Quita las cabeceras configuradas antes de decidir: si el request viene de una
        // redirección que copió las cabeceras originales a otro host, no deben salir.
        headers.forEach { header ->
            val name = header.name.trim()
            if (name.isValidHeaderName()) builder.removeHeader(name)
        }
        // Cookie se reconstruye siempre: así no se duplica al pasar por los interceptores de
        // aplicación y red, y nunca sale hacia otro host.
        builder.removeHeader("Cookie")

        if (baseUrl != null && request.url.matchesServer(baseUrl)) {
            val customCookies = mutableListOf<String>()
            headers.forEach { header ->
                val name = header.name.trim()
                val value = header.value
                if (name.isValidHeaderName() && value.isNotEmpty() && value.isSafeHeaderValue()) {
                    if (name.equals("Cookie", ignoreCase = true)) {
                        customCookies += value
                    } else {
                        builder.addHeader(name, value)
                    }
                }
            }
            val mergedCookie = mergeCookieValues(originalCookies + customCookies)
            if (mergedCookie.isNotEmpty()) {
                builder.addHeader("Cookie", mergedCookie)
            }
        }
        return chain.proceed(builder.build())
    }

    private fun mergeCookieValues(values: List<String>): String =
        values.flatMap { it.split(';') }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString("; ")

    private fun HttpUrl.matchesServer(server: HttpUrl): Boolean =
        scheme.equals(server.scheme, ignoreCase = true) &&
            host.equals(server.host, ignoreCase = true) &&
            port == server.port
}

/** Construye el cliente HTTP compartido con el interceptor de cabeceras del servidor. */
object ServerHttpClient {
    fun create(
        baseUrlProvider: () -> String,
        headersProvider: () -> List<CustomHeader>,
    ): okhttp3.OkHttpClient {
        val interceptor = CustomHeadersInterceptor(baseUrlProvider, headersProvider)
        return okhttp3.OkHttpClient.Builder()
            // Aplicación: añade las cabeceras a la petición inicial.
            .addInterceptor(interceptor)
            // Red: se reevalúa en cada salto para no reenviar cabeceras a otro host.
            .addNetworkInterceptor(interceptor)
            .build()
    }
}
