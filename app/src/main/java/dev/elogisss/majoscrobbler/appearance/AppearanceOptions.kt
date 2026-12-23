package dev.elogisss.majoscrobbler.appearance

/** Modo de color: dinámico del sistema (Android 12+) o esquema propio. */
enum class ColorMode(val yamlName: String) {
    DYNAMIC("dynamic"),
    OWN("own");

    companion object {
        fun fromYaml(value: String?): ColorMode? =
            entries.firstOrNull { it.yamlName.equals(value, ignoreCase = true) }
    }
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

/** Opciones de apariencia que alimentan `MaterialExpressiveTheme`. */
data class AppearanceOptions(
    val colorMode: ColorMode = ColorMode.DYNAMIC,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val shapeIntensity: ShapeIntensity = ShapeIntensity.BALANCED,
    val density: DensityLevel = DensityLevel.DEFAULT,
    val textSize: TextSize = TextSize.DEFAULT,
    val motionStyle: MotionStyle = MotionStyle.EXPRESSIVE,
    val navBarStyle: NavBarStyle = NavBarStyle.CAPSULE,
    val navBarTone: NavBarTone = NavBarTone.TONAL,
    val tabLabelMode: TabLabelMode = TabLabelMode.AUTO,
    val hideNavOnScroll: Boolean = true,
    val ambientBackground: AmbientBackground = AmbientBackground.SUBTLE,
    val ambientSpeed: AmbientSpeed = AmbientSpeed.SLOW,
    val festiveMode: Boolean = false,
)
