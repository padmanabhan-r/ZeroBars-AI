@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package site.hammerlimbo.zerobars.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.JsonSchema
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Every model call in the app goes through here, and only through Firebase AI Logic. One [GenerativeModel] per use,
 * because a model's config is fixed for its life.
 */
enum class AiUse(val key: String, val mode: InferenceMode?, val cloudMax: Int, val deviceMax: Int) {
    /** Trail questions: on the phone first, online when there is no on-device model. */
    Ask("ask", InferenceMode.PREFER_ON_DEVICE, 400, 256),
    /** Routing a person's words onto the triage tree. Never leaves the phone. */
    Triage("triage", InferenceMode.ONLY_ON_DEVICE, 0, 128),
    /** One photo plus a question. */
    Photo("photo", InferenceMode.PREFER_ON_DEVICE, 400, 256),
    /** The SOS draft. Exact coordinates and injuries never go to the cloud. */
    Sos("sos", InferenceMode.ONLY_ON_DEVICE, 0, 128),
    /** Trip pack planning: online only, longer output. */
    TripPack("pack", InferenceMode.ONLY_IN_CLOUD, 1200, 0),
    /** Re-checking an unsure on-device answer once signal is back. Runs in the background, so cloud only. */
    Recheck("recheck", null, 400, 0),
    /** Assistant mode: online when there is signal, on this phone when there isn't. The caller picks the mode. */
    Assistant("assistant", InferenceMode.PREFER_IN_CLOUD, 1024, 256),
}

enum class Served(val words: String) { ON_DEVICE("On this phone"), CLOUD("Checked online") }

/**
 * The on-device model's state. The SDK says UNAVAILABLE both for a phone that can never run Gemini Nano and for one
 * whose Android AICore hasn't fetched the model yet, so the app tells them apart by looking at AICore itself:
 * [NOT_READY] when AICore is installed and on but has no model yet, [AICORE_OFF] when AICore is installed but turned
 * off, [UNAVAILABLE] when the phone has no AICore at all.
 */
enum class DeviceStatus { NO_FIREBASE, CHECKING, AVAILABLE, DOWNLOADABLE, DOWNLOADING, NOT_READY, AICORE_OFF, UNAVAILABLE }

/** Android AICore, the system service that runs Gemini Nano. */
const val AICORE_PACKAGE = "com.google.android.aicore"

/** What the phone's AICore install says when the SDK reports no model: pure, so tests can walk every case. */
fun withoutModel(aicoreInstalled: Boolean, aicoreEnabled: Boolean): DeviceStatus = when {
    !aicoreInstalled -> DeviceStatus.UNAVAILABLE
    !aicoreEnabled -> DeviceStatus.AICORE_OFF
    else -> DeviceStatus.NOT_READY
}

/** Why a call failed, so each failure gets its own plain sentence and never a stack trace. */
enum class AiFailure(val words: String) {
    OFFLINE("No signal, and on-device AI isn't available on this phone right now."),
    NO_DEVICE_MODEL("On-device AI isn't available on this phone right now, so this can't run here."),
    QUOTA("Today's online answers are used up. Answers on this phone still work."),
    APP_CHECK("This copy of the app couldn't be verified for online answers."),
    TIMEOUT("The model took too long. Try once more."),
    BUSY("The on-device model is busy. Try again in a moment."),
    NO_FIREBASE("Online AI isn't set up in this build."),
    OTHER("Something went wrong getting an answer."),
}

data class AiResult(val text: String, val served: Served, val latencyMs: Long)

class AiException(val failure: AiFailure, cause: Throwable? = null) : Exception(failure.words, cause)

/** One logged call, for Log & stats and the field notes. Text is kept out on purpose. */
data class CallRecord(
    val use: AiUse,
    val served: Served?,
    val latencyMs: Long,
    val failure: AiFailure?,
    val atMillis: Long,
)

@OptIn(PublicPreviewAPI::class)
class AiRouter(private val context: Context, private val budget: CloudBudget) {
    private val firebaseReady get() = FirebaseApp.getApps(context).isNotEmpty()
    private val models = ConcurrentHashMap<String, GenerativeModel>()
    /** The on-device model answers one request at a time; bursts return BUSY. */
    private val lane = Mutex()

