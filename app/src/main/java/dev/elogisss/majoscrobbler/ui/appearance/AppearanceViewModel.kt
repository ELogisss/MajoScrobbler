package dev.elogisss.majoscrobbler.ui.appearance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.appearance.AmbientBackground
import dev.elogisss.majoscrobbler.appearance.AmbientRotationDirection
import dev.elogisss.majoscrobbler.appearance.AmbientSpeed
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.ColorThemeState
import dev.elogisss.majoscrobbler.appearance.CustomContrast
import dev.elogisss.majoscrobbler.appearance.CustomPalette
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
import dev.elogisss.majoscrobbler.appearance.commitRandomPreview
import dev.elogisss.majoscrobbler.appearance.isRandomPreview
import dev.elogisss.majoscrobbler.appearance.randomColorTheme
import dev.elogisss.majoscrobbler.appearance.selectBrand
import dev.elogisss.majoscrobbler.appearance.selectCustom
import dev.elogisss.majoscrobbler.appearance.selectDynamic
import dev.elogisss.majoscrobbler.appearance.selectPalette
import dev.elogisss.majoscrobbler.appearance.toColorThemeState
import dev.elogisss.majoscrobbler.appearance.withActiveCustomColor
import dev.elogisss.majoscrobbler.appearance.withContrast
import dev.elogisss.majoscrobbler.appearance.withPaletteStyle
import dev.elogisss.majoscrobbler.appearance.withRandomTheme
import dev.elogisss.majoscrobbler.appearance.withThemeMode
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ColorThemeHistoryState(
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
)

class AppearanceViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as MajoScrobblerApp).container.appearanceRepository
    private val historyManager = ColorThemeHistory(limit = 50)
    private val editMutex = Mutex()
    private val _history = MutableStateFlow(ColorThemeHistoryState())
    val history: StateFlow<ColorThemeHistoryState> = _history.asStateFlow()

    val options: StateFlow<AppearanceOptions> = repository.options
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppearanceOptions())

    private fun mutateColorTheme(transform: (ColorThemeState) -> ColorThemeState) {
        viewModelScope.launch {
            editMutex.withLock {
                var before: ColorThemeState? = null
                var after: ColorThemeState? = null
                repository.editColorTheme { current ->
                    before = current
                    val next = transform(current)
                    after = next
                    next
                }
                val previous = before
                val updated = after
                if (previous != null && updated != null && historyManager.record(previous, updated)) {
                    publishHistory()
                }
            }
        }
    }

    private fun publishHistory() {
        _history.value = ColorThemeHistoryState(
            canUndo = historyManager.canUndo,
            canRedo = historyManager.canRedo,
        )
    }

    private fun stepHistory(undo: Boolean) {
        viewModelScope.launch {
            editMutex.withLock {
                val current = repository.current().toColorThemeState()
                val target = if (undo) historyManager.undo(current) else historyManager.redo(current)
                if (target != null) {
                    repository.setColorThemeState(target)
                    publishHistory()
                }
            }
        }
    }

    fun undo() = stepHistory(undo = true)

    fun redo() = stepHistory(undo = false)

    fun onThemeModeChange(value: ThemeMode) {
        mutateColorTheme { it.withThemeMode(value) }
    }

    fun onSelectDynamic() {
        mutateColorTheme { it.selectDynamic() }
    }

    fun onSelectBrand() {
        mutateColorTheme { it.selectBrand() }
    }

    fun onSelectPalette(palette: CustomPalette) {
        mutateColorTheme { it.selectPalette(palette) }
    }

    fun onSelectCustom() {
        mutateColorTheme { it.selectCustom() }
    }

    fun onCustomColorChange(value: Int) {
        mutateColorTheme { it.withActiveCustomColor(value) }
    }

    fun onCustomColorEdited(value: Int) {
        mutateColorTheme { it.selectCustom().withActiveCustomColor(value) }
    }

    fun onRandomColorEdited(value: Int) {
        mutateColorTheme { state ->
            if (state.isRandomPreview) state.withActiveCustomColor(value) else state
        }
    }

    fun onCustomPaletteStyleChange(value: CustomPaletteStyle) {
        mutateColorTheme { it.withPaletteStyle(value) }
    }

    fun onCustomContrastChange(value: CustomContrast) {
        mutateColorTheme { it.withContrast(value) }
    }

    fun onRandomTheme() {
        mutateColorTheme { state ->
            val choice = randomColorTheme(Random.Default)
            state.withRandomTheme(choice.seedArgb, choice.paletteStyle, choice.contrast)
        }
    }

    /** Al salir de Color y tema, un Aleatorio aún marcado reemplaza la configuración propia. */
    fun onLeaveColorTheme() {
        viewModelScope.launch {
            editMutex.withLock {
                val current = repository.current().toColorThemeState()
                if (current.randomPreview) {
                    repository.setColorThemeState(current.commitRandomPreview())
                }
            }
        }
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
