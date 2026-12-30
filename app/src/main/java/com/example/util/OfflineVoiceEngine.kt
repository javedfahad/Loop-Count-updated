// DISABLED: Voice Commands feature commented out (not deleted) per user request.
// Uncomment these lines and restore sherpa_en model + sherpa-onnx AAR to re-enable.

// package com.example.util
//
// import android.annotation.SuppressLint
// import android.content.Context
// import android.media.AudioFormat
// import android.media.AudioRecord
// import android.media.MediaRecorder
// import android.util.Log
// import com.k2fsa.sherpa.onnx.FeatureConfig
// import com.k2fsa.sherpa.onnx.OfflineModelConfig
// import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
// import com.k2fsa.sherpa.onnx.OfflineRecognizer
// import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
// import kotlinx.coroutines.CancellationException
// import kotlinx.coroutines.CoroutineScope
// import kotlinx.coroutines.Dispatchers
// import kotlinx.coroutines.Job
// import kotlinx.coroutines.SupervisorJob
// import kotlinx.coroutines.cancel
// import kotlinx.coroutines.flow.MutableStateFlow
// import kotlinx.coroutines.flow.StateFlow
// import kotlinx.coroutines.flow.asStateFlow
// import kotlinx.coroutines.isActive
// import kotlinx.coroutines.launch
// import kotlinx.coroutines.sync.Mutex
// import kotlinx.coroutines.sync.withLock
// import kotlinx.coroutines.withContext
// import java.util.concurrent.atomic.AtomicBoolean
// import kotlin.math.sqrt
//
// /**
//  * Future-ready language slot for offline speech recognition.
//  * Starts with English only; additional offline models (e.g. Hindi/Hinglish) can be
//  * added here later without changing UI or command parsing architecture.
//  */
// enum class VoiceLanguageMode(
//     val displayName: String,
//     val assetDir: String
// ) {
//     ENGLISH(displayName = "English", assetDir = "sherpa_en")
// }
//
// sealed class VoiceEngineState {
//     data object Idle : VoiceEngineState()
//     data object LoadingModel : VoiceEngineState()
//     data object Listening : VoiceEngineState()
//     data object Processing : VoiceEngineState()
//     data class Error(val message: String) : VoiceEngineState()
// }
//
// /**
//  * 100% on-device offline speech-to-text engine powered by sherpa-onnx (Moonshine Tiny EN quantized).
//  * - Zero internet access, zero Google services, zero audio written to disk or uploaded.
//  * - Audio buffer is strictly capped in RAM (15s max @ 16 kHz = 240,000 float samples).
//  * - Automatically scales CPU threads based on device processor count for low-end vs flagship phones.
//  */
// class OfflineVoiceEngine(
//     context: Context,
//     val languageMode: VoiceLanguageMode = VoiceLanguageMode.ENGLISH
// ) {
//     private val appContext = context.applicationContext
//     private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
//     private val recognizerMutex = Mutex()
//
//     private val _state = MutableStateFlow<VoiceEngineState>(VoiceEngineState.Idle)
//     val state: StateFlow<VoiceEngineState> = _state.asStateFlow()
//
//     private val _amplitude = MutableStateFlow(0f)
//     val amplitude: StateFlow<Float> = _amplitude.asStateFlow()
//
//     @Volatile
//     private var recognizer: OfflineRecognizer? = null
//
//     @Volatile
//     private var activeRecord: AudioRecord? = null
//
//     @Volatile
//     private var recordingJob: Job? = null
//
//     private val isRecordingFlag = AtomicBoolean(false)
//     private val stopRequestedFlag = AtomicBoolean(false)
//     private val cancelRequestedFlag = AtomicBoolean(false)
//     private val releasedFlag = AtomicBoolean(false)
//
//     private var onTranscriptCallback: ((String) -> Unit)? = null
//
//     /**
//      * Pre-warms the offline model in the background so subsequent captures start immediately.
//      */
//     fun preload() {
//         if (releasedFlag.get() || recognizer != null) return
//         scope.launch {
//             runCatching { ensureRecognizerLoaded() }
//                 .onFailure { Log.w(TAG, "Offline voice preload failed", it) }
//         }
//     }
//
//     /**
//      * Starts capturing microphone audio into memory and invokes [onResult] on the main thread
//      * with the recognized text (or empty string if nothing was heard).
//      * Automatically finishes after ~1.4s of silence once speech begins, or after 15 seconds max.
//      */
//     @SuppressLint("MissingPermission")
//     fun startListening(onResult: (String) -> Unit) {
//         if (releasedFlag.get()) return
//         cancelCurrentCapture()
//         onTranscriptCallback = onResult
//         stopRequestedFlag.set(false)
//         cancelRequestedFlag.set(false)
//         isRecordingFlag.set(true)
//         _amplitude.value = 0f
//
//         recordingJob = scope.launch {
//             var localRecord: AudioRecord? = null
//             try {
//                 if (recognizer == null) {
//                     _state.value = VoiceEngineState.LoadingModel
//                     ensureRecognizerLoaded()
//                 }
//                 if (cancelRequestedFlag.get() || releasedFlag.get() || !isActive) {
//                     _state.value = VoiceEngineState.Idle
//                     return@launch
//                 }
//
//                 val minBufferBytes = AudioRecord.getMinBufferSize(
//                     SAMPLE_RATE_HZ,
//                     AudioFormat.CHANNEL_IN_MONO,
//                     AudioFormat.ENCODING_PCM_16BIT
//                 )
//                 if (minBufferBytes == AudioRecord.ERROR_BAD_VALUE || minBufferBytes == AudioRecord.ERROR || minBufferBytes <= 0) {
//                     emitError("Microphone is unavailable on this device. You can type your command below.")
//                     return@launch
//                 }
//                 val bufferBytes = maxOf(minBufferBytes * 2, READ_CHUNK_SAMPLES * 2 * 2)
//
//                 localRecord = AudioRecord(
//                     MediaRecorder.AudioSource.VOICE_RECOGNITION,
//                     SAMPLE_RATE_HZ,
//                     AudioFormat.CHANNEL_IN_MONO,
//                     AudioFormat.ENCODING_PCM_16BIT,
//                     bufferBytes
//                 )
//                 if (localRecord.state != AudioRecord.STATE_INITIALIZED) {
//                     // Fallback to standard MIC source on devices that don't expose VOICE_RECOGNITION
//                     runCatching { localRecord?.release() }
//                     localRecord = AudioRecord(
//                         MediaRecorder.AudioSource.MIC,
//                         SAMPLE_RATE_HZ,
//                         AudioFormat.CHANNEL_IN_MONO,
//                         AudioFormat.ENCODING_PCM_16BIT,
//                         bufferBytes
//                     )
//                 }
//                 if (localRecord.state != AudioRecord.STATE_INITIALIZED) {
//                     emitError("Could not start the microphone. You can type your command below.")
//                     return@launch
//                 }
//
//                 activeRecord = localRecord
//                 localRecord.startRecording()
//                 if (localRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
//                     emitError("Microphone could not record. Another app may be using it.")
//                     return@launch
//                 }
//
//                 _state.value = VoiceEngineState.Listening
//
//                 val pcmBuffer = ShortArray(READ_CHUNK_SAMPLES)
//                 val samples = FloatArray(MAX_SAMPLES)
//                 var sampleCount = 0
//                 var speechDetected = false
//                 var silenceSamples = 0
//                 val startTimeMs = System.currentTimeMillis()
//
//                 while (isActive && !cancelRequestedFlag.get() && !stopRequestedFlag.get() && sampleCount < MAX_SAMPLES) {
//                     val read = localRecord.read(pcmBuffer, 0, pcmBuffer.size)
//                     if (read <= 0) {
//                         if (read == AudioRecord.ERROR_INVALID_OPERATION || read == AudioRecord.ERROR_BAD_VALUE) {
//                             break
//                         }
//                         continue
//                     }
//
//                     var sumSq = 0.0
//                     val copyLen = minOf(read, MAX_SAMPLES - sampleCount)
//                     for (i in 0 until copyLen) {
//                         val norm = pcmBuffer[i] / 32768.0f
//                         samples[sampleCount + i] = norm
//                         sumSq += norm * norm
//                     }
//                     sampleCount += copyLen
//
//                     val rms = sqrt(sumSq / copyLen.coerceAtLeast(1)).toFloat()
//                     // Normalize RMS into a responsive 0f..1f range for the waveform UI
//                     val visualLevel = (rms * 7.5f).coerceIn(0f, 1f)
//                     _amplitude.value = visualLevel
//
//                     if (rms >= SPEECH_RMS_THRESHOLD) {
//                         speechDetected = true
//                         silenceSamples = 0
//                     } else if (speechDetected) {
//                         silenceSamples += copyLen
//                         if (silenceSamples >= SILENCE_AUTO_STOP_SAMPLES) {
//                             break
//                         }
//                     } else if (System.currentTimeMillis() - startTimeMs >= INITIAL_NO_SPEECH_TIMEOUT_MS) {
//                         break
//                     }
//                 }
//
//                 safeStopAndRelease(localRecord)
//                 localRecord = null
//                 activeRecord = null
//                 _amplitude.value = 0f
//                 isRecordingFlag.set(false)
//
//                 if (cancelRequestedFlag.get() || releasedFlag.get()) {
//                     _state.value = VoiceEngineState.Idle
//                     return@launch
//                 }
//
//                 if (!speechDetected || sampleCount < MIN_SPEECH_SAMPLES) {
//                     _state.value = VoiceEngineState.Idle
//                     dispatchTranscript("")
//                     return@launch
//                 }
//
//                 _state.value = VoiceEngineState.Processing
//                 val captured = samples.copyOf(sampleCount)
//                 val transcript = decodeSamples(captured)
//                 _state.value = VoiceEngineState.Idle
//                 dispatchTranscript(transcript)
//             } catch (_: CancellationException) {
//                 _state.value = VoiceEngineState.Idle
//             } catch (se: SecurityException) {
//                 Log.w(TAG, "Microphone permission missing", se)
//                 emitError("Microphone permission is needed for offline voice. You can type your command below.")
//             } catch (e: Throwable) {
//                 Log.e(TAG, "Offline voice error", e)
//                 emitError("Offline voice engine hit an error. You can type your command below.")
//             } finally {
//                 isRecordingFlag.set(false)
//                 _amplitude.value = 0f
//                 safeStopAndRelease(localRecord)
//                 if (activeRecord === localRecord) {
//                     activeRecord = null
//                 }
//             }
//         }
//     }
//
//     /**
//      * Ends the current microphone capture and immediately runs offline decoding.
//      */
//     fun stopAndTranscribe() {
//         if (isRecordingFlag.get()) {
//             stopRequestedFlag.set(true)
//         }
//     }
//
//     /**
//      * Cancels recording or pending recognition without emitting a transcript.
//      */
//     fun cancel() {
//         cancelCurrentCapture()
//         _state.value = VoiceEngineState.Idle
//         _amplitude.value = 0f
//     }
//
//     /**
//      * Releases microphone and native sherpa-onnx resources. Safe to call multiple times.
//      */
//     fun release() {
//         if (releasedFlag.getAndSet(true)) return
//         cancelCurrentCapture()
//         onTranscriptCallback = null
//         val oldRecognizer = recognizer
//         recognizer = null
//         runCatching { oldRecognizer?.release() }
//         scope.cancel()
//     }
//
//     private fun cancelCurrentCapture() {
//         cancelRequestedFlag.set(true)
//         stopRequestedFlag.set(true)
//         isRecordingFlag.set(false)
//         onTranscriptCallback = null
//         val rec = activeRecord
//         activeRecord = null
//         safeStopAndRelease(rec)
//         recordingJob?.cancel()
//         recordingJob = null
//     }
//
//     private suspend fun ensureRecognizerLoaded(): OfflineRecognizer = recognizerMutex.withLock {
//         recognizer?.let { return it }
//
//         val dir = languageMode.assetDir
//         val moonshine = OfflineMoonshineModelConfig(
//             preprocessor = "",
//             encoder = "$dir/encoder_model.ort",
//             uncachedDecoder = "",
//             cachedDecoder = "",
//             mergedDecoder = "$dir/decoder_model_merged.ort"
//         )
//         val modelConfig = OfflineModelConfig(
//             moonshine = moonshine,
//             tokens = "$dir/tokens.txt",
//             numThreads = autoThreads(),
//             debug = false,
//             provider = "cpu",
//             modelType = ""
//         )
//         val config = OfflineRecognizerConfig(
//             featConfig = FeatureConfig(
//                 sampleRate = SAMPLE_RATE_HZ,
//                 featureDim = 80
//             ),
//             modelConfig = modelConfig,
//             decodingMethod = "greedy_search"
//         )
//         val created = OfflineRecognizer(
//             assetManager = appContext.assets,
//             config = config
//         )
//         recognizer = created
//         return created
//     }
//
//     private suspend fun decodeSamples(samples: FloatArray): String = recognizerMutex.withLock {
//         val engine = recognizer ?: return ""
//         val stream = engine.createStream()
//         return try {
//             stream.acceptWaveform(samples = samples, sampleRate = SAMPLE_RATE_HZ)
//             engine.decode(stream)
//             engine.getResult(stream).text.trim()
//         } finally {
//             runCatching { stream.release() }
//         }
//     }
//
//     private suspend fun dispatchTranscript(text: String) {
//         val callback = onTranscriptCallback ?: return
//         onTranscriptCallback = null
//         withContext(Dispatchers.Main) {
//             callback(text)
//         }
//     }
//
//     private fun emitError(message: String) {
//         _amplitude.value = 0f
//         isRecordingFlag.set(false)
//         _state.value = VoiceEngineState.Error(message)
//     }
//
//     private fun safeStopAndRelease(record: AudioRecord?) {
//         if (record == null) return
//         runCatching {
//             if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
//                 record.stop()
//             }
//         }
//         runCatching { record.release() }
//     }
//
//     companion object {
//         private const val TAG = "OfflineVoiceEngine"
//         private const val SAMPLE_RATE_HZ = 16_000
//         private const val MAX_RECORD_SECONDS = 15
//         private const val MAX_SAMPLES = SAMPLE_RATE_HZ * MAX_RECORD_SECONDS
//         private const val READ_CHUNK_SAMPLES = 1_600 // 100 ms chunks
//         private const val MIN_SPEECH_SAMPLES = SAMPLE_RATE_HZ / 4 // 250 ms
//         private const val SILENCE_AUTO_STOP_SAMPLES = (SAMPLE_RATE_HZ * 14) / 10 // 1.4 s
//         private const val INITIAL_NO_SPEECH_TIMEOUT_MS = 6_000L
//         private const val SPEECH_RMS_THRESHOLD = 0.018f
//
//         internal fun autoThreads(cores: Int = Runtime.getRuntime().availableProcessors()): Int = when {
//             cores >= 8 -> 4
//             cores >= 4 -> 2
//             else -> 1
//         }
//     }
// }
