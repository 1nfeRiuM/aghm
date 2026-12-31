package infer.aghm.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.DnsConfigPatch
import infer.aghm.data.model.NxDomainRetryConfig
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.HyperActionIconButton
import infer.aghm.ui.components.HyperBackButton
import infer.aghm.ui.components.HyperDropdownPreference
import infer.aghm.ui.components.HyperTopAppBar
import infer.aghm.ui.components.LabeledFieldHeader
import infer.aghm.ui.components.rememberHyperBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun DnsSettingsScreen(
    viewModel: AghmViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    LaunchedEffect(Unit) {
        if (state.dnsInfo == null) viewModel.refreshDnsInfo()
    }

    val info = state.dnsInfo
    val upstreamModes = listOf("load_balance", "parallel", "fastest_addr")
    val upstreamModeLabels = listOf("Балансировка", "Параллельные запросы", "Самый быстрый IP")
    val blockingModes = listOf("default", "refused", "nxdomain", "null_ip", "custom_ip")
    val blockingModeLabels = listOf("По умолчанию", "REFUSED", "NXDOMAIN", "Null IP (0.0.0.0)", "Свой IP")

    val upstreamsState = rememberTextFieldState(initialText = info?.upstreamDns?.joinToString("\n").orEmpty())
    val bootstrapState = rememberTextFieldState(initialText = info?.bootstrapDns?.joinToString("\n").orEmpty())
    val fallbackState = rememberTextFieldState(initialText = info?.fallbackDns?.joinToString("\n").orEmpty())
    val rateLimitState = rememberTextFieldState(initialText = (info?.ratelimit ?: 20).toString())
    val cacheSizeState = rememberTextFieldState(initialText = (info?.cacheSize ?: 4194304L).toString())

    var upstreamModeIdx by remember(info) { mutableIntStateOf(upstreamModes.indexOf(info?.upstreamMode).coerceAtLeast(0)) }
    var blockingModeIdx by remember(info) { mutableIntStateOf(blockingModes.indexOf(info?.blockingMode).coerceAtLeast(0)) }
    var dnssecEnabled by remember(info) { mutableStateOf(info?.dnssecEnabled ?: false) }
    var disableIpv6 by remember(info) { mutableStateOf(info?.disableIpv6 ?: false) }
    var cacheEnabled by remember(info) { mutableStateOf(info?.cacheEnabled ?: true) }
    var cacheOptimistic by remember(info) { mutableStateOf(info?.cacheOptimistic ?: false) }

    var nxRetryEnabled by remember(info) { mutableStateOf(info?.nxdomainRetry?.enabled ?: false) }
    val nxDomainsState = rememberTextFieldState(initialText = info?.nxdomainRetry?.domains?.joinToString("\n").orEmpty())
    val nxUpstreamsState = rememberTextFieldState(initialText = info?.nxdomainRetry?.upstreams?.joinToString("\n").orEmpty())

    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    fun save() {
        val nxDomains = nxDomainsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
        val nxUpstreams = nxUpstreamsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (nxRetryEnabled) {
            if (nxDomains.isEmpty() || nxDomains.size > 64) {
                errorText = "NXDOMAIN Retry требует от 1 до 64 доменов"
                return
            }
            if (nxUpstreams.isEmpty() || nxUpstreams.size > 2) {
                errorText = "NXDOMAIN Retry требует 1 или 2 DoH-сервера (https://...)"
                return
            }
            if (nxUpstreams.any { !it.startsWith("https://") }) {
                errorText = "Upstreams для NXDOMAIN Retry должны начинаться с https://"
                return
            }
        }
        errorText = null
        isSaving = true
        scope.launch {
            val patch = DnsConfigPatch(
                upstreamDns = upstreamsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                bootstrapDns = bootstrapState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                fallbackDns = fallbackState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                upstreamMode = upstreamModes[upstreamModeIdx],
                ratelimit = rateLimitState.text.toString().trim().toIntOrNull(),
                blockingMode = blockingModes[blockingModeIdx],
                dnssecEnabled = dnssecEnabled,
                disableIpv6 = disableIpv6,
                cacheEnabled = cacheEnabled,
                cacheSize = cacheSizeState.text.toString().trim().toLongOrNull(),
                cacheOptimistic = cacheOptimistic,
                nxdomainRetry = NxDomainRetryConfig(
                    enabled = nxRetryEnabled,
                    domains = nxDomains,
                    upstreams = nxUpstreams,
                ),
            )
            val res = viewModel.updateDnsConfig(patch)
            isSaving = false
            res.onFailure { errorText = it.message }
        }
    }

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Настройки DNS",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                expandable = false,
                navigationIcon = { HyperBackButton(state.uiPrefs, onBack) },
                actions = {
                    HyperActionIconButton(
                        uiPrefs = state.uiPrefs,
                        symbol = MiuixIcons.Symbol.Ok,
                        contentDescription = "Сохранить",
                        onClick = { if (!isSaving) save() },
                    )
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            LazyColumn(
                state = lazyListState,
                overscrollEffect = null,
                modifier = Modifier
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 44.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (errorText != null || state.dnsError != null) {
                    item(key = "dns_err") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(14.dp),
                        ) {
                            Text(
                                text = errorText ?: state.dnsError.orEmpty(),
                                style = MiuixTheme.textStyles.body2,
                                color = Color(0xFFE53935),
                            )
                        }
                    }
                }

                item(key = "nx_title") { SmallTitle(text = "NXDOMAIN Retry (форк 1nfeRiuM)") }
                item(key = "nx_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            title = "Повтор при NXDOMAIN",
                            summary = "Повторно запрашивать выбранные домены через чистые DoH-серверы при получении NXDOMAIN",
                            checked = nxRetryEnabled,
                            onCheckedChange = { nxRetryEnabled = it },
                        )
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column {
                                LabeledFieldHeader("Домены (до 64, напр. x.com)")
                                TextField(
                                    state = nxDomainsState,
                                    label = "x.com",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
                                )
                            }
                            Column {
                                LabeledFieldHeader("DoH Upstreams (1–2 URL https://...)")
                                TextField(
                                    state = nxUpstreamsState,
                                    label = "https://unfiltered.adguard-dns.com/dns-query",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 3),
                                )
                            }
                        }
                    }
                }

                item(key = "up_title") { SmallTitle(text = "Upstream DNS-серверы") }
                item(key = "up_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        HyperDropdownPreference(
                            title = "Режим опроса",
                            items = upstreamModeLabels,
                            selectedIndex = upstreamModeIdx,
                            uiPrefs = state.uiPrefs,
                            backdrop = backdrop,
                            onSelectedIndexChange = { upstreamModeIdx = it },
                        )
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column {
                                LabeledFieldHeader("Upstream DNS")
                                TextField(
                                    state = upstreamsState,
                                    label = "https://dns.quad9.net/dns-query",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                                )
                            }
                            Column {
                                LabeledFieldHeader("Bootstrap DNS")
                                TextField(
                                    state = bootstrapState,
                                    label = "9.9.9.10",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                                )
                            }
                            Column {
                                LabeledFieldHeader("Резервные DNS (Fallback)")
                                TextField(
                                    state = fallbackState,
                                    label = "1.1.1.1",
                                    useLabelAsPlaceholder = true,
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                                )
                            }
                        }
                    }
                }

                item(key = "sec_title") { SmallTitle(text = "Безопасность и кэш") }
                item(key = "sec_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        HyperDropdownPreference(
                            title = "Режим блокировки",
                            items = blockingModeLabels,
                            selectedIndex = blockingModeIdx,
                            uiPrefs = state.uiPrefs,
                            backdrop = backdrop,
                            onSelectedIndexChange = { blockingModeIdx = it },
                        )
                        SwitchPreference(
                            title = "DNSSEC",
                            checked = dnssecEnabled,
                            onCheckedChange = { dnssecEnabled = it },
                        )
                        SwitchPreference(
                            title = "Отключить IPv6 (AAAA)",
                            checked = disableIpv6,
                            onCheckedChange = { disableIpv6 = it },
                        )
                        SwitchPreference(
                            title = "DNS-кэширование",
                            checked = cacheEnabled,
                            onCheckedChange = { cacheEnabled = it },
                        )
                        SwitchPreference(
                            title = "Оптимистичное кэширование",
                            checked = cacheOptimistic,
                            onCheckedChange = { cacheOptimistic = it },
                        )
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                LabeledFieldHeader("Лимит QPS")
                                TextField(
                                    state = rateLimitState,
                                    label = "20",
                                    useLabelAsPlaceholder = true,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                LabeledFieldHeader("Кэш (байт)")
                                TextField(
                                    state = cacheSizeState,
                                    label = "4194304",
                                    useLabelAsPlaceholder = true,
                                )
                            }
                        }
                        ArrowPreference(
                            title = "Очистить DNS-кэш",
                            summary = "Сбросить кэшированные записи на сервере",
                            onClick = { viewModel.clearDnsCache() },
                        )
                    }
                }

                item(key = "save_dns") {
                    TextButton(
                        text = if (isSaving) "Сохранение..." else "Применить настройки DNS",
                        enabled = !isSaving,
                        onClick = { save() },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
