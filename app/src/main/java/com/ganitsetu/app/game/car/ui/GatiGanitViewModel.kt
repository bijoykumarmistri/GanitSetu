package com.ganitsetu.app.game.car.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ganitsetu.app.data.model.AcademicTier
import com.ganitsetu.app.game.car.engine.CarGameConfig
import com.ganitsetu.app.game.car.engine.CarGameEngine
import com.ganitsetu.app.game.car.engine.CarGameMode
import com.ganitsetu.app.game.car.engine.CarGamePhase
import com.ganitsetu.app.game.car.engine.CarGameState
import com.ganitsetu.app.game.car.engine.CarStyle
import com.ganitsetu.app.game.car.engine.Lane
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One-shot haptic cue emitted by [GatiGanitViewModel] and consumed by [GatiGanitScreen]
 * only when the user's Settings haptic toggle is enabled.
 */
enum class CarHapticEvent {
    LANE_TICK,
    GATE_CLEAR_CONFIRM,
    SHIELD_HIT_HEAVY
}

/**
 * Combined UI state rendered by [GatiGanitScreen].
 */
data class GatiGanitUiState(
    val gameState: CarGameState,
    val effects: CarEffectsSnapshot = CarEffectsSnapshot(),
    val isMuted: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val isBengaliLocale: Boolean = false,
    val useBengaliNumeralsInFoundational: Boolean = true,
    val isPauseSheetVisible: Boolean = false
)

/**
 * ViewModel bridging the pure-Kotlin [CarGameEngine], [CarEffectsEngine], and [CarSoundSynth]
 * with Jetpack Compose's 60Hz/120Hz `withFrameNanos` render loop.
 */
