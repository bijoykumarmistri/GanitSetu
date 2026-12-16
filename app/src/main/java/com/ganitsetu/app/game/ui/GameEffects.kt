package com.ganitsetu.app.game.ui

import com.ganitsetu.app.game.engine.AcademicTier
import com.ganitsetu.app.game.engine.HexCoord
import com.ganitsetu.app.game.engine.Offset
import com.ganitsetu.app.game.engine.PowerUpType
import com.ganitsetu.app.game.engine.ShotResolutionEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Expanding spark/circle particle rendered on the Compose Canvas when bubbles pop.
 */
data class PopParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    val colorArgb: Long,
    val alpha: Float,
    val life: Float,
    val maxLife: Float
)

/**
 * Floating score or drop-bonus popup that drifts upward and fades out.
 */
data class FloatingScorePopup(
    val id: Long,
    val text: String,
    val x: Float,
    val y: Float,
    val vy: Float,
    val alpha: Float,
    val scale: Float,
    val isBonus: Boolean,
    val life: Float,
    val maxLife: Float
)

/**
 * Immutable visual-effects snapshot consumed by the Compose Canvas each frame.
 */
data class GameEffectsSnapshot(
    val particles: List<PopParticle> = emptyList(),
    val popups: List<FloatingScorePopup> = emptyList(),
    val cannonRecoilOffset: Float = 0f,
    val shakeOffsetX: Float = 0f,
    val shakeOffsetY: Float = 0f
)

/**
 * Pure-Kotlin controller for Sankhya Pop visual juice:
 * - Pop particle bursts
 * - Floating score & drop-bonus popups
 * - Spring-damped cannon recoil
 * - Micro screen-shake on chain-reaction drops
 */
