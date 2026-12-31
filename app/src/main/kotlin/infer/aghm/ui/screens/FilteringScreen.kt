package infer.aghm.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.RuleTemplate
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.*
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val BUILT_IN_RULE_TEMPLATES = listOf(
    RuleTemplate(
        id = "builtin_block",
        name = "Заблокировать домен",
        content = "||example.com^",
        isBuiltIn = true,
    ),
    RuleTemplate(
        id = "builtin_allow",
        name = "Разрешить (исключение)",
        content = "@@||example.com^",
        isBuiltIn = true,
    ),
    RuleTemplate(
        id = "builtin_rewrite_ip",
        name = "DNS-перезапись на IP",
        content = "||example.com^\$dnsrewrite=185.58.204.40",
        isBuiltIn = true,
    ),
    RuleTemplate(
        id = "builtin_rewrite_nxdomain",
        name = "Ответ NXDOMAIN",
        content = "||example.com^\$dnsrewrite=NXDOMAIN",
        isBuiltIn = true,
    ),
    RuleTemplate(
        id = "builtin_client_rule",
        name = "Правило для клиента",
        content = "||example.com^\$client='client_id'",
        isBuiltIn = true,
    ),
    RuleTemplate(
        id = "builtin_comment",
        name = "Заголовок секции",
        content = "! === Моя категория ===",
        isBuiltIn = true,
    ),
)

private fun autoSortRulesByCategory(raw: String): String {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val rewrites = mutableListOf<String>()
    val exceptions = mutableListOf<String>()
    val blocks = mutableListOf<String>()
    val other = mutableListOf<String>()

    for (line in lines) {
        if (line.startsWith("! ===")) continue
        when {
            line.startsWith("!") || line.startsWith("#") -> continue
            line.contains("\$dnsrewrite", ignoreCase = true) -> rewrites.add(line)
            line.startsWith("@@") -> exceptions.add(line)
            line.startsWith("||") -> blocks.add(line)
            else -> other.add(line)
        }
    }

    val sections = mutableListOf<String>()
    if (rewrites.isNotEmpty()) {
        sections.add("! === Перезаписи DNS (${rewrites.size}) ===")
        sections.addAll(rewrites.distinct().sorted())
        sections.add("")
    }
    if (exceptions.isNotEmpty()) {
        sections.add("! === Исключения (${exceptions.size}) ===")
        sections.addAll(exceptions.distinct().sorted())
        sections.add("")
    }
    if (blocks.isNotEmpty()) {
        sections.add("! === Блокировки (${blocks.size}) ===")
        sections.addAll(blocks.distinct().sorted())
        sections.add("")
    }
    if (other.isNotEmpty()) {
        sections.add("! === Прочие правила (${other.size}) ===")
        sections.addAll(other.distinct().sorted())
        sections.add("")
    }
    return sections.joinToString("\n").trimEnd()
}

