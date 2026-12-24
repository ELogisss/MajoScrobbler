package dev.elogisss.majoscrobbler.appearance

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecommendedTextScaleInitializationTest {
    private val fitsAt90 = listOf(
        TextFitProbe(
            role = TextFitRole.BUTTON,
            text = "Vaciar cola de pendientes",
            widthAtBasePx = 270f,
            availableWidthPx = 250f,
        ),
    )
    private val fitsAt100 = listOf(
        TextFitProbe(
            role = TextFitRole.BUTTON,
            text = "Guardar",
            widthAtBasePx = 100f,
            availableWidthPx = 250f,
        ),
    )

    private suspend fun withRepository(
        block: suspend (AppearanceRepository) -> Unit,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "appearance-${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
        try {
            block(AppearanceRepository(context, dataStore))
        } finally {
            scope.cancel()
            file.delete()
        }
    }

    @Test
    fun untouchedUpdaterGetsRecommendedScaleOnlyOnce() = runTest {
        withRepository { repository ->
            val before = repository.textScaleInitializationState()
            assertFalse(before.initialized)
            assertNull(before.existingCustomScale)

            val recommendation = selectRecommendedTextScale(fitsAt90)
            assertEquals(0.90f, recommendation.textScale, 0.0001f)
            repository.initializeRecommendedTextScale(recommendation)

            val after = repository.current()
            assertEquals(0.90f, after.textScale, 0.0001f)
            assertEquals(0.90f, after.recommendedTextScale, 0.0001f)
            assertTrue(repository.textScaleInitializationState().initialized)

            // Una segunda ejecución (aunque cambie la recomendación) no pisa nada.
            repository.initializeRecommendedTextScale(
                TextScaleRecommendation(
                    textScale = 0.85f,
                    recommendedTextScale = 0.85f,
                    titlesWrapToTwoLines = true,
                    appliesToCurrentSetting = true,
                ),
            )
            assertEquals(0.90f, repository.current().textScale, 0.0001f)
            assertEquals(0.90f, repository.current().recommendedTextScale, 0.0001f)
        }
    }

    @Test
    fun manualValueIsPreservedWhileRecommendedIsStored() = runTest {
        withRepository { repository ->
            repository.setTextScale(1.25f)

            val before = repository.textScaleInitializationState()
            assertFalse(before.initialized)
            assertEquals(1.25f, before.existingCustomScale!!, 0.0001f)

            val recommendation = selectRecommendedTextScale(
                probes = fitsAt90,
                existingManualScale = before.existingCustomScale,
            )
            assertFalse(recommendation.appliesToCurrentSetting)
            repository.initializeRecommendedTextScale(recommendation)

            val after = repository.current()
            assertEquals(1.25f, after.textScale, 0.0001f)
            assertEquals(0.90f, after.recommendedTextScale, 0.0001f)
        }
    }

    @Test
    fun yamlImportedValueIsPreserved() = runTest {
        withRepository { repository ->
            repository.update(AppearanceOptions(textScale = 1.15f))

            val before = repository.textScaleInitializationState()
            assertEquals(1.15f, before.existingCustomScale!!, 0.0001f)

            val recommendation = selectRecommendedTextScale(
                probes = fitsAt100,
                existingManualScale = before.existingCustomScale,
            )
            assertFalse(recommendation.appliesToCurrentSetting)
            repository.initializeRecommendedTextScale(recommendation)

            val after = repository.current()
            assertEquals(1.15f, after.textScale, 0.0001f)
            assertEquals(1f, after.recommendedTextScale, 0.0001f)
        }
    }
}
