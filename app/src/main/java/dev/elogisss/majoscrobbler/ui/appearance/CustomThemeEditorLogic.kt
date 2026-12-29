package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import dev.elogisss.majoscrobbler.appearance.CustomSchemeSource
import dev.elogisss.majoscrobbler.appearance.resolveCustomSchemeSource

internal fun Modifier.disabledControl(enabled: Boolean): Modifier =
    if (enabled) {
        this
    } else {
        this.alpha(0.5f).semantics { disabled() }
    }

internal fun isPresetActive(seedArgb: Int, presetArgb: Int): Boolean =
    (seedArgb and 0xFFFFFF) == (presetArgb and 0xFFFFFF)

internal fun isCustomSeedSelected(seedArgb: Int, choiceArgb: Int): Boolean =
    (seedArgb and 0xFFFFFF) == (choiceArgb and 0xFFFFFF)

internal fun customThemeControlsEnabled(useSystemColors: Boolean, sdkInt: Int): Boolean =
    resolveCustomSchemeSource(useSystemColors, sdkInt) != CustomSchemeSource.DYNAMIC_SYSTEM

internal fun customThemePreviewSource(useSystemColors: Boolean, sdkInt: Int): CustomSchemeSource =
    resolveCustomSchemeSource(useSystemColors, sdkInt)
