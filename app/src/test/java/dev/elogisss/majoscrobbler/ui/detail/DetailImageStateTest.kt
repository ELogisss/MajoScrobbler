package dev.elogisss.majoscrobbler.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class DetailImageStateTest {
    @Test
    fun detailImageStartsLoadingInsteadOfPlaceholder() {
        val state = DetailUiState<String>()
        assertEquals(DetailImageState.Loading, state.image)
    }
}
