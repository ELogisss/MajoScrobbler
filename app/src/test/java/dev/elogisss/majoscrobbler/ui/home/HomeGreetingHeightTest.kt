package dev.elogisss.majoscrobbler.ui.home

import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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
class HomeGreetingHeightTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun greetingKeepsTwoLineHeightWhenPhraseChangesBetweenOneAndTwoLines() {
        var text by mutableStateOf("Corta")
        composeRule.setContent {
            MajoScrobblerTheme {
                AnimatedHomeGreeting(
                    text = text,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    modifier = Modifier.width(180.dp).testTag("greeting"),
                )
            }
        }
        composeRule.waitForIdle()
        val oneLineHeight = composeRule.onNodeWithTag("greeting").fetchSemanticsNode().size.height
        assertTrue(oneLineHeight > 0)

        text = "Una frase bastante más larga que ocupa dos líneas"
        composeRule.waitForIdle()
        val twoLineHeight = composeRule.onNodeWithTag("greeting").fetchSemanticsNode().size.height
        assertEquals(oneLineHeight, twoLineHeight)
    }
}
