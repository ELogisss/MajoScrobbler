package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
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
            composeRule.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        assertEquals(bounds[0].top.value, bounds[1].top.value, 1f)
        assertEquals(bounds[0].top.value, bounds[2].top.value, 1f)
        assertTrue(bounds.last().right.value <= 280.5f)
    }

    @Test
    fun historyFivePeriodsStayInOneRowAt360And130Percent() {
        val labels = listOf("Día", "Semana", "Mes", "Año", "Todo")
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 1.3f),
            ) {
                MajoScrobblerTheme {
                    Box(modifier = Modifier.width(280.dp)) {
                        OptionToggleGroup(
                            labels = labels,
                            selectedIndex = 4,
                            onSelect = {},
                            compact = true,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bounds = labels.map { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        bounds.drop(1).forEach { bound ->
            assertEquals(bounds.first().top.value, bound.top.value, 1f)
        }
        labels.forEach { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                    val results = mutableListOf<TextLayoutResult>()
                    action(results)
                    val result = results.first()
                    assertTrue(
                        "El texto $label no debe cortarse: lineW=${result.getLineRight(0) - result.getLineLeft(0)} w=${result.size.width} didH=${result.didOverflowHeight}",
                        result.getLineRight(0) - result.getLineLeft(0) <= result.size.width + 1.5f &&
                            !result.didOverflowHeight,
                    )
                }
        }
        assertTrue(bounds.last().right.value <= 280.5f)
    }

    @Test
    fun chartsEntitiesStayInOneRowAt360And130Percent() {
        val labels = listOf("Artistas", "Álbumes", "Canciones")
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 1.3f),
            ) {
                MajoScrobblerTheme {
                    Box(modifier = Modifier.width(280.dp)) {
                        OptionToggleGroup(
                            labels = labels,
                            selectedIndex = 0,
                            onSelect = {},
                            icons = listOf(
                                Icons.Filled.Person,
                                Icons.Filled.Album,
                                Icons.Filled.MusicNote,
                            ),
                            compact = true,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bounds = labels.map { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
        }
        bounds.drop(1).forEach { bound ->
            assertEquals(bounds.first().top.value, bound.top.value, 1f)
        }
        labels.forEach { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                    val results = mutableListOf<TextLayoutResult>()
                    action(results)
                    val result = results.first()
                    assertTrue(
                        "El texto $label no debe cortarse: lineW=${result.getLineRight(0) - result.getLineLeft(0)} w=${result.size.width}",
                        result.getLineRight(0) - result.getLineLeft(0) <= result.size.width + 1.5f,
                    )
                }
        }
        assertTrue(bounds.last().right.value <= 280.5f)
    }

    @Test
    fun detailFourPeriodsStayInOneRowAt360And130Percent() {
        val labels = listOf("Días", "Semanas", "Meses", "Años")
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 1.3f),
            ) {
                MajoScrobblerTheme {
                    Box(modifier = Modifier.width(280.dp)) {
                        OptionToggleGroup(
                            labels = labels,
                            selectedIndex = 0,
                            onSelect = {},
                            compact = true,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val bounds = labels.map { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true).getUnclippedBoundsInRoot()
        }
        bounds.drop(1).forEach { bound ->
            assertEquals(bounds.first().top.value, bound.top.value, 1f)
        }
        labels.forEach { label ->
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                    val results = mutableListOf<TextLayoutResult>()
                    action(results)
                    val result = results.first()
                    assertTrue(
                        "El texto $label no debe cortarse: lineW=${result.getLineRight(0) - result.getLineLeft(0)} w=${result.size.width} didH=${result.didOverflowHeight}",
                        result.getLineRight(0) - result.getLineLeft(0) <= result.size.width + 1.5f &&
                            !result.didOverflowHeight,
                    )
                }
        }
        assertTrue(bounds.last().right.value <= 280.5f)
    }
}
