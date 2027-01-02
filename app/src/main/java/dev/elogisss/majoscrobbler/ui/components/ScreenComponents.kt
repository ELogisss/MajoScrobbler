package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.ui.ScreenHeader
import dev.elogisss.majoscrobbler.ui.theme.LocalShapeIntensity

/** Ancho máximo del contenido de una columna en pantallas anchas. */
val MaxContentWidth = 840.dp

/** True mientras se mantiene pulsada la fila o tarjeta que contiene una insignia. */
val LocalBadgePressed = compositionLocalOf { false }

/** Gira 45° en sentido horario solo la figura Material de la insignia al mantener pulsado. */
@Composable
internal fun Modifier.badgeShapePressRotation(): Modifier {
    val pressed = LocalBadgePressed.current
    val rotation by animateFloatAsState(
        targetValue = if (pressed) 45f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "badgeShapePressRotation",
    )
    return graphicsLayer { rotationZ = rotation }
}

/** Lista ordenada y estable de formas Expressive para insignias (nunca círculos). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val ExpressiveBadgePolygons = listOf(
    MaterialShapes.Cookie4Sided,
    MaterialShapes.Cookie6Sided,
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Sunny,
    MaterialShapes.Flower,
    MaterialShapes.Pill,
    MaterialShapes.SoftBurst,
    MaterialShapes.Puffy,
    MaterialShapes.Gem,
)

/** Número de formas Expressive disponibles para insignias. */
const val BADGE_SHAPE_COUNT = 10

/** Índice normalizado dentro de la lista de formas de insignia. */
fun badgeShapeIndex(index: Int): Int {
    val size = BADGE_SHAPE_COUNT
    return ((index % size) + size) % size
}

/** Variante de forma para cada intensidad: SUBTLE más redonda, BOLD más angular. */
fun badgeShapeVariant(intensity: ShapeIntensity, index: Int): Int {
    val order = when (intensity) {
        ShapeIntensity.SUBTLE -> intArrayOf(0, 1, 6, 3, 4, 2, 8, 5, 7, 9)
        ShapeIntensity.BALANCED -> intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9)
        ShapeIntensity.BOLD -> intArrayOf(9, 7, 8, 5, 2, 3, 4, 0, 1, 6)
    }
    return order[badgeShapeIndex(index)]
}

/** Forma de insignia estable para un índice de fila o categoría; cambia con ShapeIntensity. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun badgeShapeFor(index: Int): Shape {
    val intensity = LocalShapeIntensity.current
    return ExpressiveBadgePolygons[badgeShapeVariant(intensity, index)].toShape()
}

/** Roles tonales rotativos para las insignias de icono. */
enum class BadgeTone { PRIMARY, SECONDARY, TERTIARY }

/** Fondo tonal que corresponde a cada rol de insignia. */
@Composable
fun BadgeTone.containerColor(): Color = when (this) {
    BadgeTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
    BadgeTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer
    BadgeTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer
}

/** Color de contenido que corresponde a cada rol de insignia. */
@Composable
fun BadgeTone.contentColor(): Color = when (this) {
    BadgeTone.PRIMARY -> MaterialTheme.colorScheme.onPrimaryContainer
    BadgeTone.SECONDARY -> MaterialTheme.colorScheme.onSecondaryContainer
    BadgeTone.TERTIARY -> MaterialTheme.colorScheme.onTertiaryContainer
}

fun badgeToneFor(index: Int): BadgeTone {
    val values = BadgeTone.entries
    val normalized = ((index % values.size) + values.size) % values.size
    return values[normalized]
}

/** Etiqueta de sección en color primario, alineada con el contenido de las tarjetas. */
@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    startPadding: Dp = 16.dp,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = startPadding),
    )
}

/** Tarjeta tonal que agrupa campos o contenido de una sección. */
@Composable
fun TonalCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Cabecera de pantalla con botón de volver en círculo tonal cuando corresponde. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false,
    refreshEnabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    titleStyle: TextStyle = MaterialTheme.typography.headlineMedium,
    titleMaxLines: Int = 2,
    titleContent: (@Composable () -> Unit)? = null,
) {
    ScreenHeader(
        title = title,
        modifier = modifier,
        onRefresh = onRefresh,
        refreshing = refreshing,
        refreshEnabled = refreshEnabled,
        actions = actions,
        titleStyle = titleStyle,
        titleMaxLines = titleMaxLines,
        titleContent = titleContent,
        leading = if (onBack != null) {
            {
                FilledTonalIconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back),
                    )
                }
            }
        } else {
            leading
        },
    )
}

