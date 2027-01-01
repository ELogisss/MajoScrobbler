package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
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
class PagedTabsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rapidTapsInterruptAndFinishAlignedOnLastTab() {
        composeRule.mainClock.autoAdvance = false
        var selected by mutableIntStateOf(0)
        composeRule.setContent {
            MajoScrobblerTheme {
                Box(modifier = Modifier.fillMaxSize().testTag("root")) {
                    PagedTabs(
                        tabs = listOf("Tab 0", "Tab 1", "Tab 2"),
                        selectedIndex = selected,
                        onSelect = { selected = it },
                        statePrefix = "test",
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("page-$page"),
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertEquals(0, selected)
        composeRule.onNodeWithTag("page-0").assertIsDisplayed()

        // Secuencia rápida 2 -> 0 -> 1 -> 0 sin esperar a que termine cada animación.
        composeRule.onNodeWithText("Tab 2").performClick()
        composeRule.mainClock.advanceTimeBy(5)
        composeRule.onNodeWithText("Tab 0").performClick()
        composeRule.mainClock.advanceTimeBy(5)
        composeRule.onNodeWithText("Tab 1").performClick()
        composeRule.mainClock.advanceTimeBy(5)
        composeRule.onNodeWithText("Tab 0").performClick()

        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        assertEquals(0, selected)
        composeRule.onNodeWithTag("page-0").assertIsDisplayed()
        val rootBounds = composeRule.onNodeWithTag("root").getUnclippedBoundsInRoot()
        val pageBounds = composeRule.onNodeWithTag("page-0").getUnclippedBoundsInRoot()
        // PagedTabs reserva 24dp laterales por dentro para que el deslizamiento no corte texto.
        assertEquals(rootBounds.left.value + 24f, pageBounds.left.value, 0.5f)
        assertEquals(rootBounds.width.value - 48f, pageBounds.width.value, 0.5f)
    }

    @Test
    fun dragPublishesSelectionBeforePagerSettles() {
        composeRule.mainClock.autoAdvance = false
        var selected by mutableIntStateOf(0)
        composeRule.setContent {
            MajoScrobblerTheme {
                PagedTabs(
                    tabs = listOf("Tab 0", "Tab 1", "Tab 2"),
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    statePrefix = "immediate",
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("page-$page"),
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertEquals(0, selected)

        // Mantiene el dedo abajo tras cruzar el umbral: el pager aún no se ha asentado, pero la
        // pestaña activa ya debe ser la siguiente.
        composeRule.onNodeWithTag("page-0").performTouchInput {
            down(center)
            moveBy(Offset(-width * 0.75f, 0f), delayMillis = 80)
        }
        composeRule.mainClock.advanceTimeBy(32)
        assertEquals(1, selected)
    }

    @Test
    fun fastHorizontalSwipeSyncsSelectionAfterFling() {
        composeRule.mainClock.autoAdvance = true
        var selected by mutableIntStateOf(0)
        composeRule.setContent {
            MajoScrobblerTheme {
                PagedTabs(
                    tabs = listOf("Tab 0", "Tab 1", "Tab 2"),
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    statePrefix = "fast",
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("page-$page"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("page-0").performTouchInput {
            swipeLeft(durationMillis = 50)
        }
        composeRule.waitForIdle()

        assertEquals(1, selected)
        composeRule.onNodeWithTag("page-1").assertIsDisplayed()
    }

    @Test
    fun tapDuringFlingOverridesDragAndStaysOnTappedTab() {
        composeRule.mainClock.autoAdvance = false
        var selected by mutableIntStateOf(0)
        val selections = mutableListOf<Int>()
        composeRule.setContent {
            MajoScrobblerTheme {
                PagedTabs(
                    tabs = listOf("Tab 0", "Tab 1", "Tab 2"),
                    selectedIndex = selected,
                    onSelect = {
                        selected = it
                        selections += it
                    },
                    statePrefix = "tapFling",
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("page-$page"),
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("page-0").performTouchInput {
            swipeLeft(durationMillis = 40)
        }
        composeRule.mainClock.advanceTimeBy(32)
        assertEquals(1, selected)

        // Tocar la pestaña 0 mientras el fling sigue en curso debe redirigir el pager y no dejar
        // que el `userDrag` antiguo publique la página intermedia 1 durante la animación.
        composeRule.onNodeWithText("Tab 0").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        assertEquals(0, selected)
        assertEquals(0, selections.last())
        composeRule.onNodeWithTag("page-0").assertIsDisplayed()
    }

    @Test
    fun returningToFirstTabAfterScrolledSecondShowsContent() {
        composeRule.mainClock.autoAdvance = true
        var selected by mutableIntStateOf(0)
        composeRule.setContent {
            MajoScrobblerTheme {
                PagedTabs(
                    tabs = listOf("Tema", "Fondo", "Barra"),
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    statePrefix = "scroll",
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .testTag("scroll-$page"),
                    ) {
                        repeat(40) { index ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp)
                                    .testTag("page-$page-item-$index"),
                            ) {
                                Text("Página $page elemento $index")
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Fondo").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("scroll-1").performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Barra").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Tema").performClick()
        composeRule.waitForIdle()

        assertEquals(0, selected)
        composeRule.onNodeWithTag("page-0-item-0").assertIsDisplayed()
    }

    @Test
    fun dragAfterProgrammaticSelectionUpdatesSelectionFromFinger() {
        composeRule.mainClock.autoAdvance = true
        var selected by mutableIntStateOf(0)
        val selections = mutableListOf<Int>()
        composeRule.setContent {
            MajoScrobblerTheme {
                PagedTabs(
                    tabs = listOf("Tab 0", "Tab 1", "Tab 2"),
                    selectedIndex = selected,
                    onSelect = {
                        selected = it
                        selections += it
                    },
                    statePrefix = "drag",
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("page-$page"),
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Cambio externo (programático): anima sin publicar selección de gesto.
        selected = 2
        composeRule.mainClock.advanceTimeBy(80)
        composeRule.waitForIdle()
        assertEquals(emptyList<Int>(), selections)

        // El dedo arrastra hasta la página anterior; al asentar, la selección viene del gesto.
        composeRule.onNodeWithTag("page-2").performTouchInput { swipeRight() }
        composeRule.waitForIdle()

        assertEquals(listOf(1), selections)
        assertEquals(1, selected)
        composeRule.onNodeWithTag("page-1").assertIsDisplayed()
    }
}
