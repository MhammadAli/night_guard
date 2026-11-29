package com.nightguard.detox.guard

import java.nio.ByteBuffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ImagePreprocessorTest {

    private fun makePaddedFrame(
        width: Int,
        height: Int,
        rowPaddingBytes: Int,
        pixelFill: (x: Int, y: Int) -> Triple<Int, Int, Int>
    ): FrameData {
        val rowStride = width * 4 + rowPaddingBytes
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
                buf.put(rowStart + p, 0x7F.toByte())
            }
        }
        return FrameData(buf, width, height, rowStride, pixelStride = 4)
    }

    @Test
        fun `preprocess writes NCHW letterboxed layout with 0_5f gray padding and crops portrait bars`() {
            val preprocessor = ImagePreprocessor()
            // 360x800 portrait: cropped vertical range is [32, 760) -> activeHeight = 728
            // scale = 320 / 728 -> scaledWidth = 158, scaledHeight = 320, padLeft = 81, padTop = 0
            val frame = makePaddedFrame(
                width = 360,
                height = 800,
                rowPaddingBytes = 64,
                        pixelFill = { _, y ->
                    if (y < 32 || y >= 760) Triple(0, 0, 255) else Triple(255, 51, 0)
                }
            )

            val (buf1, transform) = preprocessor.preprocess(frame, cropPortraitMargins = true)
            val (buf2, _) = preprocessor.preprocess(frame, cropPortraitMargins = true)

            assertSame(buf1, buf2)
            assertEquals(1 * 3 * 320 * 320, buf1.remaining())
            assertEquals(158, transform.scaledWidth)
            assertEquals(320, transform.scaledHeight)
            assertEquals(81, transform.padLeft)
            assertEquals(0, transform.padTop)

            val planeSize = 320 * 320
            // Left padded column (x = 10, y = 100) must be 0.5f across R, G, B planes
            val leftPadIdx = 100 * 320 + 10
            assertEquals(0.5f, buf1.get(leftPadIdx), 1e-5f)
            assertEquals(0.5f, buf1.get(planeSize + leftPadIdx), 1e-5f)
            assertEquals(0.5f, buf1.get(2 * planeSize + leftPadIdx), 1e-5f)

            // Right padded column (x = 300, y = 100) must be 0.5f across R, G, B planes
            val rightPadIdx = 100 * 320 + 300
            assertEquals(0.5f, buf1.get(rightPadIdx), 1e-5f)
            assertEquals(0.5f, buf1.get(planeSize + rightPadIdx), 1e-5f)
            assertEquals(0.5f, buf1.get(2 * planeSize + rightPadIdx), 1e-5f)

            // Active pixel at top row (y = 0, x = 160) must reflect cropped content (255, 51, 0), not blue status bar
            val activeTopIdx = 0 * 320 + 160
            assertEquals(1.0f, buf1.get(activeTopIdx), 1e-4f)
            assertEquals(51f / 255f, buf1.get(planeSize + activeTopIdx), 1e-4f)
            assertEquals(0.0f, buf1.get(2 * planeSize + activeTopIdx), 1e-4f)
        }
    }
