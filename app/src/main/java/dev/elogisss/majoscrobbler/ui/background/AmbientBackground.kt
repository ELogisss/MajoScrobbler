package dev.elogisss.majoscrobbler.ui.background

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.view.Choreographer
import android.view.Display
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.Path
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.DEFAULT_AMBIENT_FPS
import dev.elogisss.majoscrobbler.appearance.MAX_AMBIENT_FPS
import dev.elogisss.majoscrobbler.appearance.MIN_AMBIENT_FPS
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.SnowflakeStyle
import dev.elogisss.majoscrobbler.appearance.resolveFestiveSeason
import dev.elogisss.majoscrobbler.appearance.sanitizeAmbientFps
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import java.time.LocalDate

/**
 * Alfa máximo del fondo ambiental (NORMAL). Medido con los esquemas propios de `Theme.kt`:
 * el peor contraste de `onSurface` sobre `surface` tintada con primary/tertiary/secondary
 * container al 10 % es 11.91:1 (claro, base 12.19:1) y 12.59:1 (oscuro, base 15.37:1);
 * ambos superan ampliamente WCAG AA (4.5:1) y AAA (7:1).
 */
const val MAX_AMBIENT_ALPHA = 0.10f
const val SUBTLE_AMBIENT_ALPHA = 0.05f
const val NORMAL_AMBIENT_ALPHA = 0.09f

/** En tema claro las figuras usan roles fuertes y un alfa mayor para que se vean. */
const val LIGHT_AMBIENT_ALPHA_BOOST = 2f
const val MAX_LIGHT_AMBIENT_ALPHA = 0.12f

/** Tras 30 s sin interacción el fondo baja automáticamente a 4 FPS hasta el siguiente toque. */
const val AMBIENT_IDLE_TIMEOUT_MS = 30_000L
const val AMBIENT_IDLE_FPS = 4

fun ambientFpsForIdle(configuredFps: Int, idle: Boolean): Int {
    val safe = sanitizeAmbientFps(configuredFps)
    return if (idle) minOf(safe, AMBIENT_IDLE_FPS) else safe
}

/** Fracción de tiempo (segundos) usada cuando las figuras están quietas. */
const val STATIC_AMBIENT_TIME_SECONDS = 0f

/** Multiplicadores de velocidad del flotado continuo (SLOW más lento que NORMAL). */
const val SLOW_AMBIENT_TIME_SCALE = 0.55f
const val NORMAL_AMBIENT_TIME_SCALE = 1f

/** Grosor del trazo de los copos de nieve, en coordenadas normalizadas 0..1. */
const val SNOWFLAKE_STROKE_WIDTH = 0.09f

private const val SNOWFLAKE_ARMS = 6
private const val SNOWFLAKE_ARM_LENGTH = 0.44f
private const val SNOWFLAKE_BRANCH_ANGLE_RADIANS = 0.61f

/** Estilo de las formas del fondo ambiental. */
enum class AmbientShapeStyle {
    MATERIAL_SHAPES,
    SNOWFLAKES,
}

fun ambientShapeStyleFor(festiveMode: Boolean): AmbientShapeStyle =
    if (festiveMode) AmbientShapeStyle.SNOWFLAKES else AmbientShapeStyle.MATERIAL_SHAPES

/**
 * FPS configurables del fondo. El valor guardado por defecto es 30, pero en pantallas de menos
 * refresco se limita al máximo real. La velocidad del movimiento depende del tiempo real, no de
 * los FPS, así que subir los FPS solo suaviza (y gasta más batería).
 */
fun ambientMaxFps(refreshRateHz: Float): Int =
    if (!refreshRateHz.isFinite() || refreshRateHz <= 0f) {
        60
    } else {
        refreshRateHz.roundToInt().coerceAtLeast(MIN_AMBIENT_FPS)
    }

fun ambientFpsOptions(refreshRateHz: Float): List<Int> {
    val max = ambientMaxFps(refreshRateHz).coerceAtMost(MAX_AMBIENT_FPS)
    val standard = listOf(4, 15, 30, 60, 90, 120, 144, 165, 240)
    return (standard.filter { it <= max } + max).distinct().sorted()
}

