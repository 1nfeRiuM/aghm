package infer.aghm.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.ClientDnsPolicy
import infer.aghm.data.model.ClientDnsRewrite
import infer.aghm.data.model.ClientEntry
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.*
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.time.Instant
import java.time.temporal.ChronoUnit

private val CLIENT_ID_REGEX = Regex("^[a-z0-9-]{1,63}$", RegexOption.IGNORE_CASE)

@Composable
fun ClientDetailScreen(
    viewModel: AghmViewModel,
    clientName: String?,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    val existing = remember(clientName, state.clients) {
        clientName?.let { name -> state.clients.firstOrNull { it.name == name } }
    }
    val isNew = existing == null

    val nameState = rememberTextFieldState(initialText = existing?.name.orEmpty())
    val idsState = rememberTextFieldState(initialText = existing?.ids?.joinToString("\n").orEmpty())
    val upstreamsState = rememberTextFieldState(initialText = existing?.upstreams?.joinToString("\n").orEmpty())

    var useGlobalSettings by remember(existing) { mutableStateOf(existing?.useGlobalSettings ?: true) }
    var filteringEnabled by remember(existing) { mutableStateOf(existing?.filteringEnabled ?: false) }
    var safebrowsingEnabled by remember(existing) { mutableStateOf(existing?.safebrowsingEnabled ?: false) }
    var parentalEnabled by remember(existing) { mutableStateOf(existing?.parentalEnabled ?: false) }
    var ignoreQuerylog by remember(existing) { mutableStateOf(existing?.ignoreQuerylog ?: false) }
    var ignoreStatistics by remember(existing) { mutableStateOf(existing?.ignoreStatistics ?: false) }

    val initialPolicy = existing?.dnsPolicy
    var policyEnabled by remember(existing) { mutableStateOf(initialPolicy != null && initialPolicy.isActive) }
    var policyDisabled by remember(existing) { mutableStateOf(initialPolicy?.disabled ?: false) }
    val rateState = rememberTextFieldState(initialText = initialPolicy?.rate?.takeIf { it > 0 }?.toString().orEmpty())
    val burstState = rememberTextFieldState(initialText = initialPolicy?.burst?.takeIf { it > 0 }?.toString().orEmpty())
    val dailyState = rememberTextFieldState(initialText = initialPolicy?.daily?.takeIf { it > 0L }?.toString().orEmpty())
    val monthlyState = rememberTextFieldState(initialText = initialPolicy?.monthly?.takeIf { it > 0L }?.toString().orEmpty())
    val expiresState = rememberTextFieldState(initialText = initialPolicy?.expires.orEmpty())
    val allowedDomainsState = rememberTextFieldState(initialText = initialPolicy?.allowedDomains?.joinToString("\n").orEmpty())
    val blockedDomainsState = rememberTextFieldState(initialText = initialPolicy?.blockedDomains?.joinToString("\n").orEmpty())
    var rewrites by remember(existing) { mutableStateOf(initialPolicy?.rewrites.orEmpty()) }

    var showAddRewriteSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val parsedIds = idsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
    val firstClientId = parsedIds.firstOrNull { CLIENT_ID_REGEX.matches(it) }
    val tlsServerName = state.tlsStatus?.serverName.orEmpty()

    fun save() {
        val name = nameState.text.toString().trim()
        if (name.isBlank()) {
            validationError = "Введите имя клиента"
            return
        }
        val ids = idsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (ids.isEmpty()) {
            validationError = "Укажите хотя бы один идентификатор (ClientID, IP, CIDR или MAC)"
            return
        }

        val dnsPolicy: ClientDnsPolicy? = if (policyEnabled) {
            if (ids.none { CLIENT_ID_REGEX.matches(it) }) {
                validationError = "Политика шифрованного DNS требует валидный ClientID (буквы, цифры, дефис, 1–63 символа)"
                return
            }
            val rate = rateState.text.toString().trim().toIntOrNull() ?: 0
            val burst = burstState.text.toString().trim().toIntOrNull() ?: 0
            val daily = dailyState.text.toString().trim().toLongOrNull() ?: 0L
            val monthly = monthlyState.text.toString().trim().toLongOrNull() ?: 0L
            if (rate !in 0..100_000) {
                validationError = "QPS (rate) должен быть в диапазоне 0..100000"
                return
            }
            if (burst !in 0..100_000) {
                validationError = "Burst должен быть в диапазоне 0..100000"
                return
            }
            if (rate == 0 && burst != 0) {
                validationError = "Burst не может быть задан без QPS (rate)"
                return
            }
            ClientDnsPolicy(
                rate = rate,
                burst = burst,
                daily = daily,
                monthly = monthly,
                disabled = policyDisabled,
                expires = expiresState.text.toString().trim(),
                allowedDomains = allowedDomainsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                blockedDomains = blockedDomainsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                rewrites = rewrites,
            )
        } else if (existing?.dnsPolicy != null) {
            ClientDnsPolicy()
        } else {
            null
        }

        validationError = null
        val entry = ClientEntry(
            name = name,
            ids = ids,
            tags = existing?.tags.orEmpty(),
            upstreams = upstreamsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
            upstreamsCacheSize = existing?.upstreamsCacheSize ?: 0L,
            upstreamsCacheEnabled = existing?.upstreamsCacheEnabled ?: false,
            useGlobalSettings = useGlobalSettings,
            filteringEnabled = filteringEnabled,
            parentalEnabled = parentalEnabled,
            safebrowsingEnabled = safebrowsingEnabled,
            safeSearch = existing?.safeSearch,
            useGlobalBlockedServices = existing?.useGlobalBlockedServices ?: true,
            blockedServices = existing?.blockedServices.orEmpty(),
            ignoreQuerylog = ignoreQuerylog,
            ignoreStatistics = ignoreStatistics,
            dnsPolicy = dnsPolicy,
            dnsPolicyUsage = null,
        )

        isSaving = true
        scope.launch {
            val res = viewModel.saveClient(existing?.name, entry)
            isSaving = false
            res.onSuccess { onBack() }
                .onFailure { validationError = it.message ?: "Ошибка сохранения" }
        }
    }

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = if (isNew) "Новый клиент" else existing.name,
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                expandable = false,
                navigationIcon = { HyperBackButton(state.uiPrefs, onBack) },
                actions = {
                    if (!isNew) {
                        HyperActionIconButton(
                            uiPrefs = state.uiPrefs,
                            symbol = MiuixIcons.Symbol.Delete,
                            contentDescription = "Удалить",
                            onClick = { showDeleteDialog = true },
                            tint = Color(0xFFE53935),
                        )
                    }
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
                if (validationError != null) {
                    item(key = "err") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(14.dp),
                        ) {
                            Text(
                                text = validationError.orEmpty(),
                                style = MiuixTheme.textStyles.body2,
                                color = Color(0xFFE53935),
                            )
                        }
                    }
                }

                val usage = existing?.dnsPolicyUsage
                if (usage != null && initialPolicy != null && initialPolicy.isActive) {
                    item(key = "usage_title") { SmallTitle(text = "Использование политики (Live)") }
                    item(key = "usage_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text("Принято", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    Text(formatCompactNumber(usage.accepted), style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Отклонено (с запуска)", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                    Text(formatCompactNumber(usage.rejected), style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold, color = Color(0xFFE53935))
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            QuotaProgressRow(label = "Сегодня (UTC)", used = usage.today, limit = initialPolicy.daily)
                            Spacer(Modifier.height(8.dp))
                            QuotaProgressRow(label = "В этом месяце (UTC)", used = usage.thisMonth, limit = initialPolicy.monthly)
                        }
                    }
                }

                item(key = "basic_title") { SmallTitle(text = "Идентификация") }
                item(key = "basic_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        TextField(
                            state = nameState,
                            label = "Имя клиента",
                            useLabelAsPlaceholder = false,
                        )
                        Spacer(Modifier.height(10.dp))
                        TextField(
                            state = idsState,
                            label = "Идентификаторы (ClientID, IP, CIDR, MAC)",
                            useLabelAsPlaceholder = false,
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                text = "Сгенерировать ClientID",
                                onClick = {
                                    val generated = AghmViewModel.generateRandomClientId()
                                    val current = idsState.text.toString().trim()
                                    val updated = if (current.isBlank()) generated else "$current\n$generated"
                                    idsState.setTextAndPlaceCursorAtEnd(updated)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (firstClientId != null && tlsServerName.isNotBlank()) {
                                val dotHost = "$firstClientId.$tlsServerName"
                                TextButton(
                                    text = "Копировать DoT",
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("DoT", dotHost))
                                    },
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (firstClientId != null && tlsServerName.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Android Private DNS (DoT): $firstClientId.$tlsServerName",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                item(key = "policy_title") { SmallTitle(text = "Политика шифрованного DNS") }
                item(key = "policy_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            title = "Включить политику клиента",
                            summary = "QPS-лимиты, квоты, срок действия и перезаписи для DoT / DoH / DoQ по ClientID",
                            checked = policyEnabled,
                            onCheckedChange = { policyEnabled = it },
                        )
                        if (policyEnabled) {
                            SwitchPreference(
                                title = "Отключить доступ (Kill Switch)",
                                summary = "Мгновенно отклонять все шифрованные DNS-запросы (REFUSED)",
                                checked = policyDisabled,
                                onCheckedChange = { policyDisabled = it },
                            )
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextField(
                                        state = rateState,
                                        label = "QPS (rate, 0 = ∞)",
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextField(
                                        state = burstState,
                                        label = "Burst (0 = rate)",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextField(
                                        state = dailyState,
                                        label = "Дневная квота (UTC)",
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextField(
                                        state = monthlyState,
                                        label = "Месячная квота (UTC)",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                TextField(
                                    state = expiresState,
                                    label = "Срок действия (RFC3339)",
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf("+7д" to 7L, "+30д" to 30L, "+1г" to 365L).forEach { (label, days) ->
                                        TextButton(
                                            text = label,
                                            onClick = {
                                                val iso = Instant.now().plus(days, ChronoUnit.DAYS)
                                                    .truncatedTo(ChronoUnit.SECONDS).toString()
                                                expiresState.setTextAndPlaceCursorAtEnd(iso)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    TextButton(
                                        text = "Сброс",
                                        onClick = { expiresState.setTextAndPlaceCursorAtEnd("") },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                TextField(
                                    state = allowedDomainsState,
                                    label = "Разрешённые домены (*.domain.com)",
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
                                )
                                TextField(
                                    state = blockedDomainsState,
                                    label = "Заблокированные домены (*.domain.com)",
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
                                )
                            }
                        }
                    }
                }

                if (policyEnabled) {
                    item(key = "rewrites_title") { SmallTitle(text = "Персональные DNS-перезаписи (${rewrites.size})") }
                    item(key = "rewrites_card") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            if (rewrites.isEmpty()) {
                                BasicComponent(
                                    title = "Нет персональных перезаписей",
                                    summary = "Поддерживаются типы A, AAAA, CNAME и NXDOMAIN",
                                )
                            } else {
                                rewrites.forEachIndexed { index, rw ->
                                    BasicComponent(
                                        title = rw.domain,
                                        summary = if (rw.type == "NXDOMAIN") "NXDOMAIN" else "${rw.type} → ${rw.answer}",
                                        endActions = {
                                            IconButton(onClick = {
                                                rewrites = rewrites.toMutableList().also { it.removeAt(index) }
                                            }) {
                                                Icon(
                                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                                    contentDescription = "Удалить",
                                                    tint = Color(0xFFE53935),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                            Box(modifier = Modifier.padding(12.dp)) {
                                TextButton(
                                    text = "Добавить перезапись",
                                    onClick = { showAddRewriteSheet = true },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                item(key = "std_title") { SmallTitle(text = "Общие параметры клиента") }
                item(key = "std_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        SwitchPreference(
                            title = "Использовать глобальные настройки",
                            checked = useGlobalSettings,
                            onCheckedChange = { useGlobalSettings = it },
                        )
                        if (!useGlobalSettings) {
                            SwitchPreference(
                                title = "Фильтрация",
                                checked = filteringEnabled,
                                onCheckedChange = { filteringEnabled = it },
                            )
                            SwitchPreference(
                                title = "Безопасный просмотр",
                                checked = safebrowsingEnabled,
                                onCheckedChange = { safebrowsingEnabled = it },
                            )
                            SwitchPreference(
                                title = "Родительский контроль",
                                checked = parentalEnabled,
                                onCheckedChange = { parentalEnabled = it },
                            )
                        }
                        SwitchPreference(
                            title = "Игнорировать в журнале запросов",
                            checked = ignoreQuerylog,
                            onCheckedChange = { ignoreQuerylog = it },
                        )
                        SwitchPreference(
                            title = "Игнорировать в статистике",
                            checked = ignoreStatistics,
                            onCheckedChange = { ignoreStatistics = it },
                        )
                        Box(modifier = Modifier.padding(14.dp)) {
                            TextField(
                                state = upstreamsState,
                                label = "Персональные Upstream DNS (опционально)",
                                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 4),
                            )
                        }
                    }
                }

                item(key = "save_btn") {
                    TextButton(
                        text = if (isSaving) "Сохранение..." else "Сохранить клиента",
                        enabled = !isSaving,
                        onClick = { save() },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Overlays INSIDE Scaffold so they bind to MiuixPopupHost
        val rwDomainState = rememberTextFieldState()
        val rwAnswerState = rememberTextFieldState()
        val rwTypes = listOf("A", "AAAA", "CNAME", "NXDOMAIN")
        var rwTypeIdx by remember { mutableIntStateOf(0) }
        var rwError by remember { mutableStateOf<String?>(null) }

        OverlayBottomSheet(
            show = showAddRewriteSheet,
            title = "Персональная DNS-перезапись",
            onDismissRequest = { showAddRewriteSheet = false },
        ) {
            Column(
                modifier = Modifier.padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    OverlayDropdownPreference(
                        title = "Тип записи",
                        items = rwTypes,
                        selectedIndex = rwTypeIdx,
                        onSelectedIndexChange = { rwTypeIdx = it },
                    )
                }
                TextField(
                    state = rwDomainState,
                    label = "Домен (напр. *.example.org)",
                )
                if (rwTypes[rwTypeIdx] != "NXDOMAIN") {
                    TextField(
                        state = rwAnswerState,
                        label = when (rwTypes[rwTypeIdx]) {
                            "A" -> "IPv4 адрес (напр. 192.0.2.1)"
                            "AAAA" -> "IPv6 адрес (напр. 2001:db8::1)"
                            else -> "Целевой домен CNAME"
                        },
                    )
                }
                if (rwError != null) {
                    Text(rwError.orEmpty(), style = MiuixTheme.textStyles.footnote1, color = Color(0xFFE53935))
                }
                TextButton(
                    text = "Добавить",
                    onClick = {
                        val domain = rwDomainState.text.toString().trim()
                        val type = rwTypes[rwTypeIdx]
                        val answer = if (type == "NXDOMAIN") "" else rwAnswerState.text.toString().trim()
                        if (domain.isBlank()) {
                            rwError = "Укажите домен"
                            return@TextButton
                        }
                        if (type != "NXDOMAIN" && answer.isBlank()) {
                            rwError = "Укажите значение ответа"
                            return@TextButton
                        }
                        val duplicate = rewrites.any {
                            it.domain.equals(domain, ignoreCase = true) && it.type == type
                        }
                        if (duplicate) {
                            rwError = "Запись $type для $domain уже существует"
                            return@TextButton
                        }
                        rewrites = rewrites + ClientDnsRewrite(domain = domain, type = type, answer = answer)
                        rwDomainState.setTextAndPlaceCursorAtEnd("")
                        rwAnswerState.setTextAndPlaceCursorAtEnd("")
                        rwError = null
                        showAddRewriteSheet = false
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        OverlayDialog(
            show = showDeleteDialog,
            title = "Удалить клиента?",
            summary = "Клиент «${existing?.name}» и его счётчики квот будут удалены с сервера.",
            onDismissRequest = { showDeleteDialog = false },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = "Отмена",
                    onClick = { showDeleteDialog = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "Удалить",
                    onClick = {
                        showDeleteDialog = false
                        existing?.name?.let { viewModel.deleteClient(it, onBack) }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
