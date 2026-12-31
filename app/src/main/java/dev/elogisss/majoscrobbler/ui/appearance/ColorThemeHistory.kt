package dev.elogisss.majoscrobbler.ui.appearance

import dev.elogisss.majoscrobbler.appearance.ColorThemeState

/** Pila acotada de estados de Color y tema para deshacer y rehacer. */
class ColorThemeHistory(private val limit: Int = 50) {
    private val undoStack = ArrayDeque<ColorThemeState>()
    private val redoStack = ArrayDeque<ColorThemeState>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun record(before: ColorThemeState, after: ColorThemeState): Boolean {
        if (before == after) return false
        undoStack.addLast(before)
        while (undoStack.size > limit) undoStack.removeFirst()
        redoStack.clear()
        return true
    }

    fun undo(current: ColorThemeState): ColorThemeState? {
        val target = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        while (redoStack.size > limit) redoStack.removeFirst()
        return target
    }

    fun redo(current: ColorThemeState): ColorThemeState? {
        val target = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        while (undoStack.size > limit) undoStack.removeFirst()
        return target
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