fun defaultAmbientFps(refreshRateHz: Float): Int =
    minOf(DEFAULT_AMBIENT_FPS, ambientMaxFps(refreshRateHz)).coerceAtLeast(MIN_AMBIENT_FPS)

fun resolveAmbientFps(requested: Int, refreshRateHz: Float): Int =
    sanitizeAmbientFps(requested).coerceAtMost(ambientMaxFps(refreshRateHz))

fun nearestAmbientFpsOption(requested: Int, options: List<Int>): Int =
    options.minByOrNull { abs(it - requested) } ?: requested

/** Duración mínima entre fotogramas del fondo para un objetivo de FPS. */
fun ambientFrameIntervalNanos(fps: Int): Long =
    1_000_000_000L / sanitizeAmbientFps(fps)

@Composable
fun rememberDisplayRefreshRateHz(): Float {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        val display = runCatching {
            context.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)
                ?.refreshRate
        }.getOrNull()
        display?.takeIf { it.isFinite() && it > 0f } ?: 60f
    }
}

/** El refresco lo fija Choreographer al ritmo de vsync y salta fotogramas según el objetivo. */
private const val DRIFT_SPEED_X = 0.42f
private const val DRIFT_SPEED_Y = 0.33f
private const val ROTATION_SPEED = 12f
private const val SWAY_SPEED = 0.8f

const val MIN_AMBIENT_FIGURES = 1
const val MAX_AMBIENT_FIGURES = 10
const val MIN_SNOWFLAKE_MULTIPLIER = 0.1f
const val MAX_SNOWFLAKE_MULTIPLIER = 2f
const val SNOWFLAKE_MULTIPLIER_STEP = 0.1f
const val SNOWFLAKE_BASE_COUNT = 30

/** Descripción pura de una figura: dónde nace, tamaño relativo, fase y ritmo. */
data class AmbientFigureSpec(
    val shapeIndex: Int,
    val colorIndex: Int,
    val baseX: Float,
    val baseY: Float,
    val sizeFraction: Float,
    val driftX: Float,
    val driftY: Float,
    val phaseRadians: Float,
    val spinSpeed: Float = 1f,
    val alternatingSign: Float = 1f,
)

/** Posición y giro calculados para una figura en un instante dado (segundos). */
data class AmbientFigureFrame(
    val x: Float,
    val y: Float,
    val rotationDegrees: Float,
)

private fun fractional(value: Float): Float = value - kotlin.math.floor(value)

private fun figureSpec(index: Int): AmbientFigureSpec {
    val h1 = fractional(index * 0.6180339f + 0.13f)
    val h2 = fractional(index * 0.4142135f + 0.29f)
    val h3 = fractional(index * 0.2718281f + 0.41f)
    val h4 = fractional(index * 0.1414213f + 0.07f)
    return AmbientFigureSpec(
        shapeIndex = index % 5,
        colorIndex = index % 3,
        baseX = 0.15f + h1 * 0.70f,
        baseY = 0.16f + h2 * 0.68f,
        sizeFraction = 0.24f + h3 * 0.10f,
        driftX = 0.05f + h4 * 0.03f,
        driftY = 0.04f + fractional(h4 + 0.3f) * 0.03f,
        phaseRadians = index * 1.3f,
        spinSpeed = 0.6f + h3 * 0.8f,
        alternatingSign = if (index % 2 == 0) 1f else -1f,
    )
}

/**
 * Figuras ordenadas del fondo según la cantidad configurada (1..10). Las formas se eligen de
 * MaterialShapes (Cookie9Sided, Clover4Leaf, Sunny, Flower, Puffy) y los colores de los
 * contenedores primary/tertiary/secondary del esquema.
 */
fun ambientFiguresFor(count: Int): List<AmbientFigureSpec> {
    val safeCount = count.coerceIn(MIN_AMBIENT_FIGURES, MAX_AMBIENT_FIGURES)
    return List(safeCount) { index -> figureSpec(index) }
}

