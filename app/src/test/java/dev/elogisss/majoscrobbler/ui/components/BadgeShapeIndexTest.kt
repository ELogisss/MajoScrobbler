package dev.elogisss.majoscrobbler.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeShapeIndexTest {
    @Test
    fun indexIsStableAndWraps() {
        assertEquals(0, badgeShapeIndex(0))
        assertEquals(0, badgeShapeIndex(BADGE_SHAPE_COUNT))
        assertEquals(0, badgeShapeIndex(-BADGE_SHAPE_COUNT))
        assertEquals(9, badgeShapeIndex(-1))
        assertEquals(3, badgeShapeIndex(3))
    }

    @Test
    fun everyShapeIndexIsReachable() {
        val seen = (0 until BADGE_SHAPE_COUNT).map(::badgeShapeIndex).toSet()
        assertEquals(BADGE_SHAPE_COUNT, seen.size)
        assertTrue(seen.containsAll((0 until BADGE_SHAPE_COUNT).toSet()))
    }
}
