package infer.aghm.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface AghmRoute : NavKey {
    @Serializable
    data object Main : AghmRoute

    @Serializable
    data class ClientDetail(
        val clientName: String?,
        val prefillIp: String? = null,
        val prefillName: String? = null,
    ) : AghmRoute

    @Serializable
    data object DnsSettings : AghmRoute

    @Serializable
    data object Servers : AghmRoute

    @Serializable
    data object AccessControl : AghmRoute

    @Serializable
    data object ThemeSettings : AghmRoute
}