fun ambientAlphaFor(mode: AmbientBackground): Float = when (mode) {
    AmbientBackground.OFF -> 0f
    AmbientBackground.SUBTLE -> SUBTLE_AMBIENT_ALPHA
    AmbientBackground.NORMAL -> NORMAL_AMBIENT_ALPHA
}

/** Con OFF no se dibuja ninguna figura (solo `surface`). */
fun ambientDrawsFigures(mode: AmbientBackground): Boolean = mode != AmbientBackground.OFF

/**
 * Las figuras solo se mueven con animaciones del sistema activas, movimiento Expressive, app en
 * primer plano y un modo distinto de OFF. En STANDARD o con animaciones desactivadas quedan quietas.
 */
fun ambientShouldAnimate(
    mode: AmbientBackground,
    motionStyle: MotionStyle,
    animationsEnabled: Boolean,
    inForeground: Boolean,
): Boolean = ambientDrawsFigures(mode) &&
    animationsEnabled &&
    motionStyle != MotionStyle.STANDARD &&
    inForeground

/**
 * Calcula posición y giro de una figura a partir del tiempo en segundos. Flotado continuo y
 * determinista: la escala (tamaño) es siempre `spec.sizeFraction`, nunca cambia con el tiempo.
 * Sin allocations por frame.
 */
fun ambientFigureX(
    spec: AmbientFigureSpec,
    timeSeconds: Float,
    swayScale: Float = 1f,
): Float {
    val angle = timeSeconds * DRIFT_SPEED_X + spec.phaseRadians
    return spec.baseX + sin(angle) * spec.driftX * swayScale
}

fun ambientFigureY(
    spec: AmbientFigureSpec,
    timeSeconds: Float,
    swayScale: Float = 1f,
): Float {
    val angle = timeSeconds * DRIFT_SPEED_Y + spec.phaseRadians
    return spec.baseY + cos(angle) * spec.driftY * swayScale
}

private fun normalizeDegrees(degrees: Float): Float =
    ((degrees % 360f) + 360f) % 360f

fun ambientFigureRotation(
    spec: AmbientFigureSpec,
    timeSeconds: Float,
    rotationSpeed: Float = 1f,
    direction: AmbientRotationDirection = AmbientRotationDirection.ALTERNATING,
    hasAnimations: Boolean = true,
): Float {
    val signed = when (direction) {
        AmbientRotationDirection.CLOCKWISE -> 1f
        AmbientRotationDirection.COUNTERCLOCKWISE -> -1f
        AmbientRotationDirection.ALTERNATING -> spec.alternatingSign
    }
    val baseDegrees = spec.phaseRadians * 57.2958f
    if (!hasAnimations) return normalizeDegrees(baseDegrees)
    val delta = timeSeconds * ROTATION_SPEED * spec.spinSpeed * rotationSpeed * signed
    return normalizeDegrees(baseDegrees + delta)
}

data class SnowflakeSpec(
    val variant: Int,
    val colorIndex: Int,
    val baseX: Float,
    val baseY: Float,
    val phaseRadians: Float,
    val fallSpeed: Float,
    val swayAmplitude: Float,
    val sizeFraction: Float,
    val spinSpeed: Float,
    val alternatingSign: Float,
)

data class SnowflakeFrame(
    val x: Float,
    val y: Float,
    val rotationDegrees: Float,
)

/** Cantidad de copos para un multiplicador 0.1..2.0 (paso 0.1) sobre una base de 30. */
fun snowflakeCountFor(multiplier: Float): Int {
    val clamped = multiplier.coerceIn(MIN_SNOWFLAKE_MULTIPLIER, MAX_SNOWFLAKE_MULTIPLIER)
    val tenths = (clamped / SNOWFLAKE_MULTIPLIER_STEP).roundToInt()
        .coerceIn(1, (MAX_SNOWFLAKE_MULTIPLIER / SNOWFLAKE_MULTIPLIER_STEP).roundToInt())
    return tenths * (SNOWFLAKE_BASE_COUNT * SNOWFLAKE_MULTIPLIER_STEP).roundToInt()
}

