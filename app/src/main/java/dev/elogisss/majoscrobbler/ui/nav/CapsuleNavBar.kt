package dev.elogisss.majoscrobbler.ui.nav

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.appearance.NavBarTone
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.appearance.effectiveSpringIntensity
import dev.elogisss.majoscrobbler.ui.theme.LocalSpringIntensity
import kotlin.math.abs
import kotlin.math.roundToInt

/** Alto visual de la cápsula horizontal (48dp de píldora + 8dp de padding arriba y abajo). */
val CapsuleBarHeight: Dp = 64.dp

/** Margen inferior entre la cápsula horizontal y el inset de navegación. */
val CapsuleBottomMargin: Dp = 12.dp

/** Margen lateral de la cápsula respecto a los bordes seguros de la pantalla. */
val CapsuleHorizontalMargin: Dp = 16.dp

/** Margen superior e inferior de la cápsula vertical respecto al área segura. */
val CapsuleVerticalMargin: Dp = 16.dp

/** Separación entre la cápsula vertical y el contenido. */
val CapsuleVerticalContentMargin: Dp = 12.dp

/** Espacio extra que las listas con scroll reservan bajo la cápsula horizontal. */
val CapsuleContentClearance: Dp = 12.dp

private val CapsulePillMinWidth = 48.dp
private val CapsulePillHeight = 48.dp
private val CapsuleLabelGap = 6.dp
private val CapsuleStackedLabelGap = 2.dp
private val CapsuleVerticalLabelGap = 2.dp
private val CapsulePillHorizontalPadding = 12.dp
private val CapsuleVerticalPillHorizontalPadding = 8.dp
private val CapsuleIconSize = 24.dp
private val CapsulePadding = 8.dp
private val CapsuleCompactPadding = 4.dp
private val CapsuleItemSpacing = 4.dp
private val CapsuleCompactItemSpacing = 2.dp

/** Contracción inicial máxima de la píldora al cambiar de pestaña (antes del rebote spring). */
internal const val CAPSULE_SPRING_MAX_SCALE_DELTA = 0.32f

/**
 * Escala de la píldora activa durante el pulso spring de cambio de pestaña.
 * `pulse` va de 0 a 1 con el spring del tema (puede sobrepasar 1); con intensidad 0 no hay efecto.
 */
fun capsulePillSpringScale(pulse: Float, intensity: Float): Float {
    val effective = effectiveSpringIntensity(intensity)
    if (effective <= 0f) return 1f
    val progress = pulse.coerceAtLeast(0f)
    return 1f - CAPSULE_SPRING_MAX_SCALE_DELTA * effective * (1f - progress)
}

/** Colores de la barra de navegación según el tono elegido en Apariencia. */
data class NavBarPalette(
    val container: Color,
    val content: Color,
    val activeContainer: Color,
    val activeContent: Color,
    val inactiveContent: Color,
)

@Composable
fun navBarPalette(tone: NavBarTone): NavBarPalette {
    val scheme = MaterialTheme.colorScheme
    return when (tone) {
        NavBarTone.TONAL -> NavBarPalette(
            container = scheme.surfaceContainerHigh,
            content = scheme.onSurface,
            activeContainer = scheme.primaryContainer,
            activeContent = scheme.onPrimaryContainer,
            inactiveContent = scheme.onSurfaceVariant,
        )

        NavBarTone.PRIMARY -> NavBarPalette(
            container = scheme.primaryContainer,
            content = scheme.onPrimaryContainer,
            activeContainer = scheme.primary,
            activeContent = scheme.onPrimary,
            inactiveContent = scheme.onPrimaryContainer,
        )

        NavBarTone.SECONDARY -> NavBarPalette(
            container = scheme.secondaryContainer,
            content = scheme.onSecondaryContainer,
            activeContainer = scheme.secondary,
            activeContent = scheme.onSecondary,
            inactiveContent = scheme.onSecondaryContainer,
        )
    }
}

