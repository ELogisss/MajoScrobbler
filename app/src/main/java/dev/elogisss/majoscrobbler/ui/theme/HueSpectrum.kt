package dev.elogisss.majoscrobbler.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Paradas del espectro de matiz para la barra de color del tema personalizado. */
internal fun hueSpectrumStops(): List<Color> = listOf(
    Color.hsl(0f, 0.9f, 0.55f),
    Color.hsl(60f, 0.9f, 0.55f),
    Color.hsl(120f, 0.9f, 0.55f),
    Color.hsl(180f, 0.9f, 0.55f),
    Color.hsl(240f, 0.9f, 0.55f),
    Color.hsl(300f, 0.9f, 0.55f),
    Color.hsl(360f, 0.9f, 0.55f),
)

/** Versión en grises del espectro para cuando la HueBar está desactivada. */
internal fun hueSpectrumGrayStops(): List<Color> = hueSpectrumStops().map { color ->
    val gray = color.luminance().coerceIn(0f, 1f)
    Color(gray, gray, gray, 1f)
}
