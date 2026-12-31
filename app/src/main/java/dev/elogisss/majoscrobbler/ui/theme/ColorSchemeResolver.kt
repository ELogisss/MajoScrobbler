package dev.elogisss.majoscrobbler.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.CustomThemeEngine
import dev.elogisss.majoscrobbler.appearance.CustomThemeSpec

internal const val BRAND_SEED_ARGB: Int = 0xFF0E8A83.toInt()

/** Resuelve el esquema efectivo de cualquier modo de color aplicando estilo y contraste. */
internal fun resolveColorScheme(
    context: Context,
    options: AppearanceOptions,
    isDark: Boolean,
): ColorScheme {
    val style = options.customPaletteStyle
    val contrast = options.customContrast
    return when (options.colorMode) {
        ColorMode.DYNAMIC -> resolveDynamicScheme(context, style, contrast, isDark)
        ColorMode.OWN -> resolveBrandScheme(style, contrast, isDark)
        ColorMode.CUSTOM -> CustomThemeEngine.scheme(
            CustomThemeSpec(
                seedArgb = options.customColorArgb,
                paletteStyle = style,
                contrast = contrast,
                isDark = isDark,
            ),
        )
    }
}

private fun resolveDynamicScheme(
    context: Context,
    style: CustomPaletteStyle,
    contrast: CustomContrast,
    isDark: Boolean,
): ColorScheme {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return resolveBrandScheme(style, contrast, isDark)
    }
    val isDefault = style == CustomPaletteStyle.TONAL_SPOT && contrast == CustomContrast.MEDIUM
    if (isDefault) {
        return if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    val dynamicSeed = dynamicLightColorScheme(context).primary.toArgb()
    return CustomThemeEngine.scheme(
        CustomThemeSpec(
            seedArgb = dynamicSeed,
            paletteStyle = style,
            contrast = contrast,
            isDark = isDark,
        ),
    )
}

private fun resolveBrandScheme(
    style: CustomPaletteStyle,
    contrast: CustomContrast,
    isDark: Boolean,
): ColorScheme {
    val isDefault = style == CustomPaletteStyle.TONAL_SPOT && contrast == CustomContrast.MEDIUM
    if (isDefault) return brandColorScheme(isDark)
    return CustomThemeEngine.scheme(
        CustomThemeSpec(
            seedArgb = BRAND_SEED_ARGB,
            paletteStyle = style,
            contrast = contrast,
            isDark = isDark,
        ),
    )
}

/** Esquema efectivo memorizado; el tema y las previsualizaciones comparten la misma resolución. */
@Composable
internal fun rememberResolvedColorScheme(
    options: AppearanceOptions,
    isDark: Boolean,
): ColorScheme {
    val context = LocalContext.current
    return remember(
        options.colorMode,
        options.customColorArgb,
        options.customPaletteStyle,
        options.customContrast,
        isDark,
        context,
    ) {
        resolveColorScheme(context, options, isDark)
    }
}
