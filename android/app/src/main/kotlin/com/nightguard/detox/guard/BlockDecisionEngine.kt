package com.nightguard.detox.guard

/**
 * Pure deterministic decision state machine for NudeNet v3 viewport detections.
 *
 * - score >= 0.78f -> immediate BLOCK
 * - score in [0.48f, 0.78f) -> 1200ms BURST MODE; BLOCK if >= 2 of 3 frames score >= 0.48f
 * - auto-throttles normal 5000ms cadence to 7500ms when isSlowCpu is true (e.g. Android 9 Kirin 710)
 * - post-block cooldown prevents overlay flicker
 */
class BlockDecisionEngine(
    private val normalIntervalMs: Long = NORMAL_INTERVAL_MS,
    private val slowCpuIntervalMs: Long = SLOW_CPU_INTERVAL_MS,
    private val powerSaveIntervalMs: Long = POWER_SAVE_INTERVAL_MS,
    private val burstIntervalMs: Long = BURST_INTERVAL_MS,
    private val immediateBlockThreshold: Float = IMMEDIATE_BLOCK_THRESHOLD,
    private val burstThreshold: Float = BURST_THRESHOLD,
    private val cooldownMs: Long = BLOCK_COOLDOWN_MS
) {
    companion object {
        const val NORMAL_INTERVAL_MS = 5_000L
        const val SLOW_CPU_INTERVAL_MS = 7_500L
        const val POWER_SAVE_INTERVAL_MS = 9_000L
        const val BURST_INTERVAL_MS = 1_200L
        const val IMMEDIATE_BLOCK_THRESHOLD = 0.78f
        const val BURST_THRESHOLD = 0.48f
        const val BURST_MAX_FRAMES = 3
        const val BURST_REQUIRED_HITS = 2
        const val BLOCK_COOLDOWN_MS = 5_500L
    }

    private var inBurst = false
    private var burstFramesEvaluated = 0
    private var burstHits = 0
    private var lastBlockTimeMs = Long.MIN_VALUE

    val isInBurst: Boolean
        get() = inBurst

    fun remainingCooldownMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (lastBlockTimeMs == Long.MIN_VALUE) return 0L
        val elapsed = nowMs - lastBlockTimeMs
        return if (elapsed in 0 until cooldownMs) (cooldownMs - elapsed) else 0L
    }

    fun evaluate(
        maxExplicitScore: Float,
        isPowerSave: Boolean,
        isSlowCpu: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): DecisionOutcome {
        val baseMode = when {
            isPowerSave -> PollingMode.POWER_SAVE
            isSlowCpu -> PollingMode.SLOW_CPU
            else -> PollingMode.NORMAL
        }
        val baseDelay = when {
            isPowerSave -> powerSaveIntervalMs
            isSlowCpu -> slowCpuIntervalMs
            else -> normalIntervalMs
        }

        if (lastBlockTimeMs != Long.MIN_VALUE && (nowMs - lastBlockTimeMs) < cooldownMs) {
            resetBurst()
            return DecisionOutcome(BlockAction.NONE, baseMode, baseDelay, 0, 0)
        }

        if (maxExplicitScore >= immediateBlockThreshold) {
            resetBurst()
            lastBlockTimeMs = nowMs
            return DecisionOutcome(BlockAction.BLOCK, baseMode, baseDelay, 0, 0)
        }

        if (maxExplicitScore >= burstThreshold) {
            if (!inBurst) {
                inBurst = true
                burstFramesEvaluated = 1
                burstHits = 1
                return DecisionOutcome(
                    BlockAction.ENTER_BURST,
                    PollingMode.BURST,
                    burstIntervalMs,
                    burstHits,
                    burstFramesEvaluated
                )
            }

            burstFramesEvaluated += 1
            burstHits += 1
            if (burstHits >= BURST_REQUIRED_HITS) {
                val hits = burstHits
                val frames = burstFramesEvaluated
                resetBurst()
                lastBlockTimeMs = nowMs
                return DecisionOutcome(BlockAction.BLOCK, baseMode, baseDelay, hits, frames)
            }

            if (burstFramesEvaluated >= BURST_MAX_FRAMES) {
                resetBurst()
                return DecisionOutcome(BlockAction.NONE, baseMode, baseDelay, 0, 0)
            }

            return DecisionOutcome(
                BlockAction.ENTER_BURST,
                PollingMode.BURST,
                burstIntervalMs,
                burstHits,
                burstFramesEvaluated
            )
        }

        if (inBurst) {
            burstFramesEvaluated += 1
            if (burstFramesEvaluated >= BURST_MAX_FRAMES) {
                resetBurst()
                return DecisionOutcome(BlockAction.NONE, baseMode, baseDelay, 0, 0)
            }
            return DecisionOutcome(
                BlockAction.ENTER_BURST,
                PollingMode.BURST,
                burstIntervalMs,
                burstHits,
                burstFramesEvaluated
            )
        }

        return DecisionOutcome(BlockAction.NONE, baseMode, baseDelay, 0, 0)
    }

    fun resetBurst() {
        inBurst = false
        burstFramesEvaluated = 0
        burstHits = 0
    }
}
