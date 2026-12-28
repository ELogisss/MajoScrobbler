package dev.elogisss.majoscrobbler.security

import dev.elogisss.majoscrobbler.maloja.AdminActionResponse
import dev.elogisss.majoscrobbler.maloja.AdminSession
import dev.elogisss.majoscrobbler.maloja.MalojaApiError
import dev.elogisss.majoscrobbler.maloja.MalojaResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminEntityServiceTest {
    private var storedPassword: String? = null
    private val loginPasswords = mutableListOf<String>()
    private var nextLogin: suspend (String) -> MalojaResult<AdminSession> = {
        MalojaResult.Success(AdminSession(token = "token-1"))
    }

    private val manager = AdminSessionManager(
        loadPassword = { storedPassword },
        savePassword = { storedPassword = it },
        clearPassword = { storedPassword = null },
        login = { password ->
            loginPasswords += password
            nextLogin(password)
        },
    )

    private val calls = mutableListOf<String>()

    private val gateway = object : AdminGateway {
        override suspend fun deleteScrobble(
            sessionToken: String,
            timestamp: Long,
        ): MalojaResult<AdminActionResponse> = MalojaResult.Success(AdminActionResponse("success"))

        override suspend fun editArtist(
            sessionToken: String,
            id: Long,
            name: String,
        ): MalojaResult<AdminActionResponse> {
            calls += "artist:$sessionToken:$id:$name"
            return MalojaResult.Success(AdminActionResponse("success"))
        }

        override suspend fun editTrack(
            sessionToken: String,
            id: Long,
            title: String,
        ): MalojaResult<AdminActionResponse> {
            calls += "track:$sessionToken:$id:$title"
            return MalojaResult.Success(AdminActionResponse("success"))
        }

        override suspend fun editAlbum(
            sessionToken: String,
            id: Long,
            albumTitle: String,
        ): MalojaResult<AdminActionResponse> {
            calls += "album:$sessionToken:$id:$albumTitle"
            return MalojaResult.Success(AdminActionResponse("success"))
        }

        override suspend fun mergeArtists(
            sessionToken: String,
            targetId: Long,
            sourceIds: List<Long>,
        ): MalojaResult<AdminActionResponse> {
            calls += "mergeArtists:$sessionToken:$targetId:${sourceIds.joinToString(",")}"
            return MalojaResult.Success(AdminActionResponse("success"))
        }

        override suspend fun mergeTracks(
            sessionToken: String,
            targetId: Long,
            sourceIds: List<Long>,
        ): MalojaResult<AdminActionResponse> = MalojaResult.Success(AdminActionResponse("success"))

        override suspend fun mergeAlbums(
            sessionToken: String,
            targetId: Long,
            sourceIds: List<Long>,
        ): MalojaResult<AdminActionResponse> = MalojaResult.Success(AdminActionResponse("success"))

        override suspend fun associateAlbumsToArtist(
            sessionToken: String,
            targetId: Long,
            sourceIds: List<Long>,
            remove: Boolean,
        ): MalojaResult<AdminActionResponse> {
            calls += "associateAlbums:$sessionToken:$targetId:${sourceIds.joinToString(",")}:$remove"
            return MalojaResult.Success(AdminActionResponse("success"))
        }

        override suspend fun associateTracksToArtist(
            sessionToken: String,
            targetId: Long,
            sourceIds: List<Long>,
            remove: Boolean,
        ): MalojaResult<AdminActionResponse> {
            calls += "associateTracks:$sessionToken:$targetId:${sourceIds.joinToString(",")}:$remove"
            return MalojaResult.Success(AdminActionResponse("success"))
        }

        override suspend fun addArtistImage(
            sessionToken: String,
            artist: String,
            b64: String,
        ): MalojaResult<AdminActionResponse> {
            calls += "image:$sessionToken:$artist:$b64"
            return MalojaResult.Success(AdminActionResponse("success"))
        }
    }

    private fun service() = AdminEntityService(
        sessionManager = manager,
        gatewayProvider = { gateway },
    )

    @Test
    fun editAndMergeUseSavedPasswordTokenAndExactArguments() = runTest {
        storedPassword = "secreta"

        assertTrue(service().editArtist(688L, "Nuevo") is AdminCallResult.Success)
        assertTrue(service().mergeArtists(688L, listOf(689L, 690L)) is AdminCallResult.Success)

        assertEquals(listOf("secreta"), loginPasswords)
        assertEquals(
            listOf(
                "artist:token-1:688:Nuevo",
                "mergeArtists:token-1:688:689,690",
            ),
            calls,
        )
    }

    @Test
    fun associateAlbumsTracksAndUploadImageUseExactArguments() = runTest {
        storedPassword = "secreta"

        assertTrue(
            service().associateAlbumsToArtist(688L, listOf(719L, 720L), remove = false)
                is AdminCallResult.Success,
        )
        assertTrue(
            service().associateAlbumsToArtist(688L, listOf(719L), remove = true)
                is AdminCallResult.Success,
        )
        assertTrue(
            service().associateTracksToArtist(688L, listOf(1008L), remove = false)
                is AdminCallResult.Success,
        )
        assertTrue(
            service().addArtistImage("Sigur Rós", "data:image/png;base64,AAAA")
                is AdminCallResult.Success,
        )

        assertEquals(
            listOf(
                "associateAlbums:token-1:688:719,720:false",
                "associateAlbums:token-1:688:719:true",
                "associateTracks:token-1:688:1008:false",
                "image:token-1:Sigur Rós:data:image/png;base64,AAAA",
            ),
            calls,
        )
    }

    @Test
    fun withoutPasswordOrSessionIsNotConfiguredBeforeGatewayLookup() = runTest {
        var gatewayLookedUp = false
        val service = AdminEntityService(
            sessionManager = manager,
            gatewayProvider = {
                gatewayLookedUp = true
                gateway
            },
        )

        val result = service.editTrack(1008L, "Título")

        assertEquals(AdminCallResult.NotConfigured, result)
        assertFalse(gatewayLookedUp)
        assertFalse(service.isAvailable())
    }

    @Test
    fun expiredSessionRelogsOnceAndRetriesMerge() = runTest {
        storedPassword = "secreta"
        var attempts = 0
        val retryingGateway = object : AdminGateway {
            override suspend fun deleteScrobble(
                sessionToken: String,
                timestamp: Long,
            ): MalojaResult<AdminActionResponse> = error("unused")

            override suspend fun editArtist(
                sessionToken: String,
                id: Long,
                name: String,
            ): MalojaResult<AdminActionResponse> = error("unused")

            override suspend fun editTrack(
                sessionToken: String,
                id: Long,
                title: String,
            ): MalojaResult<AdminActionResponse> = error("unused")

            override suspend fun editAlbum(
                sessionToken: String,
                id: Long,
                albumTitle: String,
            ): MalojaResult<AdminActionResponse> = error("unused")

            override suspend fun mergeArtists(
                sessionToken: String,
                targetId: Long,
                sourceIds: List<Long>,
            ): MalojaResult<AdminActionResponse> = error("unused")

            override suspend fun mergeTracks(
                sessionToken: String,
                targetId: Long,
                sourceIds: List<Long>,
            ): MalojaResult<AdminActionResponse> {
                attempts += 1
                calls += "mergeTracks:$sessionToken:$targetId:${sourceIds.joinToString(",")}"
                return if (attempts == 1) {
                    MalojaResult.ApiError(
                        MalojaApiError(statusCode = 403, type = "authentication_fail"),
                    )
                } else {
                    MalojaResult.Success(AdminActionResponse("success"))
                }
            }

            override suspend fun mergeAlbums(
                sessionToken: String,
                targetId: Long,
                sourceIds: List<Long>,
            ): MalojaResult<AdminActionResponse> = error("unused")
        }
        nextLogin = { MalojaResult.Success(AdminSession(token = "token-${loginPasswords.size}")) }
        val service = AdminEntityService(
            sessionManager = manager,
            gatewayProvider = { retryingGateway },
        )

        val result = service.mergeTracks(1008L, listOf(1009L))

        assertTrue(result is AdminCallResult.Success)
        assertEquals(2, attempts)
        assertEquals(listOf("secreta", "secreta"), loginPasswords)
        assertEquals(
            listOf(
                "mergeTracks:token-1:1008:1009",
                "mergeTracks:token-2:1008:1009",
            ),
            calls,
        )
    }
}
