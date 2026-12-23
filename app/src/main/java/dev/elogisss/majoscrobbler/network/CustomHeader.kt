package dev.elogisss.majoscrobbler.network

/** Par nombre/valor de cabecera HTTP configurado para el servidor. */
data class CustomHeader(
    val name: String,
    val value: String,
)

private const val HEADER_TOKEN_SPECIALS = "!#$%&'*+-.^_`|~"

/** Valida un nombre de cabecera según el token RFC 7230 (sin valores ni espacios). */
fun String.isValidHeaderName(): Boolean = isNotEmpty() && all { char ->
    char.isLetterOrDigit() && char.code < 0x80 || char in HEADER_TOKEN_SPECIALS
}

/** Descarta valores que OkHttp rechazaría o que permitirían inyectar cabeceras. */
fun String.isSafeHeaderValue(): Boolean = all { char ->
    char == '\t' || char.code in 0x20..0x7E || char.code in 0x80..0xFFFF
} && '\u007f' !in this
