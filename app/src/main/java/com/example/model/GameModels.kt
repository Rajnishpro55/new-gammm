package com.example.model

import androidx.annotation.ColorInt

enum class GameMode {
    HOME,
    STUDIO,
    PLAYING,
    PAUSED
}

enum class AvatarPose(val label: String) {
    IDLE("IDLE"),
    RUN("RUN"),
    WAVE("WAVE"),
    JUMP("JUMP"),
    DANCE("DANCE")
}

enum class CameraViewMode(val label: String) {
    CHASE("CHASE"),
    ACTION("CLOSE"),
    OVERHEAD("WIDE")
}

enum class VehicleKind(
    val displayName: String,
    val maxSpeedMps: Float,
    val accel: Float,
    val grip: Float,
    val bodyRgb: FloatArray,
    val accentRgb: FloatArray
) {
    SUPERCAR(
        displayName = "SUPERCAR",
        maxSpeedMps = 62f,
        accel = 34f,
        grip = 9.0f,
        bodyRgb = floatArrayOf(1.00f, 0.36f, 0.14f),
        accentRgb = floatArrayOf(0.05f, 0.90f, 1.00f)
    ),
    OFFROAD_4X4(
        displayName = "4x4 SUV",
        maxSpeedMps = 48f,
        accel = 28f,
        grip = 7.4f,
        bodyRgb = floatArrayOf(0.14f, 0.72f, 0.44f),
        accentRgb = floatArrayOf(1.00f, 0.84f, 0.24f)
    ),
    DRIFT_GT(
        displayName = "DRIFT GT",
        maxSpeedMps = 56f,
        accel = 32f,
        grip = 6.2f,
        bodyRgb = floatArrayOf(0.08f, 0.62f, 0.98f),
        accentRgb = floatArrayOf(1.00f, 0.26f, 0.56f)
    )
}

enum class WorldTheme(
    val displayName: String,
    val skyTopRgb: FloatArray,
    val skyMidRgb: FloatArray,
    val skyHorizonRgb: FloatArray,
    val sunRgb: FloatArray,
    val fogRgb: FloatArray,
    val groundRgb: FloatArray,
    val desertRgb: FloatArray,
    val roadBaseRgb: FloatArray,
    val laneLineRgb: FloatArray,
    val curbRgb: FloatArray,
    val towerRgbA: FloatArray,
    val towerRgbB: FloatArray,
    val cloudRgb: FloatArray,
    val isNight: Boolean
) {
    DAY(
        displayName = "DAY",
        skyTopRgb = floatArrayOf(0.16f, 0.52f, 0.92f),
        skyMidRgb = floatArrayOf(0.42f, 0.76f, 0.98f),
        skyHorizonRgb = floatArrayOf(0.84f, 0.94f, 0.99f),
        sunRgb = floatArrayOf(1.00f, 0.96f, 0.72f),
        fogRgb = floatArrayOf(0.76f, 0.88f, 0.96f),
        groundRgb = floatArrayOf(0.24f, 0.54f, 0.28f),
        desertRgb = floatArrayOf(0.82f, 0.66f, 0.42f),
        roadBaseRgb = floatArrayOf(0.18f, 0.20f, 0.24f),
        laneLineRgb = floatArrayOf(1.00f, 0.86f, 0.28f),
        curbRgb = floatArrayOf(0.78f, 0.80f, 0.84f),
        towerRgbA = floatArrayOf(0.62f, 0.72f, 0.84f),
        towerRgbB = floatArrayOf(0.78f, 0.74f, 0.68f),
        cloudRgb = floatArrayOf(0.98f, 0.99f, 1.00f),
        isNight = false
    ),
    SUNSET(
        displayName = "SUNSET",
        skyTopRgb = floatArrayOf(0.14f, 0.10f, 0.34f),
        skyMidRgb = floatArrayOf(0.54f, 0.20f, 0.38f),
        skyHorizonRgb = floatArrayOf(1.00f, 0.48f, 0.24f),
        sunRgb = floatArrayOf(1.00f, 0.88f, 0.48f),
        fogRgb = floatArrayOf(0.82f, 0.42f, 0.30f),
        groundRgb = floatArrayOf(0.24f, 0.34f, 0.22f),
        desertRgb = floatArrayOf(0.76f, 0.52f, 0.30f),
        roadBaseRgb = floatArrayOf(0.15f, 0.15f, 0.22f),
        laneLineRgb = floatArrayOf(1.00f, 0.66f, 0.24f),
        curbRgb = floatArrayOf(0.05f, 0.82f, 0.98f),
        towerRgbA = floatArrayOf(0.32f, 0.28f, 0.46f),
        towerRgbB = floatArrayOf(0.46f, 0.30f, 0.42f),
        cloudRgb = floatArrayOf(1.00f, 0.74f, 0.58f),
        isNight = false
    ),
    NIGHT(
        displayName = "NIGHT",
        skyTopRgb = floatArrayOf(0.02f, 0.04f, 0.12f),
        skyMidRgb = floatArrayOf(0.06f, 0.11f, 0.28f),
        skyHorizonRgb = floatArrayOf(0.10f, 0.30f, 0.54f),
        sunRgb = floatArrayOf(0.88f, 0.92f, 1.00f),
        fogRgb = floatArrayOf(0.07f, 0.15f, 0.30f),
        groundRgb = floatArrayOf(0.08f, 0.16f, 0.14f),
        desertRgb = floatArrayOf(0.28f, 0.22f, 0.16f),
        roadBaseRgb = floatArrayOf(0.07f, 0.08f, 0.13f),
        laneLineRgb = floatArrayOf(0.00f, 0.92f, 1.00f),
        curbRgb = floatArrayOf(1.00f, 0.24f, 0.64f),
        towerRgbA = floatArrayOf(0.10f, 0.14f, 0.28f),
        towerRgbB = floatArrayOf(0.16f, 0.12f, 0.32f),
        cloudRgb = floatArrayOf(0.26f, 0.36f, 0.58f),
        isNight = true
    )
}

