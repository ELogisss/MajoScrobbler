package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomPalettes
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
import org.junit.Assert.assertEquals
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
class ColorThemeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun customSwatchExpandsHueBarAndShowsStyleControls() {
        val firstPalette = CustomPalettes.first()
        var options by mutableStateOf(
            AppearanceOptions(
                colorMode = ColorMode.CUSTOM,
                customColorArgb = firstPalette.seedArgb,
            ),
        )
        var backPressed = false
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    ColorThemeScreen(
                        options = options,
                        isDark = false,
                        bottomInset = 0.dp,
                        onBack = { backPressed = true },
                        onThemeModeChange = { options = options.copy(themeMode = it) },
                        onColorModeChange = { options = options.copy(colorMode = it) },
                        onPaletteSelected = { palette ->
                            options = options.copy(
                                colorMode = ColorMode.CUSTOM,
                                customColorArgb = palette.seedArgb,
                                customPaletteStyle = palette.paletteStyle
                                    ?: options.customPaletteStyle,
                            )
                        },
                        onPaletteStyleChange = {
                            options = options.copy(customPaletteStyle = it)
                        },
                        onContrastChange = { options = options.copy(customContrast = it) },
                        onCustomColorChange = { options = options.copy(customColorArgb = it) },
                        onRandomPalette = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Color y tema").assertIsDisplayed()
        composeRule.onNodeWithText("Canción de ejemplo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Del sistema").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("MajoScrobbler").assertIsDisplayed()

        val grid = composeRule.onNode(hasScrollAction())
        grid.performScrollToNode(hasContentDescription("Personalizado"))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Personalizado").performClick()
        composeRule.waitForIdle()
        grid.performScrollToNode(hasContentDescription("Matiz del color base"))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Matiz del color base").assertIsDisplayed()
        grid.performScrollToNode(hasText("Estilo de paleta"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Estilo de paleta").assertIsDisplayed()
        composeRule.onNodeWithText("Contraste").assertIsDisplayed()

        grid.performScrollToNode(hasContentDescription("MajoScrobbler"))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("MajoScrobbler").performClick()
        composeRule.waitForIdle()
        grid.performScrollToNode(hasContentDescription("Personalizado"))
        composeRule.waitForIdle()
        assertEquals(ColorMode.OWN, options.colorMode)
        composeRule.onNodeWithText("Estilo de paleta").assertDoesNotExist()
    }

    @Test
    fun previewFitsInQuarterOfA360dpScreen() {
        val options = AppearanceOptions(themeMode = ThemeMode.LIGHT)
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    ColorThemeScreen(
                        options = options,
                        isDark = false,
                        bottomInset = 0.dp,
                        onBack = {},
                        onThemeModeChange = {},
                        onColorModeChange = {},
                        onPaletteSelected = {},
                        onPaletteStyleChange = {},
                        onContrastChange = {},
                        onCustomColorChange = {},
                        onRandomPalette = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val height = composeRule.onNodeWithTag("colorThemePreview")
            .fetchSemanticsNode()
            .boundsInRoot
            .height
        val density = composeRule.density.density
        assertTrue("Altura vista previa: ${height / density}dp", height <= 160.dp.value * density)
    }

    @Test
    fun previewFitsWhenSystemTextIsAt150Percent() {
        val options = AppearanceOptions(themeMode = ThemeMode.LIGHT)
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
            ) {
                MajoScrobblerTheme(options) {
                    Box(Modifier.size(360.dp, 640.dp)) {
                        ColorThemeScreen(
                            options = options,
                            isDark = false,
                            bottomInset = 0.dp,
                            onBack = {},
                            onThemeModeChange = {},
                            onColorModeChange = {},
                            onPaletteSelected = {},
                            onPaletteStyleChange = {},
                            onContrastChange = {},
                            onCustomColorChange = {},
                            onRandomPalette = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val height = composeRule.onNodeWithTag("colorThemePreview")
            .fetchSemanticsNode()
            .boundsInRoot
            .height
        val density = composeRule.density.density
        assertTrue("Altura vista previa 150%: ${height / density}dp", height <= 160.dp.value * density)
    }

    @Test
    @Config(sdk = [30])
    fun androidElevenHidesSystemColorAndShowsBrandAsSelected() {
        val options = AppearanceOptions(colorMode = ColorMode.DYNAMIC, themeMode = ThemeMode.LIGHT)
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    ColorThemeScreen(
                        options = options,
                        isDark = false,
                        bottomInset = 0.dp,
                        onBack = {},
                        onThemeModeChange = {},
                        onColorModeChange = {},
                        onPaletteSelected = {},
                        onPaletteStyleChange = {},
                        onContrastChange = {},
                        onCustomColorChange = {},
                        onRandomPalette = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Del sistema").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("MajoScrobbler").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("MajoScrobbler").assertIsSelected()
    }

    @Test
    fun summaryCombinesThemeAndPaletteName() {
        val options = AppearanceOptions(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = CustomPalettes.first { it.nameRes == dev.elogisss.majoscrobbler.R.string.appearance_palette_mint }.seedArgb,
            themeMode = ThemeMode.DARK,
        )
        var summary = ""
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                summary = colorThemeSummary(options)
            }
        }
        composeRule.waitForIdle()
        assertEquals("Oscuro · Menta", summary)
    }
}