/** Acción de búsqueda en cabeceras: IconButton de 48dp con formas Expressive. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchHeaderAction(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = stringResource(R.string.search_action),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Acción de cabecera con icono de 48dp, formas Expressive y descripción accesible. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HeaderIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = MaterialTheme.colorScheme.primary,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        ),
        modifier = Modifier.size(48.dp),
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = LocalContentColor.current,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Insignia de icono de 48dp con forma de MaterialShapes y tono de color por rol. */
@Composable
fun ShapedIconBadge(
    icon: ImageVector,
    shape: Shape,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val container = tone.containerColor()
    val content = tone.contentColor()
    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(color = container, shape = shape)
                .badgeShapePressRotation(),
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = content,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Insignia tonal de forma Expressive con contenido arbitrario (p. ej. un ranking). */
@Composable
fun ShapedBadge(
    shape: Shape,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val container = tone.containerColor()
    Box(
        modifier = modifier.size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(color = container, shape = shape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/** Una fila de un grupo tonal unido. */
data class ListGroupEntry(
    val icon: ImageVector?,
    val title: String,
    val summary: String? = null,
    val onClick: (() -> Unit)? = null,
    val trailing: (@Composable () -> Unit)? = null,
    val enabled: Boolean = true,
    val leading: (@Composable () -> Unit)? = null,
    val extra: (@Composable ColumnScope.() -> Unit)? = null,
    val badgeShape: Shape? = null,
    val tone: BadgeTone? = null,
    val containerColor: androidx.compose.ui.graphics.Color? = null,
    val contentColor: androidx.compose.ui.graphics.Color? = null,
    val modifier: Modifier = Modifier,
    val switchChecked: Boolean? = null,
    val onSwitchChange: ((Boolean) -> Unit)? = null,
    val titleMaxLines: Int = 2,
    val summaryMaxLines: Int = 2,
)

/** Filas unidas en un grupo tonal, con esquinas grandes solo en los extremos. */
@Composable
fun ListGroup(
    entries: List<ListGroupEntry>,
    modifier: Modifier = Modifier,
    firstTone: Int = 0,
) {
    Column(
        modifier = modifier.fillMaxWidth().expressiveContentSize(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        entries.forEachIndexed { index, entry ->
            val resolvedShape = entry.badgeShape ?: badgeShapeFor(firstTone + index)
            ListRow(
                icon = entry.icon,
                title = entry.title,
                summary = entry.summary,
                shape = listGroupShape(index = index, count = entries.size),
                badgeShape = resolvedShape,
                tone = entry.tone ?: badgeToneFor(firstTone + index),
                onClick = entry.onClick,
                trailing = entry.trailing,
                enabled = entry.enabled,
                leading = entry.leading,
                extra = entry.extra,
                containerColor = entry.containerColor,
                contentColor = entry.contentColor,
                modifier = entry.modifier,
                switchChecked = entry.switchChecked,
                onSwitchChange = entry.onSwitchChange,
                titleMaxLines = entry.titleMaxLines,
                summaryMaxLines = entry.summaryMaxLines,
            )
        }
    }
}

/** Calcula la forma de una fila dentro de un grupo: extremos grandes, centro pequeño. */
@Composable
fun listGroupShape(index: Int, count: Int): Shape {
    val outer = MaterialTheme.shapes.large
    val inner = MaterialTheme.shapes.extraSmall
    return when {
        count <= 1 -> outer
        index == 0 -> outer.copy(bottomStart = inner.bottomStart, bottomEnd = inner.bottomEnd)
        index == count - 1 -> outer.copy(topStart = inner.topStart, topEnd = inner.topEnd)
        else -> inner
    }
}

/** Forma de tarjeta de opciones: extremos muy redondeados y centros pequeños. */
@Composable
fun optionCardShape(index: Int, count: Int): Shape {
    val outer = MaterialTheme.shapes.extraLarge
    val inner = MaterialTheme.shapes.extraSmall
    return when {
        count <= 1 -> outer
        index == 0 -> outer.copy(bottomStart = inner.bottomStart, bottomEnd = inner.bottomEnd)
        index == count - 1 -> outer.copy(topStart = inner.topStart, topEnd = inner.topEnd)
        else -> inner
    }
}

/** Grupo de tarjetas de opciones con separación mínima, al estilo de Ajustes de Koda. */
@Composable
fun OptionCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

/**
 * Tarjeta tonal de una opción con insignia MaterialShapes, título y resumen.
 * `content` añade controles debajo; `trailing` coloca un switch o icono a la derecha.
 */
@Composable
fun OptionCard(
    icon: ImageVector,
    title: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    summary: String? = null,
    badgeShape: Shape = badgeShapeFor(0),
    tone: BadgeTone = BadgeTone.PRIMARY,
    trailing: (@Composable () -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
    onClick: (() -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val effectiveInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val interactionPressed = if (onClick != null || interactionSource != null) {
        effectiveInteraction.collectIsPressedAsState().value
    } else {
        false
    }
    val cardPressed = remember { mutableStateOf(false) }
    val pressed = interactionPressed || cardPressed.value
    val body: @Composable () -> Unit = {
        CompositionLocalProvider(LocalBadgePressed provides pressed) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ShapedIconBadge(icon = icon, shape = badgeShape, tone = tone)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    if (!summary.isNullOrBlank()) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                trailing?.invoke()
            }
            content?.invoke(this)
        }
        }
    }
    val surfaceModifier = Modifier
        .clip(shape)
        .then(modifier)
        .fillMaxWidth()
        .expressiveContentSize()
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val isDown = event.changes.any { it.pressed }
                    if (cardPressed.value != isDown) cardPressed.value = isDown
                }
            }
        }
        .then(
            if (onClick != null) {
                Modifier.expressivePressScale(effectiveInteraction)
            } else {
                Modifier
            },
        )
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = surfaceModifier,
            shape = shape,
            color = scheme.surfaceContainer,
            interactionSource = effectiveInteraction,
        ) {
            body()
        }
    } else {
        Surface(
            modifier = surfaceModifier,
            shape = shape,
            color = scheme.surfaceContainer,
        ) {
            body()
        }
    }
}

