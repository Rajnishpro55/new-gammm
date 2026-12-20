package com.example.engine3d

import com.example.model.GameMode
import com.example.model.MinimapCarDot
import com.example.model.OpenWorldHudSnapshot
import com.example.model.TeleportDestination
import com.example.model.VehicleKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class VehicleEntity(
    val id: Int,
    var kind: VehicleKind,
    var x: Double,
    var y: Float,
    var z: Double,
    var vy: Float = 0f,
    var yawDeg: Float = 0f,
    var pitchDeg: Float = 0f,
    var speed: Float = 0f,
    var lateralVel: Float = 0f,
    var steerAngleDeg: Float = 0f,
    var wheelSpinDeg: Float = 0f,
    var isTraffic: Boolean = false,
    var trafficAxisZ: Boolean = true,
    var trafficDir: Float = 1f,
    var airTime: Float = 0f,
    var bodyRgbOverride: FloatArray? = null
)

data class WorldParticle(
    var x: Double,
    var y: Float,
    var z: Double,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var rgb: FloatArray
)

data class CityBuildingInfo(
    val centerX: Double,
    val centerZ: Double,
    val width: Float,
    val depth: Float,
    val height: Float,
    val signIndex: Int,
    val isAltColor: Boolean
)

data class StuntRampInfo(
    val x: Double,
    val z: Double,
    val yawDeg: Float,
    val length: Float = 11f,
    val width: Float = 5.4f,
    val height: Float = 2.8f
)

interface OpenWorldEventListener {
    fun onJump()
    fun onCarDoor()
    fun onHorn()
    fun onNitro()
    fun onCash(amount: Int)
    fun onStunt(bonusCash: Int)
    fun onBump()
    fun onTeleport()
    fun onHudTick(snapshot: OpenWorldHudSnapshot)
}

