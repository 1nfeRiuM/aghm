package infer.aghm.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import infer.aghm.data.model.UiPreferences
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val RUSSIAN_REFRESH_TEXTS = listOf(
    "Потяните для обновления",
    "Отпустите для обновления",
    "Обновление...",
    "Обновлено",
)

private val LOCAL_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

fun formatQueryTime(rfc3339: String): String {
    if (rfc3339.isBlank()) return ""
    return runCatching { LOCAL_TIME_FMT.format(Instant.parse(rfc3339)) }
        .getOrElse { rfc3339.substringAfter('T', "").take(8) }
}

fun translateQueryReason(reason: String): String = when (reason) {
    "NotFilteredNotFound" -> "Обработан"
    "NotFilteredWhiteList" -> "В белом списке"
    "NotFilteredError" -> "Ошибка обработки"
    "FilteredBlackList" -> "Заблокирован фильтром"
    "FilteredSafeBrowsing" -> "Безопасный просмотр"
    "FilteredParental" -> "Родительский контроль"
    "FilteredInvalid" -> "Некорректный запрос"
    "FilteredSafeSearch" -> "Безопасный поиск"
    "FilteredBlockedService" -> "Заблокированный сервис"
    "Rewrite" -> "Перезапись DNS"
    "RewriteEtcHosts" -> "Перезапись (/etc/hosts)"
    "RewriteRule" -> "Перезапись правилом"
    else -> reason.ifBlank { "Обработан" }
}

fun formatElapsedMs(raw: String): String {
    val ms = raw.toDoubleOrNull() ?: return "$raw мс"
    return when {
        ms < 10.0 -> {
            val hundredths = kotlin.math.round(ms * 100.0).toInt()
            val whole = hundredths / 100
            val frac = hundredths % 100
            if (frac < 10) "$whole.0$frac мс" else "$whole.$frac мс"
        }
        ms < 100.0 -> {
            val tenths = kotlin.math.round(ms * 10.0).toInt()
            "${tenths / 10}.${tenths % 10} мс"
        }
        else -> "${kotlin.math.round(ms).toInt()} мс"
    }
}

@Composable
fun rememberHyperBackdrop(uiPrefs: UiPreferences): LayerBackdrop? {
    if (!uiPrefs.enableBlur || !isRuntimeShaderSupported()) return null
    return rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
}

@Composable
fun HyperTopAppBar(
    title: String,
    uiPrefs: UiPreferences,
    scrollBehavior: ScrollBehavior,
    backdrop: LayerBackdrop? = null,
    lazyListState: LazyListState? = null,
    subtitle: String = "",
    expandable: Boolean = true,
    contentModifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
) {
    if (uiPrefs.useGlass) {
        val surfaceColor = MiuixTheme.colorScheme.surface
        val bandBrush = remember(surfaceColor) { GlassTopAppBarDefaults.bandBrush(surfaceColor) }
        GlassTopAppBar(
            title = title,
            isContentScrolled = true,
            contentModifier = contentModifier,
            expandable = expandable,
            subtitle = subtitle,
            backdrop = backdrop,
            progressiveBlur = uiPrefs.enableBlur,
            scrollBehavior = scrollBehavior,
            bandBrush = bandBrush,
            bandOverhang = GlassTopAppBarDefaults.BandOverhang,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    } else {
        TopAppBar(
            title = title,
            modifier = contentModifier,
            subtitle = subtitle,
            expandable = expandable,
            scrollBehavior = scrollBehavior,
            navigationIcon = navigationIcon,
            actions = actions,
            bottomContent = bottomContent,
        )
    }
}

@Composable
fun HyperBackButton(
    uiPrefs: UiPreferences,
    onClick: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    if (uiPrefs.useGlass) {
        GlassIconButton(onClick = onClick) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.ChevronBackward),
                contentDescription = "Назад",
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer {
                        if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                    },
            )
        }
    } else {
        IconButton(
            onClick = onClick,
            modifier = Modifier.padding(start = 12.dp),
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                contentDescription = "Назад",
                tint = MiuixTheme.colorScheme.onBackground,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                    },
            )
        }
    }
}

