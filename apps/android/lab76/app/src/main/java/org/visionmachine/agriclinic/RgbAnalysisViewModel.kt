package org.visionmachine.agriclinic

import ai.onnxruntime.OrtException
import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.Executors

data class AnalysisPhotoItem(
    val uri: Uri,
    val reference: CaptureRecord,
    val status: String = "대기",
    val result: RgbRecord? = null,
    val error: String? = null,
    val unconfirmedServerId: String? = null,
)

class RgbAnalysisViewModel(app: Application) : AndroidViewModel(app) {
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val store = RgbHistory(app)
    private var engine: LocalRgbEngine? = null
    private val serverSettings = ServerSettings(app)
    private val automaticSettings = AutomaticServerSettings(app)
    private val automaticConnection = AutomaticServerConnection(app)
    private val localModelSettings = LocalModelSettings(app)
    private var serverConfig: ServerConfig? = null
    var serverMode by mutableStateOf(automaticSettings.mode() != "local"); private set
    var serverConnected by mutableStateOf(false); private set
    var serverAddress by mutableStateOf(""); private set
    var localModelMode by mutableStateOf(localModelSettings.get()); private set
    var activeModelSha256 by mutableStateOf(""); private set
    var activeModelVersion by mutableStateOf(""); private set
    @Volatile private var cleared = false
    var ready by mutableStateOf(false); private set
    var busy by mutableStateOf(true); private set
    var message by mutableStateOf("기기에서 사진 확인할 준비를 하고 있어요."); private set
    var items by mutableStateOf<List<AnalysisPhotoItem>>(emptyList()); private set
    val selected get() = items.map { it.uri }
    var focusIndex by mutableStateOf(0); private set
    var defaultCrop by mutableStateOf("tomato"); private set
    var selectedOrgan by mutableStateOf(PhotoOrgan.UNSPECIFIED); private set
    var cameraPending by mutableStateOf(false); private set
    private val settings = app.getSharedPreferences("analysis_settings_v1", Application.MODE_PRIVATE)
    var sensorWeight by mutableStateOf(settings.getFloat("sensor_weight", 0.5f).coerceIn(0f, 1f)); private set
    fun changeSensorWeight(value: Float) { if (!busy && value.isFinite()) sensorWeight = value.coerceIn(0f, 1f) }
    fun saveSensorWeight() { settings.edit().putFloat("sensor_weight", sensorWeight).apply(); message = "가중치를 저장했습니다. 다음 분석부터 적용됩니다." }
    private var revision = 0L
    var preview by mutableStateOf<Bitmap?>(null); private set
    var filename by mutableStateOf(""); private set
    var current by mutableStateOf<RgbRecord?>(null); private set
    var records by mutableStateOf<List<RgbRecord>>(emptyList()); private set
    var reviewingFullView by mutableStateOf(false); private set
    var reviewMessage by mutableStateOf(""); private set
    var reviewingTomatoLeaf by mutableStateOf(false); private set
    var tomatoLeafMessage by mutableStateOf(""); private set
    private fun ui(block: () -> Unit) { main.post { if (!cleared) block() } }

    init {
        worker.execute {
            try {
                val saved = store.read(); val pending = CaptureStore(app).pending() != null; ui { records = saved; cameraPending = pending }
            } catch (_: Exception) {
                ui { busy = false; message = "이전 기록을 읽지 못했습니다. 기존 파일을 보존했습니다." }; return@execute
            }
            when (automaticSettings.mode()) {
                "local" -> {
                    val selectedMode = localModelSettings.get()
                    try {
                        val loaded = LocalRgbEngine(app, selectedMode)
                        engine = loaded
                        ui {
                            localModelMode = selectedMode
                            activeModelSha256 = loaded.verifiedManifest.modelSha256
                            activeModelVersion = loaded.verifiedManifest.modelVersion
                            ready = true
                            busy = false
                            message = "준비 완료 (${selectedMode.shortLabelKo}) · 작물을 고르고 사진을 촬영하거나 추가해 주세요."
                        }
                    } catch (_: Exception) {
                        ui { busy = false; message = "기기 내 분석 준비에 실패했습니다. 연결 설정을 확인해 주세요." }
                    }
                }
                "manual" -> {
                    serverConfig = runCatching { serverSettings.load() }.getOrNull()
                    if (serverConfig != null) {
                        ui { serverMode = true; serverAddress = serverConfig!!.baseUrl; ready = true; busy = false; message = "서버 전송 준비 완료" }
                    } else {
                        automaticSettings.setMode("auto"); connectAutomatically()
                    }
                }
                else -> connectAutomatically()
            }
        }
    }

