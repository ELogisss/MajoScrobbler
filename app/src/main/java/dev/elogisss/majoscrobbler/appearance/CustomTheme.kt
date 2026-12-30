@file:SuppressLint("RestrictedApi")

package dev.elogisss.majoscrobbler.appearance

import android.annotation.SuppressLint
import androidx.annotation.StringRes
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
import dev.elogisss.majoscrobbler.R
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

/** Parámetros completos para generar un esquema personalizado. */
data class CustomThemeSpec(
    val seedArgb: Int,
    val paletteStyle: CustomPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
    val contrast: CustomContrast = CustomContrast.MEDIUM,
    val isDark: Boolean = false,
)

/** Colores mínimos para previsualizar una semilla sin evaluar todo el esquema. */
data class CustomThemeSwatch(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val secondaryContainer: Color,
    val tertiary: Color,
    val surfaceContainer: Color,
    val onSurface: Color,
)

/** Familia cromática de una paleta prehecha. */
enum class PaletteFamily(@param:StringRes val labelRes: Int) {
    REDS_PINKS(R.string.appearance_palette_family_reds_pinks),
    ORANGES(R.string.appearance_palette_family_oranges),
    YELLOWS(R.string.appearance_palette_family_yellows),
    GREENS(R.string.appearance_palette_family_greens),
    TEALS(R.string.appearance_palette_family_teals),
    BLUES(R.string.appearance_palette_family_blues),
    PURPLES(R.string.appearance_palette_family_purples),
    NEUTRALS(R.string.appearance_palette_family_neutrals),
}

/** Paleta prehecha: nombre localizado, semilla, familia y estilo propio opcional. */
data class CustomPalette(
    @param:StringRes val nameRes: Int,
    val seedArgb: Int,
    val family: PaletteFamily,
    val paletteStyle: CustomPaletteStyle? = null,
)

/** Única lista de paletas prehechas, agrupada por familia. */
val CustomPalettes: List<CustomPalette> = listOf(
    CustomPalette(R.string.appearance_palette_cherry, 0xFFC72375.toInt(), PaletteFamily.REDS_PINKS),
    CustomPalette(R.string.appearance_palette_strawberry, 0xFFEA2A73.toInt(), PaletteFamily.REDS_PINKS),
    CustomPalette(R.string.appearance_palette_coral, 0xFF962C46.toInt(), PaletteFamily.REDS_PINKS),
    CustomPalette(R.string.appearance_palette_rose, 0xFFFA384F.toInt(), PaletteFamily.REDS_PINKS),
    CustomPalette(R.string.appearance_palette_raspberry, 0xFFAE2B29.toInt(), PaletteFamily.REDS_PINKS),
    CustomPalette(R.string.appearance_palette_garnet, 0xFFA03318.toInt(), PaletteFamily.REDS_PINKS),

    CustomPalette(R.string.appearance_palette_tangerine, 0xFFC74A23.toInt(), PaletteFamily.ORANGES),
    CustomPalette(R.string.appearance_palette_orange, 0xFFEA6A2A.toInt(), PaletteFamily.ORANGES),
    CustomPalette(R.string.appearance_palette_amber, 0xFF965A2C.toInt(), PaletteFamily.ORANGES),
    CustomPalette(R.string.appearance_palette_peach, 0xFFFA9F38.toInt(), PaletteFamily.ORANGES),
    CustomPalette(R.string.appearance_palette_terracotta, 0xFFAE7D29.toInt(), PaletteFamily.ORANGES),
    CustomPalette(R.string.appearance_palette_copper, 0xFFA07C18.toInt(), PaletteFamily.ORANGES),

    CustomPalette(R.string.appearance_palette_lemon, 0xFFC79123.toInt(), PaletteFamily.YELLOWS),
    CustomPalette(R.string.appearance_palette_gold, 0xFFEABD2A.toInt(), PaletteFamily.YELLOWS),
    CustomPalette(R.string.appearance_palette_mustard, 0xFF96882C.toInt(), PaletteFamily.YELLOWS),
    CustomPalette(R.string.appearance_palette_honey, 0xFFFAF338.toInt(), PaletteFamily.YELLOWS),
    CustomPalette(R.string.appearance_palette_corn, 0xFFA5AE29.toInt(), PaletteFamily.YELLOWS),
    CustomPalette(R.string.appearance_palette_champagne, 0xFF89A018.toInt(), PaletteFamily.YELLOWS),

    CustomPalette(R.string.appearance_palette_mint, 0xFF7BC723.toInt(), PaletteFamily.GREENS),
    CustomPalette(R.string.appearance_palette_emerald, 0xFF63EA2A.toInt(), PaletteFamily.GREENS),
    CustomPalette(R.string.appearance_palette_olive, 0xFF33962C.toInt(), PaletteFamily.GREENS),
    CustomPalette(R.string.appearance_palette_lime, 0xFF38FA58.toInt(), PaletteFamily.GREENS),
    CustomPalette(R.string.appearance_palette_forest, 0xFF29AE5E.toInt(), PaletteFamily.GREENS),
    CustomPalette(R.string.appearance_palette_sage, 0xFF18A069.toInt(), PaletteFamily.GREENS),

    CustomPalette(R.string.appearance_palette_turquoise, 0xFF23C796.toInt(), PaletteFamily.TEALS),
    CustomPalette(R.string.appearance_palette_aqua, 0xFF2AEAD0.toInt(), PaletteFamily.TEALS),
    CustomPalette(R.string.appearance_palette_cyan, 0xFF2C9396.toInt(), PaletteFamily.TEALS),
    CustomPalette(R.string.appearance_palette_jade, 0xFF38D3FA.toInt(), PaletteFamily.TEALS),
    CustomPalette(R.string.appearance_palette_petrol, 0xFF297DAE.toInt(), PaletteFamily.TEALS),
    CustomPalette(R.string.appearance_palette_lagoon, 0xFF1860A0.toInt(), PaletteFamily.TEALS),

    CustomPalette(R.string.appearance_palette_sky, 0xFF2386C7.toInt(), PaletteFamily.BLUES),
    CustomPalette(R.string.appearance_palette_cobalt, 0xFF2A7DEA.toInt(), PaletteFamily.BLUES),
    CustomPalette(R.string.appearance_palette_ocean, 0xFF2C4896.toInt(), PaletteFamily.BLUES),
    CustomPalette(R.string.appearance_palette_steel, 0xFF384BFA.toInt(), PaletteFamily.BLUES),
    CustomPalette(R.string.appearance_palette_denim, 0xFF3629AE.toInt(), PaletteFamily.BLUES),
    CustomPalette(R.string.appearance_palette_royal, 0xFF4118A0.toInt(), PaletteFamily.BLUES),

    CustomPalette(R.string.appearance_palette_lavender, 0xFF6523C7.toInt(), PaletteFamily.PURPLES),
    CustomPalette(R.string.appearance_palette_violet, 0xFF972AEA.toInt(), PaletteFamily.PURPLES),
    CustomPalette(R.string.appearance_palette_orchid, 0xFF7A2C96.toInt(), PaletteFamily.PURPLES),
    CustomPalette(R.string.appearance_palette_mauve, 0xFFE738FA.toInt(), PaletteFamily.PURPLES),
    CustomPalette(R.string.appearance_palette_plum, 0xFFAE29A2.toInt(), PaletteFamily.PURPLES),
    CustomPalette(R.string.appearance_palette_eggplant, 0xFFA01872.toInt(), PaletteFamily.PURPLES),

    CustomPalette(
        R.string.appearance_palette_graphite,
        0xFF797F6C.toInt(),
        PaletteFamily.NEUTRALS,
        CustomPaletteStyle.MONOCHROME,
    ),
    CustomPalette(
        R.string.appearance_palette_slate,
        0xFF80938D.toInt(),
        PaletteFamily.NEUTRALS,
        CustomPaletteStyle.TONAL_SPOT,
    ),
    CustomPalette(
        R.string.appearance_palette_ash,
        0xFF596169.toInt(),
        PaletteFamily.NEUTRALS,
        CustomPaletteStyle.EXPRESSIVE,
    ),
    CustomPalette(
        R.string.appearance_palette_ivory,
        0xFF9791A1.toInt(),
        PaletteFamily.NEUTRALS,
        CustomPaletteStyle.FRUIT_SALAD,
    ),
    CustomPalette(
        R.string.appearance_palette_coffee,
        0xFF74636D.toInt(),
        PaletteFamily.NEUTRALS,
        CustomPaletteStyle.VIBRANT,
    ),
    CustomPalette(
        R.string.appearance_palette_charcoal,
        0xFF5B6354.toInt(),
        PaletteFamily.NEUTRALS,
        CustomPaletteStyle.RAINBOW,
    ),
)

