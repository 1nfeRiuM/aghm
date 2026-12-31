package infer.aghm.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// --- Status & Protection ---

@Serializable
data class ServerStatus(
    val version: String = "",
    val language: String = "",
    @SerialName("dns_addresses") val dnsAddresses: List<String> = emptyList(),
    @SerialName("dns_port") val dnsPort: Int = 53,
    @SerialName("http_port") val httpPort: Int = 80,
    @SerialName("protection_disabled_duration") val protectionDisabledDuration: Long = 0L,
    @SerialName("start_time") val startTime: String = "",
    @SerialName("protection_enabled") val protectionEnabled: Boolean = true,
    @SerialName("dhcp_available") val dhcpAvailable: Boolean = false,
    val running: Boolean = true,
)

@Serializable
data class ProtectionRequest(
    val enabled: Boolean,
    val duration: Long? = null,
)

// --- Statistics ---

@Serializable
data class StatsResponse(
    @SerialName("time_units") val timeUnits: String = "hours",
    @SerialName("top_queried_domains") val topQueriedDomains: List<Map<String, Long>> = emptyList(),
    @SerialName("top_clients") val topClients: List<Map<String, Long>> = emptyList(),
    @SerialName("top_blocked_domains") val topBlockedDomains: List<Map<String, Long>> = emptyList(),
    @SerialName("top_upstreams_responses") val topUpstreamsResponses: List<Map<String, Long>> = emptyList(),
    @SerialName("top_upstreams_avg_time") val topUpstreamsAvgTime: List<Map<String, Double>> = emptyList(),
    @SerialName("dns_queries") val dnsQueries: List<Long> = emptyList(),
    @SerialName("blocked_filtering") val blockedFiltering: List<Long> = emptyList(),
    @SerialName("replaced_safebrowsing") val replacedSafebrowsing: List<Long> = emptyList(),
    @SerialName("replaced_parental") val replacedParental: List<Long> = emptyList(),
    @SerialName("num_dns_queries") val numDnsQueries: Long = 0L,
    @SerialName("num_blocked_filtering") val numBlockedFiltering: Long = 0L,
    @SerialName("num_replaced_safebrowsing") val numReplacedSafebrowsing: Long = 0L,
    @SerialName("num_replaced_safesearch") val numReplacedSafesearch: Long = 0L,
    @SerialName("num_replaced_parental") val numReplacedParental: Long = 0L,
    @SerialName("avg_processing_time") val avgProcessingTime: Double = 0.0,
) {
    val totalBlocked: Long
        get() = numBlockedFiltering + numReplacedSafebrowsing + numReplacedParental

    val blockedPercent: Float
        get() = if (numDnsQueries > 0) (totalBlocked.toFloat() / numDnsQueries.toFloat()) * 100f else 0f
}

// --- Query Log ---

@Serializable
data class QueryLogResponse(
    val oldest: String = "",
    val data: List<QueryLogEntry> = emptyList(),
)

@Serializable
data class QueryLogEntry(
    val reason: String = "",
    val elapsedMs: String = "0",
    val time: String = "",
    val client: String = "",
    @SerialName("client_proto") val clientProto: String = "",
    @SerialName("client_id") val clientId: String = "",
    @SerialName("client_info") val clientInfo: QueryClientInfo? = null,
    val cached: Boolean = false,
    val upstream: String = "",
    @SerialName("service_name") val serviceName: String = "",
    val status: String = "",
    @SerialName("answer_dnssec") val answerDnssec: Boolean = false,
    val question: QueryQuestion = QueryQuestion(),
    val rules: List<QueryRule> = emptyList(),
    val answer: List<QueryAnswer> = emptyList(),
) {
    val isBlocked: Boolean
        get() = reason.startsWith("Filtered")

    val isRewritten: Boolean
        get() = reason.startsWith("Rewrite")

    val isWhitelisted: Boolean
        get() = reason == "NotFilteredWhiteList"
}

@Serializable
data class QueryClientInfo(
    val name: String = "",
    val disallowed: Boolean = false,
    @SerialName("disallowed_rule") val disallowedRule: String = "",
)

@Serializable
data class QueryQuestion(
    val name: String = "",
    @SerialName("unicode_name") val unicodeName: String = "",
    val type: String = "",
    @SerialName("class") val qClass: String = "",
) {
    val displayName: String
        get() = unicodeName.ifBlank { name }
}

@Serializable
data class QueryRule(
    @SerialName("filter_list_id") val filterListId: Long = 0L,
    val text: String = "",
)

@Serializable
data class QueryAnswer(
    val type: String = "",
    val value: String = "",
    val ttl: Long = 0L,
)

// --- Clients & Fork Per-Client Encrypted DNS Policies ---