class OpenWorldState(
    private val listener: OpenWorldEventListener
) {
    companion object {
        const val WORLD_HALF_EXTENT = 500_000.0 // 1000 km x 1000 km (-500km to +500km)!
        const val BLOCK_SIZE = 56.0
        const val ROAD_WIDTH = 15.0
        const val CITY_CORE_RADIUS = 1600.0
        const val SATELLITE_PERIOD = 12_000.0 // Repeat Rajnish Joshi satellite cities every 12 km!
        const val GRAVITY = -28f
    }

    var mode: GameMode = GameMode.HOME

    // Camera orbit angle controlled by user dragging on screen
    @Volatile var cameraYawOffsetDeg: Float = 0f
    @Volatile var homeSpinYawDeg: Float = 0f

    // Player on-foot state (Double precision for crisp rendering even at 500 km!)
    var playerX: Double = 0.0
    var playerY: Float = 0f
    var playerZ: Double = 8.0
    var playerVy: Float = 0f
    var playerYawDeg: Float = 180f // Facing camera on initial Boulevard spawn
    var playerSpeedFactor: Float = 0f
    private var currentOnFootSpeed: Float = 0f
    private var moveVelX: Double = 0.0
    private var moveVelZ: Double = 0.0
    var playerIsJumping: Boolean = false

    // Driving state
    var activeVehicle: VehicleEntity? = null
    val vehicles = ArrayList<VehicleEntity>(16)
    val particles = ArrayList<WorldParticle>(60)
    private var nextVehicleId = 1

    // Progression
    var cash: Int = 2500
    var stuntPoints: Int = 0
    var distanceTraveledMeters: Double = 0.0
    var nitroCharge: Float = 1f
    var bannerMessage: String? = null
    var bannerTimer: Float = 0f

    // Glowing objective checkpoint beacon
    var checkpointX: Double = 0.0
    var checkpointZ: Double = -95.0

    // Live input controls (updated from UI threads safely via @Volatile)
    @Volatile var joyX: Float = 0f
    @Volatile var joyY: Float = 0f
    @Volatile var moveForwardPressed: Boolean = false
    @Volatile var moveBackPressed: Boolean = false
    @Volatile var moveLeftPressed: Boolean = false
    @Volatile var moveRightPressed: Boolean = false
    @Volatile var isSprinting: Boolean = false
    @Volatile var gasPressed: Boolean = false
    @Volatile var brakePressed: Boolean = false
    @Volatile var steerLeftPressed: Boolean = false
    @Volatile var steerRightPressed: Boolean = false
    @Volatile var driveSteer: Float = 0f // Dedicated car steering (-1 left .. +1 right)
    @Volatile var driftPressed: Boolean = false
    @Volatile var nitroPressed: Boolean = false
    var actionPulseTimer: Float = 0f

    private var hudSyncAccum: Float = 0f
    private var smokeAccum: Float = 0f
    private var nitroSoundCooldown: Float = 0f
    private var bumpCooldown: Float = 0f
    private var spawnCycleIndex: Int = 0

    private val dustRgb = floatArrayOf(0.84f, 0.78f, 0.68f)
    private val smokeRgb = floatArrayOf(0.92f, 0.94f, 0.98f)
    private val nitroRgb = floatArrayOf(0.08f, 0.92f, 1.00f)
    private val goldRgb = floatArrayOf(1.00f, 0.86f, 0.22f)

    private val trafficColors = arrayOf(
        floatArrayOf(0.92f, 0.26f, 0.26f),
        floatArrayOf(0.95f, 0.96f, 0.98f),
        floatArrayOf(0.96f, 0.74f, 0.16f),
        floatArrayOf(0.18f, 0.44f, 0.92f),
        floatArrayOf(0.18f, 0.72f, 0.56f)
    )

    init {
        resetWorldNear(0.0, 0.0, notify = false)
    }

    fun startPlaying() {
        mode = GameMode.PLAYING
        cameraYawOffsetDeg = 0f
        emitHud()
    }

    fun resetWorldNear(centerX: Double, centerZ: Double, notify: Boolean = true) {
        activeVehicle = null
        playerX = centerX
        playerZ = centerZ + 8.0
        playerY = getTerrainHeight(playerX, playerZ).toFloat()
        playerVy = 0f
        playerYawDeg = 180f
        cameraYawOffsetDeg = 0f

        vehicles.clear()
        particles.clear()

        // Park all 3 awesome hero cars right near Rajnish at spawn so he can jump in immediately!
        vehicles.add(
            VehicleEntity(
                id = nextVehicleId++,
                kind = VehicleKind.SUPERCAR,
                x = centerX - 6.0,
                y = getTerrainHeight(centerX - 6.0, centerZ - 4.0).toFloat(),
                z = centerZ - 4.0,
                yawDeg = 180f
            )
        )
        vehicles.add(
            VehicleEntity(
                id = nextVehicleId++,
                kind = VehicleKind.OFFROAD_4X4,
                x = centerX + 6.5,
                y = getTerrainHeight(centerX + 6.5, centerZ - 6.0).toFloat(),
                z = centerZ - 6.0,
                yawDeg = 165f
            )
        )
        vehicles.add(
            VehicleEntity(
                id = nextVehicleId++,
                kind = VehicleKind.DRIFT_GT,
                x = centerX - 5.5,
                y = getTerrainHeight(centerX - 5.5, centerZ - 26.0).toFloat(),
                z = centerZ - 26.0,
                yawDeg = 180f
            )
        )

        // Add cruising NPC traffic cars on nearby city avenues
        for (i in 0 until 6) {
            val axisZ = i % 2 == 0
            val dir = if (i % 3 == 0) 1f else -1f
            val tx = if (axisZ) (if (dir > 0) 3.4 else -3.4) else (i - 3) * 28.0
            val tz = if (axisZ) (centerZ - 45.0 - i * 32.0) else (floor(centerZ / BLOCK_SIZE) * BLOCK_SIZE + (if (dir > 0) 3.4 else -3.4))
            vehicles.add(
                VehicleEntity(
                    id = nextVehicleId++,
                    kind = if (i % 3 == 0) VehicleKind.OFFROAD_4X4 else VehicleKind.DRIFT_GT,
                    x = centerX + tx,
                    y = getTerrainHeight(centerX + tx, tz).toFloat(),
                    z = tz,
                    yawDeg = if (axisZ) (if (dir > 0) 0f else 180f) else (if (dir > 0) 90f else -90f),
                    speed = 11f + (i % 3) * 3f,
                    isTraffic = true,
                    trafficAxisZ = axisZ,
                    trafficDir = dir,
                    bodyRgbOverride = trafficColors[i % trafficColors.size]
                )
            )
        }

        pickNextCheckpoint(centerX, centerZ)
        if (notify) {
            emitHud()
        }
    }

    fun teleportTo(dest: TeleportDestination) {
        teleportToCoords(dest.x, dest.z, dest.title)
    }

    fun teleportToCoords(targetX: Double, targetZ: Double, label: String? = null) {
        val clampedX = targetX.coerceIn(-WORLD_HALF_EXTENT + 100, WORLD_HALF_EXTENT - 100)
        val clampedZ = targetZ.coerceIn(-WORLD_HALF_EXTENT + 100, WORLD_HALF_EXTENT - 100)
        // Find safe road/open coordinate nearby if user tapped inside a building or rock
        var safeX = clampedX
        var safeZ = clampedZ
        if (isSolidObstacleAt(safeX, safeZ, radius = 3.2)) {
            safeX = floor(clampedX / BLOCK_SIZE) * BLOCK_SIZE
            safeZ = floor(clampedZ / BLOCK_SIZE) * BLOCK_SIZE
        }
        val wasInCar = activeVehicle
        if (wasInCar != null) {
            wasInCar.x = safeX
            wasInCar.z = safeZ
            wasInCar.y = getTerrainHeight(safeX, safeZ).toFloat()
            wasInCar.speed = 0f
            wasInCar.vy = 0f
            wasInCar.yawDeg = 180f
            playerX = safeX
            playerZ = safeZ
            playerY = wasInCar.y
        } else {
            resetWorldNear(safeX, safeZ, notify = false)
        }
        pickNextCheckpoint(safeX, safeZ)
        showBanner(label ?: getZoneName(safeX, safeZ))
        listener.onTeleport()
        emitHud()
    }

    fun spawnCarNearby() {
        val kinds = VehicleKind.entries
        val kind = kinds[spawnCycleIndex % kinds.size]
        spawnCycleIndex++
        val baseX = activeVehicle?.x ?: playerX
        val baseZ = activeVehicle?.z ?: playerZ
        val yawRad = Math.toRadians((activeVehicle?.yawDeg ?: playerYawDeg).toDouble())
        val sx = baseX + sin(yawRad) * 6.0
        val sz = baseZ + cos(yawRad) * 6.0
        val car = VehicleEntity(
            id = nextVehicleId++,
            kind = kind,
            x = sx,
            y = getTerrainHeight(sx, sz).toFloat() + 0.6f,
            z = sz,
            yawDeg = activeVehicle?.yawDeg ?: playerYawDeg
        )
        // Put spawned car cleanly into the world and trim oldest non-active traffic if needed
        if (vehicles.size >= 14) {
            val idx = vehicles.indexOfFirst { it.id != activeVehicle?.id && it.isTraffic }
            if (idx >= 0) vehicles.removeAt(idx)
        }
        vehicles.add(car)
        activeVehicle = car
        showBanner("${kind.displayName} READY!")
        listener.onCarDoor()
        spawnBurst(sx, car.y + 1.0f, sz, nitroRgb, count = 10, spread = 4.5f)
        emitHud()
    }

    private fun clearInputs() {
        joyX = 0f
        joyY = 0f
        moveForwardPressed = false
        moveBackPressed = false
        moveLeftPressed = false
        moveRightPressed = false
        isSprinting = false
        gasPressed = false
        brakePressed = false
        steerLeftPressed = false
        steerRightPressed = false
        driveSteer = 0f
        driftPressed = false
        nitroPressed = false
    }

    fun toggleEnterExitVehicle() {
        val current = activeVehicle
        if (current != null) {
            // Try safe exit sides: left, right, rear, front so exiting never clips into a wall!
            val candidateOffsets = floatArrayOf(90f, -90f, 180f, 0f)
            var exitX = current.x
            var exitZ = current.z
            for (offsetDeg in candidateOffsets) {
                val exitRad = Math.toRadians((current.yawDeg + offsetDeg).toDouble())
                val tx = current.x + sin(exitRad) * 3.0
                val tz = current.z + cos(exitRad) * 3.0
                if (!isSolidObstacleAt(tx, tz, radius = 0.85)) {
                    exitX = tx
                    exitZ = tz
                    break
                }
            }
            playerX = exitX
            playerZ = exitZ
            playerY = getTerrainHeight(playerX, playerZ).toFloat()
            playerYawDeg = current.yawDeg
            current.speed *= 0.18f
            current.lateralVel = 0f
            activeVehicle = null
            clearInputs()
            showBanner("ON FOOT")
            listener.onCarDoor()
            emitHud()
            return
        }

        val nearest = findNearestVehicle(maxDist = 8.5)
        if (nearest != null) {
            nearest.isTraffic = false
            nearest.lateralVel = 0f
            activeVehicle = nearest
            clearInputs()
            showBanner(nearest.kind.displayName)
            listener.onCarDoor()
            emitHud()
        } else {
            clearInputs()
            spawnCarNearby()
        }
    }

    fun triggerJump() {
        if (activeVehicle != null) return
        if (!playerIsJumping) {
            playerIsJumping = true
            playerVy = 12.2f
            spawnBurst(playerX, playerY + 0.1f, playerZ, dustRgb, count = 6, spread = 2.4f)
            listener.onJump()
        }
    }

    fun triggerActionPunch() {
        if (activeVehicle != null) return
        actionPulseTimer = 0.36f
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val fx = playerX + sin(yawRad) * 1.4
        val fz = playerZ + cos(yawRad) * 1.4
        spawnBurst(fx, playerY + 1.2f, fz, goldRgb, count = 10, spread = 4.2f)
        listener.onBump()
        showBanner("BOOM!")
    }

    fun triggerHorn() {
        listener.onHorn()
        showBanner("BEEP! BEEP!")
    }

    fun getCurrentRefX(): Double = activeVehicle?.x ?: playerX
    fun getCurrentRefZ(): Double = activeVehicle?.z ?: playerZ
    fun getCurrentRefY(): Float = activeVehicle?.y ?: playerY
    fun getCurrentHeadingDeg(): Float = activeVehicle?.yawDeg ?: playerYawDeg

    fun update(dt: Float) {
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerMessage = null
        }
        if (nitroSoundCooldown > 0f) nitroSoundCooldown -= dt
        if (bumpCooldown > 0f) bumpCooldown -= dt

        updateParticles(dt)

        if (mode != GameMode.PLAYING) {
            return
        }

        val car = activeVehicle
        if (car != null) {
            updateDriving(car, dt)
        } else {
            updateOnFoot(dt)
        }

        updateTraffic(dt)
        checkCheckpointPickup()

        hudSyncAccum += dt
        if (hudSyncAccum >= 0.06f) {
            hudSyncAccum = 0f
            emitHud()
        }
    }

    private fun updateOnFoot(dt: Float) {
        if (actionPulseTimer > 0f) actionPulseTimer = (actionPulseTimer - dt).coerceAtLeast(0f)
        val jx = joyX.coerceIn(-1f, 1f)
        val jy = joyY.coerceIn(-1f, 1f)
        val mag = hypot(jx.toDouble(), jy.toDouble()).toFloat().coerceAtMost(1f)

        val maxSpeed = if (isSprinting) 16.5f else if (mag > 0.72f) 10.2f else 6.2f
        val targetSpeed = if (mag > 0.08f) maxSpeed * mag else 0f

        // Smooth GTA Vice City momentum ramp (natural acceleration & braking inertia!)
        val accelRate = if (targetSpeed > currentOnFootSpeed) 26f else 22f
        val blend = (1f - Math.exp((-accelRate * dt).toDouble())).toFloat()
        currentOnFootSpeed += (targetSpeed - currentOnFootSpeed) * blend

        if (mag > 0.08f) {
            // Camera-relative 360° analog direction (exactly like GTA Vice City Mobile!)
            val camYawRad = Math.toRadians(cameraYawOffsetDeg.toDouble())
            val moveForward = -jy
            val moveRight = jx
            val rawDirX = -sin(camYawRad) * moveForward + cos(camYawRad) * moveRight
            val rawDirZ = -cos(camYawRad) * moveForward - sin(camYawRad) * moveRight
            val len = hypot(rawDirX, rawDirZ).coerceAtLeast(0.0001)
            val dirX = rawDirX / len
            val dirZ = rawDirZ / len

            moveVelX += (dirX - moveVelX) * (1.0 - Math.exp(-14.0 * dt))
            moveVelZ += (dirZ - moveVelZ) * (1.0 - Math.exp(-14.0 * dt))

            // Smooth shortest-arc character rotation (no harsh snapping!)
            val targetYaw = Math.toDegrees(atan2(dirX, dirZ)).toFloat()
            val yawDiff = normalizeAngleDeg(targetYaw - playerYawDeg)
            playerYawDeg += yawDiff * (1f - Math.exp((-14.0 * dt)).toFloat())

            // Subtle classic Vice City camera follow-turn when running laterally
            if (abs(jx) > 0.35f && moveForward > -0.25f) {
                cameraYawOffsetDeg -= jx * 28f * dt
            }
        }

        if (currentOnFootSpeed > 0.15f) {
            val vLen = hypot(moveVelX, moveVelZ).coerceAtLeast(0.0001)
            val step = currentOnFootSpeed * dt
            val nextX = (playerX + (moveVelX / vLen) * step).coerceIn(-WORLD_HALF_EXTENT, WORLD_HALF_EXTENT)
            val nextZ = (playerZ + (moveVelZ / vLen) * step).coerceIn(-WORLD_HALF_EXTENT, WORLD_HALF_EXTENT)

            val prevX = playerX
            val prevZ = playerZ
            val pRadius = 0.85

            // Smooth axis-separated solid collision against buildings, lamps, boulders, trees, AND cars!
            if (!isBlockedOnFoot(nextX, playerZ, pRadius)) {
                playerX = nextX
            }
            if (!isBlockedOnFoot(playerX, nextZ, pRadius)) {
                playerZ = nextZ
            }

            distanceTraveledMeters += hypot(playerX - prevX, playerZ - prevZ)
            playerSpeedFactor = (currentOnFootSpeed / 12.0f).coerceIn(0.18f, 1.0f)
        } else {
            playerSpeedFactor = 0f
        }

        // Smooth jump & terrain following
        val groundY = getTerrainHeight(playerX, playerZ).toFloat()
        if (playerIsJumping || playerY > groundY + 0.02f) {
            playerVy += GRAVITY * dt
            playerY += playerVy * dt
            if (playerY <= groundY) {
                playerY = groundY
                playerVy = 0f
                playerIsJumping = false
            }
        } else {
            playerY = groundY
        }
    }

    private fun normalizeAngleDeg(angle: Float): Float {
        var a = angle
        while (a > 180f) a -= 360f
        while (a < -180f) a += 360f
        return a
    }

    private fun updateDriving(car: VehicleEntity, dt: Float) {
        val kind = car.kind
        val isOffRoad = !isInCityZone(car.x, car.z) && !isOnHighway(car.x, car.z)
        val surfaceFactor = when {
            isOffRoad && kind == VehicleKind.OFFROAD_4X4 -> 1.0f
            isOffRoad -> 0.82f
            else -> 1.0f
        }

        // Dedicated car pedals drive throttle/brake cleanly (no accidental joystick interference!)
        val effectiveGas = gasPressed
        val effectiveBrake = brakePressed
        val isNitroActive = nitroPressed && nitroCharge > 0.03f && (effectiveGas || car.speed > 4f)
        if (isNitroActive) {
            nitroCharge = (nitroCharge - dt * 0.26f).coerceAtLeast(0f)
            if (nitroSoundCooldown <= 0f) {
                listener.onNitro()
                nitroSoundCooldown = 0.36f
            }
        } else {
            nitroCharge = (nitroCharge + dt * 0.16f).coerceAtMost(1f)
        }

        val maxSpd = kind.maxSpeedMps * surfaceFactor * (if (isNitroActive) 1.40f else 1f)
        val accelRate = kind.accel * (if (isNitroActive) 1.85f else 1.12f)

        when {
            effectiveGas || isNitroActive -> car.speed += accelRate * dt
            effectiveBrake -> {
                if (car.speed > 1.8f) {
                    car.speed -= accelRate * 2.35f * dt
                } else {
                    car.speed -= accelRate * 0.85f * dt
                }
            }
            else -> {
                // Smooth engine-braking coast (stronger when handbrake drift is held!)
                val drag = if (driftPressed) 9.5f else 8.5f
                if (abs(car.speed) < drag * dt) car.speed = 0f
                else car.speed -= if (car.speed > 0) drag * dt else -drag * dt
            }
        }
        car.speed = car.speed.coerceIn(-20f, maxSpd)

        // Smooth proportional steering from Steering Wheel (driveSteer) OR Left/Right arrow paddles!
        val buttonSteer = (if (steerRightPressed) 1f else 0f) - (if (steerLeftPressed) 1f else 0f)
        val rawSteer = when {
            abs(driveSteer) > 0.03f -> -driveSteer.coerceIn(-1f, 1f) // +left, -right yaw
            buttonSteer != 0f -> -buttonSteer
            else -> 0f
        }
        // Gentle non-linear curve for silky straight-line highway stability & crisp corners
        val steerResponse = if (rawSteer == 0f) 16f else 11.5f
        val targetWheelDeg = rawSteer * 32f
        car.steerAngleDeg += (targetWheelDeg - car.steerAngleDeg) * (1f - Math.exp((-steerResponse * dt).toDouble()).toFloat())

        val steerNormalized = (car.steerAngleDeg / 32f).coerceIn(-1f, 1f)
        if (abs(car.speed) > 0.4f) {
            val absSpeed = abs(car.speed)
            // Responsive low-speed city turns, planted stable high-speed highway turns
            val lowSpeedRamp = (absSpeed / 9f).coerceIn(0.25f, 1.0f)
            val highSpeedTaper = (1.0f - (absSpeed / 72f) * 0.34f).coerceIn(0.66f, 1.0f)
            val driftTurnBoost = if (driftPressed && absSpeed > 6f) 1.52f else 1.0f
            val dirSign = if (car.speed >= 0f) 1f else -1f
            car.yawDeg += steerNormalized * 116f * lowSpeedRamp * highSpeedTaper * driftTurnBoost * dirSign * dt
        }

        // Real arcade GTA Vice City lateral drift momentum!
        val targetLatVel = if (driftPressed && abs(car.speed) > 6f) {
            -steerNormalized * abs(car.speed) * 0.34f
        } else {
            0f
        }
        val gripRate = if (driftPressed) 4.2f else if (isOffRoad) 6.5f else 11.5f
        car.lateralVel += (targetLatVel - car.lateralVel) * (1f - Math.exp((-gripRate * dt).toDouble()).toFloat())

        val yawRad = Math.toRadians(car.yawDeg.toDouble())
        val forwardX = sin(yawRad)
        val forwardZ = cos(yawRad)
        val rightX = -cos(yawRad)
        val rightZ = sin(yawRad)

        val nextX = (car.x + (forwardX * car.speed + rightX * car.lateralVel) * dt).coerceIn(-WORLD_HALF_EXTENT, WORLD_HALF_EXTENT)
        val nextZ = (car.z + (forwardZ * car.speed + rightZ * car.lateralVel) * dt).coerceIn(-WORLD_HALF_EXTENT, WORLD_HALF_EXTENT)

        // Solid collision against buildings, streetlamps, off-road boulders, trees, AND other cars!
        val carRadius = 2.35
        val hitWorld = isSolidObstacleAt(nextX, nextZ, carRadius)
        val hitCar = findCollidingVehicle(car.id, nextX, nextZ, minDist = 4.0)
        if (!hitWorld && hitCar == null) {
            car.x = nextX
            car.z = nextZ
            distanceTraveledMeters += abs(car.speed * dt)
        } else {
            // Try sliding smoothly along X or Z if hitting a flat building wall
            if (!isSolidObstacleAt(nextX, car.z, carRadius) && findCollidingVehicle(car.id, nextX, car.z, 4.0) == null) {
                car.x = nextX
                car.speed *= 0.86f
            } else if (!isSolidObstacleAt(car.x, nextZ, carRadius) && findCollidingVehicle(car.id, car.x, nextZ, 4.0) == null) {
                car.z = nextZ
                car.speed *= 0.86f
            } else {
                if (bumpCooldown <= 0f && abs(car.speed) > 4f) {
                    listener.onBump()
                    bumpCooldown = 0.35f
                    spawnBurst(car.x + forwardX * 2.2, car.y + 0.9f, car.z + forwardZ * 2.2, goldRgb, count = 8, spread = 4.8f)
                }
                if (hitCar != null) {
                    // Bounce the other car slightly too for satisfying GTA impact!
                    val px = hitCar.x - car.x
                    val pz = hitCar.z - car.z
                    val d = hypot(px, pz).coerceAtLeast(0.01)
                    val pushX = hitCar.x + (px / d) * 0.9
                    val pushZ = hitCar.z + (pz / d) * 0.9
                    if (!isSolidObstacleAt(pushX, pushZ, 2.2)) {
                        hitCar.x = pushX
                        hitCar.z = pushZ
                    }
                }
                car.speed *= -0.32f
            }
        }

        // Check Stunt Jump Ramp launch!
        val ramp = findRampUnder(car.x, car.z)
        val terrainY = getTerrainHeight(car.x, car.z).toFloat()
        if (ramp != null && abs(car.speed) > 15f && car.vy <= 0.5f) {
            car.vy = (abs(car.speed) * 0.42f).coerceIn(10f, 22f)
            spawnBurst(car.x, car.y + 0.4f, car.z, goldRgb, count = 10, spread = 5.5f)
        }

        if (car.y > terrainY + 0.15f || car.vy > 0f) {
            car.vy += GRAVITY * dt
            car.y += car.vy * dt
            car.airTime += dt
            car.pitchDeg = (-car.vy * 1.4f).coerceIn(-22f, 22f)
            if (car.y <= terrainY) {
                car.y = terrainY
                car.vy = 0f
                if (car.airTime > 0.65f) {
                    val bonus = (car.airTime * 350).toInt().coerceAtLeast(150)
                    cash += bonus
                    stuntPoints += bonus
                    showBanner("STUNT +$$bonus!")
                    listener.onStunt(bonus)
                }
                car.airTime = 0f
            }
        } else {
            car.y = terrainY
            // Match terrain slope pitch smoothly for awesome off-road hill climbing feel!
            val aheadY = getTerrainHeight(car.x + forwardX * 3.0, car.z + forwardZ * 3.0).toFloat()
            val slopePitch = Math.toDegrees(atan2((terrainY - aheadY).toDouble(), 3.0)).toFloat().coerceIn(-20f, 20f)
            car.pitchDeg += (slopePitch - car.pitchDeg) * (1f - Math.exp((-10.0 * dt)).toFloat())
        }

        car.wheelSpinDeg += car.speed * 42f * dt

        // Billowing tire smoke & off-road dust particles!
        smokeAccum += dt
        if (smokeAccum > 0.055f && abs(car.speed) > 8f && (driftPressed || isOffRoad || isNitroActive)) {
            smokeAccum = 0f
            val rearX = car.x - forwardX * 2.2
            val rearZ = car.z - forwardZ * 2.2
            val pColor = when {
                isNitroActive -> nitroRgb
                isOffRoad -> dustRgb
                else -> smokeRgb
            }
            particles.add(
                WorldParticle(
                    x = rearX + (Random.nextFloat() - 0.5f) * 1.4,
                    y = car.y + 0.35f,
                    z = rearZ + (Random.nextFloat() - 0.5f) * 1.4,
                    vx = (Random.nextFloat() - 0.5f) * 2.2f,
                    vy = 1.6f + Random.nextFloat() * 1.6f,
                    vz = (Random.nextFloat() - 0.5f) * 2.2f,
                    life = 0.45f,
                    maxLife = 0.45f,
                    size = 0.45f,
                    rgb = pColor
                )
            )
        }

        playerX = car.x
        playerY = car.y
        playerZ = car.z
        playerYawDeg = car.yawDeg
    }

    private fun updateTraffic(dt: Float) {
        val refX = getCurrentRefX()
        val refZ = getCurrentRefZ()
        for (v in vehicles) {
            if (!v.isTraffic || v.id == activeVehicle?.id) continue
            if (v.trafficAxisZ) {
                v.z += v.trafficDir * v.speed * dt
                if (abs(v.z - refZ) > 190.0) {
                    v.z = refZ - v.trafficDir * 165.0
                }
            } else {
                v.x += v.trafficDir * v.speed * dt
                if (abs(v.x - refX) > 190.0) {
                    v.x = refX - v.trafficDir * 165.0
                }
            }
            v.y = getTerrainHeight(v.x, v.z).toFloat()
            v.wheelSpinDeg += v.speed * 35f * dt
        }
    }

    private fun checkCheckpointPickup() {
        val dist = hypot(getCurrentRefX() - checkpointX, getCurrentRefZ() - checkpointZ)
        if (dist < 6.5) {
            val reward = 500
            cash += reward
            showBanner("CHECKPOINT +$$reward!")
            spawnBurst(checkpointX, getTerrainHeight(checkpointX, checkpointZ).toFloat() + 2f, checkpointZ, goldRgb, count = 18, spread = 6f)
            listener.onCash(reward)
            pickNextCheckpoint(getCurrentRefX(), getCurrentRefZ())
        }
    }

    private fun pickNextCheckpoint(refX: Double, refZ: Double) {
        val angle = Random.nextDouble() * PI * 2.0
        val dist = 85.0 + Random.nextDouble() * 140.0
        checkpointX = (refX + sin(angle) * dist).coerceIn(-WORLD_HALF_EXTENT + 50, WORLD_HALF_EXTENT - 50)
        checkpointZ = (refZ + cos(angle) * dist).coerceIn(-WORLD_HALF_EXTENT + 50, WORLD_HALF_EXTENT - 50)
    }

    private fun findNearestVehicle(maxDist: Double): VehicleEntity? {
        var best: VehicleEntity? = null
        var bestD = maxDist
        for (v in vehicles) {
            val d = hypot(v.x - playerX, v.z - playerZ)
            if (d < bestD) {
                bestD = d
                best = v
            }
        }
        return best
    }

    private fun showBanner(msg: String) {
        bannerMessage = msg
        bannerTimer = 1.9f
    }

    private fun spawnBurst(x: Double, y: Float, z: Double, rgb: FloatArray, count: Int, spread: Float) {
        for (i in 0 until count) {
            if (particles.size >= 58) break
            particles.add(
                WorldParticle(
                    x = x,
                    y = y,
                    z = z,
                    vx = (Random.nextFloat() - 0.5f) * spread * 2f,
                    vy = Random.nextFloat() * spread + 1.5f,
                    vz = (Random.nextFloat() - 0.5f) * spread * 2f,
                    life = 0.55f,
                    maxLife = 0.55f,
                    size = 0.28f + Random.nextFloat() * 0.2f,
                    rgb = rgb
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        for (i in particles.indices.reversed()) {
            val p = particles[i]
            p.life -= dt
            p.vy -= 5f * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            if (p.life <= 0f) particles.removeAt(i)
        }
    }

    // --- 1000 KM DETERMINISTIC PROCEDURAL WORLD QUERIES ---

    fun isOnHighway(wx: Double, wz: Double): Boolean {
        return abs(wx) < 12.0 || abs(wz) < 12.0
    }

    fun isInCityZone(wx: Double, wz: Double): Boolean {
        if (abs(wx) < CITY_CORE_RADIUS && abs(wz) < CITY_CORE_RADIUS) return true
        // Repeating satellite Rajnish Joshi cities every 12 km across the full 1000 km world!
        val modX = ((wx % SATELLITE_PERIOD) + SATELLITE_PERIOD * 1.5) % SATELLITE_PERIOD - SATELLITE_PERIOD * 0.5
        val modZ = ((wz % SATELLITE_PERIOD) + SATELLITE_PERIOD * 1.5) % SATELLITE_PERIOD - SATELLITE_PERIOD * 0.5
        return abs(modX) < 950.0 && abs(modZ) < 950.0
    }

    fun getZoneName(wx: Double, wz: Double): String = when {
        isOnHighway(wx, wz) && !isInCityZone(wx, wz) -> "RAJNISH HIGHWAY"
        isInCityZone(wx, wz) -> "RAJNISH JOSHI CITY"
        else -> "OFF-ROAD HILLS"
    }

    fun getTerrainHeight(wx: Double, wz: Double): Double {
        if (isInCityZone(wx, wz) || isOnHighway(wx, wz)) return 0.0
        // Blend smoothly from flat road shoulders into rolling off-road rally hills!
        val distToHighway = minOf(abs(wx), abs(wz))
        val roadBlend = ((distToHighway - 12.0) / 36.0).coerceIn(0.0, 1.0)
        val h1 = sin(wx * 0.011) * cos(wz * 0.013) * 8.5
        val h2 = sin(wx * 0.028 + 1.4) * sin(wz * 0.024 + 0.7) * 3.8
        val raw = (h1 + h2 + 4.5).coerceAtLeast(0.0)
        return raw * roadBlend
    }

    fun getBuildingInCell(cellX: Long, cellZ: Long): CityBuildingInfo? {
        val centerX = cellX * BLOCK_SIZE + BLOCK_SIZE * 0.5
        val centerZ = cellZ * BLOCK_SIZE + BLOCK_SIZE * 0.5
        if (!isInCityZone(centerX, centerZ)) return null
        // Keep central Boulevard spawn plaza wide open!
        if (abs(centerX) < 42.0 && abs(centerZ) < 42.0) return null
        if (isOnHighway(centerX, centerZ)) return null

        val h = hash2D(cellX, cellZ)
        val usableW = (BLOCK_SIZE - ROAD_WIDTH - 8.0).toFloat()
        val width = usableW * (0.58f + (h % 25) / 100f)
        val depth = usableW * (0.58f + ((h / 11) % 25) / 100f)
        val height = 16f + (h % 44).toFloat()
        return CityBuildingInfo(
            centerX = centerX,
            centerZ = centerZ,
            width = width,
            depth = depth,
            height = height,
            signIndex = h % 4,
            isAltColor = (h % 2 == 0)
        )
    }

    private fun isBlockedOnFoot(wx: Double, wz: Double, radius: Double): Boolean {
        if (isSolidObstacleAt(wx, wz, radius)) return true
        return findCollidingVehicle(excludeId = -1, wx = wx, wz = wz, minDist = 2.05 + radius) != null
    }

    private fun findCollidingVehicle(excludeId: Int, wx: Double, wz: Double, minDist: Double): VehicleEntity? {
        for (v in vehicles) {
            if (v.id == excludeId) continue
            if (hypot(v.x - wx, v.z - wz) < minDist) return v
        }
        return null
    }

    /**
     * Checks ALL solid static objects across the surrounding 3x3 grid cells:
     * 1. City skyscrapers + sidewalks plinth
     * 2. City corner streetlamp poles
     * 3. Off-road sculpted boulders
     * 4. Off-road tree trunks
     * So neither player nor car can ever pass through ANY object!
     */
    private fun isSolidObstacleAt(wx: Double, wz: Double, radius: Double): Boolean {
        val baseCx = floor(wx / BLOCK_SIZE).toLong()
        val baseCz = floor(wz / BLOCK_SIZE).toLong()

        for (dx in -1L..1L) {
            for (dz in -1L..1L) {
                val cx = baseCx + dx
                val cz = baseCz + dz
                val centerX = cx * BLOCK_SIZE + BLOCK_SIZE * 0.5
                val centerZ = cz * BLOCK_SIZE + BLOCK_SIZE * 0.5

                if (isInCityZone(centerX, centerZ)) {
                    // Building AABB collision (matching rendered skyscraper footprint!)
                    val b = getBuildingInCell(cx, cz)
                    if (b != null) {
                        val halfW = b.width * 0.5 + radius
                        val halfD = b.depth * 0.5 + radius
                        if (abs(wx - b.centerX) < halfW && abs(wz - b.centerZ) < halfD) {
                            return true
                        }
                    }
                    // Corner streetlamp pole collision (exact match with GameGLRenderer!)
                    if ((abs(cx + cz) % 2L) == 0L) {
                        val lx = cx * BLOCK_SIZE + 8.6
                        val lz = cz * BLOCK_SIZE + 8.6
                        if (hypot(wx - lx, wz - lz) < 0.55 + radius) {
                            return true
                        }
                    }
                } else if (!isOnHighway(centerX, centerZ)) {
                    val h = abs(((cx * 73856093L) xor (cz * 19349663L)).toInt())
                    // Off-road boulder collision (exact match with GameGLRenderer!)
                    if (h % 2 == 0) {
                        val rx = centerX + 9.0
                        val rz = centerZ - 8.0
                        if (hypot(wx - rx, wz - rz) < 2.35 + radius) {
                            return true
                        }
                    }
                    // Off-road tree trunk collision (exact match with GameGLRenderer!)
                    if (h % 3 == 0) {
                        val tx = centerX - 10.0
                        val tz = centerZ + 7.0
                        if (hypot(wx - tx, wz - tz) < 0.85 + radius) {
                            return true
                        }
                    }
                }
            }
        }
        return false
    }

    fun findRampUnder(wx: Double, wz: Double): StuntRampInfo? {
        val cellX = floor(wx / BLOCK_SIZE).toLong()
        val cellZ = floor(wz / BLOCK_SIZE).toLong()
        if (abs(cellX) % 3L != 0L || abs(cellZ) % 3L != 0L) return null
        val rx = cellX * BLOCK_SIZE + 0.0
        val rz = cellZ * BLOCK_SIZE - 18.0
        if (abs(wx - rx) < 3.6 && abs(wz - rz) < 4.5) {
            return StuntRampInfo(rx, rz, 0f)
        }
        return null
    }

    private fun hash2D(x: Long, z: Long): Int {
        var n = (x * 73856093L) xor (z * 19349663L)
        n = (n xor (n ushr 13)) * 1274126177L
        return abs((n xor (n ushr 16)).toInt())
    }

    fun emitHud() {
        val refX = getCurrentRefX()
        val refZ = getCurrentRefZ()
        val nearest = if (activeVehicle == null) findNearestVehicle(8.5) else null
        val minimapRadius = 110.0

        val carDots = vehicles.mapNotNull { v ->
            val dx = ((v.x - refX) / minimapRadius).toFloat()
            val dz = ((v.z - refZ) / minimapRadius).toFloat()
            if (abs(dx) <= 1f && abs(dz) <= 1f) {
                MinimapCarDot(dx, dz, v.id == activeVehicle?.id)
            } else null
        }

        val cpDx = ((checkpointX - refX) / minimapRadius).toFloat().coerceIn(-0.92f, 0.92f)
        val cpDz = ((checkpointZ - refZ) / minimapRadius).toFloat().coerceIn(-0.92f, 0.92f)

        val speedMps = activeVehicle?.speed ?: (playerSpeedFactor * if (isSprinting) 15.5f else 8.8f)

        listener.onHudTick(
            OpenWorldHudSnapshot(
                worldX = refX,
                worldZ = refZ,
                headingDeg = getCurrentHeadingDeg(),
                speedKmh = abs(speedMps * 3.6f).toInt(),
                cash = cash,
                zoneName = getZoneName(refX, refZ),
                inVehicle = activeVehicle != null,
                vehicleKind = activeVehicle?.kind ?: VehicleKind.SUPERCAR,
                canEnterNearbyVehicle = nearest != null,
                nearbyVehicleName = nearest?.kind?.displayName ?: "",
                nitroCharge = nitroCharge,
                stuntPoints = stuntPoints,
                distanceKm = (distanceTraveledMeters / 1000.0).toFloat(),
                bannerMessage = bannerMessage,
                minimapCars = carDots,
                checkpointRelX = cpDx,
                checkpointRelZ = cpDz
            )
        )
    }
}
