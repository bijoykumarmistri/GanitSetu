package com.ganitsetu.app.game.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Lightweight pure-Kotlin 2D coordinate vector (zero Android/Compose dependency).
 * Maps 1-to-1 to Compose's androidx.compose.ui.geometry.Offset(x, y) in the UI layer.
 */
data class Offset(val x: Float, val y: Float) {
    operator fun plus(other: Offset): Offset = Offset(x + other.x, y + other.y)
    operator fun minus(other: Offset): Offset = Offset(x - other.x, y - other.y)
    operator fun times(scalar: Float): Offset = Offset(x * scalar, y * scalar)

    fun length(): Float = hypot(x.toDouble(), y.toDouble()).toFloat()

    fun distanceTo(other: Offset): Float = (this - other).length()

    fun normalized(): Offset {
        val len = length()
        return if (len > 1e-6f) Offset(x / len, y / len) else Offset(0f, -1f)
    }
}

/**
 * Odd-r offset hexagonal grid coordinate.
 * Odd rows (row % 2 != 0) are shifted right by bubbleRadius.
 */
data class HexCoord(val row: Int, val col: Int)

/**
 * Returns all valid 6-connected hex neighbors of [coord] in an odd-r offset grid.
 */
fun hexNeighbors(coord: HexCoord, columns: Int, maxRow: Int = Int.MAX_VALUE): List<HexCoord> {
    val isOdd = (coord.row and 1) == 1
    val offsets = if (isOdd) {
        arrayOf(
            intArrayOf(0, -1), intArrayOf(0, 1),
            intArrayOf(-1, 0), intArrayOf(-1, 1),
            intArrayOf(1, 0), intArrayOf(1, 1)
        )
    } else {
        arrayOf(
            intArrayOf(0, -1), intArrayOf(0, 1),
            intArrayOf(-1, -1), intArrayOf(-1, 0),
            intArrayOf(1, -1), intArrayOf(1, 0)
        )
    }

    val result = ArrayList<HexCoord>(6)
    for (d in offsets) {
        val r = coord.row + d[0]
        val c = coord.col + d[1]
        if (r < 0 || r > maxRow) continue
        val colsInRow = if ((r and 1) == 0) columns else columns - 1
        if (c in 0 until colsInRow) {
            result.add(HexCoord(r, c))
        }
    }
    return result
}

enum class GameState {
    PLAYING,
    PAUSED,
    WON,
    LOST
}

enum class GameMode {
    CLASSIC,
    ENDLESS
}

enum class Difficulty(val shotsPerDrop: Int) {
    EASY(6),
    MEDIUM(5),
    HARD(4)
}

enum class PowerUpType {
    PRIME_BOMB,
    SIGN_FLIP,
    FACTOR_RAY
}

/**
 * Recorded whenever the player shoots an invalid match (Anti-Guessing telemetry).
 * Can be persisted directly into GanitSetu's Room MisconceptionLogEntity.
 */
data class MissedMathPair(
    val cannonLabel: String,
    val hitLabel: String,
    val ruleTag: String
)

/**
 * An in-flight projectile fired from the cannon.
 */
data class ProjectileBubble(
    val content: BubbleContent,
    val position: Offset,
    val velocity: Offset,
    val armedPowerUp: PowerUpType? = null
)

/**
 * A disconnected bubble falling under gravity for bonus points after its anchor pops.
 */
data class FallingBubble(
    val content: BubbleContent,
    val position: Offset,
    val velocity: Offset,
    val bonusPoints: Int
)

/**
 * Summary of the most recent shot resolution for UI animations, haptics, and telemetry.
 */
sealed class ShotResolutionEvent {
    data class ValidMatch(
        val hitCoord: HexCoord,
        val poppedCoords: List<HexCoord>,
        val detachedBubbles: List<FallingBubble>,
        val pointsAwarded: Int,
        val comboCount: Int,
        val powerUpUsed: PowerUpType? = null
    ) : ShotResolutionEvent()

    data class InvalidMatch(
        val snappedCoord: HexCoord,
        val missedPair: MissedMathPair
    ) : ShotResolutionEvent()

    data class CeilingSnap(
        val snappedCoord: HexCoord
    ) : ShotResolutionEvent()
}

/**
 * Immutable geometry and physics configuration for the Bubble Shooter board.
 */
