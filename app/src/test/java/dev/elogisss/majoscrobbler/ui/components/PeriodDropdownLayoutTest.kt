package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Today
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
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
class PeriodDropdownLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun threeCompactDropdownsFitInOneRowAt360And130Percent() {
        val labels = listOf("Todo", "Trimestral", "Serie larga")
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 1.3f),
            ) {
                MajoScrobblerTheme {
                    Box(modifier = Modifier.width(280.dp)) {
                        Row(
                            modifier = Modifier.width(280.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            labels.forEach { label ->
                                PeriodDropdown(
                                    options = listOf(
                                        PeriodOption(label, label, Icons.Filled.Today),
                                    ),
                                    selected = label,
                                    onSelect = {},
                                    modifier = Modifier.weight(1f),
                                    compact = true,
                                    contentDescription = label,
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bounds = labels.map { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
        }
        labels.forEach { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                    val results = mutableListOf<TextLayoutResult>()
                    action(results)
                    assertTrue(
                        "El texto $label no debe cortarse: w=${results.first().size.width} textW=${results.first().multiParagraph.width} max=${results.first().multiParagraph.maxIntrinsicWidth}",
                        !results.first().hasVisualOverflow,
                    )
                }
        }
        bounds.drop(1).forEach { bound ->
            assertEquals(bounds.first().top.value, bound.top.value, 1f)
        }
        bounds.forEach { bound ->
            assertTrue(bound.left.value >= -0.5f)
            assertTrue(bound.right.value <= 280.5f)
        }
    }
}