/** Orientación de la cápsula flotante: barra inferior horizontal o lateral vertical. */
enum class CapsuleOrientation {
    HORIZONTAL,
    VERTICAL,
}

/** Decide si una pestaña muestra su nombre según el modo configurado. */
fun shouldShowTabLabel(
    mode: TabLabelMode,
    selected: Boolean,
    ultraNarrow: Boolean,
): Boolean = when (mode) {
    TabLabelMode.ALWAYS -> true
    TabLabelMode.ACTIVE_ONLY -> selected
    TabLabelMode.NEVER -> false
    TabLabelMode.AUTO -> selected && !ultraNarrow
}

/**
 * Peso continuo 0..1 de una pestaña a partir de la posición del pager
 * (`currentPage + currentPageOffsetFraction`). En una página exacta vale 1 y solo la vecina
 * comparte peso durante el arrastre; las páginas intermedias de un salto lejano no se componen.
 */
fun tabSelectionWeight(position: Float, index: Int): Float =
    (1f - abs(position - index.toFloat())).coerceIn(0f, 1f)

/** Posición y tamaño continuos de la píldora activa entre pestañas (en la unidad de sus tamaños). */
data class CapsulePillGeometry(val start: Float, val size: Float)

/**
 * Calcula dónde y cuánto mide la píldora para una posición continua del pager
 * (`currentPage + currentPageOffsetFraction`). `sizes` son anchos (horizontal) o altos (vertical)
 * de cada pestaña y `spacing` la separación entre ellas.
 */
fun interpolatedPillGeometry(
    position: Float,
    sizes: List<Float>,
    spacing: Float = 0f,
): CapsulePillGeometry {
    if (sizes.isEmpty()) return CapsulePillGeometry(0f, 0f)
    if (sizes.size == 1) return CapsulePillGeometry(0f, sizes[0])
    val clamped = position.coerceIn(0f, sizes.lastIndex.toFloat())
    val lower = kotlin.math.floor(clamped).toInt().coerceIn(0, sizes.lastIndex)
    val upper = (lower + 1).coerceAtMost(sizes.lastIndex)
    val fraction = (clamped - lower).coerceIn(0f, 1f)
    val lowerStart = sizes.take(lower).sum() + spacing * lower
    val upperStart = sizes.take(upper).sum() + spacing * upper
    val start = lowerStart + (upperStart - lowerStart) * fraction
    val size = sizes[lower] + (sizes[upper] - sizes[lower]) * fraction
    return CapsulePillGeometry(start = start, size = size)
}

/**
 * Fracción visible del texto de una pestaña (0 sin texto, 1 completo). Para los modos que solo
 * muestran la etiqueta activa sigue el peso continuo del pager; ALWAYS/NEVER son constantes.
 */
fun tabLabelReveal(
    mode: TabLabelMode,
    selectionWeight: Float,
    ultraNarrow: Boolean,
): Float {
    val weight = selectionWeight.coerceIn(0f, 1f)
    return when (mode) {
        TabLabelMode.ALWAYS -> 1f
        TabLabelMode.NEVER -> 0f
        TabLabelMode.ACTIVE_ONLY -> weight
        TabLabelMode.AUTO -> if (ultraNarrow) 0f else weight
    }
}

/** Ancho único de la píldora horizontal: icono + padding + texto revelado en la misma fracción. */
internal fun capsulePillWidth(labelWidth: Dp, reveal: Float): Dp =
    CapsulePillMinWidth + (CapsuleLabelGap + labelWidth) * reveal.coerceIn(0f, 1f)

/**
 * Ancho de la cápsula vertical. Usa el nombre más largo de todas las pestañas para que la cápsula
 * no se ensanche al cambiar de pestaña; si los nombres están ocultos queda solo la píldora de 48dp.
 */
