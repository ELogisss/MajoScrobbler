package dev.elogisss.majoscrobbler.ui.detail

import android.app.Application
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.data.MajoScrobblerDatabase
import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import dev.elogisss.majoscrobbler.security.AdminEntityService
import dev.elogisss.majoscrobbler.security.AdminSessionManager
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartPeriod
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.ViewerCache
import dev.elogisss.majoscrobbler.viewer.ViewerImageRepository
import dev.elogisss.majoscrobbler.viewer.ViewerRepository
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DetailSectionLinksTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var application: Application
    private lateinit var database: MajoScrobblerDatabase
    private lateinit var repository: ViewerRepository
    private lateinit var imageRepository: ViewerImageRepository
    private lateinit var extras: FakeDetailExtrasRepository
    private lateinit var admin: AdminEntityService
    private val fixedToday = LocalDate.of(2026, 12, 25)

    @Before
    fun setUp() {
        application = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(application, MajoScrobblerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        val gateway = FakeDetailGateway()
        val cache = ViewerCache(database.cachedResponseDao(), clock = { 1_700_000_000_000L })
        repository = ViewerRepository(cache, { gateway })
        imageRepository = ViewerImageRepository(
            cache = cache,
            gatewayProvider = { gateway },
            baseUrlProvider = { TEST_SERVER },
            clock = { 1_700_000_000_000L },
        )
        extras = FakeDetailExtrasRepository()
        admin = AdminEntityService(
            sessionManager = AdminSessionManager(
                loadPassword = { null },
                savePassword = {},
                clearPassword = {},
                login = { MalojaResult.Success(AdminSession(token = "token")) },
            ),
            gatewayProvider = { null },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun artistSectionHeadersOpenFilteredCharts() {
        val opened = mutableListOf<ChartsFilterRequest>()
        val viewModel = ArtistDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(mapOf("artist" to "Sigur Rós")),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            today = { fixedToday },
        )
        composeRule.setContent {
            MajoScrobblerTheme {
                ArtistDetailScreen(
                    onBack = {},
                    onOpenArtist = {},
                    onOpenChartsFiltered = { opened += it },
                    viewModel = viewModel,
                )
            }
        }
        waitForDetails(viewModel)

        composeRule.onNodeWithContentDescription("Abrir Álbumes")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Abrir Top canciones")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        val filter = EntityFilter.Artist("Sigur Rós")
        assertEquals(
            listOf(
                ChartsFilterRequest(ChartEntity.ALBUMS, filter, ChartPeriod.ALL),
                ChartsFilterRequest(ChartEntity.TRACKS, filter, ChartPeriod.ALL),
            ),
            opened,
        )
    }

    @Test
    fun albumTopTracksHeaderOpensFilteredCharts() {
        val opened = mutableListOf<ChartsFilterRequest>()
        val viewModel = AlbumDetailViewModel(
            application = application,
            savedStateHandle = SavedStateHandle(
                mapOf("albumArtists" to "Sigur Rós", "albumTitle" to "Álbum"),
            ),
            repository = repository,
            imageRepository = imageRepository,
            entityAdmin = admin,
            extrasRepository = extras,
            today = { fixedToday },
        )
        composeRule.setContent {
            MajoScrobblerTheme {
                AlbumDetailScreen(
                    onBack = {},
                    onOpenArtist = {},
                    onOpenChartsFiltered = { opened += it },
                    viewModel = viewModel,
                )
            }
        }
        composeRule.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            val state = viewModel.uiState.value
            state.section.data != null &&
                state.extras.topTracks.data != null &&
                state.extras.pulse.data != null
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Abrir Top canciones")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                ChartsFilterRequest(
                    ChartEntity.TRACKS,
                    EntityFilter.Album(artists = listOf("Sigur Rós"), title = "Álbum"),
                    ChartPeriod.ALL,
                ),
            ),
            opened,
        )
    }

    private fun waitForDetails(viewModel: ArtistDetailViewModel) {
        composeRule.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            val state = viewModel.uiState.value
            state.section.data != null &&
                state.extras.albums.data != null &&
                state.extras.topTracks.data != null &&
                state.extras.pulse.data != null
        }
        composeRule.waitForIdle()
    }
}
