package dev.elogisss.majoscrobbler.ui.appearance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.CustomColorStyle
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPaletteStyle
import dev.elogisss.majoscrobbler.appearance.FestiveMode
import dev.elogisss.majoscrobbler.appearance.HapticStrength
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.NavBarStyle
import dev.elogisss.majoscrobbler.appearance.NavBarTone
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.SnowflakeStyle
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.appearance.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppearanceViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as MajoScrobblerApp).container.appearanceRepository

    val options: StateFlow<AppearanceOptions> = repository.options
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppearanceOptions())

    fun onColorModeChange(value: ColorMode) {
        viewModelScope.launch { repository.setColorMode(value) }
    }

    fun onCustomColorChange(value: Int) {
        viewModelScope.launch { repository.setCustomColorArgb(value) }
    }

    fun onCustomPaletteStyleChange(value: CustomPaletteStyle) {
        viewModelScope.launch { repository.setCustomPaletteStyle(value) }
    }

    fun onCustomContrastChange(value: CustomContrast) {
        viewModelScope.launch { repository.setCustomContrast(value) }
    }

    fun onCustomColorStyleChange(value: CustomColorStyle) {
        viewModelScope.launch { repository.setCustomColorStyle(value) }
    }

    fun onCustomUseSystemColorsChange(value: Boolean) {
        viewModelScope.launch { repository.setCustomUseSystemColors(value) }
    }

    fun onThemeModeChange(value: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(value) }
    }

    fun onShapeIntensityChange(value: ShapeIntensity) {
        viewModelScope.launch { repository.setShapeIntensity(value) }
    }

    fun onDensityScaleChange(value: Float) {
        viewModelScope.launch { repository.setDensityScale(value) }
    }

    fun onTextScaleChange(value: Float) {
        viewModelScope.launch { repository.setTextScale(value) }
    }

    fun onMotionStyleChange(value: MotionStyle) {
        viewModelScope.launch { repository.setMotionStyle(value) }
    }

    fun onSpringIntensityChange(value: Float) {
        viewModelScope.launch { repository.setSpringIntensity(value) }
    }

    fun onNavBarStyleChange(value: NavBarStyle) {
        viewModelScope.launch { repository.setNavBarStyle(value) }
    }

    fun onNavBarToneChange(value: NavBarTone) {
        viewModelScope.launch { repository.setNavBarTone(value) }
    }

    fun onTabLabelModeChange(value: TabLabelMode) {
        viewModelScope.launch { repository.setTabLabelMode(value) }
    }

    fun onHideNavOnScrollChange(value: Boolean) {
        viewModelScope.launch { repository.setHideNavOnScroll(value) }
    }

    fun onAmbientBackgroundChange(value: AmbientBackground) {
        viewModelScope.launch { repository.setAmbientBackground(value) }
    }

    fun onAmbientSpeedChange(value: AmbientSpeed) {
        viewModelScope.launch { repository.setAmbientSpeed(value) }
    }

    fun onFestiveModeChange(value: FestiveMode) {
        viewModelScope.launch { repository.setFestiveMode(value) }
    }

    fun onAmbientFigureCountChange(value: Int) {
        viewModelScope.launch { repository.setAmbientFigureCount(value) }
    }

    fun onSnowflakeMultiplierChange(value: Float) {
        viewModelScope.launch { repository.setSnowflakeMultiplier(value) }
    }

    fun onAmbientScaleChange(value: Float) {
        viewModelScope.launch { repository.setAmbientScale(value) }
    }

    fun onAmbientOpacityChange(value: Float) {
        viewModelScope.launch { repository.setAmbientOpacity(value) }
    }

    fun onAmbientRotationSpeedChange(value: Float) {
        viewModelScope.launch { repository.setAmbientRotationSpeed(value) }
    }

    fun onAmbientRotationDirectionChange(value: AmbientRotationDirection) {
        viewModelScope.launch { repository.setAmbientRotationDirection(value) }
    }

    fun onAmbientSwayChange(value: Float) {
        viewModelScope.launch { repository.setAmbientSway(value) }
    }

    fun onSnowflakeDropSpeedChange(value: Float) {
        viewModelScope.launch { repository.setSnowflakeDropSpeed(value) }
    }

    fun onSnowflakeStyleChange(value: SnowflakeStyle) {
        viewModelScope.launch { repository.setSnowflakeStyle(value) }
    }

    fun onHapticStrengthChange(value: HapticStrength) {
        viewModelScope.launch { repository.setHapticStrength(value) }
    }

    fun onAmbientFpsChange(value: Int) {
        viewModelScope.launch { repository.setAmbientFps(value) }
    }
}