private fun snowflakeSpec(index: Int, style: SnowflakeStyle): SnowflakeSpec {
    val variant = when (style) {
        SnowflakeStyle.DOT -> 0
        SnowflakeStyle.STAR -> 1
        SnowflakeStyle.CLASSIC -> 2
        SnowflakeStyle.MIXED -> index % 3
    }
    val h1 = fractional(index * 0.7548777f + 0.19f)
    val h2 = fractional(index * 0.5698403f + 0.37f)
    val h3 = fractional(index * 0.3247179f + 0.61f)
    val h4 = fractional(index * 0.2236068f + 0.43f)
    return SnowflakeSpec(
        variant = variant,
        colorIndex = index % 3,
        baseX = 0.04f + h1 * 0.92f,
        baseY = h2,
        phaseRadians = index * 1.17f,
        fallSpeed = 0.04f + h3 * 0.06f,
        swayAmplitude = 0.01f + h4 * 0.025f,
        sizeFraction = 0.015f + fractional(h1 + 0.5f) * 0.015f,
        spinSpeed = 0.5f + h2 * 1.0f,
        alternatingSign = if (index % 2 == 0) 1f else -1f,
    )
}

/**
 * Copos deterministas por índice: mover el multiplicador añade o quita copos sin recolocar los
 * existentes. `multiplier` se conserva en la firma para el llamador; la cantidad ya viene en
 * `count`.
 */
@Suppress("UNUSED_PARAMETER")
fun snowflakesFor(
    count: Int,
    style: SnowflakeStyle,
    multiplier: Float = 1f,
): List<SnowflakeSpec> {
    val safeCount = count.coerceIn(0, snowflakeCountFor(MAX_SNOWFLAKE_MULTIPLIER))
    return List(safeCount) { index -> snowflakeSpec(index, style) }
}

fun snowflakeX(spec: SnowflakeSpec, timeSeconds: Float, swayScale: Float): Float =
    spec.baseX + sin(timeSeconds * SWAY_SPEED + spec.phaseRadians) * spec.swayAmplitude * swayScale

fun snowflakeY(spec: SnowflakeSpec, timeSeconds: Float, dropSpeed: Float): Float =
    ((spec.baseY + timeSeconds * spec.fallSpeed * dropSpeed) % 1.1f) - 0.05f

fun snowflakeRotation(
    spec: SnowflakeSpec,
    timeSeconds: Float,
    rotationDegreesPerSecond: Float,
    direction: AmbientRotationDirection = AmbientRotationDirection.ALTERNATING,
): Float {
    val signed = when (direction) {
        AmbientRotationDirection.CLOCKWISE -> 1f
        AmbientRotationDirection.COUNTERCLOCKWISE -> -1f
        AmbientRotationDirection.ALTERNATING -> spec.alternatingSign
    }
    return normalizeDegrees(
        spec.phaseRadians * 57.2958f +
            timeSeconds * rotationDegreesPerSecond * spec.spinSpeed * signed,
    )
}

fun snowflakeFrame(
    spec: SnowflakeSpec,
    timeSeconds: Float,
    rotationDegreesPerSecond: Float,
    dropSpeed: Float,
    swayScale: Float,
    direction: AmbientRotationDirection = AmbientRotationDirection.ALTERNATING,
): SnowflakeFrame = SnowflakeFrame(
    x = snowflakeX(spec, timeSeconds, swayScale),
    y = snowflakeY(spec, timeSeconds, dropSpeed),
    rotationDegrees = snowflakeRotation(spec, timeSeconds, rotationDegreesPerSecond, direction),
)

fun ambientFigureFrame(
    spec: AmbientFigureSpec,
    timeSeconds: Float,
    rotationSpeed: Float = 1f,
    direction: AmbientRotationDirection = AmbientRotationDirection.ALTERNATING,
    hasAnimations: Boolean = true,
): AmbientFigureFrame =
    AmbientFigureFrame(
        x = ambientFigureX(spec, timeSeconds),
        y = ambientFigureY(spec, timeSeconds),
        rotationDegrees = ambientFigureRotation(
            spec = spec,
            timeSeconds = timeSeconds,
            rotationSpeed = rotationSpeed,
            direction = direction,
            hasAnimations = hasAnimations,
        ),
    )

