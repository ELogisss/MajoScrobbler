package dev.elogisss.majoscrobbler.rules

/** Tipo de regla editable en la UI. */
enum class RuleType { REPLACEMENT, EXTRACT, BLOCK }

/** Borrador de búsqueda/reemplazo de un campo en el editor. */
data class FieldReplacementDraft(
    val pattern: String = "",
    val replacement: String = "",
)

/** Borrador completo de una regla en el editor, independiente de Android. */
data class RuleDraft(
    val type: RuleType = RuleType.REPLACEMENT,
    val name: String = "",
    val apps: Set<String> = emptySet(),
    val enabled: Boolean = true,
    val caseSensitive: Boolean = true,
    val continueOnMatch: Boolean = true,
    val replaceAll: Boolean = true,
    val fieldReplacements: Map<RuleField, FieldReplacementDraft> =
        RuleField.entries.associateWith { FieldReplacementDraft() },
    val extractPattern: String = "",
    val blockPattern: String = "",
    val blockField: RuleField? = null,
    val blockExact: Boolean = false,
    val blockUnlessMetadataKey: String = "",
) {
    fun field(field: RuleField): FieldReplacementDraft =
        fieldReplacements[field] ?: FieldReplacementDraft()

    fun withField(field: RuleField, op: FieldReplacementDraft): RuleDraft =
        copy(fieldReplacements = fieldReplacements + (field to op))

    companion object {
        fun fromRule(rule: ScrobbleRule): RuleDraft = when (rule) {
            is ScrobbleRule.Replacement -> {
                val ops = rule.effectiveReplacements()
                RuleDraft(
                    type = RuleType.REPLACEMENT,
                    name = rule.name,
                    apps = rule.apps,
                    enabled = rule.enabled,
                    caseSensitive = rule.caseSensitive,
                    continueOnMatch = rule.continueOnMatch,
                    replaceAll = rule.replaceAll,
                    fieldReplacements = RuleField.entries.associateWith { field ->
                        val op = ops[field]
                        if (op == null) {
                            FieldReplacementDraft()
                        } else {
                            FieldReplacementDraft(op.pattern, op.replacement)
                        }
                    },
                )
            }

            is ScrobbleRule.Extract -> RuleDraft(
                type = RuleType.EXTRACT,
                name = rule.name,
                apps = rule.apps,
                enabled = rule.enabled,
                caseSensitive = rule.caseSensitive,
                continueOnMatch = rule.continueOnMatch,
                extractPattern = rule.pattern,
            )

            is ScrobbleRule.Block -> RuleDraft(
                type = RuleType.BLOCK,
                name = rule.name,
                apps = rule.apps,
                enabled = rule.enabled,
                caseSensitive = rule.caseSensitive,
                continueOnMatch = rule.continueOnMatch,
                blockPattern = rule.pattern,
                blockField = rule.field,
                blockExact = rule.exact,
                blockUnlessMetadataKey = rule.unlessMetadataKey.orEmpty(),
            )
        }
    }
}

/** Problemas generales que no pertenecen a un campo concreto. */
enum class RuleDraftProblem { NO_REPLACEMENT_FIELDS }

/** Resultado de validar un borrador; los errores de regex van junto a su campo. */
data class RuleDraftValidation(
    val fieldErrors: Map<RuleField, String> = emptyMap(),
    val extractError: String? = null,
    val blockError: String? = null,
    val generalError: RuleDraftProblem? = null,
) {
    val isValid: Boolean
        get() = fieldErrors.isEmpty() &&
            extractError == null &&
            blockError == null &&
            generalError == null
}

fun validateRuleDraft(draft: RuleDraft): RuleDraftValidation = when (draft.type) {
    RuleType.REPLACEMENT -> {
        val active = draft.fieldReplacements.filterValues { it.pattern.isNotEmpty() }
        val errors = active.mapNotNull { (field, op) ->
            validateRegex(op.pattern)?.let { field to it }
        }.toMap()
        RuleDraftValidation(
            fieldErrors = errors,
            generalError = if (active.isEmpty()) RuleDraftProblem.NO_REPLACEMENT_FIELDS else null,
        )
    }

    RuleType.EXTRACT -> RuleDraftValidation(
        extractError = validateRegex(draft.extractPattern),
    )

    RuleType.BLOCK -> RuleDraftValidation(
        blockError = validateRegex(draft.blockPattern),
    )
}

