package com.example.data

import android.content.Context
import com.example.model.AccessoryStyle
import com.example.model.AvatarConfig
import com.example.model.CameraViewMode
import com.example.model.OutfitPreset
import com.example.model.SkinTone
import com.example.model.WorldTheme
import java.io.File

class GamePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("rajnish_open_world_prefs", Context.MODE_PRIVATE)
    val customFaceFile = File(context.filesDir, "avatar_face.png")

    fun loadCash(): Int = prefs.getInt(KEY_CASH, 2500)
    fun saveCash(cash: Int) {
        prefs.edit().putInt(KEY_CASH, cash).apply()
    }

    fun loadStuntPoints(): Int = prefs.getInt(KEY_STUNTS, 0)
    fun saveStuntPoints(pts: Int) {
        prefs.edit().putInt(KEY_STUNTS, pts).apply()
    }

    fun loadMuted(): Boolean = prefs.getBoolean(KEY_MUTED, false)
    fun saveMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_MUTED, muted).apply()
    }

    fun loadWorldTheme(): WorldTheme {
        val name = prefs.getString(KEY_WORLD_THEME, WorldTheme.DAY.name)
        return runCatching { WorldTheme.valueOf(name ?: "") }.getOrDefault(WorldTheme.DAY)
    }

    fun saveWorldTheme(theme: WorldTheme) {
        prefs.edit().putString(KEY_WORLD_THEME, theme.name).apply()
    }

    fun loadCameraViewMode(): CameraViewMode {
        val name = prefs.getString(KEY_CAMERA_MODE, CameraViewMode.CHASE.name)
        return runCatching { CameraViewMode.valueOf(name ?: "") }.getOrDefault(CameraViewMode.CHASE)
    }

    fun saveCameraViewMode(mode: CameraViewMode) {
        prefs.edit().putString(KEY_CAMERA_MODE, mode.name).apply()
    }

    fun loadAvatarConfig(): AvatarConfig {
        val name = prefs.getString(KEY_PLAYER_NAME, "RAJNISH JOSHI")?.takeIf { it.isNotBlank() } ?: "RAJNISH JOSHI"
        val outfit = runCatching {
            OutfitPreset.valueOf(prefs.getString(KEY_OUTFIT, OutfitPreset.RAJNISH_BLUE.name) ?: "")
        }.getOrDefault(OutfitPreset.RAJNISH_BLUE)
        val accessory = runCatching {
            AccessoryStyle.valueOf(prefs.getString(KEY_ACCESSORY, AccessoryStyle.HERO_HAIR.name) ?: "")
        }.getOrDefault(AccessoryStyle.HERO_HAIR)
        val skin = runCatching {
            SkinTone.valueOf(prefs.getString(KEY_SKIN_TONE, SkinTone.WARM.name) ?: "")
        }.getOrDefault(SkinTone.WARM)
        val hasCustom = customFaceFile.exists() && customFaceFile.length() > 0L
        return AvatarConfig(
            playerName = name,
            outfit = outfit,
            accessory = accessory,
            skinTone = skin,
            hasCustomFace = hasCustom,
            faceVersion = 1
        )
    }

    fun saveAvatarConfig(config: AvatarConfig) {
        prefs.edit()
            .putString(KEY_PLAYER_NAME, config.playerName.ifBlank { "RAJNISH JOSHI" })
            .putString(KEY_OUTFIT, config.outfit.name)
            .putString(KEY_ACCESSORY, config.accessory.name)
            .putString(KEY_SKIN_TONE, config.skinTone.name)
            .apply()
    }

    private companion object {
        const val KEY_CASH = "cash"
        const val KEY_STUNTS = "stunts"
        const val KEY_MUTED = "muted"
        const val KEY_WORLD_THEME = "world_theme"
        const val KEY_CAMERA_MODE = "camera_mode"
        const val KEY_PLAYER_NAME = "player_name"
        const val KEY_OUTFIT = "outfit"
        const val KEY_ACCESSORY = "accessory"
        const val KEY_SKIN_TONE = "skin_tone"
    }
}
