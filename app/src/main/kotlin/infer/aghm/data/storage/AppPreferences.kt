package infer.aghm.data.storage

import android.content.Context
import android.content.SharedPreferences
import infer.aghm.data.model.RuleTemplate
import infer.aghm.data.model.ServerProfile
import infer.aghm.data.model.UiPreferences
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("aghm_prefs", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadServers(): List<ServerProfile> {
        val raw = prefs.getString(KEY_SERVERS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ServerProfile>>(raw) }.getOrDefault(emptyList())
    }

    fun saveServers(servers: List<ServerProfile>) {
        prefs.edit().putString(KEY_SERVERS, json.encodeToString(servers)).apply()
    }

    fun loadActiveServerId(): String? = prefs.getString(KEY_ACTIVE_SERVER, null)

    fun saveActiveServerId(id: String?) {
        prefs.edit().putString(KEY_ACTIVE_SERVER, id).apply()
    }

    fun loadUiPreferences(): UiPreferences {
        val raw = prefs.getString(KEY_UI_PREFS, null) ?: return UiPreferences()
        return runCatching { json.decodeFromString<UiPreferences>(raw) }.getOrDefault(UiPreferences())
    }

    fun saveUiPreferences(uiPrefs: UiPreferences) {
        prefs.edit().putString(KEY_UI_PREFS, json.encodeToString(uiPrefs)).apply()
    }

    fun loadRuleTemplates(): List<RuleTemplate> {
        val raw = prefs.getString(KEY_RULE_TEMPLATES, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<RuleTemplate>>(raw) }.getOrDefault(emptyList())
    }

    fun saveRuleTemplates(templates: List<RuleTemplate>) {
        prefs.edit().putString(KEY_RULE_TEMPLATES, json.encodeToString(templates)).apply()
    }

    companion object {
        private const val KEY_SERVERS = "servers_json"
        private const val KEY_ACTIVE_SERVER = "active_server_id"
        private const val KEY_UI_PREFS = "ui_prefs_json"
        private const val KEY_RULE_TEMPLATES = "rule_templates_json"
    }
}
