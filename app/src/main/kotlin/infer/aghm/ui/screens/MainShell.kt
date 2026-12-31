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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.rememberHyperBackdrop
import infer.aghm.ui.navigation.AghmRoute
import infer.aghm.ui.theme.isAghmDarkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ContactsFill
import top.yukonga.miuix.kmp.icon.symbol.Filter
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

@Stable
class AghmPagerState(
    val pagerState: PagerState,
    private val coroutineScope: CoroutineScope,
) {
    var selectedPage by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var navJob: Job? = null

    fun animateToPage(targetIndex: Int) {
        if (targetIndex == selectedPage) return
        navJob?.cancel()
        selectedPage = targetIndex
        isNavigating = true
        navJob = coroutineScope.launch {
            val myJob = coroutineContext.job
            try {
                pagerState.springAnimateToPage(targetIndex)
            } finally {
                if (navJob == myJob) {
                    isNavigating = false
                    if (pagerState.currentPage != targetIndex) {
                        selectedPage = pagerState.currentPage
                    }
                }
            }
        }
    }

    fun syncPage() {
        if (!isNavigating && selectedPage != pagerState.currentPage) {
            selectedPage = pagerState.currentPage
        }
    }
}

@Composable
fun MainShell(
    viewModel: AghmViewModel,
) {
    val uiPrefs by viewModel.uiPrefs.collectAsStateWithLifecycle()
    val backStack = rememberNavBackStack<AghmRoute>(AghmRoute.Main)
    val navCornerRadius = rememberNavSystemCornerRadius()
    val isDark = isAghmDarkTheme(uiPrefs.colorMode)
    val surfaceColor = MiuixTheme.colorScheme.surface

    val pushRoute: (AghmRoute) -> Unit = remember(backStack) {
        { route ->
            if (route !in backStack) {
                backStack.add(route)
            }
        }
    }
    val popRoute: () -> Unit = remember(backStack) {
        {
            if (backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        }
    }

    val effects = remember(navCornerRadius, isDark, surfaceColor) {
        NavDisplayEffects(
            enableCornerClip = true,
            cornerClipRadius = if (navCornerRadius > 0.dp) navCornerRadius else 28.dp,
            cornerClipMode = NavCornerClipMode.Leading,
            dimAmount = if (isDark) 0.55f else 0.35f,
            blockInputDuringTransition = true,
            backdropColor = surfaceColor,
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(surfaceColor),
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = popRoute,
                transition = NavTransitions.MiuixDefault,
                effects = effects,
            ) {
                entry<AghmRoute.Main>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    MainTabsHost(
                        viewModel = viewModel,
                        onOpenClientDetail = { route -> pushRoute(route) },
                        onOpenDnsSettings = { pushRoute(AghmRoute.DnsSettings) },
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
                        prefillIp = route.prefillIp,
                        prefillName = route.prefillName,
                        onBack = popRoute,
                    )
                }

                entry<AghmRoute.DnsSettings>(swipeDismiss = NavSwipeDirection.LeftToRight) {
                    DnsSettingsScreen(viewModel = viewModel, onBack = popRoute)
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

            ToastOverlay(
                viewModel = viewModel,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp, start = 24.dp, end = 24.dp),
            )
        }
    }
}

@Composable
private fun ToastOverlay(
    viewModel: AghmViewModel,
    modifier: Modifier = Modifier,
) {
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2600)
            viewModel.clearToast()
        }
    }

    AnimatedVisibility(
        visible = toastMessage != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.92f))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = toastMessage.orEmpty(),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.surface,
            )
        }
    }
}

@Composable
private fun MainTabsHost(
    viewModel: AghmViewModel,
    onOpenClientDetail: (AghmRoute.ClientDetail) -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenServers: () -> Unit,
    onOpenAccessControl: () -> Unit,
    onOpenThemeSettings: () -> Unit,
) {
    val uiPrefs by viewModel.uiPrefs.collectAsStateWithLifecycle()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
    val scope = rememberCoroutineScope()
    val mainPagerState = remember(pagerState, scope) { AghmPagerState(pagerState, scope) }
    val backdrop = rememberHyperBackdrop(uiPrefs)
    var isSearchOverlayOpen by remember { mutableStateOf(false) }

    LaunchedEffect(mainPagerState) {
        snapshotFlow { mainPagerState.pagerState.currentPage }
            .collect { mainPagerState.syncPage() }
    }

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = mainPagerState.selectedPage != 0,
        onBackCompleted = { mainPagerState.animateToPage(0) },
    )

    val homeIcon = remember { MiuixIcons.Symbol.HomeFill.toImageVector() }
    val logIcon = remember { MiuixIcons.Symbol.Log.toImageVector() }
    val filterIcon = remember { MiuixIcons.Symbol.Filter.toImageVector() }
    val clientsIcon = remember { MiuixIcons.Symbol.ContactsFill.toImageVector() }
    val settingsIcon = remember { MiuixIcons.Symbol.SettingsFill.toImageVector() }

    val glassItems = remember(homeIcon, logIcon, filterIcon, clientsIcon, settingsIcon) {
        listOf(
            GlassNavigationItem(icon = homeIcon, label = "Обзор"),
            GlassNavigationItem(icon = logIcon, label = "Журнал"),
            GlassNavigationItem(icon = filterIcon, label = "Фильтры"),
            GlassNavigationItem(icon = clientsIcon, label = "Клиенты"),
            GlassNavigationItem(icon = settingsIcon, label = "Настройки"),
        )
    }

    val navItems = remember(homeIcon, logIcon, filterIcon, clientsIcon, settingsIcon) {
        listOf(
            NavigationItem("Обзор", homeIcon),
            NavigationItem("Журнал", logIcon),
            NavigationItem("Фильтры", filterIcon),
            NavigationItem("Клиенты", clientsIcon),
            NavigationItem("Настройки", settingsIcon),
        )
    }

    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (uiPrefs.useGlass) {
                GlassNavigationBar(
                    items = glassItems,
                    selectedIndex = mainPagerState.selectedPage,
                    onSelect = { idx -> mainPagerState.animateToPage(idx) },
                    backdrop = backdrop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
            } else {
                NavigationBar(
                    mode = NavigationBarDisplayMode.IconAndText,
                ) {
                    navItems.forEachIndexed { idx, item ->
                        NavigationBarItem(
                            selected = mainPagerState.selectedPage == idx,
                            onClick = { mainPagerState.animateToPage(idx) },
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
                userScrollEnabled = !isSearchOverlayOpen,
                flingBehavior = flingBehavior,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (page) {
                    0 -> DashboardScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenServers = onOpenServers,
                        onOpenClientsTab = { mainPagerState.animateToPage(3) },
                    )
                    1 -> QueryLogScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                        onSearchExpandedChange = { isSearchOverlayOpen = it },
                    )
                    2 -> FilteringScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                    )
                    3 -> ClientsScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenClientDetail = onOpenClientDetail,
                        onSearchExpandedChange = { isSearchOverlayOpen = it },
                    )
                    4 -> SettingsScreen(
                        viewModel = viewModel,
                        outerBottomPadding = innerPadding.calculateBottomPadding(),
                        onOpenServers = onOpenServers,
                        onOpenDnsSettings = onOpenDnsSettings,
                        onOpenAccessControl = onOpenAccessControl,
                        onOpenThemeSettings = onOpenThemeSettings,
                    )
                }
            }
        }
    }
}