/** Escala de pulsación con el spring espacial del motionScheme activo. */
@Composable
internal fun Modifier.expressivePressScale(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "expressivePressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Fila tonal de al menos 72dp. El icono se muestra en una forma Expressive distinta por fila;
 * `shape` y `badgeShape` permiten reutilizarla fuera de [ListGroup].
 */
@Composable
fun ListRow(
    icon: ImageVector?,
    title: String,
    summary: String?,
    shape: Shape,
    badgeShape: Shape,
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    tone: BadgeTone = BadgeTone.PRIMARY,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null,
    containerColor: androidx.compose.ui.graphics.Color? = null,
    contentColor: androidx.compose.ui.graphics.Color? = null,
    switchChecked: Boolean? = null,
    onSwitchChange: ((Boolean) -> Unit)? = null,
    titleMaxLines: Int = 2,
    summaryMaxLines: Int = 2,
) {
    val scheme = MaterialTheme.colorScheme
    val resolvedContainer = containerColor ?: scheme.surfaceContainer
    val resolvedContent = contentColor ?: scheme.onSurface
    val resolvedSummary = contentColor?.copy(alpha = 0.82f) ?: scheme.onSurfaceVariant
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val indication = LocalIndication.current
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 72.dp)
        .expressiveContentSize()
    val body: @Composable () -> Unit = {
        CompositionLocalProvider(LocalBadgePressed provides pressed) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (leading != null) {
                leading()
            } else if (icon != null) {
                ShapedIconBadge(
                    icon = icon,
                    shape = badgeShape,
                    tone = tone,
                    modifier = Modifier.size(48.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (enabled) resolvedContent else scheme.onSurfaceVariant,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!summary.isNullOrBlank()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = resolvedSummary,
                        maxLines = summaryMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                extra?.invoke(this)
            }
            if (trailing != null) {
                trailing()
            } else if (switchChecked != null) {
                Switch(
                    checked = switchChecked,
                    onCheckedChange = null,
                )
            }
        }
        }
    }
    if (onClick != null) {
        if (onLongClick != null) {
            Surface(
                modifier = Modifier
                    .clip(shape)
                    .then(rowModifier)
                    .expressivePressScale(interactionSource)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = indication,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    ),
                shape = shape,
                color = resolvedContainer,
                contentColor = resolvedContent,
            ) {
                body()
            }
        } else {
            Surface(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .clip(shape)
                    .then(rowModifier)
                    .expressivePressScale(interactionSource),
                shape = shape,
                color = resolvedContainer,
                contentColor = resolvedContent,
                interactionSource = interactionSource,
            ) {
                body()
            }
        }
    } else if (switchChecked != null && onSwitchChange != null) {
        Surface(
            modifier = Modifier
                .clip(shape)
                .then(rowModifier)
                .expressivePressScale(interactionSource)
                .toggleable(
                    value = switchChecked,
                    enabled = enabled,
                    role = Role.Switch,
                    interactionSource = interactionSource,
                    indication = indication,
                    onValueChange = onSwitchChange,
                ),
            shape = shape,
            color = resolvedContainer,
            contentColor = resolvedContent,
        ) {
            body()
        }
    } else {
        Surface(
            modifier = Modifier.clip(shape).then(rowModifier),
            shape = shape,
            color = resolvedContainer,
            contentColor = resolvedContent,
        ) {
            body()
        }
    }
}

/**
 * Contenedor que limita el contenido a [MaxContentWidth] y lo centra horizontalmente.
 * Las pantallas lo usarán en el bloque WIDE; en móvil no cambia nada.
 */
@Composable
fun CenteredMaxWidth(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
            content()
        }
    }
}

/** Modificador de ancho máximo sin centrar, para usar dentro de contenedores ya centrados. */
fun Modifier.maxContentWidth(): Modifier = widthIn(max = MaxContentWidth).fillMaxWidth()

/** Utilidad de tamaño para objetivos táctiles de fila. */
val MinTouchTarget: Dp = 48.dp