    private fun connectAutomatically() {
        try {
            val config = automaticConnection.connect(); serverConfig = config
            ui { serverMode = true; serverConnected = true; serverAddress = config.baseUrl; ready = true; busy = false; message = "4090 서버 연결 완료 · 촬영하거나 사진을 추가해 주세요." }
        } catch (error: Exception) {
            serverConfig = null
            ui {
                serverMode = true; serverConnected = false; ready = true; busy = false
                message = if (error is ServerRequestException) error.message.orEmpty() else "서버 연결 대기 · 사진 분석 시 자동으로 다시 연결합니다."
            }
        }
    }

    fun useAutomaticServer() {
        if (busy) return
        busy = true; serverMode = true; serverConnected = false; message = "4090 서버에 자동 연결하고 있습니다."
        worker.execute {
            automaticSettings.setMode("auto")
            releaseLocalModel()
            connectAutomatically()
        }
    }

    fun saveServer(url: String, key: String) {
        if (busy) return
        busy = true
        worker.execute {
            try {
                serverSettings.save(url, key); automaticSettings.setMode("manual"); serverConfig = serverSettings.load()
                releaseLocalModel()
                ui { serverMode = true; serverConnected = false; serverAddress = serverConfig!!.baseUrl; ready = true; busy = false; message = "서버 전송 준비 완료" }
            } catch (e: Exception) {
                ui { busy = false; message = e.message?.take(120) ?: "서버 설정 저장 실패" }
            }
        }
    }

    fun useLocalModel() {
        if (busy) return
        busy = true
        val selectedMode = localModelMode
        worker.execute {
            try {
                automaticSettings.setMode("local"); serverConfig = null
                if (engine == null || engine!!.mode != selectedMode) {
                    releaseLocalModel()
                    engine = LocalRgbEngine(getApplication(), selectedMode)
                }
                val loaded = engine!!
                ui {
                    serverMode = false
                    serverConnected = false
                    serverAddress = ""
                    activeModelSha256 = loaded.verifiedManifest.modelSha256
                    activeModelVersion = loaded.verifiedManifest.modelVersion
                    ready = true
                    busy = false
                    message = "기기에서 바로 확인하도록 전환했습니다 (${selectedMode.shortLabelKo})."
                }
            } catch (_: Exception) {
                ui { serverMode = false; serverConnected = false; serverAddress = ""; ready = false; busy = false; message = "기기 내 분석 준비에 실패했습니다. 연결 설정을 확인해 주세요." }
            }
        }
    }

    /**
     * Switches the on-device photo analysis mode (default vs experimental lightweight).
     * Persists immediately for restarts, reloads LocalRgbEngine on the selected asset,
     * and NEVER modifies existing saved records, current result, or original photo files.
     */
    fun selectLocalModelMode(mode: LocalModelMode) {
        if (busy || cameraPending) return
        localModelSettings.set(mode)
        if (!serverMode) {
            if (localModelMode == mode && engine?.mode == mode && ready) return
            busy = true
            localModelMode = mode
            message = "${mode.fullLabelKo} 준비 중이에요."
            worker.execute {
                try {
                    releaseLocalModel()
                    val loaded = LocalRgbEngine(getApplication(), mode)
                    engine = loaded
                    ui {
                        localModelMode = mode
                        activeModelSha256 = loaded.verifiedManifest.modelSha256
                        activeModelVersion = loaded.verifiedManifest.modelVersion
                        ready = true
                        busy = false
                        message = "${mode.fullLabelKo}을 선택했어요. 기존 기록은 그대로 두고 새로 확인하는 사진부터 적용해요."
                    }
                } catch (_: Exception) {
                    ui {
                        ready = false
                        busy = false
                        message = "${mode.fullLabelKo} 준비에 실패했습니다. 다시 시도해 주세요."
                    }
                }
            }
        } else {
            localModelMode = mode
            message = "기기 분석 방식을 ${mode.fullLabelKo}으로 저장했어요."
        }
    }

