package com.nightguard.detox.guard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockDecisionEngineTest {

    @Test
    fun `blocks immediately when explicit score is 78 percent or higher`() {
        val engine = BlockDecisionEngine()
        val outcome = engine.evaluate(maxExplicitScore = 0.80f, isPowerSave = false, nowMs = 1_000L)

        assertEquals(BlockAction.BLOCK, outcome.action)
        assertFalse(engine.isInBurst)
        assertEquals(5_000L, outcome.nextDelayMs)
    }

    @Test
    fun `grey zone triggers 1200ms burst and blocks on 2 of 3 hits`() {
        val engine = BlockDecisionEngine()

        val frame1 = engine.evaluate(0.55f, isPowerSave = false, nowMs = 1_000L)
        assertEquals(BlockAction.ENTER_BURST, frame1.action)
        assertEquals(PollingMode.BURST, frame1.pollingMode)
        assertEquals(1_200L, frame1.nextDelayMs)
        assertTrue(engine.isInBurst)

        val frame2 = engine.evaluate(0.20f, isPowerSave = false, nowMs = 2_200L)
        assertEquals(BlockAction.ENTER_BURST, frame2.action)
        assertEquals(1_200L, frame2.nextDelayMs)
        assertTrue(engine.isInBurst)

        val frame3 = engine.evaluate(0.60f, isPowerSave = false, nowMs = 3_400L)
        assertEquals(BlockAction.BLOCK, frame3.action)
        assertFalse(engine.isInBurst)
        assertEquals(5_000L, frame3.nextDelayMs)
    }

    @Test
    fun `slow CPU uses 7500ms cadence and power save uses 9000ms cadence`() {
        val engine = BlockDecisionEngine()

        val slowCpuOutcome = engine.evaluate(0.10f, isPowerSave = false, isSlowCpu = true, nowMs = 1_000L)
        assertEquals(BlockAction.NONE, slowCpuOutcome.action)
        assertEquals(PollingMode.SLOW_CPU, slowCpuOutcome.pollingMode)
        assertEquals(7_500L, slowCpuOutcome.nextDelayMs)

        val f1 = engine.evaluate(0.52f, isPowerSave = true, isSlowCpu = true, nowMs = 2_000L)
        assertEquals(BlockAction.ENTER_BURST, f1.action)
        val f2 = engine.evaluate(0.15f, isPowerSave = true, isSlowCpu = true, nowMs = 3_200L)
        assertEquals(BlockAction.ENTER_BURST, f2.action)
        val f3 = engine.evaluate(0.10f, isPowerSave = true, isSlowCpu = true, nowMs = 4_400L)
        assertEquals(BlockAction.NONE, f3.action)
        assertEquals(PollingMode.POWER_SAVE, f3.pollingMode)
        assertEquals(9_000L, f3.nextDelayMs)
        assertFalse(engine.isInBurst)
    }

    @Test
    fun `post-block cooldown suppresses immediate re-trigger then allows later blocks`() {
        val engine = BlockDecisionEngine(cooldownMs = 3_200L)
        assertEquals(0L, engine.remainingCooldownMs(10_000L))

        val firstBlock = engine.evaluate(0.85f, isPowerSave = false, nowMs = 10_000L)
        assertEquals(BlockAction.BLOCK, firstBlock.action)
        assertEquals(1_200L, engine.remainingCooldownMs(12_000L))

        val duringCooldown = engine.evaluate(0.85f, isPowerSave = false, nowMs = 12_000L)
        assertEquals(BlockAction.NONE, duringCooldown.action)

        assertEquals(0L, engine.remainingCooldownMs(13_500L))
        val afterCooldown = engine.evaluate(0.85f, isPowerSave = false, nowMs = 13_500L)
        assertEquals(BlockAction.BLOCK, afterCooldown.action)
    }
}
