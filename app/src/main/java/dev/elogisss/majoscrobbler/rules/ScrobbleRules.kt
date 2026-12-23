package dev.elogisss.majoscrobbler.rules

import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

/** Campo de la pista sobre el que actúa una regla. */
enum class RuleField(val yamlName: String) {
    ARTIST("artist"),
    TITLE("title"),
    ALBUM("album"),
    ALBUM_ARTIST("albumArtist");

    companion object {
        fun fromYamlName(value: String): RuleField? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Buscar y reemplazar independiente para un campo concreto. */
data class FieldReplacement(
    val pattern: String,
    val replacement: String = "",
)

/** Regla de transformación o bloqueo de scrobbles. */
sealed interface ScrobbleRule {
    val id: String
    /** Nombre visible de la regla; vacío conserva el comportamiento antiguo. */
    val name: String
    val pattern: String
    /** Paquetes de app a los que se limita; vacío = todas. */
    val apps: Set<String>
    val enabled: Boolean
    /** `true` = Regex sensible a mayúsculas (comportamiento antiguo; los patrones usan `(?i)`). */
    val caseSensitive: Boolean
    /** Si es `false`, tras coincidir esta regla no se procesan las siguientes. */
    val continueOnMatch: Boolean

    data class Replacement(
        override val id: String,
        override val pattern: String = "",
        val replacement: String = "",
        val fields: Set<RuleField> = setOf(RuleField.TITLE),
        override val apps: Set<String> = emptySet(),
        override val enabled: Boolean = true,
        override val name: String = "",
        /** Reemplazos independientes por campo; si está vacío se usa `pattern`/`replacement` para `fields`. */
        val replacements: Map<RuleField, FieldReplacement> = emptyMap(),
        override val caseSensitive: Boolean = true,
        override val continueOnMatch: Boolean = true,
        /** `true` reemplaza todas las coincidencias; `false` solo la primera. */
        val replaceAll: Boolean = true,
    ) : ScrobbleRule {
        /** Operaciones efectivas por campo, manteniendo compatibilidad con el modelo antiguo. */
        fun effectiveReplacements(): Map<RuleField, FieldReplacement> =
            if (replacements.isNotEmpty()) {
                replacements
            } else {
                fields.associateWith { FieldReplacement(pattern = pattern, replacement = replacement) }
            }
    }

    data class Block(
        override val id: String,
        override val pattern: String,
        /** Campo concreto; `null` comprueba artista, título, álbum y artista del álbum. */
        val field: RuleField? = null,
        val exact: Boolean = false,
        override val apps: Set<String> = emptySet(),
        override val enabled: Boolean = true,
        override val name: String = "",
        override val caseSensitive: Boolean = true,
        override val continueOnMatch: Boolean = true,
        /** Si se indica, solo bloquea cuando esta clave falta en los metadatos de la sesión. */
        val unlessMetadataKey: String? = null,
    ) : ScrobbleRule

    /** Extrae campos con grupos con nombre del título (`artist`, `track`, `album`, `albumArtist`). */
    data class Extract(
        override val id: String,
        override val pattern: String,
        override val apps: Set<String> = emptySet(),
        override val enabled: Boolean = true,
        override val name: String = "",
        override val caseSensitive: Boolean = true,
        override val continueOnMatch: Boolean = true,
    ) : ScrobbleRule
}

/** Listas de apps permitidas/bloqueadas por paquete. */
data class AppFilterConfig(
    val allowedApps: Set<String> = emptySet(),
    val blockedApps: Set<String> = emptySet(),
) {
    fun allows(packageName: String): Boolean {
        if (packageName.isBlank()) return blockedApps.isEmpty() && allowedApps.isEmpty()
        if (packageName in blockedApps) return false
        return allowedApps.isEmpty() || packageName in allowedApps
    }
}

data class ScrobbleRulesConfig(
    val rules: List<ScrobbleRule> = emptyList(),
    val apps: AppFilterConfig = AppFilterConfig(),
)

/** Datos de entrada de una pista antes de encolarla. */
data class ScrobbleCandidate(
    val artists: List<String>,
    val title: String,
    val album: String?,
    val appPackage: String,
    val albumArtists: List<String> = emptyList(),
    val metadataKeys: Set<String> = emptySet(),
)

sealed interface RuleOutcome {
    data class Keep(val candidate: ScrobbleCandidate) : RuleOutcome
    data class Blocked(val reason: String) : RuleOutcome
    data class Replaced(val candidate: ScrobbleCandidate, val appliedRuleIds: List<String>) : RuleOutcome
}

/** Valida una expresión regular y devuelve un mensaje claro si es inválida. */
fun validateRegex(pattern: String): String? {
    if (pattern.isEmpty()) return "La expresión regular está vacía"
    return try {
        Pattern.compile(pattern)
        null
    } catch (e: PatternSyntaxException) {
        "Expresión regular inválida: ${e.description}"
    }
}

/**
 * Aplica el filtro de apps, las reglas de bloqueo y las de reemplazo/extracción en ese orden.
 * Una regex inválida se ignora (no rompe el servicio); la UI la rechaza al crearla.
 */
class ScrobbleRulesEngine(val config: ScrobbleRulesConfig) {
    fun apply(candidate: ScrobbleCandidate): RuleOutcome {
        if (!config.apps.allows(candidate.appPackage)) {
            return RuleOutcome.Blocked("app no permitida: ${candidate.appPackage}")
        }

        for (rule in config.rules) {
            if (rule !is ScrobbleRule.Block || !rule.enabled || !appliesToApp(rule, candidate.appPackage)) {
                continue
            }
            val regex = if (rule.exact) null else compile(rule.pattern, rule.caseSensitive)
            val fields = rule.field?.let { listOf(it) } ?: RuleField.entries
            val matched = fields.any { field ->
                val values = valuesOf(candidate, field)
                values.any { value ->
                    if (rule.exact) {
                        if (rule.caseSensitive) value == rule.pattern
                        else value.equals(rule.pattern, ignoreCase = true)
                    } else {
                        regex?.containsMatchIn(value) == true
                    }
                }
            }
            val key = rule.unlessMetadataKey
            if (matched && (key == null || key !in candidate.metadataKeys)) {
                return RuleOutcome.Blocked("regla de bloqueo ${rule.id}")
            }
        }

        var artists = candidate.artists
        var title = candidate.title
        var album = candidate.album
        var albumArtists = candidate.albumArtists
        val applied = mutableListOf<String>()
        for (rule in config.rules) {
            if (!rule.enabled || !appliesToApp(rule, candidate.appPackage)) {
                continue
            }
            when (rule) {
                is ScrobbleRule.Block -> Unit
                is ScrobbleRule.Replacement -> {
                    var matched = false
                    var changed = false
                    for ((field, op) in rule.effectiveReplacements()) {
                        val regex = compile(op.pattern, rule.caseSensitive) ?: continue
                        when (field) {
                            RuleField.ARTIST -> {
                                val next = artists.map { value ->
                                    replaceValue(value, regex, op.replacement, rule.replaceAll, onMatch = { matched = true })
                                }
                                if (next != artists) { artists = next; changed = true }
                            }

                            RuleField.TITLE -> {
                                val next = replaceValue(title, regex, op.replacement, rule.replaceAll, onMatch = { matched = true })
                                if (next != title) { title = next; changed = true }
                            }

                            RuleField.ALBUM -> {
                                val current = album
                                if (current != null) {
                                    val next = replaceValue(current, regex, op.replacement, rule.replaceAll, onMatch = { matched = true })
                                    if (next != current) { album = next; changed = true }
                                }
                            }

                            RuleField.ALBUM_ARTIST -> {
                                val next = albumArtists.map { value ->
                                    replaceValue(value, regex, op.replacement, rule.replaceAll, onMatch = { matched = true })
                                }
                                if (next != albumArtists) { albumArtists = next; changed = true }
                            }
                        }
                    }
                    if (changed) applied += rule.id
                    if (matched && !rule.continueOnMatch) break
                }

                is ScrobbleRule.Extract -> {
                    val regex = compile(rule.pattern, rule.caseSensitive) ?: continue
                    val match = regex.find(title)
                    var changed = false
                    if (match != null) {
                        fun group(name: String): String? =
                            runCatching { match.groups[name]?.value }
                                .getOrNull()
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }

                        group("track")?.let { value ->
                            if (value != title) { title = value; changed = true }
                        }
                        group("artist")?.let { value ->
                            val next = listOf(value)
                            if (next != artists) { artists = next; changed = true }
                        }
                        group("album")?.let { value ->
                            if (value != album) { album = value; changed = true }
                        }
                        group("albumArtist")?.let { value ->
                            val next = listOf(value)
                            if (next != albumArtists) { albumArtists = next; changed = true }
                        }
                    }
                    if (changed) applied += rule.id
                    if (match != null && !rule.continueOnMatch) break
                }
            }
        }

        val result = candidate.copy(
            artists = artists,
            title = title,
            album = album,
            albumArtists = albumArtists,
        )
        return if (applied.isEmpty()) {
            RuleOutcome.Keep(result)
        } else {
            RuleOutcome.Replaced(result, applied)
        }
    }

    private fun replaceValue(
        value: String,
        regex: Regex,
        replacement: String,
        replaceAll: Boolean,
        onMatch: () -> Unit,
    ): String {
        if (!regex.containsMatchIn(value)) return value
        onMatch()
        return if (replaceAll) regex.replace(value, replacement) else regex.replaceFirst(value, replacement)
    }

    private fun appliesToApp(rule: ScrobbleRule, appPackage: String): Boolean =
        rule.apps.isEmpty() || appPackage in rule.apps

    private fun compile(pattern: String, caseSensitive: Boolean): Regex? =
        runCatching {
            if (caseSensitive) Regex(pattern) else Regex(pattern, RegexOption.IGNORE_CASE)
        }.getOrNull()

    private fun valuesOf(candidate: ScrobbleCandidate, field: RuleField): List<String> = when (field) {
        RuleField.ARTIST -> candidate.artists
        RuleField.TITLE -> listOf(candidate.title)
        RuleField.ALBUM -> listOfNotNull(candidate.album)
        RuleField.ALBUM_ARTIST -> candidate.albumArtists
    }
}

/** Resultado de aplicar reglas a un scrobble ya listo para la cola. `null` = bloqueado. */
fun ScrobbleRulesConfig.filterForQueue(
    pending: dev.elogisss.majoscrobbler.data.PendingScrobble,
    appPackage: String,
    metadataKeys: Set<String> = emptySet(),
): dev.elogisss.majoscrobbler.data.PendingScrobble? {
    val candidate = ScrobbleCandidate(
        artists = pending.artists,
        title = pending.title,
        album = pending.album,
        appPackage = appPackage,
        albumArtists = pending.albumArtists,
        metadataKeys = metadataKeys,
    )
    return when (val outcome = ScrobbleRulesEngine(this).apply(candidate)) {
        is RuleOutcome.Blocked -> null
        is RuleOutcome.Keep -> pending
        is RuleOutcome.Replaced -> pending.copy(
            artists = outcome.candidate.artists,
            title = outcome.candidate.title,
            album = outcome.candidate.album,
            albumArtists = outcome.candidate.albumArtists,
        )
    }
}

/** Presets listos para añadir desde la pantalla de reglas. */
object RulePresets {
    val remastered = ScrobbleRule.Replacement(
        id = "preset-remastered",
        name = "Quitar Remastered",
        pattern = """(?i)\s*[\(\[\-]?\s*(remaster(ed|izado)?|remaster\s*\d{0,4})\s*[\)\]]?\s*""",
        replacement = "",
        fields = setOf(RuleField.TITLE),
    )

