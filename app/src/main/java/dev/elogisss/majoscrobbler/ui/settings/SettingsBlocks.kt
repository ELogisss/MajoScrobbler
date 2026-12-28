package dev.elogisss.majoscrobbler.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize

enum class SettingsInfoTone { NEUTRAL, WARNING }

/** Nota informativa o aviso en tarjeta tonal separada, al estilo de Ajustes de Android 17. */
@Composable
fun SettingsInfoCard(
    text: String,
    modifier: Modifier = Modifier,
    tone: SettingsInfoTone = SettingsInfoTone.NEUTRAL,
) {
    val scheme = MaterialTheme.colorScheme
    val container = when (tone) {
        SettingsInfoTone.NEUTRAL -> scheme.surfaceContainer
        SettingsInfoTone.WARNING -> scheme.tertiaryContainer
    }
    val content = when (tone) {
        SettingsInfoTone.NEUTRAL -> scheme.onSurface
        SettingsInfoTone.WARNING -> scheme.onTertiaryContainer
    }
    Surface(
        modifier = modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = null,
                tint = if (tone == SettingsInfoTone.NEUTRAL) scheme.primary else content,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = content,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
