package dev.elogisss.majoscrobbler.ui.components

import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics

/** Margen lateral y ancho del degradado que oculta los cortes de las páginas al deslizar. */
private val PagedTabsHorizontalMargin = 24.dp

/**
 * Selector de pestañas internas + HorizontalPager: al tocar desliza con el spring del tema y
 * el dedo puede arrastrar entre páginas. Sin pestañas no se pinta pager (el swipe no hace nada).
 * Cada página guarda su estado con SaveableStateProvider y su propio scroll.
 * Las páginas se atenúan según su distancia al centro y los bordes del pager se difuminan al
 * deslizar, de modo que nunca quedan textos cortados pegados a los bordes.
 *
 * Toques: cada toque reinicia la animación aunque el pager ya esté cerca del destino, partiendo
 * de su posición fraccionaria actual (sin saltos) y cancelando la animación anterior.
 *
 * Selección desde gesto: al terminar cualquier scroll (incluido un fling rápido) se lee la
 * página asentada y se sincroniza con `onSelect`; así el pager y la pestaña activa no se
 * desincronizan aunque el dedo suelte antes de que arranque el fling. Las animaciones
 * programáticas ya actualizaron la selección antes de empezar y no disparan otro `onSelect`.
 *
 * Háptica: pulsar una pestaña ya vibra por la indicación del botón; aquí solo se añade una
 * vibración ligera cuando el cambio viene de arrastrar con el dedo.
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
    var tabRequest by remember { mutableIntStateOf(0) }

    LaunchedEffect(safeSelected, tabRequest) {
        // Sin condición currentPage: si una animación se canceló a medias, currentPage puede
        // coincidir con el destino pero currentPageOffsetFraction no es cero; animateScrollToPage
        // parte de la posición exacta y asienta la página.
        pagerState.animateScrollToPage(
            page = safeSelected,
            animationSpec = motionScheme.defaultSpatialSpec(),
        )
    }

    var userDrag by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        pagerState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> userDrag = true
                is DragInteraction.Cancel -> userDrag = false
                is DragInteraction.Stop -> Unit
            }
        }
    }

    LaunchedEffect(pagerState, tabs.size) {
        // Observa el par (settledPage, isScrollInProgress): al soltar un fling rápido
        // isScrollInProgress puede pasar a false antes de que settledPage se actualice; esperar
        // solo a isScrollInProgress perdía el cambio y desincronizaba pestaña y pager.
        snapshotFlow { pagerState.settledPage to pagerState.isScrollInProgress }
            .collect { (settledPage, scrolling) ->
                if (scrolling) return@collect
                val fromDrag = userDrag
                userDrag = false
                if (settledPage in tabs.indices && settledPage != currentSelected) {
                    if (fromDrag) haptics.light()
                    onSelect(settledPage)
                }
            }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = PagedTabsHorizontalMargin)) {
            OptionToggleGroup(
                labels = tabs,
                selectedIndex = safeSelected,
                onSelect = { index ->
                    tabRequest += 1
                    if (index != safeSelected) {
                        onSelect(index)
                    }
                },
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val edge = PagedTabsHorizontalMargin.toPx().coerceAtMost(size.width / 2f)
                    if (edge <= 0f || size.width <= 0f) return@drawWithContent
                    val fade = edge / size.width
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Transparent,
                            fade to Color.Black,
                            (1f - fade) to Color.Black,
                            1f to Color.Transparent,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = tabs.size > 1,
                key = { page -> "$statePrefix-$page" },
            ) { page ->
                stateHolder.SaveableStateProvider("$statePrefix-$page") {
                    val pageAlpha by remember(page) {
                        derivedStateOf {
                            val distance = kotlin.math.abs(
                                pagerState.currentPage + pagerState.currentPageOffsetFraction - page,
                            )
                            val visibility = (1f - distance).coerceIn(0f, 1f)
                            visibility * visibility
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = pageAlpha }
                            .padding(horizontal = PagedTabsHorizontalMargin),
                    ) {
                        content(page)
                    }
                }
            }
        }
    }
}
