package infer.aghm.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.data.model.RuleTemplate
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.*
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.ArrowUp
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.OrderedList
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.utils.springAnimateToPage

private data class RuleCategoryGroup(
    val title: String,
    val rules: List<String>,
)

private val BUILT_IN_RULE_TEMPLATES = listOf(
    RuleTemplate("builtin_rewrite_ip", "DNS-перезапись на IP", "||example.com^\$dnsrewrite=185.58.204.40", true),
    RuleTemplate("builtin_rewrite_nxdomain", "Ответ NXDOMAIN", "||example.com^\$dnsrewrite=NXDOMAIN", true),
    RuleTemplate("builtin_block", "Заблокировать домен", "||example.com^", true),
    RuleTemplate("builtin_allow", "Разрешить (исключение)", "@@||example.com^", true),
    RuleTemplate("builtin_client_rule", "Правило для клиента", "||example.com^\$client='client_id'", true),
)

private fun parseRuleCategories(rules: List<String>): List<RuleCategoryGroup> {
    val namedGroups = linkedMapOf<String, MutableList<String>>()
    var currentSection: String? = null
    val uncategorized = mutableListOf<String>()

    for (raw in rules) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("! ===") && line.endsWith("===")) {
            val clean = line.removePrefix("! ===").removeSuffix("===").trim()
                .replace(Regex("\\(\\d+\\)$"), "").trim()
            if (clean.isNotEmpty()) {
                currentSection = clean
                namedGroups.getOrPut(clean) { mutableListOf() }
            }
            continue
        }
        if (line.startsWith("!") || line.startsWith("#")) {
            val header = line.trimStart('!', '#', '=', '-', ' ').trimEnd('=', '-', ' ')
            if (header.length in 3..48 && !header.contains("http")) {
                currentSection = header
                namedGroups.getOrPut(header) { mutableListOf() }
            }
            continue
        }
        if (currentSection != null) {
            namedGroups.getOrPut(currentSection) { mutableListOf() }.add(line)
        } else {
            uncategorized.add(line)
        }
    }

    if (uncategorized.isNotEmpty()) {
        for (line in uncategorized) {
            val cat = detectRuleCategory(line)
            namedGroups.getOrPut(cat) { mutableListOf() }.add(line)
        }
    }

    return namedGroups.entries
        .filter { it.value.isNotEmpty() }
        .map { RuleCategoryGroup(it.key, it.value) }
}

private fun detectRuleCategory(rule: String): String = when {
    rule.contains("\$dnsrewrite", ignoreCase = true) -> "Перезаписи DNS"
    rule.startsWith("@@") -> "Исключения"
    rule.startsWith("||") -> "Блокировки"
    else -> "Прочие правила"
}

private fun autoSortRulesList(rules: List<String>): List<String> {
    val cleanRules = rules.map { it.trim() }.filter {
        it.isNotEmpty() && !it.startsWith("!") && !it.startsWith("#")
    }.distinct()

    val order = listOf("Перезаписи DNS", "Исключения", "Блокировки", "Прочие правила")
    val grouped = cleanRules.groupBy { detectRuleCategory(it) }
    val result = mutableListOf<String>()
    for (cat in order) {
        val list = grouped[cat]?.sorted().orEmpty()
        if (list.isNotEmpty()) {
            result.add("! === $cat (${list.size}) ===")
            result.addAll(list)
        }
    }
    return result
}

private fun insertRuleIntoMatchingCategory(existing: List<String>, newRule: String): List<String> {
    val trimmed = newRule.trim()
    if (trimmed.isEmpty()) return existing
    val targetCat = detectRuleCategory(trimmed)
    val mutable = existing.toMutableList()

    // Find matching section header if present
    val headerIdx = mutable.indexOfFirst { line ->
        line.trim().startsWith("! ===") && line.contains(targetCat, ignoreCase = true)
    }
    if (headerIdx >= 0) {
        var insertAt = headerIdx + 1
        while (insertAt < mutable.size && !mutable[insertAt].trim().startsWith("! ===")) {
            if (mutable[insertAt].trim() == trimmed) return existing
            insertAt++
        }
        mutable.add(insertAt, trimmed)
        return mutable
    }
    // No explicit sections yet: append with category header if file already has sections, else clean append
    val hasSections = mutable.any { it.trim().startsWith("! ===") }
    if (hasSections) {
        mutable.add("! === $targetCat ===")
    }
    if (mutable.none { it.trim() == trimmed }) {
        mutable.add(trimmed)
    }
    return mutable
}

