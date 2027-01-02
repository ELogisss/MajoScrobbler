package dev.elogisss.majoscrobbler.ui.settings

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.scrobble.ScrobbleThresholds
import dev.elogisss.majoscrobbler.ui.components.ListGroup
import dev.elogisss.majoscrobbler.ui.components.ListGroupEntry
import dev.elogisss.majoscrobbler.ui.components.OptionToggleGroup
import dev.elogisss.majoscrobbler.ui.components.SectionLabel
import dev.elogisss.majoscrobbler.ui.components.ShapedIconBadge
import dev.elogisss.majoscrobbler.ui.components.TonalCard
import dev.elogisss.majoscrobbler.ui.components.badgeShapeFor
import dev.elogisss.majoscrobbler.ui.components.badgeToneFor
import dev.elogisss.majoscrobbler.ui.components.expressiveContentSize
import kotlin.math.abs
import kotlin.math.roundToInt

private val FractionPresets = listOf(0.25, 0.5, 0.75, 0.9)
private val DurationPresets = listOf(15, 30, 45, 60)

/** Duraciones de ejemplo (segundos) para la vista previa; la última activa el tope. */
private val ExampleDurations = listOf(20, 120, 210, 600)

/** A partir de este ancho las dos reglas se colocan lado a lado. */
private val TwoColumnMinWidth = 600.dp

/** Submenú «Umbrales de scrobble»: vista previa en vivo, reglas y filtro remoto. */
@Composable
internal fun ScrobblingSettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    SectionLabel(stringResource(R.string.settings_scrobble_preview_section))
    ScrobblePreviewCard(
        fraction = state.scrobbleFraction,
        minDurationSeconds = state.minTrackDurationSeconds,
    )

    SectionLabel(stringResource(R.string.settings_scrobble_section))
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val fraction: @Composable (Modifier) -> Unit = { modifier ->
            val selected = FractionPresets.indices.minBy {
                abs(FractionPresets[it] - state.scrobbleFraction)
            }
            RuleCard(
                icon = Icons.Filled.PieChart,
                badgeIndex = 4,
                title = stringResource(R.string.settings_scrobble_fraction_label),
                labels = FractionPresets.map {
                    stringResource(R.string.settings_percent, (it * 100).roundToInt())
                },
                selectedIndex = selected,
                onSelect = { viewModel.setScrobbleFraction(FractionPresets[it]) },
                modifier = modifier,
            )
        }
        val duration: @Composable (Modifier) -> Unit = { modifier ->
            val selected = DurationPresets.indices.minBy {
                abs(DurationPresets[it] - state.minTrackDurationSeconds)
            }
            RuleCard(
                icon = Icons.Filled.Timer,
                badgeIndex = 8,
                title = stringResource(R.string.settings_scrobble_duration_label),
                labels = DurationPresets.map {
                    stringResource(R.string.settings_seconds_short, it)
                },
                selectedIndex = selected,
                onSelect = { viewModel.setMinTrackDurationSeconds(DurationPresets[it]) },
                modifier = modifier,
            )
        }
        if (maxWidth >= TwoColumnMinWidth) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                fraction(Modifier.weight(1f))
                duration(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                fraction(Modifier)
                duration(Modifier)
            }
        }
    }

    SectionLabel(stringResource(R.string.settings_scrobble_filters_section))
    ListGroup(
        entries = listOf(
            ListGroupEntry(
                icon = Icons.Filled.PlayArrow,
                title = stringResource(R.string.settings_ignore_remote_title),
                summary = stringResource(R.string.settings_ignore_remote_summary),
                summaryMaxLines = Int.MAX_VALUE,
                titleMaxLines = Int.MAX_VALUE,
                badgeShape = badgeShapeFor(1),
                tone = badgeToneFor(1),
                switchChecked = state.ignoreRemotePlayback,
                onSwitchChange = viewModel::setIgnoreRemotePlayback,
            ),
        ),
    )
}

/** Tarjeta protagonista: cuánto hay que escuchar de una pista de ejemplo. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ScrobblePreviewCard(fraction: Double, minDurationSeconds: Int) {
    var exampleIndex by rememberSaveable { mutableIntStateOf(2) }
    val seconds = ExampleDurations[exampleIndex]
    val thresholds = ScrobbleThresholds(
        minimumTrackDurationMs = minDurationSeconds * 1000L,
        fraction = fraction,
    )
    val durationMs = seconds * 1000L
    val counts = thresholds.hasMinimumDuration(durationMs)
    val requiredMs = thresholds.requiredPlayTimeMs(durationMs)
    val capped = counts && requiredMs < (durationMs * fraction).roundToInt()
    val progress by animateFloatAsState(
        targetValue = if (counts) requiredMs.toFloat() / durationMs else 0f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "scrobbleThreshold",
    )
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Surface(
        modifier = Modifier.fillMaxWidth().expressiveContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedContent(
                targetState = if (counts) formatSeconds(requiredMs / 1000) else "—",
                transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                label = "scrobbleRequiredTime",
            ) { time ->
                Text(text = time, style = MaterialTheme.typography.displayLarge)
            }
            Column {
                if (counts) {
                    Text(
                        text = stringResource(R.string.settings_scrobble_preview_caption),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    text = stringResource(
                        R.string.settings_scrobble_preview_example,
                        formatSeconds(seconds.toLong()),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            LinearWavyProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            if (!counts) {
                Text(
                    text = stringResource(
                        R.string.settings_scrobble_preview_ignored,
                        minDurationSeconds,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (capped) {
                Text(
                    text = stringResource(
                        R.string.settings_scrobble_preview_capped,
                        formatSeconds(thresholds.maxPlayTimeMs / 1000),
                        (fraction * 100).roundToInt(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = stringResource(R.string.settings_scrobble_preview_pick),
                style = MaterialTheme.typography.labelLarge,
            )
            OptionToggleGroup(
                labels = ExampleDurations.map { formatSeconds(it.toLong()) },
                selectedIndex = exampleIndex,
                onSelect = { exampleIndex = it },
            )
        }
    }
}

/** Una regla: insignia Expressive, título y opciones conectadas. */
@Composable
private fun RuleCard(
    icon: ImageVector,
    badgeIndex: Int,
    title: String,
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    TonalCard(modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapedIconBadge(
                icon = icon,
                shape = badgeShapeFor(badgeIndex),
                tone = badgeToneFor(badgeIndex),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        OptionToggleGroup(labels = labels, selectedIndex = selectedIndex, onSelect = onSelect)
    }
}

private fun formatSeconds(seconds: Long): String = DateUtils.formatElapsedTime(seconds)
