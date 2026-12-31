package infer.aghm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.ClientEntry
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.*
import infer.aghm.ui.navigation.AghmRoute
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun ClientsScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp,
    onOpenClientDetail: (AghmRoute.ClientDetail) -> Unit,
    onSearchExpandedChange: (Boolean) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)
    val pullState = rememberPullToRefreshState(refreshThreshold = 0.25f)

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(searchExpanded) { onSearchExpandedChange(searchExpanded) }
    DisposableEffect(Unit) { onDispose { onSearchExpandedChange(false) } }
    val searchQueryState = rememberTextFieldState()
    var activeFilterQuery by remember { mutableStateOf("") }

    // SNI-Proxy IP prompt sheet when enabling SNI-Proxy on a client without saved IP
    var sniConfigClient by remember { mutableStateOf<ClientEntry?>(null) }
    val sniIpv4State = rememberTextFieldState()
    val sniIpv6State = rememberTextFieldState()
    var sniError by remember { mutableStateOf<String?>(null) }

    val filteredPersistent = remember(state.clients, activeFilterQuery) {
        if (activeFilterQuery.isBlank()) {
            state.clients
        } else {
            state.clients.filter { c ->
                c.name.contains(activeFilterQuery, ignoreCase = true) ||
                    c.ids.any { it.contains(activeFilterQuery, ignoreCase = true) } ||
                    c.tags.any { it.contains(activeFilterQuery, ignoreCase = true) }
            }
        }
    }

    val filteredAuto = remember(state.autoClients, activeFilterQuery) {
        if (activeFilterQuery.isBlank()) {
            state.autoClients
        } else {
            state.autoClients.filter { a ->
                a.name.contains(activeFilterQuery, ignoreCase = true) ||
                    a.ip.contains(activeFilterQuery, ignoreCase = true) ||
                    a.source.contains(activeFilterQuery, ignoreCase = true)
            }
        }
    }

    fun handleSniToggle(client: ClientEntry, enable: Boolean) {
        val currentSni = client.dnsPolicy?.sniProxy
        if (!enable) {
            scope.launch {
                viewModel.setClientSniProxy(client.name, enabled = false)
            }
            return
        }
        val hasSavedIp = !currentSni?.ipv4.isNullOrBlank() || !currentSni?.ipv6.isNullOrBlank()
        if (hasSavedIp) {
            // Preserves previously saved IPv4/IPv6 & all policy settings!
            scope.launch {
                viewModel.setClientSniProxy(client.name, enabled = true)
            }
        } else {
            sniIpv4State.setTextAndPlaceCursorAtEnd(currentSni?.ipv4.orEmpty())
            sniIpv6State.setTextAndPlaceCursorAtEnd(currentSni?.ipv6.orEmpty())
            sniError = null
            sniConfigClient = client
        }
    }

    val newClientRoute = remember { AghmRoute.ClientDetail(clientName = null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                HyperTopAppBar(
                    title = "Клиенты",
                    subtitle = "${state.clients.size} постоянных • ${state.autoClients.size} обнаружено",
                    uiPrefs = state.uiPrefs,
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                    lazyListState = lazyListState,
                    contentModifier = Modifier.glassSearchBarTransition(
                        expanded = searchExpanded,
                        blurEnabled = state.uiPrefs.enableBlur,
                    ) { 1f },
                    actions = {
                        if (state.activeServer != null) {
                            HyperActionIconButton(
                                uiPrefs = state.uiPrefs,
                                symbol = MiuixIcons.Symbol.Search,
                                contentDescription = "Поиск клиентов",
                                onClick = {
                                    searchQueryState.setTextAndPlaceCursorAtEnd(activeFilterQuery)
                                    searchExpanded = true
                                },
                            )
                            HyperActionIconButton(
                                uiPrefs = state.uiPrefs,
                                symbol = MiuixIcons.Symbol.Refresh,
                                contentDescription = "Обновить",
                                onClick = { viewModel.refreshClients() },
                            )
                        }
                    },
                )
            },
            floatingActionButton = {
                Box(modifier = Modifier.padding(bottom = outerBottomPadding + 16.dp)) {
                    // Use surfaceContainer so blue FAB color appears only near the very end of collapse!
                    val fabModifier = Modifier.navTransitionSource(
                        route = newClientRoute,
                        cornerRadius = 0.dp,
                        containerColor = MiuixTheme.colorScheme.surfaceContainer,
                        shape = CircleShape,
                        sourceKey = "fab_new_client",
                    )
                    if (state.uiPrefs.useGlass) {
                        GlassFloatingActionButton(
                            onClick = { onOpenClientDetail(newClientRoute) },
                            backdrop = backdrop,
                            modifier = fabModifier,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                                contentDescription = "Добавить клиента",
                                tint = MiuixTheme.colorScheme.onPrimary,
                            )
                        }
                    } else {
                        FloatingActionButton(
                            onClick = { onOpenClientDetail(newClientRoute) },
                            modifier = fabModifier,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                                contentDescription = "Добавить клиента",
                                tint = MiuixTheme.colorScheme.onPrimary,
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
                PullToRefresh(
                    isRefreshing = state.isLoadingClients,
                    onRefresh = { viewModel.refreshClients() },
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
                            bottom = outerBottomPadding + 96.dp,
                            start = 12.dp,
                            end = 12.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "clients_tabs") {
                            HyperSegmentedTabs(
                                tabs = listOf("Все", "Постоянные", "Обнаружены"),
                                selectedIndex = selectedTab,
                                onSelect = { selectedTab = it },
                                backdrop = backdrop,
                                useGlass = state.uiPrefs.useGlass,
                            )
                        }

                        if (activeFilterQuery.isNotBlank()) {
                            item(key = "active_client_filter") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Поиск: $activeFilterQuery",
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Сбросить",
                                            style = MiuixTheme.textStyles.footnote1,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFE53935),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    activeFilterQuery = ""
                                                    searchQueryState.setTextAndPlaceCursorAtEnd("")
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedTab == 0 || selectedTab == 1) {
                            item(key = "persistent_title") {
                                SmallTitle(text = "Постоянные (${filteredPersistent.size})")
                            }

                            if (filteredPersistent.isEmpty() && !state.isLoadingClients) {
                                item(key = "empty_clients") {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        insideMargin = PaddingValues(18.dp),
                                    ) {
                                        Text(
                                            text = state.clientsError ?: "Нет постоянных клиентов. Нажмите +, чтобы добавить клиента.",
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            } else {
                                items(
                                    items = filteredPersistent,
                                    key = { "client_${it.name}" },
                                    contentType = { "persistent_client" },
                                ) { client ->
                                    val destination = AghmRoute.ClientDetail(clientName = client.name)
                                    ClientPolicyCard(
                                        client = client,
                                        modifier = Modifier.navTransitionSource(
                                            route = destination,
                                            cornerRadius = CardDefaults.CornerRadius,
                                            containerColor = MiuixTheme.colorScheme.surfaceContainer,
                                            sourceKey = "client_${client.name}",
                                        ),
                                        onClick = { onOpenClientDetail(destination) },
                                        onToggleSniProxy = { enable -> handleSniToggle(client, enable) },
                                    )
                                }
                            }
                        }

                        if (selectedTab == 0 || selectedTab == 2) {
                            if (filteredAuto.isNotEmpty()) {
                                item(key = "auto_title") {
                                    SmallTitle(text = "Обнаружены в сети (${filteredAuto.size})")
                                }
                                item(key = "auto_card") {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        filteredAuto.take(30).forEach { auto ->
                                            BasicComponent(
                                                title = auto.name.ifBlank { auto.ip },
                                                summary = "${auto.ip} • ${auto.source}",
                                                endActions = {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                            .clickable {
                                                                onOpenClientDetail(
                                                                    AghmRoute.ClientDetail(
                                                                        clientName = null,
                                                                        prefillIp = auto.ip,
                                                                        prefillName = auto.name.ifBlank { auto.ip },
                                                                    ),
                                                                )
                                                            }
                                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                                    ) {
                                                        Text(
                                                            text = "Настроить",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MiuixTheme.colorScheme.primary,
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Glass SNI-Proxy setup sheet (when enabling SNI-Proxy for a client with no saved IP yet)
            val sniTarget = sniConfigClient
            HyperBottomSheet(
                show = sniTarget != null,
                title = "SNI-прокси: ${sniTarget?.name.orEmpty()}",
                uiPrefs = state.uiPrefs,
                backdrop = backdrop,
                onDismissRequest = { sniConfigClient = null },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Укажите IP-адрес SNI-прокси. Все ранее заданные настройки политики клиента сохранятся.",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Column {
                        LabeledFieldHeader("IPv4 адрес SNI-прокси")
                        TextField(
                            state = sniIpv4State,
                            label = "Например, 185.58.204.40",
                            useLabelAsPlaceholder = true,
                        )
                    }
                    Column {
                        LabeledFieldHeader("IPv6 адрес SNI-прокси (опционально)")
                        TextField(
                            state = sniIpv6State,
                            label = "Например, 2001:db8::1",
                            useLabelAsPlaceholder = true,
                        )
                    }
                    if (sniError != null) {
                        Text(sniError.orEmpty(), style = MiuixTheme.textStyles.footnote1, color = Color(0xFFE53935))
                    }
                    GlassDialogButton(
                        onClick = {
                            val ipv4 = sniIpv4State.text.toString().trim()
                            val ipv6 = sniIpv6State.text.toString().trim()
                            if (ipv4.isBlank() && ipv6.isBlank()) {
                                sniError = "Укажите хотя бы один IPv4 или IPv6 адрес"
                                return@GlassDialogButton
                            }
                            val targetName = sniTarget?.name ?: return@GlassDialogButton
                            scope.launch {
                                val res = viewModel.setClientSniProxy(
                                    name = targetName,
                                    enabled = true,
                                    ipv4 = ipv4,
                                    ipv6 = ipv6,
                                )
                                res.onSuccess {
                                    sniConfigClient = null
                                }.onFailure {
                                    sniError = it.message ?: "Ошибка включения SNI-прокси"
                                }
                            }
                        },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Включить SNI-прокси", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }

        // Native Miuix GlassSearchOverlay for Clients
        val searchListState = rememberLazyListState()
        val searchBarSpace = GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        GlassSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = {
                searchExpanded = false
                activeFilterQuery = searchQueryState.text.toString().trim()
            },
            label = "Имя, ClientID, IP, MAC, тег...",
            scrollMaterialThreshold = GlassSearchOverlayDefaults.VerticalPadding,
            scrollOffset = {
                when {
                    searchListState.layoutInfo.totalItemsCount == 0 -> 0f
                    searchListState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                    else -> searchListState.firstVisibleItemScrollOffset.toFloat()
                }
            },
            topInsets = WindowInsets.statusBars,
            blurEnabled = state.uiPrefs.enableBlur,
            searchIcon = MiuixIcons.Symbol.Search.toImageVector(),
            closeIcon = MiuixIcons.Symbol.Close.toImageVector(),
            queryState = searchQueryState,
        ) { query ->
            val matching = remember(query, state.clients) {
                if (query.isBlank()) {
                    state.clients
                } else {
                    state.clients.filter { c ->
                        c.name.contains(query, ignoreCase = true) ||
                            c.ids.any { it.contains(query, ignoreCase = true) }
                    }
                }
            }
            LazyColumn(
                state = searchListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = statusTop + searchBarSpace + 8.dp,
                    bottom = outerBottomPadding + 24.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(matching, key = { "sc_${it.name}" }) { client ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            searchExpanded = false
                            onOpenClientDetail(AghmRoute.ClientDetail(clientName = client.name))
                        },
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        Text(client.name, style = MiuixTheme.textStyles.headline2, fontWeight = FontWeight.SemiBold)
                        Text(
                            client.ids.joinToString(", "),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClientPolicyCard(
    client: ClientEntry,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleSniProxy: (Boolean) -> Unit,
) {
    val policy = client.dnsPolicy
    val usage = client.dnsPolicyUsage
    val sniEnabled = policy?.sniProxy?.enabled == true
    val idsText = remember(client.ids) { client.ids.joinToString(", ") }
    val usageSummary = remember(usage?.accepted, usage?.rejected) {
        if (usage != null) {
            "Принято: ${formatCompactNumber(usage.accepted)} • Отклонено: ${formatCompactNumber(usage.rejected)}"
        } else {
            ""
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = client.name,
                    style = MiuixTheme.textStyles.headline1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = idsText,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "SNI-прокси",
                    fontSize = 11.sp,
                    color = if (sniEnabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Switch(
                    checked = sniEnabled,
                    onCheckedChange = onToggleSniProxy,
                )
            }
        }

        if (policy != null && policy.isActive) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (sniEnabled) {
                    val ip = policy.sniProxy?.ipv4?.ifBlank { policy.sniProxy.ipv6 }.orEmpty()
                    StatusPill("SNI $ip", Color(0xFF00897B).copy(alpha = 0.16f), Color(0xFF00897B))
                }
                if (policy.disabled) {
                    StatusPill("Отключён", Color(0xFFE53935).copy(alpha = 0.14f), Color(0xFFE53935))
                }
                if (policy.rate > 0) {
                    val burstLabel = if (policy.burst > 0) "/${policy.burst}" else ""
                    StatusPill("${policy.rate}$burstLabel QPS", MiuixTheme.colorScheme.primary.copy(alpha = 0.14f), MiuixTheme.colorScheme.primary)
                }
                if (policy.rewrites.isNotEmpty()) {
                    StatusPill("${policy.rewrites.size} rewrite", Color(0xFF7B61FF).copy(alpha = 0.14f), Color(0xFF7B61FF))
                }
                if (policy.expires.isNotBlank()) {
                    StatusPill("До ${policy.expires.take(10)}", Color(0xFFFB8C00).copy(alpha = 0.14f), Color(0xFFFB8C00))
                }
            }

            if (usage != null) {
                if (policy.daily > 0L) {
                    Spacer(Modifier.height(10.dp))
                    QuotaProgressRow(label = "Дневная квота (UTC)", used = usage.today, limit = policy.daily)
                }
                if (policy.monthly > 0L) {
                    Spacer(Modifier.height(8.dp))
                    QuotaProgressRow(label = "Месячная квота (UTC)", used = usage.thisMonth, limit = policy.monthly)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = usageSummary,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
