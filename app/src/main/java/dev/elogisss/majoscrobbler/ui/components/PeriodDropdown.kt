package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
) {
    if (options.isEmpty()) return
    val current = options.firstOrNull { it.value == selected } ?: options.first()
    var expanded by remember { mutableStateOf(false) }
    val selectedDescription = stringResource(R.string.period_selected)
    val containerHeight = ButtonDefaults.MinHeight

    Box(modifier = modifier.fillMaxWidth()) {
        FilledTonalButton(
            onClick = { expanded = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(containerHeight),
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(containerHeight),
        ) {
            Icon(
                imageVector = current.icon,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(containerHeight)),
            )
            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(containerHeight)))
            Text(
                text = current.label,
                style = ButtonDefaults.textStyleFor(containerHeight),
                textAlign = TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.iconSizeFor(containerHeight)),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                val isSelected = option.value == current.value
                DropdownMenuItem(
                    text = { Text(option.label) },
                    leadingIcon = {
                        Icon(imageVector = option.icon, contentDescription = null)
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = selectedDescription,
                            )
                        }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(option.value)
                    },
                )
            }
        }
    }
}
