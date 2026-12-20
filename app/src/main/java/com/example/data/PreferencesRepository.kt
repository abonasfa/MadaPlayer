package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AspectRatioMode
import com.example.model.DecoderMode
import com.example.model.PlayerSettings
import com.example.model.RecentVideoEntry
import com.example.model.SubtitleColor
import com.example.model.SubtitleStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.madaDataStore by preferencesDataStore(name = "mada_player_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_SHADOW = booleanPreferencesKey("sub_shadow")
        val SUB_BG_BOX = booleanPreferencesKey("sub_bg_box")
        val SUB_COLOR = stringPreferencesKey("sub_color")
        val SUB_FORCE_RTL = booleanPreferencesKey("sub_force_rtl")
        val SUB_DELAY_MS = longPreferencesKey("sub_delay_ms")
        val LANGUAGE = stringPreferencesKey("app_language")
        val SAVED_FOLDERS_JSON = stringPreferencesKey("saved_folders_json")
        val PICKED_VIDEOS_JSON = stringPreferencesKey("picked_videos_json")
        val RECENT_VIDEOS_JSON = stringPreferencesKey("recent_videos_json")
    }

    val playerSettings: Flow<PlayerSettings> = context.madaDataStore.data.map { prefs ->
        parseSettings(prefs)
    }

    val savedFolderUris: Flow<List<String>> = context.madaDataStore.data.map { prefs ->
        parseStringList(prefs[Keys.SAVED_FOLDERS_JSON])
    }

    val pickedVideoUris: Flow<List<String>> = context.madaDataStore.data.map { prefs ->
        parseStringList(prefs[Keys.PICKED_VIDEOS_JSON])
    }

    val recentVideos: Flow<List<RecentVideoEntry>> = context.madaDataStore.data.map { prefs ->
        parseRecentList(prefs[Keys.RECENT_VIDEOS_JSON])
    }

    private fun parseSettings(prefs: Preferences): PlayerSettings {
        val aspect = AspectRatioMode.entries.firstOrNull {
            it.name == prefs[Keys.ASPECT_RATIO]
        } ?: AspectRatioMode.FIT
        return PlayerSettings(
            decoderMode = DecoderMode.fromName(prefs[Keys.DECODER_MODE]),
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            aspectRatioMode = aspect,
            subtitleStyle = SubtitleStyle(
                fontSizeSp = (prefs[Keys.SUB_FONT_SIZE] ?: 20f).coerceIn(14f, 38f),
                hasShadow = prefs[Keys.SUB_SHADOW] ?: true,
                hasBackgroundBox = prefs[Keys.SUB_BG_BOX] ?: false,
                textColor = SubtitleColor.fromKey(prefs[Keys.SUB_COLOR]),
                forceRtl = prefs[Keys.SUB_FORCE_RTL] ?: false,
                delayMs = (prefs[Keys.SUB_DELAY_MS] ?: 0L).coerceIn(-10_000L, 10_000L)
            ),
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE])
        )
    }

    suspend fun updateDecoderMode(mode: DecoderMode) {
        context.madaDataStore.edit { it[Keys.DECODER_MODE] = mode.name }
    }

    suspend fun updatePlaybackSpeed(speed: Float) {
        context.madaDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun updateAspectRatio(mode: AspectRatioMode) {
        context.madaDataStore.edit { it[Keys.ASPECT_RATIO] = mode.name }
    }

    suspend fun updateSubtitleStyle(style: SubtitleStyle) {
        context.madaDataStore.edit { prefs ->
            prefs[Keys.SUB_FONT_SIZE] = style.fontSizeSp.coerceIn(14f, 38f)
            prefs[Keys.SUB_SHADOW] = style.hasShadow
            prefs[Keys.SUB_BG_BOX] = style.hasBackgroundBox
            prefs[Keys.SUB_COLOR] = style.textColor.key
            prefs[Keys.SUB_FORCE_RTL] = style.forceRtl
            prefs[Keys.SUB_DELAY_MS] = style.delayMs.coerceIn(-10_000L, 10_000L)
        }
    }

    suspend fun updateLanguage(language: AppLanguage) {
        context.madaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun addSavedFolder(uriString: String) {
        context.madaDataStore.edit { prefs ->
            val current = parseStringList(prefs[Keys.SAVED_FOLDERS_JSON]).toMutableList()
            if (uriString !in current) {
                current.add(uriString)
                prefs[Keys.SAVED_FOLDERS_JSON] = encodeStringList(current)
            }
        }
    }

    suspend fun removeSavedFolder(uriString: String) {
        context.madaDataStore.edit { prefs ->
            val current = parseStringList(prefs[Keys.SAVED_FOLDERS_JSON]).filterNot { it == uriString }
            prefs[Keys.SAVED_FOLDERS_JSON] = encodeStringList(current)
        }
    }

    suspend fun addPickedVideos(uriStrings: List<String>) {
        if (uriStrings.isEmpty()) return
        context.madaDataStore.edit { prefs ->
            val current = parseStringList(prefs[Keys.PICKED_VIDEOS_JSON]).toMutableList()
            for (uri in uriStrings) {
                if (uri !in current) current.add(0, uri)
            }
            prefs[Keys.PICKED_VIDEOS_JSON] = encodeStringList(current.take(200))
        }
    }

    suspend fun removePickedVideo(uriString: String) {
        context.madaDataStore.edit { prefs ->
            val current = parseStringList(prefs[Keys.PICKED_VIDEOS_JSON]).filterNot { it == uriString }
            prefs[Keys.PICKED_VIDEOS_JSON] = encodeStringList(current)
        }
    }

    suspend fun saveVideoProgress(entry: RecentVideoEntry) {
        context.madaDataStore.edit { prefs ->
            val list = parseRecentList(prefs[Keys.RECENT_VIDEOS_JSON])
                .filterNot { it.uriString == entry.uriString }
                .toMutableList()
            list.add(0, entry)
            prefs[Keys.RECENT_VIDEOS_JSON] = encodeRecentList(list.take(50))
        }
    }

    private fun parseStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(list: List<String>): String {
        val array = JSONArray()
        list.forEach { array.put(it) }
        return array.toString()
    }

    private fun parseRecentList(json: String?): List<RecentVideoEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val uri = obj.optString("uri")
                    if (uri.isBlank()) continue
                    add(
                        RecentVideoEntry(
                            uriString = uri,
                            title = obj.optString("title", "Video"),
                            folderName = obj.optString("folderName", ""),
                            folderUriString = obj.optString("folderUri", ""),
                            durationMs = obj.optLong("durationMs", 0L),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            resumePositionMs = obj.optLong("resumePositionMs", 0L),
                            lastPlayedMs = obj.optLong("lastPlayedMs", 0L),
                            subtitleUriString = obj.optString("subUri").takeIf { it.isNotBlank() },
                            subtitleName = obj.optString("subName").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeRecentList(list: List<RecentVideoEntry>): String {
        val array = JSONArray()
        for (entry in list) {
            val obj = JSONObject().apply {
                put("uri", entry.uriString)
                put("title", entry.title)
                put("folderName", entry.folderName)
                put("folderUri", entry.folderUriString)
                put("durationMs", entry.durationMs)
                put("sizeBytes", entry.sizeBytes)
                put("resumePositionMs", entry.resumePositionMs)
                put("lastPlayedMs", entry.lastPlayedMs)
                put("subUri", entry.subtitleUriString.orEmpty())
                put("subName", entry.subtitleName.orEmpty())
            }
            array.put(obj)
        }
        return array.toString()
    }
}