class GatiGanitViewModel(
    private val config: CarGameConfig = CarGameConfig(),
    initialHapticsEnabled: Boolean = true,
    initialBengaliLocale: Boolean = false,
    initialUseBengaliNumerals: Boolean = true,
    private val soundSynth: CarSoundSynth = CarSoundSynth()
) : ViewModel() {

    private val engine = CarGameEngine(config = config)
    private val effectsEngine = CarEffectsEngine()

    private val _uiState = MutableStateFlow(
        GatiGanitUiState(
            gameState = engine.state,
            effects = effectsEngine.snapshot,
            isMuted = soundSynth.isMuted,
            hapticsEnabled = initialHapticsEnabled,
            isBengaliLocale = initialBengaliLocale,
            useBengaliNumeralsInFoundational = initialUseBengaliNumerals
        )
    )
    val uiState: StateFlow<GatiGanitUiState> = _uiState.asStateFlow()

    private val _hapticEvents = MutableSharedFlow<CarHapticEvent>(extraBufferCapacity = 8)
    val hapticEvents: SharedFlow<CarHapticEvent> = _hapticEvents.asSharedFlow()

    /** Syncs user Settings changes (haptics, locale, Bengali numeral preference) live. */
    fun updateSettings(
        hapticsEnabled: Boolean,
        isBengaliLocale: Boolean,
        useBengaliNumeralsInFoundational: Boolean
    ) {
        _uiState.value = _uiState.value.copy(
            hapticsEnabled = hapticsEnabled,
            isBengaliLocale = isBengaliLocale,
            useBengaliNumeralsInFoundational = useBengaliNumeralsInFoundational
        )
    }

    /** Called every display frame from `withFrameNanos` inside [GatiGanitScreen]. */
    fun onFrame(deltaSeconds: Float) {
        val prev = engine.state
        if (prev.phase != CarGamePhase.PLAYING) return

        val next = engine.step(deltaSeconds)
        val carNormX = 0.5f + next.visualLaneX * (HighwayPerspective.CAR_LINE_HALF_WIDTH_FRACTION * (2f / 3f))
        val carNormY = HighwayPerspective.CAR_LINE_Y_FRACTION

        // Detect gate clears, toll matches, and shield hits for synchronized juice + audio + haptics
        if (next.segmentsCompleted > prev.segmentsCompleted) {
            val deltaScore = (next.score - prev.score).coerceAtLeast(500)
            effectsEngine.emitCorrectGateBurst(
                carNormX = carNormX,
                carNormY = carNormY,
                pointsLabel = "TOLL +$deltaScore!",
                isNitroStreak = next.combo >= 2
            )
            soundSynth.playTollFanfare()
            emitHaptic(CarHapticEvent.GATE_CLEAR_CONFIRM)
        } else if (next.gatesCleared > prev.gatesCleared) {
            val deltaScore = (next.score - prev.score).coerceAtLeast(100)
            effectsEngine.emitCorrectGateBurst(
                carNormX = carNormX,
                carNormY = carNormY,
                pointsLabel = "+$deltaScore",
                isNitroStreak = next.combo >= 3
            )
            soundSynth.playComboChime(next.combo)
            emitHaptic(CarHapticEvent.GATE_CLEAR_CONFIRM)
        } else if (next.shieldsRemaining < prev.shieldsRemaining) {
            effectsEngine.emitWrongGateWobble(
                carNormX = carNormX,
                carNormY = carNormY,
                label = "SHIELD -1"
            )
            soundSynth.playShieldCrack()
            emitHaptic(CarHapticEvent.SHIELD_HIT_HEAVY)
        }

        val effectsSnapshot = effectsEngine.step(
            deltaSeconds = deltaSeconds,
            carNormX = carNormX,
            carNormY = carNormY,
            combo = next.combo,
            isPlaying = next.phase == CarGamePhase.PLAYING
        )

        _uiState.value = _uiState.value.copy(
            gameState = next,
            effects = effectsSnapshot
        )
    }

    fun steerLeft() {
        val before = engine.state.currentLane
        engine.steerLeft()
        if (engine.state.currentLane != before) {
            soundSynth.playLaneWhoosh()
            emitHaptic(CarHapticEvent.LANE_TICK)
            publishEngineState()
        }
    }

    fun steerRight() {
        val before = engine.state.currentLane
        engine.steerRight()
        if (engine.state.currentLane != before) {
            soundSynth.playLaneWhoosh()
            emitHaptic(CarHapticEvent.LANE_TICK)
            publishEngineState()
        }
    }

    fun steerToLane(lane: Lane) {
        val before = engine.state.currentLane
        engine.steerToLane(lane)
        if (engine.state.currentLane != before) {
            soundSynth.playLaneWhoosh()
            emitHaptic(CarHapticEvent.LANE_TICK)
            publishEngineState()
        }
    }

    fun setFocusBrake(active: Boolean) {
        val wasActive = engine.state.isFocusBrakeActive
        engine.setFocusBrake(active)
        if (!wasActive && engine.state.isFocusBrakeActive) {
            soundSynth.playFocusHum()
            emitHaptic(CarHapticEvent.LANE_TICK)
        }
        publishEngineState()
    }

    fun toggleMute() {
        val newMuted = !_uiState.value.isMuted
        soundSynth.isMuted = newMuted
        _uiState.value = _uiState.value.copy(isMuted = newMuted)
    }

    fun pauseAndShowSheet() {
        engine.pause()
        _uiState.value = _uiState.value.copy(
            gameState = engine.state,
            isPauseSheetVisible = true
        )
    }

    fun resumeGame() {
        engine.resume()
        _uiState.value = _uiState.value.copy(
            gameState = engine.state,
            isPauseSheetVisible = false
        )
    }

    fun restartGame() {
        engine.reset()
        effectsEngine.reset()
        _uiState.value = _uiState.value.copy(
            gameState = engine.state,
            effects = effectsEngine.snapshot,
            isPauseSheetVisible = false
        )
    }

    private fun publishEngineState() {
        _uiState.value = _uiState.value.copy(gameState = engine.state)
    }

    private fun emitHaptic(event: CarHapticEvent) {
        if (_uiState.value.hapticsEnabled) {
            _hapticEvents.tryEmit(event)
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundSynth.release()
    }

    class Factory(
        private val mode: CarGameMode = CarGameMode.GATE_RUNNER,
        private val tier: AcademicTier = AcademicTier.FOUNDATIONAL,
        private val carStyle: CarStyle = CarStyle.COMMUTER,
        private val hapticsEnabled: Boolean = true,
        private val isBengaliLocale: Boolean = false,
        private val useBengaliNumeralsInFoundational: Boolean = true
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GatiGanitViewModel(
                config = CarGameConfig(
                    mode = mode,
                    tier = tier,
                    carStyle = carStyle
                ),
                initialHapticsEnabled = hapticsEnabled,
                initialBengaliLocale = isBengaliLocale,
                initialUseBengaliNumerals = useBengaliNumeralsInFoundational
            ) as T
        }
    }
}
