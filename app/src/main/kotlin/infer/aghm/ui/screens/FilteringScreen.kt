package infer.aghm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.HyperActionIconButton
import infer.aghm.ui.components.HyperBackButton
import infer.aghm.ui.components.HyperBottomSheet
import infer.aghm.ui.components.HyperTopAppBar
import infer.aghm.ui.components.formatCompactNumber
import infer.aghm.ui.components.rememberHyperBackdrop
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun FilteringScreen(
    viewModel: AghmViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    LaunchedEffect(Unit) {
        viewModel.refreshFilteringAndRewrites()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Фильтры", "Перезаписи", "Правила")

    var showAddFilterSheet by remember { mutableStateOf(false) }
    var addFilterIsWhitelist by remember { mutableStateOf(false) }
    var showAddRewriteSheet by remember { mutableStateOf(false) }

    val filtering = state.filteringStatus
    val userRulesState = rememberTextFieldState(
        initialText = filtering?.userRules?.joinToString("\n").orEmpty(),
    )
    LaunchedEffect(filtering?.userRules) {
        val joined = filtering?.userRules?.joinToString("\n").orEmpty()
        if (userRulesState.text.toString().isEmpty() && joined.isNotEmpty()) {
            userRulesState.setTextAndPlaceCursorAtEnd(joined)
        }
    }

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Фильтры и перезаписи",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                expandable = false,
                navigationIcon = { HyperBackButton(state.uiPrefs, onBack) },
                actions = {
                    if (selectedTab == 0) {
                        HyperActionIconButton(
                            uiPrefs = state.uiPrefs,
                            symbol = MiuixIcons.Symbol.Refresh,
                            contentDescription = "Обновить списки",
                            onClick = { viewModel.refreshAllFilterLists() },
                        )
                        HyperActionIconButton(
                            uiPrefs = state.uiPrefs,
                            symbol = MiuixIcons.Symbol.Add,
                            contentDescription = "Добавить фильтр",
                            onClick = {
                                addFilterIsWhitelist = false
                                showAddFilterSheet = true
                            },
                        )
                    } else if (selectedTab == 1) {
                        HyperActionIconButton(
                            uiPrefs = state.uiPrefs,
                            symbol = MiuixIcons.Symbol.Add,
                            contentDescription = "Добавить перезапись",
                            onClick = { showAddRewriteSheet = true },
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
                item(key = "filt_tabs") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MiuixTheme.colorScheme.surfaceContainer)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            val active = selectedTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) MiuixTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { selectedTab = idx }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MiuixTheme.textStyles.body2,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        item(key = "blocklists_title") {
                            SmallTitle(text = "Чёрные списки (${filtering?.filters?.size ?: 0})")
                        }
                        item(key = "blocklists_card") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                val lists = filtering?.filters.orEmpty()
                                if (lists.isEmpty()) {
                                    BasicComponent(title = "Списки блокировок не добавлены")
                                } else {
                                    lists.forEach { f ->
                                        SwitchPreference(
                                            title = f.name,
                                            summary = "${formatCompactNumber(f.rulesCount)} правил • ${f.url}",
                                            checked = f.enabled,
                                            onCheckedChange = { viewModel.toggleFilter(f, whitelist = false, enabled = it) },
                                            endActions = {
                                                IconButton(onClick = { viewModel.removeFilter(f.url, whitelist = false) }) {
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

                        item(key = "whitelists_title") {
                            SmallTitle(text = "Белые списки (${filtering?.whitelistFilters?.size ?: 0})")
                        }
                        item(key = "whitelists_card") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                val lists = filtering?.whitelistFilters.orEmpty()
                                if (lists.isEmpty()) {
                                    BasicComponent(title = "Белые списки не добавлены")
                                } else {
                                    lists.forEach { f ->
                                        SwitchPreference(
                                            title = f.name,
                                            summary = "${formatCompactNumber(f.rulesCount)} правил",
                                            checked = f.enabled,
                                            onCheckedChange = { viewModel.toggleFilter(f, whitelist = true, enabled = it) },
                                            endActions = {
                                                IconButton(onClick = { viewModel.removeFilter(f.url, whitelist = true) }) {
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

                    1 -> {
                        item(key = "rw_title") {
                            SmallTitle(text = "Глобальные DNS-перезаписи (${state.rewrites.size})")
                        }
                        item(key = "rw_card") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                if (state.rewrites.isEmpty()) {
                                    BasicComponent(
                                        title = "Нет глобальных перезаписей",
                                        summary = "Нажмите +, чтобы добавить правило",
                                    )
                                } else {
                                    state.rewrites.forEach { rw ->
                                        SwitchPreference(
                                            title = rw.domain,
                                            summary = "→ ${rw.answer}",
                                            checked = rw.enabled,
                                            onCheckedChange = { viewModel.toggleGlobalRewrite(rw, it) },
                                            endActions = {
                                                IconButton(onClick = { viewModel.deleteGlobalRewrite(rw) }) {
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

                    2 -> {
                        item(key = "rules_title") { SmallTitle(text = "Пользовательские правила фильтрации") }
                        item(key = "rules_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                            ) {
                                TextField(
                                    state = userRulesState,
                                    label = "Правила AdGuard (||example.org^, @@||ok.org^)",
                                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 8, maxHeightInLines = 20),
                                )
                                Spacer(Modifier.height(12.dp))
                                TextButton(
                                    text = "Сохранить правила",
                                    onClick = {
                                        val rules = userRulesState.text.toString().lines().filter { it.isNotBlank() }
                                        viewModel.saveUserRules(rules)
                                    },
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Overlays INSIDE Scaffold so they bind to MiuixPopupHost
        val filterNameState = rememberTextFieldState()
        val filterUrlState = rememberTextFieldState()
        HyperBottomSheet(
            show = showAddFilterSheet,
            title = "Добавить список фильтров",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismissRequest = { showAddFilterSheet = false },
        ) {
            Column(
                modifier = Modifier.padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(state = filterNameState, label = "Название", useLabelAsPlaceholder = true)
                TextField(state = filterUrlState, label = "URL списка (https://...)", useLabelAsPlaceholder = true)
                Card(modifier = Modifier.fillMaxWidth()) {
                    SwitchPreference(
                        title = "Белый список (разрешающий)",
                        checked = addFilterIsWhitelist,
                        onCheckedChange = { addFilterIsWhitelist = it },
                    )
                }
                TextButton(
                    text = "Добавить",
                    onClick = {
                        val name = filterNameState.text.toString().trim()
                        val url = filterUrlState.text.toString().trim()
                        if (name.isNotBlank() && url.isNotBlank()) {
                            viewModel.addFilter(name, url, addFilterIsWhitelist)
                            filterNameState.setTextAndPlaceCursorAtEnd("")
                            filterUrlState.setTextAndPlaceCursorAtEnd("")
                            showAddFilterSheet = false
                        }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        val rwDomain = rememberTextFieldState()
        val rwAnswer = rememberTextFieldState()
        HyperBottomSheet(
            show = showAddRewriteSheet,
            title = "Новая DNS-перезапись",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismissRequest = { showAddRewriteSheet = false },
        ) {
            Column(
                modifier = Modifier.padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextField(state = rwDomain, label = "Домен (напр. *.local.lan)", useLabelAsPlaceholder = true)
                TextField(state = rwAnswer, label = "Ответ (IP или домен)", useLabelAsPlaceholder = true)
                TextButton(
                    text = "Добавить",
                    onClick = {
                        val d = rwDomain.text.toString().trim()
                        val a = rwAnswer.text.toString().trim()
                        if (d.isNotBlank() && a.isNotBlank()) {
                            viewModel.addGlobalRewrite(d, a)
                            rwDomain.setTextAndPlaceCursorAtEnd("")
                            rwAnswer.setTextAndPlaceCursorAtEnd("")
                            showAddRewriteSheet = false
                        }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
