package com.nightguard.detox.guard

import kotlin.math.abs

/**
 * Lightweight 32x32 grayscale Mean Absolute Difference (MAD) gate.
 * Trims portrait status/navigation bar strips so clock updates don't wake inference,
 * and skips FLAG_SECURE all-black surfaces.
 */
class FrameDiffGate(
    private val madThreshold: Float = DEFAULT_MAD_THRESHOLD
) {
    companion object {
        const val GRID_SIZE = 32
        const val SAMPLE_COUNT = GRID_SIZE * GRID_SIZE
        const val DEFAULT_MAD_THRESHOLD = 5.0f

        internal fun activeVerticalRange(width: Int, height: Int): Pair<Int, Int> {
            return if (height > (width * 14) / 10) {
                val yStart = (height * 0.04f).toInt().coerceIn(0, height - 1)
                val yEnd = (height * 0.95f).toInt().coerceIn(yStart + 1, height)
                Pair(yStart, yEnd)
            } else {
                Pair(0, height)
            }
        }
    }

    private var prevGrid = IntArray(SAMPLE_COUNT)
    private var currGrid = IntArray(SAMPLE_COUNT)
    private var hasPrevFrame = false

    fun shouldProcessFrame(frame: FrameData): Boolean =
        evaluateFrame(frame) == FrameDiffDecision.PROCESS

    fun evaluateFrame(frame: FrameData): FrameDiffDecision {
        if (frame.width <= 0 || frame.height <= 0 || frame.pixelStride < 3) {
            return FrameDiffDecision.SKIP_UNCHANGED
        }

        val (yStart, yEnd) = activeVerticalRange(frame.width, frame.height)
        val activeHeight = (yEnd - yStart).coerceAtLeast(1)
        val buf = frame.buffer
        val capacity = buf.capacity()
        var maxLuma = 0
        var idx = 0

        for (gy in 0 until GRID_SIZE) {
            val srcY = (yStart + (((gy + 0.5f) * activeHeight) / GRID_SIZE).toInt())
                .coerceIn(yStart, yEnd - 1)
            val rowBase = srcY * frame.rowStride
            for (gx in 0 until GRID_SIZE) {
                val srcX = (((gx + 0.5f) * frame.width) / GRID_SIZE).toInt().coerceIn(0, frame.width - 1)
                val offset = rowBase + srcX * frame.pixelStride
                if (offset + 2 >= capacity) {
                    currGrid[idx++] = 0
                    continue
                }
                val r = buf.get(offset).toInt() and 0xFF
                val g = buf.get(offset + 1).toInt() and 0xFF
                val b = buf.get(offset + 2).toInt() and 0xFF
                val luma = (77 * r + 150 * g + 29 * b) shr 8
                if (luma > maxLuma) maxLuma = luma
                currGrid[idx++] = luma
            }
        }

        if (maxLuma == 0) {
            return FrameDiffDecision.SKIP_SECURE_BLACK
        }

        if (!hasPrevFrame) {
            swapGrids()
            hasPrevFrame = true
            return FrameDiffDecision.PROCESS
        }

        var totalAbsDiff = 0L
        for (i in 0 until SAMPLE_COUNT) {
            totalAbsDiff += abs(currGrid[i] - prevGrid[i])
        }
        val mad = totalAbsDiff.toFloat() / SAMPLE_COUNT

        return if (mad >= madThreshold) {
            swapGrids()
            FrameDiffDecision.PROCESS
        } else {
            FrameDiffDecision.SKIP_UNCHANGED
        }
    }

    fun reset() {
        hasPrevFrame = false
    }

    private fun swapGrids() {
        val tmp = prevGrid
        prevGrid = currGrid
        currGrid = tmp
    }
}
