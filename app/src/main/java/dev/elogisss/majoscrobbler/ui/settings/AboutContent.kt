package dev.elogisss.majoscrobbler.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.ui.BrandMark
import dev.elogisss.majoscrobbler.ui.components.BadgeTone
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.containerColor
import dev.elogisss.majoscrobbler.ui.components.contentColor
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled

private const val REPOSITORY_URL = "https://github.com/ELogisss/MajoScrobbler"
private const val AUTHOR_URL = "https://github.com/ELogisss"

// Host directo: Coil no sigue redirecciones y las imágenes externas van sin cabeceras ni cookies.
private const val AUTHOR_PHOTO_URL = "https://avatars.githubusercontent.com/ELogisss"

/** Velocidad de un LP: 33⅓ vueltas por minuto. */
private const val LP_DEGREES_PER_SECOND = 200f

private data class Ingredient(val icon: ImageVector, val name: String, val license: String)

private val Ingredients = listOf(
    Ingredient(Icons.Filled.Widgets, "Compose y AndroidX", "Apache-2.0"),
    Ingredient(Icons.Filled.Palette, "Material Components y Color Utilities", "Apache-2.0"),
    Ingredient(Icons.Filled.Terminal, "Kotlin, coroutines y serialization", "Apache-2.0"),
    Ingredient(Icons.Filled.Wifi, "OkHttp", "Apache-2.0"),
    Ingredient(Icons.Filled.Image, "Coil", "Apache-2.0"),
    Ingredient(Icons.Filled.DataObject, "SnakeYAML", "Apache-2.0"),
    Ingredient(Icons.Filled.Dns, "Cliente Maloja", "GPL-3.0"),
    Ingredient(Icons.Filled.Description, "MajoScrobbler", "GPL-3.0-or-later"),
)

/** «Acerca de» como la funda de un disco: vinilo, créditos, caras A y B y contraportada. */
@Composable
internal fun AboutSettingsContent(versionName: String) {
    val uriHandler = LocalUriHandler.current
    val openUrl: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RecordSleeve(versionName)
        ManifestoTiles()
        SectionLabel(stringResource(R.string.settings_about_credits_section))
        AuthorCard(onOpenProfile = { openUrl(AUTHOR_URL) })
        SectionLabel(stringResource(R.string.settings_about_side_a))
        ListGroup(
            entries = listOf(
                track("A1", Icons.Filled.Code, R.string.settings_about_github_title, R.string.settings_about_github_summary) {
                    openUrl(REPOSITORY_URL)
                },
                track("A2", Icons.Filled.Star, R.string.settings_about_star_title, R.string.settings_about_star_summary) {
                    openUrl(REPOSITORY_URL)
                },
                track("A3", Icons.Filled.BugReport, R.string.settings_about_support_title, R.string.settings_about_support_summary) {
                    openUrl("$REPOSITORY_URL/issues")
                },
                track("A4", Icons.Filled.NewReleases, R.string.settings_about_releases_title, R.string.settings_about_releases_summary) {
                    openUrl("$REPOSITORY_URL/releases")
                },
            ),
        )
        SectionLabel(stringResource(R.string.settings_about_side_b))
        IngredientGrid()
        BackCover(versionName)
    }
}

@Composable
private fun track(
    code: String,
    icon: ImageVector,
    titleRes: Int,
    summaryRes: Int,
    onClick: () -> Unit,
) = ListGroupEntry(
    icon = icon,
    title = stringResource(titleRes),
    summary = stringResource(summaryRes),
    onClick = onClick,
    trailing = {
        Text(
            text = code,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.primary,
        )
    },
)