    private fun name(uri: Uri): String = runCatching {
        getApplication<Application>().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }?.take(180)
    }.getOrNull() ?: "선택한 사진"

    fun chooseDefaultCrop(code: String) {
        if (!busy && !cameraPending && CropChoices.any { it.first == code }) {
            defaultCrop = code
            if (code != "tomato") selectedOrgan = PhotoOrgan.UNSPECIFIED
        }
    }

    fun chooseOrgan(organ: PhotoOrgan) {
        if (busy || cameraPending) return
        val activeCrop = items.getOrNull(focusIndex)?.reference?.cropCode ?: defaultCrop
        selectedOrgan = if (activeCrop == "tomato") organ else PhotoOrgan.UNSPECIFIED
    }
    fun select(uris: List<Uri>) = setInputs(uris, false)
    fun append(uris: List<Uri>) = setInputs(uris, true)

    private fun setInputs(uris: List<Uri>, append: Boolean, capture: CaptureRecord? = null) {
        if (busy || uris.isEmpty()) return
        val previous = if (append) items else emptyList()
        val combined = (previous.map { it.uri } + uris).distinct()
        val accepted = combined.take(8)
        val crop = defaultCrop
        val ticket = ++revision
        current = null; filename = "사진 불러오는 중"; preview = null; busy = true
        worker.execute {
            try {
                val references = PhotoReferenceStore(getApplication())
                val previousByUri = previous.associateBy { it.uri }
                val newUris = accepted.filterNot(previousByUri::containsKey)
                val registrations = newUris.map { uri ->
                    PhotoReferenceStore.Registration(
                        uri,
                        capture?.cropCode ?: crop,
                        capture?.takeIf { it.photoUri == uri.toString() },
                    )
                }
                val newReferences = newUris.zip(references.putAll(registrations)).toMap()
                val next = accepted.map { uri ->
                    previousByUri[uri] ?: AnalysisPhotoItem(uri, newReferences.getValue(uri))
                }
                val index = if (capture != null) next.indexOfFirst { it.uri.toString() == capture.photoUri }.coerceAtLeast(0) else 0
                val image = runCatching { preview(next[index].uri) }.getOrNull()
                val n = name(next[index].uri)
                ui {
                    if (ticket == revision) {
                        items = next; focusIndex = index; preview = image; filename = n; current = next[index].result; busy = false
                        message = if (combined.size > 8) "최대 8장입니다. ${combined.size - 8}장은 추가하지 않았습니다." else "사진 ${next.size}/8장 · 사진별 작물을 확인하고 모두 분석을 누르세요."
                    }
                }
            } catch (_: Exception) {
                ui { busy = false; message = "사진 목록을 저장하지 못했습니다. 기존 기록은 보존됩니다." }
            }
        }
    }

    fun clearSelection() { if (!busy && !cameraPending) { revision++; items = emptyList(); preview = null; filename = ""; current = null; focusIndex = 0; message = "사진을 촬영하거나 추가해 주세요." } }

    fun focus(index: Int) {
        if (busy || index !in items.indices) return
        focusIndex = index; current = items[index].result; preview = null; busy = true
        val ticket = ++revision; val uri = items[index].uri
        worker.execute {
            val image = runCatching { preview(uri) }.getOrNull(); val n = name(uri)
            ui { if (ticket == revision) { preview = image; filename = n; busy = false } }
        }
    }

    fun changeCrop(index: Int, code: String) {
        if (busy || index !in items.indices || CropChoices.none { it.first == code }) return
        val item = items[index]; busy = true
        worker.execute {
            try {
                val reference = PhotoReferenceStore(getApplication()).put(item.uri, code, item.reference)
                ui {
                    items = items.mapIndexed { i, value -> if (i == index) value.copy(reference = reference, result = null, status = "대기", error = null) else value }
                    if (index == focusIndex) {
                        current = null
                        if (code != "tomato") selectedOrgan = PhotoOrgan.UNSPECIFIED
                    }
                    busy = false
                }
            } catch (_: Exception) {
                ui { busy = false; message = "작물 정보를 저장하지 못했습니다." }
            }
        }
    }

    fun prepareCamera(subject: String, batch: String): Uri? {
        if (busy || cameraPending || items.size >= 8) { message = "최대 8장입니다. 선택을 비우거나 기존 사진을 분석해 주세요."; return null }
        return runCatching {
            val subjectId = subject.trim().ifBlank { "unassigned" }; val batchId = batch.trim().ifBlank { "unassigned" }
            require(Regex("[A-Za-z0-9_-]{1,80}").matches(subjectId) && Regex("[A-Za-z0-9_-]{1,80}").matches(batchId))
            val pending = CaptureStore(getApplication()).prepare(subjectId, batchId, defaultCrop)
            cameraPending = true; Uri.parse(pending.photoUri)
        }.getOrElse { message = "촬영 준비 실패 · ID 형식과 미완료 촬영을 확인해 주세요."; null }
    }

    fun completeCamera(success: Boolean) {
        val captureStore = CaptureStore(getApplication())
        try {
            val id = captureStore.pending()?.inspectionId
            val saved = captureStore.finish(success); cameraPending = captureStore.pending() != null
            if (saved) {
                val record = captureStore.all().first { it.inspectionId == id }
                setInputs(listOf(Uri.parse(record.photoUri)), true, record)
            } else message = "촬영이 취소되었거나 저장된 사진이 없습니다. 기존 선택 사진은 유지됩니다."
        } catch (_: Exception) {
            cameraPending = runCatching { captureStore.pending() != null }.getOrDefault(true); message = "촬영 저장을 완료하지 못했습니다. 촬영 복구를 눌러 주세요."
        }
    }

    private fun preview(uri: Uri): Bitmap {
        val resolver = getApplication<Application>().contentResolver
        if (Build.VERSION.SDK_INT >= 28) return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val ratio = minOf(1.0, 900.0 / maxOf(info.size.width, info.size.height))
            decoder.setTargetSize(maxOf(1, (info.size.width * ratio).toInt()), maxOf(1, (info.size.height * ratio).toInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        val options = BitmapFactory.Options().apply { inSampleSize = 1; while (maxOf(bounds.outWidth, bounds.outHeight) / inSampleSize > 1200) inSampleSize *= 2 }
        val bitmap = resolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) } ?: error("사진 읽기 실패")
        val o = resolver.openInputStream(uri)!!.use { runCatching { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1) }
        val matrix = Matrix()
        when (o) {
            2 -> matrix.setScale(-1f, 1f); 3 -> matrix.setRotate(180f); 4 -> matrix.setScale(1f, -1f)
            5 -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }; 6 -> matrix.setRotate(90f)
            7 -> { matrix.setRotate(-90f); matrix.postScale(-1f, 1f) }; 8 -> matrix.setRotate(-90f)
        }
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (oriented !== bitmap) bitmap.recycle()
        return oriented
    }

    private fun deferPhoto(crop: String) = crop == "kale" || crop == "rosemary"

    fun analyze(all: Boolean) {
        if (busy || !ready || selected.isEmpty() || cameraPending) return
        busy = true; current = null
        val inputs = if (all) items.indices.toList() else listOf(focusIndex)
        val snapshot = items.toList()
        val weight = sensorWeight
        val remoteMode = serverMode
        val knownServerIds = if (remoteMode) buildSet {
            records.mapNotNullTo(this) { it.serverInspectionId }
            snapshot.mapNotNullTo(this) { it.unconfirmedServerId }
        } else emptySet()
        val automatic = automaticSettings.mode() == "auto"
        val configured = serverConfig
        worker.execute {
            var remote = configured
            var connectionFailure: Exception? = null
            if (remoteMode && automatic && inputs.any { !deferPhoto(snapshot[it].reference.cropCode) }) {
                try {
                    remote = automaticConnection.connect(); serverConfig = remote; ui { serverConnected = true; serverAddress = remote!!.baseUrl }
                } catch (error: Exception) {
                    connectionFailure = error; ui { serverConnected = false }
                }
            }
            var done = 0; var failed = 0; var held = 0
            for ((position, index) in inputs.withIndex()) {
                if (cleared) break
                val input = snapshot[index]
                if (deferPhoto(input.reference.cropCode)) {
                    held++
                    ui {
                        items = items.mapIndexed { i, item -> if (i == index) item.copy(
                            status = "보류", result = null,
                            error = "이 작물의 사진 상태 판단은 보류합니다. 사진과 센서 기록을 계속 남길 수 있어요."
                        ) else item }
                    }
                    continue
                }
                ui {
                    message = "${if (remoteMode) "서버에서 사진 확인" else "기기에서 사진 확인"} 중 · ${position + 1}/${inputs.size}"
                    items = items.mapIndexed { i, item -> if (i == index) item.copy(status = "분석 중", result = null, error = null) else item }
                }
                try {
                    require(input.reference.cropCode != "eggplant") { "가지는 현재 RGB 모델 적용 범위 밖입니다. 센서 기록만 가능합니다." }
                    val n = name(input.uri)
                    val record = if (remoteMode) {
                        connectionFailure?.let { throw it }
                        val refresh: (() -> ServerConfig)? = if (automatic) ({
                            automaticConnection.connect(forceRegistration = true).also { remote = it; serverConfig = it }
                        }) else null
                        val r = ServerRgbClient(getApplication(), remote ?: error("서버 연결을 다시 확인해 주세요."), knownServerIds)
                            .analyze(input.uri, input.reference, refresh)
                        val sensor = r.sensor
                        val baseRec = RgbRecord(
                            n,
                            r.normal,
                            r.abnormal,
                            r.millis,
                            r.sha256,
                            Instant.now().toString(),
                            r.model,
                            input.reference.cropCode,
                            input.reference.inspectionId,
                            sensor?.inspectionId,
                            sensor?.assessmentJson,
                            executionProvider = "CUDAExecutionProvider",
                            serverInspectionId = r.inspectionId,
                            webLink = HistoryWebLink(checkedServerUrl(requireNotNull(remote).baseUrl), r.inspectionId, input.reference.inspectionId, r.abnormal.toDouble(), r.createdAt),
                        )
                        val branched = attachFourChannel(baseRec, sensor)
                        CompositeIndex.attach(branched, weight)
                    } else {
                        val activeMode = localModelMode
                        if (engine == null || engine!!.mode != activeMode) {
                            releaseLocalModel()
                            engine = LocalRgbEngine(getApplication(), activeMode)
                        }
                        val activeEngine = engine!!
                        val r = activeEngine.analyze(input.uri)
                        val baseRec = RgbRecord(
                            n,
                            r.normal,
                            r.abnormal,
                            r.elapsedMs,
                            r.sha256,
                            Instant.now().toString(),
                            r.modelVersion,
                            input.reference.cropCode,
                            input.reference.inspectionId,
                            focusScore = r.focusScore,
                            displayTemperature = activeEngine.verifiedManifest.displayTemperature,
                            modelMode = r.modelMode,
                            modelSha256 = r.modelSha256,
                            decoderUsed = r.decoderUsed,
                            organType = if (input.reference.cropCode == "tomato") selectedOrgan.id else PhotoOrgan.UNSPECIFIED.id,
                        )
                        attachSensor(baseRec, weight, readSensorRecords())
                    }
                    val updated = store.update { it + record }
                    done++
                    ui {
                        records = updated
                        items = items.mapIndexed { i, item -> if (i == index) item.copy(status = "완료", result = record, error = null, unconfirmedServerId = null) else item }
                        if (index == focusIndex) current = record
                    }
                } catch (error: Exception) {
                    failed++
                    ui {
                        items = items.mapIndexed { i, item ->
                            if (i == index) item.copy(
                                status = "실패",
                                result = null,
                                error = error.message?.take(100) ?: "사진을 읽지 못했습니다.",
                                unconfirmedServerId = (error as? UnconfirmedRgbUpload)?.inspectionId ?: item.unconfirmedServerId,
                            ) else item
                        }
                    }
                } catch (_: OutOfMemoryError) {
                    failed++
                    ui { items = items.mapIndexed { i, item -> if (i == index) item.copy(status = "실패", result = null, error = "사진 메모리 부족 · 더 작은 사진을 선택해 주세요.") else item } }
                }
            }
            ui { busy = false; message = "분석 완료 · 성공 ${done}장 / 보류 ${held}장 / 실패 ${failed}장 · 사진별 결과를 확인하세요." }
        }
    }

    private fun readSensorRecords(): List<SensorRecord> =
        runCatching { SensorStore(getApplication()).all() }.getOrDefault(emptyList())

    private fun attachFourChannel(record: RgbRecord, sensor: SensorRecord?): RgbRecord {
        val packet = sensor?.let { runCatching { JSONObject(it.packetJson) }.getOrNull() }
        val profile = sensor?.assessmentJson?.let { raw ->
            runCatching { SensorProfile.read(JSONObject(raw).getJSONObject("profile")) }.getOrNull()
        } ?: record.cropCode?.let { runCatching { SensorProfileStore(getApplication()).get(it) }.getOrNull() }
        val branch = FourChannelBranching.evaluateAndroidPacket(
            packet = packet,
            profile = profile,
            photoPresent = true,
            photoValid = true,
            rawPhotoAbnormal = record.abnormal.toDouble(),
        )
        return record.copy(fourChannelJson = branch.json().toString())
    }

    private fun attachSensor(record: RgbRecord, weight: Float, sensors: List<SensorRecord>): RgbRecord {
        val captureId = record.sourceCaptureId
        val sensor = if (captureId != null) {
            sensors.firstOrNull {
                it.sourceCaptureId == captureId && it.cropCode == record.cropCode && it.photoSha256 == record.sha256
            }
        } else null
        if (sensor == null) {
            return if (record.fourChannelJson != null) record else attachFourChannel(record, null)
        }
        if (record.sensorRecordId == sensor.inspectionId && record.sensorAssessmentJson != null && record.fourChannelJson != null) return record
        val assessment = (sensor.assessmentJson?.let { JSONObject(it) }
            ?: SensorScoring.assess(JSONObject(sensor.packetJson), SensorProfileStore(getApplication()).get(record.cropCode!!)))
            .put("sensor_received_at", sensor.receivedAt).toString()
        val withSensor = record.copy(sensorRecordId = sensor.inspectionId, sensorAssessmentJson = assessment)
        val withBranch = attachFourChannel(withSensor, sensor)
        return CompositeIndex.attach(withBranch, weight)
    }

    fun refreshSensors() {
        val weight = sensorWeight
        worker.execute {
            try {
                val seen = mutableSetOf<String>()
                val sensors by lazy(LazyThreadSafetyMode.NONE) { readSensorRecords() }
                val updated = store.update { saved ->
                    saved.asReversed().map { record ->
                        if (record.sourceCaptureId != null && seen.add(record.sourceCaptureId)) attachSensor(record, weight, sensors) else record
                    }.asReversed()
                }
                ui {
                    records = updated
                    items = items.map { item -> item.copy(result = item.result?.let { old -> updated.find { it.timestamp == old.timestamp && it.sha256 == old.sha256 } ?: old }) }
                    current = items.getOrNull(focusIndex)?.result
                }
            } catch (_: Exception) {
                ui { message = "센서 연결 기록을 읽지 못했습니다. 사진 분석 기록은 보존됩니다." }
            }
        }
    }

    var historyMessage by mutableStateOf(""); private set
    var historyDestination by mutableStateOf(""); private set
    private var historySelection: RgbRecord? = null
    private fun historyConfig(): ServerConfig? = serverConfig ?: serverSettings.load() ?:
        automaticSettings.cached()?.takeIf { it.expiresAt.isAfter(Instant.now()) }?.config

    fun openHistory(record: RgbRecord) {
        historySelection = record
        historyMessage = ""
        historyDestination = ""
        worker.execute {
            val destination = runCatching { historyConfig()?.baseUrl }.getOrNull().orEmpty()
            ui { if (historySelection?.sameAnalysis(record) == true) historyDestination = destination }
        }
    }

    fun publishHistory(record: RgbRecord, picked: Uri? = null) {
        if (busy || historyDestination.isBlank()) return
        val destination = historyDestination
        busy = true
        historyMessage = "본인 서버에서 같은 검사 ID를 확인하고 있습니다."
        worker.execute {
            try {
                val config = historyConfig()?.takeIf { it.baseUrl == destination }
                    ?: throw HistoryActionError("서버 주소나 자격이 바뀌었습니다. 기록을 다시 여세요.")
                val updated = HistoryPublisher(getApplication()).publish(record, config, picked)
                ui {
                    records = updated
                    if (historySelection?.sameAnalysis(record) == true) historyMessage = "서버 기록을 확인했습니다."
                    busy = false
                }
            } catch (error: Exception) {
                val text = when (error) {
                    is HistoryActionError -> error.message.orEmpty()
                    is ServerRequestException -> if (error.code == "UNAUTHORIZED" || error.code == "FORBIDDEN")
                        "서버 인증을 확인하세요. 본인 기기 자격으로 다시 시도하세요." else "서버가 요청을 완료하지 못했습니다. 같은 기록에서 다시 시도하세요."
                    else -> "서버 연결이나 원본을 확인한 뒤 같은 기록에서 다시 시도하세요."
                }
                val saved = runCatching { store.read() }.getOrNull()
                ui { if (saved != null) records = saved; if (historySelection?.sameAnalysis(record) == true) historyMessage = text; busy = false }
            }
        }
    }

    fun resolvePhotoUri(record: RgbRecord): Uri? {
        items.firstOrNull { item ->
            (record.sourceCaptureId != null && item.reference.inspectionId == record.sourceCaptureId) ||
                item.result?.sameAnalysis(record) == true
        }?.let { return it.uri }
        val captureId = record.sourceCaptureId
        if (captureId != null) {
            runCatching {
                PhotoReferenceStore(getApplication()).all().firstOrNull { it.inspectionId == captureId }?.photoUri
            }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return Uri.parse(it) }
            runCatching {
                CaptureStore(getApplication()).all().firstOrNull { it.inspectionId == captureId }?.photoUri
            }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return Uri.parse(it) }
        }
        return null
    }

    /**
     * Runs offline conditional 2-view recheck ('사진 전체도 확인') on the original photo URI.
     * Preserves the original saved score, timestamp, model metadata, sensor assessment, and photo file
     * completely intact, storing the recheck result separately in RgbRecord.conditionalReviewJson.
     */
    fun runOfflineTwoViewRecheck(record: RgbRecord, explicitUri: Uri? = null) {
        if (busy || reviewingFullView || cameraPending) return
        val uri = explicitUri ?: resolvePhotoUri(record)
        if (uri == null) {
            reviewMessage = "원본 사진 경로를 찾을 수 없어 다시 확인을 실행할 수 없어요."
            return
        }
        reviewingFullView = true
        reviewMessage = "저장한 원본 사진 전체를 이 기기에서 다시 확인하고 있어요."
        val activeMode = localModelMode
        worker.execute {
            var tempEngine: LocalRgbEngine? = null
            try {
                val activeEngine = if (!serverMode && engine != null && engine!!.mode == activeMode) {
                    engine!!
                } else if (!serverMode) {
                    releaseLocalModel()
                    LocalRgbEngine(getApplication(), activeMode).also { engine = it }
                } else {
                    LocalRgbEngine(getApplication(), activeMode).also { tempEngine = it }
                }
                val twoView = activeEngine.analyzeConditionalTwoView(uri)
                require(twoView.sha256 == record.sha256) {
                    "원본 사진 지문이 처음 저장한 기록과 달라 다시 확인을 중단했어요."
                }
                val reviewJson = twoView.json().toString()
                val updatedRecord = record.copy(conditionalReviewJson = reviewJson)
                val updatedList = store.update { saved ->
                    var replaced = false
                    val mapped = saved.map { existing ->
                        if (existing.sameAnalysis(record)) {
                            replaced = true
                            existing.copy(conditionalReviewJson = reviewJson)
                        } else existing
                    }
                    if (replaced) mapped else mapped + updatedRecord
                }
                val persisted = updatedList.lastOrNull { it.sameAnalysis(record) } ?: updatedRecord
                ui {
                    records = updatedList
                    items = items.map { item ->
                        if (item.result?.sameAnalysis(record) == true) item.copy(result = persisted) else item
                    }
                    if (current?.sameAnalysis(record) == true) current = persisted
                    reviewingFullView = false
                    reviewMessage = if (twoView.secondViewTriggered) {
                        "사진 전체(가장자리 포함)까지 함께 확인했어요. 처음 저장한 기록은 그대로 보존했어요."
                    } else {
                        "처음 본 부분에서 바로 확인했어요. 처음 저장한 기록은 그대로 보존했어요."
                    }
                    message = reviewMessage
                }
            } catch (error: Exception) {
                ui {
                    reviewingFullView = false
                    reviewMessage = error.message?.take(120) ?: "사진 전체 다시 확인에 실패했어요."
                    message = reviewMessage
                }
            } finally {
                runCatching { tempEngine?.close() }
            }
        }
    }

    /**
     * Explicit verified tomato leaf specialist route (r35/leaves fixed school-val-best seed2026).
     * Strictly gated by cropCode == "tomato" and typed organ == PhotoOrgan.LEAF.
     * Preserves original default score, timestamp, model identity, sensor assessment, same-pot IDs,
     * and original photo bytes intact, storing leaf-route output separately in tomatoLeafReviewJson.
     */
    fun runTomatoLeafSpecialist(record: RgbRecord, explicitUri: Uri? = null, explicitOrgan: PhotoOrgan? = null) =
        runTomatoPartReview(record, explicitUri, explicitOrgan ?: selectedOrgan, PhotoOrgan.LEAF)

    fun runTomatoFruitSpecialist(record: RgbRecord, explicitUri: Uri? = null, explicitOrgan: PhotoOrgan? = null) =
        runTomatoPartReview(record, explicitUri, explicitOrgan ?: selectedOrgan, PhotoOrgan.FRUIT)

    private fun runTomatoPartReview(record: RgbRecord, explicitUri: Uri?, organ: PhotoOrgan, expected: PhotoOrgan) {
        if (busy || reviewingFullView || reviewingTomatoLeaf || cameraPending) return
        val cropPart = if (expected == PhotoOrgan.FRUIT) "열매" else "잎"
        if (record.cropCode != "tomato") {
            tomatoLeafMessage = "이 재확인은 토마토 사진에서만 실행할 수 있어요."
            message = tomatoLeafMessage
            return
        }
        if (organ != expected) {
            tomatoLeafMessage = "촬영 부위를 '토마토 ${cropPart}'로 직접 선택해 주세요."
            message = tomatoLeafMessage
            return
        }
        val uri = explicitUri ?: resolvePhotoUri(record)
        if (uri == null) {
            tomatoLeafMessage = "원본 사진을 찾을 수 없어 재확인을 시작하지 못했어요."
            message = tomatoLeafMessage
            return
        }
        reviewingTomatoLeaf = true
        tomatoLeafMessage = "토마토 ${cropPart} 사진을 기기에서 다시 확인하고 있어요."
        worker.execute {
            var temporaryEngine: LocalRgbEngine? = null
            try {
                val leafEngine = engine ?: LocalRgbEngine(getApplication()).also { temporaryEngine = it }
                val twoView = leafEngine.analyzePairedTomato(uri, record.cropCode, organ)
                require(twoView.sha256 == record.sha256) {
                    "처음 저장한 원본과 달라 재확인을 중단했어요."
                }
                val reviewJson = twoView.json()
                    .put("route_id", if (organ == PhotoOrgan.FRUIT) "tomato_fruit_specialist" else "tomato_leaf_specialist")
                    .put("crop_code", "tomato")
                    .put("organ_type", organ.id)
                    .put("not_default_8crop", true)
                    .toString()
                val updatedRecord = record.copy(organType = organ.id, tomatoLeafReviewJson = reviewJson)
                val updatedList = store.update { saved ->
                    var replaced = false
                    val mapped = saved.map { existing ->
                        if (existing.sameAnalysis(record)) {
                            replaced = true
                            existing.copy(organType = organ.id, tomatoLeafReviewJson = reviewJson)
                        } else existing
                    }
                    if (replaced) mapped else mapped + updatedRecord
                }
                val persisted = updatedList.lastOrNull { it.sameAnalysis(record) } ?: updatedRecord
                ui {
                    records = updatedList
                    items = items.map { item ->
                        if (item.result?.sameAnalysis(record) == true) item.copy(result = persisted) else item
                    }
                    if (current?.sameAnalysis(record) == true) current = persisted
                    reviewingTomatoLeaf = false
                    tomatoLeafMessage = if (twoView.secondViewTriggered) {
                        "토마토 ${cropPart} 사진의 중앙과 전체 구도를 확인했어요. 당시 기록을 보관했어요."
                    } else {
                        "토마토 ${cropPart} 사진을 확인했어요. 당시 기록을 보관했어요."
                    }
                    message = tomatoLeafMessage
                }
            } catch (error: Exception) {
                ui {
                    reviewingTomatoLeaf = false
                    tomatoLeafMessage = error.message?.take(140) ?: "토마토 사진을 다시 확인하지 못했어요."
                    message = tomatoLeafMessage
                }
            } finally {
                runCatching { temporaryEngine?.close() }
            }
        }
    }

    fun saved(success: Boolean) { message = if (success) "CSV 저장 완료 · ${records.size}건" else "CSV 저장에 실패했습니다. 다시 시도해 주세요." }

    private fun releaseLocalModel() {
        val currentEngine = engine
        engine = null
        try {
            currentEngine?.close()
        } catch (error: OrtException) {
            Log.w("VisionMachine", "Could not release the local model session", error)
        }
    }

    override fun onCleared() {
        cleared = true; worker.execute { releaseLocalModel() }; worker.shutdown(); super.onCleared()
    }
}
