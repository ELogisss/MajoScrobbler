package dev.elogisss.majoscrobbler.appearance

/** Modo de color: dinámico del sistema, esquema propio o color personalizado. */
enum class ColorMode(val yamlName: String) {
    DYNAMIC("dynamic"),
    OWN("own"),
    CUSTOM("custom");

    companion object {
        fun fromYaml(value: String?): ColorMode? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Color base por defecto para el modo personalizado (teal de marca). */
const val DEFAULT_CUSTOM_COLOR_ARGB: Int = 0xFF1C6A64.toInt()

/** Modo de color efectivo según la API: en Android 8-11 DYNAMIC se muestra como OWN. */
fun effectiveColorMode(colorMode: ColorMode, sdkInt: Int): ColorMode =
    if (colorMode == ColorMode.DYNAMIC && !customSystemColorsAvailable(sdkInt)) {
        ColorMode.OWN
    } else {
        colorMode
    }

/** Asegura un color personalizado opaco y válido. */
fun sanitizeCustomColorArgb(value: Int): Int {
    val opaque = value or 0xFF000000.toInt()
    return if (opaque == 0xFF000000.toInt()) DEFAULT_CUSTOM_COLOR_ARGB else opaque
}

/** Tema claro, oscuro o siguiendo al sistema. */
enum class ThemeMode(val yamlName: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromYaml(value: String?): ThemeMode? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Intensidad global de las formas redondeadas del tema. */
enum class ShapeIntensity(val yamlName: String) {
    SUBTLE("subtle"),
    BALANCED("balanced"),
    BOLD("bold");

    companion object {
        fun fromYaml(value: String?): ShapeIntensity? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Densidad de la interfaz: multiplicador de la densidad base del sistema. */
enum class DensityLevel(val yamlName: String, val scale: Float) {
    COMPACT("compact", 0.90f),
    DEFAULT("default", 1.0f),
    COMFORTABLE("comfortable", 1.10f);

    companion object {
        fun fromYaml(value: String?): DensityLevel? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Estilo de movimiento del tema Material Expressive. */
enum class MotionStyle(val yamlName: String) {
    EXPRESSIVE("expressive"),
    STANDARD("standard");

    companion object {
        fun fromYaml(value: String?): MotionStyle? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Estilo de la barra de navegación inferior en móvil. */
enum class NavBarStyle(val yamlName: String) {
    CAPSULE("capsule"),
    LEGACY("legacy");

    companion object {
        fun fromYaml(value: String?): NavBarStyle? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Cuándo se muestran los nombres de las pestañas en la cápsula. */
enum class TabLabelMode(val yamlName: String) {
    AUTO("auto"),
    ALWAYS("always"),
    ACTIVE_ONLY("active_only"),
    NEVER("never");

    companion object {
        fun fromYaml(value: String?): TabLabelMode? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Intensidad del fondo animado de figuras Expressive. */
enum class AmbientBackground(val yamlName: String) {
    OFF("off"),
    SUBTLE("subtle"),
    NORMAL("normal");

    companion object {
        fun fromYaml(value: String?): AmbientBackground? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Modo del tema festivo (copos de nieve). */
enum class FestiveMode(val yamlName: String) {
    AUTO("auto"),
    ON("on"),
    OFF("off");

    companion object {
        fun fromYaml(value: String?): FestiveMode? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** True si el tema festivo debe mostrarse en el mes indicado (1..12). */
fun resolveFestiveSeason(mode: FestiveMode, month: Int): Boolean = when (mode) {
    FestiveMode.AUTO -> month == 12
    FestiveMode.ON -> true
    FestiveMode.OFF -> false
}

/** Sentido de giro de las figuras y copos del fondo. */
enum class AmbientRotationDirection(val yamlName: String) {
    CLOCKWISE("clockwise"),
    COUNTERCLOCKWISE("counterclockwise"),
    ALTERNATING("alternating");

    companion object {
        fun fromYaml(value: String?): AmbientRotationDirection? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Variante de dibujo de los copos de nieve del fondo. */
enum class SnowflakeStyle(val yamlName: String) {
    STAR("star"),
    CLASSIC("classic"),
    DOT("dot"),
    MIXED("mixed");

    companion object {
        fun fromYaml(value: String?): SnowflakeStyle? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Velocidad del fondo animado. */
enum class AmbientSpeed(val yamlName: String) {
    SLOW("slow"),
    NORMAL("normal");

    companion object {
        fun fromYaml(value: String?): AmbientSpeed? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Tamaño del texto de la interfaz, independiente de la densidad. */
enum class TextSize(val yamlName: String, val scale: Float) {
    SMALL("small", 0.90f),
    DEFAULT("default", 1.0f),
    LARGE("large", 1.15f);

    companion object {
        fun fromYaml(value: String?): TextSize? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Tono de color de la barra de navegación (cápsula o barra clásica). */
enum class NavBarTone(val yamlName: String) {
    TONAL("tonal"),
    PRIMARY("primary"),
    SECONDARY("secondary");

    companion object {
        fun fromYaml(value: String?): NavBarTone? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Fuerza de la respuesta háptica global; NONE desactiva también los hápticos del sistema en la app. */
enum class HapticStrength(val yamlName: String) {
    NONE("none"),
    SUBTLE("subtle"),
    NORMAL("normal");

    companion object {
        fun fromYaml(value: String?): HapticStrength? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
}

/** Rango de escala de texto y densidad: 75% (pequeño/compacto) a 150% (grande/amplio). */
const val MIN_TEXT_SCALE = 0.75f
const val MAX_TEXT_SCALE = 1.50f
const val DEFAULT_TEXT_SCALE = 1f
const val MIN_DENSITY_SCALE = 0.75f
const val MAX_DENSITY_SCALE = 1.50f
const val DEFAULT_DENSITY_SCALE = 1f
const val SCALE_SLIDER_STEP = 0.05f

/**
 * Intensidad del spring de la interfaz (0..1) y su calibración:
 * - 0 % = sin expansión spring; 50 % = normal; 100 % = expresivo.
 * - El nuevo 100 % equivale al 75 % de la intensidad máxima anterior (calibración lineal).
 * - La expansión máxima anterior de `ButtonGroup` es 0.15f (`ButtonGroupDefaults.ExpandedRatio`).
 */
const val MIN_SPRING_INTENSITY = 0f
const val MAX_SPRING_INTENSITY = 1f
const val DEFAULT_SPRING_INTENSITY = 0.5f
const val SPRING_INTENSITY_STEP = 0.05f
const val SPRING_RECALIBRATION = 0.75f
const val BASE_PRESS_EXPANSION_RATIO = 0.15f

fun sanitizeSpringIntensity(value: Float): Float =
    if (value.isFinite()) value.coerceIn(MIN_SPRING_INTENSITY, MAX_SPRING_INTENSITY) else DEFAULT_SPRING_INTENSITY

/** Intensidad efectiva tras la recalibración: 100 % nuevo = 75 % del máximo anterior. */
fun effectiveSpringIntensity(value: Float): Float =
    sanitizeSpringIntensity(value) * SPRING_RECALIBRATION

/** Ratio de expansión al mantener pulsado un botón de `ButtonGroup` según la intensidad. */
fun springPressExpansionRatio(value: Float): Float =
    BASE_PRESS_EXPANSION_RATIO * effectiveSpringIntensity(value)

/**
 * Peso del botón pulsado dentro de un grupo de [itemCount] botones de igual peso para que su
 * anchura crezca exactamente `springPressExpansionRatio(value)` respecto a su tamaño base.
 * El resto de botones conserva su peso y solo cede espacio al pulsado; nunca se expanden.
 */
fun springPressedWeight(value: Float, itemCount: Int): Float {
    if (itemCount <= 1) return 1f
    val ratio = springPressExpansionRatio(value)
    if (ratio <= 0f) return 1f
    return 1f + (ratio * itemCount) / (itemCount - 1f - ratio)
}

fun sanitizeTextScale(value: Float): Float =
    if (value.isFinite()) value.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE) else DEFAULT_TEXT_SCALE

fun sanitizeDensityScale(value: Float): Float =
    if (value.isFinite()) value.coerceIn(MIN_DENSITY_SCALE, MAX_DENSITY_SCALE) else DEFAULT_DENSITY_SCALE

/** Presets rápidos de los sliders de escala (mismos extremos y centro). */
val SCALE_PRESETS: List<Float> = listOf(
    MIN_TEXT_SCALE,
    DEFAULT_TEXT_SCALE,
    MAX_TEXT_SCALE,
)

/** Rango aceptado para los FPS del fondo; el máximo efectivo depende de la pantalla. */
const val MIN_AMBIENT_FPS = 4
const val DEFAULT_AMBIENT_FPS = 30
const val MAX_AMBIENT_FPS = 240

fun sanitizeAmbientFps(value: Int): Int =
    value.coerceIn(MIN_AMBIENT_FPS, MAX_AMBIENT_FPS)

/** Opciones de apariencia que alimentan `MaterialExpressiveTheme`. */
data class AppearanceOptions(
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
    val shapeIntensity: ShapeIntensity = ShapeIntensity.BALANCED,
    val densityScale: Float = DEFAULT_DENSITY_SCALE,
    val textScale: Float = DEFAULT_TEXT_SCALE,
    val recommendedTextScale: Float = DEFAULT_TEXT_SCALE,
    val motionStyle: MotionStyle = MotionStyle.EXPRESSIVE,
    val springIntensity: Float = DEFAULT_SPRING_INTENSITY,
    val navBarStyle: NavBarStyle = NavBarStyle.CAPSULE,
    val navBarTone: NavBarTone = NavBarTone.TONAL,
    val tabLabelMode: TabLabelMode = TabLabelMode.AUTO,
    val hideNavOnScroll: Boolean = true,
    val ambientBackground: AmbientBackground = AmbientBackground.SUBTLE,
    val ambientSpeed: AmbientSpeed = AmbientSpeed.SLOW,
    val festiveMode: FestiveMode = FestiveMode.AUTO,
    val ambientFigureCount: Int = 5,
    val snowflakeMultiplier: Float = 1f,
    val ambientScale: Float = 1f,
    val ambientOpacity: Float = 0.05f,
    val ambientRotationSpeed: Float = 1f,
    val ambientRotationDirection: AmbientRotationDirection = AmbientRotationDirection.ALTERNATING,
    val ambientSway: Float = 1f,
    val snowflakeDropSpeed: Float = 1f,
    val snowflakeStyle: SnowflakeStyle = SnowflakeStyle.MIXED,
    val hapticStrength: HapticStrength = HapticStrength.SUBTLE,
    val ambientFps: Int = DEFAULT_AMBIENT_FPS,
)

/** El spring manda sobre el movimiento: 0 % usa movimiento estándar; > 0 %, expresivo. */
fun AppearanceOptions.effectiveMotionStyle(): MotionStyle =
    if (sanitizeSpringIntensity(springIntensity) <= 0f) {
        MotionStyle.STANDARD
    } else {
        MotionStyle.EXPRESSIVE
    }