enum class OutfitPreset(
    val displayName: String,
    @ColorInt val previewHex: Int,
    val jacketRgb: FloatArray,
    val accentRgb: FloatArray,
    val pantsRgb: FloatArray,
    val shoeRgb: FloatArray
) {
    RAJNISH_BLUE(
        "Jersey",
        0xFF1682DA.toInt(),
        floatArrayOf(0.09f, 0.51f, 0.85f),
        floatArrayOf(0.96f, 0.97f, 1.00f),
        floatArrayOf(0.12f, 0.16f, 0.28f),
        floatArrayOf(0.96f, 0.97f, 1.00f)
    ),
    SAFFRON(
        "Saffron",
        0xFFFF6B2B.toInt(),
        floatArrayOf(1.00f, 0.42f, 0.16f),
        floatArrayOf(0.00f, 0.90f, 1.00f),
        floatArrayOf(0.14f, 0.18f, 0.34f),
        floatArrayOf(1.00f, 0.84f, 0.26f)
    ),
    INDIGO(
        "Royal",
        0xFF5D5FEF.toInt(),
        floatArrayOf(0.36f, 0.38f, 0.95f),
        floatArrayOf(1.00f, 0.84f, 0.30f),
        floatArrayOf(0.14f, 0.12f, 0.28f),
        floatArrayOf(1.00f, 0.42f, 0.30f)
    ),
    EMERALD(
        "Emerald",
        0xFF1ED68E.toInt(),
        floatArrayOf(0.12f, 0.82f, 0.56f),
        floatArrayOf(1.00f, 0.90f, 0.32f),
        floatArrayOf(0.12f, 0.20f, 0.26f),
        floatArrayOf(0.96f, 0.98f, 1.00f)
    ),
    CRIMSON(
        "Blaze",
        0xFFFF3864.toInt(),
        floatArrayOf(0.96f, 0.20f, 0.38f),
        floatArrayOf(1.00f, 0.90f, 0.35f),
        floatArrayOf(0.15f, 0.14f, 0.22f),
        floatArrayOf(0.00f, 0.90f, 1.00f)
    ),
    GOLD(
        "Legend",
        0xFFFFC837.toInt(),
        floatArrayOf(0.98f, 0.78f, 0.20f),
        floatArrayOf(0.12f, 0.14f, 0.28f),
        floatArrayOf(0.18f, 0.18f, 0.26f),
        floatArrayOf(1.00f, 0.38f, 0.22f)
    )
}

enum class AccessoryStyle(val displayName: String) {
    HERO_HAIR("Hair"),
    CAP("Cap"),
    SHADES("Visor"),
    HEADPHONES("Beats"),
    CROWN("Crown")
}

enum class SkinTone(
    val displayName: String,
    @ColorInt val previewHex: Int,
    val rgb: FloatArray
) {
    LIGHT("Fair", 0xFFF2C9A5.toInt(), floatArrayOf(0.95f, 0.79f, 0.65f)),
    WARM("Warm", 0xFFE1B18E.toInt(), floatArrayOf(0.88f, 0.69f, 0.56f)),
    WHEAT("Wheat", 0xFFCC9166.toInt(), floatArrayOf(0.80f, 0.57f, 0.40f)),
    BRONZE("Bronze", 0xFFA56E48.toInt(), floatArrayOf(0.65f, 0.43f, 0.28f)),
    DEEP("Deep", 0xFF754A2F.toInt(), floatArrayOf(0.46f, 0.29f, 0.18f))
}

enum class TeleportDestination(
    val title: String,
    val subtitle: String,
    val x: Double,
    val z: Double
) {
    CITY_HQ("RAJNISH JOSHI CITY", "Downtown Towers (0.0 km)", 0.0, 0.0),
    HIGHWAY("EXPRESSWAY", "Fast Highway (12.0 km)", 0.0, -12000.0),
    OFFROAD("OFF-ROAD HILLS", "Desert & Rally Trails (2.2 km)", 2200.0, -600.0),
    MEGA_CITY("SECTOR 250 KM", "Far City District (250.0 km)", 250000.0, -250000.0)
}

data class AvatarConfig(
    val playerName: String = "RAJNISH JOSHI",
    val outfit: OutfitPreset = OutfitPreset.RAJNISH_BLUE,
    val accessory: AccessoryStyle = AccessoryStyle.HERO_HAIR,
    val skinTone: SkinTone = SkinTone.WARM,
    val hasCustomFace: Boolean = false,
    val faceVersion: Int = 1
)

data class MinimapCarDot(
    val relX: Float,
    val relZ: Float,
    val isPlayerVehicle: Boolean
)

data class OpenWorldHudSnapshot(
    val worldX: Double = 0.0,
    val worldZ: Double = 0.0,
    val headingDeg: Float = 0f,
    val speedKmh: Int = 0,
    val cash: Int = 0,
    val zoneName: String = "RAJNISH JOSHI CITY",
    val inVehicle: Boolean = false,
    val vehicleKind: VehicleKind = VehicleKind.SUPERCAR,
    val canEnterNearbyVehicle: Boolean = false,
    val nearbyVehicleName: String = "",
    val nitroCharge: Float = 1f,
    val stuntPoints: Int = 0,
    val distanceKm: Float = 0f,
    val bannerMessage: String? = null,
    val minimapCars: List<MinimapCarDot> = emptyList(),
    val checkpointRelX: Float? = null,
    val checkpointRelZ: Float? = null
)
