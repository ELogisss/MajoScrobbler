package dev.elogisss.majoscrobbler.maloja

import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

internal val malojaJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

private const val MAX_RAW_BODY_LENGTH = 1024

internal sealed interface HttpOutcome {
    data class Response(
        val code: Int,
        val headers: Headers,
        val body: String,
        val url: HttpUrl,
    ) : HttpOutcome

    data class Failure(val cause: IOException) : HttpOutcome
}

internal fun normalizeBaseUrl(baseUrl: String): HttpUrl {
    val trimmed = baseUrl.trim().trimEnd('/')
    require(trimmed.isNotEmpty()) { "Base URL must not be blank" }
    val url = trimmed.toHttpUrlOrNull()
        ?: throw IllegalArgumentException("Invalid base URL: $baseUrl")
    require(url.scheme == "http" || url.scheme == "https") {
        "Base URL must use http or https"
    }
    require(url.query == null && url.fragment == null) {
        "Base URL must not contain a query or fragment"
    }
    return url
}

internal fun baseUrlString(baseUrl: String): String = baseUrl.trim().trimEnd('/')

internal fun apiUrl(baseUrl: String, endpoint: String): HttpUrl.Builder =
    "$baseUrl/apis/mlj_1/$endpoint".toHttpUrl().newBuilder()

internal fun HttpUrl.Builder.addText(name: String, value: String?) {
    if (value != null) addQueryParameter(name, value)
}

internal fun HttpUrl.Builder.addFlag(name: String, value: Boolean?) {
    if (value != null) addQueryParameter(name, if (value) "yes" else "no")
}

internal fun HttpUrl.Builder.addRepeated(name: String, values: List<String>) {
    values.forEach { addQueryParameter(name, it) }
}

internal suspend fun executeRequest(
    client: OkHttpClient,
    request: Request,
    readBody: Boolean = true,
): HttpOutcome =
    suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resume(HttpOutcome.Failure(e))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                val outcome = try {
                    response.use { result ->
                        HttpOutcome.Response(
                            code = result.code,
                            headers = result.headers,
                            body = if (readBody) result.body?.string().orEmpty() else "",
                            url = result.request.url,
                        )
                    }
                } catch (e: IOException) {
                    HttpOutcome.Failure(e)
                }
                if (continuation.isActive) {
                    continuation.resume(outcome)
                }
            }
        })
    }

internal fun isJsonObjectBody(body: String): Boolean =
    runCatching { malojaJson.parseToJsonElement(body) is JsonObject }.getOrDefault(false)

internal fun parseApiError(statusCode: Int, body: String): MalojaApiError {
    val root = try {
        malojaJson.parseToJsonElement(body) as? JsonObject
    } catch (_: Exception) {
        null
    }
    val errorElement = root?.get("error")
    val shortBody = body.takeIf { it.isNotBlank() }?.take(MAX_RAW_BODY_LENGTH)

    if (errorElement is JsonObject) {
        val type = (errorElement["type"] as? JsonPrimitive)?.contentOrNull
        val desc = (errorElement["desc"] as? JsonPrimitive)?.contentOrNull
        val value = errorElement["value"]?.takeUnless { it is JsonNull }
        return MalojaApiError(
            statusCode = statusCode,
            type = type,
            value = value,
            desc = desc,
            rawBody = shortBody,
        )
    }
    if (errorElement is JsonPrimitive && errorElement.isString) {
        return MalojaApiError(
            statusCode = statusCode,
            desc = errorElement.content,
            rawBody = shortBody,
        )
    }
    return MalojaApiError(
        statusCode = statusCode,
        desc = "HTTP $statusCode",
        rawBody = shortBody,
    )
}

internal fun <T> decodeApiResponse(
    outcome: HttpOutcome,
    deserializer: DeserializationStrategy<T>,
): MalojaResult<T> = when (outcome) {
    is HttpOutcome.Failure -> MalojaResult.NetworkError(outcome.cause)
    is HttpOutcome.Response -> {
        if (outcome.code in 200..299) {
            try {
                MalojaResult.Success(malojaJson.decodeFromString(deserializer, outcome.body))
            } catch (e: Exception) {
                MalojaResult.ApiError(
                    MalojaApiError(
                        statusCode = outcome.code,
                        type = "invalid_response",
                        desc = e.message ?: "Invalid JSON response",
                        rawBody = outcome.body.take(MAX_RAW_BODY_LENGTH),
                    ),
                )
            }
        } else {
            MalojaResult.ApiError(parseApiError(outcome.code, outcome.body))
        }
    }
}

internal fun parseRetryAfterSeconds(header: String?): Long {
    val seconds = header?.trim()?.toLongOrNull()
    return if (seconds != null && seconds >= 0) seconds else 15L
}

internal fun HttpUrl.isHttpScheme(): Boolean = scheme == "http" || scheme == "https"
