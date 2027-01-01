package dev.elogisss.majoscrobbler.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.height
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeCountsInteractionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun countersAreButtonsNotToggles() {
        composeRule.setContent {
            MajoScrobblerTheme {
                ScrobbleCountsCard(
                    counts = ChartPeriod.entries.associateWith { 3 },
                    loading = false,
                    onOpenHistory = {},
                )
            }
        }
        composeRule.onNodeWithText("Hoy").assert(
            SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState),
        )
        composeRule.onNodeWithText("Hoy").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
        )
    }

    @Test
    fun loadingIndicatorDoesNotGrowCard() {
        var loading by mutableStateOf(false)
        composeRule.setContent {
            MajoScrobblerTheme {
                Box(modifier = Modifier.testTag("card")) {
                    ScrobbleCountsCard(
                        counts = emptyMap(),
                        loading = loading,
                        onOpenHistory = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val idleHeight = composeRule.onNodeWithTag("card").getUnclippedBoundsInRoot().height.value
        loading = true
        composeRule.waitForIdle()
        val loadingHeight = composeRule.onNodeWithTag("card").getUnclippedBoundsInRoot().height.value
        assertEquals(idleHeight, loadingHeight, 0.5f)
    }
}
