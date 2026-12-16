package com.ganitsetu.app.game.ui

import androidx.lifecycle.ViewModel
import com.ganitsetu.app.game.engine.AcademicTier
import com.ganitsetu.app.game.engine.BoardConfig
import com.ganitsetu.app.game.engine.BubbleShooterEngine
import com.ganitsetu.app.game.engine.Difficulty
import com.ganitsetu.app.game.engine.GameCampaignCatalog
import com.ganitsetu.app.game.engine.GameMode
import com.ganitsetu.app.game.engine.GameRule
import com.ganitsetu.app.game.engine.GameSnapshot
import com.ganitsetu.app.game.engine.GameState
import com.ganitsetu.app.game.engine.HexCoord
import com.ganitsetu.app.game.engine.LevelGenerator
import com.ganitsetu.app.game.engine.MissedMathPair
import com.ganitsetu.app.game.engine.Offset
import com.ganitsetu.app.game.engine.PowerUpType
import com.ganitsetu.app.game.engine.ShotResolutionEvent
import kotlin.math.ceil
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.atan2

/**
 * Distinct haptic cues emitted by the ViewModel and executed by the View respecting Settings.
 */
enum class HapticCue {
    WALL_BOUNCE,
    VALID_POP,
    BIG_DROP,
    WRONG_HIT,
    SWAP,
    POWER_UP
}

/**
 * Complete UI state rendered by [SankhyaPopScreen].
 */
data class SankhyaPopUiState(
    val snapshot: GameSnapshot,
    val config: BoardConfig,
    val difficulty: Difficulty,
    val effects: GameEffectsSnapshot = GameEffectsSnapshot(),
    val aimAngleRadians: Float? = null,
    val aimTrajectory: List<Offset> = emptyList(),
    val isAimCancelled: Boolean = false,
    val isMuted: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val isPauseSheetVisible: Boolean = false,
    val ruleChangePulseNonce: Int = 0,
    val bestCombo: Int = 0,
    val validShots: Int = 0,
    val totalShots: Int = 0,
    val totalPopsInSession: Int = 0,
    val isBlitz: Boolean = false,
    val blitzSecondsRemaining: Int = GameCampaignCatalog.BLITZ_DURATION_SECONDS,
    val isBlitzExpired: Boolean = false,
    val roundNonce: Int = 0,
) {
    val isRoundEnded: Boolean
        get() = snapshot.gameState == GameState.WON ||
            snapshot.gameState == GameState.LOST ||
            isBlitzExpired
}

/**
 * ViewModel bridging the pure-Kotlin [BubbleShooterEngine], [GameEffectsController],
 * and procedural [SoundSynth] to Jetpack Compose.
 */