fun verticalCapsuleWidth(maxLabelWidth: Dp, showLabels: Boolean): Dp {
    val pillWidth = if (showLabels) {
        maxOf(CapsulePillMinWidth, maxLabelWidth + CapsuleVerticalPillHorizontalPadding * 2)
    } else {
        CapsulePillMinWidth
    }
    return pillWidth + CapsulePadding * 2
}

/** Ancho de la píldora apilada (icono arriba, etiqueta pequeña debajo). */
internal fun stackedPillWidth(
    smallLabelWidth: Dp,
    horizontalPadding: Dp = CapsuleVerticalPillHorizontalPadding,
): Dp = maxOf(CapsulePillMinWidth, smallLabelWidth + horizontalPadding * 2)

/** Alto máximo de la etiqueta apilada para que icono + hueco + texto quepan en 48dp. */
internal fun stackedLabelHeightBudget(
    smallLabelHeight: Dp,
    pillHeight: Dp = CapsulePillHeight,
    iconSize: Dp = CapsuleIconSize,
    gap: Dp = CapsuleStackedLabelGap,
): Dp = minOf(
    smallLabelHeight,
    (pillHeight - iconSize - gap).coerceAtLeast(0.dp),
)

/** Cómo colocar las pestañas en la cápsula horizontal según el ancho disponible. */
enum class CapsuleHorizontalLayout {
    ROW,
    STACKED,
    STACKED_SCROLL,
}

/**
 * Decide el layout horizontal:
 * - sin etiquetas (NEVER o AUTO ultranarrow) siempre fila;
 * - si la fila con icono+etiqueta cabe en `availableWidth`, fila;
 * - si no, todas las pestañas apiladas con etiqueta `labelSmall`; scroll solo si ni así cabe.
 */
internal fun fitHorizontalCapsule(
    labelWidths: List<Dp>,
    smallLabelWidths: List<Dp>,
    labelMode: TabLabelMode,
    ultraNarrow: Boolean,
    availableWidth: Dp,
    spacing: Dp = CapsuleItemSpacing,
    padding: Dp = CapsulePadding,
    minPillWidth: Dp = CapsulePillMinWidth,
    pillHorizontalPadding: Dp = CapsuleVerticalPillHorizontalPadding,
): CapsuleHorizontalLayout {
    val count = labelWidths.size
    if (count == 0) return CapsuleHorizontalLayout.ROW
    if (labelMode == TabLabelMode.NEVER || (labelMode == TabLabelMode.AUTO && ultraNarrow)) {
        return CapsuleHorizontalLayout.ROW
    }
    val baseWidth = minPillWidth * count + spacing * (count - 1) + padding * 2
    val labelExtra = when (labelMode) {
        TabLabelMode.NEVER -> 0.dp
        TabLabelMode.ALWAYS -> {
            var extra = 0.dp
            for (width in labelWidths) extra += CapsuleLabelGap + width
            extra
        }
        TabLabelMode.ACTIVE_ONLY, TabLabelMode.AUTO ->
            CapsuleLabelGap + (labelWidths.maxOrNull() ?: 0.dp)
    }
    if (baseWidth + labelExtra <= availableWidth) return CapsuleHorizontalLayout.ROW

    var stackedWidth = padding * 2 + spacing * (count - 1)
    for (index in 0 until count) {
        val smallWidth = smallLabelWidths.getOrElse(index) { 0.dp }
        stackedWidth += stackedPillWidth(smallWidth, pillHorizontalPadding)
    }
    return if (stackedWidth <= availableWidth) {
        CapsuleHorizontalLayout.STACKED
    } else {
        CapsuleHorizontalLayout.STACKED_SCROLL
    }
}

/** Métrica de los nombres de pestaña medidos con el estilo actual del tema. */
internal data class CapsuleLabelMetrics(
    val labels: List<String>,
    val widths: List<Dp>,
    val height: Dp,
    val maxWidth: Dp,
    val smallWidths: List<Dp>,
    val smallHeight: Dp,
)

