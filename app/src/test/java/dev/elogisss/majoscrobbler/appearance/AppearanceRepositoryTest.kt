package dev.elogisss.majoscrobbler.appearance

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppearanceRepositoryTest {
    private fun isolatedRepository(context: Context): AppearanceRepository {
        val file = File(context.cacheDir, "appearance-test-${System.nanoTime()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return AppearanceRepository(
            context,
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }),
        )
    }

    @Test
    fun defaultsAndUpdatesSurviveReads() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = AppearanceRepository(context)

        assertEquals(AppearanceOptions(), repository.current())
        assertEquals(FestiveMode.AUTO, AppearanceOptions().festiveMode)
        assertEquals(5, AppearanceOptions().ambientFigureCount)
        assertEquals(1f, AppearanceOptions().snowflakeMultiplier, 0f)

        assertTrue(resolveFestiveSeason(FestiveMode.AUTO, 12))
        assertFalse(resolveFestiveSeason(FestiveMode.AUTO, 11))
        assertFalse(resolveFestiveSeason(FestiveMode.OFF, 12))
        assertTrue(resolveFestiveSeason(FestiveMode.ON, 6))

        val custom = AppearanceOptions(
            colorMode = ColorMode.OWN,
            themeMode = ThemeMode.DARK,
            shapeIntensity = ShapeIntensity.BOLD,
            densityScale = 0.85f,
            textScale = 1.25f,
            motionStyle = MotionStyle.STANDARD,
            springIntensity = 0f,
            navBarStyle = NavBarStyle.LEGACY,
            navBarTone = NavBarTone.SECONDARY,
            tabLabelMode = TabLabelMode.NEVER,
            hideNavOnScroll = false,
            ambientBackground = AmbientBackground.NORMAL,
            ambientSpeed = AmbientSpeed.NORMAL,
            festiveMode = FestiveMode.ON,
            ambientFigureCount = 9,
            snowflakeMultiplier = 1.7f,
            ambientScale = 1.4f,
            ambientOpacity = 0.08f,
            ambientRotationSpeed = 1.6f,
            ambientRotationDirection = AmbientRotationDirection.COUNTERCLOCKWISE,
            ambientSway = 0.7f,
            snowflakeDropSpeed = 1.8f,
            snowflakeStyle = SnowflakeStyle.CLASSIC,
            hapticStrength = HapticStrength.NORMAL,
            ambientFps = MIN_AMBIENT_FPS + 2,
        )
        repository.update(custom)
        assertEquals(custom, repository.current())

        repository.editColorTheme { it.withThemeMode(ThemeMode.LIGHT) }
        assertEquals(custom.copy(themeMode = ThemeMode.LIGHT), repository.options.first())

        repository.setNavBarStyle(NavBarStyle.CAPSULE)
        repository.setNavBarTone(NavBarTone.PRIMARY)
        repository.setDensityScale(MIN_DENSITY_SCALE)
        repository.setTextScale(MAX_TEXT_SCALE)
        repository.setTabLabelMode(TabLabelMode.ACTIVE_ONLY)
        repository.setHideNavOnScroll(true)
        repository.setAmbientBackground(AmbientBackground.OFF)
        repository.setAmbientSpeed(AmbientSpeed.SLOW)
        repository.setFestiveMode(FestiveMode.OFF)
        repository.setAmbientFigureCount(3)
        repository.setSnowflakeMultiplier(0.4f)
        repository.setAmbientScale(0.6f)
        repository.setAmbientOpacity(0.03f)
        repository.setAmbientRotationSpeed(0.5f)
        repository.setAmbientRotationDirection(AmbientRotationDirection.CLOCKWISE)
        repository.setAmbientSway(1.9f)
        repository.setSnowflakeDropSpeed(0.5f)
        repository.setSnowflakeStyle(SnowflakeStyle.DOT)
        assertEquals(
            AppearanceOptions(
                colorMode = ColorMode.OWN,
                themeMode = ThemeMode.LIGHT,
                shapeIntensity = ShapeIntensity.BOLD,
                densityScale = MIN_DENSITY_SCALE,
                textScale = MAX_TEXT_SCALE,
                motionStyle = MotionStyle.STANDARD,
                springIntensity = 0f,
                navBarStyle = NavBarStyle.CAPSULE,
                navBarTone = NavBarTone.PRIMARY,
                tabLabelMode = TabLabelMode.ACTIVE_ONLY,
                hideNavOnScroll = true,
                ambientBackground = AmbientBackground.OFF,
                ambientSpeed = AmbientSpeed.SLOW,
                festiveMode = FestiveMode.OFF,
                ambientFigureCount = 3,
                snowflakeMultiplier = 0.4f,
                ambientScale = 0.6f,
                ambientOpacity = 0.03f,
                ambientRotationSpeed = 0.5f,
                ambientRotationDirection = AmbientRotationDirection.CLOCKWISE,
                ambientSway = 1.9f,
                snowflakeDropSpeed = 0.5f,
                snowflakeStyle = SnowflakeStyle.DOT,
                hapticStrength = HapticStrength.NORMAL,
                ambientFps = MIN_AMBIENT_FPS + 2,
            ),
            repository.current(),
        )

        repository.setHapticStrength(HapticStrength.NONE)
        repository.setAmbientFps(60)
        repository.setTextScale(0.5f)
        repository.setDensityScale(9f)
        repository.setSpringIntensity(0.8f)
        assertEquals(HapticStrength.NONE, repository.current().hapticStrength)
        assertEquals(60, repository.current().ambientFps)
        assertEquals(MIN_TEXT_SCALE, repository.current().textScale, 0.0001f)
        assertEquals(MAX_DENSITY_SCALE, repository.current().densityScale, 0.0001f)
        assertEquals(0.8f, repository.current().springIntensity, 0.0001f)
        assertEquals(MotionStyle.EXPRESSIVE, repository.current().motionStyle)

        repository.setSpringIntensity(9f)
        assertEquals(MAX_SPRING_INTENSITY, repository.current().springIntensity, 0.0001f)
        repository.setSpringIntensity(-1f)
        assertEquals(MIN_SPRING_INTENSITY, repository.current().springIntensity, 0.0001f)
        assertEquals(MotionStyle.STANDARD, repository.current().motionStyle)

        repository.setFestiveMode(FestiveMode.ON)
        assertEquals(FestiveMode.ON, repository.current().festiveMode)
    }

    @Test
    fun updateRoundTripWithCustomThemeFields() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = isolatedRepository(context)
        val custom = AppearanceOptions(
            colorMode = ColorMode.CUSTOM,
            customColorArgb = 0xFF2E7D32.toInt(),
            customPaletteStyle = CustomPaletteStyle.FRUIT_SALAD,
            customContrast = CustomContrast.HIGH,
            themeMode = ThemeMode.DARK,
        )
        repository.update(custom)
        assertEquals(custom, repository.current())
    }

    @Test
    fun selectingPaletteUsesItsStyleAndKeepsSavedCustomConfig() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = isolatedRepository(context)
        repository.editColorTheme {
            it.selectCustom()
                .withActiveCustomColor(0xFF1E6FD9.toInt())
                .withPaletteStyle(CustomPaletteStyle.EXPRESSIVE)
                .withContrast(CustomContrast.HIGH)
        }
        val palette = CustomPalettes.first { it.paletteStyle != null }
        repository.editColorTheme { it.selectPalette(palette) }
        val stored = repository.current()
        assertEquals(ColorMode.CUSTOM, stored.colorMode)
        assertEquals(palette.seedArgb, stored.customColorArgb)
        assertEquals(palette.seedArgb, stored.selectedPaletteSeed)
        assertEquals(palette.paletteStyle, stored.customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, stored.customContrast)
        assertEquals(0xFF1E6FD9.toInt(), stored.savedCustomColorArgb)
        assertEquals(CustomPaletteStyle.EXPRESSIVE, stored.savedCustomPaletteStyle)
        assertEquals(CustomContrast.HIGH, stored.savedCustomContrast)
    }

    @Test
    fun switchingPaletteDiscardsPreviousTransientStyleAndCustomRestoresSaved() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = isolatedRepository(context)
        repository.editColorTheme {
            it.selectCustom()
                .withActiveCustomColor(0xFF2E7D32.toInt())
                .withPaletteStyle(CustomPaletteStyle.RAINBOW)
                .withContrast(CustomContrast.LOW)
        }
        val first = CustomPalettes[0]
        val second = CustomPalettes[1]
        repository.editColorTheme {
            it.selectPalette(first)
                .withPaletteStyle(CustomPaletteStyle.EXPRESSIVE)
                .withContrast(CustomContrast.HIGH)
        }
        assertEquals(CustomPaletteStyle.EXPRESSIVE, repository.current().customPaletteStyle)
        repository.editColorTheme { it.selectPalette(second) }
        assertEquals(second.seedArgb, repository.current().customColorArgb)
        assertEquals(second.paletteStyle ?: CustomPaletteStyle.TONAL_SPOT, repository.current().customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, repository.current().customContrast)
        repository.editColorTheme { it.selectCustom() }
        val restored = repository.current()
        assertEquals(0xFF2E7D32.toInt(), restored.customColorArgb)
        assertEquals(CustomPaletteStyle.RAINBOW, restored.customPaletteStyle)
        assertEquals(CustomContrast.LOW, restored.customContrast)
    }

    @Test
    fun randomPreviewOnlyReplacesCustomAfterCommit() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = isolatedRepository(context)
        repository.editColorTheme {
            it.selectCustom()
                .withActiveCustomColor(0xFF2E7D32.toInt())
                .withPaletteStyle(CustomPaletteStyle.RAINBOW)
        }
        repository.editColorTheme {
            it.withRandomTheme(0xFF6750A4.toInt(), CustomPaletteStyle.VIBRANT, CustomContrast.HIGH)
        }
        val preview = repository.current()
        assertTrue(preview.randomPreview)
        assertEquals(0xFF6750A4.toInt(), preview.customColorArgb)
        assertEquals(0xFF2E7D32.toInt(), preview.savedCustomColorArgb)
        repository.editColorTheme { it.commitRandomPreview() }
        val committed = repository.current()
        assertFalse(committed.randomPreview)
        assertEquals(0xFF6750A4.toInt(), committed.savedCustomColorArgb)
        assertEquals(CustomPaletteStyle.VIBRANT, committed.savedCustomPaletteStyle)
        assertEquals(CustomContrast.HIGH, committed.savedCustomContrast)
    }

    @Test
    fun transientGalleryStateSurvivesReopeningRepository() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "appearance-persist-${System.nanoTime()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        val first = AppearanceRepository(context, dataStore)
        val palette = CustomPalettes[3]
        first.editColorTheme {
            it.selectPalette(palette)
                .withPaletteStyle(CustomPaletteStyle.VIBRANT)
                .withContrast(CustomContrast.HIGH)
        }
        val reopened = AppearanceRepository(context, dataStore)
        val stored = reopened.current()
        assertEquals(ColorMode.CUSTOM, stored.colorMode)
        assertEquals(palette.seedArgb, stored.selectedPaletteSeed)
        assertEquals(CustomPaletteStyle.VIBRANT, stored.customPaletteStyle)
        assertEquals(CustomContrast.HIGH, stored.customContrast)
    }

    @Test
    fun invalidCustomThemePreferencesFallBackToDefaults() {
        val legacy = mutablePreferencesOf(
            stringPreferencesKey("custom_palette_style") to "neon",
            stringPreferencesKey("custom_contrast") to "extreme",
            stringPreferencesKey("custom_style") to "matte",
            booleanPreferencesKey("custom_use_system_colors") to true,
        )
        val options = appearanceOptionsFromPreferences(legacy)
        assertEquals(CustomPaletteStyle.TONAL_SPOT, options.customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, options.customContrast)
        assertEquals(ColorMode.DYNAMIC, options.colorMode)
    }

    @Test
    fun customThemeOptionsPersistAndDefaultToTonalSpotMedium() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = isolatedRepository(context)
        val defaults = repository.current()
        assertEquals(CustomPaletteStyle.TONAL_SPOT, defaults.customPaletteStyle)
        assertEquals(CustomContrast.MEDIUM, defaults.customContrast)

        repository.editColorTheme {
            it.selectCustom()
                .withActiveCustomColor(0xFF1E6FD9.toInt())
                .withPaletteStyle(CustomPaletteStyle.EXPRESSIVE)
                .withContrast(CustomContrast.HIGH)
        }

        val stored = repository.current()
        assertEquals(ColorMode.CUSTOM, stored.colorMode)
        assertEquals(0xFF1E6FD9.toInt(), stored.customColorArgb)
        assertEquals(CustomPaletteStyle.EXPRESSIVE, stored.customPaletteStyle)
        assertEquals(CustomContrast.HIGH, stored.customContrast)
        assertEquals(0xFF1E6FD9.toInt(), stored.savedCustomColorArgb)
        assertEquals(CustomPaletteStyle.EXPRESSIVE, stored.savedCustomPaletteStyle)
        assertEquals(CustomContrast.HIGH, stored.savedCustomContrast)
    }

    @Test
    fun legacyCustomSystemColorsPreferenceMigratesToDynamic() {
        val legacy = mutablePreferencesOf(
            stringPreferencesKey("color_mode") to "custom",
            booleanPreferencesKey("custom_use_system_colors") to true,
            stringPreferencesKey("custom_style") to "pastel",
        )
        assertEquals(ColorMode.DYNAMIC, appearanceOptionsFromPreferences(legacy).colorMode)
    }

    @Test
    fun choosingCustomAfterLegacyMigrationClearsOldSystemFlag() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "appearance-legacy-${System.nanoTime()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("color_mode")] = "custom"
            prefs[booleanPreferencesKey("custom_use_system_colors")] = true
        }
        val repository = AppearanceRepository(context, dataStore)
        assertEquals(ColorMode.DYNAMIC, repository.current().colorMode)
        repository.editColorTheme { it.selectCustom() }
        assertEquals(ColorMode.CUSTOM, repository.current().colorMode)
    }

    @Test
    fun legacyCustomColorWithoutSystemFlagStaysCustom() {
        val legacy = mutablePreferencesOf(
            stringPreferencesKey("color_mode") to "custom",
            booleanPreferencesKey("custom_use_system_colors") to false,
        )
        assertEquals(ColorMode.CUSTOM, appearanceOptionsFromPreferences(legacy).colorMode)
    }

    @Test
    fun legacyDensityAndTextSizePreferenceMigratesToScale() {
        val legacy = mutablePreferencesOf(
            stringPreferencesKey("density") to "compact",
            stringPreferencesKey("text_size") to "large",
        )
        val options = appearanceOptionsFromPreferences(legacy)
        assertEquals(DensityLevel.COMPACT.scale, options.densityScale, 0.0001f)
        assertEquals(TextSize.LARGE.scale, options.textScale, 0.0001f)
    }

    @Test
    fun legacyMotionStylePreferenceMigratesToSpringIntensity() {
        val expressive = appearanceOptionsFromPreferences(
            mutablePreferencesOf(stringPreferencesKey("motion_style") to "expressive"),
        )
        assertEquals(MAX_SPRING_INTENSITY, expressive.springIntensity, 0.0001f)
        assertEquals(MotionStyle.EXPRESSIVE, expressive.motionStyle)
        val standard = appearanceOptionsFromPreferences(
            mutablePreferencesOf(stringPreferencesKey("motion_style") to "standard"),
        )
        assertEquals(MIN_SPRING_INTENSITY, standard.springIntensity, 0.0001f)
        assertEquals(MotionStyle.STANDARD, standard.motionStyle)
    }

    @Test
    fun legacyBooleanFestivePreferenceMigratesWithoutClassCastCrash() {
        val legacyTrue = mutablePreferencesOf(booleanPreferencesKey("festive_mode") to true)
        assertEquals(FestiveMode.ON, appearanceOptionsFromPreferences(legacyTrue).festiveMode)
        val legacyFalse = mutablePreferencesOf(booleanPreferencesKey("festive_mode") to false)
        assertEquals(FestiveMode.AUTO, appearanceOptionsFromPreferences(legacyFalse).festiveMode)
    }
}