@Serializable
data class ClientsResponse(
    val clients: List<ClientEntry> = emptyList(),
    @SerialName("auto_clients") val autoClients: List<AutoClient> = emptyList(),
    @SerialName("supported_tags") val supportedTags: List<String> = emptyList(),
    @SerialName("sni_proxy_supported") val sniProxySupported: Boolean = false,
)

@Serializable
data class AutoClient(
    val ip: String = "",
    val name: String = "",
    val source: String = "",
)

@Serializable
data class ClientEntry(
    val name: String = "",
    val ids: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val upstreams: List<String> = emptyList(),
    @SerialName("upstreams_cache_size") val upstreamsCacheSize: Long = 0L,
    @SerialName("upstreams_cache_enabled") val upstreamsCacheEnabled: Boolean = false,
    @SerialName("use_global_settings") val useGlobalSettings: Boolean = true,
    @SerialName("filtering_enabled") val filteringEnabled: Boolean = false,
    @SerialName("parental_enabled") val parentalEnabled: Boolean = false,
    @SerialName("safebrowsing_enabled") val safebrowsingEnabled: Boolean = false,
    @SerialName("safe_search") val safeSearch: SafeSearchConfig? = null,
    @SerialName("use_global_blocked_services") val useGlobalBlockedServices: Boolean = true,
    @SerialName("blocked_services") val blockedServices: List<String> = emptyList(),
    @SerialName("ignore_querylog") val ignoreQuerylog: Boolean = false,
    @SerialName("ignore_statistics") val ignoreStatistics: Boolean = false,
    @SerialName("dns_policy") val dnsPolicy: ClientDnsPolicy? = null,
    @SerialName("dns_policy_usage") val dnsPolicyUsage: ClientDnsPolicyUsage? = null,
)

@Serializable
data class SafeSearchConfig(
    val enabled: Boolean = false,
    val bing: Boolean = false,
    val duckduckgo: Boolean = false,
    val ecosia: Boolean = false,
    val google: Boolean = false,
    val pixabay: Boolean = false,
    val yandex: Boolean = false,
    val youtube: Boolean = false,
)

@Serializable
data class SniProxyConfig(
    val enabled: Boolean = false,
    val ipv4: String = "",
    val ipv6: String = "",
)

@Serializable
data class SniProxyRequest(
    val name: String,
    val enabled: Boolean,
    val ipv4: String? = null,
    val ipv6: String? = null,
)

/**
 * 1nfeRiuM/AdGuardHome per-client-controls / preview/sni-proxy fork:
 * Per-client encrypted DNS policy (DoT / DoH / DoQ matched by ClientID).
 */
@Serializable
data class ClientDnsPolicy(
    val rate: Int = 0,
    val burst: Int = 0,
    val daily: Long = 0L,
    val monthly: Long = 0L,
    val disabled: Boolean = false,
    val expires: String = "",
    @SerialName("allowed_domains") val allowedDomains: List<String> = emptyList(),
    @SerialName("blocked_domains") val blockedDomains: List<String> = emptyList(),
    val rewrites: List<ClientDnsRewrite> = emptyList(),
    @SerialName("sni_proxy") val sniProxy: SniProxyConfig? = null,
) {
    val isActive: Boolean
        get() = rate > 0 || burst > 0 || daily > 0L || monthly > 0L ||
            disabled || expires.isNotBlank() ||
            allowedDomains.isNotEmpty() || blockedDomains.isNotEmpty() ||
            rewrites.isNotEmpty() || (sniProxy?.enabled == true)
}

@Serializable
data class ClientDnsRewrite(
    val domain: String,
    /** One of "A", "AAAA", "CNAME", "NXDOMAIN" */
    val type: String,
    /** Empty string for NXDOMAIN */
    val answer: String = "",
)

@Serializable
data class ClientDnsPolicyUsage(
    val accepted: Long = 0L,
    val rejected: Long = 0L,
    val today: Long = 0L,
    @SerialName("this_month") val thisMonth: Long = 0L,
)

@Serializable
data class ClientUpdateRequest(
    val name: String,
    val data: ClientEntry,
)

@Serializable
data class ClientDeleteRequest(
    val name: String,
)

// --- TLS Status (used for DoT <client_id>.<server_name> display) ---

@Serializable
data class TlsStatus(
    val enabled: Boolean = false,
    @SerialName("server_name") val serverName: String = "",
    @SerialName("port_https") val portHttps: Int = 443,
    @SerialName("port_dns_over_tls") val portDnsOverTls: Int = 853,
    @SerialName("port_dns_over_quic") val portDnsOverQuic: Int = 853,
)

// --- DNS Settings & Fork NXDOMAIN Retry ---

