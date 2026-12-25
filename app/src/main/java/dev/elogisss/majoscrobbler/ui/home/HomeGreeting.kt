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
    GreetingPhrase("Hoy el shuffle tiene buena cara."),
    GreetingPhrase("Tu historial pide otra vuelta."),
    GreetingPhrase("Alguien dejó una canción sonando."),
    GreetingPhrase("El día cabe en una buena pista."),
    GreetingPhrase("Tu próxima obsesión está a un play."),
    GreetingPhrase("Cada play deja una huella."),
    GreetingPhrase("La banda sonora no se apaga."),
    GreetingPhrase("Hay canciones que saben a casa."),
    GreetingPhrase("Tu memoria suena en estéreo."),
    GreetingPhrase("Menos ruido, más buena música."),
    GreetingPhrase("La lista de hoy se escribe oyendo."),
    GreetingPhrase("Tu oído merece un buen viaje."),
    GreetingPhrase("Suena bien, queda guardado."),
    GreetingPhrase("Cada escucha cuenta."),
    GreetingPhrase("La música también lleva diario."),
    GreetingPhrase("Otro play, otra página."),
    GreetingPhrase("Que la próxima pista sorprenda."),
    GreetingPhrase("Hoy se escucha distinto."),
    GreetingPhrase("Pon algo que te mueva el día."),
    GreetingPhrase("El volumen correcto es el tuyo."),
    GreetingPhrase("Canciones que se quedan contigo."),
    GreetingPhrase("Tu día pide banda sonora."),
    GreetingPhrase("Hay un buen tema esperando."),
    GreetingPhrase("Que nunca falte un buen bis."),

    // Por momento del día.
    GreetingPhrase("La madrugada suena mejor baja.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("Insomnio con buena compañía.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("A esta hora manda el silencio.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("Luces apagadas, música encendida.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("Para quien aún no cierra los ojos.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("La noche guarda sus mejores temas.", dayParts = setOf(DayPart.MADRUGADA)),
    GreetingPhrase("Café caliente, pista siguiente.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("La mañana arranca con un buen riff.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Primer play del día, sin prisa.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Despierta con la canción correcta.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Buenos días, volumen suave.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("La mañana tiene ritmo propio.", dayParts = setOf(DayPart.MANANA)),
    GreetingPhrase("Mediodía con buena compañía.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("Pausa larga, tema corto.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("La hora de comer pide coro.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("Un tema para mitad del día.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("Mediodía: recarga y reproduce.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("Que el mediodía suene redondo.", dayParts = setOf(DayPart.MEDIODIA)),
    GreetingPhrase("La tarde se pasa mejor cantando.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("Sol bajando, música subiendo.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("Tarde de temas que no fallan.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("Otra vuelta de tarde y playlist.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("La tarde tiene color de vinilo.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("Suena la tarde, suena bien.", dayParts = setOf(DayPart.TARDE)),
    GreetingPhrase("La noche pide buenos graves.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("Última canción, promesa seria.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("La ciudad duerme, tu música no.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("Cierra el día con broche musical.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("Noche larga, lista más larga.", dayParts = setOf(DayPart.NOCHE)),
    GreetingPhrase("Buenas noches y buen repeat.", dayParts = setOf(DayPart.NOCHE)),

    // Por día de la semana.
    GreetingPhrase("Lunes: primer play, buena victoria.", weekdays = setOf(DayOfWeek.MONDAY)),
    GreetingPhrase("Arranca el lunes a tu ritmo.", weekdays = setOf(DayOfWeek.MONDAY)),
    GreetingPhrase("Martes, buen día para descubrir.", weekdays = setOf(DayOfWeek.TUESDAY)),
    GreetingPhrase("Martes con un tema inesperado.", weekdays = setOf(DayOfWeek.TUESDAY)),
    GreetingPhrase("Miércoles y la lista sigue viva.", weekdays = setOf(DayOfWeek.WEDNESDAY)),
    GreetingPhrase("Mitad de semana, buen tema.", weekdays = setOf(DayOfWeek.WEDNESDAY)),
    GreetingPhrase("Jueves: el viernes ya se oye.", weekdays = setOf(DayOfWeek.THURSDAY)),
    GreetingPhrase("Jueves de canciones que empujan.", weekdays = setOf(DayOfWeek.THURSDAY)),
    GreetingPhrase("Viernes: volumen un punto más.", weekdays = setOf(DayOfWeek.FRIDAY)),
    GreetingPhrase("Por fin viernes y suena bien.", weekdays = setOf(DayOfWeek.FRIDAY)),
    GreetingPhrase("Sábado sin reloj, con playlist.", weekdays = setOf(DayOfWeek.SATURDAY)),
    GreetingPhrase("Sábado: que dure la canción.", weekdays = setOf(DayOfWeek.SATURDAY)),
    GreetingPhrase("Domingo lento, música cerca.", weekdays = setOf(DayOfWeek.SUNDAY)),
    GreetingPhrase("Domingo de taza grande y play.", weekdays = setOf(DayOfWeek.SUNDAY)),

    // Por estación (solo cuando se conoce el hemisferio).
    GreetingPhrase("Primavera: la playlist florece.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Días largos, temas que estiran.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Suena a verde y a canción.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Brisa nueva, pista nueva.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Abrir ventanas y subir el play.", seasons = setOf(Season.PRIMAVERA)),
    GreetingPhrase("Verano: ventanas abiertas y play.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Noches largas, canciones frescas.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Sol, sal y buena música.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("El verano suena a todo volumen.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Playlist de arena y sal.", seasons = setOf(Season.VERANO)),
    GreetingPhrase("Otoño: lluvia fuera, música dentro.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Hojas cayendo, canciones quedando.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Tarde de otoño, tema cálido.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Suena a otoño y a recuerdo.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Días grises, pistas que abrigan.", seasons = setOf(Season.OTONO)),
    GreetingPhrase("Invierno: abrigo y buenos temas.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Frío fuera, playlist caliente.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Suena a invierno y a hogar.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Noche de invierno, canción larga.", seasons = setOf(Season.INVIERNO)),
    GreetingPhrase("Invierno con ritmo propio.", seasons = setOf(Season.INVIERNO)),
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
 * Elige la frase de Inicio de forma pura: misma fecha, franja, hemisferio y [rotation] producen
 * siempre la misma frase. La rotación cambia el mensaje entre sesiones o al recargar sin perder
 * las frases propias del momento del día, el día de la semana y la estación.
 */
fun selectHomeGreeting(
    date: LocalDate,
    time: LocalTime,
    hemisphere: Hemisphere?,
    rotation: Int = 0,
): String {
    val dayPart = dayPartFor(time)
    val candidates = homeGreetingCandidates(date, dayPart, hemisphere)
    val seasonOrdinal = seasonFor(date, hemisphere)?.ordinal ?: -1
    val seed = date.toEpochDay() * 31L +
        dayPart.ordinal * 17L +
        seasonOrdinal * 13L +
        rotation.toLong() * 7L
    val index = Math.floorMod(seed, candidates.size.toLong()).toInt()
    return candidates[index].text
}

/** Estación del año para el dispositivo según la región del locale principal. */
fun deviceHemisphere(locale: Locale = Locale.getDefault()): Hemisphere? =
    hemisphereForCountry(locale.country)
