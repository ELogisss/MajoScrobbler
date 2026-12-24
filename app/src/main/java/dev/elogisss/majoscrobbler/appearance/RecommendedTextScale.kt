package dev.elogisss.majoscrobbler.appearance

/** Escala mínima recomendada automáticamente; nunca se baja de aquí. */
const val MIN_RECOMMENDED_TEXT_SCALE = 0.85f

/** Escala máxima que puede recomendar el ajuste automático. */
const val MAX_RECOMMENDED_TEXT_SCALE = 1f

/** Candidatas en pasos del 5 %, de mayor a menor. */
val RECOMMENDED_TEXT_SCALE_CANDIDATES: List<Float> = listOf(
    MAX_RECOMMENDED_TEXT_SCALE,
    0.95f,
    0.90f,
    MIN_RECOMMENDED_TEXT_SCALE,
)

/** Categoría de texto que se mide para decidir la escala recomendada. */
enum class TextFitRole {
    TITLE,
    TAB,
    BUTTON,
    NAV_BAR,
}

/**
 * Una medida real de texto a escala de app 1.0 (ya incluye `fontScale` del sistema y la densidad
 * de la app). [widthAtBasePx] se escala linealmente con la escala de texto candidata.
 */
data class TextFitProbe(
    val role: TextFitRole,
    val text: String,
    val widthAtBasePx: Float,
    val availableWidthPx: Float,
) {
    fun fitsAt(scale: Float): Boolean =
        widthAtBasePx * scale <= availableWidthPx + TEXT_FIT_TOLERANCE_PX
}

internal const val TEXT_FIT_TOLERANCE_PX = 0.5f

/**
 * Resultado del ajuste automático:
 * - [textScale]: valor que debe quedar en el ajuste (el manual si existe).
 * - [recommendedTextScale]: valor recomendado calculado para este dispositivo.
 * - [titlesWrapToTwoLines]: true si ni al 85 % cabe todo en una línea y los títulos deben
 *   envolver hasta dos líneas en lugar de recortarse.
 * - [appliesToCurrentSetting]: false cuando ya había un valor manual/YAML que no se debe pisar.
 */
/** Estado persistido del tamaño de texto antes de calcular la recomendación inicial. */
data class TextScaleInitializationState(
    val initialized: Boolean,
    val existingCustomScale: Float?,
)

/** Resultado del ajuste automático de escala de texto descrito en [RecommendedTextScale]. */
data class TextScaleRecommendation(
    val textScale: Float,
    val recommendedTextScale: Float,
    val titlesWrapToTwoLines: Boolean,
    val appliesToCurrentSetting: Boolean,
)

/**
 * Elige la escala más alta de [RECOMMENDED_TEXT_SCALE_CANDIDATES] en la que quepan todas las
 * medidas en una línea. Si no cabe ni al 85 %, recomienda 85 % y marca que los títulos deben
 * envolver a dos líneas. Si [existingManualScale] no es null, nunca lo sobrescribe: lo conserva
 * como [TextScaleRecommendation.textScale] aunque calcule igualmente el valor recomendado.
 */
fun selectRecommendedTextScale(
    probes: List<TextFitProbe>,
    existingManualScale: Float? = null,
): TextScaleRecommendation {
    val recommended = when (val fitting = RECOMMENDED_TEXT_SCALE_CANDIDATES.firstOrNull { scale ->
        probes.all { probe -> probe.fitsAt(scale) }
    }) {
        null -> MIN_RECOMMENDED_TEXT_SCALE to true
        else -> fitting to false
    }
    if (existingManualScale != null) {
        return TextScaleRecommendation(
            textScale = sanitizeTextScale(existingManualScale),
            recommendedTextScale = recommended.first,
            titlesWrapToTwoLines = recommended.second,
            appliesToCurrentSetting = false,
        )
    }
    return TextScaleRecommendation(
        textScale = recommended.first,
        recommendedTextScale = recommended.first,
        titlesWrapToTwoLines = recommended.second,
        appliesToCurrentSetting = true,
    )
}
