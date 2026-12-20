package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.engine3d.GameGLRenderer
import com.example.engine3d.GameGLSurfaceView
import com.example.model.GameMode
import com.example.ui.GameViewModel
import com.example.ui.components.AvatarStudioOverlay
import com.example.ui.components.FacePhotoSheet
import com.example.ui.components.HomeOverlay
import com.example.ui.components.PauseOverlay
import com.example.ui.components.PlayingHudOverlay
import com.example.ui.components.QuickMapSheet
import com.example.ui.theme.HeroRunTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            HeroRunTheme {
                RajnishWorldApp()
            }
        }
    }
}

@Composable
private fun RajnishWorldApp(vm: GameViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by vm.uiState.collectAsStateWithLifecycle()

    val glView = remember {
        val renderer = GameGLRenderer(
            context = context.applicationContext,
            customFaceFile = vm.prefs.customFaceFile,
            worldState = vm.worldState
        )
        GameGLSurfaceView(context, renderer)
    }

    LaunchedEffect(state.avatar, state.worldTheme, state.cameraViewMode, state.previewPose) {
        glView.renderer.avatarConfig = state.avatar
        glView.renderer.worldTheme = state.worldTheme
        glView.renderer.cameraViewMode = state.cameraViewMode
        glView.renderer.previewPose = state.previewPose
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.applyFaceFromUri(uri)
    }

    val selfieLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) vm.applyFaceFromBitmap(bitmap)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            selfieLauncher.launch(null)
        } else {
            vm.setFaceStatusMessage(context.getString(R.string.camera_permission_denied))
        }
    }

    BackHandler(enabled = state.showFaceSheet || state.showMapSheet || state.mode != GameMode.HOME) {
        when {
            state.showFaceSheet -> vm.closeFaceSheet()
            state.showMapSheet -> vm.closeMapSheet()
            state.mode == GameMode.PLAYING -> vm.pauseGame { glView.queueEvent(it) }
            state.mode == GameMode.PAUSED -> vm.goHome { glView.queueEvent(it) }
            state.mode == GameMode.STUDIO -> vm.goHome { glView.queueEvent(it) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        when (state.mode) {
            GameMode.HOME -> HomeOverlay(
                state = state,
                onPlay = { vm.startPlay { glView.queueEvent(it) } },
                onOpenFaceSheet = { vm.openFaceSheet() },
                onOpenStudio = { vm.openStudio { glView.queueEvent(it) } },
                onSelectWorld = { vm.setWorldTheme(it) },
                onToggleMute = { vm.toggleMute() }
            )

            GameMode.STUDIO -> AvatarStudioOverlay(
                state = state,
                onBack = { vm.goHome { glView.queueEvent(it) } },
                onOpenFaceSheet = { vm.openFaceSheet() },
                onSelectPose = { vm.setPreviewPose(it) },
                onSelectOutfit = { vm.setOutfit(it) },
                onSelectAccessory = { vm.setAccessory(it) },
                onSelectSkinTone = { vm.setSkinTone(it) },
                onNameChanged = { vm.setPlayerName(it) }
            )

            GameMode.PLAYING -> PlayingHudOverlay(
                state = state,
                onJoystickChange = { x, y ->
                    vm.worldState.joyX = x
                    vm.worldState.joyY = y
                },
                onSprintChange = { vm.worldState.isSprinting = it },
                onJump = { glView.queueEvent { vm.worldState.triggerJump() } },
                onActionPunch = { glView.queueEvent { vm.worldState.triggerActionPunch() } },
                onDriveSteerChange = { vm.worldState.driveSteer = it },
                onSteerLeftChange = { vm.worldState.steerLeftPressed = it },
                onSteerRightChange = { vm.worldState.steerRightPressed = it },
                onGasChange = { vm.worldState.gasPressed = it },
                onBrakeChange = { vm.worldState.brakePressed = it },
                onDriftChange = { vm.worldState.driftPressed = it },
                onNitroChange = { vm.worldState.nitroPressed = it },
                onEnterExitCar = { glView.queueEvent { vm.worldState.toggleEnterExitVehicle() } },
                onSpawnCar = { glView.queueEvent { vm.worldState.spawnCarNearby() } },
                onHorn = { glView.queueEvent { vm.worldState.triggerHorn() } },
                onOpenMap = { vm.openMapSheet() },
                onCycleTimeOfDay = { vm.cycleWorldTheme() },
                onToggleCamera = { vm.toggleCameraMode() },
                onToggleMute = { vm.toggleMute() },
                onPause = { vm.pauseGame { glView.queueEvent(it) } }
            )

            GameMode.PAUSED -> PauseOverlay(
                isMuted = state.isMuted,
                onResume = { vm.resumeGame { glView.queueEvent(it) } },
                onToggleMute = { vm.toggleMute() },
                onHome = { vm.goHome { glView.queueEvent(it) } }
            )
        }

        if (state.showMapSheet) {
            QuickMapSheet(
                hud = state.hud,
                onTeleport = { dest -> vm.teleportTo(dest) { glView.queueEvent(it) } },
                onTeleportCoords = { x, z -> vm.teleportToCoords(x, z) { glView.queueEvent(it) } },
                onDismiss = { vm.closeMapSheet() }
            )
        }

        if (state.showFaceSheet) {
            FacePhotoSheet(
                facePreview = state.facePreview,
                hasCustomFace = state.avatar.hasCustomFace,
                statusMessage = state.faceStatusMessage,
                onTakeSelfie = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        selfieLauncher.launch(null)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                },
                onPickGallery = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onResetDefault = { vm.resetFaceToDefault() },
                onDismiss = { vm.closeFaceSheet() }
            )
        }
    }
}
