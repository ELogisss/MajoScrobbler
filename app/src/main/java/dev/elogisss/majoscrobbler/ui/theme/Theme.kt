package dev.elogisss.majoscrobbler.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomSchemeSource
import dev.elogisss.majoscrobbler.appearance.CustomThemeEngine
import dev.elogisss.majoscrobbler.appearance.CustomThemeSpec
import dev.elogisss.majoscrobbler.appearance.resolveCustomSchemeSource
import dev.elogisss.majoscrobbler.appearance.DEFAULT_SPRING_INTENSITY
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.effectiveMotionStyle
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.ui.haptics.AppHapticFeedback
import dev.elogisss.majoscrobbler.ui.haptics.AppHaptics
import dev.elogisss.majoscrobbler.ui.haptics.HapticIndication
import dev.elogisss.majoscrobbler.ui.haptics.LocalHapticStrength

/** Grosor del trazo de los gráficos; vive en el tema para no fijarlo en pantallas. */
val ChartStrokeWidth = 2.dp

/** Intensidad de spring activa; la usan los grupos de botones y la cápsula. */
val LocalSpringIntensity = androidx.compose.runtime.staticCompositionLocalOf {
    DEFAULT_SPRING_INTENSITY
}

/** Intensidad de formas activa; la usan también las insignias MaterialShapes. */
val LocalShapeIntensity = androidx.compose.runtime.staticCompositionLocalOf {
    ShapeIntensity.BALANCED
}