/** Ajuste vertical de la cápsula: si caben nombres, padding/separación compactos o scroll. */
internal data class VerticalCapsuleFit(
    val showLabels: Boolean,
    val outerPadding: Dp,
    val itemSpacing: Dp,
    val scrollable: Boolean,
)

/**
 * Decide cómo encajar las 4 pestañas en el alto disponible:
 * 1. si caben nombres (según `TabLabelMode`), se muestran;
 * 2. si no caben, se ocultan primero los nombres;
 * 3. si aún no cabe, se compactan padding y separación sin bajar ningún objetivo de 48dp;
 * 4. como último recurso la cápsula hace scroll vertical manteniendo 48dp por pestaña.
 */
internal fun fitVerticalCapsule(
    availableHeight: Dp,
    labelHeight: Dp,
    labelMode: TabLabelMode,
    tabCount: Int = MainTabs.size,
): VerticalCapsuleFit {
    if (tabCount <= 0) {
        return VerticalCapsuleFit(
            showLabels = false,
            outerPadding = CapsulePadding,
            itemSpacing = CapsuleItemSpacing,
            scrollable = false,
        )
    }
    val minItemsHeight = CapsulePillHeight * tabCount
    val baseHeight = minItemsHeight +
        CapsuleItemSpacing * (tabCount - 1) +
        CapsulePadding * 2
    val compactHeight = minItemsHeight +
        CapsuleCompactItemSpacing * (tabCount - 1) +
        CapsuleCompactPadding * 2
    if (baseHeight > availableHeight) {
        return when {
            compactHeight <= availableHeight -> VerticalCapsuleFit(
                showLabels = false,
                outerPadding = CapsuleCompactPadding,
                itemSpacing = CapsuleCompactItemSpacing,
                scrollable = false,
            )

            minItemsHeight <= availableHeight -> VerticalCapsuleFit(
                showLabels = false,
                outerPadding = 0.dp,
                itemSpacing = 0.dp,
                scrollable = false,
            )

            else -> VerticalCapsuleFit(
                showLabels = false,
                outerPadding = 0.dp,
                itemSpacing = 0.dp,
                scrollable = true,
            )
        }
    }
    val namedTabs = when (labelMode) {
        TabLabelMode.NEVER -> 0
        TabLabelMode.ALWAYS -> tabCount
        TabLabelMode.AUTO, TabLabelMode.ACTIVE_ONLY -> 1
    }
    if (namedTabs == 0) {
        return VerticalCapsuleFit(
            showLabels = false,
            outerPadding = CapsulePadding,
            itemSpacing = CapsuleItemSpacing,
            scrollable = false,
        )
    }
    val labelsHeight = baseHeight + (CapsuleVerticalLabelGap + labelHeight) * namedTabs
    return VerticalCapsuleFit(
        showLabels = labelsHeight <= availableHeight,
        outerPadding = CapsulePadding,
        itemSpacing = CapsuleItemSpacing,
        scrollable = false,
    )
}

