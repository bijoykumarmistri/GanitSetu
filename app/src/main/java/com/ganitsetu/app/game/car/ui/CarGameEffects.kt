package com.ganitsetu.app.game.car.ui

import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.game.car.engine.Lane
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin 2.5D perspective projection math, tier-aware number formatting,
 * particle effects, floating score popups, and gravel micro-shake for GatiGanit (গতিগণিত).
 *
 * Kept Android-free so it can be unit-tested on the JVM alongside [com.ganitsetu.app.game.car.engine].
 */
object HighwayPerspective {

    /** Vertical fraction of canvas height where the horizon sits. */
    const val HORIZON_Y_FRACTION = 0.27f

    /** Vertical fraction of canvas height where the player car line (z = 0) sits. */
    const val CAR_LINE_Y_FRACTION = 0.86f

    /** Vertical fraction of canvas height for the bottom edge of the road. */
    const val ROAD_BOTTOM_Y_FRACTION = 1.00f

    /** Half-width of the road at the horizon as a fraction of canvas width. */
    const val HORIZON_HALF_WIDTH_FRACTION = 0.12f

    /** Half-width of the road at the player car line as a fraction of canvas width. */
    const val CAR_LINE_HALF_WIDTH_FRACTION = 0.46f

    /**
     * Nonlinear depth factor in [0f, 1.25f] using quadratic (depth^2) foreshortening:
     * z = 1.0f (horizon) -> 0.0f
     * z = 0.0f (car line) -> 1.0f
     */
    fun perspectiveScale(zPosition: Float): Float {
        val linearDepth = (1f - zPosition).coerceIn(0f, 1.15f)
        return linearDepth * linearDepth
    }

    /** Projects normalized road depth [zPosition] to screen Y coordinate. */
    fun projectY(zPosition: Float, canvasHeight: Float): Float {
        val horizonY = canvasHeight * HORIZON_Y_FRACTION
        val carLineY = canvasHeight * CAR_LINE_Y_FRACTION
        val p = perspectiveScale(zPosition)
        return horizonY + (carLineY - horizonY) * p
    }

    /** Computes the road half-width in pixels at depth [zPosition]. */
    fun roadHalfWidthAt(zPosition: Float, canvasWidth: Float): Float {
        val topHalf = canvasWidth * HORIZON_HALF_WIDTH_FRACTION
        val bottomHalf = canvasWidth * CAR_LINE_HALF_WIDTH_FRACTION
        val p = perspectiveScale(zPosition)
        return topHalf + (bottomHalf - topHalf) * p
    }

    /**
     * Projects a normalized lateral coordinate [visualLaneX] in [-1f, 1f]
     * (LEFT = -1, CENTER = 0, RIGHT = +1) at depth [zPosition] to screen X.
     * Lane centers sit at -2/3, 0, +2/3 of the road half-width.
     */
    fun projectLaneX(visualLaneX: Float, zPosition: Float, canvasWidth: Float): Float {
        val centerX = canvasWidth * 0.5f
        val halfWidth = roadHalfWidthAt(zPosition, canvasWidth)
        return centerX + visualLaneX * (halfWidth * (2f / 3f))
    }

    /** Projects a lane divider index (0 = left/center divider, 1 = center/right divider) at [zPosition]. */
    fun projectDividerX(dividerIndex: Int, zPosition: Float, canvasWidth: Float): Float {
        val centerX = canvasWidth * 0.5f
        val halfWidth = roadHalfWidthAt(zPosition, canvasWidth)
        val laneOffset = if (dividerIndex == 0) -1f / 3f else 1f / 3f
        return centerX + halfWidth * laneOffset
    }

    /** Maps a tap X coordinate on the highway canvas to a [Lane]. */
    fun tapXToLane(tapX: Float, canvasWidth: Float): Lane {
        if (canvasWidth <= 0f) return Lane.CENTER
        val ratio = tapX / canvasWidth
        return when {
            ratio < 1f / 3f -> Lane.LEFT
            ratio > 2f / 3f -> Lane.RIGHT
            else -> Lane.CENTER
        }
    }
}

/**
 * Formats gate labels and HUD numbers according to GanitSetu's bilingual tier rule:
 * displays Bengali digits (০–৯) only when [tier] is [AcademicTier.FOUNDATIONAL] and
 * [useBengaliNumerals] is enabled (e.g., Bengali locale + DataStore setting);
 * keeps standard 0–9 and international math notation for High School, Undergrad, and PhD.
 */
object CarNumberFormatter {

