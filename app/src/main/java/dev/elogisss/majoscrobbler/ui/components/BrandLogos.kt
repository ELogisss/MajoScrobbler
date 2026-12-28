package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.metadata.MetadataProvider

/** Logos de marcas y servicios externos usados para identificarlos en la interfaz. */
enum class BrandLogo {
    MALOJA,
    SPOTIFY,
    LASTFM,
    MUSICBRAINZ,
    DEEZER,
}

fun MetadataProvider.brandLogo(): BrandLogo = when (this) {
    MetadataProvider.MUSICBRAINZ -> BrandLogo.MUSICBRAINZ
    MetadataProvider.LASTFM -> BrandLogo.LASTFM
    MetadataProvider.SPOTIFY -> BrandLogo.SPOTIFY
    MetadataProvider.DEEZER -> BrandLogo.DEEZER
}

@Composable
fun BrandLogoImage(
    logo: BrandLogo,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val resId = when (logo) {
        BrandLogo.MALOJA -> R.drawable.ic_brand_maloja
        BrandLogo.SPOTIFY -> R.drawable.ic_brand_spotify
        BrandLogo.LASTFM -> R.drawable.ic_brand_lastfm
        BrandLogo.MUSICBRAINZ -> R.drawable.ic_brand_musicbrainz
        BrandLogo.DEEZER -> R.drawable.ic_brand_deezer
    }
    Image(
        painter = painterResource(resId),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

/**
 * Insignia Expressive con el logo de una marca o servicio. Mantiene la forma y el tono de
 * `ShapedIconBadge` para que los logos encajen con el resto de la interfaz.
 */
@Composable
fun BrandLogoBadge(
    logo: BrandLogo,
    shape: Shape,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
    logoSize: Dp = 26.dp,
    contentDescription: String? = null,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .background(color = tone.containerColor(), shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        BrandLogoImage(
            logo = logo,
            modifier = Modifier.size(logoSize),
            contentDescription = contentDescription,
        )
    }
}

/** Etiqueta de sección con el logo de la fuente que identifica. */
@Composable
fun BrandSectionLabel(
    logo: BrandLogo,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BrandLogoImage(
            logo = logo,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
