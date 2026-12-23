package dev.elogisss.majoscrobbler.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R

/**
 * Logo de MajoScrobbler (cookie con barras recortadas) teñido con el tema, de modo que sigue el
 * color dinámico. No pintar el logo con HEX: ver `branding/README.md`.
 */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Icon(
        painter = painterResource(R.drawable.ic_logo_symbol),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = tint,
    )
}