/** Tipografía con énfasis Expressive en titulares y displays. */
private val BaseTypography = Typography()
val AppTypography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1).sp,
    ),
    displayMedium = BaseTypography.displayMedium.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    displaySmall = BaseTypography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
    headlineLarge = BaseTypography.headlineLarge.copy(
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun MajoScrobblerTheme(
    options: AppearanceOptions = AppearanceOptions(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val animationsEnabled = rememberSystemAnimationsEnabled()

    val darkTheme = when (options.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val view = LocalView.current
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val needsCustomScheme = options.colorMode == ColorMode.CUSTOM &&
        resolveCustomSchemeSource(
            useSystemColors = options.customUseSystemColors,
            sdkInt = Build.VERSION.SDK_INT,
        ) == CustomSchemeSource.CUSTOM_ENGINE
    val customScheme = remember(
        needsCustomScheme,
        options.customColorArgb,
        options.customPaletteStyle,
        options.customContrast,
        options.customStyle,
        darkTheme,
    ) {
        if (needsCustomScheme) {
            CustomThemeEngine.scheme(
                CustomThemeSpec(
                    seedArgb = options.customColorArgb,
                    paletteStyle = options.customPaletteStyle,
                    contrast = options.customContrast,
                    colorStyle = options.customStyle,
                    isDark = darkTheme,
                ),
            )
        } else {
            null
        }
    }
    val useSystemCustomColors = resolveCustomSchemeSource(
        useSystemColors = options.customUseSystemColors,
        sdkInt = Build.VERSION.SDK_INT,
    ) == CustomSchemeSource.DYNAMIC_SYSTEM
    val colorScheme = when {
        options.colorMode == ColorMode.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        options.colorMode == ColorMode.CUSTOM &&
            useSystemCustomColors &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        options.colorMode == ColorMode.CUSTOM -> checkNotNull(customScheme)
        darkTheme -> brandDarkColorScheme()
        else -> brandLightColorScheme()
    }

    val shapes = remember(options.shapeIntensity) {
        expressiveShapes(options.shapeIntensity)
    }
    val motionScheme = remember(options.springIntensity, animationsEnabled) {
        when {
            !animationsEnabled -> InstantMotionScheme
            options.effectiveMotionStyle() == MotionStyle.EXPRESSIVE -> MotionScheme.expressive()
            else -> MotionScheme.standard()
        }
    }

    val baseDensity = LocalDensity.current
    val density = remember(baseDensity, options.densityScale, options.textScale) {
        Density(
            density = baseDensity.density * options.densityScale,
            fontScale = baseDensity.fontScale * options.textScale,
        )
    }
    // La densidad se multiplica en px: compensamos el mínimo táctil para que compacta
    // ningún objetivo interactivo baje de 48dp reales (48 / 0.75 ≈ 64dp locales).
    val minimumInteractiveSize = remember(options.densityScale) {
        48.dp / minOf(1f, options.densityScale)
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalDensity provides density,
        LocalMinimumInteractiveComponentSize provides minimumInteractiveSize,
    ) {
        val appHaptics = remember(options.hapticStrength, view) {
            AppHaptics(options.hapticStrength) { constant ->
                view.performHapticFeedback(constant)
            }
        }
        val indication = remember(appHaptics) { HapticIndication(ripple(), appHaptics) }
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = shapes,
            typography = AppTypography,
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalShapeIntensity provides options.shapeIntensity,
                LocalSpringIntensity provides options.springIntensity,
                LocalHapticStrength provides options.hapticStrength,
                LocalHapticFeedback provides AppHapticFeedback(appHaptics),
                LocalIndication provides indication,
            ) {
                content()
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Escala los radios del tema según la intensidad de formas elegida. */
private fun expressiveShapes(intensity: ShapeIntensity): Shapes {
    val scale = when (intensity) {
        ShapeIntensity.SUBTLE -> 0.5f
        ShapeIntensity.BALANCED -> 1f
        ShapeIntensity.BOLD -> 1.6f
    }
    fun radius(baseDp: Int) = RoundedCornerShape((baseDp * scale).dp)
    return Shapes(
        extraSmall = radius(4),
        small = radius(8),
        medium = radius(12),
        large = radius(16),
        largeIncreased = radius(20),
        extraLarge = radius(28),
        extraLargeIncreased = radius(32),
        extraExtraLarge = radius(48),
    )
}

/**
 * Esquemas propios con la semilla de marca teal `#0E8A83` (Android 8-11 o cuando se desactiva el
 * color dinámico). Generados con el algoritmo tonal de Material (TonalSpot, contraste estándar)
 * para mantener los contrastes de M3. Los HEX de marca viven solo aquí y en `brand_colors.xml`.
 */
private fun brandLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF1C6A64),
    onPrimary = Color(0xFFE1FFFB),
    primaryContainer = Color(0xFFA8F0E9),
    onPrimaryContainer = Color(0xFF025C57),
    inversePrimary = Color(0xFFB3FBF4),
    secondary = Color(0xFF4A6461),
    onSecondary = Color(0xFFE2FFFB),
    secondaryContainer = Color(0xFFCCE8E4),
    onSecondaryContainer = Color(0xFF3D5654),
    tertiary = Color(0xFF36657A),
    onTertiary = Color(0xFFF3FAFF),
    tertiaryContainer = Color(0xFFB5E3FD),
    onTertiaryContainer = Color(0xFF235469),
    background = Color(0xFFF6FAF9),
    onBackground = Color(0xFF2A3433),
    surface = Color(0xFFF6FAF9),
    onSurface = Color(0xFF2A3433),
    surfaceVariant = Color(0xFFD9E5E3),
    onSurfaceVariant = Color(0xFF566160),
    surfaceTint = Color(0xFF1C6A64),
    inverseSurface = Color(0xFF0A0F0F),
    inverseOnSurface = Color(0xFF999E9D),
    outline = Color(0xFF727D7B),
    outlineVariant = Color(0xFFA9B4B2),
    error = Color(0xFFA83836),
    onError = Color(0xFFFFF7F6),
    errorContainer = Color(0xFFFA746F),
    onErrorContainer = Color(0xFF6E0A12),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF6FAF9),
    surfaceDim = Color(0xFFD1DCDA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF5F3),
    surfaceContainer = Color(0xFFE7F0EE),
    surfaceContainerHigh = Color(0xFFE1EAE8),
    surfaceContainerHighest = Color(0xFFD9E5E3),
)

private fun brandDarkColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF9CD1CB),
    onPrimary = Color(0xFF0E4844),
    primaryContainer = Color(0xFF265B56),
    onPrimaryContainer = Color(0xFFB8EEE8),
    inversePrimary = Color(0xFF346763),
    secondary = Color(0xFFB0CCC8),
    onSecondary = Color(0xFF2C4542),
    secondaryContainer = Color(0xFF27403D),
    onSecondaryContainer = Color(0xFFA9C5C1),
    tertiary = Color(0xFFD4EFFF),
    onTertiary = Color(0xFF2D5C71),
    tertiaryContainer = Color(0xFFB5E3FD),
    onTertiaryContainer = Color(0xFF235469),
    background = Color(0xFF0A0F0F),
    onBackground = Color(0xFFDCE8E6),
    surface = Color(0xFF0A0F0F),
    onSurface = Color(0xFFDCE8E6),
    surfaceVariant = Color(0xFF1D2827),
    onSurfaceVariant = Color(0xFFA2ADAB),
    surfaceTint = Color(0xFF9CD1CB),
    inverseSurface = Color(0xFFF6FAF9),
    inverseOnSurface = Color(0xFF515655),
    outline = Color(0xFF6D7876),
    outlineVariant = Color(0xFF3F4A49),
    error = Color(0xFFFA746F),
    onError = Color(0xFF490006),
    errorContainer = Color(0xFF871F21),
    onErrorContainer = Color(0xFFFF9993),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF242E2D),
    surfaceDim = Color(0xFF0A0F0F),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E1514),
    surfaceContainer = Color(0xFF131B1A),
    surfaceContainerHigh = Color(0xFF192120),
    surfaceContainerHighest = Color(0xFF1D2827),
)

/** Movimiento instantáneo cuando el sistema tiene "quitar animaciones" activado. */
private object InstantMotionScheme : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = snap()
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = snap()
}

/**
 * `true` salvo que el sistema tenga desactivadas las animaciones (escala de animador 0, p. ej.
 * "Quitar animaciones" de accesibilidad). No se mira `TRANSITION_ANIMATION_SCALE`: esa escala
 * solo afecta a transiciones de ventanas/actividades, no a las animaciones de Compose, y algunos
 * teléfonos la ponen a 0 sin desactivar las animaciones de la app.
 */
@Composable
fun rememberSystemAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember {
        mutableStateOf(readAnimatorScaleEnabled(context))
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = readAnimatorScaleEnabled(context)
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled
}

internal fun animationsEnabledFromScale(animatorScale: Float): Boolean = animatorScale > 0f

private fun readAnimatorScaleEnabled(context: Context): Boolean {
    val animator = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    return animationsEnabledFromScale(animator)
}
