package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GameSoundEngine
import com.example.data.GamePreferences
import com.example.engine3d.OpenWorldEventListener
import com.example.engine3d.OpenWorldState
import com.example.model.AccessoryStyle
import com.example.model.AvatarConfig
import com.example.model.AvatarPose
import com.example.model.CameraViewMode
import com.example.model.GameMode
import com.example.model.OpenWorldHudSnapshot
import com.example.model.OutfitPreset
import com.example.model.SkinTone
import com.example.model.TeleportDestination
import com.example.model.WorldTheme
import com.example.util.AvatarTextureHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GameUiState(
    val mode: GameMode = GameMode.HOME,
    val avatar: AvatarConfig = AvatarConfig(),
    val worldTheme: WorldTheme = WorldTheme.DAY,
    val cameraViewMode: CameraViewMode = CameraViewMode.CHASE,
    val previewPose: AvatarPose = AvatarPose.WAVE,
    val isMuted: Boolean = false,
    val hud: OpenWorldHudSnapshot = OpenWorldHudSnapshot(),
    val facePreview: Bitmap? = null,
    val showFaceSheet: Boolean = false,
    val showMapSheet: Boolean = false,
    val faceStatusMessage: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application), OpenWorldEventListener {
    val prefs = GamePreferences(application)
    val soundEngine = GameSoundEngine()

    private val _uiState = MutableStateFlow(
        GameUiState(
            mode = GameMode.HOME,
            avatar = prefs.loadAvatarConfig(),
            worldTheme = prefs.loadWorldTheme(),
            cameraViewMode = prefs.loadCameraViewMode(),
            isMuted = prefs.loadMuted(),
            hud = OpenWorldHudSnapshot(
                cash = prefs.loadCash(),
                stuntPoints = prefs.loadStuntPoints()
            )
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    val worldState = OpenWorldState(this)

    init {
        soundEngine.isMuted = _uiState.value.isMuted
        worldState.cash = _uiState.value.hud.cash
        worldState.stuntPoints = _uiState.value.hud.stuntPoints
        worldState.emitHud()
        refreshFacePreview()
    }

    fun startPlay(enqueueOnGl: (() -> Unit) -> Unit) {
        soundEngine.playUiTap()
        _uiState.update { it.copy(mode = GameMode.PLAYING, showFaceSheet = false, showMapSheet = false) }
        enqueueOnGl { worldState.startPlaying() }
    }

    fun pauseGame(enqueueOnGl: (() -> Unit) -> Unit) {
        if (_uiState.value.mode != GameMode.PLAYING) return
        soundEngine.playUiTap()
        clearHeldControls()
        _uiState.update { it.copy(mode = GameMode.PAUSED, showMapSheet = false) }
        enqueueOnGl { worldState.mode = GameMode.PAUSED }
    }

    fun resumeGame(enqueueOnGl: (() -> Unit) -> Unit) {
        if (_uiState.value.mode != GameMode.PAUSED) return
        soundEngine.playUiTap()
        _uiState.update { it.copy(mode = GameMode.PLAYING) }
        enqueueOnGl { worldState.mode = GameMode.PLAYING }
    }

    fun openStudio(enqueueOnGl: (() -> Unit) -> Unit) {
        soundEngine.playUiTap()
        clearHeldControls()
        _uiState.update { it.copy(mode = GameMode.STUDIO, previewPose = AvatarPose.IDLE, showFaceSheet = false, showMapSheet = false) }
        enqueueOnGl { worldState.mode = GameMode.STUDIO }
    }

    fun goHome(enqueueOnGl: (() -> Unit) -> Unit) {
        soundEngine.playUiTap()
        clearHeldControls()
        _uiState.update { it.copy(mode = GameMode.HOME, previewPose = AvatarPose.WAVE, showFaceSheet = false, showMapSheet = false) }
        enqueueOnGl {
            worldState.mode = GameMode.HOME
            worldState.activeVehicle = null
            worldState.homeSpinYawDeg = 0f
        }
    }

    fun setWorldTheme(theme: WorldTheme) {
        soundEngine.playUiTap()
        prefs.saveWorldTheme(theme)
        _uiState.update { it.copy(worldTheme = theme) }
    }

    fun cycleWorldTheme() {
        val entries = WorldTheme.entries
        val next = entries[(entries.indexOf(_uiState.value.worldTheme) + 1) % entries.size]
        setWorldTheme(next)
    }

    fun toggleCameraMode() {
        soundEngine.playUiTap()
        val entries = CameraViewMode.entries
        val next = entries[(entries.indexOf(_uiState.value.cameraViewMode) + 1) % entries.size]
        prefs.saveCameraViewMode(next)
        _uiState.update { it.copy(cameraViewMode = next) }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        soundEngine.isMuted = next
        prefs.saveMuted(next)
        _uiState.update { it.copy(isMuted = next) }
        if (!next) soundEngine.playUiTap()
    }

    fun setPreviewPose(pose: AvatarPose) {
        soundEngine.playUiTap()
        _uiState.update { it.copy(previewPose = pose) }
    }

    fun setOutfit(outfit: OutfitPreset) {
        soundEngine.playUiTap()
        updateAvatar { it.copy(outfit = outfit) }
    }

    fun setAccessory(accessory: AccessoryStyle) {
        soundEngine.playUiTap()
        updateAvatar { it.copy(accessory = accessory) }
    }

    fun setSkinTone(skinTone: SkinTone) {
        soundEngine.playUiTap()
        updateAvatar { it.copy(skinTone = skinTone, faceVersion = it.faceVersion + 1) }
        refreshFacePreview()
    }

    fun setPlayerName(name: String) {
        updateAvatar { it.copy(playerName = name.take(18)) }
    }

    fun openFaceSheet() {
        soundEngine.playUiTap()
        _uiState.update { it.copy(showFaceSheet = true, showMapSheet = false, faceStatusMessage = null) }
    }

    fun closeFaceSheet() {
        soundEngine.playUiTap()
        _uiState.update { it.copy(showFaceSheet = false, faceStatusMessage = null) }
    }

    fun openMapSheet() {
        soundEngine.playUiTap()
        _uiState.update { it.copy(showMapSheet = true, showFaceSheet = false) }
    }

    fun closeMapSheet() {
        soundEngine.playUiTap()
        _uiState.update { it.copy(showMapSheet = false) }
    }

    fun teleportTo(dest: TeleportDestination, enqueueOnGl: (() -> Unit) -> Unit) {
        _uiState.update { it.copy(showMapSheet = false) }
        enqueueOnGl { worldState.teleportTo(dest) }
    }

    fun teleportToCoords(worldX: Double, worldZ: Double, enqueueOnGl: (() -> Unit) -> Unit) {
        _uiState.update { it.copy(showMapSheet = false) }
        enqueueOnGl { worldState.teleportToCoords(worldX, worldZ) }
    }

    fun setFaceStatusMessage(message: String?) {
        _uiState.update { it.copy(faceStatusMessage = message) }
    }

    fun applyFaceFromUri(uri: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                AvatarTextureHelper.saveCustomFaceFromUri(getApplication(), uri, prefs.customFaceFile)
            }
            if (saved != null) {
                soundEngine.playCash()
                updateAvatar { it.copy(hasCustomFace = true, faceVersion = it.faceVersion + 1) }
                refreshFacePreview()
                _uiState.update { it.copy(showFaceSheet = false, faceStatusMessage = null) }
            } else {
                _uiState.update { it.copy(faceStatusMessage = "Could not load photo. Try another one!") }
            }
        }
    }

    fun applyFaceFromBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                AvatarTextureHelper.saveCustomFaceFromBitmap(bitmap, prefs.customFaceFile)
            }
            if (saved != null) {
                soundEngine.playCash()
                updateAvatar { it.copy(hasCustomFace = true, faceVersion = it.faceVersion + 1) }
                refreshFacePreview()
                _uiState.update { it.copy(showFaceSheet = false, faceStatusMessage = null) }
            } else {
                _uiState.update { it.copy(faceStatusMessage = "Could not save selfie. Please try again.") }
            }
        }
    }

    fun resetFaceToDefault() {
        soundEngine.playUiTap()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (prefs.customFaceFile.exists()) prefs.customFaceFile.delete()
            }
            updateAvatar { it.copy(hasCustomFace = false, faceVersion = it.faceVersion + 1) }
            refreshFacePreview()
            _uiState.update { it.copy(faceStatusMessage = null) }
        }
    }

    private fun clearHeldControls() {
        worldState.joyX = 0f
        worldState.joyY = 0f
        worldState.moveForwardPressed = false
        worldState.moveBackPressed = false
        worldState.moveLeftPressed = false
        worldState.moveRightPressed = false
        worldState.isSprinting = false
        worldState.gasPressed = false
        worldState.brakePressed = false
        worldState.steerLeftPressed = false
        worldState.steerRightPressed = false
        worldState.driveSteer = 0f
        worldState.driftPressed = false
        worldState.nitroPressed = false
    }

    private fun updateAvatar(transform: (AvatarConfig) -> AvatarConfig) {
        val next = transform(_uiState.value.avatar)
        prefs.saveAvatarConfig(next)
        _uiState.update { it.copy(avatar = next) }
    }

    private fun refreshFacePreview() {
        val skin = _uiState.value.avatar.skinTone
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                AvatarTextureHelper.loadFaceTextureBitmap(getApplication(), prefs.customFaceFile, skin)
            }
            _uiState.update { it.copy(facePreview = bmp) }
        }
    }

    // OpenWorldEventListener callbacks
    override fun onJump() = soundEngine.playJump()
    override fun onCarDoor() = soundEngine.playCarDoor()
    override fun onHorn() = soundEngine.playHorn()
    override fun onNitro() = soundEngine.playNitro()
    override fun onBump() = soundEngine.playBump()
    override fun onTeleport() = soundEngine.playTeleport()

    override fun onCash(amount: Int) {
        soundEngine.playCash()
        prefs.saveCash(worldState.cash)
    }

    override fun onStunt(bonusCash: Int) {
        soundEngine.playStunt()
        prefs.saveCash(worldState.cash)
        prefs.saveStuntPoints(worldState.stuntPoints)
    }

    override fun onHudTick(snapshot: OpenWorldHudSnapshot) {
        _uiState.update { it.copy(hud = snapshot) }
    }

    override fun onCleared() {
        super.onCleared()
        soundEngine.release()
    }
}
