package dev.elogisss.majoscrobbler.ui.settings

import dev.elogisss.majoscrobbler.metadata.MetadataProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class MetadataSourcesLayoutTest {
    private val order = listOf("MALOJA", "SPOTIFY", "MUSICBRAINZ", "LASTFM", "DEEZER")

    private fun layout(
        disabled: Set<String> = emptySet(),
        external: Boolean = true,
        credentials: Boolean = false,
    ) = metadataSourcesLayout(order, disabled, external, credentials, credentials)

    @Test
    fun unconfiguredSourcesLeaveTheList() {
        val result = layout()
        assertEquals(listOf("MALOJA", "MUSICBRAINZ", "DEEZER"), result.rows.map { it.storage })
        assertEquals(listOf(MetadataProvider.SPOTIFY, MetadataProvider.LASTFM), result.missing)
        assertEquals(listOf(1, 2, 3), result.rows.map { it.position })
    }

    @Test
    fun masterOffPausesOnlyThirdParties() {
        val rows = layout(external = false).rows
        assertEquals(
            listOf(
                MetadataSourceRole.FIRST,
                MetadataSourceRole.PAUSED,
                MetadataSourceRole.PAUSED,
            ),
            rows.map { it.role },
        )
    }

    @Test
    fun malojaCanBeDisabledOnItsOwn() {
        val rows = layout(disabled = setOf("MALOJA")).rows
        assertEquals(MetadataSourceRole.DISABLED, rows[0].role)
        assertEquals(MetadataSourceRole.FIRST, rows[1].role)
    }

    @Test
    fun movingSkipsHiddenSources() {
        val rows = layout().rows
        assertEquals(2, metadataMoveOffset(order, rows, "MALOJA", 1))
        assertEquals(-2, metadataMoveOffset(order, rows, "DEEZER", -1))
        assertEquals(0, metadataMoveOffset(order, rows, "MALOJA", -1))
    }
}
