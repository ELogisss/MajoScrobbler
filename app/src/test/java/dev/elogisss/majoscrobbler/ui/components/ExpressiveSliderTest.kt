package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.height
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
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
class ExpressiveSliderTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun resetButtonSlotDoesNotChangeCardHeight() {
        composeRule.mainClock.autoAdvance = true
        var value by mutableFloatStateOf(0.5f)
        composeRule.setContent {
            MajoScrobblerTheme {
                ExpressiveSlider(
                    value = value,
                    valueRange = 0f..1f,
                    steps = 9,
                    valueText = { "%.2f".format(it) },
                    onValueChange = { value = it },
                    modifier = Modifier.testTag("sliderCard"),
                    defaultValue = 0.5f,
                )
            }
        }
        composeRule.waitForIdle()
        val withoutReset = composeRule.onNodeWithTag("sliderCard")
            .getUnclippedBoundsInRoot().height.value
        value = 0.8f
        composeRule.waitForIdle()
        val withReset = composeRule.onNodeWithTag("sliderCard")
            .getUnclippedBoundsInRoot().height.value
        assertEquals(withoutReset, withReset, 0.5f)
    }

    @Test
    fun dragDoesNotCommitUntilReleaseOrOneSecondStable() {
        composeRule.mainClock.autoAdvance = false
        val commits = mutableListOf<Float>()
        var value by mutableFloatStateOf(0.5f)
        composeRule.setContent {
            MajoScrobblerTheme {
                ExpressiveSlider(
                    value = value,
                    valueRange = 0f..1f,
                    steps = 9,
                    valueText = { "%.2f".format(it) },
                    onValueChange = {
                        value = it
                        commits += it
                    },
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        val slider = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress),
        )

        slider.performTouchInput {
            down(center)
            moveBy(Offset(width * 0.25f, 0f), delayMillis = 50)
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(400)
        assertTrue("No debe aplicar el valor durante el arrastre", commits.isEmpty())

        // Si el dedo se queda quieto un segundo, se aplica aunque siga pulsado.
        composeRule.mainClock.advanceTimeBy(700)
        assertTrue("Debe aplicar tras 1 s estable", commits.isNotEmpty())
        val afterDebounce = commits.size

        slider.performTouchInput { up() }
        composeRule.mainClock.advanceTimeByFrame()
        // Al soltar no duplica el commit ya aplicado.
        assertTrue(commits.size == afterDebounce)
    }
}
