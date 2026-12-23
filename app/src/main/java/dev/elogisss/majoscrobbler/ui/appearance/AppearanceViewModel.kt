package dev.elogisss.majoscrobbler.ui.appearance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorMode
import dev.elogisss.majoscrobbler.appearance.DensityLevel
import dev.elogisss.majoscrobbler.appearance.FestiveMode
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.NavBarStyle
import dev.elogisss.majoscrobbler.appearance.NavBarTone
import dev.elogisss.majoscrobbler.appearance.ShapeIntensity
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.appearance.TextSize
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

    fun onThemeModeChange(value: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(value) }
    }

    fun onShapeIntensityChange(value: ShapeIntensity) {
        viewModelScope.launch { repository.setShapeIntensity(value) }
    }

    fun onDensityChange(value: DensityLevel) {
        viewModelScope.launch { repository.setDensity(value) }
    }

    fun onTextSizeChange(value: TextSize) {
        viewModelScope.launch { repository.setTextSize(value) }
    }

    fun onMotionStyleChange(value: MotionStyle) {
        viewModelScope.launch { repository.setMotionStyle(value) }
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
}
