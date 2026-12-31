package infer.aghm.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.StatsResponse
import infer.aghm.data.model.UiPreferences
import infer.aghm.data.model.UpdateUiState
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.*
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp,
    onOpenServers: () -> Unit,
    onOpenClientsTab: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)
    val pullState = rememberPullToRefreshState(refreshThreshold = 0.25f)

    var showPauseSheet by remember { mutableStateOf(false) }
    var showResetStatsDialog by remember { mutableStateOf(false) }
    var topActivityTab by remember { mutableIntStateOf(0) }
    var showAllTopSheet by remember { mutableStateOf(false) }

    val activeServer = state.activeServer
    val status = state.status
    val stats = state.stats

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = activeServer?.name ?: "AGHM",
                subtitle = status?.let { "v${it.version.trimStart('v', 'V')} • DNS :${it.dnsPort}" }
                    ?: (activeServer?.normalizedBaseUrl ?: "Сервер не настроен"),
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                actions = {
                    HyperActionIconButton(
                        uiPrefs = state.uiPrefs,
                        symbol = MiuixIcons.Symbol.NetworkControl,
                        contentDescription = "Серверы",
                        onClick = onOpenServers,
                    )
                    if (activeServer != null) {
                        HyperActionIconButton(
                            uiPrefs = state.uiPrefs,
                            symbol = MiuixIcons.Symbol.Refresh,
                            contentDescription = "Обновить",
                            onClick = { viewModel.refreshAll() },
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            if (activeServer == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp)
                        .padding(bottom = outerBottomPadding + 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.ShieldFill),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "Подключите AdGuard Home",
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Добавьте сервер 1nfeRiuM/AdGuardHome для управления политиками шифрованного DNS, SNI-прокси, лимитами QPS и квотами.",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    TextButton(
                        text = "Добавить сервер",
                        onClick = onOpenServers,
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else {
                PullToRefresh(
                    isRefreshing = state.isLoadingDashboard,
                    onRefresh = { viewModel.refreshDashboard() },
                    pullToRefreshState = pullState,
                    refreshTexts = RUSSIAN_REFRESH_TEXTS,
                    contentPadding = innerPadding,
                ) {
                    LazyColumn(
                        state = lazyListState,
                        overscrollEffect = null,
                        modifier = Modifier
                            .scrollEndHaptic()
                            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = innerPadding.calculateTopPadding() + 8.dp,
                            bottom = outerBottomPadding + 40.dp,
                            start = 12.dp,
                            end = 12.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val upd = state.updateState
                        if (upd is UpdateUiState.Available) {
                            item(key = "update_banner") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Доступно обновление v${upd.version}",
                                                style = MiuixTheme.textStyles.headline2,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            if (upd.releaseNotes.isNotBlank()) {
                                                Text(
                                                    text = upd.releaseNotes.lineSequence().firstOrNull().orEmpty(),
                                                    style = MiuixTheme.textStyles.footnote1,
                                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        if (upd.apkUrl != null) {
                                            TextButton(
                                                text = "Обновить",
                                                onClick = { viewModel.downloadAndInstallUpdate(upd.apkUrl, upd.version) },
                                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.dashboardError != null) {
                            item(key = "dash_error") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(14.dp),
                                ) {
                                    Text(
                                        text = "Ошибка подключения",
                                        style = MiuixTheme.textStyles.headline2,
                                        color = Color(0xFFE53935),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = state.dashboardError.orEmpty(),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }

                        item(key = "protection_hero") {
                            val enabled = status?.protectionEnabled ?: false
                            val accent by animateColorAsState(
                                targetValue = if (enabled) Color(0xFF2E9B5F) else Color(0xFFE53935),
                                animationSpec = spring(stiffness = 300f),
                                label = "protectionAccent",
                            )
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = rememberSymbolPainter(
                                                if (enabled) MiuixIcons.Symbol.ShieldFill else MiuixIcons.Symbol.Pause,
                                            ),
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (enabled) "Защита активна" else "Защита приостановлена",
                                            style = MiuixTheme.textStyles.title3,
                                            fontWeight = FontWeight.Bold,
                                            color = MiuixTheme.colorScheme.onSurface,
                                        )
                                        val pauseSec = (status?.protectionDisabledDuration ?: 0L) / 1000L
                                        val sub = when {
                                            enabled -> state.tlsStatus?.serverName?.takeIf { it.isNotBlank() }?.let { "DoT/DoH: $it" } ?: "DNS-фильтрация работает"
                                            pauseSec > 0 -> "Возобновится через ${pauseSec / 60}м ${pauseSec % 60}с"
                                            else -> "Приостановлена вручную"
                                        }
                                        Text(
                                            text = sub,
                                            style = MiuixTheme.textStyles.footnote1,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { wantEnable ->
                                            if (wantEnable) {
                                                viewModel.setProtection(true)
                                            } else {
                                                showPauseSheet = true
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        if (stats != null) {
                            item(key = "metrics_row_1") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    StatMetricCard(
                                        title = "DNS-запросы",
                                        value = formatCompactNumber(stats.numDnsQueries),
                                        subtitle = "Всего за период",
                                        accentColor = MiuixTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatMetricCard(
                                        title = "Заблокировано",
                                        value = formatCompactNumber(stats.totalBlocked),
                                        subtitle = String.format(Locale.US, "%.1f%% от всех", stats.blockedPercent),
                                        accentColor = Color(0xFFE53935),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            item(key = "metrics_row_2") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    StatMetricCard(
                                        title = "Ср. время ответа",
                                        value = String.format(Locale.US, "%.1f мс", stats.avgProcessingTime * 1000.0),
                                        subtitle = "Обработка DNS",
                                        accentColor = Color(0xFF00897B),
                                        modifier = Modifier.weight(1f),
                                    )
                                    val policyClients = state.clients.count { it.dnsPolicy?.isActive == true }
                                    StatMetricCard(
                                        title = "Политики DNS",
                                        value = "$policyClients / ${state.clients.size}",
                                        subtitle = "Клиенты с политикой",
                                        accentColor = Color(0xFF7B61FF),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            if (stats.dnsQueries.isNotEmpty()) {
                                item(key = "chart_title") { SmallTitle(text = "Активность DNS") }
                                item(key = "chart_card") {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        insideMargin = PaddingValues(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (stats.timeUnits == "days") "По дням" else "По часам",
                                                style = MiuixTheme.textStyles.headline2,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                StatusPill("Запросы", MiuixTheme.colorScheme.primary.copy(alpha = 0.15f), MiuixTheme.colorScheme.primary)
                                                StatusPill("Блок", Color(0xFFE53935).copy(alpha = 0.15f), Color(0xFFE53935))
                                            }
                                        }
                                        Spacer(Modifier.height(14.dp))
                                        HourlyQueriesChart(
                                            queries = stats.dnsQueries,
                                            blocked = stats.blockedFiltering,
                                            timeUnits = stats.timeUnits,
                                        )
                                    }
                                }
                            }

                            // Unified Compact Top Activity Card (4 tabs + swipeable pager + progress bars)
                            item(key = "top_activity_title") { SmallTitle(text = "Топ активности") }
                            item(key = "top_activity_card") {
                                TopActivityCard(
                                    stats = stats,
                                    uiPrefs = state.uiPrefs,
                                    backdrop = backdrop,
                                    selectedTab = topActivityTab,
                                    onSelectTab = { topActivityTab = it },
                                    onShowAll = { showAllTopSheet = true },
                                )
                            }

                            item(key = "quick_actions_title") { SmallTitle(text = "Быстрые действия") }
                            item(key = "quick_actions_card") {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    ArrowPreference(
                                        title = "Клиенты и политики DNS",
                                        summary = "SNI-прокси, QPS-лимиты, квоты, перезаписи",
                                        onClick = onOpenClientsTab,
                                    )
                                    ArrowPreference(
                                        title = "Сбросить статистику",
                                        summary = "Очистить все счётчики запросов",
                                        onClick = { showResetStatsDialog = true },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Truly Glass Pause Protection Sheet
        HyperBottomSheet(
            show = showPauseSheet,
            title = "Приостановить защиту",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismissRequest = { showPauseSheet = false },
        ) {
            val options = listOf(
                "На 1 минуту" to 60_000L,
                "На 5 минут" to 5 * 60_000L,
                "На 15 минут" to 15 * 60_000L,
                "На 1 час" to 60 * 60_000L,
                "До включения вручную" to 0L,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                options.forEach { (label, ms) ->
                    GlassDialogButton(
                        onClick = {
                            showPauseSheet = false
                            viewModel.setProtection(enabled = false, durationMs = if (ms > 0L) ms else null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = label, style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }

        // All Top Activity Sheet (truly glass)
        if (stats != null) {
            val tabNames = listOf("Запросы", "Блоки", "Клиенты", "Апстримы")
            val fullList = remember(stats, topActivityTab) {
                extractTopActivityEntries(stats, topActivityTab)
            }
            val barColor = if (topActivityTab == 1) Color(0xFFE53935) else MiuixTheme.colorScheme.primary
            HyperBottomSheet(
                show = showAllTopSheet,
                title = "Топ: ${tabNames[topActivityTab]}",
                uiPrefs = state.uiPrefs,
                backdrop = backdrop,
                onDismissRequest = { showAllTopSheet = false },
                expandableToFull = true,
            ) {
                val maxCount = (fullList.firstOrNull()?.second ?: 1L).coerceAtLeast(1L)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(fullList, key = { it.first }) { (name, count) ->
                        TopActivityBarRow(
                            name = name,
                            count = count,
                            maxCount = maxCount,
                            accentColor = barColor,
                        )
                    }
                }
            }
        }

        HyperConfirmDialog(
            show = showResetStatsDialog,
            title = "Сбросить статистику?",
            summary = "Все накопленные счётчики DNS-запросов и графики будут очищены.",
            confirmText = "Сбросить",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismiss = { showResetStatsDialog = false },
            onConfirm = {
                showResetStatsDialog = false
                viewModel.resetStats()
            },
        )
    }
}

private fun extractTopActivityEntries(stats: StatsResponse, tab: Int): List<Pair<String, Long>> {
    val source = when (tab) {
        0 -> stats.topQueriedDomains
        1 -> stats.topBlockedDomains
        2 -> stats.topClients
        else -> stats.topUpstreamsResponses
    }
    return source.mapNotNull { map ->
        val e = map.entries.firstOrNull() ?: return@mapNotNull null
        e.key to e.value
    }
}

@Composable
private fun TopActivityCard(
    stats: StatsResponse,
    uiPrefs: UiPreferences,
    backdrop: LayerBackdrop?,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onShowAll: () -> Unit,
) {
    val tabs = remember { listOf("Запросы", "Блоки", "Клиенты", "Апстримы") }
    val pagerState = rememberPagerState(initialPage = selectedTab, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != selectedTab) {
            onSelectTab(pagerState.currentPage)
        }
    }

    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f)),
        insideMargin = PaddingValues(14.dp),
    ) {
        HyperSegmentedTabs(
            tabs = tabs,
            selectedIndex = pagerState.currentPage,
            onSelect = { idx ->
                onSelectTab(idx)
                scope.launch { pagerState.springAnimateToPage(idx) }
            },
            backdrop = backdrop,
            useGlass = uiPrefs.useGlass,
        )
        Spacer(Modifier.height(14.dp))
        HorizontalPager(
            state = pagerState,
            flingBehavior = flingBehavior,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val allItems = remember(stats, page) { extractTopActivityEntries(stats, page) }
            val visibleItems = remember(allItems) { allItems.take(4) }
            val maxCount = (allItems.firstOrNull()?.second ?: 1L).coerceAtLeast(1L)
            val accentColor = if (page == 1) Color(0xFFE53935) else MiuixTheme.colorScheme.primary

            Column(modifier = Modifier.fillMaxWidth()) {
                if (visibleItems.isEmpty()) {
                    Text(
                        text = "Нет данных за выбранный период",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        visibleItems.forEach { (name, count) ->
                            TopActivityBarRow(
                                name = name,
                                count = count,
                                maxCount = maxCount,
                                accentColor = accentColor,
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassSheetDivider()
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onShowAll)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${visibleItems.size} из ${allItems.size}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = "Все записи >",
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopActivityBarRow(
    name: String,
    count: Long,
    maxCount: Long,
    accentColor: Color,
) {
    val ratio = (count.toFloat() / maxCount.toFloat()).coerceIn(0.03f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = name,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = formatCompactNumber(count),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MiuixTheme.colorScheme.secondaryContainer),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(ratio)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(accentColor),
            )
        }
    }
}
