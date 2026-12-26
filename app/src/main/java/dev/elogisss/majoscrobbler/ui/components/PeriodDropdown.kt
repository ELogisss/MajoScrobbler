package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CheckableDropdownMenuItem
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.elogisss.majoscrobbler.R

/** Una opción de periodo con su etiqueta e icono. */
data class PeriodOption<T>(
    val value: T,
    val label: String,
    val icon: ImageVector,
)

/**
 * Selector de periodo único: botón tonal con el icono del periodo actual, su texto y una flecha;
 * al pulsarlo abre un desplegable con icono, texto y marca en la opción elegida.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> PeriodDropdown(
    options: List<PeriodOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    contentDescription: String? = null,
) {
    if (options.isEmpty()) return
    val current = options.firstOrNull { it.value == selected } ?: options.first()
    var expanded by remember { mutableStateOf(false) }
    val selectedDescription = stringResource(R.string.period_selected)
    val containerHeight = ButtonDefaults.MinHeight
    val compactHeight = ButtonDefaults.ExtraSmallContainerHeight
    val buttonTextStyle = if (compact) {
        MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp)
    } else {
        ButtonDefaults.textStyleFor(containerHeight)
    }
    val buttonContentPadding = if (compact) {
        val compactPadding = ButtonDefaults.contentPaddingFor(compactHeight)
        androidx.compose.foundation.layout.PaddingValues(
            start = 2.dp,
            top = compactPadding.calculateTopPadding(),
            end = 2.dp,
            bottom = compactPadding.calculateBottomPadding(),
        )
    } else {
        ButtonDefaults.contentPaddingFor(containerHeight)
    }
    val trailingIconSize = if (compact) {
        16.dp
    } else {
        ButtonDefaults.iconSizeFor(containerHeight)
    }
    val boxModifier = if (compact) modifier else modifier.fillMaxWidth()
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "periodArrowRotation",
    )

    Box(modifier = boxModifier) {
        FilledTonalButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) ButtonDefaults.MinHeight else containerHeight)
                .then(
                    if (contentDescription != null) {
                        Modifier.semantics { this.contentDescription = contentDescription }
                    } else {
                        Modifier
                    },
                ),
            shapes = ButtonDefaults.shapes(),
            contentPadding = buttonContentPadding,
        ) {
            if (!compact) {
                Icon(
                    imageVector = current.icon,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.iconSizeFor(containerHeight)),
                )
                Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(containerHeight)))
            }
            Text(
                text = current.label,
                style = buttonTextStyle,
                textAlign = TextAlign.Start,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier
                    .size(trailingIconSize)
                    .rotate(arrowRotation),
            )
        }
        DropdownMenuPopup(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                options.forEachIndexed { index, option ->
                    val isSelected = option.value == current.value
                    CheckableDropdownMenuItem(
                        checked = isSelected,
                        onCheckedChange = {
                            expanded = false
                            onSelect(option.value)
                        },
                        text = { Text(option.label) },
                        shapes = MenuDefaults.itemShape(
                            index = index,
                            count = options.size,
                        ),
                        leadingIcon = {
                            Icon(imageVector = option.icon, contentDescription = null)
                        },
                        trailingContent = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = selectedDescription,
                                )
                            }
                        } else {
                            null
                        },
                        colors = MenuDefaults.selectableItemColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedTrailingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    )
                }
            }
        }
    }
}