@Composable
fun HyperActionIconButton(
    uiPrefs: UiPreferences,
    symbol: VariableSymbol,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = if (uiPrefs.useGlass) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.onBackground,
) {
    if (uiPrefs.useGlass) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
        ) {
            Icon(
                painter = rememberSymbolPainter(symbol),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
        }
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
        ) {
            Icon(
                painter = rememberSymbolPainter(symbol),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
fun StatMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        insideMargin = PaddingValues(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor),
            )
            Text(
                text = title,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MiuixTheme.textStyles.footnote2,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
fun QuotaProgressRow(
    label: String,
    used: Long,
    limit: Long,
    modifier: Modifier = Modifier,
) {
    val fraction = if (limit > 0L) (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f) else 0f
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 350f),
        label = "quotaProgress",
    )
    val barColor = when {
        fraction >= 0.95f -> Color(0xFFE53935)
        fraction >= 0.75f -> Color(0xFFFB8C00)
        else -> MiuixTheme.colorScheme.primary
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = if (limit > 0L) "${formatCompactNumber(used)} / ${formatCompactNumber(limit)}" else "${formatCompactNumber(used)} (∞)",
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                color = if (fraction >= 0.95f) Color(0xFFE53935) else MiuixTheme.colorScheme.onSurface,
            )
        }
        if (limit > 0L) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MiuixTheme.colorScheme.secondaryContainer),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animated)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor),
                )
            }
        }
    }
}

@Composable
fun HourlyQueriesChart(
    queries: List<Long>,
    blocked: List<Long>,
    timeUnits: String = "hours",
    modifier: Modifier = Modifier,
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val blockedColor = Color(0xFFE53935)
    val trackColor = MiuixTheme.colorScheme.secondaryContainer
    val axisColor = MiuixTheme.colorScheme.onSurfaceVariantSummary

    val maxVal = remember(queries) { (queries.maxOrNull() ?: 1L).coerceAtLeast(1L) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(formatCompactNumber(maxVal), fontSize = 10.sp, color = axisColor)
                Text(formatCompactNumber(maxVal / 2L), fontSize = 10.sp, color = axisColor)
                Text("0", fontSize = 10.sp, color = axisColor)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clipToBounds(),
            ) {
                if (queries.isEmpty() || size.width <= 0f) return@Canvas
                val count = queries.size
                val slotWidth = size.width / count.toFloat()
                val gap = (slotWidth * 0.28f).coerceIn(1.dp.toPx(), 4.dp.toPx())
                val barWidth = (slotWidth - gap).coerceAtLeast(1.5.dp.toPx())
                val totalUsed = count * barWidth + (count - 1) * gap
                val startX = ((size.width - totalUsed) / 2f).coerceAtLeast(0f)
                val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

                for (i in 0 until count) {
                    val x = startX + i * (barWidth + gap)
                    val totalRatio = (queries[i].toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                    val blockedRatio = ((blocked.getOrNull(i) ?: 0L).toFloat() / maxVal.toFloat()).coerceIn(0f, totalRatio)

                    drawRoundRect(
                        color = trackColor,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = radius,
                    )

                    val totalHeight = (size.height * totalRatio).coerceAtLeast(if (queries[i] > 0) 3.dp.toPx() else 0f)
                    if (totalHeight > 0f) {
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(x, size.height - totalHeight),
                            size = Size(barWidth, totalHeight),
                            cornerRadius = radius,
                        )
                    }

                    val blockedHeight = (size.height * blockedRatio).coerceAtLeast(if ((blocked.getOrNull(i) ?: 0L) > 0) 2.dp.toPx() else 0f)
                    if (blockedHeight > 0f) {
                        drawRoundRect(
                            color = blockedColor,
                            topLeft = Offset(x, size.height - blockedHeight),
                            size = Size(barWidth, blockedHeight),
                            cornerRadius = radius,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 34.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val unitSuffix = if (timeUnits == "days") "д" else "ч"
            val total = queries.size.coerceAtLeast(1)
            Text("-$total$unitSuffix", fontSize = 10.sp, color = axisColor)
            Text("-${total / 2}$unitSuffix", fontSize = 10.sp, color = axisColor)
            Text(if (timeUnits == "days") "Сегодня" else "Сейчас", fontSize = 10.sp, color = axisColor)
        }
    }
}

fun formatCompactNumber(value: Long): String = when {
    value >= 1_000_000_000L -> {
        val h = (value * 100L / 1_000_000_000L).toInt()
        val f = h % 100
        if (f < 10) "${h / 100}.0${f}B" else "${h / 100}.${f}B"
    }
    value >= 1_000_000L -> {
        val h = (value * 100L / 1_000_000L).toInt()
        val f = h % 100
        if (f < 10) "${h / 100}.0${f}M" else "${h / 100}.${f}M"
    }
    value >= 10_000L -> {
        val t = (value * 10L / 1_000L).toInt()
        "${t / 10}.${t % 10}K"
    }
    value >= 1_000L -> {
        val h = (value * 100L / 1_000L).toInt()
        val f = h % 100
        if (f < 10) "${h / 100}.0${f}K" else "${h / 100}.${f}K"
    }
    else -> value.toString()
}

@Composable
fun HyperSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: LayerBackdrop? = null,
    useGlass: Boolean = true,
) {
    if (useGlass && backdrop != null) {
        GlassSegmentedTabRow(
            tabs = tabs,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            backdrop = backdrop,
            modifier = modifier.fillMaxWidth(),
        )
    } else {
        TabRowWithContour(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onSelect,
            modifier = modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun GlassSheetDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(0.5.dp)
            .background(MiuixTheme.colorScheme.outline.copy(alpha = 0.25f)),
    )
}

@Composable
fun GlassSheetInfoRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun LabeledFieldHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = FontWeight.Medium,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = modifier.padding(start = 4.dp, bottom = 4.dp),
    )
}

