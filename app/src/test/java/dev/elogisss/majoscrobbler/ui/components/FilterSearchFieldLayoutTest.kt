package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.elogisss.majoscrobbler.maloja.Album
import dev.elogisss.majoscrobbler.maloja.SearchAlbum
import dev.elogisss.majoscrobbler.maloja.SearchArtist
import dev.elogisss.majoscrobbler.maloja.SearchResponse
import dev.elogisss.majoscrobbler.maloja.SearchTrack
import dev.elogisss.majoscrobbler.maloja.Track
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
import dev.elogisss.majoscrobbler.ui.viewer.ViewerSection
import dev.elogisss.majoscrobbler.viewer.EntityFilter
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
class FilterSearchFieldLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun activeFilterAppearsAsInputChipInsideFieldAndClears() {
        var cleared = 0
        composeRule.setContent {
            MajoScrobblerTheme {
                FilterSearchField(
                    query = "",
                    onQueryChange = {},
                    filter = EntityFilter.Artist("Ado"),
                    onClearFilter = { cleared += 1 },
                    onSelectSuggestion = {},
                    searchSection = null,
                    placeholder = "Filtrar historial",
                )
            }
        }
        composeRule.onNodeWithText("Artista: Ado").assertExists()
        composeRule.onNodeWithContentDescription("Quitar filtro").performClick()
        composeRule.waitForIdle()
        assertEquals(1, cleared)
    }

    @Test
    fun typingShowsServerSuggestionsAndSelectingAppliesEntityFilter() {
        var selected: EntityFilter? = null
        val response = SearchResponse(
            artists = listOf(SearchArtist(artist = "Ado")),
            tracks = listOf(SearchTrack(track = Track(artists = listOf("Ado"), title = "Useeewa"))),
            albums = listOf(SearchAlbum(album = Album(artists = listOf("Ado"), albumtitle = "Álbum"))),
        )
        composeRule.setContent {
            MajoScrobblerTheme {
                FilterSearchField(
                    query = "Ado",
                    onQueryChange = {},
                    filter = null,
                    onClearFilter = {},
                    onSelectSuggestion = { selected = it },
                    searchSection = ViewerSection(data = response),
                    placeholder = "Filtrar historial",
                )
            }
        }
        composeRule.onNodeWithText("Useeewa").assertExists()
        composeRule.onNodeWithText("Álbum").assertExists()
        composeRule.onNodeWithText("Useeewa").performClick()
        composeRule.waitForIdle()
        assertEquals(EntityFilter.Track(listOf("Ado"), "Useeewa"), selected)
    }
}
