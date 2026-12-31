package infer.aghm.state

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import infer.aghm.AghmApp
import infer.aghm.data.api.AghApiClient
import infer.aghm.data.model.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.security.SecureRandom

@Immutable
data class AghmUiState(
    val servers: List<ServerProfile> = emptyList(),
    val activeServerId: String? = null,
    val uiPrefs: UiPreferences = UiPreferences(),

    val isLoadingDashboard: Boolean = false,
    val status: ServerStatus? = null,
    val stats: StatsResponse? = null,
    val tlsStatus: TlsStatus? = null,
    val dashboardError: String? = null,

    val isLoadingQueryLog: Boolean = false,
    val queryLog: List<QueryLogEntry> = emptyList(),
    val queryLogOldest: String = "",
    val queryLogSearch: String = "",
    val queryLogFilter: String = "all",
    val queryLogError: String? = null,

    val isLoadingClients: Boolean = false,
    val clients: List<ClientEntry> = emptyList(),
    val autoClients: List<AutoClient> = emptyList(),
    val supportedTags: List<String> = emptyList(),
    val sniProxySupported: Boolean = false,
    val clientsError: String? = null,

    val isLoadingDns: Boolean = false,
    val dnsInfo: DnsInfo? = null,
    val dnsError: String? = null,

    val isLoadingFiltering: Boolean = false,
    val filteringStatus: FilteringStatus? = null,
    val rewrites: List<RewriteEntry> = emptyList(),
    val rewriteSettings: RewriteSettings = RewriteSettings(true),
    val accessList: AccessList? = null,
    val filteringError: String? = null,
    val ruleTemplates: List<RuleTemplate> = emptyList(),

    val toastMessage: String? = null,
    val updateState: UpdateUiState = UpdateUiState.Idle,
) {
    val activeServer: ServerProfile?
        get() = servers.firstOrNull { it.id == activeServerId } ?: servers.firstOrNull()
}

class AghmViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AghmApp
    private val prefs = app.preferences
    private val updater = app.updater

    private val _state = MutableStateFlow(AghmUiState())
    val state: StateFlow<AghmUiState> = _state.asStateFlow()

    val uiPrefs: StateFlow<UiPreferences> = _state
        .map { it.uiPrefs }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.uiPrefs)

    val toastMessage: StateFlow<String?> = _state
        .map { it.toastMessage }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private var apiClient: AghApiClient? = null

    init {
        val servers = prefs.loadServers()
        val activeId = prefs.loadActiveServerId() ?: servers.firstOrNull()?.id
        val uiPrefs = prefs.loadUiPreferences()
        val templates = prefs.loadRuleTemplates()
        _state.update {
            it.copy(
                servers = servers,
                activeServerId = activeId,
                uiPrefs = uiPrefs,
                ruleTemplates = templates,
            )
        }
        rebuildApiClient()
        if (_state.value.activeServer != null) {
            refreshAll()
        }
        if (uiPrefs.autoCheckUpdates) {
            checkForUpdates(silent = true)
        }
    }

    private fun rebuildApiClient() {
        val active = _state.value.activeServer
        apiClient = active?.let { AghApiClient(it) }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    private fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
    }

    // --- UI Preferences ---

    fun updateUiPreferences(transform: (UiPreferences) -> UiPreferences) {
        val next = transform(_state.value.uiPrefs)
        prefs.saveUiPreferences(next)
        _state.update { it.copy(uiPrefs = next) }
    }

    // --- Server Profiles ---

    fun saveServer(profile: ServerProfile, selectImmediately: Boolean = true) {
        val current = _state.value.servers.toMutableList()
        val idx = current.indexOfFirst { it.id == profile.id }
        if (idx >= 0) current[idx] = profile else current.add(profile)
        val nextActiveId = if (selectImmediately || _state.value.activeServerId == null) {
            profile.id
        } else {
            _state.value.activeServerId
        }
        prefs.saveServers(current)
        prefs.saveActiveServerId(nextActiveId)
        _state.update {
            it.copy(
                servers = current,
                activeServerId = nextActiveId,
                status = null,
                stats = null,
                clients = emptyList(),
                queryLog = emptyList(),
                dnsInfo = null,
                filteringStatus = null,
            )
        }
        rebuildApiClient()
        refreshAll()
    }

    fun selectServer(serverId: String) {
        if (_state.value.activeServerId == serverId) return
        prefs.saveActiveServerId(serverId)
        _state.update {
            it.copy(
                activeServerId = serverId,
                status = null,
                stats = null,
                clients = emptyList(),
                queryLog = emptyList(),
                dnsInfo = null,
                filteringStatus = null,
            )
        }
        rebuildApiClient()
        refreshAll()
    }

    fun deleteServer(serverId: String) {
        val current = _state.value.servers.filterNot { it.id == serverId }
        val nextActive = if (_state.value.activeServerId == serverId) {
            current.firstOrNull()?.id
        } else {
            _state.value.activeServerId
        }
        prefs.saveServers(current)
        prefs.saveActiveServerId(nextActive)
        _state.update { it.copy(servers = current, activeServerId = nextActive) }
        rebuildApiClient()
        if (nextActive != null) refreshAll()
    }

    suspend fun testServerConnection(profile: ServerProfile): Result<ServerStatus> = runCatching {
        AghApiClient(profile).getStatus()
    }

    // --- Refresh All ---

    fun refreshAll() {
        refreshDashboard()
        refreshClients()
        refreshQueryLog(reset = true)
    }

    // --- Dashboard ---

    fun refreshDashboard() {
        val api = apiClient ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingDashboard = true, dashboardError = null) }
            try {
                coroutineScope {
                    val statusDeferred = async { api.getStatus() }
                    val statsDeferred = async { api.getStats() }
                    val tlsDeferred = async { runCatching { api.getTlsStatus() }.getOrNull() }
                    _state.update {
                        it.copy(
                            isLoadingDashboard = false,
                            status = statusDeferred.await(),
                            stats = statsDeferred.await(),
                            tlsStatus = tlsDeferred.await() ?: it.tlsStatus,
                            dashboardError = null,
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoadingDashboard = false,
                        dashboardError = e.message ?: "Ошибка подключения к серверу",
                    )
                }
            }
        }
    }

    fun setProtection(enabled: Boolean, durationMs: Long? = null) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.setProtection(enabled, durationMs)
                refreshDashboard()
                showToast(if (enabled) "Защита включена" else "Защита приостановлена")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun resetStats() {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.resetStats()
                refreshDashboard()
                showToast("Статистика сброшена")
            } catch (e: Exception) {
                showToast("Ошибка сброса: ${e.message}")
            }
        }
    }

    // --- Query Log ---

    fun setQueryLogSearch(search: String) {
        _state.update { it.copy(queryLogSearch = search) }
        refreshQueryLog(reset = true)
    }

    fun setQueryLogFilter(filter: String) {
        _state.update { it.copy(queryLogFilter = filter) }
        refreshQueryLog(reset = true)
    }

    fun refreshQueryLog(reset: Boolean = true) {
        val api = apiClient ?: return
        viewModelScope.launch {
            val s = _state.value
            val olderThan = if (reset) "" else s.queryLogOldest
            if (!reset && olderThan.isBlank()) return@launch
            _state.update { it.copy(isLoadingQueryLog = true, queryLogError = null) }
            try {
                val res = api.getQueryLog(
                    limit = s.uiPrefs.queryLogLimit,
                    olderThan = olderThan,
                    search = s.queryLogSearch,
                    responseStatus = s.queryLogFilter,
                )
                _state.update {
                    it.copy(
                        isLoadingQueryLog = false,
                        queryLog = if (reset) res.data else it.queryLog + res.data,
                        queryLogOldest = res.oldest,
                        queryLogError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoadingQueryLog = false,
                        queryLogError = e.message ?: "Ошибка загрузки журнала",
                    )
                }
            }
        }
    }

    fun clearQueryLog() {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.clearQueryLog()
                _state.update { it.copy(queryLog = emptyList(), queryLogOldest = "") }
                showToast("Журнал запросов очищен")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun quickToggleDomainRule(domain: String, block: Boolean) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                val filtering = api.getFilteringStatus()
                val rule = if (block) "||$domain^" else "@@||$domain^"
                val opposite = if (block) "@@||$domain^" else "||$domain^"
                val nextRules = filtering.userRules
                    .filterNot { it.trim() == opposite || it.trim() == rule } + rule
                api.setUserRules(nextRules)
                showToast(if (block) "Домен $domain заблокирован" else "Домен $domain разрешён")
            } catch (e: Exception) {
                showToast("Ошибка правила: ${e.message}")
            }
        }
    }

    // --- Clients & Fork Per-Client DNS Policies ---

    fun refreshClients() {
        val api = apiClient ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingClients = true, clientsError = null) }
            try {
                val res = api.getClients()
                val tls = runCatching { api.getTlsStatus() }.getOrNull()
                _state.update {
                    it.copy(
                        isLoadingClients = false,
                        clients = res.clients,
                        autoClients = res.autoClients,
                        supportedTags = res.supportedTags,
                        sniProxySupported = res.sniProxySupported,
                        tlsStatus = tls ?: it.tlsStatus,
                        clientsError = null,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoadingClients = false,
                        clientsError = e.message ?: "Ошибка загрузки клиентов",
                    )
                }
            }
        }
    }

    suspend fun saveClient(originalName: String?, entry: ClientEntry): Result<Unit> {
        val api = apiClient ?: return Result.failure(IllegalStateException("Сервер не выбран"))
        return runCatching {
            if (originalName == null) {
                api.addClient(entry)
            } else {
                api.updateClient(originalName, entry)
            }
            refreshClients()
            showToast(if (originalName == null) "Клиент добавлен" else "Клиент обновлён")
        }
    }

    fun deleteClient(name: String, onDeleted: () -> Unit = {}) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.deleteClient(name)
                refreshClients()
                showToast("Клиент «$name» удалён")
                onDeleted()
            } catch (e: Exception) {
                showToast("Ошибка удаления: ${e.message}")
            }
        }
    }

    fun quickToggleClientPolicyDisabled(client: ClientEntry) {
        val policy = client.dnsPolicy ?: return
        viewModelScope.launch {
            val updated = client.copy(
                dnsPolicy = policy.copy(disabled = !policy.disabled),
                dnsPolicyUsage = null,
            )
            saveClient(client.name, updated).onFailure {
                showToast("Ошибка: ${it.message}")
            }
        }
    }

    suspend fun setClientSniProxy(
        name: String,
        enabled: Boolean,
        ipv4: String? = null,
        ipv6: String? = null,
    ): Result<Unit> {
        val api = apiClient ?: return Result.failure(IllegalStateException("Сервер не выбран"))
        return runCatching {
            api.setClientSniProxy(name, enabled, ipv4, ipv6)
            refreshClients()
            showToast(if (enabled) "SNI-прокси включён для $name" else "SNI-прокси выключен для $name")
        }
    }

    fun addRuleTemplate(name: String, content: String) {
        val next = _state.value.ruleTemplates + RuleTemplate(name = name.trim(), content = content.trim())
        prefs.saveRuleTemplates(next)
        _state.update { it.copy(ruleTemplates = next) }
        showToast("Шаблон «$name» сохранён")
    }

    fun deleteRuleTemplate(id: String) {
        val next = _state.value.ruleTemplates.filterNot { it.id == id }
        prefs.saveRuleTemplates(next)
        _state.update { it.copy(ruleTemplates = next) }
        showToast("Шаблон удалён")
    }

    // --- DNS Settings & Fork NXDOMAIN Retry ---

    fun refreshDnsInfo() {
        val api = apiClient ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingDns = true, dnsError = null) }
            try {
                val info = api.getDnsInfo()
                _state.update { it.copy(isLoadingDns = false, dnsInfo = info, dnsError = null) }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingDns = false, dnsError = e.message ?: "Ошибка загрузки DNS") }
            }
        }
    }

    suspend fun updateDnsConfig(patch: DnsConfigPatch): Result<Unit> {
        val api = apiClient ?: return Result.failure(IllegalStateException("Сервер не выбран"))
        return runCatching {
            api.updateDnsConfig(patch)
            refreshDnsInfo()
            showToast("Настройки DNS сохранены")
        }
    }

    fun clearDnsCache() {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.clearDnsCache()
                showToast("DNS-кэш очищен")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    // --- Filtering, Rewrites, Access Control ---

    fun refreshFilteringAndRewrites() {
        val api = apiClient ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingFiltering = true, filteringError = null) }
            try {
                coroutineScope {
                    val filt = async { api.getFilteringStatus() }
                    val rewrites = async { api.getRewrites() }
                    val rwSettings = async { runCatching { api.getRewriteSettings() }.getOrDefault(RewriteSettings(true)) }
                    val access = async { runCatching { api.getAccessList() }.getOrNull() }
                    _state.update {
                        it.copy(
                            isLoadingFiltering = false,
                            filteringStatus = filt.await(),
                            rewrites = rewrites.await(),
                            rewriteSettings = rwSettings.await(),
                            accessList = access.await() ?: it.accessList,
                            filteringError = null,
                        )
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoadingFiltering = false, filteringError = e.message ?: "Ошибка загрузки фильтров") }
            }
        }
    }

    fun toggleFilter(filter: FilterList, whitelist: Boolean, enabled: Boolean) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.toggleFilterUrl(filter, whitelist, enabled)
                refreshFilteringAndRewrites()
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun addFilter(name: String, url: String, whitelist: Boolean) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.addFilterUrl(name, url, whitelist)
                refreshFilteringAndRewrites()
                showToast("Фильтр добавлен")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun removeFilter(url: String, whitelist: Boolean) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.removeFilterUrl(url, whitelist)
                refreshFilteringAndRewrites()
                showToast("Фильтр удалён")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun refreshAllFilterLists() {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                val r1 = api.refreshFilters(whitelist = false)
                val r2 = api.refreshFilters(whitelist = true)
                refreshFilteringAndRewrites()
                showToast("Обновлено списков: ${r1.updated + r2.updated}")
            } catch (e: Exception) {
                showToast("Ошибка обновления: ${e.message}")
            }
        }
    }

    fun saveUserRules(rules: List<String>) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.setUserRules(rules)
                refreshFilteringAndRewrites()
                showToast("Пользовательские правила сохранены")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun addGlobalRewrite(domain: String, answer: String) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.addRewrite(domain.trim(), answer.trim(), true)
                refreshFilteringAndRewrites()
                showToast("Перезапись добавлена")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun toggleGlobalRewrite(entry: RewriteEntry, enabled: Boolean) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.updateRewrite(entry, entry.copy(enabled = enabled))
                refreshFilteringAndRewrites()
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun deleteGlobalRewrite(entry: RewriteEntry) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.deleteRewrite(entry.domain, entry.answer)
                refreshFilteringAndRewrites()
                showToast("Перезапись удалена")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    fun saveAccessList(accessList: AccessList) {
        val api = apiClient ?: return
        viewModelScope.launch {
            try {
                api.setAccessList(accessList)
                _state.update { it.copy(accessList = accessList) }
                showToast("Списки доступа сохранены")
            } catch (e: Exception) {
                showToast("Ошибка: ${e.message}")
            }
        }
    }

    // --- Auto-Updater ---

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _state.update { it.copy(updateState = UpdateUiState.Checking) }
            }
            val result = updater.checkForUpdates()
            _state.update { state ->
                val next = if (silent && result is UpdateUiState.Error) UpdateUiState.Idle else result
                state.copy(updateState = next)
            }
        }
    }

    fun downloadAndInstallUpdate(apkUrl: String, version: String) {
        viewModelScope.launch {
            _state.update { it.copy(updateState = UpdateUiState.Downloading(0f, version)) }
            val result = updater.downloadApk(apkUrl, version) { progress ->
                _state.update { it.copy(updateState = UpdateUiState.Downloading(progress, version)) }
            }
            result.onSuccess { file ->
                _state.update { it.copy(updateState = UpdateUiState.ReadyToInstall(file.absolutePath, version)) }
                val started = updater.installApk(file)
                if (!started) {
                    showToast("Разрешите установку из этого источника и нажмите «Установить» снова")
                }
            }.onFailure { err ->
                _state.update { it.copy(updateState = UpdateUiState.Error(err.message ?: "Ошибка загрузки")) }
            }
        }
    }

    fun triggerInstall(filePath: String) {
        val started = updater.installApk(File(filePath))
        if (!started) {
            showToast("Разрешите установку из неизвестных источников")
        }
    }

    companion object {
        private val random = SecureRandom()

        /** Matches 1nfeRiuM/AdGuardHome web UI: 16 random bytes as 32-char lowercase hex. */
        fun generateRandomClientId(): String {
            val bytes = ByteArray(16)
            random.nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
