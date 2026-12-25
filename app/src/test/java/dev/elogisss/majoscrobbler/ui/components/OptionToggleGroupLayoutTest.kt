package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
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
class OptionToggleGroupLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun textScalePresetsFitInOneRowInsideAppearanceCard() {
        val labels = listOf("Pequeño", "Recomendado", "Grande")
        composeRule.setContent {
            MajoScrobblerTheme {
                Box(modifier = Modifier.width(280.dp)) {
                    OptionToggleGroup(
                        labels = labels,
                        selectedIndex = 1,
                        onSelect = {},
                        compact = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val bounds = labels.map { label ->
            composeRule.onNodeWithText(label).getUnclippedBoundsInRoot()
        }
        assertEquals(bounds[0].top.value, bounds[1].top.value, 1f)
        assertEquals(bounds[0].top.value, bounds[2].top.value, 1f)
        assertTrue(bounds.last().right.value <= 280.5f)
    }
}
