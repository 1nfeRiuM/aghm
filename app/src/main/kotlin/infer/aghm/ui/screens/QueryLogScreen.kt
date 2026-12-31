package infer.aghm.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.QueryLogEntry
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun QueryLogScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp,
    onSearchExpandedChange: (Boolean) -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)
    val pullState = rememberPullToRefreshState(refreshThreshold = 0.25f)

    var searchExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(searchExpanded) { onSearchExpandedChange(searchExpanded) }
    DisposableEffect(Unit) { onDispose { onSearchExpandedChange(false) } }
    val searchQueryState = rememberTextFieldState(initialText = state.queryLogSearch)
    var selectedEntry by remember { mutableStateOf<QueryLogEntry?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filterTabs = remember {
        listOf(
            "Все" to "all",
            "Блок" to "blocked",
            "Перезапись" to "rewritten",
            "Белый список" to "whitelisted",
        )
    }

    // Auto-load next page when scrolling near the end
    val shouldLoadMore by remember {
        derivedStateOf {
            val total = lazyListState.layoutInfo.totalItemsCount
            val lastVisible = lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 5 && lastVisible >= total - 4
        }
    }
    LaunchedEffect(shouldLoadMore, state.isLoadingQueryLog, state.queryLogOldest) {
        if (shouldLoadMore && !state.isLoadingQueryLog && state.queryLogOldest.isNotBlank()) {
            viewModel.refreshQueryLog(reset = false)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                HyperTopAppBar(
                    title = "Журнал запросов",
                    subtitle = if (state.queryLogSearch.isNotBlank()) "Фильтр: ${state.queryLogSearch}" else "",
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
                                contentDescription = "Поиск",
                                onClick = {
                                    searchQueryState.setTextAndPlaceCursorAtEnd(state.queryLogSearch)
                                    searchExpanded = true
                                },
                            )
                            HyperActionIconButton(
                                uiPrefs = state.uiPrefs,
                                symbol = MiuixIcons.Symbol.Refresh,
                                contentDescription = "Обновить",
                                onClick = { viewModel.refreshQueryLog(reset = true) },
                            )
                            HyperActionIconButton(
                                uiPrefs = state.uiPrefs,
                                symbol = MiuixIcons.Symbol.Delete,
                                contentDescription = "Очистить журнал",
                                onClick = { showClearDialog = true },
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
                PullToRefresh(
                    isRefreshing = state.isLoadingQueryLog && state.queryLog.isEmpty(),
                    onRefresh = { viewModel.refreshQueryLog(reset = true) },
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
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.queryLogSearch.isNotBlank()) {
                            item(key = "active_search_chip") {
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
                                            text = "Поиск: ${state.queryLogSearch}",
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "Сбросить",
                                            style = MiuixTheme.textStyles.footnote1,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFE53935),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    searchQueryState.setTextAndPlaceCursorAtEnd("")
                                                    viewModel.setQueryLogSearch("")
                                                }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "filter_chips") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                itemsIndexed(filterTabs) { _, (label, key) ->
                                    val selected = state.queryLogFilter == key
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (selected) {
                                                    MiuixTheme.colorScheme.primary
                                                } else {
                                                    MiuixTheme.colorScheme.surfaceContainer
                                                },
                                            )
                                            .clickable { viewModel.setQueryLogFilter(key) }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            style = MiuixTheme.textStyles.body2,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) {
                                                MiuixTheme.colorScheme.onPrimary
                                            } else {
                                                MiuixTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        if (state.queryLog.isEmpty() && !state.isLoadingQueryLog) {
                            item(key = "empty_log") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(18.dp),
                                ) {
                                    Text(
                                        text = state.queryLogError
                                            ?: if (state.activeServer == null) "Подключите сервер AdGuard Home для просмотра журнала" else "Записей пока нет",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = state.queryLog,
                                key = { idx, item -> "${item.time}_${item.question.name}_$idx" },
                                contentType = { _, _ -> "query_log_item" },
                            ) { _, entry ->
                                QueryLogItemCard(
                                    entry = entry,
                                    onClick = { selectedEntry = entry },
                                )
                            }

                            if (state.isLoadingQueryLog && state.queryLog.isNotEmpty()) {
                                item(key = "loading_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(size = 22.dp, strokeWidth = 2.5.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Truly Glass Query Detail BottomSheet
            val inspecting = selectedEntry
            HyperBottomSheet(
                show = inspecting != null,
                title = inspecting?.question?.displayName.orEmpty(),
                uiPrefs = state.uiPrefs,
                backdrop = backdrop,
                onDismissRequest = { selectedEntry = null },
            ) {
                if (inspecting != null) {
                    val clientQuery = inspecting.clientId.ifBlank { inspecting.client }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassSheetInfoRow(
                            title = "Тип и статус",
                            value = "${inspecting.question.type} • ${inspecting.status.ifBlank { "OK" }} • ${formatQueryTime(inspecting.time)}",
                        )
                        GlassSheetInfoRow(
                            title = "Клиент",
                            value = buildString {
                                val cname = inspecting.clientInfo?.name.orEmpty()
                                if (cname.isNotBlank()) append("$cname • ")
                                append(inspecting.client)
                                if (inspecting.clientId.isNotBlank()) append(" (ID: ${inspecting.clientId})")
                                if (inspecting.clientProto.isNotBlank()) append(" [${inspecting.clientProto.uppercase()}]")
                            },
                        )
                        GlassSheetInfoRow(
                            title = "Причина и задержка",
                            value = "${translateQueryReason(inspecting.reason)} • ${formatElapsedMs(inspecting.elapsedMs)}${if (inspecting.cached) " • Кэш" else ""}",
                        )
                        if (inspecting.upstream.isNotBlank()) {
                            GlassSheetInfoRow(title = "Upstream", value = inspecting.upstream)
                        }
                        if (inspecting.answer.isNotEmpty()) {
                            GlassSheetInfoRow(
                                title = "Ответы DNS",
                                value = inspecting.answer.joinToString("\n") { "${it.type}: ${it.value} (TTL ${it.ttl})" },
                            )
                        }
                        if (inspecting.rules.isNotEmpty()) {
                            GlassSheetInfoRow(
                                title = "Сработавшие правила",
                                value = inspecting.rules.joinToString("\n") { it.text },
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassDialogButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Domain", inspecting.question.displayName))
                                    selectedEntry = null
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Скопировать", style = MiuixTheme.textStyles.button, maxLines = 1)
                            }
                            GlassDialogButton(
                                onClick = {
                                    searchQueryState.setTextAndPlaceCursorAtEnd(clientQuery)
                                    viewModel.setQueryLogSearch(clientQuery)
                                    selectedEntry = null
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Все от клиента", style = MiuixTheme.textStyles.button, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassDialogButton(
                                onClick = {
                                    viewModel.quickToggleDomainRule(inspecting.question.name, block = false)
                                    selectedEntry = null
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Разрешить", style = MiuixTheme.textStyles.button)
                            }
                            GlassDialogButton(
                                onClick = {
                                    viewModel.quickToggleDomainRule(inspecting.question.name, block = true)
                                    selectedEntry = null
                                },
                                role = GlassDialogButtonRole.Primary,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Заблокировать", style = MiuixTheme.textStyles.button)
                            }
                        }
                    }
                }
            }

            HyperConfirmDialog(
                show = showClearDialog,
                title = "Очистить журнал запросов?",
                summary = "Вся история DNS-запросов на сервере будет удалена.",
                confirmText = "Очистить",
                uiPrefs = state.uiPrefs,
                backdrop = backdrop,
                onDismiss = { showClearDialog = false },
                onConfirm = {
                    showClearDialog = false
                    viewModel.clearQueryLog()
                },
            )
        }

        // Native Miuix GlassSearchOverlay (exact match to Miuix GlassPage / IconPage)
        val searchListState = rememberLazyListState()
        val searchBarSpace = GlassSearchOverlayDefaults.BarHeight + GlassSearchOverlayDefaults.VerticalPadding * 2
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        GlassSearchOverlay(
            expanded = searchExpanded,
            onDismissRequest = {
                searchExpanded = false
                val q = searchQueryState.text.toString().trim()
                if (q != state.queryLogSearch) {
                    viewModel.setQueryLogSearch(q)
                }
            },
            label = "Поиск домена или клиента",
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
            val filtered = remember(query, state.queryLog) {
                if (query.isBlank()) {
                    state.queryLog.take(30)
                } else {
                    state.queryLog.filter {
                        it.question.displayName.contains(query, ignoreCase = true) ||
                            it.client.contains(query, ignoreCase = true) ||
                            it.clientId.contains(query, ignoreCase = true) ||
                            (it.clientInfo?.name?.contains(query, ignoreCase = true) == true)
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
                if (query.isNotBlank()) {
                    item(key = "server_search_btn") {
                        TextButton(
                            text = "Искать «$query» на сервере",
                            onClick = {
                                viewModel.setQueryLogSearch(query.trim())
                                searchExpanded = false
                            },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                itemsIndexed(
                    items = filtered,
                    key = { idx, item -> "s_${item.time}_${item.question.name}_$idx" },
                ) { _, entry ->
                    QueryLogItemCard(
                        entry = entry,
                        onClick = {
                            searchExpanded = false
                            selectedEntry = entry
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueryLogItemCard(
    entry: QueryLogEntry,
    onClick: () -> Unit,
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val (badgeText, badgeColor) = remember(entry.reason, entry.cached, entry.question.type, primaryColor) {
        when {
            entry.isBlocked -> "Блок" to Color(0xFFE53935)
            entry.isRewritten -> "Rewrite" to Color(0xFF7B61FF)
            entry.isWhitelisted -> "Белый" to Color(0xFF2E9B5F)
            entry.cached -> "Кэш" to Color(0xFF00897B)
            else -> entry.question.type.ifBlank { "OK" } to primaryColor
        }
    }
    val clientLabel = remember(entry.clientInfo?.name, entry.client, entry.clientProto) {
        buildString {
            append(entry.clientInfo?.name?.takeIf { it.isNotBlank() } ?: entry.client)
            if (entry.clientProto.isNotBlank()) append(" • ${entry.clientProto.uppercase()}")
        }
    }
    val rightMeta = remember(entry.time, entry.elapsedMs, entry.reason, entry.cached, entry.question.type) {
        val timeStr = formatQueryTime(entry.time)
        buildString {
            if (entry.isBlocked || entry.isRewritten || entry.isWhitelisted || entry.cached) {
                if (entry.question.type.isNotBlank()) append("${entry.question.type} • ")
            }
            if (timeStr.isNotBlank()) append("$timeStr • ")
            append(formatElapsedMs(entry.elapsedMs))
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = entry.question.displayName,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            StatusPill(
                text = badgeText,
                backgroundColor = badgeColor.copy(alpha = 0.14f),
                textColor = badgeColor,
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = clientLabel,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = rightMeta,
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
