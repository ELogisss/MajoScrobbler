package dev.elogisss.majoscrobbler.ui.appearance

import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.ColorThemeState
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPalette
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.argbToHex
import dev.elogisss.majoscrobbler.appearance.argbToHct
import dev.elogisss.majoscrobbler.appearance.argbToRgb
import dev.elogisss.majoscrobbler.appearance.commitRandomPreview
import dev.elogisss.majoscrobbler.appearance.hctToArgb
import dev.elogisss.majoscrobbler.appearance.parseHexColorOrNull
import dev.elogisss.majoscrobbler.appearance.rgbToArgb
import dev.elogisss.majoscrobbler.appearance.selectBrand
import dev.elogisss.majoscrobbler.appearance.selectCustom
import dev.elogisss.majoscrobbler.appearance.selectDynamic
import dev.elogisss.majoscrobbler.appearance.selectPalette
import dev.elogisss.majoscrobbler.appearance.withActiveCustomColor
import dev.elogisss.majoscrobbler.appearance.withContrast
import dev.elogisss.majoscrobbler.appearance.withPaletteStyle
import dev.elogisss.majoscrobbler.appearance.withRandomTheme
import dev.elogisss.majoscrobbler.appearance.withThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorThemeStateTest {
    private val custom = ColorThemeState(
        colorMode = ColorMode.CUSTOM,
        customColorArgb = 0xFF2E7D32.toInt(),
        customPaletteStyle = CustomPaletteStyle.RAINBOW,
        customContrast = CustomContrast.LOW,
        savedCustomColorArgb = 0xFF2E7D32.toInt(),
        savedCustomPaletteStyle = CustomPaletteStyle.RAINBOW,
        savedCustomContrast = CustomContrast.LOW,
    )

    @Test
    fun dynamicAndBrandResetTransientStyleAndKeepSavedCustom() {
        val palette = CustomPalette(0, 0xFF6750A4.toInt(), CustomPaletteStyle.EXPRESSIVE)
        val editedPalette = custom.selectPalette(palette).withPaletteStyle(CustomPaletteStyle.VIBRANT)
        val dynamic = editedPalette.selectDynamic()
        assertEquals(ColorMode.DYNAMIC, dynamic.colorMode)
        assertEquals(CustomPaletteStyle.TONAL_SPOT, dynamic.customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, dynamic.customContrast)
        assertEquals(custom.savedCustomColorArgb, dynamic.savedCustomColorArgb)
        assertEquals(custom.savedCustomPaletteStyle, dynamic.savedCustomPaletteStyle)
        val brand = dynamic.withPaletteStyle(CustomPaletteStyle.EXPRESSIVE).selectBrand()
        assertEquals(ColorMode.OWN, brand.colorMode)
        assertEquals(CustomPaletteStyle.TONAL_SPOT, brand.customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, brand.customContrast)
    }

    @Test
    fun selectingSameModePreservesTransientStyle() {
        val dynamic = custom.selectDynamic().withPaletteStyle(CustomPaletteStyle.EXPRESSIVE)
        val again = dynamic.selectDynamic()
        assertEquals(CustomPaletteStyle.EXPRESSIVE, again.customPaletteStyle)
        val palette = CustomPalette(0, 0xFF6750A4.toInt())
        val selected = custom.selectPalette(palette).withContrast(CustomContrast.HIGH)
        val same = selected.selectPalette(palette)
        assertEquals(CustomContrast.HIGH, same.customContrast)
    }

    @Test
    fun selectPaletteUsesOwnDefaultAndSelectCustomRestoresSaved() {
        val palette = CustomPalette(0, 0xFF6750A4.toInt(), CustomPaletteStyle.FRUIT_SALAD)
        val selected = custom.selectPalette(palette)
        assertEquals(ColorMode.CUSTOM, selected.colorMode)
        assertEquals(palette.seedArgb, selected.selectedPaletteSeed)
        assertEquals(CustomPaletteStyle.FRUIT_SALAD, selected.customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, selected.customContrast)
        val restored = selected.selectCustom()
        assertEquals(0xFF2E7D32.toInt(), restored.customColorArgb)
        assertEquals(CustomPaletteStyle.RAINBOW, restored.customPaletteStyle)
        assertEquals(CustomContrast.LOW, restored.customContrast)
        assertEquals(null, restored.selectedPaletteSeed)
    }

    @Test
    fun styleEditsOnlyPersistToCustomWhenCustomIsActive() {
        val palette = CustomPalette(0, 0xFF6750A4.toInt())
        val paletteEdit = custom.selectPalette(palette).withPaletteStyle(CustomPaletteStyle.VIBRANT)
        assertEquals(CustomPaletteStyle.RAINBOW, paletteEdit.savedCustomPaletteStyle)
        val customEdit = custom.withPaletteStyle(CustomPaletteStyle.VIBRANT)
        assertEquals(CustomPaletteStyle.VIBRANT, customEdit.savedCustomPaletteStyle)
    }

    @Test
    fun randomPreviewKeepsSavedCustomUntilCommit() {
        val random = custom.withRandomTheme(
            0xFF6750A4.toInt(),
            CustomPaletteStyle.VIBRANT,
            CustomContrast.HIGH,
        )
        assertTrue(random.randomPreview)
        assertEquals(0xFF2E7D32.toInt(), random.savedCustomColorArgb)
        assertEquals(CustomPaletteStyle.RAINBOW, random.savedCustomPaletteStyle)
        val edited = random.withActiveCustomColor(0xFF112233.toInt())
        assertEquals(0xFF112233.toInt(), edited.customColorArgb)
        assertEquals(0xFF2E7D32.toInt(), edited.savedCustomColorArgb)
        val committed = edited.commitRandomPreview()
        assertFalse(committed.randomPreview)
        assertEquals(0xFF112233.toInt(), committed.savedCustomColorArgb)
        assertEquals(CustomPaletteStyle.VIBRANT, committed.savedCustomPaletteStyle)
        assertEquals(CustomContrast.HIGH, committed.savedCustomContrast)
    }

    @Test
    fun colorValueConversionsAreEquivalent() {
        val argb = 0xFF1C6A64.toInt()
        val rgb = argbToRgb(argb)
        assertEquals(argb, rgbToArgb(rgb.red, rgb.green, rgb.blue))
        val hex = argbToHex(argb)
        assertEquals(argb, parseHexColorOrNull(hex))
        val hct = argbToHct(argb)
        val fromHct = hctToArgb(hct.hue, hct.chroma, hct.tone)
        val expectedRgb = argbToRgb(fromHct)
        assertTrue(abs(expectedRgb.red - rgb.red) <= 3)
        assertTrue(abs(expectedRgb.green - rgb.green) <= 3)
        assertTrue(abs(expectedRgb.blue - rgb.blue) <= 3)
    }

    @Test
    fun historyUndoRedoAndFiftyStepLimit() {
        val history = ColorThemeHistory(limit = 50)
        var state = ColorThemeState()
        repeat(60) { index ->
            val next = state.withThemeMode(
                if (index % 2 == 0) dev.elogisss.majoscrobbler.appearance.ThemeMode.LIGHT
                else dev.elogisss.majoscrobbler.appearance.ThemeMode.DARK,
            )
            history.record(state, next)
            state = next
        }
        var undone = 0
        while (history.canUndo) {
            val current = state
            state = history.undo(current) ?: break
            undone++
        }
        assertEquals(50, undone)
        assertTrue(history.canRedo)
        val redoneState = history.redo(state)
        assertNotNull(redoneState)
        history.record(ColorThemeState(), ColorThemeState().withThemeMode(
            dev.elogisss.majoscrobbler.appearance.ThemeMode.LIGHT,
        ))
        assertFalse(history.canRedo)
    }

    @Test
    fun historyIgnoresNoOpEdit() {
        val history = ColorThemeHistory()
        val state = ColorThemeState()
        assertFalse(history.record(state, state))
        assertFalse(history.canUndo)
    }
}
