package dev.elogisss.majoscrobbler.ui.appearance

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.ColorThemeState
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPalette
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.CustomPalettes
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import dev.elogisss.majoscrobbler.appearance.selectBrand
import dev.elogisss.majoscrobbler.appearance.selectCustom
import dev.elogisss.majoscrobbler.appearance.selectDynamic
import dev.elogisss.majoscrobbler.appearance.selectPalette
import dev.elogisss.majoscrobbler.appearance.toColorThemeState
import dev.elogisss.majoscrobbler.appearance.withActiveCustomColor
import dev.elogisss.majoscrobbler.appearance.withColorThemeState
import dev.elogisss.majoscrobbler.appearance.withRandomTheme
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

    private fun applyTransform(
        options: AppearanceOptions,
        transform: (ColorThemeState) -> ColorThemeState,
    ): AppearanceOptions = options.withColorThemeState(transform(options.toColorThemeState()))

    @Test
    fun propioSectionIsHiddenForDynamicAndBrandButStyleAndContrastStay() {
        var options by mutableStateOf(AppearanceOptions(colorMode = ColorMode.DYNAMIC))
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    ColorThemeScreen(
                        options = options,
                        isDark = false,
                        bottomInset = 0.dp,
                        canUndo = false,
                        canRedo = false,
                        onUndo = {},
                        onRedo = {},
                        onBack = {},
                        onLeave = {},
                        onThemeModeChange = { mode ->
                            options = applyTransform(options) { it.copy(themeMode = mode) }
                        },
                        onSelectDynamic = {
                            options = applyTransform(options) { it.selectDynamic() }
                        },
                        onSelectBrand = {
                            options = applyTransform(options) { it.selectBrand() }
                        },
                        onSelectPalette = { palette ->
                            options = applyTransform(options) { it.selectPalette(palette) }
                        },
                        onSelectCustom = {
                            options = applyTransform(options) { it.selectCustom() }
                        },
                        onPaletteStyleChange = { style ->
                            options = applyTransform(options) { it.copy(customPaletteStyle = style) }
                        },
                        onContrastChange = { contrast ->
                            options = applyTransform(options) { it.copy(customContrast = contrast) }
                        },
                        onCustomColorChange = { color ->
                            options = applyTransform(options) { it.withActiveCustomColor(color) }
                        },
                        onCustomColorEdited = { color ->
                            options = applyTransform(options) {
                                it.selectCustom().withActiveCustomColor(color)
                            }
                        },
                        onRandomColorEdited = { color ->
                            options = applyTransform(options) {
                                if (it.randomPreview) it.withActiveCustomColor(color) else it
                            }
                        },
                        onRandomTheme = {
                            options = applyTransform(options) {
                                it.withRandomTheme(0xFF6750A4.toInt(), CustomPaletteStyle.VIBRANT, CustomContrast.HIGH)
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Color y tema").assertIsDisplayed()
        composeRule.onNodeWithText("Dinámico").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Propio").assertDoesNotExist()
        val grid = composeRule.onNodeWithTag("colorThemeGrid")
        grid.performScrollToNode(hasText("Estilo de paleta"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Estilo de paleta").assertIsDisplayed()
        grid.performScrollToNode(hasText("Contraste"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Contraste").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Propio").assertDoesNotExist()
        grid.performScrollToNode(hasText("Propio") and isToggleable())
        composeRule.waitForIdle()
        composeRule.onNode(hasText("Propio") and isToggleable()).performClick()
        composeRule.waitForIdle()
        assertEquals(ColorMode.CUSTOM, options.colorMode)
    }

    @Test
    fun customColorLongPressOpensNumericDialogAndRandomMarksCheck() {
        val palette = CustomPalettes.first()
        var options by mutableStateOf(
            AppearanceOptions(
                colorMode = ColorMode.CUSTOM,
                customColorArgb = palette.seedArgb,
                selectedPaletteSeed = palette.seedArgb,
                savedCustomColorArgb = 0xFF1C6A64.toInt(),
            ),
        )
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    ColorThemeScreen(
                        options = options,
                        isDark = false,
                        bottomInset = 0.dp,
                        canUndo = false,
                        canRedo = false,
                        onUndo = {},
                        onRedo = {},
                        onBack = {},
                        onLeave = {},
                        onThemeModeChange = { mode ->
                            options = applyTransform(options) { it.copy(themeMode = mode) }
                        },
                        onSelectDynamic = {
                            options = applyTransform(options) { it.selectDynamic() }
                        },
                        onSelectBrand = {
                            options = applyTransform(options) { it.selectBrand() }
                        },
                        onSelectPalette = { selected ->
                            options = applyTransform(options) { it.selectPalette(selected) }
                        },
                        onSelectCustom = {
                            options = applyTransform(options) { it.selectCustom() }
                        },
                        onPaletteStyleChange = { style ->
                            options = applyTransform(options) { it.copy(customPaletteStyle = style) }
                        },
                        onContrastChange = { contrast ->
                            options = applyTransform(options) { it.copy(customContrast = contrast) }
                        },
                        onCustomColorChange = { color ->
                            options = applyTransform(options) { it.withActiveCustomColor(color) }
                        },
                        onCustomColorEdited = { color ->
                            options = applyTransform(options) {
                                it.selectCustom().withActiveCustomColor(color)
                            }
                        },
                        onRandomColorEdited = { color ->
                            options = applyTransform(options) {
                                if (it.randomPreview) it.withActiveCustomColor(color) else it
                            }
                        },
                        onRandomTheme = {
                            options = applyTransform(options) {
                                it.withRandomTheme(0xFF6750A4.toInt(), CustomPaletteStyle.VIBRANT, CustomContrast.HIGH)
                            }
                        },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val grid = composeRule.onNodeWithTag("colorThemeGrid")
        grid.performScrollToNode(hasContentDescription("Propio"))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Propio")
            .performSemanticsAction(SemanticsActions.OnLongClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Color propio").assertIsDisplayed()
        composeRule.onNodeWithText("HCT").assertIsDisplayed()
        composeRule.onNodeWithText("RGB").assertIsDisplayed()
        composeRule.onNodeWithText("HEX").assertIsDisplayed()
        composeRule.onNodeWithText("Cancelar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Color propio").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Propio").assertIsDisplayed()

        grid.performScrollToNode(hasContentDescription("Aleatorio"))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Aleatorio").performClick()
        composeRule.waitForIdle()
        assertTrue(options.randomPreview)
        grid.performScrollToNode(hasContentDescription("Aleatorio"))
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Aleatorio").assertIsSelected()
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
                        canUndo = false,
                        canRedo = false,
                        onUndo = {},
                        onRedo = {},
                        onBack = {},
                        onLeave = {},
                        onThemeModeChange = {},
                        onSelectDynamic = {},
                        onSelectBrand = {},
                        onSelectPalette = {},
                        onSelectCustom = {},
                        onPaletteStyleChange = {},
                        onContrastChange = {},
                        onCustomColorChange = {},
                        onCustomColorEdited = {},
                        onRandomColorEdited = {},
                        onRandomTheme = {},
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
                            canUndo = false,
                            canRedo = false,
                            onUndo = {},
                            onRedo = {},
                            onBack = {},
                            onLeave = {},
                            onThemeModeChange = {},
                            onSelectDynamic = {},
                            onSelectBrand = {},
                            onSelectPalette = {},
                            onSelectCustom = {},
                            onPaletteStyleChange = {},
                            onContrastChange = {},
                            onCustomColorChange = {},
                            onCustomColorEdited = {},
                            onRandomColorEdited = {},
                            onRandomTheme = {},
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
    fun androidElevenHidesDynamicAndShowsBrandAsSelected() {
        val options = AppearanceOptions(colorMode = ColorMode.DYNAMIC, themeMode = ThemeMode.LIGHT)
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    ColorThemeScreen(
                        options = options,
                        isDark = false,
                        bottomInset = 0.dp,
                        canUndo = false,
                        canRedo = false,
                        onUndo = {},
                        onRedo = {},
                        onBack = {},
                        onLeave = {},
                        onThemeModeChange = {},
                        onSelectDynamic = {},
                        onSelectBrand = {},
                        onSelectPalette = {},
                        onSelectCustom = {},
                        onPaletteStyleChange = {},
                        onContrastChange = {},
                        onCustomColorChange = {},
                        onCustomColorEdited = {},
                        onRandomColorEdited = {},
                        onRandomTheme = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dinámico").assertDoesNotExist()
        composeRule.onNodeWithText("MajoScrobbler").assertIsDisplayed()
        composeRule.onNode(hasText("MajoScrobbler") and isToggleable()).assertIsOn()
    }

    @Test
    fun summaryIncludesStyleAndContrastOnlyWhenRequired() {
        val mint = CustomPalettes.first { it.nameRes == R.string.appearance_palette_pistachio }
        var current by mutableStateOf(
            AppearanceOptions(
                colorMode = ColorMode.CUSTOM,
                customColorArgb = mint.seedArgb,
                savedCustomColorArgb = mint.seedArgb,
                selectedPaletteSeed = mint.seedArgb,
                themeMode = ThemeMode.DARK,
            ),
        )
        var summary = ""
        composeRule.setContent {
            MajoScrobblerTheme(current) {
                summary = colorThemeSummary(current)
            }
        }
        composeRule.waitForIdle()
        assertEquals("Oscuro · Pistacho · Tonal Spot · Medio", summary)

        current = AppearanceOptions(
            colorMode = ColorMode.DYNAMIC,
            themeMode = ThemeMode.SYSTEM,
        )
        composeRule.waitForIdle()
        assertEquals("Sistema · Dinámico", summary)

        current = current.copy(
            customPaletteStyle = CustomPaletteStyle.VIBRANT,
            customContrast = CustomContrast.HIGH,
        )
        composeRule.waitForIdle()
        assertEquals("Sistema · Dinámico · Vibrante · Alto", summary)
    }

    @Test
    fun undoRedoActionsAppearOnlyWhenAvailable() {
        val options = AppearanceOptions(themeMode = ThemeMode.LIGHT)
        var undoClicked = false
        var redoClicked = false
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                Box(Modifier.size(360.dp, 640.dp)) {
                    ColorThemeScreen(
                        options = options,
                        isDark = false,
                        bottomInset = 0.dp,
                        canUndo = true,
                        canRedo = false,
                        onUndo = { undoClicked = true },
                        onRedo = { redoClicked = true },
                        onBack = {},
                        onLeave = {},
                        onThemeModeChange = {},
                        onSelectDynamic = {},
                        onSelectBrand = {},
                        onSelectPalette = {},
                        onSelectCustom = {},
                        onPaletteStyleChange = {},
                        onContrastChange = {},
                        onCustomColorChange = {},
                        onCustomColorEdited = {},
                        onRandomColorEdited = {},
                        onRandomTheme = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Deshacer").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Rehacer").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Deshacer").performClick()
        assertTrue(undoClicked)
        assertTrue(!redoClicked)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1000dp-h900dp")
    fun wideScreenShowsEveryPaletteWithoutScrolling() {
        val options = AppearanceOptions(colorMode = ColorMode.CUSTOM)
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                ColorThemeScreen(
                    options = options,
                    isDark = false,
                    bottomInset = 0.dp,
                    canUndo = false,
                    canRedo = false,
                    onUndo = {},
                    onRedo = {},
                    onBack = {},
                    onLeave = {},
                    onThemeModeChange = {},
                    onSelectDynamic = {},
                    onSelectBrand = {},
                    onSelectPalette = {},
                    onSelectCustom = {},
                    onPaletteStyleChange = {},
                    onContrastChange = {},
                    onCustomColorChange = {},
                    onCustomColorEdited = {},
                    onRandomColorEdited = {},
                    onRandomTheme = {},
                )
            }
        }
        composeRule.onNodeWithTag("colorThemeGrid")
            .performScrollToNode(hasContentDescription("Aleatorio"))
        composeRule.onNodeWithTag("colorGalleryGrid").assert(hasScrollAction().not())
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h800dp")
    fun phoneKeepsTheScrollableGallery() {
        val options = AppearanceOptions(colorMode = ColorMode.CUSTOM)
        composeRule.setContent {
            MajoScrobblerTheme(options) {
                ColorThemeScreen(
                    options = options,
                    isDark = false,
                    bottomInset = 0.dp,
                    canUndo = false,
                    canRedo = false,
                    onUndo = {},
                    onRedo = {},
                    onBack = {},
                    onLeave = {},
                    onThemeModeChange = {},
                    onSelectDynamic = {},
                    onSelectBrand = {},
                    onSelectPalette = {},
                    onSelectCustom = {},
                    onPaletteStyleChange = {},
                    onContrastChange = {},
                    onCustomColorChange = {},
                    onCustomColorEdited = {},
                    onRandomColorEdited = {},
                    onRandomTheme = {},
                )
            }
        }
        composeRule.onNodeWithTag("colorThemeGrid")
            .performScrollToNode(hasContentDescription("Aleatorio"))
        composeRule.onNodeWithTag("colorGalleryGrid").assert(hasScrollAction())
    }

    @Test
    fun galleryColumnsGrowWithTheAvailableWidth() {
        assertEquals(null, galleryStaticColumns(fittingColumns = 7, total = 48))
        assertEquals(8, galleryStaticColumns(fittingColumns = 11, total = 48))
        assertEquals(12, galleryStaticColumns(fittingColumns = 15, total = 48))
        assertEquals(16, galleryStaticColumns(fittingColumns = 30, total = 48))
    }
}
