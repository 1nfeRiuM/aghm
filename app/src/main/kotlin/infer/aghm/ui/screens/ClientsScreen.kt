package infer.aghm.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.ClientEntry
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.*
import infer.aghm.ui.navigation.AghmRoute
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.nav.transition.NavTransitionCorners
import top.yukonga.miuix.kmp.nav.transition.navTransitionSource
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun ClientsScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp,
    onOpenClientDetail: (String?) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)
    val pullState = rememberPullToRefreshState(refreshThreshold = 0.25f)

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Клиенты",
                subtitle = "Политики шифрованного DNS, QPS и квоты",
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
                            onClick = { viewModel.refreshClients() },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            Box(modifier = Modifier.padding(bottom = outerBottomPadding + 16.dp)) {
                if (state.uiPrefs.useGlass) {
                    GlassFloatingActionButton(
                        onClick = { onOpenClientDetail(null) },
                        backdrop = backdrop,
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                            contentDescription = "Добавить клиента",
                            tint = MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                } else {
                    FloatingActionButton(onClick = { onOpenClientDetail(null) }) {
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
                    item(key = "persistent_title") {
                        SmallTitle(text = "Постоянные клиенты (${state.clients.size})")
                    }

                    if (state.clients.isEmpty() && !state.isLoadingClients) {
                        item(key = "empty_clients") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(18.dp),
                            ) {
                                Text(
                                    text = state.clientsError ?: "Нет постоянных клиентов. Нажмите +, чтобы создать клиента с ClientID и политикой шифрованного DNS.",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    } else {
                        items(
                            items = state.clients,
                            key = { "client_${it.name}" },
                        ) { client ->
                            val destination = AghmRoute.ClientDetail(client.name)
                            ClientPolicyCard(
                                client = client,
                                modifier = Modifier.navTransitionSource(
                                    route = destination,
                                    containerColor = MiuixTheme.colorScheme.surfaceContainer,
                                    corners = NavTransitionCorners(CardDefaults.CornerRadius),
                                    sourceKey = "client_${client.name}",
                                ),
                                onClick = { onOpenClientDetail(client.name) },
                                onQuickToggleDisabled = { viewModel.quickToggleClientPolicyDisabled(client) },
                            )
                        }
                    }

                    if (state.autoClients.isNotEmpty()) {
                        item(key = "auto_title") {
                            SmallTitle(text = "Обнаруженные устройства (${state.autoClients.size})")
                        }
                        item(key = "auto_card") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                state.autoClients.take(20).forEach { auto ->
                                    BasicComponent(
                                        title = auto.name.ifBlank { auto.ip },
                                        summary = "${auto.ip} • ${auto.source}",
                                    )
                                }
                            }
                        }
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
    onQuickToggleDisabled: () -> Unit,
) {
    val policy = client.dnsPolicy
    val usage = client.dnsPolicyUsage

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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
                    text = client.ids.joinToString(", "),
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (policy != null && policy.isActive) {
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = !policy.disabled,
                    onCheckedChange = { onQuickToggleDisabled() },
                )
            }
        }

        if (policy != null && policy.isActive) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                    text = "Принято: ${formatCompactNumber(usage.accepted)} • Отклонено: ${formatCompactNumber(usage.rejected)}",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