/**
 * Fondo ambiental de figuras Expressive muy sutiles detrás de todas las pantallas.
 *
 * Expressive plan:
 * - Formas: MaterialShapes grandes (Cookie9Sided, Clover4Leaf, Sunny, Flower, Puffy).
 * - Movimiento: flotado continuo en una View Android propia ([AmbientShapesView]) con refresco
 *   configurable (`ambientFps`, 4..refresco máximo; por defecto 30). Choreographer alinea los
 *   fotogramas a vsync y salta los no necesarios; el reloj usa tiempo real, así que la velocidad
 *   del movimiento no cambia con los FPS. Sin springs con rebote ni tween: las figuras se
 *   deslizan y giran despacio manteniendo SIEMPRE su tamaño. Al dibujar fuera del árbol de
 *   Compose el CPU en reposo baja: en un Moto G85 se midió ~121 % a 120 Hz frente a ~9 % a
 *   4 fps. Con STANDARD o animaciones del sistema desactivadas las figuras quedan quietas.
 *   `AmbientSpeed` multiplica la velocidad del reloj (SLOW 0.55x, NORMAL 1x).
 * - Componentes: capa `AndroidView` a pantalla completa sin imágenes ni capas extra.
 * - Énfasis: alfa máximo 0.10 en oscuro; en claro se usan roles fuertes y hasta 0.12 para que
 *   figuras y copos se vean sin bajar el texto de contraste AAA.
 * - Ajustes: `AmbientBackground` (OFF/SUBTLE/NORMAL), `AmbientSpeed`, `ambientFps`,
 *   `MotionStyle`, tema claro/oscuro; se pausa cuando la app no está en primer plano.
 */
@Composable
fun AmbientBackgroundLayer(
    options: AppearanceOptions,
    modifier: Modifier = Modifier,
    interactionState: State<Long>? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val mode = options.ambientBackground
    val festive = resolveFestiveSeason(options.festiveMode, LocalDate.now().monthValue)
    val shapeStyle = ambientShapeStyleFor(festive)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface),
    ) {
        if (!ambientDrawsFigures(mode)) return@Box

        val animationsEnabled = rememberSystemAnimationsEnabled()
        val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
        val inForeground = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
        val animate = ambientShouldAnimate(
            mode = mode,
            motionStyle = options.motionStyle,
            animationsEnabled = animationsEnabled,
            inForeground = inForeground,
        )

        val figureSpecs = remember(options.ambientFigureCount) {
            ambientFiguresFor(options.ambientFigureCount)
        }
        val snowSpecs = remember(options.snowflakeMultiplier, options.snowflakeStyle) {
            snowflakesFor(
                count = snowflakeCountFor(options.snowflakeMultiplier),
                style = options.snowflakeStyle,
                multiplier = options.snowflakeMultiplier,
            )
        }
        val lightSurface = isLightSurfaceColor(scheme.surface)
        val maxRefreshRateHz = rememberDisplayRefreshRateHz()
        val fps = resolveAmbientFps(options.ambientFps, maxRefreshRateHz)
        val interactionTimestamp = interactionState?.value
        val idle by produceState(
            initialValue = false,
            animate,
            interactionTimestamp,
        ) {
            value = false
            if (animate) {
                delay(AMBIENT_IDLE_TIMEOUT_MS)
                value = true
            }
        }
        val effectiveFps = ambientFpsForIdle(fps, idle)
        val alpha = remember(mode, options.ambientOpacity, lightSurface) {
            ambientDrawAlpha(effectiveAmbientAlpha(mode, options.ambientOpacity), lightSurface)
        }
        val colorInts = remember(
            scheme.primary,
            scheme.tertiary,
            scheme.secondary,
            scheme.primaryContainer,
            scheme.tertiaryContainer,
            scheme.secondaryContainer,
            lightSurface,
        ) {
            if (lightSurface) {
                intArrayOf(
                    scheme.primary.toArgb(),
                    scheme.tertiary.toArgb(),
                    scheme.secondary.toArgb(),
                )
            } else {
                intArrayOf(
                    scheme.primaryContainer.toArgb(),
                    scheme.tertiaryContainer.toArgb(),
                    scheme.secondaryContainer.toArgb(),
                )
            }
        }
        val shapes = rememberAmbientPaths(shapeStyle)
        val androidPaths = remember(shapes) { shapes.map { it.asAndroidPath() } }
        val timeScale = remember(options.ambientSpeed) {
            if (options.ambientSpeed == AmbientSpeed.SLOW) SLOW_AMBIENT_TIME_SCALE else NORMAL_AMBIENT_TIME_SCALE
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context -> AmbientShapesView(context) },
            update = { view ->
                view.configure(
                    renderMode = shapeStyle,
                    paths = androidPaths,
                    colors = colorInts,
                    figureSpecs = if (shapeStyle == AmbientShapeStyle.MATERIAL_SHAPES) figureSpecs else emptyList(),
                    snowflakeSpecs = if (shapeStyle == AmbientShapeStyle.SNOWFLAKES) snowSpecs else emptyList(),
                    alpha = alpha,
                    animate = animate,
                    timeScale = timeScale,
                    scale = options.ambientScale,
                    rotationSpeed = options.ambientRotationSpeed,
                    rotationDirection = options.ambientRotationDirection,
                    sway = options.ambientSway,
                    dropSpeed = options.snowflakeDropSpeed,
                    fps = effectiveFps,
                )
            },
        )
    }
}

