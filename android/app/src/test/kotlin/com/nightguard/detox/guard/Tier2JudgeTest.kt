package com.nightguard.detox.guard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Tier2JudgeTest {

    private val fullLetterbox = ImagePreprocessor.computeLetterboxTransform(320, 320, 320)

    private fun setAnchor(
        output: FloatArray,
        anchor: Int,
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        classScores: Map<Int, Float>
    ) {
        val anchors = Tier2Judge.NUM_ANCHORS
        output[anchor] = cx
        output[anchors + anchor] = cy
        output[2 * anchors + anchor] = w
        output[3 * anchors + anchor] = h
        for ((classId, score) in classScores) {
            output[(4 + classId) * anchors + anchor] = score
        }
    }

    @Test
    fun `decodes primary explicit IDs and ignores covered or non-explicit dominant classes`() {
        val output = FloatArray(Tier2Judge.OUTPUT_CHANNELS * Tier2Judge.NUM_ANCHORS)
        setAnchor(output, 0, cx = 160f, cy = 160f, w = 80f, h = 80f, classScores = mapOf(3 to 0.85f))
        setAnchor(output, 1, cx = 60f, cy = 60f, w = 80f, h = 80f, classScores = mapOf(16 to 0.88f, 3 to 0.72f))
        setAnchor(output, 2, cx = 240f, cy = 80f, w = 80f, h = 80f, classScores = mapOf(1 to 0.99f))
        setAnchor(output, 3, cx = 80f, cy = 240f, w = 70f, h = 70f, classScores = mapOf(14 to 0.62f))

        val result = Tier2Judge.decodeYoloV8Output(output, fullLetterbox, strictMode = false)
        assertEquals(2, result.detections.size)
        assertEquals(0.85f, result.maxExplicitScore, 1e-4f)
        assertEquals(3, result.topClassId)
        assertEquals("FEMALE_BREAST_EXPOSED", result.topLabel)
    }

    @Test
    fun `applies NMS with IoU 0_45 and keeps non-overlapping boxes`() {
        val output = FloatArray(Tier2Judge.OUTPUT_CHANNELS * Tier2Judge.NUM_ANCHORS)
        setAnchor(output, 10, cx = 150f, cy = 150f, w = 100f, h = 100f, classScores = mapOf(4 to 0.91f))
        setAnchor(output, 11, cx = 155f, cy = 155f, w = 100f, h = 100f, classScores = mapOf(4 to 0.80f))
        setAnchor(output, 12, cx = 260f, cy = 260f, w = 60f, h = 60f, classScores = mapOf(6 to 0.74f))

        val result = Tier2Judge.decodeYoloV8Output(output, fullLetterbox, strictMode = false)
        assertEquals(2, result.detections.size)
        assertEquals(4, result.detections[0].classId)
        assertEquals(0.91f, result.detections[0].score, 1e-4f)
        assertEquals(6, result.detections[1].classId)
    }

    @Test
        fun `keeps inline mobile browser boxes at least 0_35 percent and drops tiny noise`() {
            // 360x728 cropped portrait -> scaledWidth=158, scaledHeight=320, activeArea=50560
            // 0.35% of 50560 = 176.96 px^2.
            // 25x25 box = 625 px^2 (1.24% >= 0.35%) -> kept; 10x10 box = 100 px^2 (0.20% < 0.35%) -> dropped.
            val portraitLetterbox = ImagePreprocessor.computeLetterboxTransform(360, 728, 320)
            val output = FloatArray(Tier2Judge.OUTPUT_CHANNELS * Tier2Judge.NUM_ANCHORS)
            setAnchor(output, 5, cx = 160f, cy = 160f, w = 25f, h = 25f, classScores = mapOf(3 to 0.80f))
            setAnchor(output, 6, cx = 160f, cy = 80f, w = 10f, h = 10f, classScores = mapOf(3 to 0.95f))

            val result = Tier2Judge.decodeYoloV8Output(output, portraitLetterbox, strictMode = false)
            assertEquals(1, result.detections.size)
            assertEquals(0.80f, result.maxExplicitScore, 1e-4f)
        }

        @Test
            fun `strict mode class 2 BUTTOCKS_EXPOSED requires strictMode, score at least 0_78, and area at least 1_5 percent`() {
                val output = FloatArray(Tier2Judge.OUTPUT_CHANNELS * Tier2Judge.NUM_ANCHORS)
                // Area = 45*45 / (320*320) = 1.98% (>= 1.5%), score = 0.80f (>= 0.78f) -> kept in strict
                setAnchor(output, 1, cx = 160f, cy = 160f, w = 45f, h = 45f, classScores = mapOf(2 to 0.80f))
                // Area = 30*30 / 102400 = 0.88% (< 1.5%), score = 0.90f -> rejected even in strict
                setAnchor(output, 2, cx = 60f, cy = 60f, w = 30f, h = 30f, classScores = mapOf(2 to 0.90f))
                // Area = 60*60 / 102400 = 3.51%, score = 0.72f (< 0.78f) -> rejected even in strict
                setAnchor(output, 3, cx = 260f, cy = 260f, w = 60f, h = 60f, classScores = mapOf(2 to 0.72f))

                val nonStrict = Tier2Judge.decodeYoloV8Output(output, fullLetterbox, strictMode = false)
                assertTrue(nonStrict.detections.isEmpty())

                val strict = Tier2Judge.decodeYoloV8Output(output, fullLetterbox, strictMode = true)
                assertEquals(1, strict.detections.size)
                assertEquals(2, strict.detections[0].classId)
                assertEquals(0.80f, strict.maxExplicitScore, 1e-4f)
            }

            @Test
            fun `idle release threshold constant is 150 seconds`() {
                assertEquals(150_000L, Tier2Judge.IDLE_RELEASE_MS)
            }
        }
