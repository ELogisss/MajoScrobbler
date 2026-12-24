package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics

/**
 * Selector de pestañas internas + HorizontalPager: al tocar desliza con el spring del tema y
 * el dedo puede arrastrar entre páginas. Sin pestañas no se pinta pager (el swipe no hace nada).
 * Cada página guarda su estado con SaveableStateProvider y su propio scroll.
 *
 * Háptica: pulsar una pestaña ya vibra por la indicación del botón; aquí solo se añade una
 * vibración ligera cuando el cambio viene de arrastrar con el dedo (settledPage sin toque).
 */
@Composable
fun PagedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    statePrefix: String,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    if (tabs.isEmpty()) return
    val safeSelected = selectedIndex.coerceIn(0, tabs.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeSelected,
        pageCount = { tabs.size },
    )
    val stateHolder = rememberSaveableStateHolder()
    val haptics = rememberAppHaptics()
    val motionScheme = MaterialTheme.motionScheme
    val currentSelected by rememberUpdatedState(safeSelected)
    var pendingTapTarget by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(safeSelected) {
        if (pagerState.currentPage != safeSelected) {
            pagerState.animateScrollToPage(
                page = safeSelected,
                animationSpec = motionScheme.defaultSpatialSpec(),
            )
        }
    }
    LaunchedEffect(pagerState, tabs.size) {
        var lastSettled = pagerState.settledPage
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != lastSettled) {
                lastSettled = page
                val fromTap = pendingTapTarget == page
                pendingTapTarget = null
                if (!fromTap) haptics.light()
                if (page in tabs.indices && page != currentSelected) onSelect(page)
            } else if (pendingTapTarget == page) {
                pendingTapTarget = null
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        OptionToggleGroup(
            labels = tabs,
            selectedIndex = safeSelected,
            onSelect = { index ->
                if (index != safeSelected) {
                    pendingTapTarget = index
                    onSelect(index)
                }
            },
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            userScrollEnabled = tabs.size > 1,
            key = { page -> "$statePrefix-$page" },
        ) { page ->
            stateHolder.SaveableStateProvider("$statePrefix-$page") {
                androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
                    content(page)
                }
            }
        }
    }
}