data class BoardConfig(
    val columns: Int = DEFAULT_COLUMNS,
    val bubbleRadius: Float = DEFAULT_BUBBLE_RADIUS,
    val maxVisibleRows: Int = 11,
    val projectileSpeed: Float = 960f,
    val gravity: Float = 1400f,
    val collisionRadiusFactor: Float = 0.94f,
    val shotsPerDrop: Int = Difficulty.EASY.shotsPerDrop,
    val mode: GameMode = GameMode.CLASSIC,
    val endlessTargetScore: Int? = null,
    val streakEnergyPerPowerUp: Int = 100
) {
    val bubbleDiameter: Float get() = bubbleRadius * 2f
    val boardWidth: Float get() = columns * bubbleDiameter
    val rowHeight: Float get() = bubbleRadius * sqrt(3f)
    val topPadding: Float get() = bubbleRadius
    val dangerLineY: Float get() = topPadding + (maxVisibleRows - 1) * rowHeight + bubbleRadius
    val cannonPosition: Offset get() = Offset(boardWidth / 2f, dangerLineY + bubbleRadius * 2.5f)

    companion object {
        const val DEFAULT_COLUMNS = 8
        const val DEFAULT_BUBBLE_RADIUS = 24f
    }
}

/**
 * Read-only snapshot of the engine state suitable for Jetpack Compose StateFlow rendering.
 */
data class GameSnapshot(
    val grid: Map<HexCoord, BubbleContent>,
    val activeCannonBubble: BubbleContent?,
    val nextCannonBubble: BubbleContent?,
    val activeProjectile: ProjectileBubble?,
    val fallingBubbles: List<FallingBubble>,
    val currentRule: GameRule,
    val academicTier: AcademicTier,
    val gameState: GameState,
    val score: Int,
    val comboCount: Int,
    val streakEnergy: Int,
    val shotsSinceCeilingDrop: Int,
    val ceilingDropCount: Int,
    val armedPowerUp: PowerUpType?,
    val powerUpInventory: Map<PowerUpType, Int>,
    val missedMathPairs: List<MissedMathPair>,
    val lastShotEvent: ShotResolutionEvent?
)

/**
 * Pure-Kotlin offset hex-grid Bubble Shooter engine for Sankhya Pop (সংখ্যা পপ).
 *
 * Uses fixed-timestep physics clamping so 60Hz and 120Hz displays execute identical steps.
 */
