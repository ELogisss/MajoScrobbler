package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.ui.LocalBottomBarInset
import kotlinx.coroutines.launch

/** Snackbar común situado encima de la barra inferior o del borde seguro. */
@Composable
fun AppSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier.padding(
            start = 16.dp,
            end = 16.dp,
            bottom = 16.dp + LocalBottomBarInset.current,
        ),
    )
}

/** Muestra el mensaje de resultado una vez y avisa para limpiarlo del estado. */
@Composable
fun AppSnackbarEffect(
    message: String?,
    hostState: SnackbarHostState,
    onShown: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(message) {
        if (message != null) {
            hostState.currentSnackbarData?.dismiss()
            currentOnShown()
            scope.launch { hostState.showSnackbar(message) }
        }
    }
}
