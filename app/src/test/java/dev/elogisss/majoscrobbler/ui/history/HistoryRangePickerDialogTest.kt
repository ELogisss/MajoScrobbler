package dev.elogisss.majoscrobbler.ui.history

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.elogisss.majoscrobbler.ui.theme.MajoScrobblerTheme
import dev.elogisss.majoscrobbler.viewer.HistoryPeriod
import dev.elogisss.majoscrobbler.viewer.HistoryRange
import java.time.LocalDate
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
class HistoryRangePickerDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun weekDialogUsesYearStepperAndSimpleWeekLabels() {
        var selected: HistoryRange? = null
        composeRule.setContent {
            MajoScrobblerTheme {
                HistoryRangePickerDialog(
                    current = HistoryRange(HistoryPeriod.WEEK, LocalDate.of(2026, 12, 29)),
                    onDismiss = {},
                    onSelect = { selected = it },
                )
            }
        }
        composeRule.onNodeWithText("Elegir semana").assertIsDisplayed()
        composeRule.onAllNodesWithText("Año").assertCountEquals(0)
        composeRule.onAllNodesWithText("Ir a la semana").assertCountEquals(0)
        composeRule.onNodeWithText("Semana 53").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Año siguiente").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2027").assertIsDisplayed()
        composeRule.onNodeWithText("Semana 1").performClick()
        composeRule.waitForIdle()
        assertEquals(HistoryPeriod.WEEK, selected?.period)
        assertEquals(LocalDate.of(2027, 1, 4), selected?.anchor)
    }

    @Test
    fun monthDialogChangesYearWithoutShowingYearInEachMonthLabel() {
        var selected: HistoryRange? = null
        composeRule.setContent {
            MajoScrobblerTheme {
                HistoryRangePickerDialog(
                    current = HistoryRange(HistoryPeriod.MONTH, LocalDate.of(2026, 12, 29)),
                    onDismiss = {},
                    onSelect = { selected = it },
                )
            }
        }
        composeRule.onNodeWithText("Elegir mes").assertIsDisplayed()
        composeRule.onAllNodesWithText("Ir al mes").assertCountEquals(0)
        composeRule.onAllNodesWithText("Enero 2026").assertCountEquals(0)

        composeRule.onNodeWithContentDescription("Año siguiente").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("2027").assertIsDisplayed()
        composeRule.onNodeWithText("Enero").performClick()
        composeRule.waitForIdle()
        assertEquals(HistoryPeriod.MONTH, selected?.period)
        assertEquals(LocalDate.of(2027, 1, 1), selected?.anchor)
    }
}
