package com.ganitsetu.app.game.car.engine

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-Kotlin fixed-timestep simulation engine for GatiGanit (গতিগণিত).
 *
 * Guarantees identical simulation trajectories across 60Hz and 120Hz displays by clamping
 * incoming frame deltas to [MAX_FRAME_DELTA_SECONDS] (0.05f) and stepping with a fixed
 * internal physics quantum ([FIXED_TIMESTEP_SECONDS] = 1/120s).
 */
class CarGameEngine(
    private val config: CarGameConfig = CarGameConfig(),
    private val generator: CarMathGenerator = CarMathGenerator()
) {

    companion object {
        /** Upper bound on a single step's deltaSeconds to prevent frame-hitch tunneling. */
        const val MAX_FRAME_DELTA_SECONDS = 0.05f

        /** Fixed physics sub-step (120Hz) so 60Hz (2 substeps) and 120Hz (1 substep) match identically. */
        const val FIXED_TIMESTEP_SECONDS = 1f / 120f

        /** Z-coordinate threshold at which a row reaches the player car and is evaluated. */
        const val COLLISION_Z_THRESHOLD = 0.08f

        /** Z-coordinate past the car where resolved rows are removed from state. */
        const val CLEANUP_Z_THRESHOLD = -0.15f

        /** Road speed multiplier while Focus Brake is active (40%). */
        const val FOCUS_BRAKE_SPEED_MULTIPLIER = 0.40f

        /** Focus energy drained per second while Focus Brake is held. */
        const val FOCUS_DRAIN_PER_SECOND = 0.35f

        /** Focus energy restored on each correct gate. */
        const val FOCUS_RECHARGE_ON_CORRECT = 0.20f

        /** Focus energy restored on a successful Route Accumulator toll match. */
        const val FOCUS_RECHARGE_ON_TOLL = 0.35f

        /** Duration of the correction banner after a mistake. */
        const val CORRECTION_BANNER_SECONDS = 1.5f

        /** Duration and speed multiplier for the brief post-miss slowdown. */
        const val MISS_SLOWDOWN_SECONDS = 0.9f
        const val MISS_SLOWDOWN_MULTIPLIER = 0.55f

        /** Adaptive Cruise Control rolling window size and thresholds. */
        const val ROLLING_ACCURACY_WINDOW = 6
        const val LOW_ACCURACY_THRESHOLD = 0.50f
        const val HIGH_ACCURACY_THRESHOLD = 0.85f

        /** Critically-damped spring constants for smooth visualLaneX and chassis tilt. */
        private const val LANE_SPRING_STIFFNESS = 180f
        private val LANE_SPRING_DAMPING = 2f * sqrt(LANE_SPRING_STIFFNESS)
        private const val CHASSIS_TILT_PER_VELOCITY = 4.2f
        private const val MAX_CHASSIS_TILT_DEGREES = 18f

        /** Floating-point epsilon for fixed-timestep accumulation. */
        private const val ACCUMULATOR_EPSILON = 1e-6f
    }

    var state: CarGameState = createInitialState()
        private set

    private var accumulator: Float = 0f
    private var lateralVelocity: Float = 0f
    private var nextRowId: Long = 1L
    private var missSlowdownRemaining: Float = 0f
    private var baseAdaptiveSpeed: Float = config.baseSpeedMetersPerSec
    private var targetAdaptiveSpeed: Float = config.baseSpeedMetersPerSec
    private val recentOutcomes: MutableList<Boolean> = mutableListOf()

    init {
        initializeRowsForMode()
    }

    // -------------------------------------------------------------------------
    // Player Controls
    // -------------------------------------------------------------------------

    fun steerLeft() {
        if (state.phase != CarGamePhase.PLAYING) return
        state = state.copy(currentLane = state.currentLane.moveLeft())
    }

    fun steerRight() {
        if (state.phase != CarGamePhase.PLAYING) return
        state = state.copy(currentLane = state.currentLane.moveRight())
    }

    fun steerToLane(lane: Lane) {
        if (state.phase != CarGamePhase.PLAYING) return
        state = state.copy(currentLane = lane)
    }

    fun setFocusBrake(active: Boolean) {
        if (state.phase != CarGamePhase.PLAYING) return
        val shouldActivate = active && state.focusEnergy > 0f
        state = state.copy(
            isFocusBrakeActive = shouldActivate,
            speed = computeEffectiveSpeed(shouldActivate)
        )
    }

    fun pause() {
        if (state.phase == CarGamePhase.PLAYING) {
            state = state.copy(phase = CarGamePhase.PAUSED)
        }
    }

    fun resume() {
        if (state.phase == CarGamePhase.PAUSED) {
            state = state.copy(phase = CarGamePhase.PLAYING)
        }
    }

    fun reset() {
        accumulator = 0f
        lateralVelocity = 0f
        nextRowId = 1L
        missSlowdownRemaining = 0f
        baseAdaptiveSpeed = config.baseSpeedMetersPerSec
        targetAdaptiveSpeed = config.baseSpeedMetersPerSec
        recentOutcomes.clear()
        state = createInitialState()
        initializeRowsForMode()
    }

    // -------------------------------------------------------------------------
    // Fixed-Timestep Simulation Loop
    // -------------------------------------------------------------------------

    /**
     * Advances the simulation by [deltaSeconds], clamped to [MAX_FRAME_DELTA_SECONDS] (0.05f)
     * and executed in fixed [FIXED_TIMESTEP_SECONDS] substeps.
     */
    fun step(deltaSeconds: Float): CarGameState {
        if (state.phase != CarGamePhase.PLAYING) return state
        val clampedDt = deltaSeconds.coerceIn(0f, MAX_FRAME_DELTA_SECONDS)
        if (clampedDt <= 0f) return state

        accumulator += clampedDt
        while (accumulator + ACCUMULATOR_EPSILON >= FIXED_TIMESTEP_SECONDS) {
            accumulator = (accumulator - FIXED_TIMESTEP_SECONDS).coerceAtLeast(0f)
            stepFixed(FIXED_TIMESTEP_SECONDS)
            if (state.phase != CarGamePhase.PLAYING) {
                accumulator = 0f
                break
            }
        }
        return state
    }

    private fun stepFixed(dt: Float) {
        // 1. Update Focus Brake energy
        var focusBrakeActive = state.isFocusBrakeActive
        var focusEnergy = state.focusEnergy
        if (focusBrakeActive) {
            focusEnergy = (focusEnergy - FOCUS_DRAIN_PER_SECOND * dt).coerceAtLeast(0f)
            if (focusEnergy <= 0f) {
                focusBrakeActive = false
            }
        }

        // 2. Smoothly ease baseAdaptiveSpeed toward targetAdaptiveSpeed (Adaptive Cruise Control)
        val speedDiff = targetAdaptiveSpeed - baseAdaptiveSpeed
        if (abs(speedDiff) > 0.01f) {
            val easeRate = 6.0f * dt // smooth ramp in m/s^2
            baseAdaptiveSpeed = if (abs(speedDiff) <= easeRate) {
                targetAdaptiveSpeed
            } else {
                baseAdaptiveSpeed + if (speedDiff > 0f) easeRate else -easeRate
            }
        }

        // 3. Tick post-miss slowdown timer
        if (missSlowdownRemaining > 0f) {
            missSlowdownRemaining = (missSlowdownRemaining - dt).coerceAtLeast(0f)
        }

        // 4. Compute effective road speed
        val effectiveSpeed = computeEffectiveSpeed(focusBrakeActive)

        // 5. Spring-interpolate visualLaneX and compute chassisTiltDegrees
        val targetX = state.currentLane.targetVisualX
        val displacement = targetX - state.visualLaneX
        val springAccel = displacement * LANE_SPRING_STIFFNESS - lateralVelocity * LANE_SPRING_DAMPING
        lateralVelocity += springAccel * dt
        var newVisualX = (state.visualLaneX + lateralVelocity * dt).coerceIn(-1f, 1f)
        if (abs(targetX - newVisualX) < 0.0005f && abs(lateralVelocity) < 0.005f) {
            newVisualX = targetX
            lateralVelocity = 0f
        }
        val newTilt = (lateralVelocity * CHASSIS_TILT_PER_VELOCITY)
            .coerceIn(-MAX_CHASSIS_TILT_DEGREES, MAX_CHASSIS_TILT_DEGREES)

        // 6. Tick correction banner timer
        val updatedBanner = state.lastCorrectionBanner?.let { banner ->
            val remaining = banner.remainingSeconds - dt
            if (remaining <= 0f) null else banner.copy(remainingSeconds = remaining)
        }

        // 7. Advance distance and all road rows
        val deltaDistance = effectiveSpeed * dt
        val deltaZ = deltaDistance / config.roadLengthMeters

        var currentRows = state.upcomingRows.map { row ->
            row.copy(zPosition = row.zPosition - deltaZ)
        }.toMutableList()

        // Commit motion state before evaluating row collisions
        state = state.copy(
            visualLaneX = newVisualX,
            chassisTiltDegrees = newTilt,
            speed = effectiveSpeed,
            baseAdaptiveSpeed = baseAdaptiveSpeed,
            isFocusBrakeActive = focusBrakeActive,
            focusEnergy = focusEnergy,
            distanceMeters = state.distanceMeters + deltaDistance,
            lastCorrectionBanner = updatedBanner,
            upcomingRows = currentRows
        )

        // 8. Evaluate any unresolved rows crossing zPosition <= COLLISION_Z_THRESHOLD
        var rowsModified = false
        for (i in currentRows.indices) {
            val row = currentRows[i]
            if (!row.resolved && row.zPosition <= COLLISION_Z_THRESHOLD) {
                currentRows[i] = row.copy(resolved = true)
                rowsModified = true
                evaluateRowCollision(row)
                if (state.phase != CarGamePhase.PLAYING) {
                    break
                }
            }
        }

        // Refresh rows list in case evaluateRowCollision appended a new RouteSegment
        if (rowsModified) {
            val resolvedIds = currentRows.filter { it.resolved }.map { it.id }.toSet()
            currentRows = state.upcomingRows.map { r ->
                if (r.id in resolvedIds) r.copy(resolved = true) else r
            }.toMutableList()
        }

        // 9. Remove rows that have scrolled well past the car
        currentRows.removeAll { it.resolved && it.zPosition < CLEANUP_Z_THRESHOLD }

        // 10. Spawn upcoming rows in GATE_RUNNER / ENDLESS_HIGHWAY
        if (state.phase == CarGamePhase.PLAYING && config.mode != CarGameMode.ROUTE_ACCUMULATOR) {
            val furthestZ = findMaxZ(currentRows)
            if (currentRows.isEmpty() || furthestZ <= 1.0f - config.rowSpacingZ) {
                val spawnZ = if (currentRows.isEmpty()) 1.0f else furthestZ + config.rowSpacingZ
                currentRows.add(generator.generateGateRow(nextRowId++, config.tier, spawnZ.coerceAtLeast(1.0f)))
            }
        }

        // 11. Update activePrompt to the nearest unresolved row
        val nextActivePrompt = findNearestUnresolvedRow(currentRows)?.promptText

        state = state.copy(
            upcomingRows = currentRows,
            activePrompt = nextActivePrompt,
            speed = computeEffectiveSpeed(state.isFocusBrakeActive),
            baseAdaptiveSpeed = baseAdaptiveSpeed
        )
    }

    // -------------------------------------------------------------------------
    // Collision Evaluation
    // -------------------------------------------------------------------------

    private fun evaluateRowCollision(row: RoadObstacleRow) {
        when (config.mode) {
            CarGameMode.GATE_RUNNER, CarGameMode.ENDLESS_HIGHWAY -> evaluateGateRunnerRow(row)
            CarGameMode.ROUTE_ACCUMULATOR -> evaluateRouteAccumulatorRow(row)
        }
    }

    private fun evaluateGateRunnerRow(row: RoadObstacleRow) {
        val chosenOption = row.options.firstOrNull { it.lane == state.currentLane } ?: return
        val correctOption = row.options.firstOrNull { it.isCorrect }

        if (chosenOption.isCorrect) {
            val newCombo = state.combo + 1
            val newMaxCombo = maxOf(state.maxCombo, newCombo)
            val points = 100 * newCombo
            val newFocus = (state.focusEnergy + FOCUS_RECHARGE_ON_CORRECT).coerceAtMost(1f)
            val newCleared = state.gatesCleared + 1

            // Slight immediate speed boost on correct gate
            baseAdaptiveSpeed = (baseAdaptiveSpeed + 0.6f).coerceAtMost(config.maxSpeedMetersPerSec)
            targetAdaptiveSpeed = (targetAdaptiveSpeed + 0.6f).coerceAtMost(config.maxSpeedMetersPerSec)

            recordOutcomeAndAdaptSpeed(isCorrect = true)

            val newPhase = if (config.mode == CarGameMode.GATE_RUNNER && newCleared >= config.targetGateCount) {
                CarGamePhase.WON
            } else {
                state.phase
            }

            state = state.copy(
                score = state.score + points,
                combo = newCombo,
                maxCombo = newMaxCombo,
                focusEnergy = newFocus,
                gatesCleared = newCleared,
                phase = newPhase,
                rollingAccuracy = computeRollingAccuracy()
            )
        } else {
            val newShields = (state.shieldsRemaining - 1).coerceAtLeast(0)
            missSlowdownRemaining = MISS_SLOWDOWN_SECONDS

            val correctLabel = correctOption?.displayLabel ?: ""
            val missed = MissedCarProblem(
                rowId = row.id,
                promptText = row.promptText,
                chosenLabel = chosenOption.displayLabel,
                correctLabel = correctLabel,
                correctExplanation = row.correctExplanation,
                misconceptionTag = chosenOption.misconceptionTag,
                tier = config.tier,
                mode = config.mode
            )
            val banner = CorrectionBanner(
                explanation = row.correctExplanation,
                chosenLabel = chosenOption.displayLabel,
                correctLabel = correctLabel,
                misconceptionTag = chosenOption.misconceptionTag,
                remainingSeconds = CORRECTION_BANNER_SECONDS
            )

            recordOutcomeAndAdaptSpeed(isCorrect = false)

            val newPhase = if (newShields <= 0) CarGamePhase.LOST else state.phase

            state = state.copy(
                shieldsRemaining = newShields,
                combo = 0,
                gatesMissed = state.gatesMissed + 1,
                missedEvents = state.missedEvents + missed,
                lastCorrectionBanner = banner,
                phase = newPhase,
                rollingAccuracy = computeRollingAccuracy()
            )
        }
    }

    private fun evaluateRouteAccumulatorRow(row: RoadObstacleRow) {
        val chosenOption = row.options.firstOrNull { it.lane == state.currentLane } ?: return

        if (!row.isTollGate) {
            val updatedValue = CarMathGenerator.applyNumericDelta(
                currentValue = state.currentRunningValue,
                numericDelta = chosenOption.numericDelta
            )
            state = state.copy(
                currentRunningValue = updatedValue,
                score = state.score + 25
            )
            return
        }

        // TollGate evaluation
        if (state.currentRunningValue == state.targetTollValue) {
            val newCombo = state.combo + 1
            val newMaxCombo = maxOf(state.maxCombo, newCombo)
            val bonus = 500 * newCombo
            val newSegments = state.segmentsCompleted + 1
            val newFocus = (state.focusEnergy + FOCUS_RECHARGE_ON_TOLL).coerceAtMost(1f)

            recordOutcomeAndAdaptSpeed(isCorrect = true)

            if (newSegments >= config.targetSegments) {
                state = state.copy(
                    score = state.score + bonus,
                    combo = newCombo,
                    maxCombo = newMaxCombo,
                    focusEnergy = newFocus,
                    segmentsCompleted = newSegments,
                    gatesCleared = state.gatesCleared + 1,
                    phase = CarGamePhase.WON,
                    rollingAccuracy = computeRollingAccuracy()
                )
            } else {
                state = state.copy(
                    score = state.score + bonus,
                    combo = newCombo,
                    maxCombo = newMaxCombo,
                    focusEnergy = newFocus,
                    segmentsCompleted = newSegments,
                    gatesCleared = state.gatesCleared + 1,
                    rollingAccuracy = computeRollingAccuracy()
                )
                enqueueNextRouteSegment()
            }
        } else {
            val newShields = (state.shieldsRemaining - 1).coerceAtLeast(0)
            missSlowdownRemaining = MISS_SLOWDOWN_SECONDS

            val missed = MissedCarProblem(
                rowId = row.id,
                promptText = row.promptText,
                chosenLabel = state.currentRunningValue.toString(),
                correctLabel = state.targetTollValue.toString(),
                correctExplanation = "Reached ${state.currentRunningValue}, needed ${state.targetTollValue}. ${row.correctExplanation}",
                misconceptionTag = "ROUTE_ARITHMETIC_MISMATCH",
                tier = config.tier,
                mode = config.mode
            )
            val banner = CorrectionBanner(
                explanation = missed.correctExplanation,
                chosenLabel = state.currentRunningValue.toString(),
                correctLabel = state.targetTollValue.toString(),
                misconceptionTag = "ROUTE_ARITHMETIC_MISMATCH",
                remainingSeconds = CORRECTION_BANNER_SECONDS
            )

            recordOutcomeAndAdaptSpeed(isCorrect = false)

            val newPhase = if (newShields <= 0) CarGamePhase.LOST else state.phase
            state = state.copy(
                shieldsRemaining = newShields,
                combo = 0,
                gatesMissed = state.gatesMissed + 1,
                missedEvents = state.missedEvents + missed,
                lastCorrectionBanner = banner,
                phase = newPhase,
                rollingAccuracy = computeRollingAccuracy()
            )
            if (newPhase == CarGamePhase.PLAYING) {
                enqueueNextRouteSegment()
            }
        }
    }

    // -------------------------------------------------------------------------
    // Adaptive Cruise Control (Rolling 6-Gate Accuracy)
    // -------------------------------------------------------------------------

    private fun recordOutcomeAndAdaptSpeed(isCorrect: Boolean) {
        recentOutcomes.add(isCorrect)
        if (recentOutcomes.size > ROLLING_ACCURACY_WINDOW) {
            recentOutcomes.removeAt(0)
        }
        val accuracy = computeRollingAccuracy()
        if (accuracy < LOW_ACCURACY_THRESHOLD) {
            targetAdaptiveSpeed = (targetAdaptiveSpeed - 3.5f).coerceAtLeast(config.minSpeedMetersPerSec)
        } else if (accuracy > HIGH_ACCURACY_THRESHOLD && recentOutcomes.size >= 3) {
            targetAdaptiveSpeed = (targetAdaptiveSpeed + 2.0f).coerceAtMost(config.maxSpeedMetersPerSec)
        }
    }

    private fun computeRollingAccuracy(): Float {
        if (recentOutcomes.isEmpty()) return 1f
        val hits = recentOutcomes.count { it }
        return hits.toFloat() / recentOutcomes.size.toFloat()
    }

    private fun computeEffectiveSpeed(focusBrakeActive: Boolean): Float {
        var effective = baseAdaptiveSpeed
        if (focusBrakeActive) {
            effective *= FOCUS_BRAKE_SPEED_MULTIPLIER
        }
        if (missSlowdownRemaining > 0f) {
            effective *= MISS_SLOWDOWN_MULTIPLIER
        }
        return effective
    }

    // -------------------------------------------------------------------------
    // Helpers (Kotlin 1.3 .. 2.2 compatible)
    // -------------------------------------------------------------------------

    private fun findMaxZ(rows: List<RoadObstacleRow>): Float {
        if (rows.isEmpty()) return 0f
        var maxZ = rows[0].zPosition
        for (i in 1 until rows.size) {
            if (rows[i].zPosition > maxZ) maxZ = rows[i].zPosition
        }
        return maxZ
    }

    private fun findNearestUnresolvedRow(rows: List<RoadObstacleRow>): RoadObstacleRow? {
        var nearest: RoadObstacleRow? = null
        for (row in rows) {
            if (!row.resolved) {
                if (nearest == null || row.zPosition < nearest.zPosition) {
                    nearest = row
                }
            }
        }
        return nearest
    }

    // -------------------------------------------------------------------------
    // Initialization & Segment Spawning
    // -------------------------------------------------------------------------

    private fun createInitialState(): CarGameState {
        return CarGameState(
            mode = config.mode,
            tier = config.tier,
            carStyle = config.carStyle,
            currentLane = Lane.CENTER,
            visualLaneX = Lane.CENTER.targetVisualX,
            chassisTiltDegrees = 0f,
            speed = config.baseSpeedMetersPerSec,
            baseAdaptiveSpeed = config.baseSpeedMetersPerSec,
            isFocusBrakeActive = false,
            focusEnergy = 1f,
            shieldsRemaining = config.initialShields.coerceIn(0, 3),
            score = 0,
            combo = 0,
            maxCombo = 0,
            distanceMeters = 0f,
            currentRunningValue = 0,
            targetTollValue = 0,
            activePrompt = null,
            upcomingRows = emptyList(),
            lastCorrectionBanner = null,
            missedEvents = emptyList(),
            phase = CarGamePhase.PLAYING,
            gatesCleared = 0,
            gatesMissed = 0,
            segmentsCompleted = 0,
            rollingAccuracy = 1f
        )
    }

    private fun initializeRowsForMode() {
        when (config.mode) {
            CarGameMode.GATE_RUNNER, CarGameMode.ENDLESS_HIGHWAY -> {
                val first = generator.generateGateRow(nextRowId++, config.tier, 0.85f)
                val second = generator.generateGateRow(nextRowId++, config.tier, 0.85f + config.rowSpacingZ)
                state = state.copy(
                    upcomingRows = listOf(first, second),
                    activePrompt = first.promptText
                )
            }
            CarGameMode.ROUTE_ACCUMULATOR -> {
                enqueueNextRouteSegment()
            }
        }
    }

    private fun enqueueNextRouteSegment() {
        val segment = generator.generateRouteSegment(
            tier = config.tier,
            startRowId = nextRowId,
            initialZ = 0.90f,
            rowSpacingZ = config.rowSpacingZ
        )
        nextRowId += segment.modifierRows.size + 1
        val newRows = state.upcomingRows + segment.modifierRows + segment.tollGateRow
        val nextPrompt = findNearestUnresolvedRow(newRows)?.promptText
        state = state.copy(
            currentRunningValue = segment.startValue,
            targetTollValue = segment.targetTollValue,
            upcomingRows = newRows,
            activePrompt = nextPrompt
        )
    }
}
