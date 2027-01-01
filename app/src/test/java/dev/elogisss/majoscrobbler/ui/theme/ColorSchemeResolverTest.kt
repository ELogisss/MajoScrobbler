package dev.elogisss.majoscrobbler.ui.theme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ColorSchemeResolverTest {
    @Test
    fun styleAndContrastAlsoChangeBrandSchemes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val base = AppearanceOptions(colorMode = ColorMode.OWN)
        val default = resolveColorScheme(context, base, isDark = false)
        val intense = resolveColorScheme(
            context,
            base.copy(
                customPaletteStyle = CustomPaletteStyle.VIBRANT,
                customContrast = CustomContrast.HIGH,
            ),
            isDark = false,
        )
        assertNotEquals(default.primary, intense.primary)
        assertNotEquals(default.surface, intense.surface)
    }

    @Test
    fun styleAndContrastAlsoChangeDynamicSchemes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val base = AppearanceOptions(colorMode = ColorMode.DYNAMIC)
        val default = resolveColorScheme(context, base, isDark = false)
        val expressive = resolveColorScheme(
            context,
            base.copy(
                customPaletteStyle = CustomPaletteStyle.EXPRESSIVE,
                customContrast = CustomContrast.HIGH,
            ),
            isDark = false,
        )
        assertNotEquals(default.primary, expressive.primary)
    }
}
