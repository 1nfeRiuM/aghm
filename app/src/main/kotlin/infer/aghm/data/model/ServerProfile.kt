package infer.aghm.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class ServerProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val baseUrl: String,
    val username: String = "",
    val password: String = "",
    val allowSelfSigned: Boolean = false,
) {
    val normalizedBaseUrl: String
        get() = baseUrl.trim().trimEnd('/')
}

@Serializable
data class UiPreferences(
    /** 0 = System, 1 = Light, 2 = Dark, 3 = MonetSystem, 4 = MonetLight, 5 = MonetDark */
    val colorMode: Int = 3,
    val useGlass: Boolean = true,
    val enableBlur: Boolean = true,
    val enableSquircle: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val queryLogLimit: Int = 100,
)

@Serializable
data class RuleTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val content: String,
    val isBuiltIn: Boolean = false,
)
