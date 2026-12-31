@file:SuppressLint("RestrictedApi")

package dev.elogisss.majoscrobbler.appearance

import android.annotation.SuppressLint
import com.google.android.material.color.utilities.Hct
import java.util.Locale
import kotlin.random.Random

/** Estado de la página Color y tema que se edita, cachea para deshacer y guarda en DataStore/YAML. */
data class ColorThemeState(
    val colorMode: ColorMode = ColorMode.DYNAMIC,
    val customColorArgb: Int = DEFAULT_CUSTOM_COLOR_ARGB,
    val customPaletteStyle: CustomPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
    val customContrast: CustomContrast = CustomContrast.MEDIUM,
    val savedCustomColorArgb: Int = DEFAULT_CUSTOM_COLOR_ARGB,
    val savedCustomPaletteStyle: CustomPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
    val savedCustomContrast: CustomContrast = CustomContrast.MEDIUM,
    val selectedPaletteSeed: Int? = null,
    val randomPreview: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

fun AppearanceOptions.toColorThemeState(): ColorThemeState = ColorThemeState(
    colorMode = colorMode,
    customColorArgb = customColorArgb,
    customPaletteStyle = customPaletteStyle,
    customContrast = customContrast,
    savedCustomColorArgb = savedCustomColorArgb,
    savedCustomPaletteStyle = savedCustomPaletteStyle,
    savedCustomContrast = savedCustomContrast,
    selectedPaletteSeed = selectedPaletteSeed,
    randomPreview = randomPreview,
    themeMode = themeMode,
)

fun AppearanceOptions.withColorThemeState(state: ColorThemeState): AppearanceOptions = copy(
    colorMode = state.colorMode,
    customColorArgb = state.customColorArgb,
    customPaletteStyle = state.customPaletteStyle,
    customContrast = state.customContrast,
    savedCustomColorArgb = state.savedCustomColorArgb,
    savedCustomPaletteStyle = state.savedCustomPaletteStyle,
    savedCustomContrast = state.savedCustomContrast,
    selectedPaletteSeed = state.selectedPaletteSeed,
    randomPreview = state.randomPreview,
    themeMode = state.themeMode,
)

val ColorThemeState.isRandomPreview: Boolean
    get() = colorMode == ColorMode.CUSTOM && randomPreview

val ColorThemeState.isPaletteSelection: Boolean
    get() = colorMode == ColorMode.CUSTOM && !randomPreview && selectedPaletteSeed != null

val ColorThemeState.isCustomSelection: Boolean
    get() = colorMode == ColorMode.CUSTOM && !randomPreview && selectedPaletteSeed == null

val AppearanceOptions.isCustomSelection: Boolean
    get() = colorMode == ColorMode.CUSTOM && !randomPreview && selectedPaletteSeed == null

val AppearanceOptions.isPaletteSelection: Boolean
    get() = colorMode == ColorMode.CUSTOM && !randomPreview && selectedPaletteSeed != null

fun ColorThemeState.selectDynamic(): ColorThemeState =
    if (colorMode == ColorMode.DYNAMIC) {
        this
    } else {
        copy(
            colorMode = ColorMode.DYNAMIC,
            customColorArgb = savedCustomColorArgb,
            customPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
            customContrast = CustomContrast.MEDIUM,
            selectedPaletteSeed = null,
            randomPreview = false,
        )
    }

fun ColorThemeState.selectBrand(): ColorThemeState =
    if (colorMode == ColorMode.OWN) {
        this
    } else {
        copy(
            colorMode = ColorMode.OWN,
            customColorArgb = savedCustomColorArgb,
            customPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
            customContrast = CustomContrast.MEDIUM,
            selectedPaletteSeed = null,
            randomPreview = false,
        )
    }

fun ColorThemeState.selectPalette(palette: CustomPalette): ColorThemeState =
    if (
        colorMode == ColorMode.CUSTOM &&
        !randomPreview &&
        selectedPaletteSeed == palette.seedArgb
    ) {
        this
    } else {
        copy(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = palette.seedArgb,
            customPaletteStyle = palette.paletteStyle ?: CustomPaletteStyle.TONAL_SPOT,
            customContrast = CustomContrast.MEDIUM,
            selectedPaletteSeed = palette.seedArgb,
            randomPreview = false,
        )
    }

fun ColorThemeState.selectCustom(): ColorThemeState =
    if (isCustomSelection) {
        this
    } else {
        copy(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = savedCustomColorArgb,
            customPaletteStyle = savedCustomPaletteStyle,
            customContrast = savedCustomContrast,
            selectedPaletteSeed = null,
            randomPreview = false,
        )
    }

fun ColorThemeState.withPaletteStyle(style: CustomPaletteStyle): ColorThemeState {
    val next = copy(customPaletteStyle = style)
    return if (isCustomSelection) next.copy(savedCustomPaletteStyle = style) else next
}

fun ColorThemeState.withContrast(contrast: CustomContrast): ColorThemeState {
    val next = copy(customContrast = contrast)
    return if (isCustomSelection) next.copy(savedCustomContrast = contrast) else next
}

fun ColorThemeState.withActiveCustomColor(argb: Int): ColorThemeState {
    val color = sanitizeCustomSeedArgb(argb)
    return when {
        isRandomPreview -> copy(customColorArgb = color)
        isCustomSelection -> copy(customColorArgb = color, savedCustomColorArgb = color)
        else -> this
    }
}

fun ColorThemeState.withRandomTheme(
    seedArgb: Int,
    paletteStyle: CustomPaletteStyle,
    contrast: CustomContrast,
): ColorThemeState = copy(
    colorMode = ColorMode.CUSTOM,
    customColorArgb = sanitizeCustomSeedArgb(seedArgb),
    customPaletteStyle = paletteStyle,
    customContrast = contrast,
    selectedPaletteSeed = null,
    randomPreview = true,
)

fun ColorThemeState.commitRandomPreview(): ColorThemeState =
    if (!randomPreview) {
        this
    } else {
        copy(
            savedCustomColorArgb = customColorArgb,
            savedCustomPaletteStyle = customPaletteStyle,
            savedCustomContrast = customContrast,
            selectedPaletteSeed = null,
            randomPreview = false,
        )
    }

fun ColorThemeState.withThemeMode(mode: ThemeMode): ColorThemeState = copy(themeMode = mode)

data class RandomThemeChoice(
    val seedArgb: Int,
    val paletteStyle: CustomPaletteStyle,
    val contrast: CustomContrast,
)

/** Genera un tema aleatorio completo para el modo Aleatorio (color, estilo y contraste). */
fun randomColorTheme(random: Random): RandomThemeChoice {
    val hue = random.nextFloat() * 360f
    val chroma = 32f + random.nextFloat() * 56f
    val tone = 42f + random.nextFloat() * 22f
    val seed = Hct.from(hue.toDouble(), chroma.toDouble(), tone.toDouble())
        .toInt()
        .let(::sanitizeCustomSeedArgb)
    return RandomThemeChoice(
        seedArgb = seed,
        paletteStyle = CustomPaletteStyle.entries[random.nextInt(CustomPaletteStyle.entries.size)],
        contrast = CustomContrast.entries[random.nextInt(CustomContrast.entries.size)],
    )
}

/** Convierte una semilla a valores HCT editables (matiz 0..360, croma, tono 0..100). */
data class HctColor(val hue: Float, val chroma: Float, val tone: Float)

data class RgbColor(val red: Int, val green: Int, val blue: Int)

private fun opaque(argb: Int): Int = argb or 0xFF000000.toInt()

fun argbToHct(argb: Int): HctColor {
    val hct = Hct.fromInt(opaque(argb))
    return HctColor(hct.hue.toFloat(), hct.chroma.toFloat(), hct.tone.toFloat())
}

fun hctToArgb(hue: Float, chroma: Float, tone: Float): Int {
    val safeHue = if (hue.isFinite()) hue else 0f
    val safeChroma = if (chroma.isFinite()) chroma.coerceIn(0f, 120f) else 36f
    val safeTone = if (tone.isFinite()) tone.coerceIn(0f, 100f) else 50f
    val wrappedHue = ((safeHue % 360f) + 360f) % 360f
    return opaque(Hct.from(wrappedHue.toDouble(), safeChroma.toDouble(), safeTone.toDouble()).toInt())
}

fun argbToRgb(argb: Int): RgbColor {
    val color = opaque(argb)
    return RgbColor(
        red = (color ushr 16) and 0xFF,
        green = (color ushr 8) and 0xFF,
        blue = color and 0xFF,
    )
}

fun rgbToArgb(red: Int, green: Int, blue: Int): Int =
    (0xFF shl 24) or
        (red.coerceIn(0, 255) shl 16) or
        (green.coerceIn(0, 255) shl 8) or
        blue.coerceIn(0, 255)

fun argbToHex(argb: Int): String = String.format(Locale.ROOT, "#%06X", argb and 0xFFFFFF)

fun parseHexColorOrNull(raw: String): Int? {
    val cleaned = raw.trim().removePrefix("#")
    if (cleaned.length != 6 && cleaned.length != 8) return null
    if (!cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    val parsed = cleaned.toLongOrNull(16) ?: return null
    return if (cleaned.length == 6) {
        opaque(parsed.toInt())
    } else {
        opaque(parsed.toInt())
    }
}

fun formatHctValue(value: Float): String = String.format(Locale.ROOT, "%.1f", value)

fun parseHctValue(raw: String): Float? = raw.trim().replace(',', '.').toFloatOrNull()

fun formatRgbChannel(value: Int): String = value.coerceIn(0, 255).toString()

/** Ordena las paletas por matiz y tono HCT, ignorando las familias; los grises van al final. */
val CustomPalettesByHueTone: List<CustomPalette> by lazy {
    CustomPalettes.sortedWith(
        compareBy<CustomPalette>(
            { it.paletteStyle == CustomPaletteStyle.MONOCHROME },
            { Hct.fromInt(sanitizeCustomSeedArgb(it.seedArgb)).hue.toFloat() },
            { Hct.fromInt(sanitizeCustomSeedArgb(it.seedArgb)).tone.toFloat() },
        ),
    )
}

/**
 * Orden de la galería para una cuadrícula horizontal de [rows] filas: la lectura visual por
 * filas sigue el orden de matiz/tono (gradiente diagonal top-left → bottom-right).
 */
fun galleryPaletteOrder(rows: Int = 6): List<CustomPalette> {
    if (rows <= 0) return emptyList()
    val sorted = CustomPalettesByHueTone
    val columns = (sorted.size + rows - 1) / rows
    val result = ArrayList<CustomPalette>(sorted.size)
    for (column in 0 until columns) {
        for (row in 0 until rows) {
            val index = row * columns + column
            sorted.getOrNull(index)?.let(result::add)
        }
    }
    return result
}
