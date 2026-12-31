package infer.aghm.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.BuildConfig
import infer.aghm.data.model.UpdateUiState
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.components.HyperTopAppBar
import infer.aghm.ui.components.rememberHyperBackdrop
import top.yukonga.miuix.kmp.basic.*
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

@Composable
fun SettingsScreen(
    viewModel: AghmViewModel,
    outerBottomPadding: Dp,
    onOpenServers: () -> Unit,
    onOpenDnsSettings: () -> Unit,
    onOpenFiltering: () -> Unit,
    onOpenAccessControl: () -> Unit,
    onOpenThemeSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberHyperBackdrop(state.uiPrefs)
    val uriHandler = LocalUriHandler.current

    Scaffold(
        topBar = {
            HyperTopAppBar(
                title = "Настройки",
                uiPrefs = state.uiPrefs,
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier),
        ) {
            LazyColumn(
                overscrollEffect = null,
                modifier = Modifier
                    .scrollEndHaptic()
                    .overScrollVertical(onOffsetChanged = { scrollBehavior.state.overscrollOffset = it })
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = outerBottomPadding + 24.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "srv_title") { SmallTitle(text = "Сервер AdGuard Home") }
                item(key = "srv_card") {
                    Card {
                        ArrowPreference(
                            title = state.activeServer?.name ?: "Добавить сервер",
                            summary = state.activeServer?.normalizedBaseUrl ?: "Настройте подключение к AdGuard Home",
                            onClick = onOpenServers,
                        )
                    }
                }

                item(key = "agh_title") { SmallTitle(text = "Управление DNS") }
                item(key = "agh_card") {
                    Card {
                        ArrowPreference(
                            title = "Настройки DNS и NXDOMAIN Retry",
                            summary = "Upstream, кэш, DNSSEC, лимит QPS, NXDOMAIN Retry",
                            onClick = onOpenDnsSettings,
                            enabled = state.activeServer != null,
                        )
                        ArrowPreference(
                            title = "Фильтры и DNS-перезаписи",
                            summary = "Списки блокировок, белые списки, глобальные перезаписи",
                            onClick = onOpenFiltering,
                            enabled = state.activeServer != null,
                        )
                        ArrowPreference(
                            title = "Контроль доступа",
                            summary = "Разрешённые и запрещённые клиенты, блокировка хостов",
                            onClick = onOpenAccessControl,
                            enabled = state.activeServer != null,
                        )
                    }
                }

                item(key = "app_title") { SmallTitle(text = "Приложение") }
                item(key = "app_card") {
                    Card {
                        ArrowPreference(
                            title = "Оформление HyperOS 4",
                            summary = "Тема, Monet, стекло (Glass), размытие, сквиркл",
                            onClick = onOpenThemeSettings,
                        )
                    }
                }

                item(key = "upd_title") { SmallTitle(text = "Автообновление") }
                item(key = "upd_card") {
                    Card {
                        when (val upd = state.updateState) {
                            UpdateUiState.Idle, UpdateUiState.UpToDate -> {
                                ArrowPreference(
                                    title = "Проверить обновления",
                                    summary = if (upd is UpdateUiState.UpToDate) {
                                        "Установлена актуальная версия v${BuildConfig.VERSION_NAME}"
                                    } else {
                                        "Текущая версия v${BuildConfig.VERSION_NAME} • GitHub Releases"
                                    },
                                    onClick = { viewModel.checkForUpdates(silent = false) },
                                )
                            }
                            UpdateUiState.Checking -> {
                                BasicComponent(
                                    title = "Проверка обновлений...",
                                    summary = "Запрос к GitHub (${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO})",
                                    endActions = { InfiniteProgressIndicator() },
                                )
                            }
                            is UpdateUiState.Available -> {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Доступна версия v${upd.version}",
                                        style = MiuixTheme.textStyles.headline1,
                                    )
                                    if (upd.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = upd.releaseNotes,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (upd.apkUrl != null) {
                                            TextButton(
                                                text = "Скачать и установить",
                                                onClick = { viewModel.downloadAndInstallUpdate(upd.apkUrl, upd.version) },
                                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        TextButton(
                                            text = "GitHub",
                                            onClick = { uriHandler.openUri(upd.htmlUrl) },
                                            modifier = Modifier.weight(if (upd.apkUrl != null) 0.5f else 1f),
                                        )
                                    }
                                }
                            }
                            is UpdateUiState.Downloading -> {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Загрузка v${upd.version} (${(upd.progress * 100).toInt()}%)",
                                        style = MiuixTheme.textStyles.body1,
                                    )
                                    LinearProgressIndicator(progress = upd.progress)
                                }
                            }
                            is UpdateUiState.ReadyToInstall -> {
                                ArrowPreference(
                                    title = "Установить обновление v${upd.version}",
                                    summary = "APK загружен — нажмите для запуска установки",
                                    onClick = { viewModel.triggerInstall(upd.filePath) },
                                )
                            }
                            is UpdateUiState.Error -> {
                                ArrowPreference(
                                    title = "Ошибка проверки обновлений",
                                    summary = "${upd.message} • Нажмите, чтобы повторить",
                                    onClick = { viewModel.checkForUpdates(silent = false) },
                                )
                            }
                        }
                    }
                }

                item(key = "about_title") { SmallTitle(text = "О приложении") }
                item(key = "about_card") {
                    Card {
                        BasicComponent(
                            title = "AGHM (${BuildConfig.APPLICATION_ID})",
                            summary = "v${BuildConfig.VERSION_NAME} • Miuix HyperOS 4 • Для 1nfeRiuM/AdGuardHome",
                        )
                        ArrowPreference(
                            title = "Репозиторий AGHM на GitHub",
                            summary = "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}",
                            onClick = {
                                uriHandler.openUri("https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}")
                            },
                        )
                        ArrowPreference(
                            title = "Форк 1nfeRiuM/AdGuardHome",
                            summary = "Персональные политики DNS, QPS, квоты и перезаписи",
                            onClick = {
                                uriHandler.openUri("https://github.com/1nfeRiuM/AdGuardHome")
                            },
                        )
                    }
                }
            }
        }
    }
}