    val singleEp = ScrobbleRule.Replacement(
        id = "preset-single-ep",
        name = "Quitar Single/EP",
        pattern = """(?i)\s*[\(\[\-]?\s*(single|ep)\s*[\)\]]?\s*$""",
        replacement = "",
        fields = setOf(RuleField.TITLE, RuleField.ALBUM),
    )

    val explicitClean = ScrobbleRule.Replacement(
        id = "preset-explicit-clean",
        name = "Quitar Explicit/Clean",
        pattern = """(?i)\s*(?:[\(\[]\s*(?:explicit|clean)\s*[\)\]]|[-\u2013\u2014]\s*(?:explicit|clean))\s*""",
        replacement = "",
        fields = setOf(RuleField.TITLE, RuleField.ALBUM),
    )

    val albumVersion = ScrobbleRule.Replacement(
        id = "preset-album-version",
        name = "Quitar Album version",
        pattern = """(?i)\s*(?:[\(\[]\s*album\s+version\s*[\)\]]|[-\u2013\u2014]\s*album\s+version)\s*""",
        replacement = "",
        fields = setOf(RuleField.TITLE),
    )

    val extractArtistTitle = ScrobbleRule.Extract(
        id = "preset-extract-artist-title",
        name = "Extraer Artista - Título (YouTube)",
        pattern = """(?<artist>.+) - (?<track>.+)""",
    )

    val onlySongsKoda = ScrobbleRule.Block(
        id = "preset-only-songs-koda",
        name = "Solo canciones (Koda)",
        pattern = ".*",
        field = RuleField.TITLE,
        apps = setOf("com.ivor.ivormusic"),
        unlessMetadataKey = "com.ivor.ivormusic.SONG_SOURCE",
    )

    val all: List<ScrobbleRule> = listOf(
        remastered,
        singleEp,
        explicitClean,
        albumVersion,
        extractArtistTitle,
        onlySongsKoda,
    )
}
