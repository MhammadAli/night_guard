package com.nightguard.detox.guard

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Zero-allocation image preprocessor backed by a pre-allocated direct FloatBuffer:
 * - NCHW [1, 3, 320, 320] Float32 RGB in [0.0f, 1.0f], letterboxed with 0.5f neutral gray.
 * Trims portrait status/navigation bar margins before letterboxing for higher viewport resolution.
 */
class ImagePreprocessor {

    companion object {
        const val MODEL_SIZE = GuardConstants.MODEL_INPUT_SIZE
        const val PLANE_SIZE = MODEL_SIZE * MODEL_SIZE
        const val FLOAT_COUNT = 1 * 3 * PLANE_SIZE
        const val LETTERBOX_PAD_VALUE = 0.5f
        private const val INV_255 = 1.0f / 255.0f

        fun computeLetterboxTransform(
            srcWidth: Int,
            srcHeight: Int,
                    targetSize : Int = MODEL_SIZE
        ): LetterboxTransform {
            val safeW = srcWidth.coerceAtLeast(1)
            val safeH = srcHeight.coerceAtLeast(1)
            val scale = min(targetSize.toFloat() / safeW, targetSize.toFloat() / safeH)
            val scaledW = (safeW * scale).roundToInt().coerceIn(1, targetSize)
            val scaledH = (safeH * scale).roundToInt().coerceIn(1, targetSize)
            val padLeft = (targetSize - scaledW) / 2
            val padTop = (targetSize - scaledH) / 2
            return LetterboxTransform(
                srcWidth = safeW,
                srcHeight = safeH,
                targetSize = targetSize,
                scale = scale,
                padLeft = padLeft,
                padTop = padTop,
                scaledWidth = scaledW,
                scaledHeight = scaledH
            )
        }
    }

    val nchwBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(FLOAT_COUNT * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private val neutralGrayPlane = FloatArray(PLANE_SIZE) { LETTERBOX_PAD_VALUE }

        fun preprocess(
            frame: FrameData,
            cropPortraitMargins: Boolean = true
        ): Pair<FloatBuffer, LetterboxTransform> {
            val w = frame.width.coerceAtLeast(1)
            val h = frame.height.coerceAtLeast(1)
                val (yStart, yEnd) = if (cropPortraitMargins) {
                    FrameDiffGate.activeVerticalRange(w, h)
                } else {
                    Pair(0, h)
                }
            val activeHeight = (yEnd - yStart).coerceAtLeast(1)
            val transform = computeLetterboxTransform(w, activeHeight, MODEL_SIZE)

                val srcBuf = frame.buffer
                val capacity = srcBuf.capacity()
                val rowStride = frame.rowStride
                val pixelStride = frame.pixelStride

                nchwBuffer.clear()
                nchwBuffer.position(0)
                nchwBuffer.put(neutralGrayPlane)
                nchwBuffer.put(neutralGrayPlane)
                nchwBuffer.put(neutralGrayPlane)

                val padLeft = transform.padLeft
                val padTop = transform.padTop
                val scaledW = transform.scaledWidth
                val scaledH = transform.scaledHeight
                val gPlaneOffset = PLANE_SIZE
                val bPlaneOffset = PLANE_SIZE * 2

                for (dy in 0 until scaledH) {
                    val srcY = (yStart + (((dy + 0.5f) * activeHeight) / scaledH).toInt())
                        .coerceIn(yStart, yEnd - 1)
                    val rowBase = srcY * rowStride
                    val dstRowBase = (padTop + dy) * MODEL_SIZE + padLeft
                    for (dx in 0 until scaledW) {
                        val srcX = (((dx + 0.5f) * w) / scaledW).toInt().coerceIn(0, w - 1)
                        val offset = rowBase + srcX * pixelStride
                        val planeIdx = dstRowBase + dx
                        if (offset + 2 < capacity) {
                            nchwBuffer.put(planeIdx, (srcBuf.get(offset).toInt() and 0xFF) * INV_255)
                            nchwBuffer.put(gPlaneOffset + planeIdx, (srcBuf.get(offset + 1).toInt() and 0xFF) * INV_255)
                            nchwBuffer.put(bPlaneOffset + planeIdx, (srcBuf.get(offset + 2).toInt() and 0xFF) * INV_255)
                        }
                    }
                }

                nchwBuffer.position(0)
                nchwBuffer.limit(FLOAT_COUNT)
                return Pair(nchwBuffer, transform)
            }
        }