/** Construye la regla definitiva a partir de un borrador ya validado. */
fun RuleDraft.toRule(id: String): ScrobbleRule = when (type) {
    RuleType.REPLACEMENT -> {
        val ops = fieldReplacements
            .filterValues { it.pattern.isNotEmpty() }
            .mapValues { (_, op) -> FieldReplacement(op.pattern, op.replacement) }
        ScrobbleRule.Replacement(
            id = id,
            pattern = "",
            replacement = "",
            fields = ops.keys,
            apps = apps,
            enabled = enabled,
            name = name.trim(),
            replacements = ops,
            caseSensitive = caseSensitive,
            continueOnMatch = continueOnMatch,
            replaceAll = replaceAll,
        )
    }

    RuleType.EXTRACT -> ScrobbleRule.Extract(
        id = id,
        pattern = extractPattern,
        apps = apps,
        enabled = enabled,
        name = name.trim(),
        caseSensitive = caseSensitive,
        continueOnMatch = continueOnMatch,
    )

    RuleType.BLOCK -> ScrobbleRule.Block(
        id = id,
        pattern = blockPattern,
        field = blockField,
        exact = blockExact,
        apps = apps,
        enabled = enabled,
        name = name.trim(),
        caseSensitive = caseSensitive,
        continueOnMatch = continueOnMatch,
        unlessMetadataKey = blockUnlessMetadataKey.trim().takeIf { it.isNotEmpty() },
    )
}

/** Datos de muestra editables para la vista previa del editor. */
data class RulePreviewSample(
    val artist: String = "Artista",
    val title: String = "Título (Remastered)",
    val album: String = "Álbum",
    val albumArtist: String = "",
)

private fun splitNames(value: String): List<String> =
    value.split(",").map { it.trim() }.filter { it.isNotEmpty() }

fun RulePreviewSample.toCandidate(appPackage: String): ScrobbleCandidate = ScrobbleCandidate(
    artists = splitNames(artist),
    title = title,
    album = album.takeIf { it.isNotBlank() },
    appPackage = appPackage,
    albumArtists = splitNames(albumArtist),
)

/** Aplica una regla concreta a la muestra (sin filtros globales ni otras reglas). */
fun previewRule(rule: ScrobbleRule, sample: RulePreviewSample): RuleOutcome {
    val candidate = sample.toCandidate(rule.apps.firstOrNull() ?: PREVIEW_APP_PACKAGE)
    return ScrobbleRulesEngine(ScrobbleRulesConfig(rules = listOf(rule))).apply(candidate)
}

/** Aplica el borrador si es válido; `null` mientras haya errores de validación. */
fun previewRuleDraft(draft: RuleDraft, sample: RulePreviewSample): RuleOutcome? =
    if (validateRuleDraft(draft).isValid) {
        previewRule(draft.toRule(PREVIEW_RULE_ID), sample)
    } else {
        null
    }

const val PREVIEW_RULE_ID = "preview-rule"
const val PREVIEW_APP_PACKAGE = "preview.app"

fun ScrobbleRule.withEnabled(value: Boolean): ScrobbleRule = when (this) {
    is ScrobbleRule.Replacement -> copy(enabled = value)
    is ScrobbleRule.Block -> copy(enabled = value)
    is ScrobbleRule.Extract -> copy(enabled = value)
}

/** Activa/desactiva una regla existente sin alterar su posición. */
fun List<ScrobbleRule>.withRuleEnabled(ruleId: String, enabled: Boolean): List<ScrobbleRule> =
    map { if (it.id == ruleId) it.withEnabled(enabled) else it }

/** Mueve una regla una posición arriba (`direction = -1`) o abajo (`direction = 1`). */
fun List<ScrobbleRule>.moveRule(ruleId: String, direction: Int): List<ScrobbleRule> {
    val from = indexOfFirst { it.id == ruleId }
    if (from < 0 || lastIndex < 0) return this
    val target = (from + direction).coerceIn(0, lastIndex)
    if (target == from) return this
    return toMutableList().apply {
        val rule = removeAt(from)
        add(target, rule)
    }
}

/** Inserta una regla nueva al final o reemplaza la existente conservando su posición. */
fun List<ScrobbleRule>.upsertRule(rule: ScrobbleRule): List<ScrobbleRule> {
    val index = indexOfFirst { it.id == rule.id }
    return if (index >= 0) {
        mapIndexed { i, existing -> if (i == index) rule else existing }
    } else {
        this + rule
    }
}

fun List<ScrobbleRule>.deleteRule(ruleId: String): List<ScrobbleRule> =
    filterNot { it.id == ruleId }

/**
 * Enciende o apaga un preset: si está activo se quita; si existe desactivado se reactiva;
 * si no existe se añade al final.
 */
fun List<ScrobbleRule>.togglePreset(preset: ScrobbleRule): List<ScrobbleRule> {
    val existing = firstOrNull { it.id == preset.id }
    return when {
        existing == null -> this + preset
        existing.enabled -> filterNot { it.id == preset.id }
        else -> map { if (it.id == preset.id) preset.withEnabled(true) else it }
    }
}

fun List<ScrobbleRule>.hasActivePreset(presetId: String): Boolean =
    any { it.id == presetId && it.enabled }
