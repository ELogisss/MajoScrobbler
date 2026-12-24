package dev.elogisss.majoscrobbler.ui.detail

import java.net.URLEncoder

/** Rutas y codificación de argumentos para las fichas de H3b. */
object DetailRoutes {
    const val ARTIST = "artist?artist={artist}"
    const val TRACK = "track?artists={artists}&title={title}"
    const val ALBUM = "album?albumArtists={albumArtists}&albumTitle={albumTitle}"

    private const val ARTISTS_DELIMITER = "\u001F"

    fun artist(artist: String): String =
        "artist?artist=${encode(artist)}"

    fun track(artists: List<String>, title: String): String =
        "track?artists=${encode(formatArtists(artists))}&title=${encode(title)}"

    fun album(artists: List<String>, title: String): String =
        "album?albumArtists=${encode(formatArtists(artists))}&albumTitle=${encode(title)}"

    fun formatArtists(artists: List<String>): String =
        artists.joinToString(ARTISTS_DELIMITER)

    fun parseArtists(value: String): List<String> =
        if (value.isBlank()) {
            emptyList()
        } else {
            value.split(ARTISTS_DELIMITER).filter { it.isNotBlank() }
        }

    /** Un artista por línea: conserva comas dentro del nombre al fusionar canciones o álbumes. */
    fun parseArtistLines(value: String): List<String> =
        value.split('\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun formatArtistLines(artists: List<String>): String =
        artists.joinToString("\n")

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
