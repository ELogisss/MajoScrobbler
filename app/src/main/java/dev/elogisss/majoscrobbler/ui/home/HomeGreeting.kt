package dev.elogisss.majoscrobbler.ui.home

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/** Momento del día usado para elegir la frase de Inicio. */
enum class DayPart { MADRUGADA, MANANA, MEDIODIA, TARDE, NOCHE }

/** Estación meteorológica del año. */
enum class Season { PRIMAVERA, VERANO, OTONO, INVIERNO }

/** Hemisferio deducido de la región del dispositivo. */
enum class Hemisphere { NORTH, SOUTH }

/** Frase local de Inicio con las condiciones en las que puede aparecer. */
data class GreetingPhrase(
    val text: String,
    val dayParts: Set<DayPart> = emptySet(),
    val weekdays: Set<DayOfWeek> = emptySet(),
    val seasons: Set<Season> = emptySet(),
)

/** Lista local de frases en español, amplia y con tono musical y cercano. */
val HomeGreetingPhrases: List<GreetingPhrase> = listOf(
    // Frases generales, sin estación ni franja concreta.
    GreetingPhrase("Tu música te está esperando."),
    GreetingPhrase("Un buen momento para escuchar."),
    GreetingPhrase("Ponle ritmo a lo que venga."),
    GreetingPhrase("Hoy suena mejor que ayer."),
    GreetingPhrase("Cada pista guarda algo de ti."),
    GreetingPhrase("Que no falte buena música."),
    GreetingPhrase("Escucha, guarda, recuerda."),
    GreetingPhrase("Tus canciones también son memoria."),
    GreetingPhrase("Suena algo que te guste."),
    GreetingPhrase("Lo que oyes importa; aquí queda."),
    GreetingPhrase("El día suena mejor con música."),
    GreetingPhrase("Un scrobble más y seguimos."),

    // Por momento del día.
    GreetingPhrase("Madrugada de canciones tranquilas.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("Silencio afuera, música adentro.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("Para insomnes, una buena lista.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("La noche aún te presta canciones.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("Buenos días, playlist puesta.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Arranca el día con buen sonido.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Mañana, café y una canción.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Primeras horas, primeros temas.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Mediodía: pausa y buena música.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("Hora de comer con banda sonora.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("Un tema para cruzar el mediodía.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("A medio día, que suene algo bueno.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("Tarde de temas que acompañan.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("Baja el sol, sube el volumen.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("La tarde pide otra canción.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("Sigue la tarde a su ritmo.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("La noche es mejor con música.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("Últimas canciones del día.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("Buenas noches, buen sonido.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("Cierra el día con tu canción.", dayParts = setOf(DayPart.NOCHE)),

    // Por día de la semana.
    GreetingPhrase("Lunes: empieza con buen ritmo.", weekdays = setOf(DayOfWeek.MONDAY)),
    GreetingPhrase("Nuevo lunes, nueva lista.", weekdays = setOf(DayOfWeek.MONDAY)),
    GreetingPhrase("Martes, otro día, otra canción.", weekdays = setOf(DayOfWeek.TUESDAY)),
    GreetingPhrase("Martes para descubrir sonidos.", weekdays = setOf(DayOfWeek.TUESDAY)),
    GreetingPhrase("Mitad de semana, buena música.", weekdays = setOf(DayOfWeek.WEDNESDAY)),
    GreetingPhrase("Mitad de semana, buen ritmo.", weekdays = setOf(DayOfWeek.WEDNESDAY)),
    GreetingPhrase("Jueves: casi viernes y música.", weekdays = setOf(DayOfWeek.THURSDAY)),
    GreetingPhrase("Jueves: sube el ánimo con música.", weekdays = setOf(DayOfWeek.THURSDAY)),
    GreetingPhrase("Viernes, hora de soltar el ritmo.", weekdays = setOf(DayOfWeek.FRIDAY)),
    GreetingPhrase("Por fin viernes: dale al play.", weekdays = setOf(DayOfWeek.FRIDAY)),
    GreetingPhrase("Sábado de música sin prisas.", weekdays = setOf(DayOfWeek.SATURDAY)),
    GreetingPhrase("Sábado: volumen arriba.", weekdays = setOf(DayOfWeek.SATURDAY)),
    GreetingPhrase("Domingo lento y buenas canciones.", weekdays = setOf(DayOfWeek.SUNDAY)),
    GreetingPhrase("Domingo para escuchar con calma.", weekdays = setOf(DayOfWeek.SUNDAY)),

    // Por estación (solo cuando se conoce el hemisferio).
    GreetingPhrase("Primavera: florece tu playlist.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Suena a primavera.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Música para días que estiran.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Primavera y canciones nuevas.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Días largos, temas frescos.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Verano: sol, brisa y buen ritmo.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Canciones para noches de verano.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("El verano suena mejor fuerte.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Verano de playlists interminables.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Calor afuera, música fresca.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Otoño: lluvia y buena música.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Tarde de otoño, canción cálida.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Suena a otoño y a recuerdos.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Otoño para escuchar despacio.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Días grises, temas que abrigan.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Invierno: abrigo y canciones.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Suena a invierno, suena a hogar.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Invierno: playlist caliente.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Invierno para escuchar con calma.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Frío fuera, música que abriga.", seasons = setOf(Season.INVIERNO)),
)

private val NorthernCountries = setOf(
    "ES", "MX", "US", "CA", "GL", "BM", "PM",
    "PT", "FR", "IT", "DE", "GB", "IE", "NL", "BE", "LU", "CH", "AT",
    "PL", "CZ", "SK", "HU", "RO", "BG", "GR", "SE", "NO", "FI", "DK", "IS",
    "UA", "BY", "RU", "TR", "MA", "DZ", "TN", "LY", "EG",
    "SA", "AE", "QA", "KW", "OM", "YE", "IQ", "IR", "IL", "JO", "LB", "SY",
    "IN", "PK", "BD", "NP", "BT", "CN", "JP", "KR", "KP", "MN", "TW", "HK", "MO",
    "KZ", "UZ", "TM", "KG", "TJ", "AF", "TH", "VN", "LA", "KH", "MM", "PH",
    "MY", "SG", "BN", "LK", "MV",
    "CU", "JM", "HT", "DO", "PR", "BS", "BB", "TT", "PA", "CR", "NI", "HN",
    "SV", "GT", "BZ", "KY", "TC", "VG", "VI", "AW", "CW", "BQ", "SX", "MF", "BL",
)

private val SouthernCountries = setOf(
    "AR", "BO", "BR", "CL", "CO", "EC", "PE", "PY", "SR", "GY", "UY", "VE",
    "FK", "GF", "GS", "ZA", "LS", "SZ", "NA", "BW", "ZW", "ZM", "MZ", "MG",
    "MU", "RE", "SC", "KM", "YT", "TZ", "AO", "CD", "CG", "MW", "RW", "BI",
    "AU", "NZ", "PG", "FJ", "TO", "WS", "VU", "SB", "NC", "PF", "CK", "NU", "TK",
    "TL", "ID",
)

/** Deduce el hemisferio a partir del código ISO del país; `null` si no se puede saber. */
fun hemisphereForCountry(countryCode: String?): Hemisphere? {
    val code = countryCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
    if (code.length != 2) return null
    return when (code) {
        in NorthernCountries -> Hemisphere.NORTH
        in SouthernCountries -> Hemisphere.SOUTH
        else -> null
    }
}

/** Franja horaria de la frase según la hora local. */
fun dayPartFor(time: LocalTime): DayPart = when (time.hour) {
    in 0..5 -> DayPart.MADRUGADA
    in 6..11 -> DayPart.MANANA
    in 12..14 -> DayPart.MEDIODIA
    in 15..20 -> DayPart.TARDE
    else -> DayPart.NOCHE
}

/** Estación meteorológica según hemisferio; `null` si no se conoce el hemisferio. */
fun seasonFor(date: LocalDate, hemisphere: Hemisphere?): Season? {
    val northern = when (date.monthValue) {
        3, 4, 5 -> Season.PRIMAVERA
        6, 7, 8 -> Season.VERANO
        9, 10, 11 -> Season.OTONO
        else -> Season.INVIERNO
    }
    return when (hemisphere) {
        Hemisphere.NORTH -> northern
        Hemisphere.SOUTH -> when (northern) {
            Season.PRIMAVERA -> Season.OTONO
            Season.VERANO -> Season.INVIERNO
            Season.OTONO -> Season.PRIMAVERA
            Season.INVIERNO -> Season.VERANO
        }

        null -> null
    }
}

/** Frases candidatas para una fecha, franja y hemisferio, sin frases de estación si no se sabe. */
fun homeGreetingCandidates(
    date: LocalDate,
    dayPart: DayPart,
    hemisphere: Hemisphere?,
): List<GreetingPhrase> {
    val season = seasonFor(date, hemisphere)
    return HomeGreetingPhrases.filter { phrase ->
        (phrase.dayParts.isEmpty() || dayPart in phrase.dayParts) &&
            (phrase.weekdays.isEmpty() || date.dayOfWeek in phrase.weekdays) &&
            (phrase.seasons.isEmpty() || (season != null && season in phrase.seasons))
    }
}

/**
 * Elige la frase de Inicio de forma pura y estable: misma fecha, franja y hemisferio producen
 * siempre la misma frase; distintas fechas/franjas/estaciones cambian la selección.
 */
fun selectHomeGreeting(
    date: LocalDate,
    time: LocalTime,
    hemisphere: Hemisphere?,
): String {
    val dayPart = dayPartFor(time)
    val candidates = homeGreetingCandidates(date, dayPart, hemisphere)
    val seasonOrdinal = seasonFor(date, hemisphere)?.ordinal ?: -1
    val seed = date.toEpochDay() * 31L + dayPart.ordinal * 17L + seasonOrdinal * 13L
    val index = Math.floorMod(seed, candidates.size.toLong()).toInt()
    return candidates[index].text
}

/** Estación del año para el dispositivo según la región del locale principal. */
fun deviceHemisphere(locale: Locale = Locale.getDefault()): Hemisphere? =
    hemisphereForCountry(locale.country)
