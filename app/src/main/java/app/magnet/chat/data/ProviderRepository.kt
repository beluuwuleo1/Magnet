package app.magnet.chat.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.magnet.chat.llm.AetherProvider
import app.magnet.chat.llm.KaminetProvider
import app.magnet.chat.llm.ModelCatalog
import app.magnet.chat.llm.ModelEntry
import app.magnet.chat.llm.ProviderApiKey
import app.magnet.chat.llm.ProviderKeyPool
import app.magnet.chat.llm.ProviderConfig
import app.magnet.chat.llm.ProviderType
import app.magnet.chat.llm.effectiveApiKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.providerStore by preferencesDataStore(name = "providers")

class ProviderRepository(
    private val context: Context,
    private val keys: KeyStoreManager,
    private val localModels: app.magnet.chat.local.LocalModelManager,
    private val chatGpt: app.magnet.chat.chatgpt.ChatGptAccounts,
    private val settings: SettingsRepository,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val listKey = stringPreferencesKey("provider_list")
    private val headersRevision = longPreferencesKey("provider_headers_revision")
    private val catalogRefreshLocks = java.util.concurrent.ConcurrentHashMap<String, Mutex>()
    private val automaticCatalogChecks = java.util.concurrent.ConcurrentHashMap<ProviderConfig, Long>()

    val providers: Flow<List<ProviderConfig>> = kotlinx.coroutines.flow.combine(context.providerStore.data, localModels.installed, chatGpt.state) { prefs, installed, accounts ->
        AetherProvider.restoreModels(aetherModels(prefs))
        val saved = prefs[listKey]?.let { raw ->
            runCatching {
                json.decodeFromString(ListSerializer(ProviderConfig.serializer()), raw)
            }.getOrDefault(emptyList())
        } ?: emptyList()
        val aetherCustom = prefs[customModelsKey(AetherProvider.ID)]?.let { raw ->
            runCatching {
                json.decodeFromString<List<ModelEntry>>(raw)
            }.getOrDefault(emptyList())
        }?.map { it.id }?.toSet().orEmpty()
        AetherProvider.customModelIds = aetherCustom
        accounts.accounts.filter { it.connected && it.models.isNotEmpty() }.map { it.config() } +
            listOf(
                KaminetProvider.config,
                AetherProvider.config.copy(model = AetherProvider.sanitize(saved.firstOrNull { it.id == AetherProvider.ID }?.model, aetherCustom)),
            ) + saved.filterNot { it.id == AetherProvider.ID || it.id == KaminetProvider.ID || app.magnet.chat.chatgpt.ChatGptProtocol.isProvider(it.id) || app.magnet.chat.local.LocalModelCatalog.isLocal(it.id) || it.baseUrl.startsWith("local://") } + localModels.configs(installed)
    }.combine(settings.settings) { available, saved ->
        ProviderListPreferences.apply(available.map { config ->
            if (app.magnet.chat.llm.ProviderHeaders.editable(config)) config.copy(headers = keys.providerHeaders(config.id)) else config
        }, saved.providerOrder, saved.disabledProviderIds)
    }

    suspend fun setEnabled(id: String, enabled: Boolean) = settings.setProviderEnabled(id, enabled)

    suspend fun move(id: String, direction: Int, visibleIds: List<String>) =
        settings.moveProvider(id, direction, providers.first().map { it.id }, visibleIds)

    /**
     * Fetched model catalogs per provider id, persisted so the pickers show
     * every model a provider offers without refetching on each open. Custom
     * models added by the user merge at the top of each list.
     */
    val catalogs: Flow<Map<String, List<ModelEntry>>> = kotlinx.coroutines.flow.combine(context.providerStore.data, localModels.installed, chatGpt.state) { prefs, installed, accounts ->
        val catalogMap = prefs.asMap().asSequence()
            .filter { it.key.name.startsWith(CATALOG_PREFIX) }
            .mapNotNull { (key, value) ->
                val providerId = key.name.removePrefix(CATALOG_PREFIX)
                runCatching {
                    json.decodeFromString(ListSerializer(ModelEntry.serializer()), value as String)
                }.getOrNull()?.let { providerId to it }
            }
            .toMap().toMutableMap()

        catalogMap[AetherProvider.ID] = aetherModels(prefs)
        if (catalogMap[KaminetProvider.ID].isNullOrEmpty()) {
            catalogMap[KaminetProvider.ID] = listOf(ModelEntry(KaminetProvider.DEFAULT_MODEL, note = "Интарк"))
        }

        prefs.asMap().asSequence()
            .filter { it.key.name.startsWith(CUSTOM_MODELS_PREFIX) }
            .forEach { (key, value) ->
                val providerId = key.name.removePrefix(CUSTOM_MODELS_PREFIX)
                val customList = runCatching {
                    json.decodeFromString(ListSerializer(ModelEntry.serializer()), value as String)
                }.getOrDefault(emptyList())
                if (customList.isNotEmpty()) {
                    val fetched = catalogMap[providerId].orEmpty()
                    val enriched = customList.map { custom -> fetched.firstOrNull { it.id == custom.id }?.let { reported ->
                        reported.copy(custom = true, reasoning = reported.reasoning ?: custom.reasoning,
                            note = custom.note ?: reported.note)
                    } ?: custom }
                    val base = fetched.filterNot { baseEntry ->
                        customList.any { it.id == baseEntry.id }
                    }
                    catalogMap[providerId] = enriched + base
                }
            }

        localModels.configs(installed).forEach { config ->
            catalogMap[config.id] = listOf(ModelEntry(config.model, reasoning = false, note = "On-device text chat"))
        }
        catalogMap.keys.filter { app.magnet.chat.chatgpt.ChatGptProtocol.isProvider(it) }.forEach { catalogMap.remove(it) }
        accounts.accounts.filter { it.connected }.forEach { catalogMap[it.providerId] = it.models }
        catalogMap
    }

    suspend fun catalog(providerId: String): List<ModelEntry> =
        catalogs.first()[providerId].orEmpty()

    suspend fun refreshCatalog(providerId: String, automatic: Boolean = false): String? =
        catalogRefreshLocks.getOrPut(providerId) { Mutex() }.withLock {
            val provider = current().firstOrNull { it.id == providerId } ?: return@withLock "Provider unavailable"
            if (app.magnet.chat.local.LocalModelCatalog.isLocal(providerId)) return@withLock null
            val connection = provider.copy(name = "", model = "", enabled = true)
            val now = System.nanoTime()
            if (automatic && automaticCatalogChecks[connection]?.let { now - it < 300_000_000_000L } == true)
                return@withLock null
            // Cache failures briefly too: switching models must not repeatedly hit an unavailable /models endpoint.
            automaticCatalogChecks[connection] = now
            val key = if (providerId == AetherProvider.ID) aetherApiKey()
                else provider.effectiveApiKey(apiKey(providerId))
            val pool = if (app.magnet.chat.llm.ProviderHeaders.editable(provider)) keys.providerKeyPool(providerId) else null
            if (pool?.keys?.isNotEmpty() == true && pool.keys.none { it.enabled }) return@withLock "Enable an API key in connection controls."
            val candidates = pool?.let { app.magnet.chat.llm.RotatingKeyProvider.orderedKeys(providerId, it).map { entry -> entry.value } }.orEmpty().ifEmpty { listOf(key) }
            val result = try {
                var response: ModelCatalog.Result = ModelCatalog.Result.Failed("Provider unavailable")
                for (candidate in candidates) {
                    response = ModelCatalog.listModels(provider, candidate)
                    if (response !is ModelCatalog.Result.Failed || response.status !in setOf(401, 402, 403, 429)) break
                }
                response
            }
            catch (e: kotlinx.coroutines.CancellationException) {
                automaticCatalogChecks.remove(connection)
                throw e
            }
            when (result) {
                is ModelCatalog.Result.Models -> {
                    if (result.models.isEmpty()) return@withLock "No model capabilities reported"
                    val currentConnection = current().firstOrNull { it.id == providerId }?.copy(name = "", model = "", enabled = true)
                    if (currentConnection != connection) return@withLock "Provider connection changed. Try again."
                    saveCatalog(providerId, result.models)
                    null
                }
                is ModelCatalog.Result.Failed -> result.message
            }
        }

    suspend fun detectReasoningLevels(config: ProviderConfig): List<String> {
        fun sameConnection(provider: ProviderConfig?) = provider?.let {
            it.type == config.type && it.baseUrl.trimEnd('/') == config.baseUrl.trimEnd('/') && it.headers == config.headers
        } == true
        check(sameConnection(current().firstOrNull { it.id == config.id })) { "Provider connection changed. Reopen thinking settings." }
        check(!app.magnet.chat.llm.ReasoningDefaults.isLocal(config)) { "This model uses native on/off control." }
        refreshCatalog(config.id)?.let { error(it) } // Explicit check always bypasses the automatic refresh cache.
        check(sameConnection(current().firstOrNull { it.id == config.id })) { "Provider connection changed. Reopen thinking settings." }
        val entry = catalog(config.id).firstOrNull { it.id == config.model }
        check(entry?.reasoningEfforts != null) { "This provider does not report reasoning levels for this model. Keep your levels or edit them manually." }
        val levels = app.magnet.chat.agent.ThinkingSpecs.forProvider(config, entry).reportedLevels
        check(!levels.isNullOrEmpty()) { "No adjustable reasoning levels reported for this model." }
        return levels
    }

    suspend fun customModels(providerId: String): List<ModelEntry> {
        val raw = context.providerStore.data.first()[customModelsKey(providerId)] ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<ModelEntry>>(raw)
        }.getOrDefault(emptyList())
    }

    suspend fun resolveAetherConfig(config: ProviderConfig): ProviderConfig {
        if (config.id != AetherProvider.ID) {
            if (!app.magnet.chat.llm.ProviderHeaders.editable(config)) return config
            val headers = keys.providerHeaders(config.id)
            if (headers.any { it.enabled }) {
                val current = current().firstOrNull { it.id == config.id }
                check(current?.baseUrl == config.baseUrl && current.type == config.type) {
                    "This provider connection changed. Choose its model again before resuming."
                }
            }
            return config.copy(headers = headers)
        }
        providers.first() // A background resume can arrive before the UI starts collecting.
        val custom = customModels(AetherProvider.ID).map { it.id }.toSet()
        return config.copy(model = AetherProvider.sanitize(config.model, custom))
    }

    suspend fun addCustomModel(providerId: String, modelId: String, reasoning: Boolean? = null) {
        if (app.magnet.chat.chatgpt.ChatGptProtocol.isProvider(providerId)) return
        if (app.magnet.chat.local.LocalModelCatalog.isLocal(providerId)) return
        val clean = modelId.trim()
        if (clean.isBlank()) return
        context.providerStore.edit { prefs ->
            val key = customModelsKey(providerId)
            val raw = prefs[key]
            val existing = if (raw == null) emptyList() else runCatching {
                json.decodeFromString<List<ModelEntry>>(raw)
            }.getOrDefault(emptyList())
            val updated = listOf(ModelEntry(clean, reasoning = reasoning, custom = true)) +
                existing.filterNot { it.id == clean }
            prefs[key] = json.encodeToString(ListSerializer(ModelEntry.serializer()), updated)
        }
    }

    suspend fun removeCustomModel(providerId: String, modelId: String) {
        context.providerStore.edit { prefs ->
            val key = customModelsKey(providerId)
            val raw = prefs[key]
            val existing = if (raw == null) emptyList() else runCatching {
                json.decodeFromString<List<ModelEntry>>(raw)
            }.getOrDefault(emptyList())
            val updated = existing.filterNot { it.id == modelId }
            if (updated.isEmpty()) prefs.remove(key)
            else prefs[key] = json.encodeToString(ListSerializer(ModelEntry.serializer()), updated)
        }
    }

    suspend fun saveCatalog(providerId: String, entries: List<ModelEntry>) {
        context.providerStore.edit { prefs ->
            prefs[catalogKey(providerId)] =
                json.encodeToString(ListSerializer(ModelEntry.serializer()), entries)
            if (providerId == AetherProvider.ID) prefs[aetherCatalogSource] = AetherProvider.CATALOG_SOURCE
        }
        if (providerId == AetherProvider.ID) AetherProvider.restoreModels(entries)
    }

    // Old catalog_aether snapshots came from Zen or the hardcoded pool, not Kilo.
    private val aetherCatalogSource = stringPreferencesKey("aether_catalog_source")
    private fun aetherModels(prefs: Preferences): List<ModelEntry> = AetherProvider.cachedModels(
        prefs[catalogKey(AetherProvider.ID)], prefs[aetherCatalogSource],
    )

    suspend fun add(name: String, type: ProviderType, baseUrl: String, model: String, apiKey: String,
        headers: List<app.magnet.chat.llm.ProviderHeader> = emptyList()): ProviderConfig =
        add(name, type, baseUrl, model, ProviderKeyPool(apiKey.trim().takeIf { it.isNotEmpty() }?.let {
            listOf(ProviderApiKey(value = it))
        }.orEmpty()), headers)

    suspend fun add(name: String, type: ProviderType, baseUrl: String, model: String, apiKeys: ProviderKeyPool,
        headers: List<app.magnet.chat.llm.ProviderHeader> = emptyList()): ProviderConfig {
        require(apiKeys.error() == null) { apiKeys.error().orEmpty() }
        val config = ProviderConfig(
            id = UUID.randomUUID().toString(),
            name = name,
            type = type,
            baseUrl = baseUrl.ifBlank { type.defaultBaseUrl },
            model = model,
            headers = app.magnet.chat.llm.ProviderHeaders.normalized(headers),
        )
        keys.putProviderHeaders(config.id, config.headers)
        keys.putProviderControls(config.id, apiKeys, app.magnet.chat.llm.ProviderProxy())
        save(current() + config)
        return config
    }

    suspend fun update(config: ProviderConfig, apiKey: String?) = updateConnection(config) {
        if (apiKey != null) keys.putKey(config.id, apiKey)
    }

    suspend fun update(config: ProviderConfig, apiKeys: ProviderKeyPool) {
        require(apiKeys.error() == null) { apiKeys.error().orEmpty() }
        updateConnection(config) { keys.putProviderControls(config.id, apiKeys, keys.providerProxy(config.id)) }
    }

    private suspend fun updateConnection(config: ProviderConfig, saveKeys: () -> Unit) {
        automaticCatalogChecks.keys.removeIf { it.id == config.id }
        if (app.magnet.chat.chatgpt.ChatGptProtocol.isProvider(config.id)) return
        if (app.magnet.chat.local.LocalModelCatalog.isLocal(config.id)) return
        if (config.id == AetherProvider.ID) {
            val custom = customModels(AetherProvider.ID).map { it.id }.toSet()
            save(current().map { if (it.id == config.id) AetherProvider.config.copy(model = AetherProvider.sanitize(config.model, custom)) else it })
            return
        }
        val headers = app.magnet.chat.llm.ProviderHeaders.normalized(config.headers)
        saveKeys()
        keys.putProviderHeaders(config.id, headers)
        save(current().map { if (it.id == config.id) config else it })
    }

    suspend fun controls(config: ProviderConfig): app.magnet.chat.llm.ProviderKeyPool? {
        if (!app.magnet.chat.llm.ProviderHeaders.editable(config)) return null
        val live = current().firstOrNull { it.id == config.id } ?: return null
        check(live.type == config.type && live.baseUrl.trimEnd('/') == config.baseUrl.trimEnd('/')) {
            "Provider connection changed. Choose its model again before continuing."
        }
        return keys.providerKeyPool(config.id)
    }

    suspend fun saveGlobalProxy(proxy: app.magnet.chat.llm.ProviderProxy) {
        keys.putGlobalProviderProxy(proxy)
        automaticCatalogChecks.clear()
        context.providerStore.edit { it[headersRevision] = (it[headersRevision] ?: 0L) + 1L }
    }

    suspend fun saveControls(config: ProviderConfig, pool: app.magnet.chat.llm.ProviderKeyPool?, proxy: app.magnet.chat.llm.ProviderProxy) {
        val live = current().firstOrNull { it.id == config.id }
        check(live != null && live.type == config.type && live.baseUrl == config.baseUrl) { "Provider connection changed. Reopen its controls." }
        check(!app.magnet.chat.local.LocalModelCatalog.isLocal(config.id)) { "On-device models do not use provider controls." }
        keys.putProviderControls(config.id, if (app.magnet.chat.llm.ProviderHeaders.editable(config)) pool else null, proxy)
        automaticCatalogChecks.keys.removeIf { it.id == config.id }
        context.providerStore.edit { it[headersRevision] = (it[headersRevision] ?: 0L) + 1L }
    }

    suspend fun delete(id: String) {
        automaticCatalogChecks.keys.removeIf { it.id == id }
        if (app.magnet.chat.chatgpt.ChatGptProtocol.isProvider(id)) return
        if (app.magnet.chat.local.LocalModelCatalog.isLocal(id)) {
            localModels.remove(id.removePrefix(app.magnet.chat.local.LocalModelCatalog.PROVIDER_PREFIX))
            return
        }
        if (id == AetherProvider.ID) return
        keys.removeKey(id)
        keys.putProviderHeaders(id, emptyList())
        context.providerStore.edit {
            it.remove(catalogKey(id))
            it.remove(customModelsKey(id))
        }
        ModelVisibility.get(context).remove(id)
        save(current().filterNot { it.id == id })
    }

    fun apiKeys(providerId: String): ProviderKeyPool = keys.providerKeyPool(providerId)

    fun apiKey(providerId: String): String? = when {
        app.magnet.chat.chatgpt.ChatGptProtocol.isProvider(providerId) ->
            if (chatGpt.state.value.accounts.any { it.providerId == providerId && it.connected }) "managed-oauth" else null
        app.magnet.chat.local.LocalModelCatalog.isLocal(providerId) -> "local"
        providerId == AetherProvider.ID -> AetherProvider.KEYLESS
        providerId == KaminetProvider.ID -> keys.getKey(providerId)?.takeIf { it.isNotBlank() } ?: KaminetProvider.API_KEY
        else -> keys.getKey(providerId)
    }

    /**
     * Zen ended anonymous access to its free models (keyless calls get a 403
     * FreeTierError), so the built-in provider rides on the key saved for any
     * OpenCode-branded provider. Falls back to the keyless sentinel.
     */
    suspend fun aetherApiKey(): String = aetherApiKey(current())

    fun aetherApiKey(candidates: List<ProviderConfig>): String =
        keys.getKey(AetherProvider.ID)?.takeIf { it.isNotBlank() }
            ?: candidates.firstOrNull { it.id != AetherProvider.ID && AetherProvider.isOpenCode(it) }
                ?.let { keys.getKey(it.id) }?.takeIf { it.isNotBlank() }
            ?: AetherProvider.KEYLESS

    /**
     * Learned wire protocol per Aether model. The first chat request for a
     * model probes chat/completions vs /messages; the winner is stored here
     * so every later request routes directly. Keyed by bare model id so the
     * pin survives catalog refetches.
     */
    val aetherWires: Flow<Map<String, String>> = context.providerStore.data.map { prefs ->
        prefs.asMap().asSequence()
            .filter { it.key.name.startsWith(WIRE_PREFIX) }
            .mapNotNull { (key, value) ->
                val model = key.name.removePrefix(WIRE_PREFIX)
                (value as? String)?.takeIf { it.isNotEmpty() }?.let { model to it }
            }
            .toMap()
    }

    suspend fun wire(model: String): String? = aetherWires.first()[model]

    suspend fun pinWire(model: String, wire: String) {
        context.providerStore.edit { it[stringPreferencesKey(WIRE_PREFIX + model)] = wire }
    }

    private fun catalogKey(providerId: String) = stringPreferencesKey(CATALOG_PREFIX + providerId)
    private fun customModelsKey(providerId: String) = stringPreferencesKey(CUSTOM_MODELS_PREFIX + providerId)

    private suspend fun current(): List<ProviderConfig> = providers.first()

    private suspend fun save(list: List<ProviderConfig>) {
        val raw = json.encodeToString(ListSerializer(ProviderConfig.serializer()), list.filterNot { app.magnet.chat.local.LocalModelCatalog.isLocal(it.id) || app.magnet.chat.chatgpt.ChatGptProtocol.isProvider(it.id) })
        context.providerStore.edit {
            it[listKey] = raw
            // Header-only edits leave metadata JSON identical but must refresh collected connections.
            it[headersRevision] = (it[headersRevision] ?: 0L) + 1L
        }
    }

    private companion object {
        const val CATALOG_PREFIX = "catalog_"
        const val CUSTOM_MODELS_PREFIX = "custom_models_"
        const val WIRE_PREFIX = "wire_aether_"
    }
}
