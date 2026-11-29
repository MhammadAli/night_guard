package com.nightguard.detox.guard

import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenGuardPipelineTest {

    private class FakeSettings : DetoxSettingsRepository {
        override var startHour = 22
        override var startMinute = 0
        override var endHour = 7
        override var endMinute = 0
        override var isScheduled = false
        override var isActive = false
        override var isShoppingBlockingEnabled = false
        override var isDatingBlockingEnabled = false
        override var isGamingBlockingEnabled = false
        override var isAiAppBlockingEnabled = false
        override var isAdultBlockingEnabled = true
        override var isDrugsBlockingEnabled = true
        override var isGamblingBlockingEnabled = true
        override var isWhiteSpaceAllow = true
        override var isNoVpnSafeSearchOn = true
        override var isScreenGuardEnabled = true
        override var isScreenGuardStrictMode = false
        override var userWebsiteWhitelist: Set<String> = emptySet()
        override var userWhitelistWithoutExtension: Set<String> = emptySet()
        override var customUserBlockedWebsites: Set<String> = emptySet()
        override var customBlockedKeywords: Set<String> = emptySet()
        override fun getScheduleConfig() = DetoxScheduleConfig(22, 0, 7, 0, false, false)
        override fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {}
        override fun clearSchedule() {}
    }

    private class ScriptedCapturer(
        private val staticContent: Boolean = false,
        private val emitNewFrameProvider: (tick: Int) -> Boolean = { true },
        private val blackFrameProvider: (tick: Int) -> Boolean = { false }
    ) : ScreenFrameCapturer {
        override val captureModeName = "Test"
        private var tick = 0
        private var cached: FrameData? = null
        var invalidateCount = 0

        override suspend fun <T> captureFrame(
            allowCachedStatic: Boolean,
            consumer: (FrameData) -> T
        ): T? {
            tick++
            if (!emitNewFrameProvider(tick)) {
                val frame = if (allowCachedStatic) cached else null
                return frame?.let(consumer)
            }
            val w = 32
            val h = 32
            val buf = ByteBuffer.allocateDirect(w * h * 4)
            val lumaByte = when {
                blackFrameProvider(tick) -> 0.toByte()
                staticContent -> 140.toByte()
                else -> ((tick * 40) % 200 + 20).toByte()
            }
            for (i in 0 until w * h) {
                buf.put(lumaByte); buf.put(lumaByte); buf.put(lumaByte); buf.put(0xFF.toByte())
            }
            buf.flip()
            val frame = FrameData(buf, w, h, w * 4, 4)
            cached = frame
            return consumer(frame)
        }

        override fun invalidateCache() {
            invalidateCount++
            cached = null
        }

        override fun pause() {}
        override fun resume() {}
        override fun release() {}
    }

    private class ScriptedJudge(
        private val latencies: List<Long>,
        private val scores: List<Float> = listOf(0.10f)
    ) : Tier2ObjectJudge {
        override val isLoaded = true
        override var lastInferenceMs = 0L
        val threadsHistory = mutableListOf<Int>()
        private var idx = 0

        override fun judge(
            nchwBuffer: FloatBuffer,
            letterbox: LetterboxTransform,
            strictMode: Boolean,
            threads: Int,
            nowMs: Long
        ): Tier2Result {
            threadsHistory.add(threads)
            lastInferenceMs = latencies[idx.coerceAtMost(latencies.lastIndex)]
            val score = scores[idx.coerceAtMost(scores.lastIndex)]
            idx++
            return if (score >= 0.25f) {
                val box = DetectionBox(3, "FEMALE_BREAST_EXPOSED", score, 10f, 10f, 100f, 100f, 0.1f)
                Tier2Result(listOf(box), score, 3, "FEMALE_BREAST_EXPOSED")
            } else {
                Tier2Result(emptyList(), 0f, null, null)
            }
        }

        override fun onCleanScan(nowMs: Long) {}
        override fun releaseSession() {}
        override fun close() {}
    }

    @Test
    fun `cold-start inference does not latch slow CPU and fast steady state recovers with hysteresis`() = runBlocking {
        val judge = ScriptedJudge(listOf(135L, 135L, 110L, 25L))
        val pipeline = ScreenGuardPipeline(
            settings = FakeSettings(),
            appFilterGate = AppFilterGate { "com.android.chrome" },
            capturer = ScriptedCapturer(),
            frameDiffGate = FrameDiffGate(),
            preprocessor = ImagePreprocessor(),
            tier2Judge = judge,
            decisionEngine = BlockDecisionEngine(),
            overlayBlocker = { _, _ -> },
            isOverlayShowing = { false }
        )

        val delay1 = pipeline.runTick(isPowerSave = false, nowMs = 1_000L)
        assertFalse(pipeline.isSlowCpu)
        assertEquals(BlockDecisionEngine.NORMAL_INTERVAL_MS, delay1)

        val delay2 = pipeline.runTick(isPowerSave = false, nowMs = 6_000L)
        assertTrue(pipeline.isSlowCpu)
        assertEquals(BlockDecisionEngine.SLOW_CPU_INTERVAL_MS, delay2)

        // 110ms stays in slow-CPU mode (>= 90ms recovery threshold), avoiding oscillation
        val delay3 = pipeline.runTick(isPowerSave = false, nowMs = 13_500L)
        assertTrue(pipeline.isSlowCpu)
        assertEquals(BlockDecisionEngine.SLOW_CPU_INTERVAL_MS, delay3)

        // 25ms drops below 90ms recovery threshold -> recovers to normal cadence
        val delay4 = pipeline.runTick(isPowerSave = false, nowMs = 21_000L)
        assertFalse(pipeline.isSlowCpu)
        assertEquals(BlockDecisionEngine.NORMAL_INTERVAL_MS, delay4)

        // Thread count stays fixed at 2 when not in power-save mode so OrtSession isn't recreated
        assertEquals(listOf(2, 2, 2, 2), judge.threadsHistory)
    }

    @Test
    fun `re-blocks identical static image after overlay and cooldown finish`() = runBlocking {
        var overlayShowing = false
        val capturer = ScriptedCapturer(staticContent = true)
        val pipeline = ScreenGuardPipeline(
            settings = FakeSettings(),
            appFilterGate = AppFilterGate { "com.brave.browser" },
            capturer = capturer,
            frameDiffGate = FrameDiffGate(),
            preprocessor = ImagePreprocessor(),
            tier2Judge = ScriptedJudge(listOf(25L), listOf(0.85f)),
            decisionEngine = BlockDecisionEngine(),
            overlayBlocker = { _, _ -> overlayShowing = true },
            isOverlayShowing = { overlayShowing }
        )

        // Tick 1: detects and blocks
        pipeline.runTick(isPowerSave = false, nowMs = 1_000L)
        assertEquals(1L, pipeline.blocksTriggered)
        assertEquals(1L, pipeline.framesCaptured)

        // Tick 2: overlay still showing -> skipped before capture
        val overlayWait = pipeline.runTick(isPowerSave = false, nowMs = 2_000L)
        assertEquals(BlockDecisionEngine.BURST_INTERVAL_MS, overlayWait)
        assertEquals(1L, pipeline.framesCaptured)

        // Tick 3: overlay closed, still inside 3200ms cooldown (expires at 4200ms) -> skipped before capture
        overlayShowing = false
        val cooldownWait = pipeline.runTick(isPowerSave = false, nowMs = 3_500L)
        assertEquals(850L, cooldownWait)
        assertEquals(1L, pipeline.framesCaptured)

        // Tick 4: cooldown expired, exact same static image -> captured & re-blocked
        pipeline.runTick(isPowerSave = false, nowMs = 4_350L)
        assertEquals(2L, pipeline.framesCaptured)
        assertEquals(2L, pipeline.blocksTriggered)
    }

    @Test
    fun `completes 2-of-3 burst block on static Android 9 projection screen when no new frames arrive`() =
        runBlocking {
            // Tick 1 produces a frame; Tick 2 has no new frame from SurfaceFlinger (static screen)
            val capturer = ScriptedCapturer(
                staticContent = true,
                emitNewFrameProvider = { tick -> tick == 1 }
            )
            val pipeline = ScreenGuardPipeline(
                settings = FakeSettings(),
                appFilterGate = AppFilterGate { "com.brave.browser" },
                capturer = capturer,
                frameDiffGate = FrameDiffGate(),
                preprocessor = ImagePreprocessor(),
                tier2Judge = ScriptedJudge(listOf(25L), listOf(0.60f)),
                decisionEngine = BlockDecisionEngine(),
                overlayBlocker = { _, _ -> },
                isOverlayShowing = { false }
            )

            val delay1 = pipeline.runTick(isPowerSave = false, nowMs = 1_000L)
            assertEquals(BlockDecisionEngine.BURST_INTERVAL_MS, delay1)
            assertEquals(0L, pipeline.blocksTriggered)

            val delay2 = pipeline.runTick(isPowerSave = false, nowMs = 2_200L)
            assertEquals(BlockDecisionEngine.NORMAL_INTERVAL_MS, delay2)
            assertEquals(1L, pipeline.blocksTriggered)
        }

    @Test
    fun `tracks FLAG_SECURE black frames and clears lastScreenSecure on visible frame`() = runBlocking {
        val capturer = ScriptedCapturer(
            blackFrameProvider = { tick -> tick == 1 }
        )
        val pipeline = ScreenGuardPipeline(
            settings = FakeSettings(),
            appFilterGate = AppFilterGate { "com.brave.browser" },
            capturer = capturer,
            frameDiffGate = FrameDiffGate(),
            preprocessor = ImagePreprocessor(),
            tier2Judge = ScriptedJudge(listOf(25L), listOf(0.10f)),
            decisionEngine = BlockDecisionEngine(),
            overlayBlocker = { _, _ -> },
            isOverlayShowing = { false }
        )

        val delay1 = pipeline.runTick(isPowerSave = false, nowMs = 1_000L)
        assertEquals(BlockDecisionEngine.NORMAL_INTERVAL_MS, delay1)
        assertEquals(1L, pipeline.framesSkippedSecure)
        assertEquals(0L, pipeline.framesEvaluated)
        assertTrue(pipeline.lastScreenSecure)

        val delay2 = pipeline.runTick(isPowerSave = false, nowMs = 6_000L)
        assertEquals(BlockDecisionEngine.NORMAL_INTERVAL_MS, delay2)
        assertEquals(1L, pipeline.framesSkippedSecure)
        assertEquals(1L, pipeline.framesEvaluated)
        assertFalse(pipeline.lastScreenSecure)
    }

    @Test
    fun `keeps burst interval when captureFrame returns null during burst`() = runBlocking {
        val capturer = ScriptedCapturer(
            emitNewFrameProvider = { tick -> tick != 2 }
        )
        val pipeline = ScreenGuardPipeline(
            settings = FakeSettings(),
            appFilterGate = AppFilterGate { "com.android.chrome" },
            capturer = capturer,
            frameDiffGate = FrameDiffGate(),
            preprocessor = ImagePreprocessor(),
            tier2Judge = ScriptedJudge(listOf(25L), listOf(0.60f)),
            decisionEngine = BlockDecisionEngine(),
            overlayBlocker = { _, _ -> },
            isOverlayShowing = { false }
        )

        val delay1 = pipeline.runTick(isPowerSave = false, nowMs = 1_000L)
        assertEquals(BlockDecisionEngine.BURST_INTERVAL_MS, delay1)

        // Simulated capture timeout/null while in burst (allowCachedStatic returned null)
        // Wait: ScriptedCapturer returns cached when emitNewFrameProvider=false and allowCachedStatic=true.
        // Force null by invalidating cache before tick 2.
        capturer.invalidateCache()
        val delay2 = pipeline.runTick(isPowerSave = false, nowMs = 2_200L)
        assertEquals(BlockDecisionEngine.BURST_INTERVAL_MS, delay2)
        assertEquals(0L, pipeline.blocksTriggered)
    }
}