@Composable
fun FilteringScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp = 0.dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val lazyListState = rememberLazyListState()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    LaunchedEffect(state.activeServerId) {
        if (state.activeServer != null) {
            viewModel.refreshFilteringAndRewrites()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Фильтры", "Перезаписи", "Правила")

    var showAddFilterSheet by remember { mutableStateOf(false) }
    var addFilterIsWhitelist by remember { mutableStateOf(false) }
    var showAddRewriteSheet by remember { mutableStateOf(false) }
    var showTemplatesSheet by remember { mutableStateOf(false) }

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
                title = "Фильтры",
                subtitle = filtering?.let {
                    "${it.filters.count { f -> f.enabled }} активных списков • ${state.rewrites.size} перезаписей"
                } ?: "",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                lazyListState = lazyListState,
                actions = {
                    if (state.activeServer != null) {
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
                    bottom = outerBottomPadding + 44.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "filt_tabs") {
                    HyperSegmentedTabs(
                        tabs = tabs,
                        selectedIndex = selectedTab,
                        onSelect = { selectedTab = it },
                    )
                }

                if (state.activeServer == null) {
                    item(key = "filt_no_server") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "Подключите сервер AdGuard Home для управления фильтрами и правилами.",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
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
                            item(key = "rules_toolbar") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TextButton(
                                        text = "Шаблоны",
                                        onClick = { showTemplatesSheet = true },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = "Сортировать",
                                        onClick = {
                                            val sorted = autoSortRulesByCategory(userRulesState.text.toString())
                                            userRulesState.setTextAndPlaceCursorAtEnd(sorted)
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            item(key = "rules_card") {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    insideMargin = PaddingValues(14.dp),
                                ) {
                                    LabeledFieldHeader("Правила AdGuard (||example.org^, @@||ok.org^)")
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        TextField(
                                            state = userRulesState,
                                            label = "||example.org^",
                                            useLabelAsPlaceholder = true,
                                            textStyle = TextStyle(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 12.5.sp,
                                                lineHeight = 18.sp,
                                                color = MiuixTheme.colorScheme.onSurface,
                                            ),
                                            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 10, maxHeightInLines = 24),
                                            modifier = Modifier.widthIn(min = 340.dp, max = 900.dp),
                                        )
                                    }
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
        }

        // Truly Glass Add Filter Sheet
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
                Column {
                    LabeledFieldHeader("Название")
                    TextField(state = filterNameState, label = "AdGuard DNS filter", useLabelAsPlaceholder = true)
                }
                Column {
                    LabeledFieldHeader("URL списка")
                    TextField(state = filterUrlState, label = "https://...", useLabelAsPlaceholder = true)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Белый список (разрешающий)", style = MiuixTheme.textStyles.body2)
                    Switch(checked = addFilterIsWhitelist, onCheckedChange = { addFilterIsWhitelist = it })
                }
                GlassDialogButton(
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
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Добавить", style = MiuixTheme.textStyles.button)
                }
            }
        }

        // Truly Glass Add Global Rewrite Sheet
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
                Column {
                    LabeledFieldHeader("Домен")
                    TextField(state = rwDomain, label = "*.local.lan", useLabelAsPlaceholder = true)
                }
                Column {
                    LabeledFieldHeader("Ответ (IP или домен)")
                    TextField(state = rwAnswer, label = "192.168.1.10", useLabelAsPlaceholder = true)
                }
                GlassDialogButton(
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
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Добавить", style = MiuixTheme.textStyles.button)
                }
            }
        }

        // Truly Glass Rule Templates Sheet (Built-in + Save/Delete Custom Templates!)
        val newTplName = rememberTextFieldState()
        val newTplContent = rememberTextFieldState()
        HyperBottomSheet(
            show = showTemplatesSheet,
            title = "Шаблоны правил",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismissRequest = { showTemplatesSheet = false },
        ) {
            val allTemplates = remember(state.ruleTemplates) {
                state.ruleTemplates + BUILT_IN_RULE_TEMPLATES
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                item(key = "tpl_list_hdr") {
                    LabeledFieldHeader("Нажмите на шаблон, чтобы вставить в правила")
                }
                items(allTemplates.size, key = { allTemplates[it].id }) { idx ->
                    val tpl = allTemplates[idx]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                            .clickable {
                                val current = userRulesState.text.toString().trimEnd()
                                val next = if (current.isBlank()) tpl.content else "$current\n${tpl.content}"
                                userRulesState.setTextAndPlaceCursorAtEnd(next)
                                showTemplatesSheet = false
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tpl.name,
                                style = MiuixTheme.textStyles.body2,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = tpl.content,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                        if (!tpl.isBuiltIn) {
                            IconButton(onClick = { viewModel.deleteRuleTemplate(tpl.id) }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                    contentDescription = "Удалить шаблон",
                                    tint = Color(0xFFE53935),
                                )
                            }
                        }
                    }
                }

                item(key = "tpl_divider") {
                    Spacer(Modifier.height(6.dp))
                    GlassSheetDivider()
                    Spacer(Modifier.height(4.dp))
                    LabeledFieldHeader("Сохранить новый шаблон")
                }
                item(key = "tpl_new_form") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextField(state = newTplName, label = "Название шаблона", useLabelAsPlaceholder = true)
                        TextField(
                            state = newTplContent,
                            label = "Текст правила (напр. ||site.com^\$dnsrewrite=1.2.3.4)",
                            useLabelAsPlaceholder = true,
                        )
                        GlassDialogButton(
                            onClick = {
                                val n = newTplName.text.toString().trim()
                                val c = newTplContent.text.toString().trim()
                                if (n.isNotBlank() && c.isNotBlank()) {
                                    viewModel.addRuleTemplate(n, c)
                                    newTplName.setTextAndPlaceCursorAtEnd("")
                                    newTplContent.setTextAndPlaceCursorAtEnd("")
                                }
                            },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Сохранить шаблон", style = MiuixTheme.textStyles.button)
                        }
                    }
                }
            }
        }
    }
}