@Composable
internal fun rememberCapsuleLabelMetrics(): CapsuleLabelMetrics {
    val labels = MainTabs.map { stringResource(it.labelRes) }
    val style = MaterialTheme.typography.labelLarge
    val smallStyle = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    return remember(labels, style, smallStyle, density, textMeasurer) {
        val layouts = labels.map { label ->
            textMeasurer.measure(
                text = label,
                style = style,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
        val smallLayouts = labels.map { label ->
            textMeasurer.measure(
                text = label,
                style = smallStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
        val widths = layouts.map { with(density) { it.size.width.toDp() } }
        val height = with(density) {
            (layouts.maxOfOrNull { it.size.height } ?: 0).toDp()
        }
        val smallWidths = smallLayouts.map { with(density) { it.size.width.toDp() } }
        val smallHeight = with(density) {
            (smallLayouts.maxOfOrNull { it.size.height } ?: 0).toDp()
        }
        CapsuleLabelMetrics(
            labels = labels,
            widths = widths,
            height = height,
            maxWidth = widths.maxOrNull() ?: 0.dp,
            smallWidths = smallWidths,
            smallHeight = smallHeight,
        )
    }
}

private data class CapsuleTabVisual(
    val tab: MainTab,
    val label: String,
    val labelWidth: Dp,
    val smallLabelWidth: Dp,
    val weight: Float,
    val reveal: Float,
    val container: Color,
    val content: Color,
)

/**
 * Barra de navegación en forma de cápsula flotante, horizontal o vertical.
 *
 * Expressive plan:
 * - Formas: contenedor `shapes.extraLarge` (horizontal) o `shapes.extraExtraLarge` (vertical,
 *   extremo totalmente redondeado) y píldora activa en `primaryContainer`; el resto de pestañas no
 *   pinta fondo.
 * - Movimiento: posición continua derivada de `currentPage + currentPageOffsetFraction`; la
 *   píldora sigue al pager en el mismo frame. Los saltos adyacentes los anima el pager con
 *   `tabScrollAnimationSpec()` y un salto lejano (o "quitar animaciones") hace snap en el pager,
 *   así que la píldora también salta sin recorrer posiciones intermedias. En vertical el nombre se
 *   revela debajo del icono con el mismo peso continuo; sin `animateContentSize` ni clips que
 *   recorten texto.
 * - Componentes: `Surface` tonal `surfaceContainerHigh` sin sombra + `Icon`/`Text`; misma lógica de
 *   pestañas reutilizada en ambas orientaciones.
 * - Énfasis: píldora activa con icono + nombre en `labelLarge`; inactivas solo icono. La cápsula
 *   vertical mide siempre lo mismo según el nombre más largo y oculta nombres si no cabe en alto.
 * - Ajustes: `TabLabelMode` (AUTO con umbral 360dp, ALWAYS, ACTIVE_ONLY, NEVER), tema y
 *   "quitar animaciones" (snap).
 *
 * No se usa `HorizontalFloatingToolbar` porque impone elevación/sombra y colores propios que
 * chocan con las reglas de diseño de la app (contenedores tonales sin sombras) y no permite
 * controlar la píldora activa con etiqueta animada; se construye con Surface + Row/Column.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleNavBar(
    selectedPosition: () -> Float,
    labelMode: TabLabelMode,
    ultraNarrow: Boolean,
    onTabClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    tone: NavBarTone = NavBarTone.TONAL,
    maxWidth: Dp = Dp.Unspecified,
    orientation: CapsuleOrientation = CapsuleOrientation.HORIZONTAL,
    verticalMaxHeight: Dp = Dp.Unspecified,
) {
    val palette = navBarPalette(tone)
    val lastIndex = (MainTabs.size - 1).toFloat()
    val position = selectedPosition().coerceIn(0f, lastIndex)
    val springIntensity = LocalSpringIntensity.current
    val motionScheme = MaterialTheme.motionScheme
    val currentSpringIntensity by rememberUpdatedState(springIntensity)
    val selectedTabIndex = position.roundToInt().coerceIn(0, MainTabs.lastIndex)
    val pillPulse = remember { Animatable(1f) }
    var lastSelectedTabIndex by remember { mutableStateOf(selectedTabIndex) }
    LaunchedEffect(selectedTabIndex) {
        if (selectedTabIndex == lastSelectedTabIndex) return@LaunchedEffect
        lastSelectedTabIndex = selectedTabIndex
        if (currentSpringIntensity > 0f) {
            pillPulse.snapTo(0f)
            pillPulse.animateTo(
                targetValue = 1f,
                animationSpec = motionScheme.fastSpatialSpec(),
            )
        } else {
            pillPulse.snapTo(1f)
        }
    }
    val pillSpringScale = capsulePillSpringScale(pillPulse.value, springIntensity)

    val labelMetrics = rememberCapsuleLabelMetrics()
    val labelStyle = MaterialTheme.typography.labelLarge
    val smallLabelStyle = MaterialTheme.typography.labelSmall
    val stackedLabelHeight = stackedLabelHeightBudget(labelMetrics.smallHeight)
    val stackedLabelFitScale = if (labelMetrics.smallHeight > 0.dp) {
        (stackedLabelHeight / labelMetrics.smallHeight).coerceIn(0f, 1f)
    } else {
        1f
    }
    val isVertical = orientation == CapsuleOrientation.VERTICAL
    val verticalFit = remember(orientation, verticalMaxHeight, labelMetrics, labelMode) {
        if (isVertical && verticalMaxHeight != Dp.Unspecified) {
            fitVerticalCapsule(
                availableHeight = verticalMaxHeight,
                labelHeight = labelMetrics.height,
                labelMode = labelMode,
            )
        } else {
            VerticalCapsuleFit(
                showLabels = !isVertical || labelMode != TabLabelMode.NEVER,
                outerPadding = CapsulePadding,
                itemSpacing = CapsuleItemSpacing,
                scrollable = false,
            )
        }
    }
    val tabVisuals = MainTabs.mapIndexed { index, tab ->
        val weight = tabSelectionWeight(position, index)
        val baseReveal = tabLabelReveal(
            mode = labelMode,
            selectionWeight = weight,
            ultraNarrow = ultraNarrow && !isVertical,
        )
        val reveal = if (isVertical && !verticalFit.showLabels) 0f else baseReveal
        CapsuleTabVisual(
            tab = tab,
            label = labelMetrics.labels[index],
            labelWidth = labelMetrics.widths[index],
            smallLabelWidth = labelMetrics.smallWidths[index],
            weight = weight,
            reveal = reveal,
            container = lerp(Color.Transparent, palette.activeContainer, weight),
            content = lerp(palette.inactiveContent, palette.activeContent, weight),
        )
    }
    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    val verticalWidth = if (isVertical) {
        verticalCapsuleWidth(labelMetrics.maxWidth, verticalFit.showLabels)
    } else {
        Dp.Unspecified
    }

    BoxWithConstraints(
        modifier = modifier
            .then(if (maxWidth != Dp.Unspecified) Modifier.widthIn(max = maxWidth) else Modifier),
    ) {
        val availableWidth = if (constraints.hasBoundedWidth) {
            with(LocalDensity.current) { constraints.maxWidth.toDp() }
        } else {
            Dp.Infinity
        }
        val horizontalLayout = if (isVertical) {
            CapsuleHorizontalLayout.ROW
        } else {
            fitHorizontalCapsule(
                labelWidths = labelMetrics.widths,
                smallLabelWidths = labelMetrics.smallWidths,
                labelMode = labelMode,
                ultraNarrow = ultraNarrow,
                availableWidth = availableWidth,
            )
        }
        val itemSizes: List<Dp> = if (isVertical) {
            tabVisuals.map { visual ->
                CapsulePillHeight +
                    (CapsuleVerticalLabelGap + labelMetrics.height) * visual.reveal
            }
        } else {
            tabVisuals.map { visual ->
                if (horizontalLayout == CapsuleHorizontalLayout.ROW) {
                    capsulePillWidth(visual.labelWidth, visual.reveal)
                } else {
                    stackedPillWidth(visual.smallLabelWidth)
                }
            }
        }
        val pillSpacing = if (isVertical) verticalFit.itemSpacing else CapsuleItemSpacing
        val pillGeometry = interpolatedPillGeometry(
            position = position,
            sizes = itemSizes.map { it.value },
            spacing = pillSpacing.value,
        )
        val horizontalPillOffsetX = CapsulePadding + pillGeometry.start.dp
        val verticalPillOffsetY = verticalFit.outerPadding + pillGeometry.start.dp
        val pillShape = if (isVertical) {
            MaterialTheme.shapes.extraExtraLarge
        } else {
            MaterialTheme.shapes.extraLarge
        }
        Surface(
            modifier = Modifier
                .then(
                    when {
                        isVertical -> Modifier.width(verticalWidth)
                        else -> Modifier.heightIn(min = CapsuleBarHeight)
                    },
                )
                .then(
                    if (isVertical && verticalMaxHeight != Dp.Unspecified) {
                        Modifier.heightIn(max = verticalMaxHeight)
                    } else {
                        Modifier
                    },
                ),
            shape = pillShape,
            color = palette.container,
            contentColor = palette.content,
            tonalElevation = 0.dp,
        ) {
            val scrollModifier = when {
                isVertical && verticalFit.scrollable -> Modifier.verticalScroll(verticalScrollState)
                !isVertical && horizontalLayout != CapsuleHorizontalLayout.STACKED ->
                    Modifier.horizontalScroll(horizontalScrollState)

                else -> Modifier
            }
            Box(modifier = scrollModifier) {
                Box {
                    Box(
                        modifier = Modifier
                            .offset(
                                x = if (isVertical) 0.dp else horizontalPillOffsetX,
                                y = if (isVertical) verticalPillOffsetY else CapsulePadding,
                            )
                            .then(
                                if (isVertical) {
                                    Modifier
                                        .fillMaxWidth()
                                        .height(pillGeometry.size.dp)
                                } else {
                                    Modifier
                                        .width(pillGeometry.size.dp)
                                        .height(CapsulePillHeight)
                                },
                            )
                            .graphicsLayer {
                                scaleX = pillSpringScale
                                scaleY = pillSpringScale
                                transformOrigin = TransformOrigin.Center
                            }
                            .background(palette.activeContainer, pillShape),
                    )
                    if (isVertical) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = verticalFit.outerPadding),
                            verticalArrangement = Arrangement.spacedBy(verticalFit.itemSpacing),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            tabVisuals.forEach { visual ->
                                val itemHeight = CapsulePillHeight +
                                    (CapsuleVerticalLabelGap + labelMetrics.height) * visual.reveal
                                val tabInteraction = remember(visual.tab.route) {
                                    MutableInteractionSource()
                                }
                                val tabPressed by tabInteraction.collectIsPressedAsState()
                                Surface(
                                    onClick = { onTabClick(visual.tab.route) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(itemHeight),
                                    shape = pillShape,
                                    color = Color.Transparent,
                                    contentColor = visual.content,
                                    tonalElevation = 0.dp,
                                    interactionSource = tabInteraction,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(itemHeight)
                                            .padding(horizontal = CapsuleVerticalPillHorizontalPadding),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        CapsuleTabIcon(
                                            tab = visual.tab,
                                            label = visual.label,
                                            weight = visual.weight,
                                            pressed = tabPressed,
                                        )
                                        if (visual.reveal > 0f) {
                                            Spacer(
                                                modifier = Modifier.height(
                                                    CapsuleVerticalLabelGap * visual.reveal,
                                                ),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .width(visual.labelWidth)
                                                    .height(labelMetrics.height * visual.reveal),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = visual.label,
                                                    style = labelStyle,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Clip,
                                                    modifier = Modifier
                                                        .requiredWidth(visual.labelWidth)
                                                        .requiredHeight(labelMetrics.height)
                                                        .graphicsLayer {
                                                            val labelScale = 0.7f + 0.3f * visual.reveal
                                                            alpha = visual.reveal
                                                            scaleX = labelScale
                                                            scaleY = labelScale
                                                        },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = CapsulePadding,
                                vertical = CapsulePadding,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CapsuleItemSpacing),
                        ) {
                            tabVisuals.forEach { visual ->
                                if (horizontalLayout == CapsuleHorizontalLayout.ROW) {
                                    val tabInteraction = remember(visual.tab.route) {
                                        MutableInteractionSource()
                                    }
                                    val tabPressed by tabInteraction.collectIsPressedAsState()
                                    Surface(
                                        onClick = { onTabClick(visual.tab.route) },
                                        modifier = Modifier
                                            .height(CapsulePillHeight)
                                            .width(capsulePillWidth(visual.labelWidth, visual.reveal)),
                                        shape = pillShape,
                                        color = Color.Transparent,
                                        contentColor = visual.content,
                                        tonalElevation = 0.dp,
                                        interactionSource = tabInteraction,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .height(CapsulePillHeight)
                                                .padding(horizontal = CapsulePillHorizontalPadding),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Start,
                                        ) {
                                            CapsuleTabIcon(
                                                tab = visual.tab,
                                                label = visual.label,
                                                weight = visual.weight,
                                                pressed = tabPressed,
                                            )
                                            Spacer(
                                                modifier = Modifier.width(
                                                    CapsuleLabelGap * visual.reveal,
                                                ),
                                            )
                                            if (visual.reveal > 0f) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(visual.labelWidth * visual.reveal)
                                                        .heightIn(min = CapsuleIconSize),
                                                    contentAlignment = Alignment.CenterStart,
                                                ) {
                                                    Text(
                                                        text = visual.label,
                                                        style = labelStyle,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Clip,
                                                        modifier = Modifier
                                                            .requiredWidth(visual.labelWidth)
                                                            .graphicsLayer {
                                                                scaleX = visual.reveal
                                                                alpha = visual.reveal
                                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                                            },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val tabInteraction = remember(visual.tab.route) {
                                        MutableInteractionSource()
                                    }
                                    val tabPressed by tabInteraction.collectIsPressedAsState()
                                    Surface(
                                        onClick = { onTabClick(visual.tab.route) },
                                        modifier = Modifier
                                            .height(CapsulePillHeight)
                                            .width(stackedPillWidth(visual.smallLabelWidth)),
                                        shape = pillShape,
                                        color = Color.Transparent,
                                        contentColor = visual.content,
                                        tonalElevation = 0.dp,
                                        interactionSource = tabInteraction,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .height(CapsulePillHeight)
                                                .fillMaxWidth()
                                                .padding(horizontal = CapsuleVerticalPillHorizontalPadding),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            CapsuleTabIcon(
                                                tab = visual.tab,
                                                label = visual.label,
                                                weight = visual.weight,
                                                pressed = tabPressed,
                                            )
                                            if (visual.reveal > 0f) {
                                                Spacer(
                                                    modifier = Modifier.height(
                                                        CapsuleStackedLabelGap * visual.reveal,
                                                    ),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .width(visual.smallLabelWidth)
                                                        .height(stackedLabelHeight * visual.reveal),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = visual.label,
                                                        style = smallLabelStyle,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Clip,
                                                        modifier = Modifier
                                                            .requiredWidth(visual.smallLabelWidth)
                                                            .requiredHeight(labelMetrics.smallHeight)
                                                            .graphicsLayer {
                                                                val labelScale =
                                                                    (0.7f + 0.3f * visual.reveal) *
                                                                        stackedLabelFitScale
                                                                alpha = visual.reveal
                                                                scaleX = labelScale
                                                                scaleY = labelScale
                                                            },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CapsuleTabIcon(
    tab: MainTab,
    label: String,
    weight: Float,
    pressed: Boolean = false,
) {
    // El scale sigue el mismo peso continuo que la píldora; la posición viene del pager en el
    // mismo frame (animado para saltos adyacentes o snap para lejanos), así que no hay otra
    // animación que pueda desincronizarse. Al mantener pulsada la pestaña de Ajustes, la tuerca
    // gira y el icono recibe un énfasis sutil.
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 1.16f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "capsuleTabPressScale",
    )
    val gearRotation by animateFloatAsState(
        targetValue = if (pressed && tab.route == NavRoutes.SETTINGS) 90f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "capsuleTabGearRotation",
    )
    val scale = (1f + 0.12f * weight) * pressScale
    Icon(
        imageVector = tab.icon,
        contentDescription = label,
        modifier = Modifier
            .size(CapsuleIconSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = gearRotation
            },
    )
}
