package infer.aghm.ui.screens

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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.QueryLogEntry
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.HyperActionIconButton
import infer.aghm.ui.components.HyperTopAppBar
import infer.aghm.ui.components.StatusPill
import infer.aghm.ui.components.rememberHyperBackdrop
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun QueryLogScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)
    val pullState = rememberPullToRefreshState(refreshThreshold = 0.25f)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val searchState = rememberTextFieldState(initialText = state.queryLogSearch)
    var selectedEntry by remember { mutableStateOf<QueryLogEntry?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filterTabs = remember {
        listOf(
            "Все" to "all",
            "Заблокировано" to "blocked",
            "Перезапись" to "rewritten",
            "Белый список" to "whitelisted",
        )
    }

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Журнал запросов",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                actions = {
                    if (state.activeServer != null) {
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
                            onClick = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                showClearDialog = true
                            },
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
                isRefreshing = state.isLoadingQueryLog,
                onRefresh = { viewModel.refreshQueryLog(reset = true) },
                pullToRefreshState = pullState,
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
                    item(key = "search_bar") {
                        TextField(
                            state = searchState,
                            label = "Поиск домена или клиента...",
                            useLabelAsPlaceholder = true,
                            leadingIcon = {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                                    contentDescription = "Поиск",
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(start = 12.dp).size(20.dp),
                                )
                            },
                            trailingIcon = {
                                if (searchState.text.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            searchState.setTextAndPlaceCursorAtEnd("")
                                            viewModel.setQueryLogSearch("")
                                            focusManager.clearFocus()
                                        },
                                    ) {
                                        Icon(
                                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                                            contentDescription = "Очистить",
                                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            },
                            onKeyboardAction = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                viewModel.setQueryLogSearch(searchState.text.toString().trim())
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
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
                        ) { _, entry ->
                            QueryLogItemCard(
                                entry = entry,
                                onClick = { selectedEntry = entry },
                            )
                        }

                        if (state.queryLogOldest.isNotBlank()) {
                            item(key = "load_more") {
                                TextButton(
                                    text = if (state.isLoadingQueryLog) "Загрузка..." else "Загрузить ещё",
                                    enabled = !state.isLoadingQueryLog,
                                    onClick = { viewModel.refreshQueryLog(reset = false) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Overlays INSIDE Scaffold so they bind to MiuixPopupHost
        val inspecting = selectedEntry
        OverlayBottomSheet(
            show = inspecting != null,
            title = inspecting?.question?.displayName.orEmpty(),
            onDismissRequest = { selectedEntry = null },
        ) {
            if (inspecting != null) {
                Column(
                    modifier = Modifier.padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        BasicComponent(title = "Тип / Статус", summary = "${inspecting.question.type} • ${inspecting.status.ifBlank { inspecting.reason }}")
                        BasicComponent(
                            title = "Клиент",
                            summary = buildString {
                                val cname = inspecting.clientInfo?.name.orEmpty()
                                if (cname.isNotBlank()) append("$cname • ")
                                append(inspecting.client)
                                if (inspecting.clientId.isNotBlank()) append(" (ID: ${inspecting.clientId})")
                                if (inspecting.clientProto.isNotBlank()) append(" [${inspecting.clientProto.uppercase()}]")
                            },
                        )
                        BasicComponent(
                            title = "Причина",
                            summary = "${inspecting.reason} • ${inspecting.elapsedMs} мс${if (inspecting.cached) " • Кэш" else ""}",
                        )
                        if (inspecting.upstream.isNotBlank()) {
                            BasicComponent(title = "Upstream", summary = inspecting.upstream)
                        }
                        if (inspecting.answer.isNotEmpty()) {
                            BasicComponent(
                                title = "Ответы",
                                summary = inspecting.answer.joinToString("\n") { "${it.type}: ${it.value} (TTL ${it.ttl})" },
                            )
                        }
                        if (inspecting.rules.isNotEmpty()) {
                            BasicComponent(
                                title = "Сработавшие правила",
                                summary = inspecting.rules.joinToString("\n") { it.text },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TextButton(
                            text = "Разрешить",
                            onClick = {
                                viewModel.quickToggleDomainRule(inspecting.question.name, block = false)
                                selectedEntry = null
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = "Заблокировать",
                            onClick = {
                                viewModel.quickToggleDomainRule(inspecting.question.name, block = true)
                                selectedEntry = null
                            },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        OverlayDialog(
            show = showClearDialog,
            title = "Очистить журнал запросов?",
            summary = "Вся история DNS-запросов на сервере будет удалена.",
            onDismissRequest = { showClearDialog = false },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = "Отмена",
                    onClick = { showClearDialog = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Очистить",
                    onClick = {
                        showClearDialog = false
                        viewModel.clearQueryLog()
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QueryLogItemCard(
    entry: QueryLogEntry,
    onClick: () -> Unit,
) {
    val (badgeText, badgeColor) = when {
        entry.isBlocked -> "Блок" to Color(0xFFE53935)
        entry.isRewritten -> "Rewrite" to Color(0xFF7B61FF)
        entry.isWhitelisted -> "Белый" to Color(0xFF2E9B5F)
        entry.cached -> "Кэш" to Color(0xFF00897B)
        else -> entry.question.type.ifBlank { "OK" } to MiuixTheme.colorScheme.primary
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
            val clientLabel = buildString {
                append(entry.clientInfo?.name?.takeIf { it.isNotBlank() } ?: entry.client)
                if (entry.clientProto.isNotBlank()) append(" • ${entry.clientProto.uppercase()}")
            }
            Text(
                text = clientLabel,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${entry.question.type} • ${entry.elapsedMs} мс",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