    private val BENGALI_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun formatForTier(
        raw: String,
        tier: AcademicTier,
        useBengaliNumerals: Boolean
    ): String {
        if (!useBengaliNumerals || tier != AcademicTier.FOUNDATIONAL) {
            return raw
        }
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '0'..'9') {
                sb.append(BENGALI_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}

/** Visual category for highway Canvas particles. */
enum class CarParticleKind {
    NITRO_FLAME,
    CONFETTI,
    GRAVEL_SPARK
}

/**
 * A single lightweight particle in normalized canvas coordinates (0f..1f).
 */
data class CarParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radiusFraction: Float,
    val ageSeconds: Float,
    val maxLifeSeconds: Float,
    val kind: CarParticleKind,
    val colorSlot: Int
) {
    val alpha: Float
        get() = (1f - (ageSeconds / maxLifeSeconds)).coerceIn(0f, 1f)

    val isAlive: Boolean
        get() = ageSeconds < maxLifeSeconds
}

/**
 * Floating score or streak callout (e.g., "+100", "NITRO!", "TOLL MATCH!").
 */
data class FloatingCarPopup(
    val id: Long,
    val text: String,
    val x: Float,
    val y: Float,
    val ageSeconds: Float,
    val maxLifeSeconds: Float,
    val isPositive: Boolean
) {
    val alpha: Float
        get() = (1f - (ageSeconds / maxLifeSeconds)).coerceIn(0f, 1f)

    val isAlive: Boolean
        get() = ageSeconds < maxLifeSeconds
}

/**
 * Immutable snapshot of visual juice rendered on top of the 2.5D highway Canvas.
 */
data class CarEffectsSnapshot(
    val particles: List<CarParticle> = emptyList(),
    val popups: List<FloatingCarPopup> = emptyList(),
    val shakeOffsetX: Float = 0f,
    val shakeOffsetY: Float = 0f,
    val gateFlashAlpha: Float = 0f,
    val gateFlashIsPositive: Boolean = true
)

/**
 * Pure-Kotlin visual-juice controller for nitro sparks, gate-shatter confetti,
 * gravel wobble/micro-shake, and floating popups.
 */
class CarEffectsEngine(
    private val random: Random = Random()
) {
    private val particles = mutableListOf<CarParticle>()
    private val popups = mutableListOf<FloatingCarPopup>()
    private var nextPopupId = 1L

    private var shakeTimeRemaining = 0f
    private var shakeMaxDuration = 0.28f
    private var shakeIntensity = 0f
    private var shakePhase = 0f

    private var flashAlpha = 0f
    private var flashPositive = true
    private var nitroEmitAccumulator = 0f

    var snapshot: CarEffectsSnapshot = CarEffectsSnapshot()
        private set

    fun emitCorrectGateBurst(
        carNormX: Float,
        carNormY: Float,
        pointsLabel: String,
        isNitroStreak: Boolean
    ) {
        val count = if (isNitroStreak) 22 else 14
        for (i in 0 until count) {
            val angle = (random.nextFloat() * 2f * PI).toFloat()
            val speed = 0.14f + random.nextFloat() * 0.34f
            particles.add(
                CarParticle(
                    x = carNormX,
                    y = carNormY - 0.04f,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 0.15f,
                    radiusFraction = 0.006f + random.nextFloat() * 0.008f,
                    ageSeconds = 0f,
                    maxLifeSeconds = 0.45f + random.nextFloat() * 0.30f,
                    kind = CarParticleKind.CONFETTI,
                    colorSlot = i % 4
                )
            )
        }
        popups.add(
            FloatingCarPopup(
                id = nextPopupId++,
                text = pointsLabel,
                x = carNormX,
                y = carNormY - 0.08f,
                ageSeconds = 0f,
                maxLifeSeconds = 0.85f,
                isPositive = true
            )
        )
        if (isNitroStreak) {
            popups.add(
                FloatingCarPopup(
                    id = nextPopupId++,
                    text = "NITRO!",
                    x = carNormX,
                    y = carNormY - 0.14f,
                    ageSeconds = 0f,
                    maxLifeSeconds = 0.95f,
                    isPositive = true
                )
            )
        }
        flashAlpha = 0.22f
        flashPositive = true
        publishSnapshot(0f, 0f)
    }

    fun emitWrongGateWobble(
        carNormX: Float,
        carNormY: Float,
        label: String = "SHIELD -1"
    ) {
        for (i in 0 until 12) {
            val spreadX = (random.nextFloat() - 0.5f) * 0.42f
            val spreadY = -0.10f - random.nextFloat() * 0.22f
            particles.add(
                CarParticle(
                    x = carNormX + (random.nextFloat() - 0.5f) * 0.06f,
                    y = carNormY,
                    vx = spreadX,
                    vy = spreadY,
                    radiusFraction = 0.005f + random.nextFloat() * 0.006f,
                    ageSeconds = 0f,
                    maxLifeSeconds = 0.35f + random.nextFloat() * 0.20f,
                    kind = CarParticleKind.GRAVEL_SPARK,
                    colorSlot = i % 2
                )
            )
        }
        popups.add(
            FloatingCarPopup(
                id = nextPopupId++,
                text = label,
                x = carNormX,
                y = carNormY - 0.08f,
                ageSeconds = 0f,
                maxLifeSeconds = 0.85f,
                isPositive = false
            )
        )
        shakeMaxDuration = 0.30f
        shakeTimeRemaining = shakeMaxDuration
        shakeIntensity = 12f
        flashAlpha = 0.28f
        flashPositive = false
        publishSnapshot(shakeIntensity, 0f)
    }

    fun step(
        deltaSeconds: Float,
        carNormX: Float,
        carNormY: Float,
        combo: Int,
        isPlaying: Boolean
    ): CarEffectsSnapshot {
        val dt = deltaSeconds.coerceIn(0f, 0.05f)
        if (dt <= 0f) return snapshot

        // Emit continuous nitro exhaust sparks during streaks
        if (isPlaying && combo >= 2) {
            nitroEmitAccumulator += dt
            val emitInterval = if (combo >= 5) 0.025f else 0.045f
            while (nitroEmitAccumulator >= emitInterval) {
                nitroEmitAccumulator -= emitInterval
                val twinOffset = if (random.nextBoolean()) -0.024f else 0.024f
                particles.add(
                    CarParticle(
                        x = carNormX + twinOffset,
                        y = carNormY + 0.045f,
                        vx = (random.nextFloat() - 0.5f) * 0.06f,
                        vy = 0.22f + random.nextFloat() * 0.16f,
                        radiusFraction = 0.005f + random.nextFloat() * 0.006f,
                        ageSeconds = 0f,
                        maxLifeSeconds = 0.22f + random.nextFloat() * 0.12f,
                        kind = CarParticleKind.NITRO_FLAME,
                        colorSlot = if (combo >= 5) 1 else 0
                    )
                )
            }
        }

        // Advance particles
        val pIter = particles.listIterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            val newAge = p.ageSeconds + dt
            if (newAge >= p.maxLifeSeconds) {
                pIter.remove()
            } else {
                val gravity = when (p.kind) {
                    CarParticleKind.CONFETTI -> 0.55f
                    CarParticleKind.GRAVEL_SPARK -> 0.85f
                    CarParticleKind.NITRO_FLAME -> 0.0f
                }
                val newVy = p.vy + gravity * dt
                pIter.set(
                    p.copy(
                        x = p.x + p.vx * dt,
                        y = p.y + newVy * dt,
                        vy = newVy,
                        ageSeconds = newAge
                    )
                )
            }
        }

        // Cap total particles to keep 120Hz rendering smooth
        while (particles.size > 120) {
            particles.removeAt(0)
        }

        // Advance floating popups
        val popIter = popups.listIterator()
        while (popIter.hasNext()) {
            val pop = popIter.next()
            val newAge = pop.ageSeconds + dt
            if (newAge >= pop.maxLifeSeconds) {
                popIter.remove()
            } else {
                popIter.set(
                    pop.copy(
                        y = pop.y - 0.11f * dt,
                        ageSeconds = newAge
                    )
                )
            }
        }

        // Advance gravel wobble / micro-shake
        var sx = 0f
        var sy = 0f
        if (shakeTimeRemaining > 0f) {
            shakeTimeRemaining = (shakeTimeRemaining - dt).coerceAtLeast(0f)
            shakePhase += dt * 62f
            val decay = (shakeTimeRemaining / shakeMaxDuration).coerceIn(0f, 1f)
            sx = sin(shakePhase) * shakeIntensity * decay
            sy = cos(shakePhase * 1.3f) * (shakeIntensity * 0.45f) * decay
        }

        if (flashAlpha > 0f) {
            flashAlpha = (flashAlpha - dt * 1.1f).coerceAtLeast(0f)
        }

        publishSnapshot(sx, sy)
        return snapshot
    }

    fun reset() {
        particles.clear()
        popups.clear()
        shakeTimeRemaining = 0f
        shakeIntensity = 0f
        shakePhase = 0f
        flashAlpha = 0f
        nitroEmitAccumulator = 0f
        snapshot = CarEffectsSnapshot()
    }

    private fun publishSnapshot(shakeX: Float, shakeY: Float) {
        snapshot = CarEffectsSnapshot(
            particles = particles.toList(),
            popups = popups.toList(),
            shakeOffsetX = shakeX,
            shakeOffsetY = shakeY,
            gateFlashAlpha = flashAlpha,
            gateFlashIsPositive = flashPositive
        )
    }
}