    /** STABLE by default; PREVIEW (the newer Nano) can be switched on under Developer details. */
    @Volatile var preview: Boolean = false
        set(value) { field = value; models.clear() }

    private val _status = MutableStateFlow(if (firebaseReady) DeviceStatus.CHECKING else DeviceStatus.NO_FIREBASE)
    val status: StateFlow<DeviceStatus> = _status

    private val _downloaded = MutableStateFlow(0L)
    val downloadedBytes: StateFlow<Long> = _downloaded

    private val _log = MutableStateFlow<List<CallRecord>>(emptyList())
    val log: StateFlow<List<CallRecord>> = _log

    /** For JVM screen renders only: show the state a phone with the model would show. */
    fun injectStatus(s: DeviceStatus) { injected = s; _status.value = s }
    @Volatile private var injected: DeviceStatus? = null

    var cloudModelName: String = "gemini-3.5-flash-lite"
        private set

    private fun model(use: AiUse, mode: InferenceMode? = use.mode): GenerativeModel? {
        if (!firebaseReady) return null
        val key = "${use.key}|$mode|$preview|$cloudModelName"
        return models.getOrPut(key) {
            val ai = Firebase.ai(backend = GenerativeBackend.googleAI())
            if (mode == null || mode == InferenceMode.ONLY_IN_CLOUD) {
                ai.generativeModel(
                    modelName = cloudModelName,
                    generationConfig = generationConfig { maxOutputTokens = use.cloudMax },
                )
            } else {
                ai.generativeModel(
                    modelName = cloudModelName,
                    generationConfig = generationConfig { maxOutputTokens = use.cloudMax.coerceAtLeast(64) },
                    onDeviceConfig = OnDeviceConfig(
                        mode = mode,
                        maxOutputTokens = use.deviceMax,
                        modelOption = if (preview) OnDeviceModelOption.PREVIEW else OnDeviceModelOption.STABLE,
                    ),
                )
            }
        }
    }

    private val statusModel get() = model(AiUse.Ask)

    /** Checks whether this phone has the on-device model. Never throws. */
    suspend fun refreshStatus(): DeviceStatus {
        injected?.let { return it }
        val ext = statusModel?.onDeviceExtension
        val s = when {
            !firebaseReady -> DeviceStatus.NO_FIREBASE
            ext == null -> aicoreState()
            else -> try {
                when (ext.checkStatus()) {
                    OnDeviceModelStatus.AVAILABLE -> DeviceStatus.AVAILABLE
                    OnDeviceModelStatus.DOWNLOADABLE -> DeviceStatus.DOWNLOADABLE
                    OnDeviceModelStatus.DOWNLOADING -> DeviceStatus.DOWNLOADING
                    else -> aicoreState()
                }
            } catch (e: Exception) {
                Log.i(TAG, "on-device status: ${e.javaClass.simpleName}")
                aicoreState()
            }
        }
        if (s != _status.value) Log.i(TAG, "on-device status now $s")
        _status.value = s
        return s
    }

    /** No model from the SDK: is AICore missing, turned off, or there and still without its model? */
    private fun aicoreState(): DeviceStatus {
        val info = try {
            context.packageManager.getApplicationInfo(AICORE_PACKAGE, 0)
        } catch (_: Exception) { null }
        return withoutModel(aicoreInstalled = info != null, aicoreEnabled = info?.enabled == true)
    }

    private val preparing = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Checks the model and downloads it when the phone can have it, then warms it up. Runs each time the app comes to
     * the front, because AICore fetches its model on its own schedule (often hours after a new phone is set up), and
     * the app should switch to it without a restart. Progress shows only during a real download.
     */
    suspend fun prepare() {
        if (!preparing.compareAndSet(false, true)) return
        try { prepareOnce() } finally { preparing.set(false) }
    }