/** Funda con el vinilo: gira a 33⅓, se pausa con el botón y se puede hacer scratch de lado. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecordSleeve(versionName: String) {
    val animationsEnabled = rememberSystemAnimationsEnabled()
    var playing by rememberSaveable { mutableStateOf(true) }
    var scratching by remember { mutableStateOf(false) }
    var angle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playing, scratching, animationsEnabled) {
        if (!playing || scratching || !animationsEnabled) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            angle = (angle + (now - last) / 1_000_000_000f * LP_DEGREES_PER_SECOND) % 360f
            last = now
        }
    }

    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center,
            ) {
                Vinyl(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { scratching = true },
                                onDragEnd = { scratching = false },
                                onDragCancel = { scratching = false },
                            ) { change, dragAmount ->
                                change.consume()
                                angle = (angle + dragAmount / size.width * 360f) % 360f
                            }
                        }
                        .graphicsLayer { rotationZ = angle },
                )
                FilledIconButton(
                    onClick = { playing = !playing },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(64.dp),
                ) {
                    Icon(
                        imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (playing) R.string.settings_about_pause else R.string.settings_about_play,
                        ),
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.settings_about_tagline),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Surface(shape = MaterialTheme.shapes.large, color = scheme.primary, contentColor = scheme.onPrimary) {
                Text(
                    text = stringResource(R.string.settings_about_version, versionName),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Vinyl(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val disc = scheme.inverseSurface
    val groove = scheme.inverseOnSurface.copy(alpha = 0.16f)
    val shine = scheme.inverseOnSurface.copy(alpha = 0.10f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            drawCircle(disc, radius)
            for (step in 0..9) {
                drawCircle(groove, radius * (0.48f + step * 0.05f), style = Stroke(1.dp.toPx()))
            }
            // Dos reflejos opuestos: hacen visible el giro.
            listOf(200f, 20f).forEach { start ->
                drawArc(
                    color = shine,
                    startAngle = start,
                    sweepAngle = 40f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius * 0.7f, center.y - radius * 0.7f),
                    size = Size(radius * 1.4f, radius * 1.4f),
                    style = Stroke(radius * 0.44f),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize(0.42f)
                .background(scheme.tertiaryContainer, MaterialShapes.Cookie9Sided.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            BrandMark(size = 64.dp, tint = scheme.onTertiaryContainer)
        }
    }
}

/** Tres declaraciones cortas, cada una con su tono. */
@Composable
private fun ManifestoTiles() {
    val tiles = listOf(
        "0 €" to R.string.settings_about_no_paywalls,
        "100 %" to R.string.settings_about_foss,
        "M3" to R.string.settings_about_expressive,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tiles.forEachIndexed { index, (figure, labelRes) ->
            val tone = badgeToneFor(index)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = if (index == 1) MaterialTheme.shapes.extraLarge else MaterialTheme.shapes.medium,
                color = tone.containerColor(),
                contentColor = tone.contentColor(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(figure, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AuthorCard(onOpenProfile: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SubcomposeAsyncImage(
                model = AUTHOR_PHOTO_URL,
                contentDescription = stringResource(R.string.settings_about_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(128.dp)
                    .clip(MaterialShapes.Cookie4Sided.toShape())
                    .background(scheme.surfaceContainerHighest),
                loading = { AuthorPlaceholder() },
                error = { AuthorPlaceholder() },
                success = { SubcomposeAsyncImageContent() },
            )
            Text("ELogisss", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            Text(
                text = stringResource(R.string.settings_about_author_summary),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Button(onClick = onOpenProfile, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.settings_about_profile))
            }
        }
    }
}

@Composable
private fun AuthorPlaceholder() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(56.dp))
    }
}

@Composable
private fun IngredientGrid() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Ingredients.chunked(2).forEachIndexed { row, pair ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEachIndexed { column, item ->
                    val index = row * 2 + column
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ShapedIconBadge(
                                icon = item.icon,
                                shape = badgeShapeFor(index),
                                tone = badgeToneFor(index),
                            )
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = item.license,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Contraportada: código de barras dibujado a partir de la versión. */
@Composable
private fun BackCover(versionName: String) {
    val bar = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(
            Modifier
                .size(width = 168.dp, height = 48.dp),
        ) {
            val widths = "MAJO$versionName".flatMap { char -> listOf(1 + char.code % 3, 1 + char.code / 3 % 2) }
            val unit = size.width / widths.sum()
            var x = 0f
            widths.forEachIndexed { index, width ->
                if (index % 2 == 0) drawRect(bar, Offset(x, 0f), Size(width * unit, size.height))
                x += width * unit
            }
        }
        Text(
            text = stringResource(R.string.settings_about_privacy),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