class BubbleShooterEngine(
    val config: BoardConfig = BoardConfig(),
    val academicTier: AcademicTier = AcademicTier.FOUNDATIONAL,
    initialRule: GameRule? = null,
    private val levelGenerator: LevelGenerator = LevelGenerator(),
    private val random: Random = Random.Default,
    customInitialGrid: Map<HexCoord, BubbleContent>? = null,
    customCannonBubble: BubbleContent? = null,
    customNextBubble: BubbleContent? = null
) {
    private val grid: LinkedHashMap<HexCoord, BubbleContent> = LinkedHashMap()
    private val falling: MutableList<FallingBubble> = mutableListOf()
    private val missedPairs: MutableList<MissedMathPair> = mutableListOf()
    private val powerUps: MutableMap<PowerUpType, Int> = mutableMapOf(
        PowerUpType.PRIME_BOMB to 0,
        PowerUpType.SIGN_FLIP to 0,
        PowerUpType.FACTOR_RAY to 0
    )

    var currentRule: GameRule
        private set

    var activeCannonBubble: BubbleContent? = null
        private set

    var nextCannonBubble: BubbleContent? = null
        private set

    var activeProjectile: ProjectileBubble? = null
        private set

    var gameState: GameState = GameState.PLAYING
        private set

    var score: Int = 0
        private set

    var comboCount: Int = 0
        private set

    var streakEnergy: Int = 0
        private set

    var shotsSinceCeilingDrop: Int = 0
        private set

    var ceilingDropCount: Int = 0
        private set

    var armedPowerUp: PowerUpType? = null
        private set

    var lastShotEvent: ShotResolutionEvent? = null
        private set

    private var physicsAccumulator: Float = 0f

    init {
        if (customInitialGrid != null) {
            currentRule = initialRule ?: levelGenerator.defaultRuleForTier(academicTier)
            grid.putAll(customInitialGrid)
            val reachable = levelGenerator.findReachableBubbles(grid, config.columns)
            activeCannonBubble = customCannonBubble ?: if (reachable.isNotEmpty()) {
                levelGenerator.generateSolvableCannonBubble(reachable, currentRule, academicTier)
            } else {
                null
            }
            nextCannonBubble = customNextBubble ?: if (reachable.isNotEmpty()) {
                levelGenerator.generateSolvableCannonBubble(reachable, currentRule, academicTier)
            } else {
                null
            }
            if (grid.isEmpty() && config.mode == GameMode.CLASSIC) {
                gameState = GameState.WON
            }
        } else {
            val generated = levelGenerator.generateLevel(
                tier = academicTier,
                columns = config.columns,
                initialRows = 5,
                ruleOverride = initialRule
            )
            currentRule = generated.rule
            grid.putAll(generated.initialGrid)
            activeCannonBubble = customCannonBubble ?: generated.initialCannonBubble
            nextCannonBubble = customNextBubble ?: generated.nextCannonBubble
        }
    }

    // -------------------------------------------------------------------------
    // Public Read API
    // -------------------------------------------------------------------------

    fun getGrid(): Map<HexCoord, BubbleContent> = LinkedHashMap(grid)

    fun getFallingBubbles(): List<FallingBubble> = falling.toList()

    fun getMissedMathPairs(): List<MissedMathPair> = missedPairs.toList()

    fun getPowerUpCount(type: PowerUpType): Int = powerUps[type] ?: 0

    fun snapshot(): GameSnapshot = GameSnapshot(
        grid = getGrid(),
        activeCannonBubble = activeCannonBubble,
        nextCannonBubble = nextCannonBubble,
        activeProjectile = activeProjectile,
        fallingBubbles = getFallingBubbles(),
        currentRule = currentRule,
        academicTier = academicTier,
        gameState = gameState,
        score = score,
        comboCount = comboCount,
        streakEnergy = streakEnergy,
        shotsSinceCeilingDrop = shotsSinceCeilingDrop,
        ceilingDropCount = ceilingDropCount,
        armedPowerUp = armedPowerUp,
        powerUpInventory = LinkedHashMap(powerUps),
        missedMathPairs = getMissedMathPairs(),
        lastShotEvent = lastShotEvent
    )

    // -------------------------------------------------------------------------
    // Hex-Grid Coordinate Conversions
    // -------------------------------------------------------------------------

    /**
     * Converts an offset hex cell (row, col) to world-space center coordinates.
     * Odd rows are shifted right by bubbleRadius.
     */
    fun cellToWorld(coord: HexCoord): Offset {
        val xOffset = if ((coord.row and 1) == 1) config.bubbleRadius else 0f
        val x = config.bubbleRadius + coord.col * config.bubbleDiameter + xOffset
        val y = config.topPadding + (coord.row + ceilingDropCount) * config.rowHeight
        return Offset(x, y)
    }

    /**
     * Current Y coordinate of the ceiling line (shifts down by rowHeight on each ceiling drop).
     */
    fun currentCeilingY(): Float = config.topPadding + ceilingDropCount * config.rowHeight

    /**
     * Returns the number of columns in the given row (odd rows have columns - 1).
     */
    fun columnsForRow(row: Int): Int = if ((row and 1) == 0) config.columns else config.columns - 1

    /**
     * Finds the nearest unoccupied hex cell to [worldPos], optionally preferring neighbors of [anchor].
     */
    fun findNearestEmptyCell(worldPos: Offset, anchor: HexCoord? = null): HexCoord {
        if (anchor != null) {
            val emptyNeighbors = hexNeighbors(anchor, config.columns).filter { !grid.containsKey(it) }
            if (emptyNeighbors.isNotEmpty()) {
                return emptyNeighbors.minBy { cellToWorld(it).distanceTo(worldPos) }!!
            }
        }

        val approxRow = ((worldPos.y - currentCeilingY()) / config.rowHeight).roundToInt().coerceAtLeast(0)
        var bestCoord: HexCoord? = null
        var bestDist = Float.POSITIVE_INFINITY

        val minRow = (approxRow - 2).coerceAtLeast(0)
        val maxRow = approxRow + 3
        for (r in minRow..maxRow) {
            val cols = columnsForRow(r)
            for (c in 0 until cols) {
                val candidate = HexCoord(r, c)
                if (grid.containsKey(candidate)) continue
                val dist = cellToWorld(candidate).distanceTo(worldPos)
                if (dist < bestDist) {
                    bestDist = dist
                    bestCoord = candidate
                }
            }
        }
        return bestCoord ?: HexCoord(0, 0)
    }

    // -------------------------------------------------------------------------
    // Wall-Bounce Raycasting
    // -------------------------------------------------------------------------

    /**
     * Computes the aim trajectory polyline from the cannon through wall bounces
     * until the first grid bubble or ceiling collision point.
     *
     * @param aimAngleRadians angle in radians where -PI/2 is straight up (standard screen coords:
     *                        +x right, +y down). Also accepts positive upward angles in (0, PI)
     *                        by automatically treating dy = -abs(sin(angle)).
     * @param maxBounces maximum number of side-wall reflections to trace.
     */
    fun computeAimTrajectory(
        aimAngleRadians: Float,
        maxBounces: Int = 2
    ): List<Offset> {
        val dir = normalizedAimDirection(aimAngleRadians)
        val points = mutableListOf(config.cannonPosition)

        var origin = config.cannonPosition
        var vx = dir.x
        var vy = dir.y

        val minX = config.bubbleRadius
        val maxX = config.boardWidth - config.bubbleRadius
        val ceilingY = currentCeilingY()
        val hitRadius = config.bubbleDiameter * config.collisionRadiusFactor

        for (segment in 0..maxBounces) {
            // 1. Distance to side wall
            val tWall = when {
                vx < -1e-5f -> (minX - origin.x) / vx
                vx > 1e-5f -> (maxX - origin.x) / vx
                else -> Float.POSITIVE_INFINITY
            }

            // 2. Distance to ceiling
            val tCeiling = if (vy < -1e-5f) {
                (ceilingY - origin.y) / vy
            } else {
                Float.POSITIVE_INFINITY
            }

            // 3. Distance to nearest grid bubble along this ray segment
            var tBubble = Float.POSITIVE_INFINITY
            for (coord in grid.keys) {
                val center = cellToWorld(coord)
                val hitT = rayCircleIntersection(origin, Offset(vx, vy), center, hitRadius)
                if (hitT != null && hitT < tBubble) {
                    tBubble = hitT
                }
            }

            val tMin = min(tBubble, min(tWall, tCeiling))
            if (!tMin.isFinite() || tMin < 0f) break

            val hitPoint = Offset(origin.x + vx * tMin, origin.y + vy * tMin)
            points.add(hitPoint)

            // Stop if we hit a bubble or the ceiling.
            if (tBubble <= tWall && tBubble <= tCeiling) {
                break
            }
            if (tCeiling <= tWall) {
                break
            }

            // Otherwise, reflect off the side wall and continue.
            origin = Offset(hitPoint.x.coerceIn(minX, maxX), hitPoint.y)
            vx = -vx
        }

        return points
    }

    /**
     * Convenience overload computing aim trajectory toward a pointer/touch [targetPoint].
     */
    fun computeAimTrajectoryTo(targetPoint: Offset, maxBounces: Int = 2): List<Offset> {
        val delta = targetPoint - config.cannonPosition
        val angle = kotlin.math.atan2(delta.y.toDouble(), delta.x.toDouble()).toFloat()
        return computeAimTrajectory(angle, maxBounces)
    }

    // -------------------------------------------------------------------------
    // Controls: Fire, Swap, Power-Ups, Pause/Resume
    // -------------------------------------------------------------------------

    /**
     * Fires the active cannon bubble along [aimAngleRadians].
     * Returns true if a projectile was launched.
     */
    fun fireCannon(aimAngleRadians: Float): Boolean {
        if (gameState != GameState.PLAYING) return false
        if (activeProjectile != null) return false
        val bubble = activeCannonBubble ?: return false

        val dir = normalizedAimDirection(aimAngleRadians)
        val powerUpToFire = armedPowerUp
        armedPowerUp = null

        activeProjectile = ProjectileBubble(
            content = bubble,
            position = config.cannonPosition,
            velocity = dir * config.projectileSpeed,
            armedPowerUp = powerUpToFire
        )
        return true
    }

    /**
     * Swaps the active cannon bubble with the preview next bubble.
     */
    fun swapCannonBubble(): Boolean {
        if (gameState != GameState.PLAYING) return false
        if (activeProjectile != null) return false
        val current = activeCannonBubble ?: return false
        val next = nextCannonBubble ?: return false
        activeCannonBubble = next
        nextCannonBubble = current
        return true
    }

    /**
     * Grants [count] charges of [type] (used when streak thresholds are reached or in tests).
     */
    fun grantPowerUp(type: PowerUpType, count: Int = 1) {
        if (count <= 0) return
        powerUps[type] = (powerUps[type] ?: 0) + count
    }

    /**
     * Activates one of the 3 earned power-ups:
     * - PRIME_BOMB: arms the next shot to detonate a 1-ring hex blast on impact.
     * - SIGN_FLIP: immediately flips the mathematical sign of the active cannon bubble.
     * - FACTOR_RAY: arms the next shot to pierce through and pop matching-factor bubbles along the ray.
     */
    fun activatePowerUp(type: PowerUpType): Boolean {
        if (gameState != GameState.PLAYING) return false
        if (activeProjectile != null) return false
        val available = powerUps[type] ?: 0
        if (available <= 0) return false

        return when (type) {
            PowerUpType.SIGN_FLIP -> {
                val current = activeCannonBubble ?: return false
                activeCannonBubble = MathRuleEngine.flipSign(current)
                powerUps[type] = available - 1
                true
            }

            PowerUpType.PRIME_BOMB,
            PowerUpType.FACTOR_RAY -> {
                if (armedPowerUp == type) return false
                armedPowerUp = type
                powerUps[type] = available - 1
                true
            }
        }
    }

    fun setPaused(paused: Boolean) {
        if (gameState == GameState.WON || gameState == GameState.LOST) return
        gameState = if (paused) GameState.PAUSED else GameState.PLAYING
    }

    // -------------------------------------------------------------------------
    // Fixed-Timestep Physics Loop
    // -------------------------------------------------------------------------

    /**
     * Advances projectile motion and falling bonus bubbles using fixed-timestep clamping
     * (120Hz internal step) so 60Hz and 120Hz displays behave identically.
     */
    fun stepPhysics(deltaSeconds: Float) {
        if (gameState != GameState.PLAYING) return
        if (deltaSeconds <= 0f) return

        val clampedDelta = deltaSeconds.coerceAtMost(MAX_DELTA_CLAMP)
        physicsAccumulator += clampedDelta

        while (physicsAccumulator + EPSILON_TIME >= FIXED_TIMESTEP) {
            physicsAccumulator = (physicsAccumulator - FIXED_TIMESTEP).coerceAtLeast(0f)
            stepFixed(FIXED_TIMESTEP)
            if (gameState != GameState.PLAYING) {
                physicsAccumulator = 0f
                break
            }
        }
    }

    private fun stepFixed(dt: Float) {
        // 1. Update falling bonus bubbles
        val despawnY = config.cannonPosition.y + config.bubbleRadius * 4f
        val iter = falling.iterator()
        while (iter.hasNext()) {
            val fb = iter.next()
            val newVy = fb.velocity.y + config.gravity * dt
            val newPos = Offset(fb.position.x + fb.velocity.x * dt, fb.position.y + newVy * dt)
            if (newPos.y > despawnY) {
                iter.remove()
            } else {
                val idx = falling.indexOf(fb)
                if (idx >= 0) {
                    falling[idx] = fb.copy(position = newPos, velocity = Offset(fb.velocity.x, newVy))
                }
            }
        }

        // 2. Update active projectile
        val proj = activeProjectile ?: return
        val minX = config.bubbleRadius
        val maxX = config.boardWidth - config.bubbleRadius
        val ceilingY = currentCeilingY()

        var nextX = proj.position.x + proj.velocity.x * dt
        var nextY = proj.position.y + proj.velocity.y * dt
        var nextVx = proj.velocity.x
        val nextVy = proj.velocity.y

        // Side-wall reflection
        if (nextX < minX) {
            nextX = minX + (minX - nextX)
            nextVx = abs(nextVx)
        } else if (nextX > maxX) {
            nextX = maxX - (nextX - maxX)
            nextVx = -abs(nextVx)
        }

        val moved = proj.copy(
            position = Offset(nextX, nextY),
            velocity = Offset(nextVx, nextVy)
        )

        // Check FACTOR_RAY piercing mode before standard single-bubble impact
        if (moved.armedPowerUp == PowerUpType.FACTOR_RAY) {
            val hitCoord = findCollidingGridCell(moved.position)
            if (hitCoord != null) {
                resolveFactorRayHit(moved, hitCoord)
                return
            }
            if (moved.position.y <= ceilingY) {
                activeProjectile = null
                finishTurn()
                return
            }
            activeProjectile = moved
            return
        }

        // Standard / PRIME_BOMB collision detection
        val hitCoord = findCollidingGridCell(moved.position)
        if (hitCoord != null) {
            activeProjectile = null
            resolveBubbleCollision(moved, hitCoord)
            return
        }

        // Ceiling collision
        if (moved.position.y <= ceilingY) {
            activeProjectile = null
            val snapped = findNearestEmptyCell(Offset(moved.position.x, ceilingY), anchor = null)
            grid[snapped] = moved.content
            comboCount = 0
            lastShotEvent = ShotResolutionEvent.CeilingSnap(snapped)
            finishTurn()
            return
        }

        activeProjectile = moved
    }

    // -------------------------------------------------------------------------
    // Collision Resolution & BFS Floating-Bubble Detachment
    // -------------------------------------------------------------------------

    private fun resolveBubbleCollision(projectile: ProjectileBubble, hitCoord: HexCoord) {
        val hitBubble = grid[hitCoord] ?: return

        // PRIME_BOMB: detonates hit cell + all 6 hex neighbors regardless of rule
        if (projectile.armedPowerUp == PowerUpType.PRIME_BOMB) {
            val blastCoords = mutableListOf(hitCoord)
            for (neighbor in hexNeighbors(hitCoord, config.columns)) {
                if (grid.containsKey(neighbor)) {
                    blastCoords.add(neighbor)
                }
            }
            for (coord in blastCoords) {
                grid.remove(coord)
            }
            val detached = detachFloatingBubbles()
            comboCount += 1
            val points = computeScore(blastCoords.size, detached.size, comboCount)
            score += points
            awardStreakEnergy(blastCoords.size, detached.size)
            lastShotEvent = ShotResolutionEvent.ValidMatch(
                hitCoord = hitCoord,
                poppedCoords = blastCoords,
                detachedBubbles = detached,
                pointsAwarded = points,
                comboCount = comboCount,
                powerUpUsed = PowerUpType.PRIME_BOMB
            )
            finishTurn()
            return
        }

        // Standard math rule check
        val isMatch = MathRuleEngine.isValidMatch(projectile.content, hitBubble, currentRule)
        if (isMatch) {
            // Collect hit bubble + any connected adjacent bubbles that also satisfy the rule
            val poppedCoords = collectChainMatches(hitCoord, projectile.content)
            for (coord in poppedCoords) {
                grid.remove(coord)
            }

            // BFS flood-fill from row == 0 to detach unanchored floating bubbles
            val detached = detachFloatingBubbles()

            comboCount += 1
            val points = computeScore(poppedCoords.size, detached.size, comboCount)
            score += points
            awardStreakEnergy(poppedCoords.size, detached.size)

            lastShotEvent = ShotResolutionEvent.ValidMatch(
                hitCoord = hitCoord,
                poppedCoords = poppedCoords,
                detachedBubbles = detached,
                pointsAwarded = points,
                comboCount = comboCount,
                powerUpUsed = null
            )
            finishTurn()
        } else {
            // Anti-Guessing: snap into nearest empty hex cell as blocker
            val snappedCoord = findNearestEmptyCell(projectile.position, anchor = hitCoord)
            grid[snappedCoord] = projectile.content
            comboCount = 0

            val missed = MissedMathPair(
                cannonLabel = projectile.content.displayLabel,
                hitLabel = hitBubble.displayLabel,
                ruleTag = currentRule.ruleTag
            )
            missedPairs.add(missed)
            lastShotEvent = ShotResolutionEvent.InvalidMatch(
                snappedCoord = snappedCoord,
                missedPair = missed
            )
            finishTurn()
        }
    }

    private fun resolveFactorRayHit(projectile: ProjectileBubble, firstHit: HexCoord) {
        val poppedCoords = mutableListOf<HexCoord>()
        val rayDir = projectile.velocity.normalized()
        val hitRadius = config.bubbleDiameter * config.collisionRadiusFactor

        // Find all bubbles along the ray from projectile position to the ceiling/wall
        val candidates = grid.keys.toList()
        val cannonNum = projectile.content.numericValue?.roundToInt()

        for (coord in candidates) {
            val bubble = grid[coord] ?: continue
            val center = cellToWorld(coord)
            val onRay = coord == firstHit ||
                rayCircleIntersection(projectile.position, rayDir, center, hitRadius) != null
            if (!onRay) continue

            val sharesFactorOrMatches = when {
                coord == firstHit -> true
                MathRuleEngine.isValidMatch(projectile.content, bubble, currentRule) -> true
                cannonNum != null && bubble.numericValue != null -> {
                    val bNum = bubble.numericValue.roundToInt()
                    gcd(abs(cannonNum), abs(bNum)) > 1
                }
                else -> true
            }
            if (sharesFactorOrMatches) {
                poppedCoords.add(coord)
            }
        }

        for (coord in poppedCoords) {
            grid.remove(coord)
        }

        activeProjectile = null
        val detached = detachFloatingBubbles()
        comboCount += 1
        val points = computeScore(poppedCoords.size, detached.size, comboCount)
        score += points
        awardStreakEnergy(poppedCoords.size, detached.size)

        lastShotEvent = ShotResolutionEvent.ValidMatch(
            hitCoord = firstHit,
            poppedCoords = poppedCoords,
            detachedBubbles = detached,
            pointsAwarded = points,
            comboCount = comboCount,
            powerUpUsed = PowerUpType.FACTOR_RAY
        )
        finishTurn()
    }

    /**
     * BFS starting at [startCoord] to collect the hit bubble and any connected adjacent bubbles
     * that also satisfy the active [currentRule] against [cannonBubble].
     */
    private fun collectChainMatches(
        startCoord: HexCoord,
        cannonBubble: BubbleContent
    ): List<HexCoord> {
        val visited = LinkedHashSet<HexCoord>()
        val queue = java.util.ArrayDeque<HexCoord>()
        visited.add(startCoord)
        queue.addLast(startCoord)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (neighbor in hexNeighbors(current, config.columns)) {
                if (visited.contains(neighbor)) continue
                val neighborContent = grid[neighbor] ?: continue
                if (MathRuleEngine.isValidMatch(cannonBubble, neighborContent, currentRule)) {
                    visited.add(neighbor)
                    queue.addLast(neighbor)
                }
            }
        }
        return visited.toList()
    }

    /**
     * Runs a BFS flood-fill starting from all occupied cells in `row == 0`.
     * Any occupied bubble not reachable from `row == 0` is removed from the grid
     * and converted into a [FallingBubble] for bonus points.
     */
    fun detachFloatingBubbles(): List<FallingBubble> {
        if (grid.isEmpty()) return emptyList()

        val anchored = HashSet<HexCoord>()
        val queue = java.util.ArrayDeque<HexCoord>()

        for (coord in grid.keys) {
            if (coord.row == 0) {
                anchored.add(coord)
                queue.addLast(coord)
            }
        }

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (neighbor in hexNeighbors(current, config.columns)) {
                if (grid.containsKey(neighbor) && anchored.add(neighbor)) {
                    queue.addLast(neighbor)
                }
            }
        }

        val disconnectedCoords = grid.keys.filter { !anchored.contains(it) }
        val newlyDetached = mutableListOf<FallingBubble>()

        for (coord in disconnectedCoords) {
            val content = grid.remove(coord) ?: continue
            val worldPos = cellToWorld(coord)
            val vx = (random.nextFloat() - 0.5f) * 120f
            val vy = -80f - random.nextFloat() * 60f
            val fallingBubble = FallingBubble(
                content = content,
                position = worldPos,
                velocity = Offset(vx, vy),
                bonusPoints = DETACHED_BUBBLE_BONUS
            )
            falling.add(fallingBubble)
            newlyDetached.add(fallingBubble)
        }

        return newlyDetached
    }

    // -------------------------------------------------------------------------
    // Turn Lifecycle, Ceiling Drop, Win/Loss, & Solvability Enforcement
    // -------------------------------------------------------------------------

    private fun finishTurn() {
        // 1. Check Classic / Endless Win Conditions
        if (grid.isEmpty()) {
            gameState = GameState.WON
            activeCannonBubble = null
            nextCannonBubble = null
            return
        }
        if (config.mode == GameMode.ENDLESS &&
            config.endlessTargetScore != null &&
            score >= config.endlessTargetScore
        ) {
            gameState = GameState.WON
            return
        }

        // 2. Turn-based ceiling drop counter
        shotsSinceCeilingDrop += 1
        if (shotsSinceCeilingDrop >= config.shotsPerDrop) {
            shotsSinceCeilingDrop = 0
            ceilingDropCount += 1
        }

        // 3. Check danger line crossing -> GameState.LOST
        if (hasBubbleCrossedDangerLine()) {
            gameState = GameState.LOST
            return
        }

        // 4. Advance cannon queue while strictly guaranteeing solvability
        val reachable = levelGenerator.findReachableBubbles(grid, config.columns)
        val candidateActive = nextCannonBubble
        activeCannonBubble = if (
            candidateActive != null &&
            reachable.any { MathRuleEngine.isValidMatch(candidateActive, it, currentRule) }
        ) {
            candidateActive
        } else {
            levelGenerator.generateSolvableCannonBubble(reachable, currentRule, academicTier)
        }
        nextCannonBubble = levelGenerator.generateSolvableCannonBubble(reachable, currentRule, academicTier)
    }

    fun hasBubbleCrossedDangerLine(): Boolean {
        for (coord in grid.keys) {
            val center = cellToWorld(coord)
            if (center.y + config.bubbleRadius >= config.dangerLineY) {
                return true
            }
        }
        return false
    }

    private fun findCollidingGridCell(position: Offset): HexCoord? {
        val threshold = config.bubbleDiameter * config.collisionRadiusFactor
        var closestCoord: HexCoord? = null
        var closestDist = Float.POSITIVE_INFINITY

        for (coord in grid.keys) {
            val dist = position.distanceTo(cellToWorld(coord))
            if (dist <= threshold && dist < closestDist) {
                closestDist = dist
                closestCoord = coord
            }
        }
        return closestCoord
    }

    private fun computeScore(poppedCount: Int, detachedCount: Int, combo: Int): Int {
        val base = poppedCount * BASE_POP_POINTS * combo.coerceAtLeast(1)
        val bonus = detachedCount * DETACHED_BUBBLE_BONUS
        return base + bonus
    }

    private fun awardStreakEnergy(poppedCount: Int, detachedCount: Int) {
        val gained = poppedCount * 20 + detachedCount * 15 + comboCount * 10
        streakEnergy += gained
        while (streakEnergy >= config.streakEnergyPerPowerUp) {
            streakEnergy -= config.streakEnergyPerPowerUp
            val types = PowerUpType.values()
            val earned = types[random.nextInt(types.size)]
            grantPowerUp(earned, 1)
        }
    }

    private fun normalizedAimDirection(aimAngleRadians: Float): Offset {
        // Clamp angle so projectile always fires upward within [10°, 170°]
        var vx = cos(aimAngleRadians.toDouble()).toFloat()
        var vy = -abs(sin(aimAngleRadians.toDouble())).toFloat()

        val minUpwardSin = sin(MIN_AIM_ELEVATION_RAD).toFloat()
        if (abs(vy) < minUpwardSin) {
            vy = -minUpwardSin
            val signX = if (vx < 0f) -1f else 1f
            vx = signX * cos(MIN_AIM_ELEVATION_RAD).toFloat()
        }
        return Offset(vx, vy).normalized()
    }

    private fun rayCircleIntersection(
        origin: Offset,
        unitDir: Offset,
        center: Offset,
        radius: Float
    ): Float? {
        val ocX = origin.x - center.x
        val ocY = origin.y - center.y
        val b = 2f * (ocX * unitDir.x + ocY * unitDir.y)
        val c = (ocX * ocX + ocY * ocY) - (radius * radius)
        val discriminant = b * b - 4f * c
        if (discriminant < 0f) return null

        val sqrtDisc = sqrt(discriminant)
        val t1 = (-b - sqrtDisc) / 2f
        val t2 = (-b + sqrtDisc) / 2f
        return when {
            t1 > 1e-4f -> t1
            t2 > 1e-4f -> t2
            else -> null
        }
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = a
        var y = b
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return x
    }

    companion object {
        const val FIXED_TIMESTEP: Float = 1f / 120f
        const val MAX_DELTA_CLAMP: Float = 0.05f
        private const val EPSILON_TIME: Float = 1e-6f
        private const val MIN_AIM_ELEVATION_RAD: Double = 10.0 * PI / 180.0
        const val BASE_POP_POINTS: Int = 100
        const val DETACHED_BUBBLE_BONUS: Int = 150
    }
}