/** Alfa efectivo del fondo: OFF no dibuja y el resto queda dentro del límite de contraste. */
fun effectiveAmbientAlpha(mode: AmbientBackground, opacity: Float): Float {
    if (mode == AmbientBackground.OFF) return 0f
    val safe = if (opacity.isFinite()) opacity else 0.05f
    return safe.coerceIn(0.02f, MAX_AMBIENT_ALPHA)
}

fun isLightSurfaceColor(surface: Color): Boolean = surface.luminance() > 0.5f

/** En claro se sube el alfa solo hasta el tope que mantiene AAA el texto de encima. */
fun ambientDrawAlpha(alpha: Float, lightSurface: Boolean): Float =
    if (lightSurface) {
        (alpha * LIGHT_AMBIENT_ALPHA_BOOST).coerceAtMost(MAX_LIGHT_AMBIENT_ALPHA)
    } else {
        alpha
    }

/**
 * Dibuja las figuras en una View Android propia (fuera del árbol de dibujo de Compose): así la
 * animación no fuerza a Compose a redibujar toda la pantalla en cada frame y el consumo en
 * reposo baja drásticamente. El tamaño de cada figura es constante; solo cambian traslación y
 * giro, calculados con las funciones puras de este archivo.
 */
private class AmbientShapesView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private var paths: List<android.graphics.Path> = emptyList()
    private var colors: IntArray = IntArray(0)
    private var figureSpecs: List<AmbientFigureSpec> = emptyList()
    private var snowflakeSpecs: List<SnowflakeSpec> = emptyList()
    private var renderMode: AmbientShapeStyle = AmbientShapeStyle.MATERIAL_SHAPES
    private var alpha: Float = 0f
    private var timeScale: Float = 1f
    private var timeSeconds: Float = STATIC_AMBIENT_TIME_SECONDS
    private var shouldAnimate: Boolean = false
    private var scale: Float = 1f
    private var rotationSpeed: Float = 1f
    private var rotationDirection: AmbientRotationDirection = AmbientRotationDirection.ALTERNATING
    private var sway: Float = 1f
    private var dropSpeed: Float = 1f
    private var running: Boolean = false
    private var baseElapsedRealtimeNanos: Long = 0L
    private var baseTimeSeconds: Float = STATIC_AMBIENT_TIME_SECONDS
    private var frameIntervalNanos: Long = ambientFrameIntervalNanos(DEFAULT_AMBIENT_FPS)
    private val choreographer = Choreographer.getInstance()
    private val tickCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val nowNanos = SystemClock.elapsedRealtimeNanos()
            val elapsedSeconds = (nowNanos - baseElapsedRealtimeNanos) / 1_000_000_000f
            timeSeconds = baseTimeSeconds + elapsedSeconds * timeScale
            invalidate()
            choreographer.postFrameCallbackDelayed(
                this,
                (frameIntervalNanos / 1_000_000L).coerceAtLeast(1L),
            )
        }
    }

    fun configure(
        renderMode: AmbientShapeStyle,
        paths: List<android.graphics.Path>,
        colors: IntArray,
        figureSpecs: List<AmbientFigureSpec>,
        snowflakeSpecs: List<SnowflakeSpec>,
        alpha: Float,
        animate: Boolean,
        timeScale: Float,
        scale: Float,
        rotationSpeed: Float,
        rotationDirection: AmbientRotationDirection,
        sway: Float,
        dropSpeed: Float,
        fps: Int,
    ) {
        this.renderMode = renderMode
        this.paths = paths
        this.colors = colors
        this.figureSpecs = figureSpecs
        this.snowflakeSpecs = snowflakeSpecs
        this.alpha = alpha
        this.timeScale = timeScale
        this.shouldAnimate = animate
        this.scale = scale
        this.rotationSpeed = rotationSpeed
        this.rotationDirection = rotationDirection
        this.sway = sway
        this.dropSpeed = dropSpeed
        this.frameIntervalNanos = ambientFrameIntervalNanos(fps)
        if (animate) {
            start()
        } else {
            stop()
        }
        invalidate()
    }

    private fun start() {
        if (running || !isAttachedToWindow) return
        running = true
        baseElapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        baseTimeSeconds = timeSeconds
        choreographer.removeFrameCallback(tickCallback)
        choreographer.postFrameCallback(tickCallback)
    }

    private fun stop() {
        if (!running) return
        running = false
        choreographer.removeFrameCallback(tickCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (shouldAnimate) start()
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (colors.isEmpty()) return
        val widthPx = width.toFloat()
        val heightPx = height.toFloat()
        val minSide = minOf(widthPx, heightPx)
        val alphaInt = (alpha * 255f).roundToInt().coerceIn(0, 255)
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        when (renderMode) {
            AmbientShapeStyle.MATERIAL_SHAPES -> drawFigures(canvas, widthPx, heightPx, minSide, alphaInt)
            AmbientShapeStyle.SNOWFLAKES -> drawSnowflakes(canvas, widthPx, heightPx, minSide, alphaInt)
        }
    }

    private fun drawFigures(
        canvas: Canvas,
        widthPx: Float,
        heightPx: Float,
        minSide: Float,
        alphaInt: Int,
    ) {
        if (figureSpecs.isEmpty() || paths.isEmpty()) return
        paint.style = Paint.Style.FILL
        paint.strokeWidth = 0f
        for (index in figureSpecs.indices) {
            val spec = figureSpecs[index]
            val shape = paths[spec.shapeIndex % paths.size]
            val color = colors[spec.colorIndex % colors.size]
            val side = minSide * spec.sizeFraction * scale
            val centerX = ambientFigureX(spec, timeSeconds, sway) * widthPx
            val centerY = ambientFigureY(spec, timeSeconds, sway) * heightPx
            val rotation = ambientFigureRotation(
                spec = spec,
                timeSeconds = timeSeconds,
                rotationSpeed = rotationSpeed,
                direction = rotationDirection,
            )
            paint.color = (color and 0x00FFFFFF) or (alphaInt shl 24)
            canvas.save()
            canvas.translate(centerX, centerY)
            canvas.rotate(rotation)
            canvas.scale(side, side)
            canvas.translate(-0.5f, -0.5f)
            canvas.drawPath(shape, paint)
            canvas.restore()
        }
    }

    private fun drawSnowflakes(
        canvas: Canvas,
        widthPx: Float,
        heightPx: Float,
        minSide: Float,
        alphaInt: Int,
    ) {
        if (snowflakeSpecs.isEmpty() || paths.isEmpty()) return
        for (index in snowflakeSpecs.indices) {
            val spec = snowflakeSpecs[index]
            val x = snowflakeX(spec, timeSeconds, sway)
            val y = snowflakeY(spec, timeSeconds, dropSpeed)
            val rotation = snowflakeRotation(
                spec = spec,
                timeSeconds = timeSeconds,
                rotationDegreesPerSecond = ROTATION_SPEED * rotationSpeed,
                direction = rotationDirection,
            )
            val color = colors[spec.colorIndex % colors.size]
            val side = (minSide * spec.sizeFraction * scale).coerceAtLeast(2f)
            val centerX = x * widthPx
            val centerY = y * heightPx
            paint.color = (color and 0x00FFFFFF) or (alphaInt shl 24)
            canvas.save()
            canvas.translate(centerX, centerY)
            canvas.rotate(rotation)
            if (spec.variant == 0) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(0f, 0f, side * 0.22f, paint)
            } else {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = SNOWFLAKE_STROKE_WIDTH
                val path = paths[spec.variant % paths.size]
                canvas.scale(side, side)
                canvas.translate(-0.5f, -0.5f)
                canvas.drawPath(path, paint)
            }
            canvas.restore()
        }
    }
}
@Composable
private fun rememberAmbientPaths(style: AmbientShapeStyle): List<Path> =
    when (style) {
        AmbientShapeStyle.SNOWFLAKES -> remember { snowflakePaths() }
        AmbientShapeStyle.MATERIAL_SHAPES -> rememberMaterialShapePaths()
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun rememberMaterialShapePaths(): List<Path> {
    val cookie = MaterialShapes.Cookie9Sided.toPath()
    val clover = MaterialShapes.Clover4Leaf.toPath()
    val sunny = MaterialShapes.Sunny.toPath()
    val flower = MaterialShapes.Flower.toPath()
    val puffy = MaterialShapes.Puffy.toPath()
    return remember(cookie, clover, sunny, flower, puffy) {
        listOf(cookie, clover, sunny, flower, puffy)
    }
}

/** Paths de copo: índice 0 es el punto (no se usa path), 1 estrella y 2 con ramas. */
private fun snowflakePaths(): List<Path> = List(3) { variant ->
    if (variant == 0) Path() else buildSnowflakePath(variant)
}

private fun buildSnowflakePath(variant: Int): Path {
    val path = Path()
    val center = 0.5f
    val innerFraction = 0.56f + (variant % 5) * 0.02f
    val innerLength = 0.13f + (variant % 3) * 0.02f
    val outerFraction = 0.78f + ((variant + 1) % 4) * 0.02f
    val outerLength = 0.09f + ((variant + 2) % 3) * 0.02f
    for (arm in 0 until SNOWFLAKE_ARMS) {
        val angle = arm * (PI.toFloat() / 3f)
        val dx = cos(angle)
        val dy = sin(angle)
        path.moveTo(center, center)
        path.lineTo(center + dx * SNOWFLAKE_ARM_LENGTH, center + dy * SNOWFLAKE_ARM_LENGTH)
        addSnowflakeBranch(path, center, angle, innerFraction, innerLength)
        addSnowflakeBranch(path, center, angle, outerFraction, outerLength)
    }
    return path
}

private fun addSnowflakeBranch(
    path: Path,
    center: Float,
    armAngle: Float,
    alongFraction: Float,
    branchLength: Float,
) {
    val dx = cos(armAngle)
    val dy = sin(armAngle)
    val baseX = center + dx * SNOWFLAKE_ARM_LENGTH * alongFraction
    val baseY = center + dy * SNOWFLAKE_ARM_LENGTH * alongFraction
    for (side in intArrayOf(-1, 1)) {
        val branchAngle = armAngle + side * SNOWFLAKE_BRANCH_ANGLE_RADIANS
        path.moveTo(baseX, baseY)
        path.lineTo(
            baseX + cos(branchAngle) * branchLength,
            baseY + sin(branchAngle) * branchLength,
        )
    }
}
