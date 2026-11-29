package com.nightguard.detox.guard

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min

/**
 * Lazy-loaded NudeNet v3 320n FP32 YOLOv8 detector using CPU/XNNPACK (never NNAPI).
 * Accelerates natively via ARM NEON FP32 on Android 9+ (including Kirin 710) and auto-releases
 * its OrtSession after 150 seconds of consecutive clean scans or immediately on screen-off.
 */
class Tier2Judge(
    private val context: Context,
    private val idleReleaseMs: Long = IDLE_RELEASE_MS
) : Tier2ObjectJudge {

    companion object {
        const val NUM_ANCHORS = 2100
        const val NUM_CLASSES = 18
        const val OUTPUT_CHANNELS = 4 + NUM_CLASSES
        const val CONFIDENCE_THRESHOLD = 0.25f
        const val NMS_IOU_THRESHOLD = 0.45f
        const val MIN_AREA_RATIO = 0.0035f
        const val STRICT_BUTTOCKS_MIN_SCORE = 0.78f
        const val STRICT_BUTTOCKS_MIN_AREA_RATIO = 0.015f
        const val IDLE_RELEASE_MS = 150_000L

        private val INPUT_SHAPE = longArrayOf(
            1L, 3L, GuardConstants.MODEL_INPUT_SIZE.toLong(), GuardConstants.MODEL_INPUT_SIZE.toLong()
        )

        internal fun decodeYoloV8Output(
            flatOutput: FloatArray,
            letterbox: LetterboxTransform,
            strictMode: Boolean
        ): Tier2Result {
            if (flatOutput.size < OUTPUT_CHANNELS * NUM_ANCHORS) {
                return Tier2Result(emptyList(), 0f, null, null)
            }
            val minX = letterbox.padLeft.toFloat()
            val minY = letterbox.padTop.toFloat()
            val maxX = (letterbox.padLeft + letterbox.scaledWidth).toFloat()
            val maxY = (letterbox.padTop + letterbox.scaledHeight).toFloat()
            val activeArea = letterbox.activeArea
            val candidates = ArrayList<DetectionBox>(16)

            for (anchor in 0 until NUM_ANCHORS) {
                var bestClassId = -1
                var bestScore = 0f
                for (c in 0 until NUM_CLASSES) {
                    val score = flatOutput[(4 + c) * NUM_ANCHORS + anchor]
                    if (score > bestScore) {
                        bestScore = score
                        bestClassId = c
                    }
                }
                if (bestScore < CONFIDENCE_THRESHOLD) continue
                val isPrimary = bestClassId in GuardConstants.PRIMARY_EXPLICIT_CLASS_IDS
                val isStrictButtocks = strictMode && bestClassId == GuardConstants.STRICT_MODE_EXTRA_CLASS_ID
                if (!isPrimary && !isStrictButtocks) continue

                val cx = flatOutput[anchor]
                val cy = flatOutput[NUM_ANCHORS + anchor]
                val w = flatOutput[2 * NUM_ANCHORS + anchor]
                val h = flatOutput[3 * NUM_ANCHORS + anchor]

                val x1 = (cx - w * 0.5f).coerceIn(minX, maxX)
                val y1 = (cy - h * 0.5f).coerceIn(minY, maxY)
                val x2 = (cx + w * 0.5f).coerceIn(minX, maxX)
                val y2 = (cy + h * 0.5f).coerceIn(minY, maxY)
                val areaRatio = ((x2 - x1).coerceAtLeast(0f) * (y2 - y1).coerceAtLeast(0f)) / activeArea
                if (areaRatio < MIN_AREA_RATIO) continue

                candidates.add(
                    DetectionBox(
                        bestClassId,
                        GuardConstants.NUDENET_V3_LABELS[bestClassId],
                        bestScore,
                        x1,
                        y1,
                        x2,
                        y2,
                        areaRatio
                    )
                )
            }
            if (candidates.isEmpty()) return Tier2Result(emptyList(), 0f, null, null)

            candidates.sortByDescending { it.score }
            val filtered = applyNms(candidates, NMS_IOU_THRESHOLD).filter { box ->
                if (box.classId == GuardConstants.STRICT_MODE_EXTRA_CLASS_ID) {
                    strictMode && box.score >= STRICT_BUTTOCKS_MIN_SCORE && box.areaRatio >= STRICT_BUTTOCKS_MIN_AREA_RATIO
                } else {
                    box.classId in GuardConstants.PRIMARY_EXPLICIT_CLASS_IDS
                }
            }
            val top = filtered.maxByOrNull { it.score }
            return Tier2Result(filtered, top?.score ?: 0f, top?.classId, top?.label)
        }

        private fun applyNms(sortedCandidates: List<DetectionBox>, iouThreshold: Float): List<DetectionBox> {
            val suppressed = BooleanArray(sortedCandidates.size)
            val kept = ArrayList<DetectionBox>(sortedCandidates.size)
            for (i in sortedCandidates.indices) {
                if (suppressed[i]) continue
                val a = sortedCandidates[i]
                kept.add(a)
                for (j in i + 1 until sortedCandidates.size) {
                    if (!suppressed[j] && computeIoU(a, sortedCandidates[j]) >= iouThreshold) {
                        suppressed[j] = true
                    }
                }
            }
            return kept
        }

        private fun computeIoU(a: DetectionBox, b: DetectionBox): Float {
            val interW = (min(a.x2, b.x2) - max(a.x1, b.x1)).coerceAtLeast(0f)
            val interH = (min(a.y2, b.y2) - max(a.y1, b.y1)).coerceAtLeast(0f)
            val interArea = interW * interH
            if (interArea <= 0f) return 0f
            val union = (a.x2 - a.x1).coerceAtLeast(0f) * (a.y2 - a.y1).coerceAtLeast(0f) +
                    (b.x2 - b.x1).coerceAtLeast(0f) * (b.y2 - b.y1).coerceAtLeast(0f) - interArea
            return if (union <= 0f) 0f else interArea / union
        }
    }

    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }
    private val sessionLock = Any()
    @Volatile
    private var session: OrtSession? = null
    @Volatile
    private var activeThreads: Int = -1
    @Volatile
    private var inputName: String = "images"
    @Volatile
    private var cleanStreakStartMs: Long = -1L
    @Volatile
    override var lastInferenceMs: Long = 0L
        private set
    private val outputScratch = FloatArray(OUTPUT_CHANNELS * NUM_ANCHORS)

    override val isLoaded: Boolean get() = session != null

    override fun judge(
        nchwBuffer: FloatBuffer,
        letterbox: LetterboxTransform,
        strictMode: Boolean,
        threads: Int,
        nowMs: Long
    ): Tier2Result {
        val buffer = nchwBuffer.duplicate().apply {
            position(0)
            limit(ImagePreprocessor.FLOAT_COUNT)
        }
        val t0 = System.nanoTime()
        synchronized(sessionLock) {
            val activeSession = getOrCreateSession(threads.coerceIn(1, 2))
            OnnxTensor.createTensor(env, buffer, INPUT_SHAPE).use { tensor ->
                activeSession.run(mapOf(inputName to tensor)).use { results ->
                    val outBuf = (results[0] as OnnxTensor).floatBuffer
                    outBuf.rewind()
                    outBuf.get(outputScratch, 0, OUTPUT_CHANNELS * NUM_ANCHORS)
                }
            }
        }
        val result = decodeYoloV8Output(outputScratch, letterbox, strictMode)
        lastInferenceMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(0L)
        if (result.maxExplicitScore >= BlockDecisionEngine.BURST_THRESHOLD) {
            synchronized(sessionLock) {
                cleanStreakStartMs = -1L
            }
        } else {
            onCleanScan(nowMs)
        }
        return result
    }

    override fun onCleanScan(nowMs: Long) {
        synchronized(sessionLock) {
            if (session == null) {
                cleanStreakStartMs = -1L
                return
            }
            if (cleanStreakStartMs < 0L) {
                cleanStreakStartMs = nowMs
            } else if (nowMs - cleanStreakStartMs >= idleReleaseMs) {
                releaseSessionLocked()
            }
        }
    }

    override fun releaseSession() = synchronized(sessionLock) { releaseSessionLocked() }

    override fun close() = releaseSession()

    private fun releaseSessionLocked() {
        runCatching { session?.close() }
        session = null
        activeThreads = -1
        cleanStreakStartMs = -1L
    }

    private fun getOrCreateSession(threads: Int): OrtSession {
        session?.let { if (activeThreads == threads) return it }
        synchronized(sessionLock) {
            session?.let {
                if (activeThreads == threads) return it
                runCatching { it.close() }
                session = null
            }
            val modelFile = ModelAssetStager.stageModel(context, GuardConstants.NUDENET_MODEL_ASSET)
            val opts = OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                var xnnpackEnabled = false
                runCatching {
                    addXnnpack(mapOf("intra_op_num_threads" to threads.toString()))
                    xnnpackEnabled = true
                }
                if (xnnpackEnabled) {
                    setIntraOpNumThreads(1)
                    runCatching { addConfigEntry("session.intra_op.allow_spinning", "0") }
                } else {
                    setIntraOpNumThreads(threads)
                }
            }
            val created = opts.use { env.createSession(modelFile.absolutePath, it) }
            inputName = created.inputNames.firstOrNull() ?: "images"
            activeThreads = threads
            session = created
            return created
        }
    }
}