class SankhyaPopViewModel(
    initialTier: AcademicTier = AcademicTier.FOUNDATIONAL,
    initialDifficulty: Difficulty = Difficulty.EASY,
    initialMode: GameMode = GameMode.CLASSIC,
    initialRule: GameRule? = null,
    initialHapticsEnabled: Boolean = true,
    initialMuted: Boolean = false,
    initialIsBlitz: Boolean = false,
) : ViewModel() {

    private var currentTier: AcademicTier = initialTier
    private var currentDifficulty: Difficulty = initialDifficulty
    private var currentMode: GameMode = initialMode
    private var currentRuleOverride: GameRule? = initialRule
    private var currentIsBlitz: Boolean = initialIsBlitz

    private val effectsController = GameEffectsController()
    private val soundSynth = SoundSynth(initialMuted = initialMuted)

    private var engine: BubbleShooterEngine = createEngine(
        tier = initialTier,
        difficulty = initialDifficulty,
        mode = initialMode,
        ruleOverride = initialRule
    )

    private var lastProcessedShotEvent: ShotResolutionEvent? = null
    private var previousProjectileVx: Float? = null
    private var bestCombo: Int = 0
    private var validShots: Int = 0
    private var totalShots: Int = 0
    private var totalPopsInSession: Int = 0
    private var blitzRemainingFloat: Float = GameCampaignCatalog.BLITZ_DURATION_SECONDS.toFloat()
    private var isBlitzExpired: Boolean = false
    private var roundNonce: Int = 0
    private var ruleChangePulseNonce: Int = 0

    // Optional callback to log anti-guessing MissedMathPair into Room MisconceptionLogEntity.
    var onMissedMathPair: ((MissedMathPair) -> Unit)? = null

    private val _hapticCues = MutableSharedFlow<HapticCue>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val hapticCues: SharedFlow<HapticCue> = _hapticCues.asSharedFlow()

    private val _uiState = MutableStateFlow(
        SankhyaPopUiState(
            snapshot = engine.snapshot(),
            config = engine.config,
            difficulty = currentDifficulty,
            effects = effectsController.snapshot(),
            isMuted = initialMuted,
            hapticsEnabled = initialHapticsEnabled,
            ruleChangePulseNonce = ruleChangePulseNonce,
            isBlitz = initialIsBlitz,
            blitzSecondsRemaining = GameCampaignCatalog.BLITZ_DURATION_SECONDS,
        )
    )
    val uiState: StateFlow<SankhyaPopUiState> = _uiState.asStateFlow()

    fun cellToWorld(coord: HexCoord): Offset = engine.cellToWorld(coord)

    fun currentCeilingY(): Float = engine.currentCeilingY()

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(hapticsEnabled = enabled)
    }

    /**
     * Starts a fresh round for the specified [tier], [difficulty], [mode], and optional [ruleOverride].
     */
    fun startNewGame(
        tier: AcademicTier = currentTier,
        difficulty: Difficulty = currentDifficulty,
        mode: GameMode = currentMode,
        ruleOverride: GameRule? = currentRuleOverride,
        isBlitz: Boolean = currentIsBlitz,
    ) {
        val previousRuleTag = engine.currentRule.ruleTag
        currentTier = tier
        currentDifficulty = difficulty
        currentMode = mode
        currentRuleOverride = ruleOverride
        currentIsBlitz = isBlitz

        engine = createEngine(tier, difficulty, mode, ruleOverride)
        effectsController.clear()
        lastProcessedShotEvent = null
        previousProjectileVx = null
        bestCombo = 0
        validShots = 0
        totalShots = 0
        totalPopsInSession = 0
        blitzRemainingFloat = GameCampaignCatalog.BLITZ_DURATION_SECONDS.toFloat()
        isBlitzExpired = false
        roundNonce += 1

        if (engine.currentRule.ruleTag != previousRuleTag) {
            ruleChangePulseNonce += 1
        }

        _uiState.value = _uiState.value.copy(
            snapshot = engine.snapshot(),
            config = engine.config,
            difficulty = difficulty,
            effects = effectsController.snapshot(),
            aimAngleRadians = null,
            aimTrajectory = emptyList(),
            isAimCancelled = false,
            isPauseSheetVisible = false,
            ruleChangePulseNonce = ruleChangePulseNonce,
            bestCombo = 0,
            validShots = 0,
            totalShots = 0,
            totalPopsInSession = 0,
            isBlitz = isBlitz,
            blitzSecondsRemaining = GameCampaignCatalog.BLITZ_DURATION_SECONDS,
            isBlitzExpired = false,
            roundNonce = roundNonce,
        )
    }

    fun restartGame() {
        startNewGame(
            tier = currentTier,
            difficulty = currentDifficulty,
            mode = currentMode,
            ruleOverride = currentRuleOverride,
            isBlitz = currentIsBlitz,
        )
    }

    /**
     * Called every display frame from `LaunchedEffect` + `withFrameNanos`.
     * Steps fixed-timestep physics, detects wall bounces and shot resolutions, and steps visual juice.
     */
    fun stepFrame(
        deltaSeconds: Float,
        primaryBurstArgb: Long,
        bonusBurstArgb: Long,
        formatNumber: (Int) -> String = { it.toString() }
    ) {
        val prevState = engine.gameState
        if (prevState == GameState.PLAYING && !isBlitzExpired) {
            if (currentIsBlitz) {
                blitzRemainingFloat = (blitzRemainingFloat - deltaSeconds.coerceIn(0f, 0.1f)).coerceAtLeast(0f)
                if (blitzRemainingFloat <= 0f) {
                    isBlitzExpired = true
                    engine.setPaused(true)
                }
            }

            if (!isBlitzExpired) {
                val beforeVx = engine.activeProjectile?.velocity?.x
                engine.stepPhysics(deltaSeconds)
                val afterVx = engine.activeProjectile?.velocity?.x

                // Detect side-wall reflection for wall-bounce tick audio + haptic
                if (beforeVx != null && afterVx != null && beforeVx * afterVx < 0f) {
                    soundSynth.playWallBounce()
                    emitHaptic(HapticCue.WALL_BOUNCE)
                }
                previousProjectileVx = afterVx

                // Detect newly resolved shot event
                val currentEvent = engine.lastShotEvent
                if (currentEvent != null && currentEvent !== lastProcessedShotEvent) {
                    lastProcessedShotEvent = currentEvent
                    handleShotResolved(
                        event = currentEvent,
                        primaryBurstArgb = primaryBurstArgb,
                        bonusBurstArgb = bonusBurstArgb,
                        formatNumber = formatNumber
                    )
                }
            }
        }

        effectsController.step(deltaSeconds)

        val snap = engine.snapshot()
        if (snap.comboCount > bestCombo) {
            bestCombo = snap.comboCount
        }

        _uiState.value = _uiState.value.copy(
            snapshot = snap,
            effects = effectsController.snapshot(),
            bestCombo = bestCombo,
            validShots = validShots,
            totalShots = totalShots,
            totalPopsInSession = totalPopsInSession,
            blitzSecondsRemaining = ceil(blitzRemainingFloat.toDouble()).toInt().coerceAtLeast(0),
            isBlitzExpired = isBlitzExpired,
        )
    }

    private fun handleShotResolved(
        event: ShotResolutionEvent,
        primaryBurstArgb: Long,
        bonusBurstArgb: Long,
        formatNumber: (Int) -> String
    ) {
        effectsController.onShotResolved(
            event = event,
            cellToWorld = { engine.cellToWorld(it) },
            primaryBurstArgb = primaryBurstArgb,
            bonusBurstArgb = bonusBurstArgb,
            formatNumber = formatNumber
        )

        when (event) {
            is ShotResolutionEvent.ValidMatch -> {
                totalShots += 1
                validShots += 1
                totalPopsInSession += event.poppedCoords.size + event.detachedBubbles.size
                soundSynth.playComboPop(event.comboCount)
                if (event.detachedBubbles.isNotEmpty()) {
                    soundSynth.playDropBonus(event.detachedBubbles.size)
                    emitHaptic(HapticCue.BIG_DROP)
                } else {
                    emitHaptic(HapticCue.VALID_POP)
                }
            }

            is ShotResolutionEvent.InvalidMatch -> {
                totalShots += 1
                soundSynth.playWrongHit()
                emitHaptic(HapticCue.WRONG_HIT)
                onMissedMathPair?.invoke(event.missedPair)
            }

            is ShotResolutionEvent.CeilingSnap -> {
                totalShots += 1
                soundSynth.playWallBounce()
                emitHaptic(HapticCue.WALL_BOUNCE)
            }
        }
    }

    /**
     * Updates aim angle & raycast trajectory from a touch point in logical board coordinates.
     * Dragging below the cannon cleanly cancels the shot.
     */
    fun updateAim(boardTouchPoint: Offset) {
        if (engine.gameState != GameState.PLAYING || engine.activeProjectile != null) return

        val cannon = engine.config.cannonPosition
        val cancelY = cannon.y + engine.config.bubbleRadius * 1.1f
        if (boardTouchPoint.y >= cancelY) {
            _uiState.value = _uiState.value.copy(
                aimAngleRadians = null,
                aimTrajectory = emptyList(),
                isAimCancelled = true
            )
            return
        }

        val delta = boardTouchPoint - cannon
        val angle = atan2(delta.y.toDouble(), delta.x.toDouble()).toFloat()
        val trajectory = engine.computeAimTrajectory(angle, maxBounces = 2)

        _uiState.value = _uiState.value.copy(
            aimAngleRadians = angle,
            aimTrajectory = trajectory,
            isAimCancelled = false
        )
    }

    /**
     * Fires the bubble if aiming above the cancel zone; otherwise resets aim cleanly.
     */
    fun releaseAim() {
        val state = _uiState.value
        val angle = state.aimAngleRadians
        if (!state.isAimCancelled && angle != null && engine.gameState == GameState.PLAYING) {
            if (engine.fireCannon(angle)) {
                effectsController.triggerCannonRecoil()
                soundSynth.playShoot()
            }
        }
        _uiState.value = _uiState.value.copy(
            snapshot = engine.snapshot(),
            aimAngleRadians = null,
            aimTrajectory = emptyList(),
            isAimCancelled = false
        )
    }

    fun cancelAim() {
        _uiState.value = _uiState.value.copy(
            aimAngleRadians = null,
            aimTrajectory = emptyList(),
            isAimCancelled = false
        )
    }

    fun swapCannonBubble() {
        if (engine.swapCannonBubble()) {
            emitHaptic(HapticCue.SWAP)
            _uiState.value = _uiState.value.copy(snapshot = engine.snapshot())
        }
    }

    fun activatePowerUp(type: PowerUpType) {
        if (engine.activatePowerUp(type)) {
            soundSynth.playPowerUp()
            emitHaptic(HapticCue.POWER_UP)
            _uiState.value = _uiState.value.copy(snapshot = engine.snapshot())
        }
    }

    /**
     * Picks the first available power-up charge in priority order when tapping the dock button.
     */
    fun activateNextReadyPowerUp() {
        val snap = engine.snapshot()
        val ready = listOf(
            PowerUpType.PRIME_BOMB,
            PowerUpType.FACTOR_RAY,
            PowerUpType.SIGN_FLIP
        ).firstOrNull { (snap.powerUpInventory[it] ?: 0) > 0 }
        if (ready != null) {
            activatePowerUp(ready)
        }
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        soundSynth.setMuted(nextMuted)
        _uiState.value = _uiState.value.copy(isMuted = nextMuted)
    }

    fun pauseGame() {
        if (engine.gameState == GameState.WON || engine.gameState == GameState.LOST || isBlitzExpired) return
        engine.setPaused(true)
        _uiState.value = _uiState.value.copy(
            snapshot = engine.snapshot(),
            aimAngleRadians = null,
            aimTrajectory = emptyList(),
            isAimCancelled = false,
            isPauseSheetVisible = true
        )
    }

    fun resumeGame() {
        engine.setPaused(false)
        _uiState.value = _uiState.value.copy(
            snapshot = engine.snapshot(),
            isPauseSheetVisible = false
        )
    }

    private fun emitHaptic(cue: HapticCue) {
        if (_uiState.value.hapticsEnabled) {
            _hapticCues.tryEmit(cue)
        }
    }

    private fun createEngine(
        tier: AcademicTier,
        difficulty: Difficulty,
        mode: GameMode,
        ruleOverride: GameRule?
    ): BubbleShooterEngine {
        val config = BoardConfig(
            columns = BoardConfig.DEFAULT_COLUMNS,
            bubbleRadius = BoardConfig.DEFAULT_BUBBLE_RADIUS,
            shotsPerDrop = difficulty.shotsPerDrop,
            mode = mode,
            endlessTargetScore = if (mode == GameMode.ENDLESS) 5000 else null
        )
        return BubbleShooterEngine(
            config = config,
            academicTier = tier,
            initialRule = ruleOverride,
            levelGenerator = LevelGenerator()
        )
    }

    override fun onCleared() {
        super.onCleared()
        soundSynth.release()
    }
}
