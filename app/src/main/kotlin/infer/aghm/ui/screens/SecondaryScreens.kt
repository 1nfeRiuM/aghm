package infer.aghm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.AccessList
import infer.aghm.data.model.ServerProfile
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.HyperActionIconButton
import infer.aghm.ui.components.HyperBackButton
import infer.aghm.ui.components.HyperBottomSheet
import infer.aghm.ui.components.HyperDropdownPreference
import infer.aghm.ui.components.HyperTopAppBar
import infer.aghm.ui.components.LabeledFieldHeader
import infer.aghm.ui.components.rememberHyperBackdrop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.CheckCircleFill
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.util.UUID

@Composable
fun ServersScreen(
    viewModel: AghmViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    var showEditor by remember { mutableStateOf(false) }
    var editingId by remember { mutableStateOf<String?>(null) }

    val nameState = rememberTextFieldState(initialText = "Мой AdGuard Home")
    val urlState = rememberTextFieldState(initialText = "https://")
    val userState = rememberTextFieldState()
    val passState = rememberTextFieldState()
    var allowSelfSigned by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    fun openNew() {
        editingId = null
        nameState.setTextAndPlaceCursorAtEnd("Мой AdGuard Home")
        urlState.setTextAndPlaceCursorAtEnd("https://")
        userState.setTextAndPlaceCursorAtEnd("")
        passState.setTextAndPlaceCursorAtEnd("")
        allowSelfSigned = false
        testResult = null
        showEditor = true
    }

    fun openEdit(profile: ServerProfile) {
        editingId = profile.id
        nameState.setTextAndPlaceCursorAtEnd(profile.name)
        urlState.setTextAndPlaceCursorAtEnd(profile.baseUrl)
        userState.setTextAndPlaceCursorAtEnd(profile.username)
        passState.setTextAndPlaceCursorAtEnd(profile.password)
        allowSelfSigned = profile.allowSelfSigned
        testResult = null
        showEditor = true
    }

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Серверы",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                expandable = false,
                navigationIcon = { HyperBackButton(state.uiPrefs, onBack) },
                actions = {
                    HyperActionIconButton(
                        uiPrefs = state.uiPrefs,
                        symbol = MiuixIcons.Symbol.Add,
                        contentDescription = "Добавить сервер",
                        onClick = { openNew() },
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
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 44.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (state.servers.isEmpty()) {
                    item(key = "no_servers") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "Нет сохранённых серверов. Нажмите +, чтобы добавить AdGuard Home.",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(14.dp))
                            TextButton(
                                text = "Добавить сервер",
                                onClick = { openNew() },
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    item(key = "servers_list") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            state.servers.forEach { srv ->
                                val isActive = srv.id == state.activeServerId
                                BasicComponent(
                                    title = srv.name,
                                    summary = srv.normalizedBaseUrl,
                                    onClick = { viewModel.selectServer(srv.id) },
                                    startAction = {
                                        if (isActive) {
                                            Icon(
                                                painter = rememberSymbolPainter(MiuixIcons.Symbol.CheckCircleFill),
                                                contentDescription = "Активен",
                                                tint = MiuixTheme.colorScheme.primary,
                                                modifier = Modifier.padding(end = 10.dp),
                                            )
                                        }
                                    },
                                    endActions = {
                                        IconButton(onClick = { openEdit(srv) }) {
                                            Icon(
                                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                                                contentDescription = "Редактировать",
                                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteServer(srv.id) }) {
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
                    }
                }
            }
        }

        // GlassBottomSheet / OverlayBottomSheet INSIDE Scaffold so it binds to MiuixPopupHost!
        HyperBottomSheet(
            show = showEditor,
            title = if (editingId == null) "Новый сервер" else "Редактировать сервер",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismissRequest = { showEditor = false },
        ) {
            Column(
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(state = nameState, label = "Название сервера", useLabelAsPlaceholder = true)
                TextField(state = urlState, label = "URL (https://dns.example.com)", useLabelAsPlaceholder = true)
                TextField(state = userState, label = "Логин (опционально)", useLabelAsPlaceholder = true)
                TextField(state = passState, label = "Пароль (опционально)", useLabelAsPlaceholder = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Доверять самоподписанному TLS", style = MiuixTheme.textStyles.body2)
                        Text(
                            "Для локальных серверов",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Switch(checked = allowSelfSigned, onCheckedChange = { allowSelfSigned = it })
                }
                if (testResult != null) {
                    Text(
                        text = testResult.orEmpty(),
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (testResult!!.startsWith("OK")) Color(0xFF2E9B5F) else Color(0xFFE53935),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    GlassDialogButton(
                        enabled = !isTesting,
                        onClick = {
                            val candidate = ServerProfile(
                                id = editingId ?: UUID.randomUUID().toString(),
                                name = nameState.text.toString().trim().ifBlank { "AdGuard Home" },
                                baseUrl = urlState.text.toString().trim(),
                                username = userState.text.toString().trim(),
                                password = passState.text.toString(),
                                allowSelfSigned = allowSelfSigned,
                            )
                            isTesting = true
                            testResult = null
                            scope.launch {
                                val res = viewModel.testServerConnection(candidate)
                                isTesting = false
                                testResult = res.fold(
                                    onSuccess = { "OK • AdGuard Home v${it.version.trimStart('v', 'V')}" },
                                    onFailure = { "Ошибка: ${it.message}" },
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isTesting) "Проверка..." else "Проверить", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = {
                            val url = urlState.text.toString().trim()
                            if (url.isBlank() || url == "http://" || url == "https://") {
                                testResult = "Укажите корректный URL сервера"
                                return@GlassDialogButton
                            }
                            val profile = ServerProfile(
                                id = editingId ?: UUID.randomUUID().toString(),
                                name = nameState.text.toString().trim().ifBlank { "AdGuard Home" },
                                baseUrl = url,
                                username = userState.text.toString().trim(),
                                password = passState.text.toString(),
                                allowSelfSigned = allowSelfSigned,
                            )
                            viewModel.saveServer(profile, selectImmediately = true)
                            showEditor = false
                        },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Сохранить", style = MiuixTheme.textStyles.button)
                    }
                }
            }
        }
    }
}

@Composable
fun AccessControlScreen(
    viewModel: AghmViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    LaunchedEffect(Unit) {
        if (state.accessList == null) viewModel.refreshFilteringAndRewrites()
    }

    val access = state.accessList
    val allowedState = rememberTextFieldState(initialText = access?.allowedClients?.joinToString("\n").orEmpty())
    val disallowedState = rememberTextFieldState(initialText = access?.disallowedClients?.joinToString("\n").orEmpty())
    val blockedHostsState = rememberTextFieldState(initialText = access?.blockedHosts?.joinToString("\n").orEmpty())

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Контроль доступа",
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
                        onClick = {
                            viewModel.saveAccessList(
                                AccessList(
                                    allowedClients = allowedState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                                    disallowedClients = disallowedState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                                    blockedHosts = blockedHostsState.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() },
                                ),
                            )
                        },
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
                item(key = "access_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        LabeledFieldHeader("Разрешённые клиенты (IP / CIDR / ClientID)")
                        TextField(
                            state = allowedState,
                            label = "Оставьте пустым, чтобы разрешить всех",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                        )
                        Spacer(Modifier.height(14.dp))
                        LabeledFieldHeader("Запрещённые клиенты (IP / CIDR / ClientID)")
                        TextField(
                            state = disallowedState,
                            label = "По одному на строку",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                        )
                        Spacer(Modifier.height(14.dp))
                        LabeledFieldHeader("Запрещённые домены")
                        TextField(
                            state = blockedHostsState,
                            label = "version.bind, id.server...",
                            useLabelAsPlaceholder = true,
                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThemeSettingsScreen(
    viewModel: AghmViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    val colorModes = listOf(
        "Системная",
        "Светлая",
        "Тёмная",
        "Monet (Системная)",
        "Monet (Светлая)",
        "Monet (Тёмная)",
    )

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Оформление HyperOS 4",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                expandable = false,
                navigationIcon = { HyperBackButton(state.uiPrefs, onBack) },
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
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 44.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "theme_card") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        HyperDropdownPreference(
                            title = "Цветовая схема",
                            items = colorModes,
                            selectedIndex = state.uiPrefs.colorMode.coerceIn(0, colorModes.lastIndex),
                            uiPrefs = state.uiPrefs,
                            backdrop = backdrop,
                            onSelectedIndexChange = { idx ->
                                viewModel.updateUiPreferences { it.copy(colorMode = idx) }
                            },
                        )
                        SwitchPreference(
                            title = "Эффект стекла HyperOS 4 (Glass)",
                            summary = "Стеклянная верхняя панель, нижняя навигация и FAB",
                            checked = state.uiPrefs.useGlass,
                            onCheckedChange = { enabled ->
                                viewModel.updateUiPreferences { it.copy(useGlass = enabled) }
                            },
                        )
                        SwitchPreference(
                            title = "Размытие фона (Backdrop Blur)",
                            summary = "Прогрессивное размытие под стеклянными элементами",
                            checked = state.uiPrefs.enableBlur,
                            onCheckedChange = { enabled ->
                                viewModel.updateUiPreferences { it.copy(enableBlur = enabled) }
                            },
                        )
                        SwitchPreference(
                            title = "Сглаживание углов (Squircle)",
                            summary = "Фирменные плавные скругления HyperOS",
                            checked = state.uiPrefs.enableSquircle,
                            onCheckedChange = { enabled ->
                                viewModel.updateUiPreferences { it.copy(enableSquircle = enabled) }
                            },
                        )
                    }
                }
            }
        }
    }
}
