package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomColorStyle
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.DEFAULT_CUSTOM_COLOR_ARGB
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.appearance.barFractionFromSeed
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CustomThemeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pickerOpensFromColorTabAndBackClosesIt() {
        var seed by mutableIntStateOf(DEFAULT_CUSTOM_COLOR_ARGB)
        var pickerOpen by mutableStateOf(false)
        composeRule.setContent {
            MajoScrobblerTheme {
                CustomThemeScreen(
                    options = AppearanceOptions(
                        colorMode = ColorMode.CUSTOM,
                        customColorArgb = seed,
                        customPaletteStyle = CustomPaletteStyle.TONAL_SPOT,
                        customContrast = CustomContrast.MEDIUM,
                        customStyle = CustomColorStyle.BOLD,
                        customUseSystemColors = false,
                        themeMode = ThemeMode.LIGHT,
                    ),
                    isDark = false,
                    animationsEnabled = false,
                    isExpressiveMotion = false,
                    colorPickerOpen = pickerOpen,
                    onColorPickerOpenChange = { pickerOpen = it },
                    onBack = {},
                    onPaletteStyleChange = {},
                    onContrastChange = {},
                    onColorStyleChange = {},
                    onThemeModeChange = {},
                    onSeedChange = { seed = it },
                    onUseSystemColorsChange = {},
                    onRandomSeed = {},
                    bottomInset = 0.dp,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Paleta").assertIsDisplayed()
        composeRule.onAllNodesWithText("Canción de ejemplo").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Color").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Color base").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(pickerOpen)
        composeRule.onNodeWithText("Selector de color").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithText("Canción de ejemplo").fetchSemanticsNodes().isEmpty(),
        )
        composeRule.onNodeWithContentDescription("Matiz del color base")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        composeRule.waitForIdle()
        assertNotEquals(DEFAULT_CUSTOM_COLOR_ARGB, seed)
        assertEquals(0.5f, barFractionFromSeed(seed), 0.05f)
        composeRule.onNodeWithContentDescription("Volver").performClick()
        composeRule.waitForIdle()
        assertFalse(pickerOpen)
        assertNotEquals(0, seed)
    }
}
