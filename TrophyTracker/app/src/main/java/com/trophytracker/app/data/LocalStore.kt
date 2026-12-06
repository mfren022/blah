package com.trophytracker.app.data

import android.content.Context
import com.trophytracker.app.data.model.Snapshot
import com.trophytracker.app.data.model.TitleDefinitions
import com.trophytracker.app.data.model.TitleTrophies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

/** JSON files on internal storage: the last snapshot, per-title trophy history and trophy definitions. */
class LocalStore(private val dir: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val earningsSerializer = MapSerializer(String.serializer(), TitleTrophies.serializer())

    fun loadSnapshot(): Snapshot? = read("snapshot.json", Snapshot.serializer())
    fun saveSnapshot(snapshot: Snapshot) = write("snapshot.json", Snapshot.serializer(), snapshot)

    fun loadEarnings(): Map<String, TitleTrophies> = read("earnings.json", earningsSerializer) ?: emptyMap()
    fun saveEarnings(earnings: Map<String, TitleTrophies>) = write("earnings.json", earningsSerializer, earnings)

    fun loadDefinitions(titleId: String): TitleDefinitions? =
        read("defs/${safe(titleId)}.json", TitleDefinitions.serializer())

    fun saveDefinitions(defs: TitleDefinitions) =
        write("defs/${safe(defs.titleId)}.json", TitleDefinitions.serializer(), defs)

    fun clear() {
        dir.deleteRecursively()
    }

    private fun safe(id: String) = id.replace(Regex("[^A-Za-z0-9_\\-]"), "_")

    @Synchronized
    private fun <T> read(name: String, serializer: KSerializer<T>): T? {
        val file = File(dir, name)
        if (!file.exists()) return null
        return runCatching { json.decodeFromString(serializer, file.readText()) }.getOrNull()
    }

    @Synchronized
    private fun <T> write(name: String, serializer: KSerializer<T>, value: T) {
        val file = File(dir, name)
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(serializer, value))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }
}

enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** Small user preferences, observable from Compose. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString("theme", null) ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
    )
    val theme: StateFlow<ThemeMode> = _theme.asStateFlow()

    private val _revealHidden = MutableStateFlow(prefs.getBoolean("reveal_hidden", false))
    /** Show names and descriptions of hidden trophies without tapping to reveal. */
    val revealHidden: StateFlow<Boolean> = _revealHidden.asStateFlow()

    private val _pinnedGame = MutableStateFlow(prefs.getString("pinned_game", null))
    /** A game the user chose as "current", overriding presence and last-played detection. */
    val pinnedGame: StateFlow<String?> = _pinnedGame.asStateFlow()

    private val _backgroundSync = MutableStateFlow(prefs.getBoolean("background_sync", true))
    val backgroundSync: StateFlow<Boolean> = _backgroundSync.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        _theme.value = mode
        prefs.edit().putString("theme", mode.name).apply()
    }

    fun setRevealHidden(value: Boolean) {
        _revealHidden.value = value
        prefs.edit().putBoolean("reveal_hidden", value).apply()
    }

    fun setPinnedGame(id: String?) {
        _pinnedGame.value = id
        prefs.edit().apply { if (id == null) remove("pinned_game") else putString("pinned_game", id) }.apply()
    }

    fun setBackgroundSync(value: Boolean) {
        _backgroundSync.value = value
        prefs.edit().putBoolean("background_sync", value).apply()
    }
}