@Composable
fun FilteringScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp = 0.dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)

    LaunchedEffect(state.activeServerId) {
        if (state.activeServer != null) {
            viewModel.refreshFilteringAndRewrites()
        }
    }

    val tabs = remember { listOf("Фильтры", "Перезаписи", "Правила") }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val flingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = PagerNavigationSpringSpec,
    )

    var showAddFilterSheet by remember { mutableStateOf(false) }
    var addFilterIsWhitelist by remember { mutableStateOf(false) }
    var showAddRewriteSheet by remember { mutableStateOf(false) }
    var showAddRuleSheet by remember { mutableStateOf(false) }
    var isRawRulesMode by remember { mutableStateOf(false) }

    val filtering = state.filteringStatus
    val rawRulesState = rememberTextFieldState(
        initialText = filtering?.userRules?.joinToString("\n").orEmpty(),
    )
    LaunchedEffect(filtering?.userRules) {
        val joined = filtering?.userRules?.joinToString("\n").orEmpty()
        if (!isRawRulesMode && joined != rawRulesState.text.toString()) {
            rawRulesState.setTextAndPlaceCursorAtEnd(joined)
        }
    }

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Фильтры",
                subtitle = filtering?.let {
                    "${it.filters.count { f -> f.enabled }} списков • ${state.rewrites.size} перезаписей • ${it.userRules.count { r -> r.isNotBlank() && !r.trim().startsWith("!") }} правил"
                } ?: "",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                actions = {
                    if (state.activeServer != null) {
                        AnimatedContent(
                            targetState = pagerState.currentPage,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "filteringTopActions",
                        ) { page ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                when (page) {
                                    0 -> {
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
                                    }
                                    1 -> {
                                        HyperActionIconButton(
                                            uiPrefs = state.uiPrefs,
                                            symbol = MiuixIcons.Symbol.Add,
                                            contentDescription = "Добавить перезапись",
                                            onClick = { showAddRewriteSheet = true },
                                        )
                                    }
                                    else -> {
                                        HyperActionIconButton(
                                            uiPrefs = state.uiPrefs,
                                            symbol = if (isRawRulesMode) MiuixIcons.Symbol.ListView else MiuixIcons.Symbol.Edit,
                                            contentDescription = if (isRawRulesMode) "Список категорий" else "RAW-редактор",
                                            onClick = {
                                                if (!isRawRulesMode) {
                                                    rawRulesState.setTextAndPlaceCursorAtEnd(
                                                        filtering?.userRules?.joinToString("\n").orEmpty(),
                                                    )
                                                }
                                                isRawRulesMode = !isRawRulesMode
                                            },
                                        )
                                        HyperActionIconButton(
                                            uiPrefs = state.uiPrefs,
                                            symbol = MiuixIcons.Symbol.OrderedList,
                                            contentDescription = "Автосортировка",
                                            onClick = {
                                                val current = if (isRawRulesMode) {
                                                    rawRulesState.text.toString().lines()
                                                } else {
                                                    filtering?.userRules.orEmpty()
                                                }
                                                val sorted = autoSortRulesList(current)
                                                rawRulesState.setTextAndPlaceCursorAtEnd(sorted.joinToString("\n"))
                                                viewModel.saveUserRules(sorted)
                                            },
                                        )
                                        HyperActionIconButton(
                                            uiPrefs = state.uiPrefs,
                                            symbol = MiuixIcons.Symbol.Add,
                                            contentDescription = "Добавить правило / шаблон",
                                            onClick = { showAddRuleSheet = true },
                                        )
                                    }
                                }
                            }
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding() + 8.dp),
            ) {
                Box(modifier = Modifier.padding(horizontal = 12.dp)) {
                    HyperSegmentedTabs(
                        tabs = tabs,
                        selectedIndex = pagerState.currentPage,
                        onSelect = { idx -> scope.launch { pagerState.springAnimateToPage(idx) } },
                        backdrop = backdrop,
                        useGlass = state.uiPrefs.useGlass,
                    )
                }
                Spacer(Modifier.height(10.dp))

                if (state.activeServer == null) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        insideMargin = PaddingValues(18.dp),
                    ) {
                        Text(
                            text = "Подключите сервер AdGuard Home для управления фильтрами и правилами.",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        flingBehavior = flingBehavior,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        when (page) {
                            0 -> FilterListsTabContent(
                                viewModel = viewModel,
                                scrollBehavior = scrollBehavior,
                                outerBottomPadding = outerBottomPadding,
                            )
                            1 -> GlobalRewritesTabContent(
                                viewModel = viewModel,
                                scrollBehavior = scrollBehavior,
                                outerBottomPadding = outerBottomPadding,
                            )
                            else -> UserRulesTabContent(
                                viewModel = viewModel,
                                isRawMode = isRawRulesMode,
                                rawRulesState = rawRulesState,
                                scrollBehavior = scrollBehavior,
                                outerBottomPadding = outerBottomPadding,
                            )
                        }
                    }
                }
            }
        }

        // Glass Add Filter Sheet
        val filterNameState = rememberTextFieldState()
        val filterUrlState = rememberTextFieldState()
        HyperBottomSheet(
            show = showAddFilterSheet,
            title = "Добавить список фильтров",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismissRequest = { showAddFilterSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

        // Glass Add Global Rewrite Sheet
        val rwDomain = rememberTextFieldState()
        val rwAnswer = rememberTextFieldState()
        HyperBottomSheet(
            show = showAddRewriteSheet,
            title = "Новая DNS-перезапись",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            onDismissRequest = { showAddRewriteSheet = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

        // Glass Add Rule & Templates Sheet (smooth animated height + inserts into matching category!)
        var ruleModeTab by remember { mutableIntStateOf(0) }
        val builderDomain = rememberTextFieldState()
        val builderIp = rememberTextFieldState()
        val newTplName = rememberTextFieldState()
        val newTplContent = rememberTextFieldState()

        HyperBottomSheet(
            show = showAddRuleSheet,
            title = "Добавить правило",
            uiPrefs = state.uiPrefs,
            backdrop = backdrop,
            expandableToFull = true,
            onDismissRequest = { showAddRuleSheet = false },
        ) {
            val allTemplates = remember(state.ruleTemplates) {
                state.ruleTemplates + BUILT_IN_RULE_TEMPLATES
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f)),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HyperSegmentedTabs(
                    tabs = listOf("Перезапись", "Блок", "Белый", "Шаблоны"),
                    selectedIndex = ruleModeTab,
                    onSelect = { ruleModeTab = it },
                    backdrop = backdrop,
                    useGlass = state.uiPrefs.useGlass,
                )

                if (ruleModeTab < 3) {
                    Column {
                        LabeledFieldHeader("Домен")
                        TextField(state = builderDomain, label = "example.com", useLabelAsPlaceholder = true)
                    }
                    if (ruleModeTab == 0) {
                        Column {
                            LabeledFieldHeader("IP-адрес или NXDOMAIN")
                            TextField(state = builderIp, label = "185.58.204.40", useLabelAsPlaceholder = true)
                        }
                    }
                    GlassDialogButton(
                        onClick = {
                            val d = builderDomain.text.toString().trim()
                            if (d.isBlank()) return@GlassDialogButton
                            val builtRule = when (ruleModeTab) {
                                0 -> {
                                    val target = builderIp.text.toString().trim().ifBlank { "NXDOMAIN" }
                                    "||$d^\$dnsrewrite=$target"
                                }
                                1 -> "||$d^"
                                else -> "@@||$d^"
                            }
                            val next = insertRuleIntoMatchingCategory(filtering?.userRules.orEmpty(), builtRule)
                            rawRulesState.setTextAndPlaceCursorAtEnd(next.joinToString("\n"))
                            viewModel.saveUserRules(next)
                            builderDomain.setTextAndPlaceCursorAtEnd("")
                            showAddRuleSheet = false
                        },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Добавить в категорию", style = MiuixTheme.textStyles.button)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        items(allTemplates, key = { it.id }) { tpl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                    .clickable {
                                        val next = insertRuleIntoMatchingCategory(filtering?.userRules.orEmpty(), tpl.content)
                                        rawRulesState.setTextAndPlaceCursorAtEnd(next.joinToString("\n"))
                                        viewModel.saveUserRules(next)
                                        showAddRuleSheet = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.name, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium)
                                    Text(
                                        tpl.content,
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

                        item(key = "tpl_save_new") {
                            Spacer(Modifier.height(6.dp))
                            GlassSheetDivider()
                            Spacer(Modifier.height(4.dp))
                            LabeledFieldHeader("Сохранить свой шаблон")
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextField(state = newTplName, label = "Название", useLabelAsPlaceholder = true)
                                TextField(state = newTplContent, label = "||site.com^\$dnsrewrite=1.2.3.4", useLabelAsPlaceholder = true)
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
    }
}

@Composable
private fun FilterListsTabContent(
    viewModel: AghmViewModel,
    scrollBehavior: ScrollBehavior,
    outerBottomPadding: Dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val filtering = state.filteringStatus

    LazyColumn(
        overscrollEffect = null,
        modifier = Modifier
            .scrollEndHaptic()
            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .fillMaxSize(),
        contentPadding = PaddingValues(
            bottom = outerBottomPadding + 44.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
}

@Composable
private fun GlobalRewritesTabContent(
    viewModel: AghmViewModel,
    scrollBehavior: ScrollBehavior,
    outerBottomPadding: Dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        overscrollEffect = null,
        modifier = Modifier
            .scrollEndHaptic()
            .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .fillMaxSize(),
        contentPadding = PaddingValues(
            bottom = outerBottomPadding + 44.dp,
            start = 12.dp,
            end = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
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
}

@Composable
private fun UserRulesTabContent(
    viewModel: AghmViewModel,
    isRawMode: Boolean,
    rawRulesState: androidx.compose.foundation.text.input.TextFieldState,
    scrollBehavior: ScrollBehavior,
    outerBottomPadding: Dp,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val userRules = state.filteringStatus?.userRules.orEmpty()
    val categories = remember(userRules) { parseRuleCategories(userRules) }
    val collapsedMap = remember { mutableStateMapOf<String, Boolean>() }

    AnimatedContent(
        targetState = isRawMode,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "rulesViewMode",
        modifier = Modifier.fillMaxSize(),
    ) { rawMode ->
        if (rawMode) {
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(
                    bottom = outerBottomPadding + 44.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "raw_editor_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(14.dp),
                    ) {
                        LabeledFieldHeader("Редактор текста (RAW)")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        ) {
                            TextField(
                                state = rawRulesState,
                                label = "||example.org^",
                                useLabelAsPlaceholder = true,
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = MiuixTheme.colorScheme.onSurface,
                                ),
                                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 12, maxHeightInLines = 30),
                                modifier = Modifier.widthIn(min = 340.dp, max = 1200.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        TextButton(
                            text = "Сохранить правила",
                            onClick = {
                                val rules = rawRulesState.text.toString().lines().filter { it.isNotBlank() }
                                viewModel.saveUserRules(rules)
                            },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = outerBottomPadding + 44.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (categories.isEmpty()) {
                    item(key = "empty_rules") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(18.dp),
                        ) {
                            Text(
                                text = "Пользовательских правил пока нет. Нажмите +, чтобы добавить правило или шаблон.",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    items(categories, key = { it.title }) { group ->
                        val isCollapsed = collapsedMap[group.title] == true
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clipToBounds(),
                            insideMargin = PaddingValues(0.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { collapsedMap[group.title] = !isCollapsed }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = group.title,
                                        style = MiuixTheme.textStyles.headline2,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    StatusPill(
                                        text = "${group.rules.size}",
                                        backgroundColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        textColor = MiuixTheme.colorScheme.primary,
                                    )
                                }
                                Icon(
                                    painter = rememberSymbolPainter(
                                        if (isCollapsed) MiuixIcons.Symbol.ArrowDown else MiuixIcons.Symbol.ArrowUp,
                                    ),
                                    contentDescription = if (isCollapsed) "Развернуть" else "Свернуть",
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            AnimatedVisibility(
                                visible = !isCollapsed,
                                enter = expandVertically(animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f)) + fadeIn(),
                                exit = shrinkVertically(animationSpec = spring(dampingRatio = 0.88f, stiffness = 380f)) + fadeOut(),
                                modifier = Modifier.clipToBounds(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 6.dp, bottom = 8.dp),
                                ) {
                                    group.rules.forEach { rule ->
                                        GlassSheetDivider()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = rule,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = MiuixTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = {
                                                    val next = userRules.filterNot { it.trim() == rule }
                                                    viewModel.saveUserRules(next)
                                                },
                                            ) {
                                                Icon(
                                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                                    contentDescription = "Удалить правило",
                                                    tint = Color(0xFFE53935),
                                                    modifier = Modifier.size(18.dp),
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
        }
    }
}
