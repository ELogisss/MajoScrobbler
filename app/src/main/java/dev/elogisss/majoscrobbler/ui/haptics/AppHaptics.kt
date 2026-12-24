package dev.elogisss.majoscrobbler.ui.haptics

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.platform.LocalView
import dev.elogisss.majoscrobbler.appearance.HapticStrength
import kotlinx.coroutines.launch

/** Ajuste activo de vibración; se publica desde el tema para todos los componentes. */
val LocalHapticStrength = compositionLocalOf { HapticStrength.SUBTLE }

/** Intensidad lógica que pide cada interacción (los botones usan LIGHT). */
enum class HapticLevel { LIGHT, STRONG }

/**
 * Constante de plataforma usada para cada ajuste. NONE devuelve null (no se llama nunca al
 * sistema, ni siquiera vibrar por ajustes de vista); SUBTLE y NORMAL usan constantes distintas
 * para que se noten diferentes en un dispositivo real.
 */
fun hapticConstantFor(strength: HapticStrength, level: HapticLevel): Int? = when (strength) {
    HapticStrength.NONE -> null
    HapticStrength.SUBTLE -> when (level) {
        HapticLevel.LIGHT -> HapticFeedbackConstants.KEYBOARD_TAP
        HapticLevel.STRONG -> HapticFeedbackConstants.VIRTUAL_KEY
    }

    HapticStrength.NORMAL -> when (level) {
        HapticLevel.LIGHT -> HapticFeedbackConstants.CONTEXT_CLICK
        HapticLevel.STRONG -> HapticFeedbackConstants.LONG_PRESS
    }
}

/** Único helper de háptica de la app: respeta el ajuste y evita disparos duplicados seguidos. */
class AppHaptics(
    val strength: HapticStrength,
    private val perform: (Int) -> Unit,
) {
    private var lastAtMs: Long = Long.MIN_VALUE

    fun light() = performLevel(HapticLevel.LIGHT)

    fun strong() = performLevel(HapticLevel.STRONG)

    private fun performLevel(level: HapticLevel) {
        val constant = hapticConstantFor(strength, level) ?: return
        val now = SystemClock.uptimeMillis()
        if (lastAtMs != Long.MIN_VALUE && now - lastAtMs < MIN_REPEAT_GAP_MS) return
        lastAtMs = now
        perform(constant)
    }

    private companion object {
        const val MIN_REPEAT_GAP_MS = 24L
    }
}

@Composable
fun rememberAppHaptics(): AppHaptics {
    val strength = LocalHapticStrength.current
    val view = LocalView.current
    return remember(strength, view) {
        AppHaptics(strength) { constant -> view.performHapticFeedback(constant) }
    }
}

/** Adapta el `HapticFeedback` de Compose al helper (por si un componente interno lo invoca). */
class AppHapticFeedback(private val haptics: AppHaptics) : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        when (hapticFeedbackType) {
            HapticFeedbackType.LongPress -> haptics.strong()
            else -> haptics.light()
        }
    }
}

/**
 * Envuelve la indicación (ripple) para vibrar ligero en cada pulsación de botones, filas,
 * switches, opciones y pestañas sin tener que añadir llamadas manuales en cada pantalla.
 */
class HapticIndication(
    private val delegate: Indication,
    private val haptics: AppHaptics,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        HapticIndicationNode(interactionSource, delegate, haptics)

    override fun equals(other: Any?): Boolean =
        other is HapticIndication && other.delegate == delegate && other.haptics === haptics

    override fun hashCode(): Int = 31 * delegate.hashCode() + haptics.hashCode()
}

private class HapticIndicationNode(
    private val interactionSource: InteractionSource,
    delegate: Indication,
    private val haptics: AppHaptics,
) : DelegatingNode() {
    init {
        (delegate as? IndicationNodeFactory)?.let { factory ->
            delegate(factory.create(interactionSource))
        }
    }

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                if (interaction is PressInteraction.Press) {
                    haptics.light()
                }
            }
        }
    }
}
