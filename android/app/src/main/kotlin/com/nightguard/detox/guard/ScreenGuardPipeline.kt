package com.nightguard.detox.guard

import android.util.Log
import com.nightguard.detox.DetoxOverlayService
import com.nightguard.detox.domain.repository.DetoxSettingsRepository

/**
 * Coordinates one scan tick across AppFilterGate -> ScreenFrameCapturer -> FrameDiffGate
 * -> ImagePreprocessor -> Tier2Judge (FP32 NudeNet) -> BlockDecisionEngine -> OverlayBlocker.
 */
internal class ScreenGuardPipeline(
    private val settings: DetoxSettingsRepository,
    private val appFilterGate: AppFilterGate,
    private val capturer: ScreenFrameCapturer,
    private val frameDiffGate: FrameDiffGate,
    private val preprocessor: ImagePreprocessor,
    private val tier2Judge: Tier2ObjectJudge,
    private val decisionEngine: BlockDecisionEngine,
    private val overlayBlocker: OverlayBlocker,
    private val isOverlayShowing: () -> Boolean = { DetoxOverlayService.isRunning }
) {
    companion object {
        private const val TAG = "ScreenGuard"
        const val SLOW_CPU_THRESHOLD_MS = 120L
        const val SLOW_CPU_RECOVERY_MS = 90L
    }

    @Volatile
    var framesCaptured = 0L; private set
    @Volatile
    var framesSkippedDiff = 0L; private set
    @Volatile
    var framesSkippedSecure = 0L; private set
    @Volatile
    var framesEvaluated = 0L; private set
    @Volatile
    var blocksTriggered = 0L; private set
    @Volatile
    var lastInferenceMs = 0L; private set
    @Volatile
    var lastMaxScore = 0f; private set
    @Volatile
    var lastTopLabel = ""; private set
    @Volatile
    var lastForegroundApp = ""; private set
    @Volatile
    var lastScreenSecure = false; private set
    @Volatile
    var isSlowCpu = false; private set

    private var previousTargetPkg: String? = null

    suspend fun runTick(isPowerSave: Boolean, nowMs: Long = System.currentTimeMillis()): Long {
        if (isOverlayShowing()) {
            capturer.invalidateCache()
            resetTransientState()
            return BlockDecisionEngine.BURST_INTERVAL_MS
        }
        val cooldownRemaining = decisionEngine.remainingCooldownMs(nowMs)
        if (cooldownRemaining > 0L) {
            capturer.invalidateCache()
            resetTransientState()
            return (cooldownRemaining + 150L).coerceAtMost(BlockDecisionEngine.NORMAL_INTERVAL_MS)
        }

        val threads = if (isPowerSave) 1 else 2
        val baseDelay = when {
            isPowerSave -> BlockDecisionEngine.POWER_SAVE_INTERVAL_MS
            isSlowCpu -> BlockDecisionEngine.SLOW_CPU_INTERVAL_MS
            else -> BlockDecisionEngine.NORMAL_INTERVAL_MS
        }

        val fgPkg = appFilterGate.currentScanTargetPackage()
        if (fgPkg == null) {
            capturer.invalidateCache()
            previousTargetPkg = null
            lastScreenSecure = false
            tier2Judge.onCleanScan(nowMs)
            return if (decisionEngine.isInBurst) {
                decisionEngine.evaluate(0f, isPowerSave, isSlowCpu, nowMs).nextDelayMs
            } else {
                baseDelay
            }
        }
        if (fgPkg != previousTargetPkg) {
            capturer.invalidateCache()
            frameDiffGate.reset()
            previousTargetPkg = fgPkg
            lastScreenSecure = false
        }
        lastForegroundApp = fgPkg

        var skippedSecureThisTick = false
        val result = capturer.captureFrame(allowCachedStatic = decisionEngine.isInBurst) { frame ->
            framesCaptured++
            val diffDecision = frameDiffGate.evaluateFrame(frame)
            if (diffDecision == FrameDiffDecision.SKIP_SECURE_BLACK) {
                framesSkippedSecure++
                lastScreenSecure = true
                skippedSecureThisTick = true
                tier2Judge.onCleanScan(nowMs)
                return@captureFrame null
            }
            lastScreenSecure = false
            if (!decisionEngine.isInBurst && diffDecision == FrameDiffDecision.SKIP_UNCHANGED) {
                framesSkippedDiff++
                tier2Judge.onCleanScan(nowMs)
                return@captureFrame null
            }

            val (nchwBuf, letterbox) = preprocessor.preprocess(frame)
            tier2Judge.judge(
                nchwBuffer = nchwBuf,
                letterbox = letterbox,
                strictMode = settings.isScreenGuardStrictMode,
                threads = threads,
                nowMs = nowMs
            )
        } ?: run {
            if (skippedSecureThisTick) {
                decisionEngine.resetBurst()
                return baseDelay
            }
            return if (decisionEngine.isInBurst) BlockDecisionEngine.BURST_INTERVAL_MS else baseDelay
        }

        framesEvaluated++
        lastInferenceMs = tier2Judge.lastInferenceMs
        lastMaxScore = result.maxExplicitScore
        lastTopLabel = result.topLabel ?: ""
        if (framesEvaluated >= 2) {
            isSlowCpu = if (isSlowCpu) {
                lastInferenceMs >= SLOW_CPU_RECOVERY_MS
            } else {
                lastInferenceMs > SLOW_CPU_THRESHOLD_MS
            }
        }

        Log.d(TAG, "eval pkg=$fgPkg score=$lastMaxScore top=${result.topLabel} inf=${lastInferenceMs}ms")

        val decision = decisionEngine.evaluate(
            maxExplicitScore = result.maxExplicitScore,
            isPowerSave = isPowerSave,
            isSlowCpu = isSlowCpu,
            nowMs = nowMs
        )
        if (decision.action == BlockAction.BLOCK) {
            blocksTriggered++
            capturer.invalidateCache()
            resetTransientState()
            overlayBlocker.triggerBlock(result, fgPkg)
        }
        return decision.nextDelayMs
    }

    fun resetTransientState() {
        previousTargetPkg = null
        frameDiffGate.reset()
        decisionEngine.resetBurst()
    }
}
