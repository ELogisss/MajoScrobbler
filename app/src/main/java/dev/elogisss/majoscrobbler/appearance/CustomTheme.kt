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

/** Paleta prehecha: nombre localizado, semilla y estilo propio opcional. */
data class CustomPalette(
    @param:StringRes val nameRes: Int,
    val seedArgb: Int,
    val paletteStyle: CustomPaletteStyle? = null,
)

/** Única lista de paletas prehechas; la galería las ordena por matiz y tono. */
val CustomPalettes: List<CustomPalette> = listOf(
    CustomPalette(R.string.appearance_palette_cherry, 0xFFC72375.toInt()),
    CustomPalette(R.string.appearance_palette_strawberry, 0xFFEA2A73.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_wine, 0xFF962C46.toInt()),
    CustomPalette(R.string.appearance_palette_rose, 0xFFFA384F.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_raspberry, 0xFFAE2B29.toInt()),
    CustomPalette(R.string.appearance_palette_garnet, 0xFFA03318.toInt(), CustomPaletteStyle.VIBRANT),

    CustomPalette(R.string.appearance_palette_tangerine, 0xFFC74A23.toInt()),
    CustomPalette(R.string.appearance_palette_orange, 0xFFEA6A2A.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_amber, 0xFF965A2C.toInt()),
    CustomPalette(R.string.appearance_palette_mango, 0xFFFA9F38.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_terracotta, 0xFFAE7D29.toInt()),
    CustomPalette(R.string.appearance_palette_copper, 0xFFA07C18.toInt(), CustomPaletteStyle.VIBRANT),

    CustomPalette(R.string.appearance_palette_lemon, 0xFFC79123.toInt()),
    CustomPalette(R.string.appearance_palette_gold, 0xFFEABD2A.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_mustard, 0xFF96882C.toInt()),
    CustomPalette(R.string.appearance_palette_canary, 0xFFFAF338.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_corn, 0xFFA5AE29.toInt()),
    CustomPalette(R.string.appearance_palette_moss, 0xFF89A018.toInt(), CustomPaletteStyle.VIBRANT),

    CustomPalette(R.string.appearance_palette_pistachio, 0xFF7BC723.toInt()),
    CustomPalette(R.string.appearance_palette_emerald, 0xFF63EA2A.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_olive, 0xFF33962C.toInt()),
    CustomPalette(R.string.appearance_palette_lime, 0xFF38FA58.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_forest, 0xFF29AE5E.toInt()),
    CustomPalette(R.string.appearance_palette_sage, 0xFF18A069.toInt(), CustomPaletteStyle.VIBRANT),

    CustomPalette(R.string.appearance_palette_turquoise, 0xFF23C796.toInt()),
    CustomPalette(R.string.appearance_palette_aqua, 0xFF2AEAD0.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_cyan, 0xFF2C9396.toInt()),
    CustomPalette(R.string.appearance_palette_light_blue, 0xFF38D3FA.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_petrol, 0xFF297DAE.toInt()),
    CustomPalette(R.string.appearance_palette_lagoon, 0xFF1860A0.toInt(), CustomPaletteStyle.VIBRANT),

    CustomPalette(R.string.appearance_palette_sky, 0xFF2386C7.toInt()),
    CustomPalette(R.string.appearance_palette_cobalt, 0xFF2A7DEA.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_ocean, 0xFF2C4896.toInt()),
    CustomPalette(R.string.appearance_palette_indigo, 0xFF384BFA.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_denim, 0xFF3629AE.toInt()),
    CustomPalette(R.string.appearance_palette_royal, 0xFF4118A0.toInt(), CustomPaletteStyle.VIBRANT),

    CustomPalette(R.string.appearance_palette_lavender, 0xFF6523C7.toInt()),
    CustomPalette(R.string.appearance_palette_violet, 0xFF972AEA.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_orchid, 0xFF7A2C96.toInt()),
    CustomPalette(R.string.appearance_palette_mauve, 0xFFE738FA.toInt(), CustomPaletteStyle.VIBRANT),
    CustomPalette(R.string.appearance_palette_plum, 0xFFAE29A2.toInt()),
    CustomPalette(R.string.appearance_palette_eggplant, 0xFFA01872.toInt(), CustomPaletteStyle.VIBRANT),

    CustomPalette(
        R.string.appearance_palette_graphite,
        0xFF797F6C.toInt(),
        CustomPaletteStyle.MONOCHROME,
    ),
    CustomPalette(
        R.string.appearance_palette_slate,
        0xFF80938D.toInt(),
        CustomPaletteStyle.TONAL_SPOT,
    ),
    CustomPalette(
        R.string.appearance_palette_ash,
        0xFF596169.toInt(),
        CustomPaletteStyle.EXPRESSIVE,
    ),
    CustomPalette(
        R.string.appearance_palette_ivory,
        0xFF9791A1.toInt(),
        CustomPaletteStyle.FRUIT_SALAD,
    ),
    CustomPalette(
        R.string.appearance_palette_coffee,
        0xFF74636D.toInt(),
        CustomPaletteStyle.VIBRANT,
    ),
    CustomPalette(
        R.string.appearance_palette_charcoal,
        0xFF5B6354.toInt(),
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

/** Motor puro que traduce una semilla y preferencias Material en un ColorScheme de Compose. */
object CustomThemeEngine {
    private val dynamicColors = MaterialDynamicColors()

    private fun createDynamicScheme(
        seed: Hct,
        style: CustomPaletteStyle,
        isDark: Boolean,
        contrast: Double,
    ): DynamicScheme = when (style) {
        CustomPaletteStyle.TONAL_SPOT -> SchemeTonalSpot(seed, isDark, contrast)
        CustomPaletteStyle.VIBRANT -> SchemeVibrant(seed, isDark, contrast)
        CustomPaletteStyle.EXPRESSIVE -> SchemeExpressive(seed, isDark, contrast)
        CustomPaletteStyle.FRUIT_SALAD -> SchemeFruitSalad(seed, isDark, contrast)
        CustomPaletteStyle.RAINBOW -> SchemeRainbow(seed, isDark, contrast)
        CustomPaletteStyle.MONOCHROME -> SchemeMonochrome(seed, isDark, contrast)
    }

    fun dynamicScheme(spec: CustomThemeSpec): DynamicScheme {
        val seed = Hct.fromInt(sanitizeCustomSeedArgb(spec.seedArgb))
        val contrast = spec.contrast.contrastLevel.coerceIn(-1.0, 1.0)
        return createDynamicScheme(seed, spec.paletteStyle, spec.isDark, contrast)
    }

    /**
     * En oscuro + contraste alto Material lleva los roles cromáticos a tonos casi blancos
     * (primario ~98, contenedores ~85). Para conservar color fuerte y directo se usan esos
     * mismos roles del esquema oscuro de contraste medio, manteniendo los neutros/texto del
     * esquema de contraste alto.
     */
    private class RoleSource(private val spec: CustomThemeSpec) {
        private val primaryScheme: DynamicScheme = CustomThemeEngine.dynamicScheme(spec)
        private val vividScheme: DynamicScheme? = if (
            spec.isDark && spec.contrast == CustomContrast.HIGH
        ) {
            val seed = Hct.fromInt(sanitizeCustomSeedArgb(spec.seedArgb))
            CustomThemeEngine.createDynamicScheme(
                seed,
                spec.paletteStyle,
                isDark = true,
                contrast = 0.0,
            )
        } else {
            null
        }

        fun chromatic(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            Color(CustomThemeEngine.styledArgb(vividScheme ?: primaryScheme, selector))

        fun neutral(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            Color(CustomThemeEngine.styledArgb(primaryScheme, selector))
    }

    fun scheme(spec: CustomThemeSpec): ColorScheme {
        val roles = RoleSource(spec)
        fun role(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            roles.chromatic(selector)
        fun neutral(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            roles.neutral(selector)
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
                background = neutral { it.background() },
                onBackground = neutral { it.onBackground() },
                surface = neutral { it.surface() },
                onSurface = neutral { it.onSurface() },
                surfaceVariant = neutral { it.surfaceVariant() },
                onSurfaceVariant = neutral { it.onSurfaceVariant() },
                surfaceTint = role { it.surfaceTint() },
                inverseSurface = neutral { it.inverseSurface() },
                inverseOnSurface = neutral { it.inverseOnSurface() },
                outline = neutral { it.outline() },
                outlineVariant = neutral { it.outlineVariant() },
                scrim = neutral { it.scrim() },
                error = role { it.error() },
                onError = role { it.onError() },
                errorContainer = role { it.errorContainer() },
                onErrorContainer = role { it.onErrorContainer() },
                surfaceBright = neutral { it.surfaceBright() },
                surfaceDim = neutral { it.surfaceDim() },
                surfaceContainerLowest = neutral { it.surfaceContainerLowest() },
                surfaceContainerLow = neutral { it.surfaceContainerLow() },
                surfaceContainer = neutral { it.surfaceContainer() },
                surfaceContainerHigh = neutral { it.surfaceContainerHigh() },
                surfaceContainerHighest = neutral { it.surfaceContainerHighest() },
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
                background = neutral { it.background() },
                onBackground = neutral { it.onBackground() },
                surface = neutral { it.surface() },
                onSurface = neutral { it.onSurface() },
                surfaceVariant = neutral { it.surfaceVariant() },
                onSurfaceVariant = neutral { it.onSurfaceVariant() },
                surfaceTint = role { it.surfaceTint() },
                inverseSurface = neutral { it.inverseSurface() },
                inverseOnSurface = neutral { it.inverseOnSurface() },
                outline = neutral { it.outline() },
                outlineVariant = neutral { it.outlineVariant() },
                scrim = neutral { it.scrim() },
                error = role { it.error() },
                onError = role { it.onError() },
                errorContainer = role { it.errorContainer() },
                onErrorContainer = role { it.onErrorContainer() },
                surfaceBright = neutral { it.surfaceBright() },
                surfaceDim = neutral { it.surfaceDim() },
                surfaceContainerLowest = neutral { it.surfaceContainerLowest() },
                surfaceContainerLow = neutral { it.surfaceContainerLow() },
                surfaceContainer = neutral { it.surfaceContainer() },
                surfaceContainerHigh = neutral { it.surfaceContainerHigh() },
                surfaceContainerHighest = neutral { it.surfaceContainerHighest() },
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
        val roles = RoleSource(spec)
        fun role(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            roles.chromatic(selector)
        fun neutral(selector: (MaterialDynamicColors) -> DynamicColor): Color =
            roles.neutral(selector)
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
                surface = neutral { it.surface() },
                onSurface = neutral { it.onSurface() },
                surfaceVariant = neutral { it.surfaceVariant() },
                onSurfaceVariant = neutral { it.onSurfaceVariant() },
                surfaceContainer = neutral { it.surfaceContainer() },
                surfaceContainerHigh = neutral { it.surfaceContainerHigh() },
                surfaceContainerHighest = neutral { it.surfaceContainerHighest() },
                outline = neutral { it.outline() },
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
                surface = neutral { it.surface() },
                onSurface = neutral { it.onSurface() },
                surfaceVariant = neutral { it.surfaceVariant() },
                onSurfaceVariant = neutral { it.onSurfaceVariant() },
                surfaceContainer = neutral { it.surfaceContainer() },
                surfaceContainerHigh = neutral { it.surfaceContainerHigh() },
                surfaceContainerHighest = neutral { it.surfaceContainerHighest() },
                outline = neutral { it.outline() },
            )
        }
    }

    /** Muestra ligera para tarjetas y cuadrículas: calcula solo los roles visibles. */
    fun swatch(spec: CustomThemeSpec): CustomThemeSwatch {
        val roles = RoleSource(spec)
        return CustomThemeSwatch(
            primary = roles.chromatic { it.primary() },
            onPrimary = roles.chromatic { it.onPrimary() },
            primaryContainer = roles.chromatic { it.primaryContainer() },
            secondary = roles.chromatic { it.secondary() },
            secondaryContainer = roles.chromatic { it.secondaryContainer() },
            tertiary = roles.chromatic { it.tertiary() },
            surfaceContainer = roles.neutral { it.surfaceContainer() },
            onSurface = roles.neutral { it.onSurface() },
        )
    }

    private fun styledArgb(
        dynamicScheme: DynamicScheme,
        selector: (MaterialDynamicColors) -> DynamicColor,
    ): Int = selector(dynamicColors).getArgb(dynamicScheme)
}
