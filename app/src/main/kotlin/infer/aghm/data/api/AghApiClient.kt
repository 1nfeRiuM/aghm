package infer.aghm.data.api

import infer.aghm.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class AghApiException(
    val code: Int,
    override val message: String,
) : IOException(message)

class AghApiClient(
    val profile: ServerProfile,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val jsonMediaType = "application/json".toMediaType()

    private val client: OkHttpClient = buildHttpClient(profile)

    private fun buildHttpClient(profile: ServerProfile): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)

        if (profile.username.isNotBlank() || profile.password.isNotBlank()) {
            val basicHeader = Credentials.basic(profile.username, profile.password)
            builder.addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("Authorization", basicHeader)
                    .build()
                chain.proceed(req)
            }
        }

        if (profile.allowSelfSigned) {
            val trustAll = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
                override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            val sslContext = SSLContext.getInstance("TLS")
            sslContext.init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
            builder.sslSocketFactory(sslContext.socketFactory, trustAll)
            builder.hostnameVerifier { _, _ -> true }
        }

        return builder.build()
    }

    private fun buildUrl(path: String, query: Map<String, String> = emptyMap()): String {
        val raw = "${profile.normalizedBaseUrl}$path"
        val parsed = raw.toHttpUrlOrNull() ?: throw AghApiException(0, "Некорректный URL сервера: $raw")
        if (query.isEmpty()) return parsed.toString()
        val urlBuilder = parsed.newBuilder()
        query.forEach { (k, v) -> if (v.isNotEmpty()) urlBuilder.addQueryParameter(k, v) }
        return urlBuilder.build().toString()
    }

    private suspend inline fun <reified T> get(
        path: String,
        query: Map<String, String> = emptyMap(),
    ): T = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(buildUrl(path, query))
            .get()
            .build()
        executeAndDecode(request)
    }

    private suspend inline fun <reified Req> postUnit(
        path: String,
        body: Req? = null,
    ) = withContext(Dispatchers.IO) {
        val payload = if (body != null) json.encodeToString(body) else ""
        val request = Request.Builder()
            .url(buildUrl(path))
            .post(payload.toByteArray(Charsets.UTF_8).toRequestBody(jsonMediaType))
            .build()
        executeRaw(request)
    }

    private suspend inline fun <reified Req, reified Res> postJson(
        path: String,
        body: Req,
    ): Res = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(body)
        val request = Request.Builder()
            .url(buildUrl(path))
            .post(payload.toByteArray(Charsets.UTF_8).toRequestBody(jsonMediaType))
            .build()
        executeAndDecode(request)
    }

    private suspend inline fun <reified Req> putUnit(
        path: String,
        body: Req,
    ) = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(body)
        val request = Request.Builder()
            .url(buildUrl(path))
            .put(payload.toByteArray(Charsets.UTF_8).toRequestBody(jsonMediaType))
            .build()
        executeRaw(request)
    }

    private fun executeRaw(request: Request): String {
        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val msg = responseBody.trim().ifBlank { "HTTP ${response.code} ${response.message}" }
                throw AghApiException(response.code, msg)
            }
            return responseBody
        }
    }

    private inline fun <reified T> executeAndDecode(request: Request): T {
        val raw = executeRaw(request)
        return json.decodeFromString(raw)
    }

    // --- Status & Protection ---

    suspend fun getStatus(): ServerStatus = get("/control/status")

    suspend fun setProtection(enabled: Boolean, durationMs: Long? = null) {
        val req = if (!enabled && durationMs != null && durationMs > 0L) {
            ProtectionRequest(enabled = false, duration = durationMs)
        } else {
            ProtectionRequest(enabled = enabled)
        }
        postUnit("/control/protection", req)
    }

    // --- Statistics ---

    suspend fun getStats(): StatsResponse = get("/control/stats")

    suspend fun resetStats() = postUnit<Unit>("/control/stats_reset")

    // --- Query Log ---

    suspend fun getQueryLog(
        limit: Int = 100,
        olderThan: String = "",
        search: String = "",
        responseStatus: String = "all",
    ): QueryLogResponse {
        val params = buildMap {
            put("limit", limit.toString())
            if (olderThan.isNotBlank()) put("older_than", olderThan)
            if (search.isNotBlank()) put("search", search)
            if (responseStatus.isNotBlank() && responseStatus != "all") {
                put("response_status", responseStatus)
            }
        }
        return get("/control/querylog", params)
    }

    suspend fun clearQueryLog() = postUnit<Unit>("/control/querylog_clear")

    // --- Clients & Per-Client Encrypted DNS Policies ---

    suspend fun getClients(): ClientsResponse = get("/control/clients")

    suspend fun addClient(client: ClientEntry) {
        postUnit("/control/clients/add", client)
    }

    suspend fun updateClient(originalName: String, updated: ClientEntry) {
        postUnit("/control/clients/update", ClientUpdateRequest(name = originalName, data = updated))
    }

    suspend fun deleteClient(name: String) {
        postUnit("/control/clients/delete", ClientDeleteRequest(name = name))
    }

    suspend fun setClientSniProxy(
        name: String,
        enabled: Boolean,
        ipv4: String? = null,
        ipv6: String? = null,
    ) {
        postUnit(
            "/control/clients/sni_proxy",
            SniProxyRequest(name = name, enabled = enabled, ipv4 = ipv4, ipv6 = ipv6),
        )
    }

    // --- TLS Status ---

    suspend fun getTlsStatus(): TlsStatus = get("/control/tls/status")

    // --- DNS Settings & Fork NXDOMAIN Retry ---

    suspend fun getDnsInfo(): DnsInfo = get("/control/dns_info")

    suspend fun updateDnsConfig(patch: DnsConfigPatch) {
        postUnit("/control/dns_config", patch)
    }

    suspend fun clearDnsCache() = postUnit<Unit>("/control/cache_clear")

    // --- Filtering & User Rules ---

    suspend fun getFilteringStatus(): FilteringStatus = get("/control/filtering/status")

    suspend fun setFilteringConfig(enabled: Boolean, intervalHours: Int) {
        postUnit("/control/filtering/config", FilteringConfigRequest(enabled, intervalHours))
    }

    suspend fun addFilterUrl(name: String, url: String, whitelist: Boolean) {
        postUnit("/control/filtering/add_url", AddFilterUrlRequest(name, url, whitelist))
    }

    suspend fun removeFilterUrl(url: String, whitelist: Boolean) {
        postUnit("/control/filtering/remove_url", RemoveFilterUrlRequest(url, whitelist))
    }

    suspend fun toggleFilterUrl(filter: FilterList, whitelist: Boolean, enabled: Boolean) {
        postUnit(
            "/control/filtering/set_url",
            SetFilterUrlRequest(
                url = filter.url,
                whitelist = whitelist,
                data = FilterUrlData(name = filter.name, url = filter.url, enabled = enabled),
            ),
        )
    }

    suspend fun refreshFilters(whitelist: Boolean): RefreshFiltersResponse =
        postJson("/control/filtering/refresh", RefreshFiltersRequest(whitelist))

    suspend fun setUserRules(rules: List<String>) {
        postUnit("/control/filtering/set_rules", SetRulesRequest(rules))
    }

    // --- Global DNS Rewrites ---

    suspend fun getRewrites(): List<RewriteEntry> = get("/control/rewrite/list")

    suspend fun addRewrite(domain: String, answer: String, enabled: Boolean = true) {
        postUnit("/control/rewrite/add", RewriteEntry(domain, answer, enabled))
    }

    suspend fun deleteRewrite(domain: String, answer: String) {
        postUnit("/control/rewrite/delete", RewriteDeleteRequest(domain, answer))
    }

    suspend fun updateRewrite(target: RewriteEntry, updated: RewriteEntry) {
        putUnit(
            "/control/rewrite/update",
            RewriteUpdateRequest(
                target = RewriteDeleteRequest(target.domain, target.answer),
                update = updated,
            ),
        )
    }

    suspend fun getRewriteSettings(): RewriteSettings = get("/control/rewrite/settings")

    suspend fun setRewriteSettings(enabled: Boolean) {
        putUnit("/control/rewrite/settings/update", RewriteSettings(enabled))
    }

    // --- Access Control ---

    suspend fun getAccessList(): AccessList = get("/control/access/list")

    suspend fun setAccessList(accessList: AccessList) {
        postUnit("/control/access/set", accessList)
    }
}
