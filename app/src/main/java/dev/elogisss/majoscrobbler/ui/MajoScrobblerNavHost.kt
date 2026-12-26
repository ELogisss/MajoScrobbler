package dev.elogisss.majoscrobbler.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.elogisss.majoscrobbler.MajoScrobblerApp
import dev.elogisss.majoscrobbler.R
import dev.elogisss.majoscrobbler.appearance.AppearanceOptions
import dev.elogisss.majoscrobbler.appearance.MotionStyle
import dev.elogisss.majoscrobbler.appearance.NavBarTone
import dev.elogisss.majoscrobbler.appearance.TabLabelMode
import dev.elogisss.majoscrobbler.appearance.effectiveMotionStyle
import dev.elogisss.majoscrobbler.ui.admin.AlbumlessTracksScreen
import dev.elogisss.majoscrobbler.ui.admin.ManualScrobbleScreen
import dev.elogisss.majoscrobbler.ui.charts.ChartsScreen
import dev.elogisss.majoscrobbler.ui.charts.ChartsViewModel
import dev.elogisss.majoscrobbler.ui.charts.toTopHistoryEntity
import dev.elogisss.majoscrobbler.ui.detail.AlbumDetailScreen
import dev.elogisss.majoscrobbler.ui.detail.ArtistDetailScreen
import dev.elogisss.majoscrobbler.ui.detail.DetailRoutes
import dev.elogisss.majoscrobbler.ui.detail.TrackDetailScreen
import dev.elogisss.majoscrobbler.ui.history.HistoryScreen
import dev.elogisss.majoscrobbler.ui.history.HistoryViewModel
import dev.elogisss.majoscrobbler.ui.home.HomeScreen
import dev.elogisss.majoscrobbler.ui.insights.InsightsKind
import dev.elogisss.majoscrobbler.ui.insights.InsightsRoutes
import dev.elogisss.majoscrobbler.ui.insights.InsightsScreen
import dev.elogisss.majoscrobbler.ui.nav.CapsuleBottomMargin
import dev.elogisss.majoscrobbler.ui.nav.CapsuleBarHeight
import dev.elogisss.majoscrobbler.ui.nav.CapsuleContentClearance
import dev.elogisss.majoscrobbler.ui.nav.CapsuleHorizontalMargin
import dev.elogisss.majoscrobbler.ui.nav.CapsuleNavBar
import dev.elogisss.majoscrobbler.ui.nav.CapsuleOrientation
import dev.elogisss.majoscrobbler.ui.nav.CapsuleVerticalContentMargin
import dev.elogisss.majoscrobbler.ui.nav.CapsuleVerticalMargin
import dev.elogisss.majoscrobbler.ui.nav.LocalNavBarVisibilityController
import dev.elogisss.majoscrobbler.ui.nav.MainNavLayout
import dev.elogisss.majoscrobbler.ui.nav.MainTabs
import dev.elogisss.majoscrobbler.ui.nav.NavBarVisibilityController
import dev.elogisss.majoscrobbler.ui.nav.NavRoutes
import dev.elogisss.majoscrobbler.ui.nav.ULTRA_NARROW_WIDTH_DP
import dev.elogisss.majoscrobbler.ui.nav.fitVerticalCapsule
import dev.elogisss.majoscrobbler.ui.nav.detailEnterDelayMillis
import dev.elogisss.majoscrobbler.ui.nav.horizontalEnter
import dev.elogisss.majoscrobbler.ui.nav.horizontalExit
import dev.elogisss.majoscrobbler.ui.nav.capsuleSlideOffset
import dev.elogisss.majoscrobbler.ui.nav.mainNavLayout
import dev.elogisss.majoscrobbler.ui.nav.navBarPalette
import dev.elogisss.majoscrobbler.ui.nav.shouldShowMainNavigation
import dev.elogisss.majoscrobbler.ui.haptics.rememberAppHaptics
import dev.elogisss.majoscrobbler.ui.nav.mainTabIndex
import dev.elogisss.majoscrobbler.ui.nav.mainPagerUserScrollEnabled
import dev.elogisss.majoscrobbler.ui.nav.rememberCapsuleLabelMetrics
import dev.elogisss.majoscrobbler.ui.nav.routeTransitionDirection
import dev.elogisss.majoscrobbler.ui.nav.scrollHidesMainNavigation
import dev.elogisss.majoscrobbler.ui.nav.shouldAnimateFarJumpTransition
import dev.elogisss.majoscrobbler.ui.nav.shouldAnimateTabJump
import dev.elogisss.majoscrobbler.ui.nav.shouldStartTabJump
import dev.elogisss.majoscrobbler.ui.nav.tabScrollAnimationSpec
import dev.elogisss.majoscrobbler.ui.nav.usesBottomBar
import dev.elogisss.majoscrobbler.ui.nav.verticalCapsuleWidth
import dev.elogisss.majoscrobbler.ui.onboarding.OnboardingScreen
import dev.elogisss.majoscrobbler.ui.pending.PendingScreen
import dev.elogisss.majoscrobbler.ui.rules.RulesScreen
import dev.elogisss.majoscrobbler.ui.search.SearchScreen
import dev.elogisss.majoscrobbler.ui.settings.SettingsScreen
import dev.elogisss.majoscrobbler.ui.settings.SettingsSection
import dev.elogisss.majoscrobbler.ui.top.TopHistoryRoutes
import dev.elogisss.majoscrobbler.ui.top.TopHistoryScreen
import dev.elogisss.majoscrobbler.ui.theme.rememberSystemAnimationsEnabled
import dev.elogisss.majoscrobbler.viewer.ChartEntity
import dev.elogisss.majoscrobbler.viewer.ChartsFilterRequest
import dev.elogisss.majoscrobbler.viewer.EntityFilter
import dev.elogisss.majoscrobbler.viewer.HistoryFilterRequest
import dev.elogisss.majoscrobbler.viewer.ReportStep
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MajoScrobblerNavHost(
    startWithOnboarding: Boolean,
    onMainNavigationVisibilityChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.applicationContext as MajoScrobblerApp
    val appearance by remember(app) {
        app.container.appearanceRepository.options
    }.collectAsStateWithLifecycle(initialValue = AppearanceOptions())
    val animationsEnabled = rememberSystemAnimationsEnabled()

    val navController = rememberNavController()
    val activityViewModelOwner = checkNotNull(LocalViewModelStoreOwner.current)
    var filterOriginRoute by remember { mutableStateOf<String?>(null) }
    var settingsSectionName by rememberSaveable { mutableStateOf(SettingsSection.MAIN.name) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destinationRoute = backStackEntry?.destination?.route
    val onMainTabs = destinationRoute == NavRoutes.HOME
    val pagerState = rememberPagerState(pageCount = { MainTabs.size })
    val selectedTabRoute by remember {
        derivedStateOf { MainTabs[pagerState.currentPage].route }
    }
    val configuration = LocalConfiguration.current
    val portrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    val settingsInSubmenu = settingsSectionName != SettingsSection.MAIN.name
    val showMainNavigation = onMainTabs &&
        shouldShowMainNavigation(
            portrait = portrait,
            onSettingsTab = selectedTabRoute == NavRoutes.SETTINGS,
            settingsInSubmenu = settingsInSubmenu,
        )
    val haptics = rememberAppHaptics()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val tabAnimationJob = remember { mutableStateOf<Job?>(null) }
    val pendingTabTarget = remember { mutableStateOf<Int?>(null) }
    val pendingTabPressTarget = remember { mutableStateOf<Int?>(null) }
    val motionScheme = MaterialTheme.motionScheme
    val farJumpTarget = remember { mutableStateOf<Int?>(null) }
    val farJumpAlpha = remember { Animatable(1f) }
    val farJumpScale = remember { Animatable(1f) }
    val navBarVisible = remember { mutableStateOf(true) }
    var scrollAccumulator by remember { mutableFloatStateOf(0f) }
    val hideThreshold = with(density) { 24.dp.toPx() }

    LaunchedEffect(destinationRoute) {
        navBarVisible.value = true
        scrollAccumulator = 0f
        if (destinationRoute == NavRoutes.HOME) {
            val origin = filterOriginRoute
            if (origin != null && runCatching { navController.getBackStackEntry(origin) }.isFailure) {
                filterOriginRoute = null
            }
        }
    }
    LaunchedEffect(pagerState) {
        var lastSettledPage = pagerState.settledPage
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != lastSettledPage) {
                lastSettledPage = page
                val fromPress = pendingTabPressTarget.value == page
                pendingTabPressTarget.value = null
                if (!fromPress) haptics.light()
                navBarVisible.value = true
                scrollAccumulator = 0f
            } else if (pendingTabPressTarget.value == page) {
                pendingTabPressTarget.value = null
            }
        }
    }
    LaunchedEffect(appearance.hideNavOnScroll) {
        if (!appearance.hideNavOnScroll) navBarVisible.value = true
    }

    val switchTab: (String, Boolean) -> Unit = switchTab@{ route, clearFilters ->
        val targetIndex = mainTabIndex(route)
        if (targetIndex != null) {
            if (onMainTabs && targetIndex != pagerState.currentPage) {
                if (clearFilters) {
                    app.container.viewerFilterRequests.requestClear()
                    val origin = filterOriginRoute
                    if (origin != null) {
                        filterOriginRoute = null
                        pagerState.requestScrollToPage(targetIndex)
                        if (!navController.popBackStack(origin, inclusive = true)) {
                            navController.popBackStack()
                        }
                        return@switchTab
                    }
                }
            }
            if (!onMainTabs) {
                // Volver al pager directamente en la pestaña pedida.
                tabAnimationJob.value?.cancel()
                tabAnimationJob.value = null
                pendingTabTarget.value = null
                pagerState.requestScrollToPage(targetIndex)
                if (!navController.popBackStack(NavRoutes.HOME, inclusive = false)) {
                    navController.navigate(NavRoutes.HOME) {
                        launchSingleTop = true
                    }
                }
            } else if (
                shouldStartTabJump(
                    targetIndex = targetIndex,
                    currentPage = pagerState.currentPage,
                    pendingTarget = pendingTabTarget.value,
                    animationActive = tabAnimationJob.value?.isActive == true,
                    currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                )
            ) {
                tabAnimationJob.value?.cancel()
                pendingTabTarget.value = targetIndex
                pendingTabPressTarget.value = targetIndex
                val jumpDistance = abs(targetIndex - pagerState.currentPage)
                tabAnimationJob.value = coroutineScope.launch {
                    try {
                        if (shouldAnimateTabJump(jumpDistance, animationsEnabled)) {
                            pagerState.animateScrollToPage(
                                page = targetIndex,
                                animationSpec = tabScrollAnimationSpec(),
                            )
                        } else {
                            // Salto lejano o sin animaciones: snap sin recorrer páginas intermedias.
                            val fadeFarJump = shouldAnimateFarJumpTransition(jumpDistance, animationsEnabled)
                            if (fadeFarJump) {
                                farJumpAlpha.snapTo(0f)
                                farJumpScale.snapTo(0.96f)
                                farJumpTarget.value = targetIndex
                            }
                            pagerState.scrollToPage(targetIndex)
                            if (fadeFarJump) {
                                coroutineScope {
                                    launch {
                                        farJumpAlpha.animateTo(1f, motionScheme.defaultEffectsSpec())
                                    }
                                    launch {
                                        farJumpScale.animateTo(1f, motionScheme.defaultSpatialSpec())
                                    }
                                }
                            }
                        }
                    } finally {
                        if (pendingTabTarget.value == targetIndex) {
                            pendingTabTarget.value = null
                        }
                        if (farJumpTarget.value == targetIndex) {
                            farJumpTarget.value = null
                        }
                    }
                }
            }
        }
    }

    val navigateTab: (String) -> Unit = { route -> switchTab(route, true) }
    val openMainTab: (String) -> Unit = { route -> switchTab(route, false) }

    val navBarController = remember {
        NavBarVisibilityController {
            navBarVisible.value = true
            scrollAccumulator = 0f
        }
    }
    CompositionLocalProvider(LocalNavBarVisibilityController provides navBarController) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val screenMaxWidth = maxWidth
            val navLayout = mainNavLayout(screenMaxWidth, appearance.navBarStyle)
            val navScrollConnection = remember(
                navLayout,
                hideThreshold,
                appearance.hideNavOnScroll,
            ) {
                object : NestedScrollConnection {
                    override fun onPreScroll(
                        available: Offset,
                        source: NestedScrollSource,
                    ): Offset {
                        if (
                            scrollHidesMainNavigation(navLayout, appearance.hideNavOnScroll) &&
                            source == NestedScrollSource.UserInput
                        ) {
                            if (available.y < 0f) {
                                scrollAccumulator =
                                    (scrollAccumulator - available.y).coerceAtLeast(0f)
                                if (scrollAccumulator >= hideThreshold && navBarVisible.value) {
                                    navBarVisible.value = false
                                    scrollAccumulator = 0f
                                }
                            } else if (available.y > 0f) {
                                scrollAccumulator =
                                    (scrollAccumulator + available.y).coerceAtLeast(0f)
                                if (scrollAccumulator >= hideThreshold && !navBarVisible.value) {
                                    navBarVisible.value = true
                                    scrollAccumulator = 0f
                                }
                            }
                        }
                        return Offset.Zero
                    }
                }
            }
            LaunchedEffect(navLayout) {
                navBarVisible.value = true
                scrollAccumulator = 0f
            }
            val imeVisible = WindowInsets.ime.getBottom(density) > 0
            val showBottomBar = showMainNavigation && navLayout.usesBottomBar
            LaunchedEffect(showBottomBar) {
                onMainNavigationVisibilityChanged(showBottomBar)
            }
            val navBarInset =
                if (navLayout == MainNavLayout.BOTTOM_CAPSULE && showMainNavigation && !imeVisible) {
                    CapsuleBarHeight + CapsuleBottomMargin + CapsuleContentClearance +
                        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                } else {
                    0.dp
                }
            val minimalMotion = !animationsEnabled || appearance.effectiveMotionStyle() == MotionStyle.STANDARD
            val capsuleLabels = rememberCapsuleLabelMetrics()
            val verticalAvailableHeight =
                (maxHeight - CapsuleVerticalMargin * 2).coerceAtLeast(0.dp)
            val verticalFit = remember(
                verticalAvailableHeight,
                capsuleLabels.height,
                appearance.tabLabelMode,
            ) {
                fitVerticalCapsule(
                    availableHeight = verticalAvailableHeight,
                    labelHeight = capsuleLabels.height,
                    labelMode = appearance.tabLabelMode,
                )
            }
            val verticalBarWidth = verticalCapsuleWidth(
                maxLabelWidth = capsuleLabels.maxWidth,
                showLabels = verticalFit.showLabels,
            )
            val verticalGutterWidth = verticalBarWidth +
                CapsuleHorizontalMargin + CapsuleVerticalContentMargin

            ProvideBottomBarInset(navBarInset) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(navScrollConnection),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .then(
                                        if (
                                            showMainNavigation &&
                                            navLayout == MainNavLayout.VERTICAL_CAPSULE
                                        ) {
                                            Modifier.width(verticalGutterWidth)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                if (showMainNavigation) {
                                    when (navLayout) {
                                        MainNavLayout.VERTICAL_CAPSULE -> VerticalCapsuleNavigation(
                                            showMainNavigation = showMainNavigation,
                                            availableHeight = verticalAvailableHeight,
                                            selectedPosition = {
                                                pagerState.currentPage +
                                                    pagerState.currentPageOffsetFraction
                                            },
                                            labelMode = appearance.tabLabelMode,
                                            tone = appearance.navBarTone,
                                            onTabClick = navigateTab,
                                        )

                                        MainNavLayout.RAIL -> {
                                            val railState = rememberWideNavigationRailState(
                                                WideNavigationRailValue.Expanded,
                                            )
                                            val railExpanded =
                                                railState.currentValue ==
                                                    WideNavigationRailValue.Expanded
                                            WideNavigationRail(state = railState) {
                                                MainTabs.forEach { tab ->
                                                    val label = stringResource(tab.labelRes)
                                                    WideNavigationRailItem(
                                                        selected = selectedTabRoute == tab.route,
                                                        onClick = { navigateTab(tab.route) },
                                                        icon = {
                                                            NavTabIcon(
                                                                icon = tab.icon,
                                                                label = label,
                                                                selected = selectedTabRoute == tab.route,
                                                            )
                                                        },
                                                        label = { Text(label) },
                                                        railExpanded = railExpanded,
                                                    )
                                                }
                                            }
                                        }

                                        else -> Unit
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                AppNavGraph(
                                    navController = navController,
                                    startWithOnboarding = startWithOnboarding,
                                    navigateTab = navigateTab,
                                    openMainTab = openMainTab,
                                    minimalMotion = minimalMotion,
                                    animationsEnabled = animationsEnabled,
                                    pagerState = pagerState,
                                    settingsSectionName = settingsSectionName,
                                    onSettingsSectionNameChange = { settingsSectionName = it },
                                    farJumpTarget = farJumpTarget,
                                    farJumpAlpha = farJumpAlpha.asState(),
                                    farJumpScale = farJumpScale.asState(),
                                    activityViewModelOwner = activityViewModelOwner,
                                    onFilterOriginRouteChange = { filterOriginRoute = it },
                                )
                            }
                        }
                        if (navLayout == MainNavLayout.BOTTOM_LEGACY) {
                            LegacyBottomNavigation(
                                showMainNavigation = showMainNavigation && !imeVisible,
                                navBarVisible = navBarVisible,
                                selectedTabRoute = selectedTabRoute,
                                tone = appearance.navBarTone,
                                onTabClick = navigateTab,
                            )
                        }
                    }
                    if (navLayout == MainNavLayout.BOTTOM_CAPSULE) {
                        CapsuleBottomNavigation(
                            showMainNavigation = showMainNavigation && !imeVisible,
                            navBarVisible = navBarVisible,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            selectedPosition = {
                                pagerState.currentPage + pagerState.currentPageOffsetFraction
                            },
                            labelMode = appearance.tabLabelMode,
                            tone = appearance.navBarTone,
                            ultraNarrow = screenMaxWidth < ULTRA_NARROW_WIDTH_DP.dp,
                            onTabClick = navigateTab,
                            maxWidth = screenMaxWidth - CapsuleHorizontalMargin * 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavGraph(
    navController: NavHostController,
    startWithOnboarding: Boolean,
    navigateTab: (String) -> Unit,
    openMainTab: (String) -> Unit,
    minimalMotion: Boolean,
    animationsEnabled: Boolean,
    pagerState: PagerState,
    settingsSectionName: String,
    onSettingsSectionNameChange: (String) -> Unit,
    farJumpTarget: State<Int?>,
    farJumpAlpha: State<Float>,
    farJumpScale: State<Float>,
    activityViewModelOwner: ViewModelStoreOwner,
    onFilterOriginRouteChange: (String?) -> Unit,
) {
    val motionScheme = MaterialTheme.motionScheme
    val app = LocalContext.current.applicationContext as MajoScrobblerApp
    val openFilteredTab: (String) -> Unit = { route ->
        val currentRoute = navController.currentBackStackEntry?.destination?.route
        if (currentRoute == NavRoutes.HOME) {
            openMainTab(route)
        } else {
            val targetIndex = mainTabIndex(route) ?: 0
            onFilterOriginRouteChange(currentRoute)
            pagerState.requestScrollToPage(targetIndex)
            navController.navigate(NavRoutes.HOME)
        }
    }
    val onOpenChartsFiltered: (ChartsFilterRequest) -> Unit = { request ->
        app.container.viewerFilterRequests.requestCharts(request)
        openFilteredTab(NavRoutes.CHARTS)
    }
    val onOpenHistory: (HistoryFilterRequest) -> Unit = { request ->
        app.container.viewerFilterRequests.requestHistory(request)
        openFilteredTab(NavRoutes.HISTORY)
    }
    val onOpenInsights: (InsightsKind, EntityFilter?, ReportStep?) -> Unit = { kind, filter, step ->
        val route = when (kind) {
            InsightsKind.PULSE -> InsightsRoutes.pulse(
                filter = filter,
                step = step ?: ReportStep.YEARLY,
            )

            InsightsKind.PERFORMANCE -> InsightsRoutes.performance(
                filter = requireNotNull(filter),
                step = step ?: ReportStep.WEEKLY,
            )
        }
        navController.navigate(route) { launchSingleTop = true }
    }

    fun AnimatedContentTransitionScope<NavBackStackEntry>.transitionDirection(isPop: Boolean): Int =
        routeTransitionDirection(
            fromRoute = initialState.destination.route,
            toRoute = targetState.destination.route,
            isPop = isPop,
        )

    val enterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        horizontalEnter(
            motionScheme,
            minimalMotion,
            transitionDirection(isPop = false),
            animationsEnabled,
            startDelayMillis = detailEnterDelayMillis(
                fromRoute = initialState.destination.route,
                toRoute = targetState.destination.route,
                animationsEnabled = animationsEnabled,
            ),
        )
    }
    val exitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        horizontalExit(motionScheme, minimalMotion, transitionDirection(isPop = false), animationsEnabled)
    }
    val popEnterTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        horizontalEnter(
            motionScheme,
            minimalMotion,
            transitionDirection(isPop = true),
            animationsEnabled,
            startDelayMillis = detailEnterDelayMillis(
                fromRoute = initialState.destination.route,
                toRoute = targetState.destination.route,
                animationsEnabled = animationsEnabled,
            ),
        )
    }
    val popExitTransition: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        horizontalExit(motionScheme, minimalMotion, transitionDirection(isPop = true), animationsEnabled)
    }

    NavHost(
        navController = navController,
        startDestination = if (startWithOnboarding) NavRoutes.ONBOARDING else NavRoutes.HOME,
        modifier = Modifier.fillMaxSize(),
        enterTransition = enterTransition,
        exitTransition = exitTransition,
        popEnterTransition = popEnterTransition,
        popExitTransition = popExitTransition,
    ) {
        composable(
            NavRoutes.HOME,
        ) {
            MainTabsPager(
                pagerState = pagerState,
                settingsSectionName = settingsSectionName,
                onSettingsSectionNameChange = onSettingsSectionNameChange,
                farJumpTarget = farJumpTarget,
                farJumpAlpha = farJumpAlpha,
                farJumpScale = farJumpScale,
                onOpenPending = { navController.navigate(NavRoutes.PENDING) },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
                onOpenSearch = { navController.navigate(NavRoutes.SEARCH) },
                onOpenArtist = { artist ->
                    navController.navigate(DetailRoutes.artist(artist))
                },
                onOpenTrack = { artists, title ->
                    navController.navigate(DetailRoutes.track(artists, title))
                },
                onOpenAlbum = { artists, title ->
                    navController.navigate(DetailRoutes.album(artists, title))
                },
                onOpenTopHistory = { entity ->
                    navController.navigate(TopHistoryRoutes.topHistory(entity.toTopHistoryEntity()))
                },
                onOpenPulse = { step ->
                    navController.navigate(InsightsRoutes.pulse(step = step))
                },
                onOpenHistory = onOpenHistory,
                onOpenRules = { navController.navigate(NavRoutes.RULES) },
                onOpenOnboarding = { navController.navigate(NavRoutes.ONBOARDING) },
                onOpenManualScrobble = {
                    navController.navigate(NavRoutes.MANUAL_SCROBBLE) { launchSingleTop = true }
                },
                onOpenAlbumlessTracks = {
                    navController.navigate(NavRoutes.ALBUMLESS_TRACKS) { launchSingleTop = true }
                },
                activityViewModelOwner = activityViewModelOwner,
            )
        }
        composable(
            route = DetailRoutes.ARTIST,
            arguments = listOf(navArgument("artist") { type = NavType.StringType }),
        ) {
            ArtistDetailScreen(
                onBack = { navController.popBackStack() },
                onOpenArtist = { artist ->
                    navController.navigate(DetailRoutes.artist(artist))
                },
                onOpenTrack = { artists, title ->
                    navController.navigate(DetailRoutes.track(artists, title))
                },
                onOpenAlbum = { artists, title ->
                    navController.navigate(DetailRoutes.album(artists, title))
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
                onOpenChartsFiltered = onOpenChartsFiltered,
                onOpenHistoryFiltered = onOpenHistory,
                onOpenInsights = onOpenInsights,
            )
        }
        composable(
            route = DetailRoutes.TRACK,
            arguments = listOf(
                navArgument("artists") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType },
            ),
        ) {
            TrackDetailScreen(
                onBack = { navController.popBackStack() },
                onOpenArtist = { artist ->
                    navController.navigate(DetailRoutes.artist(artist))
                },
                onOpenAlbum = { artists, title ->
                    navController.navigate(DetailRoutes.album(artists, title))
                },
                onOpenTrack = { artists, title ->
                    navController.navigate(DetailRoutes.track(artists, title))
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
                onOpenChartsFiltered = onOpenChartsFiltered,
                onOpenHistoryFiltered = onOpenHistory,
                onOpenInsights = onOpenInsights,
            )
        }
        composable(
            route = DetailRoutes.ALBUM,
            arguments = listOf(
                navArgument("albumArtists") { type = NavType.StringType },
                navArgument("albumTitle") { type = NavType.StringType },
            ),
        ) {
            AlbumDetailScreen(
                onBack = { navController.popBackStack() },
                onOpenArtist = { artist ->
                    navController.navigate(DetailRoutes.artist(artist))
                },
                onOpenTrack = { artists, title ->
                    navController.navigate(DetailRoutes.track(artists, title))
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
                onOpenChartsFiltered = onOpenChartsFiltered,
                onOpenHistoryFiltered = onOpenHistory,
                onOpenInsights = onOpenInsights,
            )
        }
        composable(
            route = InsightsRoutes.PULSE,
            arguments = InsightsRoutes.arguments,
        ) {
            InsightsScreen(
                kind = InsightsKind.PULSE,
                onBack = { navController.popBackStack() },
                onSwitchKind = { filter, params ->
                    val target = if (filter != null) {
                        InsightsRoutes.performance(filter, params)
                    } else {
                        InsightsRoutes.performanceRoute(filter = null, params = params)
                    }
                    navController.navigate(target) { launchSingleTop = true }
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
                onClearFilter = { params ->
                    navController.navigate(InsightsRoutes.pulse(filter = null, params = params)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(
            route = InsightsRoutes.PERFORMANCE,
            arguments = InsightsRoutes.arguments,
        ) {
            InsightsScreen(
                kind = InsightsKind.PERFORMANCE,
                onBack = { navController.popBackStack() },
                onSwitchKind = { filter, params ->
                    navController.navigate(InsightsRoutes.pulse(filter, params)) {
                        launchSingleTop = true
                    }
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
            )
        }
        composable(
            route = TopHistoryRoutes.ROUTE,
            arguments = TopHistoryRoutes.arguments,
        ) {
            TopHistoryScreen(
                onBack = { navController.popBackStack() },
                onOpenArtist = { artist ->
                    navController.navigate(DetailRoutes.artist(artist))
                },
                onOpenTrack = { artists, title ->
                    navController.navigate(DetailRoutes.track(artists, title))
                },
                onOpenAlbum = { artists, title ->
                    navController.navigate(DetailRoutes.album(artists, title))
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
            )
        }
        composable(NavRoutes.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenArtist = { artist ->
                    navController.navigate(DetailRoutes.artist(artist))
                },
                onOpenTrack = { artists, title ->
                    navController.navigate(DetailRoutes.track(artists, title))
                },
                onOpenAlbum = { artists, title ->
                    navController.navigate(DetailRoutes.album(artists, title))
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
            )
        }
        composable(NavRoutes.PENDING) {
            PendingScreen(onBack = { navController.popBackStack() })
        }
        composable(NavRoutes.RULES) {
            RulesScreen(onBack = { navController.popBackStack() })
        }
        composable(NavRoutes.MANUAL_SCROBBLE) {
            ManualScrobbleScreen(
                onBack = { navController.popBackStack() },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
            )
        }
        composable(NavRoutes.ALBUMLESS_TRACKS) {
            AlbumlessTracksScreen(
                onBack = { navController.popBackStack() },
                onOpenTrack = { artists, title ->
                    navController.navigate(DetailRoutes.track(artists, title))
                },
                onOpenSettings = { navigateTab(NavRoutes.SETTINGS) },
            )
        }
        composable(NavRoutes.ONBOARDING) {
            OnboardingScreen(
                onDone = {
                    val returned = navController.popBackStack()
                    if (!returned) {
                        navController.navigate(NavRoutes.HOME) {
                            popUpTo(NavRoutes.ONBOARDING) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun MainTabsPager(
    pagerState: PagerState,
    settingsSectionName: String,
    onSettingsSectionNameChange: (String) -> Unit,
    farJumpTarget: State<Int?>,
    farJumpAlpha: State<Float>,
    farJumpScale: State<Float>,
    onOpenPending: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: (() -> Unit)? = null,
    onOpenArtist: (String) -> Unit,
    onOpenTrack: (List<String>, String) -> Unit,
    onOpenAlbum: (List<String>, String) -> Unit,
    onOpenTopHistory: (ChartEntity) -> Unit,
    onOpenPulse: (ReportStep) -> Unit,
    onOpenHistory: (HistoryFilterRequest) -> Unit,
    onOpenRules: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenManualScrobble: () -> Unit = {},
    onOpenAlbumlessTracks: () -> Unit = {},
    activityViewModelOwner: ViewModelStoreOwner? = null,
) {
    val currentRoute = MainTabs[pagerState.currentPage].route
    val userScrollEnabled = mainPagerUserScrollEnabled(
        currentRoute = currentRoute,
        settingsInSubmenu = settingsSectionName != SettingsSection.MAIN.name,
    )
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        beyondViewportPageCount = 0,
        userScrollEnabled = userScrollEnabled,
        key = { page -> MainTabs[page].route },
    ) { page ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (farJumpTarget.value == page) {
                        alpha = farJumpAlpha.value
                        scaleX = farJumpScale.value
                        scaleY = farJumpScale.value
                    }
                },
        ) {
            when (page) {
                0 -> HomeScreen(
                    onOpenPending = onOpenPending,
                    onOpenSettings = onOpenSettings,
                    onOpenSearch = onOpenSearch,
                    onOpenArtist = onOpenArtist,
                    onOpenTrack = onOpenTrack,
                    onOpenAlbum = onOpenAlbum,
                    onOpenPulse = onOpenPulse,
                    onOpenHistory = onOpenHistory,
                )

                1 -> {
                    val chartsViewModel = activityViewModelOwner?.let {
                        viewModel<ChartsViewModel>(viewModelStoreOwner = it)
                    }
                    ChartsScreen(
                        onOpenArtist = onOpenArtist,
                        onOpenTrack = onOpenTrack,
                        onOpenAlbum = onOpenAlbum,
                        onOpenTopHistory = onOpenTopHistory,
                        onOpenSettings = onOpenSettings,
                        onOpenSearch = onOpenSearch,
                        viewModel = chartsViewModel ?: viewModel(),
                    )
                }

                2 -> {
                    val historyViewModel = activityViewModelOwner?.let {
                        viewModel<HistoryViewModel>(viewModelStoreOwner = it)
                    }
                    HistoryScreen(
                        onOpenTrack = onOpenTrack,
                        onOpenSettings = onOpenSettings,
                        onOpenSearch = onOpenSearch,
                        viewModel = historyViewModel ?: viewModel(),
                    )
                }

                else -> Surface(modifier = Modifier.fillMaxSize(), color = Color.Transparent) {
                    SettingsScreen(
                        onBack = null,
                        onOpenPending = onOpenPending,
                        onOpenRules = onOpenRules,
                        onOpenOnboarding = onOpenOnboarding,
                        onOpenManualScrobble = onOpenManualScrobble,
                        onOpenAlbumlessTracks = onOpenAlbumlessTracks,
                        sectionName = settingsSectionName,
                        onSectionNameChange = onSettingsSectionNameChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun LegacyBottomNavigation(
    showMainNavigation: Boolean,
    navBarVisible: State<Boolean>,
    selectedTabRoute: String,
    tone: NavBarTone,
    onTabClick: (String) -> Unit,
) {
    val palette = navBarPalette(tone)
    val hiddenClearancePx = with(LocalDensity.current) { CapsuleBarHeight.roundToPx() }
    AnimatedVisibility(
        visible = showMainNavigation && navBarVisible.value,
        enter = slideInVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ) { fullHeight -> capsuleSlideOffset(fullHeight, hiddenClearancePx) },
        exit = slideOutVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ) { fullHeight -> capsuleSlideOffset(fullHeight, hiddenClearancePx) },
    ) {
        ShortNavigationBar(
            containerColor = palette.container,
            contentColor = palette.content,
        ) {
            MainTabs.forEach { tab ->
                val label = stringResource(tab.labelRes)
                ShortNavigationBarItem(
                    selected = selectedTabRoute == tab.route,
                    onClick = { onTabClick(tab.route) },
                    icon = {
                        NavTabIcon(
                            icon = tab.icon,
                            label = label,
                            selected = selectedTabRoute == tab.route,
                        )
                    },
                    label = { Text(label) },
                    colors = ShortNavigationBarItemDefaults.colors(
                        selectedIconColor = palette.activeContent,
                        selectedTextColorTopIconPosition = palette.activeContent,
                        selectedTextColorStartIconPosition = palette.activeContent,
                        selectedIndicatorColor = palette.activeContainer,
                        unselectedIconColor = palette.inactiveContent,
                        unselectedTextColor = palette.inactiveContent,
                    ),
                )
            }
        }
    }
}

/**
 * Lee el estado de visibilidad de la barra dentro de su propio ámbito: ocultarla o mostrarla al
 * hacer scroll no recompone el NavHost ni la pantalla visible (solo esta capa).
 */
@Composable
private fun CapsuleBottomNavigation(
    showMainNavigation: Boolean,
    navBarVisible: State<Boolean>,
    modifier: Modifier,
    selectedPosition: () -> Float,
    labelMode: TabLabelMode,
    tone: NavBarTone,
    ultraNarrow: Boolean,
    onTabClick: (String) -> Unit,
    maxWidth: Dp,
) {
    val hiddenClearancePx = with(LocalDensity.current) { CapsuleBarHeight.roundToPx() }
    AnimatedVisibility(
        visible = showMainNavigation && navBarVisible.value,
        modifier = modifier,
        enter = slideInVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ) { fullHeight -> capsuleSlideOffset(fullHeight, hiddenClearancePx) },
        exit = slideOutVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ) { fullHeight -> capsuleSlideOffset(fullHeight, hiddenClearancePx) },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = CapsuleHorizontalMargin,
                    end = CapsuleHorizontalMargin,
                    bottom = CapsuleBottomMargin,
                    top = 8.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            CapsuleNavBar(
                selectedPosition = selectedPosition,
                labelMode = labelMode,
                ultraNarrow = ultraNarrow,
                onTabClick = onTabClick,
                tone = tone,
                maxWidth = maxWidth,
            )
        }
    }
}

/**
 * Cápsula vertical fija a la izquierda. Reserva siempre su ancho más márgenes para que el
 * contenido no pase por debajo ni cambie de ancho; el scroll no la oculta. Respeta el área segura
 * que ya aplica `AppRoot` (cámara, barra de navegación lateral y rotación).
 */
@Composable
private fun VerticalCapsuleNavigation(
    showMainNavigation: Boolean,
    availableHeight: Dp,
    selectedPosition: () -> Float,
    labelMode: TabLabelMode,
    tone: NavBarTone,
    onTabClick: (String) -> Unit,
) {
    val edgeMarginPx = with(LocalDensity.current) { CapsuleHorizontalMargin.roundToPx() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = CapsuleHorizontalMargin,
                end = CapsuleVerticalContentMargin,
                top = CapsuleVerticalMargin,
                bottom = CapsuleVerticalMargin,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimatedVisibility(
            visible = showMainNavigation,
            enter = slideInHorizontally(
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            ) { -(it + edgeMarginPx) },
            exit = slideOutHorizontally(
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            ) { -(it + edgeMarginPx) },
        ) {
            CapsuleNavBar(
                selectedPosition = selectedPosition,
                labelMode = labelMode,
                ultraNarrow = false,
                onTabClick = onTabClick,
                tone = tone,
                orientation = CapsuleOrientation.VERTICAL,
                verticalMaxHeight = availableHeight,
            )
        }
    }
}

@Composable
private fun NavTabIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean,
) {
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "navTabScale",
    )
    androidx.compose.material3.Icon(
        imageVector = icon,
        contentDescription = label,
        modifier = Modifier.scale(scale),
    )
}