    private suspend fun prepareOnce() {
        val ext = statusModel?.onDeviceExtension ?: run { refreshStatus(); return }
        if (refreshStatus() == DeviceStatus.DOWNLOADABLE) {
            _status.value = DeviceStatus.DOWNLOADING
            try {
                ext.download().collect { s ->
                    when (s) {
                        is DownloadStatus.DownloadInProgress -> _downloaded.value = s.totalBytesDownloaded
                        is DownloadStatus.DownloadFailed -> throw s.exception
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.w(TAG, "download failed: ${e.message}")
            }
        }
        warmUp()
        probeFunctionCalling()
        probeStructuredOutput()
    }

    /** Loads the model into memory ahead of the first question (cold start is several seconds). */
    suspend fun warmUp() {
        if (refreshStatus() == DeviceStatus.AVAILABLE) runCatching { statusModel?.onDeviceExtension?.warmUp() }
    }

    suspend fun deviceModelName(): String? = try { statusModel?.onDeviceExtension?.getModelName() } catch (_: Exception) { null }

    // ---------------------------------------------------------------- the SDK's newer on-device features

    /** A tool call the model made through the SDK's own function calling. */
    data class FunctionCall(val name: String, val args: JsonObject)

    /**
     * Whether this phone's on-device model serves function calling through Firebase AI Logic (new in
     * firebase-ai-ondevice 16.0.0-beta08). null until tested; tested once, on the phone, by [probeFunctionCalling].
     */
    private val _fcOnDevice = MutableStateFlow<Boolean?>(null)
    val functionCallingOnDevice: StateFlow<Boolean?> = _fcOnDevice

    /** How often this session used the SDK's structured output and function calling (Developer details). */
    private val _structured = MutableStateFlow(0)
    val structuredCalls: StateFlow<Int> = _structured
    /** Whether this phone's on-device model serves generateObject: null until tried. Text with code-checked JSON otherwise. */
    private val _structuredOnDevice = MutableStateFlow<Boolean?>(null)
    val structuredOnDevice: StateFlow<Boolean?> = _structuredOnDevice
    private val _functionCalls = MutableStateFlow(0)
    val functionCalls: StateFlow<Int> = _functionCalls

    private fun toolModel(use: AiUse, mode: InferenceMode, decls: List<FunctionDeclaration>): GenerativeModel? {
        if (!firebaseReady) return null
        val key = "${use.key}|$mode|$preview|fc|" + decls.joinToString(",") { it.hashCode().toString() }
        return models.getOrPut(key) {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = cloudModelName,
                generationConfig = generationConfig { maxOutputTokens = use.cloudMax.coerceAtLeast(64) },
                tools = listOf(com.google.firebase.ai.type.Tool.functionDeclarations(decls)),
                onDeviceConfig = OnDeviceConfig(
                    mode = mode,
                    maxOutputTokens = use.deviceMax,
                    modelOption = if (preview) OnDeviceModelOption.PREVIEW else OnDeviceModelOption.STABLE,
                ),
            )
        }
    }

    /**
     * Asks the on-device model once, with one harmless declared function, whether it answers with a real function
     * call. The result decides whether the assistant uses the SDK's function calling on this phone. Never throws.
     */
    suspend fun probeFunctionCalling(): Boolean? {
        _fcOnDevice.value?.let { return it }
        if (refreshStatus() != DeviceStatus.AVAILABLE) return null
        val decl = FunctionDeclaration("get_time", "Returns the current local time.", emptyMap())
        val m = toolModel(AiUse.Assistant, InferenceMode.ONLY_ON_DEVICE, listOf(decl)) ?: return null
        val ok = try {
            lane.withLock {
                withTimeoutOrNull(15_000) { m.generateContent("What time is it right now? Call the get_time function.") }
            }?.functionCalls?.any { it.name == "get_time" } ?: false
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.i(TAG, "function-calling probe: ${e.javaClass.simpleName}: ${e.message}")
            false
        }
        Log.i(TAG, "on-device function calling: $ok")
        _fcOnDevice.value = ok
        return ok
    }

    /** Whether this phone's model serves generateObject: one tiny on-device request, once, so Developer details can say. */
    suspend fun probeStructuredOutput(): Boolean? {
        _structuredOnDevice.value?.let { return it }
        if (refreshStatus() != DeviceStatus.AVAILABLE) return null
        val schema = JsonSchema.obj(mapOf("ok" to JsonSchema.boolean()))
        val m = model(AiUse.Triage, InferenceMode.ONLY_ON_DEVICE) ?: return null
        val ok = try {
            lane.withLock { withTimeoutOrNull(15_000) { m.generateObject(schema, "Reply with ok set to true.") } } != null
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.i(TAG, "structured-output probe: ${e.javaClass.simpleName}: ${e.message}")
            false
        }
        Log.i(TAG, "on-device structured output: $ok")
        _structuredOnDevice.value = ok
        return ok
    }

    /**
     * One on-device or cloud request with [decls] declared as SDK functions. Returns the text and, if the model chose
     * a function, the call. Throws [AiException] like [generate].
     */
    suspend fun generateWithTools(use: AiUse, prompt: String, decls: List<FunctionDeclaration>, mode: InferenceMode): Pair<AiResult, FunctionCall?> {
        val m = toolModel(use, mode, decls) ?: throw AiException(AiFailure.NO_FIREBASE)
        val onDevice = mode != InferenceMode.ONLY_IN_CLOUD
        val start = SystemClock.elapsedRealtime()
        try {
            val r = if (onDevice) lane.withLock { withBusyRetry { timed { m.generateContent(prompt) } } }
            else withCloudRetry { timed { m.generateContent(prompt) } }
            val served = if (r.inferenceSource == InferenceSource.ON_DEVICE || (r.inferenceSource == null && mode == InferenceMode.ONLY_ON_DEVICE)) Served.ON_DEVICE else Served.CLOUD
            val ms = SystemClock.elapsedRealtime() - start
            val call = r.functionCalls.firstOrNull()?.let { FunctionCall(it.name, JsonObject(it.args)) }
            if (call != null) _functionCalls.value += 1
            _log.value = _log.value + CallRecord(use, served, ms, null, System.currentTimeMillis())
            Log.i(TAG, "${use.key} tools served=$served ${ms}ms call=${call?.name}")
            return AiResult(runCatching { r.text }.getOrNull().orEmpty(), served, ms) to call
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val f = if (e is AiException) e.failure else classify(e, mode)
            throw record(use, f, e)
        }
    }

    /**
     * Structured output through the SDK's generateObject: the model fills [schema], and the object comes back as JSON
     * text so the existing checks read it unchanged. If structured output fails (a model or path that does not
     * support it), it asks once more as plain text with [generate].
     */
    suspend fun generateJson(use: AiUse, prompt: String, schema: JsonSchema<JsonObject>, mode: InferenceMode? = use.mode, countBudget: Boolean = true): AiResult {
        val m = model(use, mode) ?: throw AiException(AiFailure.NO_FIREBASE)
        val mayRunOnDevice = mode != null && mode != InferenceMode.ONLY_IN_CLOUD
        // This phone's model already refused generateObject this session: ask for the same JSON as text straight away.
        if (mode == InferenceMode.ONLY_ON_DEVICE && _structuredOnDevice.value == false) return generate(use, prompt, mode = mode, countBudget = countBudget)
        if (!mayRunOnDevice && countBudget && !budget.tryTake()) throw record(use, AiFailure.QUOTA)
        val start = SystemClock.elapsedRealtime()
        return try {
            val r = if (mayRunOnDevice) lane.withLock { withBusyRetry { timed { m.generateObject(schema, prompt) } } }
            else withCloudRetry { timed { m.generateObject(schema, prompt) } }
            val obj = r.getObject(0)
            val served = if (r.response.inferenceSource == InferenceSource.ON_DEVICE) Served.ON_DEVICE else Served.CLOUD
            if (served == Served.CLOUD && mayRunOnDevice && countBudget) budget.tryTake()
            val ms = SystemClock.elapsedRealtime() - start
            if (served == Served.ON_DEVICE) _structuredOnDevice.value = true
            _structured.value += 1
            _log.value = _log.value + CallRecord(use, served, ms, null, System.currentTimeMillis())
            Log.i(TAG, "${use.key} structured served=$served ${ms}ms")
            AiResult(obj.toString(), served, ms)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (e is AiException && e.failure == AiFailure.QUOTA) throw e
            Log.i(TAG, "${use.key} structured output failed, asking as text: ${e.javaClass.simpleName}: ${e.message}")
            if (mode == InferenceMode.ONLY_ON_DEVICE && _structuredOnDevice.value == null) _structuredOnDevice.value = false
            generate(use, prompt, mode = mode, countBudget = mayRunOnDevice && countBudget)
        }
    }

    /**
     * Asks one single-turn question. [mode] overrides the use's default (the developer playground uses this).
     * Throws [AiException] with a plain reason on failure.
     */
    suspend fun generate(use: AiUse, prompt: String, image: Bitmap? = null, mode: InferenceMode? = use.mode, countBudget: Boolean = true): AiResult {
        val m = model(use, mode) ?: throw AiException(AiFailure.NO_FIREBASE)
        val mayRunOnDevice = mode != null && mode != InferenceMode.ONLY_IN_CLOUD
        val cloudOnly = !mayRunOnDevice
        if (cloudOnly && countBudget && !budget.tryTake()) throw record(use, AiFailure.QUOTA)
        val req = content {
            if (image != null) image(image)
            text(prompt)
        }
        val start = SystemClock.elapsedRealtime()
        try {
            val r = if (mayRunOnDevice) lane.withLock { withBusyRetry { timed { m.generateContent(req) } } }
            else withCloudRetry { timed { m.generateContent(req) } }
            val served = if (r.inferenceSource == InferenceSource.ON_DEVICE) Served.ON_DEVICE else Served.CLOUD
            if (served == Served.CLOUD && mayRunOnDevice && countBudget) budget.tryTake() // a fallback still spends the day's share
            val ms = SystemClock.elapsedRealtime() - start
            _log.value = _log.value + CallRecord(use, served, ms, null, System.currentTimeMillis())
            Log.i(TAG, "${use.key} served=$served ${ms}ms")
            return AiResult(r.text.orEmpty(), served, ms)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val f = if (e is AiException) e.failure else classify(e, mode)
            Log.w(TAG, "${use.key} failed: $f (${e.javaClass.simpleName}: ${e.message})")
            throw record(use, f, e)
        }
    }

    /**
     * Like [generate], but streams: [onText] gets the answer so far after each chunk. If streaming fails before any
     * text arrives (an on-device model that cannot stream), it asks once more without streaming.
     */
    suspend fun stream(use: AiUse, prompt: String, mode: InferenceMode?, onText: (String) -> Unit): AiResult {
        val m = model(use, mode) ?: throw AiException(AiFailure.NO_FIREBASE)
        val mayRunOnDevice = mode != null && mode != InferenceMode.ONLY_IN_CLOUD
        val req = content { text(prompt) }
        val start = SystemClock.elapsedRealtime()
        val sb = StringBuilder()
        var source: InferenceSource? = null
        suspend fun run() {
            val done = withTimeoutOrNull(STREAM_TIMEOUT_MS) {
                m.generateContentStream(req).collect { r ->
                    r.text?.let { sb.append(it); onText(sb.toString()) }
                    source = r.inferenceSource
                }
                true
            }
            if (done == null) throw AiException(AiFailure.TIMEOUT)
        }
        try {
            if (mayRunOnDevice) lane.withLock { withBusyRetry { run() } } else withCloudRetry { run() }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            if (sb.isEmpty() && e !is AiException && !isDeviceBusy(e) && classify(e, mode) == AiFailure.OTHER) {
                Log.i(TAG, "${use.key} stream failed, asking without streaming: ${e.javaClass.simpleName}")
                return generate(use, prompt, mode = mode, countBudget = false).also { onText(it.text) }
            }
            if (sb.isEmpty()) {
                val f = if (e is AiException) e.failure else classify(e, mode)
                Log.w(TAG, "${use.key} stream failed: $f (" + generateSequence<Throwable>(e) { it.cause }.joinToString(" <- ") { "${it.javaClass.simpleName}: ${it.message}" } + ")")
                throw record(use, f, e)
            }
            // Text already arrived: keep what came, as a cut-off answer is better than none.
        }
        val served = if (source == InferenceSource.ON_DEVICE || (source == null && mode == InferenceMode.ONLY_ON_DEVICE)) Served.ON_DEVICE else Served.CLOUD
        val ms = SystemClock.elapsedRealtime() - start
        _log.value = _log.value + CallRecord(use, served, ms, null, System.currentTimeMillis())
        Log.i(TAG, "${use.key} streamed served=$served ${ms}ms")
        return AiResult(sb.toString(), served, ms)
    }

    private fun record(use: AiUse, f: AiFailure, cause: Throwable? = null): AiException {
        _log.value = _log.value + CallRecord(use, null, 0, f, System.currentTimeMillis())
        return AiException(f, cause)
    }

    private suspend fun <T> timed(block: suspend () -> T): T =
        withTimeoutOrNull(TIMEOUT_MS) { block() } ?: throw AiException(AiFailure.TIMEOUT)

    /** AICore answers BUSY under bursts: back off 0.5 s, 1 s, 2 s. */
    private suspend fun <T> withBusyRetry(block: suspend () -> T): T {
        var wait = 500L
        repeat(3) {
            try { return block() } catch (e: Exception) {
                if (e is CancellationException || !isDeviceBusy(e)) throw e
                delay(wait); wait *= 2
            }
        }
        return block()
    }

    /** A cloud 500/503 ("high demand") usually clears in seconds: ask once more. Never retry quota or App Check. */
    private suspend fun <T> withCloudRetry(block: suspend () -> T): T = try { block() } catch (e: Exception) {
        if (e is CancellationException || !isCloudBusy(e)) throw e
        delay(2_000); block()
    }

    companion object {
        private const val TAG = "ZeroBarsAI"
        const val TIMEOUT_MS = 20_000L
        /** A streamed chat answer can run longer than a short structured one. */
        const val STREAM_TIMEOUT_MS = 60_000L
        // Whole words only: every Firebase AI error contains ":generateContent", so a bare "rate" matches everything.
        private val QUOTA = Regex("""quota|\b429\b|resource.?exhausted|rate.?limit|too many requests""", RegexOption.IGNORE_CASE)
        private val CLOUD_BUSY = Regex("""high demand|overloaded|\b50[03]\b|unavailable""", RegexOption.IGNORE_CASE)
        private val APP_CHECK = Regex("""app.?check|\b401\b|\b403\b|unauthenticated|permission.?denied""", RegexOption.IGNORE_CASE)
        private val NETWORK = Regex("""unknownhost|unable to resolve|failed to connect|network|timeout|socket""", RegexOption.IGNORE_CASE)

        fun isDeviceBusy(e: Throwable) = e.toString().contains("BUSY")
        fun isCloudBusy(e: Throwable) = e.toString().let { !QUOTA.containsMatchIn(it) && CLOUD_BUSY.containsMatchIn(it) }

        fun classify(e: Throwable, mode: InferenceMode?): AiFailure {
            val s = generateSequence(e) { it.cause }.joinToString(" | ") { "${it.javaClass.simpleName}: ${it.message}" }
            return when {
                s.contains("OnDeviceNotAvailable", ignoreCase = true) || s.contains("FEATURE_NOT_FOUND") ->
                    if (mode == InferenceMode.ONLY_ON_DEVICE) AiFailure.NO_DEVICE_MODEL else AiFailure.OFFLINE
                isDeviceBusy(e) -> AiFailure.BUSY
                QUOTA.containsMatchIn(s) -> AiFailure.QUOTA
                APP_CHECK.containsMatchIn(s) -> AiFailure.APP_CHECK
                NETWORK.containsMatchIn(s) -> AiFailure.OFFLINE
                else -> AiFailure.OTHER
            }
        }
    }
}
