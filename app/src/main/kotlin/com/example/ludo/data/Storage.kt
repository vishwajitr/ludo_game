package com.example.ludo.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.ludo.Track
import kotlinx.coroutines.flow.*
import ludo.engine.GameRecord
import ludo.engine.HistoryCodec
import ludo.engine.Rules
import ludo.engine.SaveCodec
import ludo.engine.SavedGame

data class Settings(
    val sound: Boolean = true,
    val music: Boolean = true,
    val track: Track = Track.CLASSIC,
    val musicVolume: Float = .5f, // 0..1
    val haptics: Boolean = true,
    val animSpeed: Int = 1, // 1x or 2x
    val autoMove: Boolean = true,
    val dark: Boolean = false,
    val colorblind: Boolean = false, // shapes on tokens
    val rules: Rules = Rules(anyRollToLeave = true), // default house rules for new games
)

private val Context.store: DataStore<Preferences> by preferencesDataStore("ludo")

private val SOUND = booleanPreferencesKey("sound")
private val MUSIC = booleanPreferencesKey("music")
private val TRACK = stringPreferencesKey("track")
private val MUSIC_VOL = floatPreferencesKey("musicVolume")
private val HAPTICS = booleanPreferencesKey("haptics")
private val SPEED = intPreferencesKey("speed")
private val AUTO = booleanPreferencesKey("auto")
private val DARK = booleanPreferencesKey("dark")
private val CBLIND = booleanPreferencesKey("colorblind")
private val BLOCK = booleanPreferencesKey("blockades")
private val MUST = booleanPreferencesKey("mustCapture")
private val ONE_OUT = booleanPreferencesKey("oneOut")
private val ONE_SIX = booleanPreferencesKey("oneOrSix")
private val ANY_ROLL = booleanPreferencesKey("anyRoll")
private val SAVED = stringPreferencesKey("savedGame")
private val HISTORY = stringPreferencesKey("history")
private val SNAKES_HISTORY = stringPreferencesKey("snakesHistory") // Snakes & Ladders keeps its own leaderboard
private const val MAX_RECORDS = 200

class AppContainer(context: Context) {
    private val ds = context.applicationContext.store

    val settings: Flow<Settings> = ds.data.map { p ->
        Settings(
            p[SOUND] ?: true, p[MUSIC] ?: true, Track.entries.find { it.name == p[TRACK] } ?: Track.CLASSIC, p[MUSIC_VOL] ?: .5f, p[HAPTICS] ?: true, p[SPEED] ?: 1, p[AUTO] ?: true, p[DARK] ?: false, p[CBLIND] ?: false,
            Rules(p[BLOCK] ?: false, p[MUST] ?: false, p[ONE_OUT] ?: false, p[ONE_SIX] ?: false, p[ANY_ROLL] ?: true),
        )
    }

    suspend fun updateSettings(f: (Settings) -> Settings) {
        val n = f(settings.first())
        ds.edit {
            it[SOUND] = n.sound; it[MUSIC] = n.music; it[TRACK] = n.track.name; it[MUSIC_VOL] = n.musicVolume; it[HAPTICS] = n.haptics; it[SPEED] = n.animSpeed
            it[AUTO] = n.autoMove; it[DARK] = n.dark; it[CBLIND] = n.colorblind
            it[BLOCK] = n.rules.blockades; it[MUST] = n.rules.mustCaptureToEnterHome
            it[ONE_OUT] = n.rules.startWithOneOut; it[ONE_SIX] = n.rules.oneOrSixToLeave; it[ANY_ROLL] = n.rules.anyRollToLeave
        }
    }

    val savedGame: Flow<SavedGame?> = ds.data.map { p -> p[SAVED]?.let(SaveCodec::decode) }
    suspend fun saveGame(g: SavedGame) { ds.edit { it[SAVED] = SaveCodec.encode(g) } }
    suspend fun clearGame() { ds.edit { it.remove(SAVED) } }

    /** Finished games, newest first (kept locally; capped so the file stays small). */
    val history: Flow<List<GameRecord>> = ds.data.map { p -> HistoryCodec.decode(p[HISTORY].orEmpty()) }
    val snakesHistory: Flow<List<GameRecord>> = ds.data.map { p -> HistoryCodec.decode(p[SNAKES_HISTORY].orEmpty()) }
    suspend fun addRecord(r: GameRecord, snakes: Boolean = false) {
        val k = if (snakes) SNAKES_HISTORY else HISTORY
        ds.edit { p -> p[k] = HistoryCodec.encode((listOf(r) + HistoryCodec.decode(p[k].orEmpty())).take(MAX_RECORDS)) }
    }
    suspend fun clearHistory(snakes: Boolean = false) { ds.edit { it.remove(if (snakes) SNAKES_HISTORY else HISTORY) } }
}
