@file:SuppressLint("RestrictedApi")

package dev.elogisss.majoscrobbler.appearance

import android.annotation.SuppressLint
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeExpressive
import com.google.android.material.color.utilities.SchemeFruitSalad
import com.google.android.material.color.utilities.SchemeMonochrome
import com.google.android.material.color.utilities.SchemeRainbow
import com.google.android.material.color.utilities.SchemeTonalSpot
import com.google.android.material.color.utilities.SchemeVibrant
import kotlin.random.Random

/** Estilo de paleta Material para el tema personalizado. */
enum class CustomPaletteStyle(val yamlName: String) {
    TONAL_SPOT("tonal_spot"),
    VIBRANT("vibrant"),
    EXPRESSIVE("expressive"),
    FRUIT_SALAD("fruit_salad"),
    RAINBOW("rainbow"),
    MONOCHROME("monochrome"),
    ;

    companion object {
        fun fromYaml(value: String?): CustomPaletteStyle? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Nivel de contraste del esquema generado. */
enum class CustomContrast(val yamlName: String, val contrastLevel: Double) {
    LOW("low", -1.0),
    MEDIUM("medium", 0.0),
    HIGH("high", 1.0),
    ;

    companion object {
        fun fromYaml(value: String?): CustomContrast? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Ajuste de color sobre la paleta: pastel, bold o vibrante. */
enum class CustomColorStyle(val yamlName: String) {
    PASTEL("pastel"),
    BOLD("bold"),
    VIBRANT("vibrant"),
    ;

    companion object {
        fun fromYaml(value: String?): CustomColorStyle? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Parámetros completos para generar un esquema personalizado. */
data class CustomThemeSpec(
    val seedArgb: Int,
    val paletteStyle: CustomPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
    val contrast: CustomContrast = CustomContrast.MEDIUM,
    val colorStyle: CustomColorStyle = CustomColorStyle.BOLD,
    val isDark: Boolean = false,
)

/** Colores mínimos para previsualizar una semilla sin evaluar todo el esquema. */
data class CustomThemeSwatch(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val secondaryContainer: Color,
    val surfaceContainer: Color,
    val onSurface: Color,
)

/** Semillas de las tarjetas de paletas predefinidas. */
val CustomPalettePresets: List<Int> = listOf(
    0xFF0E8A83.toInt(),
    0xFF6750A4.toInt(),
    0xFF1E6FD9.toInt(),
    0xFF2E7D32.toInt(),
    0xFFB35400.toInt(),
    0xFFB3266E.toInt(),
    0xFF6D4C41.toInt(),
    0xFF455A64.toInt(),
)

/** Semillas de la cuadrícula del selector de color. */
val CustomSeedChoices: List<Int> = listOf(
    0xFF414B70.toInt(),
    0xFF1F5C78.toInt(),
    0xFF006A6A.toInt(),
    0xFF4B4F7A.toInt(),
    0xFF6B4B77.toInt(),
    0xFF4F5B8A.toInt(),
    0xFF00695C.toInt(),
    0xFF2E6B34.toInt(),
    0xFF4F6B2F.toInt(),
    0xFF6B652F.toInt(),
    0xFF7A5A1F.toInt(),
    0xFF8A5A1F.toInt(),
    0xFF8A4F1F.toInt(),
    0xFF8A3F2F.toInt(),
    0xFF8A3A4A.toInt(),
    0xFF7A3F5A.toInt(),
    0xFF5A3F6B.toInt(),
    0xFF3F4A6B.toInt(),
)

/** Fuerza alfa opaca y descarta valores inválidos o transparentes. */
fun sanitizeCustomSeedArgb(value: Int): Int = sanitizeCustomColorArgb(value)

/** True si el sistema puede aportar colores dinámicos (Android 12+). */
fun customSystemColorsAvailable(sdkInt: Int): Boolean = sdkInt >= 31

/** Fuente efectiva del esquema en modo personalizado. */
enum class CustomSchemeSource { DYNAMIC_SYSTEM, CUSTOM_ENGINE }

/** Decide si el modo personalizado usa el esquema dinámico del sistema o el motor propio. */
fun resolveCustomSchemeSource(useSystemColors: Boolean, sdkInt: Int): CustomSchemeSource =
    if (useSystemColors && customSystemColorsAvailable(sdkInt)) {
        CustomSchemeSource.DYNAMIC_SYSTEM
    } else {
        CustomSchemeSource.CUSTOM_ENGINE
    }

/** Fija el matiz absoluto (0..360) de una semilla conservando croma y tono HCT. */
fun seedWithHue(currentArgb: Int, hueDegrees: Float): Int {
    val current = Hct.fromInt(sanitizeCustomSeedArgb(currentArgb))
    val hue = ((hueDegrees % 360f) + 360f) % 360f
    return Hct.from(hue.toDouble(), current.chroma, current.tone).toInt()
}

/** Convierte una fracción 0..1 de la barra de tono en grados de matiz [0, 360). */
fun hueFromBarFraction(fraction: Float): Float =
    fraction.coerceIn(0f, 1f) * MAX_HUE_DEGREES

private const val MAX_HUE_DEGREES = 359.999f

/** Posición 0..1 del thumb de la barra a partir del matiz de una semilla. */
fun barFractionFromSeed(argb: Int): Float {
    val hue = Hct.fromInt(sanitizeCustomSeedArgb(argb)).hue
    return (hue / 360.0).toFloat().coerceIn(0f, 1f)
}

/** Elige una semilla distinta de la actual dentro de las opciones de la cuadrícula. */
fun randomCustomSeed(currentArgb: Int, random: Random): Int {
    val current = sanitizeCustomSeedArgb(currentArgb) and 0xFFFFFF
    val candidates = CustomSeedChoices.filter { (it and 0xFFFFFF) != current }
        .ifEmpty { CustomSeedChoices }
    return candidates[random.nextInt(candidates.size)]
}

/** Motor puro que traduce una semilla y preferencias Material en un ColorScheme de Compose. */
object CustomThemeEngine {
    private val dynamicColors = MaterialDynamicColors()

    fun dynamicScheme(spec: CustomThemeSpec): DynamicScheme {
        val seed = Hct.fromInt(sanitizeCustomSeedArgb(spec.seedArgb))
        val contrast = (
            spec.contrast.contrastLevel + colorStyleContrastOffset(spec.colorStyle)
        ).coerceIn(-1.0, 1.0)
        return when (spec.paletteStyle) {
            CustomPaletteStyle.TONAL_SPOT -> SchemeTonalSpot(seed, spec.isDark, contrast)
            CustomPaletteStyle.VIBRANT -> SchemeVibrant(seed, spec.isDark, contrast)
            CustomPaletteStyle.EXPRESSIVE -> SchemeExpressive(seed, spec.isDark, contrast)
            CustomPaletteStyle.FRUIT_SALAD -> SchemeFruitSalad(seed, spec.isDark, contrast)
            CustomPaletteStyle.RAINBOW -> SchemeRainbow(seed, spec.isDark, contrast)
            CustomPaletteStyle.MONOCHROME -> SchemeMonochrome(seed, spec.isDark, contrast)
        }
    }

    fun scheme(spec: CustomThemeSpec): ColorScheme {
        val dynamicScheme = dynamicScheme(spec)
        fun role(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            Color(styledArgb(spec, dynamicScheme, selector))
        return if (spec.isDark) {
            darkColorScheme(
                primary = role { it.primary() },
                onPrimary = role { it.onPrimary() },
                primaryContainer = role { it.primaryContainer() },
                onPrimaryContainer = role { it.onPrimaryContainer() },
                inversePrimary = role { it.inversePrimary() },
                secondary = role { it.secondary() },
                onSecondary = role { it.onSecondary() },
                secondaryContainer = role { it.secondaryContainer() },
                onSecondaryContainer = role { it.onSecondaryContainer() },
                tertiary = role { it.tertiary() },
                onTertiary = role { it.onTertiary() },
                tertiaryContainer = role { it.tertiaryContainer() },
                onTertiaryContainer = role { it.onTertiaryContainer() },
                background = role { it.background() },
                onBackground = role { it.onBackground() },
                surface = role { it.surface() },
                onSurface = role { it.onSurface() },
                surfaceVariant = role { it.surfaceVariant() },
                onSurfaceVariant = role { it.onSurfaceVariant() },
                surfaceTint = role { it.surfaceTint() },
                inverseSurface = role { it.inverseSurface() },
                inverseOnSurface = role { it.inverseOnSurface() },
                outline = role { it.outline() },
                outlineVariant = role { it.outlineVariant() },
                scrim = role { it.scrim() },
                error = role { it.error() },
                onError = role { it.onError() },
                errorContainer = role { it.errorContainer() },
                onErrorContainer = role { it.onErrorContainer() },
                surfaceBright = role { it.surfaceBright() },
                surfaceDim = role { it.surfaceDim() },
                surfaceContainerLowest = role { it.surfaceContainerLowest() },
                surfaceContainerLow = role { it.surfaceContainerLow() },
                surfaceContainer = role { it.surfaceContainer() },
                surfaceContainerHigh = role { it.surfaceContainerHigh() },
                surfaceContainerHighest = role { it.surfaceContainerHighest() },
                primaryFixed = role { it.primaryFixed() },
                primaryFixedDim = role { it.primaryFixedDim() },
                onPrimaryFixed = role { it.onPrimaryFixed() },
                onPrimaryFixedVariant = role { it.onPrimaryFixedVariant() },
                secondaryFixed = role { it.secondaryFixed() },
                secondaryFixedDim = role { it.secondaryFixedDim() },
                onSecondaryFixed = role { it.onSecondaryFixed() },
                onSecondaryFixedVariant = role { it.onSecondaryFixedVariant() },
                tertiaryFixed = role { it.tertiaryFixed() },
                tertiaryFixedDim = role { it.tertiaryFixedDim() },
                onTertiaryFixed = role { it.onTertiaryFixed() },
                onTertiaryFixedVariant = role { it.onTertiaryFixedVariant() },
            )
        } else {
            lightColorScheme(
                primary = role { it.primary() },
                onPrimary = role { it.onPrimary() },
                primaryContainer = role { it.primaryContainer() },
                onPrimaryContainer = role { it.onPrimaryContainer() },
                inversePrimary = role { it.inversePrimary() },
                secondary = role { it.secondary() },
                onSecondary = role { it.onSecondary() },
                secondaryContainer = role { it.secondaryContainer() },
                onSecondaryContainer = role { it.onSecondaryContainer() },
                tertiary = role { it.tertiary() },
                onTertiary = role { it.onTertiary() },
                tertiaryContainer = role { it.tertiaryContainer() },
                onTertiaryContainer = role { it.onTertiaryContainer() },
                background = role { it.background() },
                onBackground = role { it.onBackground() },
                surface = role { it.surface() },
                onSurface = role { it.onSurface() },
                surfaceVariant = role { it.surfaceVariant() },
                onSurfaceVariant = role { it.onSurfaceVariant() },
                surfaceTint = role { it.surfaceTint() },
                inverseSurface = role { it.inverseSurface() },
                inverseOnSurface = role { it.inverseOnSurface() },
                outline = role { it.outline() },
                outlineVariant = role { it.outlineVariant() },
                scrim = role { it.scrim() },
                error = role { it.error() },
                onError = role { it.onError() },
                errorContainer = role { it.errorContainer() },
                onErrorContainer = role { it.onErrorContainer() },
                surfaceBright = role { it.surfaceBright() },
                surfaceDim = role { it.surfaceDim() },
                surfaceContainerLowest = role { it.surfaceContainerLowest() },
                surfaceContainerLow = role { it.surfaceContainerLow() },
                surfaceContainer = role { it.surfaceContainer() },
                surfaceContainerHigh = role { it.surfaceContainerHigh() },
                surfaceContainerHighest = role { it.surfaceContainerHighest() },
                primaryFixed = role { it.primaryFixed() },
                primaryFixedDim = role { it.primaryFixedDim() },
                onPrimaryFixed = role { it.onPrimaryFixed() },
                onPrimaryFixedVariant = role { it.onPrimaryFixedVariant() },
                secondaryFixed = role { it.secondaryFixed() },
                secondaryFixedDim = role { it.secondaryFixedDim() },
                onSecondaryFixed = role { it.onSecondaryFixed() },
                onSecondaryFixedVariant = role { it.onSecondaryFixedVariant() },
                tertiaryFixed = role { it.tertiaryFixed() },
                tertiaryFixedDim = role { it.tertiaryFixedDim() },
                onTertiaryFixed = role { it.onTertiaryFixed() },
                onTertiaryFixedVariant = role { it.onTertiaryFixedVariant() },
            )
        }
    }

    fun roleColor(spec: CustomThemeSpec, role: (ColorScheme) -> Color): Color =
        role(scheme(spec))

    /** Esquema reducido para la pseudoprevisualización en vivo (evita recalcular 50+ roles por frame). */
    fun previewScheme(spec: CustomThemeSpec): ColorScheme {
        val dynamicScheme = dynamicScheme(spec)
        fun role(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            Color(styledArgb(spec, dynamicScheme, selector))
        return if (spec.isDark) {
            darkColorScheme(
                primary = role { it.primary() },
                onPrimary = role { it.onPrimary() },
                primaryContainer = role { it.primaryContainer() },
                onPrimaryContainer = role { it.onPrimaryContainer() },
                secondaryContainer = role { it.secondaryContainer() },
                onSecondaryContainer = role { it.onSecondaryContainer() },
                tertiaryContainer = role { it.tertiaryContainer() },
                onTertiaryContainer = role { it.onTertiaryContainer() },
                surface = role { it.surface() },
                onSurface = role { it.onSurface() },
                surfaceVariant = role { it.surfaceVariant() },
                onSurfaceVariant = role { it.onSurfaceVariant() },
                surfaceContainer = role { it.surfaceContainer() },
                surfaceContainerHigh = role { it.surfaceContainerHigh() },
                surfaceContainerHighest = role { it.surfaceContainerHighest() },
                outline = role { it.outline() },
            )
        } else {
            lightColorScheme(
                primary = role { it.primary() },
                onPrimary = role { it.onPrimary() },
                primaryContainer = role { it.primaryContainer() },
                onPrimaryContainer = role { it.onPrimaryContainer() },
                secondaryContainer = role { it.secondaryContainer() },
                onSecondaryContainer = role { it.onSecondaryContainer() },
                tertiaryContainer = role { it.tertiaryContainer() },
                onTertiaryContainer = role { it.onTertiaryContainer() },
                surface = role { it.surface() },
                onSurface = role { it.onSurface() },
                surfaceVariant = role { it.surfaceVariant() },
                onSurfaceVariant = role { it.onSurfaceVariant() },
                surfaceContainer = role { it.surfaceContainer() },
                surfaceContainerHigh = role { it.surfaceContainerHigh() },
                surfaceContainerHighest = role { it.surfaceContainerHighest() },
                outline = role { it.outline() },
            )
        }
    }

    /** Muestra ligera para tarjetas y cuadrículas: calcula solo los roles visibles. */
    fun swatch(spec: CustomThemeSpec): CustomThemeSwatch {
        val dynamicScheme = dynamicScheme(spec)
        return CustomThemeSwatch(
            primary = Color(styledArgb(spec, dynamicScheme) { it.primary() }),
            onPrimary = Color(styledArgb(spec, dynamicScheme) { it.onPrimary() }),
            primaryContainer = Color(styledArgb(spec, dynamicScheme) { it.primaryContainer() }),
            secondaryContainer = Color(styledArgb(spec, dynamicScheme) { it.secondaryContainer() }),
            surfaceContainer = Color(styledArgb(spec, dynamicScheme) { it.surfaceContainer() }),
            onSurface = Color(styledArgb(spec, dynamicScheme) { it.onSurface() }),
        )
    }

    private fun styledArgb(
        spec: CustomThemeSpec,
        dynamicScheme: DynamicScheme,
        selector: (MaterialDynamicColors) -> DynamicColor,
    ): Int = applyColorStyle(
        selector(dynamicColors).getArgb(dynamicScheme),
        spec.colorStyle,
    )

    private fun colorStyleContrastOffset(style: CustomColorStyle): Double = when (style) {
        CustomColorStyle.PASTEL -> -0.15
        CustomColorStyle.BOLD -> 0.15
        CustomColorStyle.VIBRANT -> 0.0
    }

    private fun applyColorStyle(argb: Int, style: CustomColorStyle): Int {
        val factor = when (style) {
            CustomColorStyle.PASTEL -> 0.55
            CustomColorStyle.BOLD -> 1.0
            CustomColorStyle.VIBRANT -> 1.35
        }
        if (factor == 1.0) return argb
        val hct = Hct.fromInt(argb)
        val chroma = (hct.chroma * factor).coerceIn(0.0, 120.0)
        return Hct.from(hct.hue, chroma, hct.tone).toInt()
    }
}
