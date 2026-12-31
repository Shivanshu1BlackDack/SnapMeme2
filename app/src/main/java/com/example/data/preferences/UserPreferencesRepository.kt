package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BubbleSize
import com.example.data.model.HumorTone
import com.example.data.model.InsertMode
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.snapMemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "snapmeme_prefs"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ENGLISH_ENABLED = booleanPreferencesKey("english_enabled")
        val HINDI_DESI_ENABLED = booleanPreferencesKey("hindi_desi_enabled")
        val DEFAULT_INSERT_MODE = stringPreferencesKey("default_insert_mode")
        val HUMOR_TONE = stringPreferencesKey("humor_tone")
        val BUBBLE_SIZE = stringPreferencesKey("bubble_size")
        val AUTO_HIDE_ON_SNAP = booleanPreferencesKey("auto_hide_on_snap")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val HAPTICS = booleanPreferencesKey("haptics")
    }

    val preferencesFlow: Flow<UserPreferences> = context.snapMemeDataStore.data.map { prefs ->
        UserPreferences(
            englishEnabled = prefs[Keys.ENGLISH_ENABLED] ?: true,
            hindiDesiEnabled = prefs[Keys.HINDI_DESI_ENABLED] ?: true,
            defaultInsertMode = InsertMode.fromCode(
                prefs[Keys.DEFAULT_INSERT_MODE] ?: InsertMode.COPY.code
            ),
            humorTone = HumorTone.fromCode(
                prefs[Keys.HUMOR_TONE] ?: HumorTone.BALANCED.code
            ),
            bubbleSize = BubbleSize.fromCode(
                prefs[Keys.BUBBLE_SIZE] ?: BubbleSize.NORMAL.code
            ),
            autoHideOnSnap = prefs[Keys.AUTO_HIDE_ON_SNAP] ?: true,
            themeMode = prefs[Keys.THEME_MODE]?.let { ThemeMode.fromCode(it) }
                ?: if (prefs[Keys.DARK_MODE] == true) ThemeMode.DARK else ThemeMode.SYSTEM,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true
        )
    }

    suspend fun setEnglishEnabled(enabled: Boolean) {
        context.snapMemeDataStore.edit { prefs ->
            val hindi = prefs[Keys.HINDI_DESI_ENABLED] ?: true
            // Always keep at least one pack active.
            if (!enabled && !hindi) {
                prefs[Keys.HINDI_DESI_ENABLED] = true
            }
            prefs[Keys.ENGLISH_ENABLED] = enabled
        }
    }

    suspend fun setHindiDesiEnabled(enabled: Boolean) {
        context.snapMemeDataStore.edit { prefs ->
            val english = prefs[Keys.ENGLISH_ENABLED] ?: true
            if (!enabled && !english) {
                prefs[Keys.ENGLISH_ENABLED] = true
            }
            prefs[Keys.HINDI_DESI_ENABLED] = enabled
        }
    }

    suspend fun setDefaultInsertMode(mode: InsertMode) {
        context.snapMemeDataStore.edit { it[Keys.DEFAULT_INSERT_MODE] = mode.code }
    }

    suspend fun setHumorTone(tone: HumorTone) {
        context.snapMemeDataStore.edit { it[Keys.HUMOR_TONE] = tone.code }
    }

    suspend fun setBubbleSize(size: BubbleSize) {
        context.snapMemeDataStore.edit { it[Keys.BUBBLE_SIZE] = size.code }
    }

    suspend fun setAutoHideOnSnap(enabled: Boolean) {
        context.snapMemeDataStore.edit { it[Keys.AUTO_HIDE_ON_SNAP] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.snapMemeDataStore.edit {
            it[Keys.THEME_MODE] = mode.code
            it[Keys.DARK_MODE] = (mode == ThemeMode.DARK)
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.snapMemeDataStore.edit { it[Keys.HAPTICS] = enabled }
    }
}
