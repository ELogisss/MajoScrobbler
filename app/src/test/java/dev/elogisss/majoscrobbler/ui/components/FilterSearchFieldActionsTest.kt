package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ViewerError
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
class FilterSearchFieldActionsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun errorShowsRetryButtonThatCallsOnRetry() {
        var retries = 0
        composeRule.setContent {
            MajoScrobblerTheme {
                FilterSearchField(
                    query = "Ado",
                    onQueryChange = {},
                    filter = null,
                    onClearFilter = {},
                    onSelectSuggestion = {},
                    searchSection = ViewerSection(error = ViewerError.Network),
                    placeholder = "Filtrar historial",
                    onRetry = { retries += 1 },
                )
            }
        }
        composeRule.onNodeWithText("Reintentar").performClick()
        composeRule.waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun sharedSearchFieldShowsClearButtonAndClearsQuery() {
        var query by mutableStateOf("Ado")
        composeRule.setContent {
            MajoScrobblerTheme {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Buscar",
                )
            }
        }
        composeRule.onNodeWithContentDescription("Quitar filtro").performClick()
        composeRule.waitForIdle()
        assertEquals("", query)
    }

    @Test
    fun chipWithoutClearIsNotInteractive() {
        composeRule.setContent {
            MajoScrobblerTheme {
                ActiveFilterChip(
                    filter = EntityFilter.Artist("Ado"),
                    onClear = null,
                )
            }
        }
        composeRule.onNodeWithText("Artista: Ado").assert(
            SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick),
        )
    }

    @Test
    fun filterFieldWithLockedFilterHidesRemoveButton() {
        composeRule.setContent {
            MajoScrobblerTheme {
                FilterSearchField(
                    query = "",
                    onQueryChange = {},
                    filter = EntityFilter.Artist("Ado"),
                    onClearFilter = null,
                    onSelectSuggestion = {},
                    searchSection = null,
                    placeholder = "Filtrar historial",
                )
            }
        }
        composeRule.onNodeWithText("Artista: Ado").assertExists()
        composeRule.onNodeWithContentDescription("Quitar filtro").assertDoesNotExist()
    }

    @Test
    fun chipWithClearOnlyClearsFromCloseButton() {
        var cleared = 0
        composeRule.setContent {
            MajoScrobblerTheme {
                ActiveFilterChip(
                    filter = EntityFilter.Artist("Ado"),
                    onClear = { cleared += 1 },
                )
            }
        }
        composeRule.onNodeWithText("Artista: Ado").performTouchInput { click() }
        composeRule.waitForIdle()
        assertEquals(0, cleared)
        composeRule.onNodeWithContentDescription("Quitar filtro").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cleared)
    }
}