@Serializable
data class DnsInfo(
    @SerialName("upstream_dns") val upstreamDns: List<String> = emptyList(),
    @SerialName("bootstrap_dns") val bootstrapDns: List<String> = emptyList(),
    @SerialName("fallback_dns") val fallbackDns: List<String> = emptyList(),
    @SerialName("upstream_mode") val upstreamMode: String = "load_balance",
    @SerialName("upstream_timeout") val upstreamTimeout: Int = 10,
    val ratelimit: Int = 20,
    @SerialName("blocking_mode") val blockingMode: String = "default",
    @SerialName("blocking_ipv4") val blockingIpv4: String = "",
    @SerialName("blocking_ipv6") val blockingIpv6: String = "",
    @SerialName("blocked_response_ttl") val blockedResponseTtl: Int = 10,
    @SerialName("edns_cs_enabled") val ednsCsEnabled: Boolean = false,
    @SerialName("dnssec_enabled") val dnssecEnabled: Boolean = false,
    @SerialName("disable_ipv6") val disableIpv6: Boolean = false,
    @SerialName("cache_enabled") val cacheEnabled: Boolean = true,
    @SerialName("cache_size") val cacheSize: Long = 4194304L,
    @SerialName("cache_ttl_min") val cacheTtlMin: Int = 0,
    @SerialName("cache_ttl_max") val cacheTtlMax: Int = 0,
    @SerialName("cache_optimistic") val cacheOptimistic: Boolean = false,
    @SerialName("resolve_clients") val resolveClients: Boolean = true,
    @SerialName("nxdomain_retry") val nxdomainRetry: NxDomainRetryConfig = NxDomainRetryConfig(),
)

/**
 * 1nfeRiuM/AdGuardHome per-client-controls fork:
 * Bounded opt-in NXDOMAIN retry via clean DoH upstreams.
 */
@Serializable
data class NxDomainRetryConfig(
    val enabled: Boolean = false,
    val domains: List<String> = emptyList(),
    val upstreams: List<String> = emptyList(),
)

@Serializable
data class DnsConfigPatch(
    @SerialName("upstream_dns") val upstreamDns: List<String>? = null,
    @SerialName("bootstrap_dns") val bootstrapDns: List<String>? = null,
    @SerialName("fallback_dns") val fallbackDns: List<String>? = null,
    @SerialName("upstream_mode") val upstreamMode: String? = null,
    val ratelimit: Int? = null,
    @SerialName("blocking_mode") val blockingMode: String? = null,
    @SerialName("dnssec_enabled") val dnssecEnabled: Boolean? = null,
    @SerialName("disable_ipv6") val disableIpv6: Boolean? = null,
    @SerialName("cache_enabled") val cacheEnabled: Boolean? = null,
    @SerialName("cache_size") val cacheSize: Long? = null,
    @SerialName("cache_optimistic") val cacheOptimistic: Boolean? = null,
    @SerialName("nxdomain_retry") val nxdomainRetry: NxDomainRetryConfig? = null,
)

// --- Filtering, Custom Rules, Rewrites, Access ---

@Serializable
data class FilteringStatus(
    val enabled: Boolean = true,
    val interval: Int = 24,
    val filters: List<FilterList> = emptyList(),
    @SerialName("whitelist_filters") val whitelistFilters: List<FilterList> = emptyList(),
    @SerialName("user_rules") val userRules: List<String> = emptyList(),
)

@Serializable
data class FilterList(
    val id: Long = 0L,
    val enabled: Boolean = true,
    val url: String = "",
    val name: String = "",
    @SerialName("rules_count") val rulesCount: Long = 0L,
    @SerialName("last_updated") val lastUpdated: String = "",
)

@Serializable
data class FilteringConfigRequest(
    val enabled: Boolean,
    val interval: Int,
)

@Serializable
data class AddFilterUrlRequest(
    val name: String,
    val url: String,
    val whitelist: Boolean,
)

@Serializable
data class RemoveFilterUrlRequest(
    val url: String,
    val whitelist: Boolean,
)

@Serializable
data class SetFilterUrlRequest(
    val url: String,
    val whitelist: Boolean,
    val data: FilterUrlData,
)

@Serializable
data class FilterUrlData(
    val name: String,
    val url: String,
    val enabled: Boolean,
)

@Serializable
data class SetRulesRequest(
    val rules: List<String>,
)

@Serializable
data class RefreshFiltersRequest(
    val whitelist: Boolean,
)

@Serializable
data class RefreshFiltersResponse(
    val updated: Int = 0,
)

@Serializable
data class RewriteEntry(
    val domain: String,
    val answer: String,
    val enabled: Boolean = true,
)

@Serializable
data class RewriteDeleteRequest(
    val domain: String,
    val answer: String,
)

@Serializable
data class RewriteUpdateRequest(
    val target: RewriteDeleteRequest,
    val update: RewriteEntry,
)

@Serializable
data class RewriteSettings(
    val enabled: Boolean = true,
)

@Serializable
data class AccessList(
    @SerialName("allowed_clients") val allowedClients: List<String> = emptyList(),
    @SerialName("disallowed_clients") val disallowedClients: List<String> = emptyList(),
    @SerialName("blocked_hosts") val blockedHosts: List<String> = emptyList(),
)
