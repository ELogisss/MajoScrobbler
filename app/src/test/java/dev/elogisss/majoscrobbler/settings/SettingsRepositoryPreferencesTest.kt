package dev.elogisss.majoscrobbler.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.elogisss.majoscrobbler.security.ApiKeyCipher
import dev.elogisss.majoscrobbler.security.ApiKeyStore
import dev.elogisss.majoscrobbler.security.SecretKeyProvider
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsRepositoryPreferencesTest {
    private lateinit var repository: SettingsRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cipher = ApiKeyCipher(
            object : SecretKeyProvider {
                override fun getOrCreateKey() = SecretKeySpec(ByteArray(32) { 9 }, "AES")
            },
        )
        repository = SettingsRepository(context, ApiKeyStore(context, cipher))
        runBlocking {
            repository.setHomeTopPeriod("WEEK")
            repository.setScrobbleFraction(0.5)
            repository.setMinTrackDurationSeconds(30)
            repository.setChartPeriod("WEEK")
            repository.setChartEntity("ARTISTS")
            repository.setExternalImagesEnabled(false)
            ArtistSeparator.entries.forEach { repository.setArtistSeparator(it, true) }
        }
    }

    @Test
    fun defaultsMatchProductDecision() = runTest {
        assertEquals("WEEK", DEFAULT_HOME_TOP_PERIOD)
        assertEquals("WEEK", SettingsPreferences().homeTopPeriod)
        assertEquals(0.5, repository.scrobbleFraction.first(), 0.0001)
        assertEquals(30, repository.minTrackDurationSeconds.first())
        assertEquals("WEEK", repository.chartPeriod.first())
        assertEquals("ARTISTS", repository.chartEntity.first())
        assertEquals(false, repository.externalImagesEnabled.first())
        assertEquals(DEFAULT_DISABLED_METADATA_SOURCES, repository.metadataDisabledSources.first())
        assertEquals(
            DEFAULT_DISABLED_METADATA_SOURCES,
            repository.uiPreferences.first().metadataDisabledSources,
        )
        assertEquals(ArtistSeparators(), repository.artistSeparators.first())
        assertEquals(ArtistSeparators(), repository.uiPreferences.first().artistSeparators)
        val thresholds = repository.scrobbleThresholds()
        assertEquals(30_000L, thresholds.minimumTrackDurationMs)
        assertEquals(0.5, thresholds.fraction, 0.0001)
    }

    @Test
    fun artistSeparatorsArePersistedIndividually() = runTest {
        repository.setArtistSeparator(ArtistSeparator.AMPERSAND, false)
        repository.setArtistSeparator(ArtistSeparator.CROSS, false)

        val separators = repository.artistSeparators.first()
        assertEquals(true, separators.comma)
        assertEquals(false, separators.ampersand)
        assertEquals(true, separators.feat)
        assertEquals(false, separators.cross)
        assertEquals(separators, repository.uiPreferences.first().artistSeparators)
        assertEquals(separators, repository.currentArtistSeparators())
    }

    @Test
    fun scrobbleThresholdsReadFromSettings() = runTest {
        repository.setScrobbleFraction(0.8)
        repository.setMinTrackDurationSeconds(45)
        val thresholds = repository.scrobbleThresholds()
        assertEquals(45_000L, thresholds.minimumTrackDurationMs)
        assertEquals(0.8, thresholds.fraction, 0.0001)
        assertEquals(0.8, repository.scrobbleFraction.first(), 0.0001)
        assertEquals(45, repository.minTrackDurationSeconds.first())
    }

    @Test
    fun invalidValuesAreSanitized() = runTest {
        repository.setScrobbleFraction(0.0)
        assertEquals(0.05, repository.scrobbleFraction.first(), 0.0001)
        repository.setScrobbleFraction(Double.NaN)
        assertEquals(0.5, repository.scrobbleFraction.first(), 0.0001)
        repository.setMinTrackDurationSeconds(-10)
        assertEquals(0, repository.minTrackDurationSeconds.first())
        repository.setMinTrackDurationSeconds(99_999)
        assertEquals(3600, repository.minTrackDurationSeconds.first())
        repository.setChartPeriod("INVALIDO")
        assertEquals("WEEK", repository.chartPeriod.first())
        repository.setChartEntity("INVALIDO")
        assertEquals("ARTISTS", repository.chartEntity.first())
    }

    @Test
    fun metadataSourcesPersistOrderAndEnabledState() = runTest {
        repository.setMetadataFallbackEnabled(true)
        repository.setMetadataSourceOrder(listOf("DEEZER", "SPOTIFY"))
        repository.setMetadataDisabledSources(setOf("LASTFM", "NOPE"))

        assertEquals(
            listOf("MALOJA", "DEEZER", "SPOTIFY", "MUSICBRAINZ", "LASTFM"),
            repository.metadataSourceOrder.first(),
        )
        assertEquals(setOf("LASTFM"), repository.metadataDisabledSources.first())
        val preferences = repository.uiPreferences.first()
        assertEquals(
            listOf("MALOJA", "DEEZER", "SPOTIFY", "MUSICBRAINZ", "LASTFM"),
            preferences.metadataSourceOrder,
        )
        assertEquals(setOf("LASTFM"), preferences.metadataDisabledSources)
        assertEquals(
            true to listOf("DEEZER", "SPOTIFY", "MUSICBRAINZ"),
            repository.currentMetadataFallbackSelection(),
        )
        assertEquals(true, repository.currentMetadataMalojaEnabled())
        assertEquals(true, repository.currentMetadataMalojaFirst())

        repository.setMetadataSourceOrder(listOf("DEEZER", "MALOJA", "SPOTIFY"))
        assertEquals(
            listOf("DEEZER", "MALOJA", "SPOTIFY", "MUSICBRAINZ", "LASTFM"),
            repository.metadataSourceOrder.first(),
        )
        assertEquals(false, repository.currentMetadataMalojaFirst())

        repository.setMetadataDisabledSources(setOf("MALOJA"))
        assertEquals(false, repository.currentMetadataMalojaEnabled())

        repository.setMetadataSourceOrder(MetadataSourceNames)
        repository.setMetadataDisabledSources(emptySet())
        repository.setMetadataFallbackEnabled(false)
    }

    @Test
    fun legacySingleMetadataProviderMigratesToOrderedSources() {
        assertEquals(
            listOf("MALOJA", "LASTFM", "SPOTIFY", "MUSICBRAINZ", "DEEZER"),
            parseMetadataSourceOrder(null, "LASTFM"),
        )
        assertEquals(MetadataSourceNames, parseMetadataSourceOrder(null, null))
        assertEquals(
            listOf("MALOJA", "DEEZER", "MUSICBRAINZ", "SPOTIFY", "LASTFM"),
            parseMetadataSourceOrder("DEEZER, MUSICBRAINZ, DEEZER", null),
        )
        assertEquals(
            setOf("SPOTIFY"),
            parseMetadataDisabledSources(null, "LASTFM,DEEZER,MUSICBRAINZ", null),
        )
        assertEquals(emptySet<String>(), parseMetadataDisabledSources(null, null, null))
        assertEquals(emptySet<String>(), parseMetadataDisabledSources("", "LASTFM", null))
    }

    @Test
    fun externalImagesAreDisabledByDefaultAndCanBeEnabled() = runTest {
        assertEquals(false, repository.loadExternalImagesEnabled())
        repository.setExternalImagesEnabled(true)
        assertEquals(true, repository.externalImagesEnabled.first())
        assertEquals(true, repository.loadExternalImagesEnabled())
    }

    @Test
    fun ignoreRemotePlaybackIsEnabledByDefaultAndCanBeDisabled() = runTest {
        assertEquals(true, repository.loadIgnoreRemotePlayback())
        assertEquals(true, repository.uiPreferences.first().ignoreRemotePlayback)
        repository.setIgnoreRemotePlayback(false)
        assertEquals(false, repository.loadIgnoreRemotePlayback())
        assertEquals(false, repository.ignoreRemotePlayback.first())
        assertEquals(false, repository.uiPreferences.first().ignoreRemotePlayback)
    }

    @Test
    fun chartDefaultsPersist() = runTest {
        repository.setChartPeriod("YEAR")
        repository.setChartEntity("TRACKS")
        assertEquals("YEAR", repository.currentChartPeriod())
        assertEquals("TRACKS", repository.currentChartEntity())
        assertEquals("YEAR", repository.chartPeriod.first())
        assertEquals("TRACKS", repository.chartEntity.first())
    }

    @Test
    fun homeTopPeriodDefaultsToWeekAndPersistsIncludingToday() = runTest {
        assertEquals("WEEK", repository.homeTopPeriod.first())
        assertEquals("WEEK", repository.currentHomeTopPeriod())
        assertEquals("WEEK", repository.uiPreferences.first().homeTopPeriod)

        repository.setHomeTopPeriod("TODAY")
        assertEquals("TODAY", repository.homeTopPeriod.first())
        assertEquals("TODAY", repository.currentHomeTopPeriod())
        assertEquals("TODAY", repository.uiPreferences.first().homeTopPeriod)
        assertEquals("TODAY", sanitizeChartPeriod("TODAY"))

        repository.setHomeTopPeriod("INVALIDO")
        assertEquals("WEEK", repository.homeTopPeriod.first())
        assertEquals("WEEK", sanitizeChartPeriod(null))

        repository.setHomeTopPeriod("YEAR")
        assertEquals("YEAR", repository.homeTopPeriod.first())
    }

    @Test
    fun uiPreferencesExposeAllSettingsInOneObject() = runTest {
        repository.setHomeTopPeriod("MONTH")
        repository.setHomePulsePeriod("YEAR")
        repository.setChartPeriod("MONTH")
        repository.setChartEntity("TRACKS")
        repository.setExternalImagesEnabled(true)
        repository.setScrobbleFraction(0.8)
        repository.setMinTrackDurationSeconds(45)
        repository.setIgnoreRemotePlayback(false)

        val preferences = repository.uiPreferences.first()

        assertEquals("MONTH", preferences.homeTopPeriod)
        assertEquals("YEAR", preferences.homePulsePeriod)
        assertEquals("MONTH", preferences.chartPeriod)
        assertEquals("TRACKS", preferences.chartEntity)
        assertEquals(true, preferences.externalImagesEnabled)
        assertEquals(0.8, preferences.scrobbleFraction, 0.0001)
        assertEquals(45, preferences.minTrackDurationSeconds)
        assertEquals(false, preferences.ignoreRemotePlayback)
    }

    @Test
    fun uiPreferencesSanitizeInvalidStoredValues() = runTest {
        repository.setChartPeriod("INVALIDO")
        repository.setChartEntity("INVALIDO")
        repository.setScrobbleFraction(0.0)
        repository.setMinTrackDurationSeconds(-5)

        val preferences = repository.uiPreferences.first()

        assertEquals("WEEK", preferences.chartPeriod)
        assertEquals("ARTISTS", preferences.chartEntity)
        assertEquals(0.05, preferences.scrobbleFraction, 0.0001)
        assertEquals(0, preferences.minTrackDurationSeconds)
    }
}