@Composable
fun HyperBottomSheet(
    show: Boolean,
    title: String,
    uiPrefs: UiPreferences,
    backdrop: LayerBackdrop?,
    onDismissRequest: () -> Unit,
    expandableToFull: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by remember(show) { mutableStateOf(false) }
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val animatedHeight by animateDpAsState(
        targetValue = if (expanded) screenHeightDp * 0.84f else screenHeightDp * 0.50f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 340f),
        label = "sheetExpandHeight",
    )

    if (uiPrefs.useGlass) {
        GlassBottomSheet(
            show = show,
            title = title,
            insideMargin = DpSize(0.dp, 0.dp),
            backdrop = backdrop,
            progressiveBlur = uiPrefs.enableBlur,
            onDismissRequest = onDismissRequest,
            startAction = {
                GlassIconButton(
                    onClick = onDismissRequest,
                    modifier = Modifier.padding(start = 12.dp),
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                        contentDescription = "Закрыть",
                        tint = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp),
                    )
                }
            },
            content = { sheetPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(sheetPadding)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp)
                        .then(
                            if (expandableToFull) {
                                Modifier.height(animatedHeight)
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (expandableToFull) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    var totalDrag = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { totalDrag = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            totalDrag += dragAmount
                                            if (totalDrag < -48f && !expanded) {
                                                expanded = true
                                            } else if (totalDrag > 48f && expanded) {
                                                expanded = false
                                            }
                                        },
                                    )
                                }
                                .clickable { expanded = !expanded }
                                .padding(bottom = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (expanded) "Свернуть ↓" else "Потяните вверх на весь экран ↑",
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    content()
                }
            },
        )
    } else {
        OverlayBottomSheet(
            show = show,
            title = title,
            onDismissRequest = onDismissRequest,
            startAction = {
                IconButton(onClick = onDismissRequest) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Close),
                        contentDescription = "Закрыть",
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            },
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp),
                ) {
                    content()
                }
            },
        )
    }
}

@Composable
fun HyperConfirmDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String,
    uiPrefs: UiPreferences,
    backdrop: LayerBackdrop?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (uiPrefs.useGlass) {
        GlassDialog(
            show = show,
            backdrop = backdrop,
            title = title,
            summary = summary,
            onDismissRequest = onDismiss,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassDialogButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = "Отмена", style = MiuixTheme.textStyles.button)
                }
                GlassDialogButton(
                    onClick = onConfirm,
                    role = GlassDialogButtonRole.Primary,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = confirmText, style = MiuixTheme.textStyles.button)
                }
            }
        }
    } else {
        OverlayDialog(
            show = show,
            title = title,
            summary = summary,
            onDismissRequest = onDismiss,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = "Отмена",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = confirmText,
                    onClick = onConfirm,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun HyperDropdownPreference(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    uiPrefs: UiPreferences,
    backdrop: LayerBackdrop? = null,
    onSelectedIndexChange: (Int) -> Unit,
) {
    if (uiPrefs.useGlass) {
        GlassDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            backdrop = backdrop,
            onSelectedIndexChange = onSelectedIndexChange,
        )
    } else {
        OverlayDropdownPreference(
            title = title,
            items = items,
            selectedIndex = selectedIndex,
            onSelectedIndexChange = onSelectedIndexChange,
        )
    }
}
