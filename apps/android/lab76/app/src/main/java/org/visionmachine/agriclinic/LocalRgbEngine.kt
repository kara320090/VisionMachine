package org.visionmachine.agriclinic

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.security.MessageDigest
import java.time.Instant

class LocalRgbEngine(
    private val context: Context,
    val mode: LocalModelMode = LocalModelMode.DEFAULT_SCHOOL_BALANCED,
    private val reusePairedModel: Boolean = true,
) : AutoCloseable {
    private val env = OrtEnvironment.getEnvironment()
    val modelCard = JSONObject(context.assets.open("vision_rgb_model.json").bufferedReader().use { it.readText() })
    val verifiedManifest: ManifestVerification
    private val inputName: String
    private val outputName: String
    private val session: OrtSession
    private var pairedModel: PairedModel? = null

    private data class PairedModel(val session: OrtSession, val digest: String, val bytes: Int) : AutoCloseable {
        override fun close() = session.close()
    }

    private fun openPairedModel(): PairedModel {
        val weights = context.assets.open("paired_organ_seed17.onnx").use { it.readBytes() }
        val digest = sha(weights)
        check(digest == "4551638dd5af86ddf0e9ba4a1628bed69bac56b1c115e92068c6160959c65d6d")
        return OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            options.setInterOpNumThreads(1)
            PairedModel(env.createSession(weights, options), digest, weights.size)
        }
    }

    data class ManifestVerification(
        val modelMode: String,
        val isExperimental: Boolean,
        val modelFile: String,
        val modelVersion: String,
        val modelSha256: String,
        val modelBytes: Int,
        val storageFormat: String,
        val sourceFp32Sha256: String,
        val primaryAbi: String,
        val supportedAbis: List<String>,
        val inputName: String,
        val inputShape: List<Long>,
        val inputDtype: String,
        val outputName: String,
        val outputShape: List<Long>,
        val outputDtype: String,
        val threshold: Double,
        val displayTemperature: Double,
        val canonicalJpegDecoder: String,
    )

    init {
        val defaultModeId = modelCard.optString("default_mode", LocalModelMode.DEFAULT_SCHOOL_BALANCED.id)
        require(defaultModeId == LocalModelMode.DEFAULT_SCHOOL_BALANCED.id) {
            "기본 모드는 항상 default_school_balanced이어야 합니다: $defaultModeId"
        }

        val modesObj = modelCard.optJSONObject("modes")
        val modeCard = if (modesObj != null && modesObj.has(mode.id)) {
            modesObj.getJSONObject(mode.id)
        } else {
            require(mode == LocalModelMode.DEFAULT_SCHOOL_BALANCED) { "매니페스트에 요청한 분석 모드(${mode.id})가 없습니다." }
            modelCard
        }

        val modelFile = modeCard.getString("model_file")
        val modelVersion = modeCard.getString("model_version")
        val expectedSha = modeCard.getString("model_sha256")
        val storageFormat = modeCard.optString("storage_format", "weights_fp16_cast_to_fp32")
        val isExperimental = modeCard.optBoolean("is_experimental", mode.isExperimental)
        val sourceFp32Sha = modelCard.optString("source_fp32_model_sha256", "")
        val expectedInputName = modelCard.optString("input_name", "image")
        val expectedOutputName = modelCard.optString("output_name", "probabilities")
        val expectedInputShape = jsonLongList(modelCard.getJSONArray("input"))
        val expectedOutputShape = jsonLongList(modelCard.optJSONArray("output_shape") ?: JSONArray(listOf(1, 2)))
        val expectedOutputs = jsonStringList(modelCard.getJSONArray("outputs"))
        val threshold = modelCard.getDouble("threshold")
        val displayTemperature = modelCard.optDouble("display_temperature", ScoreCalibration.DEFAULT_DISPLAY_TEMPERATURE)
        val manifestAbis = jsonStringList(modelCard.getJSONArray("supported_abis"))
        val jpegDecoder = modelCard.optString("canonical_jpeg_decoder", CanonicalJpeg.DECODER_ID)

        require(expectedInputShape == listOf(1L, 3L, 224L, 224L)) { "매니페스트 입력 형태 검증 실패" }
        require(expectedOutputShape == listOf(1L, 2L) && expectedOutputs == listOf("normal", "abnormal")) {
            "매니페스트 출력 스펙 검증 실패"
        }
        require(threshold == 0.5 && displayTemperature > 0.0 && displayTemperature.isFinite()) {
            "매니페스트 임계값/보정 온도 검증 실패"
        }

        val deviceAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        val matchedAbi = deviceAbis.firstOrNull { it in manifestAbis }
            ?: error("지원하지 않는 ABI입니다: ${deviceAbis.joinToString(",")}")

        val modelBytes = context.assets.open(modelFile).use { it.readBytes() }
        val actualSha = sha(modelBytes)
        require(actualSha == expectedSha) { "모델 파일 SHA-256 검증 실패 (${mode.id}): actual=$actualSha expected=$expectedSha" }
        if (modeCard.has("model_bytes")) {
            require(modelBytes.size == modeCard.getInt("model_bytes")) {
                "모델 파일 크기 검증 실패 (${mode.id}): actual=${modelBytes.size} expected=${modeCard.getInt("model_bytes")}"
            }
        }

        OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(minOf(4, Runtime.getRuntime().availableProcessors()))
            options.setInterOpNumThreads(1)
            session = env.createSession(modelBytes, options)
        }

        val inputInfo = session.inputInfo[expectedInputName]?.info as? TensorInfo
            ?: error("ONNX 입력 텐서($expectedInputName) 누락")
        val outputInfo = session.outputInfo[expectedOutputName]?.info as? TensorInfo
            ?: error("ONNX 출력 텐서($expectedOutputName) 누락")
        require(session.inputNames.size == 1 && session.outputNames.size == 1) { "ONNX 입출력 개수 불일치" }
        require(inputInfo.type == OnnxJavaType.FLOAT && inputInfo.shape.toList() == expectedInputShape) {
            "ONNX 입력 형태/자료형 불일치: ${inputInfo.type} ${inputInfo.shape.toList()}"
        }
        require(outputInfo.type == OnnxJavaType.FLOAT && outputInfo.shape.toList() == expectedOutputShape) {
            "ONNX 출력 형태/자료형 불일치: ${outputInfo.type} ${outputInfo.shape.toList()}"
        }

        inputName = expectedInputName
        outputName = expectedOutputName
        verifiedManifest = ManifestVerification(
            modelMode = mode.id,
            isExperimental = isExperimental,
            modelFile = modelFile,
            modelVersion = modelVersion,
            modelSha256 = actualSha,
            modelBytes = modelBytes.size,
            storageFormat = storageFormat,
            sourceFp32Sha256 = sourceFp32Sha,
            primaryAbi = matchedAbi,
            supportedAbis = deviceAbis,
            inputName = inputName,
            inputShape = inputInfo.shape.toList(),
            inputDtype = inputInfo.type.name,
            outputName = outputName,
            outputShape = outputInfo.shape.toList(),
            outputDtype = outputInfo.type.name,
            threshold = threshold,
            displayTemperature = displayTemperature,
            canonicalJpegDecoder = jpegDecoder,
        )
    }

    data class Result(
        val normal: Float,
        val abnormal: Float,
        val elapsedMs: Long,
        val sha256: String,
        val focusScore: Double,
        val decoderUsed: String = CanonicalJpeg.DECODER_ID,
        val inputTensorSha256: String = "",
        val modelMode: String = LocalModelMode.DEFAULT_SCHOOL_BALANCED.id,
        val modelVersion: String = "",
        val modelSha256: String = "",
        val modelBytes: Int = 0,
    )

    data class TwoViewResult(
        val sha256: String,
        val decoderUsed: String,
        val exifOrientation: Int,
        val focusScore: Double,
        val modelMode: String,
        val modelVersion: String,
        val modelSha256: String,
        val modelBytes: Int,
        val centerNormal: Double,
        val centerAbnormal: Double,
        val centerTensorSha256: String,
        val secondViewTriggered: Boolean,
        val fullNormal: Double?,
        val fullAbnormal: Double?,
        val fullTensorSha256: String?,
        val finalNormal: Double,
        val finalAbnormal: Double,
        val passes: Int,
        val decodeMs: Long,
        val centerMs: Long,
        val fullMs: Long,
        val elapsedMs: Long,
        val reviewedAt: String = Instant.now().toString(),
    ) {
        val centerDecisionAbnormal: Boolean get() = centerAbnormal >= DECISION_THRESHOLD
        val finalDecisionAbnormal: Boolean get() = finalAbnormal >= DECISION_THRESHOLD

        fun json(): JSONObject = JSONObject()
            .put("policy", CONDITIONAL_2VIEW_POLICY)
            .put("trigger_band", JSONArray(listOf(CONDITIONAL_2VIEW_BAND_LOW, CONDITIONAL_2VIEW_BAND_HIGH)))
            .put("trigger_inclusive", true)
            .put("letterbox_rgb", JSONArray(RgbPreprocessor.LETTERBOX_RGB.toList()))
            .put("resize_method", "pillow_bicubic_reducing_gap_none")
            .put("decision_threshold", DECISION_THRESHOLD)
            .put("sha256", sha256)
            .put("decoder", decoderUsed)
            .put("exif_orientation", exifOrientation)
            .put("model_mode", modelMode)
            .put("model_version", modelVersion)
            .put("model_sha256", modelSha256)
            .put("model_bytes", modelBytes)
            .put("single_view_normal", centerNormal)
            .put("single_view_score", centerAbnormal)
            .put("single_view_flagged", centerDecisionAbnormal)
            .put("single_tensor_sha256", centerTensorSha256)
            .put("second_view_triggered", secondViewTriggered)
            .put("second_view_normal", fullNormal ?: JSONObject.NULL)
            .put("second_view_score", fullAbnormal ?: JSONObject.NULL)
            .put("second_tensor_sha256", fullTensorSha256 ?: JSONObject.NULL)
            .put("final_normal", finalNormal)
            .put("final_score", finalAbnormal)
            .put("final_flagged", finalDecisionAbnormal)
            .put("passes", passes)
            .put("decode_ms", decodeMs)
            .put("single_view_ms", centerMs)
            .put("second_view_ms", fullMs)
            .put("elapsed_ms", elapsedMs)
            .put("reviewed_at", reviewedAt)
    }

    private data class DecodedInput(
        val bitmap: Bitmap,
        val orientation: Int,
        val fileSha256: String,
        val decoderUsed: String,
    )

    private fun decodeUri(uri: Uri): DecodedInput {
        val digest = MessageDigest.getInstance("SHA-256")
        val rawBuffer = ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)!!.use { stream ->
            val buffer = ByteArray(65536)
            var total = 0L
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                total += n
                require(total <= MAX_FILE_BYTES) { "사진 파일은 24MB 이하를 선택해 주세요." }
                digest.update(buffer, 0, n)
                rawBuffer.write(buffer, 0, n)
            }
        }
        val fileBytes = rawBuffer.toByteArray()
        require(fileBytes.isNotEmpty()) { "비어 있는 사진 파일입니다." }
        val fileSha256 = digest.digest().joinToString("") { "%02x".format(it) }

        val orientation = runCatching {
            ExifInterface(fileBytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
        }.getOrDefault(1)

        val decoderUsed: String
        val bitmap: Bitmap
        if (CanonicalJpeg.isJpeg(fileBytes)) {
            val size = CanonicalJpeg.dims(fileBytes)
            require(size != null && size.size == 2 && size[0] > 0 && size[1] > 0) {
                "읽을 수 없는 JPEG 사진이거나 2,400만 화소·비율 제한을 넘었습니다."
            }
            require(size[0].toLong() * size[1] <= MAX_PIXELS) { "읽을 수 없는 사진이거나 2,400만 화소를 넘었습니다." }
            require(maxOf(size[0], size[1]) <= MAX_DIMENSION && maxOf(size[0], size[1]).toDouble() / minOf(size[0], size[1]) <= MAX_ASPECT_RATIO) {
                "사진의 가로·세로 비율이나 크기가 지원 범위를 넘었습니다."
            }
            val decoded = Bitmap.createBitmap(size[0], size[1], Bitmap.Config.ARGB_8888)
            val ok = try {
                CanonicalJpeg.fill(fileBytes, decoded)
            } catch (t: Throwable) {
                decoded.recycle()
                throw t
            }
            if (!ok) {
                decoded.recycle()
                error("JPEG 사진을 읽을 수 없습니다.")
            }
            bitmap = decoded
            decoderUsed = CanonicalJpeg.DECODER_ID
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(fileBytes, 0, fileBytes.size, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight <= MAX_PIXELS) {
                "읽을 수 없는 사진이거나 2,400만 화소를 넘었습니다."
            }
            require(maxOf(bounds.outWidth, bounds.outHeight) <= MAX_DIMENSION && maxOf(bounds.outWidth, bounds.outHeight).toDouble() / minOf(bounds.outWidth, bounds.outHeight) <= MAX_ASPECT_RATIO) {
                "사진의 가로·세로 비율이나 크기가 지원 범위를 넘었습니다."
            }
            val options = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
                inPremultiplied = false
            }
            bitmap = BitmapFactory.decodeByteArray(fileBytes, 0, fileBytes.size, options)
                ?: error("사진을 읽을 수 없습니다.")
            decoderUsed = CanonicalJpeg.NON_JPEG_DECODER_ID
        }
        return DecodedInput(bitmap, orientation, fileSha256, decoderUsed)
    }

    /** A typed, read-only tomato comparison in the isolated test APK. */
    fun analyzePairedTomato(uri: Uri, crop: String, organ: PhotoOrgan): TwoViewResult {
        require(crop == "tomato" && organ != PhotoOrgan.UNSPECIFIED)
        val before = android.os.SystemClock.elapsedRealtime()
        val decoded = decodeUri(uri)
        val input = try {
            preprocess(decoded.bitmap, decoded.orientation, requireDetail = true)
        } finally {
            decoded.bitmap.recycle()
        }
        val ready = android.os.SystemClock.elapsedRealtime()
        val model = if (reusePairedModel) {
            pairedModel ?: openPairedModel().also { pairedModel = it }
        } else {
            openPairedModel()
        }
        val scores = try {
            OnnxTensor.createTensor(env, FloatBuffer.wrap(input), longArrayOf(1, 3, 224, 224)).use { tensor ->
                model.session.run(mapOf("image" to tensor)).use { output ->
                    @Suppress("UNCHECKED_CAST")
                    (output[0].value as Array<FloatArray>)[0].copyOf()
                }
            }
        } finally {
            if (!reusePairedModel) model.close()
        }
        check(scores.size == 3 && scores.all { it.isFinite() && it in 0f..1f })
        val selected = scores[if (organ == PhotoOrgan.FRUIT) 1 else 2].toDouble()
        val done = android.os.SystemClock.elapsedRealtime()
        return TwoViewResult(
            sha256 = decoded.fileSha256, decoderUsed = decoded.decoderUsed, exifOrientation = decoded.orientation,
            focusScore = 0.0, modelMode = "paired_organ_seed17_r53", modelVersion = "paired_organ_seed17_r53",
            modelSha256 = model.digest, modelBytes = model.bytes, centerNormal = 1.0-selected,
            centerAbnormal = selected, centerTensorSha256 = tensorSha256(input), secondViewTriggered = false,
            fullNormal = null, fullAbnormal = null, fullTensorSha256 = null, finalNormal = 1.0-selected,
            finalAbnormal = selected, passes = 1, decodeMs = ready-before, centerMs = done-ready,
            fullMs = 0, elapsedMs = done-before,
        )
    }

    fun analyze(uri: Uri): Result {
        val started = android.os.SystemClock.elapsedRealtime()
        val decoded = decodeUri(uri)
        val x: FloatArray
        val focusScore: Double
        try {
            x = preprocess(decoded.bitmap, decoded.orientation, requireDetail = true)
            val rotated = decoded.orientation in 5..8
            val w = if (rotated) decoded.bitmap.height else decoded.bitmap.width
            val h = if (rotated) decoded.bitmap.width else decoded.bitmap.height
            focusScore = PhotoFocus.measure(w, h) { y, row -> orientedRow(decoded.bitmap, decoded.orientation, y, row) }
        } finally {
            decoded.bitmap.recycle()
        }
        val tensorSha = tensorSha256(x)
        val probabilities = predictTensor(x)
        return Result(
            normal = probabilities[0],
            abnormal = probabilities[1],
            elapsedMs = android.os.SystemClock.elapsedRealtime() - started,
            sha256 = decoded.fileSha256,
            focusScore = focusScore,
            decoderUsed = decoded.decoderUsed,
            inputTensorSha256 = tensorSha,
            modelMode = verifiedManifest.modelMode,
            modelVersion = verifiedManifest.modelVersion,
            modelSha256 = verifiedManifest.modelSha256,
            modelBytes = verifiedManifest.modelBytes,
        )
    }

    /**
     * Offline conditional 2-view analysis matching server 0.7.7-submission:
     *  - Decodes RGB once via canonical stb_image (STBI_NO_SIMD) + EXIF transpose.
     *  - Pass 1: standard center-crop 224x224 view.
     *  - Pass 2 (only if single_view_score in [0.09759829193353653, 0.9024017080664635] inclusive):
     *    full-photo letterbox(124,116,104) 224x224 view, fused by (center + full) / 2.
     */
    fun analyzeConditionalTwoView(uri: Uri, computeFocus: Boolean = true): TwoViewResult {
        val t0 = android.os.SystemClock.elapsedRealtime()
        val decoded = decodeUri(uri)
        val tDecode = android.os.SystemClock.elapsedRealtime()
        try {
            val x1 = preprocess(decoded.bitmap, decoded.orientation, requireDetail = true)
            val focusScore = if (computeFocus) {
                val rotated = decoded.orientation in 5..8
                val w = if (rotated) decoded.bitmap.height else decoded.bitmap.width
                val h = if (rotated) decoded.bitmap.width else decoded.bitmap.height
                PhotoFocus.measure(w, h) { y, row -> orientedRow(decoded.bitmap, decoded.orientation, y, row) }
            } else Double.NaN
            val t1Sha = tensorSha256(x1)
            val p1 = predictTensor(x1)
            val tPass1 = android.os.SystemClock.elapsedRealtime()

            val n1 = p1[0].toDouble()
            val s1 = p1[1].toDouble()
            val triggered = inConditionalTwoViewBand(s1)

            val fullNormal: Double?
            val fullAbnormal: Double?
            val fullTensorSha: String?
            val finalNormal: Double
            val finalAbnormal: Double
            val passes: Int
            val fullMs: Long
            val tEnd: Long

            if (triggered) {
                val x2 = preprocessFullView(decoded.bitmap, decoded.orientation)
                val t2Sha = tensorSha256(x2)
                val p2 = predictTensor(x2)
                val tPass2 = android.os.SystemClock.elapsedRealtime()
                val n2 = p2[0].toDouble()
                val s2 = p2[1].toDouble()
                fullNormal = n2
                fullAbnormal = s2
                fullTensorSha = t2Sha
                finalNormal = (n1 + n2) / 2.0
                finalAbnormal = (s1 + s2) / 2.0
                passes = 2
                fullMs = tPass2 - tPass1
                tEnd = tPass2
            } else {
                fullNormal = null
                fullAbnormal = null
                fullTensorSha = null
                finalNormal = n1
                finalAbnormal = s1
                passes = 1
                fullMs = 0L
                tEnd = tPass1
            }

            return TwoViewResult(
                sha256 = decoded.fileSha256,
                decoderUsed = decoded.decoderUsed,
                exifOrientation = decoded.orientation,
                focusScore = focusScore,
                modelMode = verifiedManifest.modelMode,
                modelVersion = verifiedManifest.modelVersion,
                modelSha256 = verifiedManifest.modelSha256,
                modelBytes = verifiedManifest.modelBytes,
                centerNormal = n1,
                centerAbnormal = s1,
                centerTensorSha256 = t1Sha,
                secondViewTriggered = triggered,
                fullNormal = fullNormal,
                fullAbnormal = fullAbnormal,
                fullTensorSha256 = fullTensorSha,
                finalNormal = finalNormal,
                finalAbnormal = finalAbnormal,
                passes = passes,
                decodeMs = tDecode - t0,
                centerMs = tPass1 - tDecode,
                fullMs = fullMs,
                elapsedMs = tEnd - t0,
            )
        } finally {
            decoded.bitmap.recycle()
        }
    }

    /**
     * Explicit verified tomato leaf specialist route (r35/leaves fixed school-val-best seed2026).
     * Strictly requires mode == TOMATO_LEAF_SEED2026, cropCode == "tomato", and typed organ == PhotoOrgan.LEAF.
     * Uses unchanged 0.50 decision threshold and fixed conditional 2-view band on canonical stb_image RGB.
     */
    fun analyzeTomatoLeafSpecialist(
        uri: Uri,
        cropCode: String?,
        organ: PhotoOrgan,
        computeFocus: Boolean = true,
    ): TwoViewResult {
        require(mode == LocalModelMode.TOMATO_LEAF_SEED2026) {
            "토마토 잎 전용 경로는 tomato_leaf_seed2026 엔진으로만 실행할 수 있어요."
        }
        require(cropCode == "tomato") {
            "토마토 잎 전용 경로는 토마토 작물에서만 사용할 수 있어요 (현재: ${cropCode ?: "미지정"})."
        }
        require(organ == PhotoOrgan.LEAF) {
            "토마토 잎 전용 경로는 촬영 부위를 '토마토 잎'으로 직접 선택한 경우에만 실행해요 (현재: ${organ.labelKo})."
        }
        return analyzeConditionalTwoView(uri, computeFocus = computeFocus)
    }

    /** Utility for tensor-parity audits: returns (centerTensorSha256, fullTensorSha256) from one canonical decode. */
    fun computeBothViewTensorShas(uri: Uri): Triple<String, String, String> {
        val decoded = decodeUri(uri)
        try {
            val x1 = preprocess(decoded.bitmap, decoded.orientation, requireDetail = true)
            val x2 = preprocessFullView(decoded.bitmap, decoded.orientation)
            return Triple(decoded.fileSha256, tensorSha256(x1), tensorSha256(x2))
        } finally {
            decoded.bitmap.recycle()
        }
    }

    fun predictTensor(x: FloatArray): FloatArray {
        OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(1, 3, 224, 224)).use { input ->
            session.run(mapOf(inputName to input)).use { results ->
                @Suppress("UNCHECKED_CAST")
                val p = (results[0].value as Array<FloatArray>)[0]
                require(p.size == 2 && p.all { it.isFinite() && it in 0f..1f } && kotlin.math.abs(p.sum() - 1) < 1e-4)
                return p.copyOf()
            }
        }
    }

    companion object {
        private const val MAX_FILE_BYTES = 24L * 1024 * 1024
        private const val MAX_PIXELS = 24_000_000L
        private const val MAX_DIMENSION = 16384
        private const val MAX_ASPECT_RATIO = 40.0

        // Validation-selected (1,898 school val photos, r33/view_selection.json) conditional 2-view band (inclusive)
        const val CONDITIONAL_2VIEW_POLICY = "conditional_2view_val1898_r33"
        const val CONDITIONAL_2VIEW_BAND_LOW = 0.09759829193353653
        const val CONDITIONAL_2VIEW_BAND_HIGH = 0.9024017080664635
        const val DECISION_THRESHOLD = 0.5

        fun inConditionalTwoViewBand(score: Double): Boolean =
            score in CONDITIONAL_2VIEW_BAND_LOW..CONDITIONAL_2VIEW_BAND_HIGH

        fun openSelected(context: Context): LocalRgbEngine =
            LocalRgbEngine(context, LocalModelSettings(context).get())

        fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        fun tensorSha256(tensor: FloatArray): String {
            val bb = ByteBuffer.allocate(tensor.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            bb.asFloatBuffer().put(tensor)
            return sha(bb.array())
        }

        const val RETAKE_FLAT = "사진 중앙이 한 가지 색입니다. 잎이나 열매를 다시 촬영해 주세요."

        private fun jsonLongList(array: JSONArray): List<Long> = (0 until array.length()).map { array.getLong(it) }
        private fun jsonStringList(array: JSONArray): List<String> = (0 until array.length()).map { array.getString(it) }

        private fun orientedRow(bitmap: Bitmap, orientation: Int, y: Int, row: IntArray) {
            if (orientation !in 5..8) {
                val sy = if (orientation == 3 || orientation == 4) bitmap.height - 1 - y else y
                bitmap.getPixels(row, 0, bitmap.width, 0, sy, bitmap.width, 1)
                if (orientation == 2 || orientation == 3) row.reverse()
            } else {
                val sx = if (orientation == 7 || orientation == 8) bitmap.width - 1 - y else y
                bitmap.getPixels(row, 0, 1, sx, 0, 1, bitmap.height)
                if (orientation == 6 || orientation == 7) row.reverse()
            }
        }

        fun preprocess(bitmap: Bitmap, orientation: Int, requireDetail: Boolean = false): FloatArray {
            val rotated = orientation in 5..8
            val w = if (rotated) bitmap.height else bitmap.width
            val h = if (rotated) bitmap.width else bitmap.height
            val rgb = RgbPreprocessor.cropRgb(w, h) { y, row -> orientedRow(bitmap, orientation, y, row) }
            if (requireDetail) {
                require((3 until rgb.size).any { rgb[it] != rgb[it % 3] }) { RETAKE_FLAT }
            }
            return RgbPreprocessor.normalize(rgb)
        }

        fun preprocessFullView(bitmap: Bitmap, orientation: Int): FloatArray {
            val rotated = orientation in 5..8
            val w = if (rotated) bitmap.height else bitmap.width
            val h = if (rotated) bitmap.width else bitmap.height
            val rgb = RgbPreprocessor.letterboxRgb(w, h) { y, row -> orientedRow(bitmap, orientation, y, row) }
            return RgbPreprocessor.normalize(rgb)
        }
    }

    override fun close() {
        val active = pairedModel
        pairedModel = null
        try {
            active?.close()
        } finally {
            session.close()
        }
    }
}
