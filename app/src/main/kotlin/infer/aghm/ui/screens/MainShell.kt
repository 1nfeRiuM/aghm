package infer.aghm.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.rememberHyperBackdrop
import infer.aghm.ui.navigation.AghmRoute
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ContactsFill
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.Log
import top.yukonga.miuix.kmp.icon.symbol.SettingsFill
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
fun MainShell(
    viewModel: AghmViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val backStack = rememberNavBackStack<AghmRoute>(AghmRoute.Main)
    val navCornerRadius = rememberNavSystemCornerRadius()
    val scope = rememberCoroutineScope()

    val pushRoute: (AghmRoute) -> Unit = { route ->
        if (route !in backStack) {
            backStack.add(route)
        }
    }
    val popRoute: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    LaunchedEffect(state.toastMessage) {
        if (state.toastMessage != null) {
            delay(2600)
            viewModel.clearToast()
        }
    }

    val effects = NavDisplayEffects(
        enableCornerClip = true,
        cornerClipRadius = navCornerRadius,
        cornerClipMode = NavCornerClipMode.Leading,
        dimAmount = 0.45f,
        blockInputDuringTransition = true,
        backdropColor = MiuixTheme.colorScheme.surface,
    )

    Box(modifier = Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
        NavDisplay(
            backStack = backStack,
            onBack = popRoute,
            transition = NavTransitions.MiuixDefault,
            effects = effects,
        ) {
            entry<AghmRoute.Main>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                MainTabsHost(
                    viewModel = viewModel,
                    onOpenClientDetail = { name -> pushRoute(AghmRoute.ClientDetail(name)) },
                    onOpenDnsSettings = { pushRoute(AghmRoute.DnsSettings) },
                    onOpenFiltering = { pushRoute(AghmRoute.Filtering) },
                    onOpenServers = { pushRoute(AghmRoute.Servers) },
                    onOpenAccessControl = { pushRoute(AghmRoute.AccessControl) },
                    onOpenThemeSettings = { pushRoute(AghmRoute.ThemeSettings) },
                )
            }

            entry<AghmRoute.ClientDetail>(
                transition = NavTransitions.Expansion,
                swipeDismiss = NavSwipeDirection.LeftToRight,
            ) { route ->
                ClientDetailScreen(
                    viewModel = viewModel,
                    clientName = route.clientName,
                    onBack = popRoute,
                )
            }

            entry<AghmRoute.DnsSettings>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                DnsSettingsScreen(viewModel = viewModel, onBack = popRoute)
            }

            entry<AghmRoute.Filtering>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                FilteringScreen(viewModel = viewModel, onBack = popRoute)
            }

            entry<AghmRoute.Servers>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                ServersScreen(viewModel = viewModel, onBack = popRoute)
            }

            entry<AghmRoute.AccessControl>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                AccessControlScreen(viewModel = viewModel, onBack = popRoute)
            }

            entry<AghmRoute.ThemeSettings>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                ThemeSettingsScreen(viewModel = viewModel, onBack = popRoute)
            }
        }

        // Floating HyperOS toast pill
        AnimatedVisibility(
            visible = state.toastMessage != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 96.dp, start = 24.dp, end = 24.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.92f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = state.toastMessage.orEmpty(),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.surface,
                )
            }
        }
    }
}

@Composable
private fun MainTabsHost(
    viewModel: AghmViewModel,
    onOpenClientDetail: (String?) -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenFiltering: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenAccessControl: () -> Unit,
    onOpenThemeSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val scope = rememberCoroutineScope()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = pagerState.currentPage != 0,
        onBackCompleted = {
            scope.launch { pagerState.springAnimateToPage(0) }
        },
    )

    val homeIcon = remember { MiuixIcons.Symbol.HomeFill.toImageVector() }
    val logIcon = remember { MiuixIcons.Symbol.Log.toImageVector() }
    val clientsIcon = remember { MiuixIcons.Symbol.ContactsFill.toImageVector() }
    val settingsIcon = remember { MiuixIcons.Symbol.SettingsFill.toImageVector() }

    val glassItems = remember(homeIcon, logIcon, clientsIcon, settingsIcon) {
        listOf(
            GlassNavigationItem(icon = homeIcon, label = "Обзор"),
            GlassNavigationItem(icon = logIcon, label = "Журнал"),
            GlassNavigationItem(icon = clientsIcon, label = "Клиенты"),
            GlassNavigationItem(icon = settingsIcon, label = "Ещё"),
        )
    }

    val navItems = remember(homeIcon, logIcon, clientsIcon, settingsIcon) {
        listOf(
            NavigationItem("Обзор", homeIcon),
            NavigationItem("Журнал", logIcon),
            NavigationItem("Клиенты", clientsIcon),
            NavigationItem("Ещё", settingsIcon),
        )
    }

    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )

    Scaffold(
        bottomBar = {
            if (state.uiPrefs.useGlass) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    GlassNavigationBar(
                        items = glassItems,
                        selectedIndex = pagerState.currentPage,
                        onSelect = { idx ->
                            scope.launch { pagerState.springAnimateToPage(idx) }
                        },
                        backdrop = backdrop,
                    )
                }
            } else {
                NavigationBar(
                    mode = NavigationBarDisplayMode.IconAndText,
                ) {
                    navItems.forEachIndexed { idx, item ->
                        NavigationBarItem(
                            selected = pagerState.currentPage == idx,
                            onClick = { scope.launch { pagerState.springAnimateToPage(idx) } },
                            icon = item.icon,
                            label = item.label,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            HorizontalPager(
                state = pagerState,
                flingBehavior = flingBehavior,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (page) {
                    0 -> DashboardScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenServers = onOpenServers,
                        onOpenClientsTab = { scope.launch { pagerState.springAnimateToPage(2) } },
                    )
                    1 -> QueryLogScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                    )
                    2 -> ClientsScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenClientDetail = onOpenClientDetail,
                    )
                    3 -> SettingsScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenServers = onOpenServers,
                        onOpenDnsSettings = onOpenDnsSettings,
                        onOpenFiltering = onOpenFiltering,
                        onOpenAccessControl = onOpenAccessControl,
                        onOpenThemeSettings = onOpenThemeSettings,
                    )
                }
            }
        }
    }
}
