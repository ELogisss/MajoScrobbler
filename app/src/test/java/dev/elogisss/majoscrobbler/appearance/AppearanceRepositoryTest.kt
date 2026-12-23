package dev.elogisss.majoscrobbler.appearance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppearanceRepositoryTest {
    @Test
    fun defaultsAndUpdatesSurviveReads() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = AppearanceRepository(context)

        assertEquals(AppearanceOptions(), repository.current())
        assertEquals(false, AppearanceOptions().festiveMode)

        val custom = AppearanceOptions(
            colorMode = ColorMode.OWN,
            themeMode = ThemeMode.DARK,
            shapeIntensity = ShapeIntensity.BOLD,
            density = DensityLevel.COMPACT,
            textSize = TextSize.LARGE,
            motionStyle = MotionStyle.STANDARD,
            navBarStyle = NavBarStyle.LEGACY,
            navBarTone = NavBarTone.SECONDARY,
            tabLabelMode = TabLabelMode.NEVER,
            hideNavOnScroll = false,
            ambientBackground = AmbientBackground.NORMAL,
            ambientSpeed = AmbientSpeed.NORMAL,
            festiveMode = true,
        )
        repository.update(custom)
        assertEquals(custom, repository.current())

        repository.setThemeMode(ThemeMode.LIGHT)
        assertEquals(custom.copy(themeMode = ThemeMode.LIGHT), repository.options.first())

        repository.setNavBarStyle(NavBarStyle.CAPSULE)
        repository.setNavBarTone(NavBarTone.PRIMARY)
        repository.setTextSize(TextSize.SMALL)
        repository.setTabLabelMode(TabLabelMode.ACTIVE_ONLY)
        repository.setHideNavOnScroll(true)
        repository.setAmbientBackground(AmbientBackground.OFF)
        repository.setAmbientSpeed(AmbientSpeed.SLOW)
        repository.setFestiveMode(false)
        assertEquals(
            AppearanceOptions(
                colorMode = ColorMode.OWN,
                themeMode = ThemeMode.LIGHT,
                shapeIntensity = ShapeIntensity.BOLD,
                density = DensityLevel.COMPACT,
                textSize = TextSize.SMALL,
                motionStyle = MotionStyle.STANDARD,
                navBarStyle = NavBarStyle.CAPSULE,
                navBarTone = NavBarTone.PRIMARY,
                tabLabelMode = TabLabelMode.ACTIVE_ONLY,
                hideNavOnScroll = true,
                ambientBackground = AmbientBackground.OFF,
                ambientSpeed = AmbientSpeed.SLOW,
                festiveMode = false,
            ),
            repository.current(),
        )

        repository.setFestiveMode(true)
        assertEquals(true, repository.current().festiveMode)
    }
}