/** Fuerza alfa opaca y descarta valores inválidos o transparentes. */
fun sanitizeCustomSeedArgb(value: Int): Int = sanitizeCustomColorArgb(value)

/** True si el sistema puede aportar colores dinámicos (Android 12+). */
fun customSystemColorsAvailable(sdkInt: Int): Boolean = sdkInt >= 31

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

/** Elige una paleta prehecha distinta de la selección actual. */
fun randomCustomPalette(
    currentArgb: Int,
    currentStyle: CustomPaletteStyle,
    random: Random,
): CustomPalette {
    val currentSeed = sanitizeCustomSeedArgb(currentArgb) and 0xFFFFFF
    val candidates = CustomPalettes.filter { palette ->
        val effectiveStyle = palette.paletteStyle ?: currentStyle
        (palette.seedArgb and 0xFFFFFF) != currentSeed || effectiveStyle != currentStyle
    }.ifEmpty { CustomPalettes }
    return candidates[random.nextInt(candidates.size)]
}

/** Motor puro que traduce una semilla y preferencias Material en un ColorScheme de Compose. */
object CustomThemeEngine {
    private val dynamicColors = MaterialDynamicColors()

    fun dynamicScheme(spec: CustomThemeSpec): DynamicScheme {
        val seed = Hct.fromInt(sanitizeCustomSeedArgb(spec.seedArgb))
        val contrast = spec.contrast.contrastLevel.coerceIn(-1.0, 1.0)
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
            Color(styledArgb(dynamicScheme, selector))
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

    /** Esquema reducido para la pseudoprevisualización en vivo (evita recalcular 50+ roles por frame). */
    fun previewScheme(spec: CustomThemeSpec): ColorScheme {
        val dynamicScheme = dynamicScheme(spec)
        fun role(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            Color(styledArgb(dynamicScheme, selector))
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
        fun role(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            Color(styledArgb(dynamicScheme, selector))
        return CustomThemeSwatch(
            primary = role { it.primary() },
            onPrimary = role { it.onPrimary() },
            primaryContainer = role { it.primaryContainer() },
            secondary = role { it.secondary() },
            secondaryContainer = role { it.secondaryContainer() },
            tertiary = role { it.tertiary() },
            surfaceContainer = role { it.surfaceContainer() },
            onSurface = role { it.onSurface() },
        )
    }

    private fun styledArgb(
        dynamicScheme: DynamicScheme,
        selector: (MaterialDynamicColors) -> DynamicColor,
    ): Int = selector(dynamicColors).getArgb(dynamicScheme)
}