class GameEffectsController(
    private val random: Random = Random.Default
) {
    private val particles = mutableListOf<PopParticle>()
    private val popups = mutableListOf<FloatingScorePopup>()
    private var nextPopupId = 1L

    // Cannon recoil spring state (positive = kicked downward along +Y)
    private var recoilOffset = 0f
    private var recoilVelocity = 0f

    // Micro screen-shake state
    private var shakeIntensity = 0f
    private var shakeOffsetX = 0f
    private var shakeOffsetY = 0f

    fun snapshot(): GameEffectsSnapshot = GameEffectsSnapshot(
        particles = particles.toList(),
        popups = popups.toList(),
        cannonRecoilOffset = recoilOffset,
        shakeOffsetX = shakeOffsetX,
        shakeOffsetY = shakeOffsetY
    )

    fun clear() {
        particles.clear()
        popups.clear()
        recoilOffset = 0f
        recoilVelocity = 0f
        shakeIntensity = 0f
        shakeOffsetX = 0f
        shakeOffsetY = 0f
    }

    /**
     * Triggers a subtle downward recoil kick on the cannon when firing.
     */
    fun triggerCannonRecoil(kickImpulse: Float = 180f) {
        recoilVelocity = kickImpulse
    }

    /**
     * Triggers micro screen-shake (e.g., on big chain-reaction pops or drops).
     */
    fun triggerScreenShake(intensity: Float) {
        if (intensity > shakeIntensity) {
            shakeIntensity = intensity.coerceAtMost(MAX_SHAKE_INTENSITY)
        }
    }

    /**
     * Spawns a radial burst of expanding circles/sparks around [origin].
     */
    fun spawnPopBurst(
        origin: Offset,
        colorArgb: Long,
        count: Int = 12,
        speedMultiplier: Float = 1f
    ) {
        for (i in 0 until count) {
            val angle = (2.0 * PI * i / count) + (random.nextFloat() - 0.5f) * 0.45
            val speed = (95f + random.nextFloat() * 145f) * speedMultiplier
            val maxLife = 0.34f + random.nextFloat() * 0.24f
            particles.add(
                PopParticle(
                    x = origin.x,
                    y = origin.y,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat(),
                    radius = 3.2f + random.nextFloat() * 4.2f,
                    colorArgb = colorArgb,
                    alpha = 1f,
                    life = 0f,
                    maxLife = maxLife
                )
            )
        }
    }

    /**
     * Spawns an upward-drifting floating score label.
     */
    fun spawnScorePopup(
        text: String,
        origin: Offset,
        isBonus: Boolean = false
    ) {
        popups.add(
            FloatingScorePopup(
                id = nextPopupId++,
                text = text,
                x = origin.x,
                y = origin.y,
                vy = if (isBonus) -78f else -62f,
                alpha = 1f,
                scale = if (isBonus) 1.15f else 1.0f,
                isBonus = isBonus,
                life = 0f,
                maxLife = if (isBonus) 1.15f else 0.85f
            )
        )
    }

    /**
     * Translates a resolved engine shot into bursts, floating score popups, and screen shake.
     */
    fun onShotResolved(
        event: ShotResolutionEvent,
        cellToWorld: (HexCoord) -> Offset,
        primaryBurstArgb: Long,
        bonusBurstArgb: Long,
        formatNumber: (Int) -> String = { it.toString() }
    ) {
        when (event) {
            is ShotResolutionEvent.ValidMatch -> {
                val burstCount = if (event.powerUpUsed == PowerUpType.PRIME_BOMB) 18 else 12
                for (coord in event.poppedCoords) {
                    spawnPopBurst(
                        origin = cellToWorld(coord),
                        colorArgb = primaryBurstArgb,
                        count = burstCount
                    )
                }

                val hitPos = cellToWorld(event.hitCoord)
                val basePoints = event.pointsAwarded - event.detachedBubbles.sumBy { it.bonusPoints }
                val scoreLabel = if (event.comboCount > 1) {
                    "+${formatNumber(basePoints)}  x${formatNumber(event.comboCount)}"
                } else {
                    "+${formatNumber(basePoints)}"
                }
                spawnScorePopup(scoreLabel, hitPos, isBonus = false)

                if (event.detachedBubbles.isNotEmpty()) {
                    val dropTotal = event.detachedBubbles.sumBy { it.bonusPoints }
                    val anchorDropPos = event.detachedBubbles.first().position
                    for (fb in event.detachedBubbles) {
                        spawnPopBurst(
                            origin = fb.position,
                            colorArgb = bonusBurstArgb,
                            count = 8,
                            speedMultiplier = 0.85f
                        )
                    }
                    spawnScorePopup(
                        text = "DROP BONUS +${formatNumber(dropTotal)}!",
                        origin = Offset(anchorDropPos.x, anchorDropPos.y - 18f),
                        isBonus = true
                    )
                }

                val totalCleared = event.poppedCoords.size + event.detachedBubbles.size
                if (totalCleared >= 3 || event.powerUpUsed != null) {
                    val intensity = (3.5f + totalCleared * 1.1f).coerceAtMost(MAX_SHAKE_INTENSITY)
                    triggerScreenShake(intensity)
                }
            }

            is ShotResolutionEvent.InvalidMatch -> {
                // Subtle micro thud shake on blocker snap
                triggerScreenShake(2.2f)
            }

            is ShotResolutionEvent.CeilingSnap -> {
                // No burst needed
            }
        }
    }

    /**
     * Advances all particles, popups, recoil spring, and screen-shake decay by [deltaSeconds].
     */
    fun step(deltaSeconds: Float) {
        val dt = deltaSeconds.coerceIn(0f, 0.05f)
        if (dt <= 0f) return

        // 1. Update particles
        var i = particles.lastIndex
        while (i >= 0) {
            val p = particles[i]
            val newLife = p.life + dt
            if (newLife >= p.maxLife) {
                particles.removeAt(i)
            } else {
                val progress = (newLife / p.maxLife).coerceIn(0f, 1f)
                val drag = exp((-3.2f * dt).toDouble()).toFloat()
                val newVx = p.vx * drag
                val newVy = p.vy * drag + PARTICLE_GRAVITY * dt
                particles[i] = p.copy(
                    x = p.x + newVx * dt,
                    y = p.y + newVy * dt,
                    vx = newVx,
                    vy = newVy,
                    radius = p.radius * (1f + 0.35f * dt),
                    alpha = (1f - progress) * (1f - progress),
                    life = newLife
                )
            }
            i--
        }

        // 2. Update floating score popups
        var j = popups.lastIndex
        while (j >= 0) {
            val pop = popups[j]
            val newLife = pop.life + dt
            if (newLife >= pop.maxLife) {
                popups.removeAt(j)
            } else {
                val progress = (newLife / pop.maxLife).coerceIn(0f, 1f)
                val fadeAlpha = if (progress < 0.6f) 1f else 1f - ((progress - 0.6f) / 0.4f)
                popups[j] = pop.copy(
                    y = pop.y + pop.vy * dt,
                    alpha = fadeAlpha.coerceIn(0f, 1f),
                    life = newLife
                )
            }
            j--
        }

        // 3. Update damped spring for cannon recoil
        if (kotlin.math.abs(recoilOffset) > 0.05f || kotlin.math.abs(recoilVelocity) > 0.05f) {
            val springForce = -RECOIL_STIFFNESS * recoilOffset - RECOIL_DAMPING * recoilVelocity
            recoilVelocity += springForce * dt
            recoilOffset += recoilVelocity * dt
        } else {
            recoilOffset = 0f
            recoilVelocity = 0f
        }

        // 4. Update screen-shake with exponential decay
        if (shakeIntensity > 0.1f) {
            shakeIntensity *= exp((-SHAKE_DECAY * dt).toDouble()).toFloat()
            val angle = random.nextFloat() * 2f * PI.toFloat()
            shakeOffsetX = cos(angle) * shakeIntensity
            shakeOffsetY = sin(angle) * shakeIntensity
        } else {
            shakeIntensity = 0f
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    companion object {
        private const val PARTICLE_GRAVITY = 260f
        private const val RECOIL_STIFFNESS = 320f
        private const val RECOIL_DAMPING = 22f
        private const val SHAKE_DECAY = 14f
        private const val MAX_SHAKE_INTENSITY = 10f
    }
}

/**
 * Formats bubble labels and HUD numbers according to GanitSetu's tier convention:
 * - Foundational tier displays Bengali numerals (০–৯) when Bengali numerals are active.
 * - High School, Undergraduate, and Research PhD always keep standard ASCII 0–9 and math symbols.
 *
 * Compatible with GanitSetu's `formatNumberForTier` helper (can be delegated directly at call site).
 */
fun formatBubbleLabelForTier(
    text: String,
    tier: AcademicTier,
    useBengaliNumeralsInFoundational: Boolean
): String {
    if (tier != AcademicTier.FOUNDATIONAL || !useBengaliNumeralsInFoundational) {
        return text
    }
    val sb = StringBuilder(text.length)
    for (ch in text) {
        sb.append(
            when (ch) {
                '0' -> '০'
                '1' -> '১'
                '2' -> '২'
                '3' -> '৩'
                '4' -> '৪'
                '5' -> '৫'
                '6' -> '৬'
                '7' -> '৭'
                '8' -> '৮'
                '9' -> '৯'
                else -> ch
            }
        )
    }
    return sb.toString()
}
