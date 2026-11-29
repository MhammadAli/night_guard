package com.nightguard.detox.guard

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameDiffGateTest {

    private fun makeRgbaFrame(
        width: Int,
        height: Int,
        rowStride: Int = width * 4,
        pixelFill: (x: Int, y: Int) -> Triple<Int, Int, Int>,
        paddingByteFill: (y: Int, padOffset: Int) -> Byte = { _, _ -> 0 }
    ): FrameData {
        val buf = ByteBuffer.allocateDirect(height * rowStride)
        for (y in 0 until height) {
            val rowStart = y * rowStride
            for (x in 0 until width) {
                val (r, g, b) = pixelFill(x, y)
                val off = rowStart + x * 4
                buf.put(off, r.toByte())
                buf.put(off + 1, g.toByte())
                buf.put(off + 2, b.toByte())
                buf.put(off + 3, 255.toByte())
            }
            for (p in (width * 4) until rowStride) {
                buf.put(rowStart + p, paddingByteFill(y, p))
            }
        }
        return FrameData(buf, width, height, rowStride, pixelStride = 4)
    }

    @Test
    fun `first valid frame processes, identical frame skips, changed frame processes`() {
        val gate = FrameDiffGate(madThreshold = 5.0f)
        val frame1 = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(100, 100, 100) })
        val frame2 = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(101, 101, 101) })
        val frame3 = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(130, 130, 130) })

        assertTrue(gate.shouldProcessFrame(frame1))
        assertFalse(gate.shouldProcessFrame(frame2))
        assertTrue(gate.shouldProcessFrame(frame3))
    }

    @Test
    fun `ignores rowStride padding garbage when active pixels are unchanged`() {
        val gate = FrameDiffGate(madThreshold = 5.0f)
        val width = 64
        val height = 64
        val rowStride = width * 4 + 64

        val frameA = makeRgbaFrame(
            width = width,
            height = height,
            rowStride = rowStride,
            pixelFill = { x, y -> Triple((x * 3) % 255, (y * 2) % 255, 80) },
            paddingByteFill = { _, _ -> 0x11.toByte() }
        )
        val frameB = makeRgbaFrame(
            width = width,
            height = height,
            rowStride = rowStride,
            pixelFill = { x, y -> Triple((x * 3) % 255, (y * 2) % 255, 80) },
            paddingByteFill = { y, p -> ((y * 31 + p * 17) and 0xFF).toByte() }
        )

        assertTrue(gate.shouldProcessFrame(frameA))
        assertFalse(gate.shouldProcessFrame(frameB))
    }

    @Test
    fun `ignores status-bar clock changes in top 4 percent of portrait frame`() {
        val gate = FrameDiffGate(madThreshold = 5.0f)
        val frame1 = makeRgbaFrame(360, 800, pixelFill = { _, _ -> Triple(120, 120, 120) })
        val frame2 = makeRgbaFrame(360, 800, pixelFill = { _, y ->
            if (y < 24) Triple(250, 10, 10) else Triple(120, 120, 120)
        })

        assertTrue(gate.shouldProcessFrame(frame1))
        assertFalse(gate.shouldProcessFrame(frame2))
    }

    @Test
    fun `skips all-black FLAG_SECURE frames without corrupting previous reference`() {
        val gate = FrameDiffGate(madThreshold = 5.0f)
        val normalFrame = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(90, 90, 90) })
        val blackFrame = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(0, 0, 0) })
        val sameNormalFrame = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(90, 90, 90) })

        assertTrue(gate.shouldProcessFrame(normalFrame))
        assertFalse(gate.shouldProcessFrame(blackFrame))
        assertFalse(gate.shouldProcessFrame(sameNormalFrame))
    }

    @Test
    fun `evaluateFrame distinguishes SKIP_SECURE_BLACK, SKIP_UNCHANGED, and PROCESS`() {
        val gate = FrameDiffGate(madThreshold = 5.0f)
        val frame1 = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(100, 100, 100) })
        val blackFrame = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(0, 0, 0) })
        val unchangedFrame = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(101, 101, 101) })
        val changedFrame = makeRgbaFrame(64, 64, pixelFill = { _, _ -> Triple(140, 140, 140) })

        assertEquals(FrameDiffDecision.PROCESS, gate.evaluateFrame(frame1))
        assertEquals(FrameDiffDecision.SKIP_SECURE_BLACK, gate.evaluateFrame(blackFrame))
        assertEquals(FrameDiffDecision.SKIP_UNCHANGED, gate.evaluateFrame(unchangedFrame))
        assertEquals(FrameDiffDecision.PROCESS, gate.evaluateFrame(changedFrame))
    }
}
