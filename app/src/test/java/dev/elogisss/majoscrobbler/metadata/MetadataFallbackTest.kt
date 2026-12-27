package dev.elogisss.majoscrobbler.metadata

import dev.elogisss.majoscrobbler.viewer.ImageResolution
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetadataFallbackTest {
    @Test
    fun parsesMusicBrainzReleaseId() {
        val body = """{"releases":[{"id":"0f2d7c1e-1234-4abc-9def-1234567890ab","title":"XSCAPE"}]}"""
        assertEquals(
            "0f2d7c1e-1234-4abc-9def-1234567890ab",
            parseMusicBrainzReleaseId(body),
        )
        assertNull(parseMusicBrainzReleaseId("""{"releases":[]}"""))
        assertNull(parseMusicBrainzReleaseId("not json"))
    }

    @Test
    fun parsesCoverArtFrontThumbnail() {
        val body = """
            {
              "images": [
                {
                  "front": false,
                  "thumbnails": {"large": "https://archive.org/back.jpg"}
                },
                {
                  "front": true,
                  "thumbnails": {"large": "https://archive.org/front.jpg"},
                  "image": "https://archive.org/original.jpg"
                }
              ]
            }
        """.trimIndent()
        assertEquals("https://archive.org/front.jpg", parseCoverArtFrontUrl(body))
        assertNull(parseCoverArtFrontUrl("""{"images":[{"front":true,"image":"http://insecure"}]}"""))
    }

    @Test
    fun parsesLastFmLargestHttpsImage() {
        val body = """
            {
              "album": {
                "image": [
                  {"#text": "https://img/small.jpg", "size": "small"},
                  {"#text": "https://img/large.jpg", "size": "extralarge"},
                  {"#text": "", "size": "mega"}
                ]
              }
            }
        """.trimIndent()
        assertEquals("https://img/large.jpg", parseLastFmImageUrl(body))
        assertNull(parseLastFmImageUrl("""{"error": 6}"""))
    }

    @Test
    fun disabledFallbackDoesNotRequestNetwork() = runTest {
        val repository = RemoteMetadataFallbackRepository(
            client = OkHttpClient(),
            configProvider = { MetadataFallbackConfig(enabled = false) },
        )
        assertNull(repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE"))
    }

    @Test
    fun lastFmWithoutKeyIsSkipped() = runTest {
        val repository = RemoteMetadataFallbackRepository(
            client = OkHttpClient(),
            configProvider = {
                MetadataFallbackConfig(
                    enabled = true,
                    provider = MetadataProvider.LASTFM,
                    lastfmApiKey = "",
                )
            },
        )
        assertNull(repository.resolveAlbumImage(listOf("Michael Jackson"), "XSCAPE"))
    }

    @Test
    fun escapeQueryRemovesQuotesAndBackslashes() {
        assertEquals("AC/DC", RemoteMetadataFallbackRepository.escapeQuery("\\AC/DC\""))
    }
}
