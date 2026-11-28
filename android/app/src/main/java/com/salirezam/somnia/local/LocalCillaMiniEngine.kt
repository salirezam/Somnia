package com.salirezam.somnia.local

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import com.salirezam.somnia.network.CancellationToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.nio.LongBuffer
import java.util.Random
import java.util.zip.ZipInputStream
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CillaModelStatus(
    val isReady: Boolean = false,
    val presentFiles: List<String> = emptyList(),
    val missingFiles: List<String> = LocalCillaMiniEngine.REQUIRED_FILES,
    val totalBytes: Long = 0L,
    val modelDirPath: String = ""
) {
    val totalMegabytes: Double
        get() = totalBytes / (1024.0 * 1024.0)
}

data class CillaMiniConfig(
    val bundleVersion: Int = 2,
    val modelRepo: String = "mehdi-hf/cilla-mini",
    val sampleRate: Int = 24000,
    val frameSize: Int = 1920,
    val encoderSamples: Int = 122880,
    val latentDim: Int = 32,
    val flowType: String = "drifting",
    val lsdSteps: Int = 1,
    val temperature: Float = 0.3f,
    val eosThreshold: Float = -2.0f,
    val minFrames: Int = 6,
    val maxFramesPerChunk: Int = 350
) {
    companion object {
        fun fromFileOrDefault(file: File): CillaMiniConfig {
            if (!file.exists()) return CillaMiniConfig()
            return runCatching {
                val root = JSONObject(file.readText(Charsets.UTF_8))
                CillaMiniConfig(
                    bundleVersion = root.optInt("bundle_version", 1),
                    modelRepo = root.optString("model_repo", "mehdi-hf/cilla-mini"),
                    sampleRate = root.optInt("sample_rate", 24000),
                    frameSize = root.optInt("frame_size", 1920),
                    encoderSamples = root.optInt("encoder_samples", 122880).coerceAtLeast(1920),
                    latentDim = root.optInt("latent_dim", 32),
                    flowType = root.optString("flow_type", "drifting"),
                    lsdSteps = root.optInt("lsd_steps", 1).coerceIn(1, 16),
                    temperature = root.optDouble("temperature", 0.3).toFloat().coerceIn(0.05f, 2.0f),
                    eosThreshold = root.optDouble("eos_threshold", -2.0).toFloat(),
                    minFrames = root.optInt("min_frames", 6).coerceAtLeast(1),
                    maxFramesPerChunk = root.optInt("max_frames_per_chunk", 350).coerceIn(50, 2000)
                )
            }.getOrDefault(CillaMiniConfig())
        }
    }
}

/**
 * 100% offline on-device Persian TTS & zero-shot voice-cloning engine for mehdi-hf/cilla-mini
 * running via ONNX Runtime Android (com.microsoft.onnxruntime:onnxruntime-android).
 *
 * Pipeline:
 *   1. mimi_encoder.onnx (FP32) encodes a recorded 24kHz voice WAV -> speaker conditioning tensor
 *      (cached on disk per voice file so subsequent story generations skip voice encoding).
 *   2. SentencePieceUnigramTokenizer + text_conditioner.onnx encodes Persian text -> embeddings.
 *   3. flow_lm_main.onnx + flow_lm_flow.onnx autoregressively generates 32-dim audio latents
 *      (using Cilla-Mini's 1-step drifting sampler head).
 *   4. mimi_decoder.onnx decodes latents -> 24kHz mono PCM waveform -> WAV file.
 */
class LocalCillaMiniEngine(
    private val modelsDir: File,
    private val voiceCacheDir: File = File(modelsDir, "voice_cache")
) {
    private var ortEnv: OrtEnvironment? = null
    private var mimiEncoderSession: OrtSession? = null
    private var textConditionerSession: OrtSession? = null
    private var flowLmMainSession: OrtSession? = null
    private var flowLmFlowSession: OrtSession? = null
    private var mimiDecoderSession: OrtSession? = null
    private var tokenizer: SentencePieceUnigramTokenizer? = null
    private var config: CillaMiniConfig = CillaMiniConfig()

    @Volatile
    private var isInitialized: Boolean = false

    fun inspectStatus(): CillaModelStatus {
        modelsDir.mkdirs()
        val present = mutableListOf<String>()
        val missing = mutableListOf<String>()
        var totalBytes = 0L
        for (name in REQUIRED_FILES) {
            val f = File(modelsDir, name)
            if (f.exists() && f.length() > 16) {
                present.add(name)
                totalBytes += f.length()
            } else {
                missing.add(name)
            }
        }
        return CillaModelStatus(
            isReady = missing.isEmpty(),
            presentFiles = present,
            missingFiles = missing,
            totalBytes = totalBytes,
            modelDirPath = modelsDir.absolutePath
        )
    }

    @Synchronized
    fun ensureInitialized(): Boolean {
        if (isInitialized) return true
        val status = inspectStatus()
        if (!status.isReady) return false

        return try {
            val env = OrtEnvironment.getEnvironment()
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(threads)
                setInterOpNumThreads(1)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }

            config = CillaMiniConfig.fromFileOrDefault(File(modelsDir, FILE_CONFIG))
            tokenizer = SentencePieceUnigramTokenizer.fromFile(File(modelsDir, FILE_TOKENIZER))
            mimiEncoderSession = env.createSession(File(modelsDir, FILE_MIMI_ENCODER).absolutePath, opts)
            textConditionerSession = env.createSession(File(modelsDir, FILE_TEXT_CONDITIONER).absolutePath, opts)
            flowLmMainSession = env.createSession(File(modelsDir, FILE_FLOW_LM_MAIN).absolutePath, opts)
            flowLmFlowSession = env.createSession(File(modelsDir, FILE_FLOW_LM_FLOW).absolutePath, opts)
            mimiDecoderSession = env.createSession(File(modelsDir, FILE_MIMI_DECODER).absolutePath, opts)
            ortEnv = env
            isInitialized = true
            true
        } catch (_: Exception) {
            close()
            false
        }
    }

    @Synchronized
    fun close() {
        isInitialized = false
        runCatching { mimiEncoderSession?.close() }
        runCatching { textConditionerSession?.close() }
        runCatching { flowLmMainSession?.close() }
        runCatching { flowLmFlowSession?.close() }
        runCatching { mimiDecoderSession?.close() }
        mimiEncoderSession = null
        textConditionerSession = null
        flowLmMainSession = null
        flowLmFlowSession = null
        mimiDecoderSession = null
        tokenizer = null
    }

    fun clearVoiceCache() {
        voiceCacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    /**
     * Synthesizes a full Persian story locally on-device using Cilla-Mini and writes a 24kHz mono WAV.
     */
    suspend fun synthesizeStory(
        storyText: String,
        voiceSampleFile: File?,
        destAudioFile: File,
        cancellationToken: CancellationToken? = null,
        onProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (cancellationToken?.isCancelled == true) return@withContext false
        if (!ensureInitialized()) return@withContext false

        val env = ortEnv ?: return@withContext false
        val tok = tokenizer ?: return@withContext false
        val textCondSess = textConditionerSession ?: return@withContext false
        val flowMainSess = flowLmMainSession ?: return@withContext false
        val flowHeadSess = flowLmFlowSession ?: return@withContext false
        val mimiDecSess = mimiDecoderSession ?: return@withContext false

        try {
            // 1. Encode or load cached speaker conditioning from recorded voice sample
            val voiceCond = if (voiceSampleFile != null && voiceSampleFile.exists() && voiceSampleFile.length() > 512) {
                encodeOrLoadVoiceConditioning(env, voiceSampleFile)
            } else {
                null
            }
            if (cancellationToken?.isCancelled == true) return@withContext false

            // 2. Split story text into manageable Persian chunks
            val chunks = splitPersianForCilla(storyText, maxChars = 220)
            if (chunks.isEmpty()) return@withContext false
            onProgress?.invoke(0, chunks.size)

            val pcmOut = ByteArrayOutputStream()
            val silenceMs = 250L
            val silenceBetweenChunks = ByteArray((config.sampleRate * (silenceMs / 1000f)).toInt() * 2) // 250ms silence
            val chunkDurationsMs = mutableListOf<Long>()
            val synthesizedTexts = mutableListOf<String>()

            for ((chunkIdx, chunkText) in chunks.withIndex()) {
                if (cancellationToken?.isCancelled == true) return@withContext false

                val tokenIds = tok.encode(chunkText, addBos = false, addEos = false)
                if (tokenIds.isEmpty()) continue

                val chunkPcm = synthesizeChunk(
                    env = env,
                    tokenIds = tokenIds,
                    voiceCond = voiceCond,
                    textCondSess = textCondSess,
                    flowMainSess = flowMainSess,
                    flowHeadSess = flowHeadSess,
                    mimiDecSess = mimiDecSess,
                    cancellationToken = cancellationToken
                ) ?: return@withContext false

                if (cancellationToken?.isCancelled == true) return@withContext false
                pcmOut.write(chunkPcm)
                val speechMs = (chunkPcm.size.toLong() / 2L) * 1000L / config.sampleRate.toLong().coerceAtLeast(8000L)
                val addedSilence = if (chunkIdx < chunks.lastIndex) {
                    pcmOut.write(silenceBetweenChunks)
                    silenceMs
                } else {
                    0L
                }
                chunkDurationsMs.add((speechMs + addedSilence).coerceAtLeast(1L))
                synthesizedTexts.add(chunkText)
                onProgress?.invoke(chunkIdx + 1, chunks.size)
            }

            val allPcm = pcmOut.toByteArray()
            if (allPcm.isEmpty() || cancellationToken?.isCancelled == true) return@withContext false

            writeWavFile(destAudioFile, allPcm, sampleRate = config.sampleRate, channels = 1)
            val ok = destAudioFile.exists() && destAudioFile.length() > 1024
            if (ok) {
                runCatching {
                    com.salirezam.somnia.model.writeAudioSyncSidecar(
                        destAudioFile = destAudioFile,
                        durationsMs = chunkDurationsMs,
                        segmentTexts = synthesizedTexts
                    )
                }
            }
            ok
        } catch (_: Exception) {
            false
        }
    }

    private data class FloatTensorData(val data: FloatArray, val shape: LongArray)

    private fun encodeOrLoadVoiceConditioning(env: OrtEnvironment, voiceFile: File): FloatTensorData? {
        voiceCacheDir.mkdirs()
        val cacheKey = "v2_${voiceFile.nameWithoutExtension}_${voiceFile.lastModified()}_${voiceFile.length()}.bin"
        val cacheFile = File(voiceCacheDir, cacheKey)

        // Load from cache if available
        if (cacheFile.exists() && cacheFile.length() > 16) {
            runCatching {
                DataInputStream(BufferedInputStream(FileInputStream(cacheFile))).use { dis ->
                    val rank = dis.readInt()
                    val shape = LongArray(rank) { dis.readLong() }
                    val count = dis.readInt()
                    val data = FloatArray(count) { dis.readFloat() }
                    return FloatTensorData(data, shape)
                }
            }
        }

        // Encode raw 24kHz mono WAV with mimi_encoder.onnx at exact exported window (encoderSamples = 5.12s)
        val encSess = mimiEncoderSession ?: return null
        val rawSamples = readWavAsMono24kFloat(voiceFile, targetRate = config.sampleRate, maxSeconds = 15)
            ?: return null
        if (rawSamples.isEmpty()) return null

        // 1. Trim leading silence so the 5.12s window captures actual speech (keep 80ms lead-in)
        var startIdx = 0
        val winSize = (config.sampleRate * 0.02f).toInt().coerceAtLeast(1)
        var i = 0
        while (i + winSize < rawSamples.size) {
            var peak = 0f
            for (j in i until (i + winSize)) {
                val a = kotlin.math.abs(rawSamples[j])
                if (a > peak) peak = a
            }
            if (peak > 0.02f) {
                startIdx = (i - (config.sampleRate * 0.08f).toInt()).coerceAtLeast(0)
                break
            }
            i += winSize
        }

        // 2. Copy up to (encoderSamples - 150ms trailing pause) and RMS-normalize to ~0.12
        val targetLen = config.encoderSamples
        val trailingPause = (config.sampleRate * 0.15f).toInt()
        val usableLen = (targetLen - trailingPause).coerceAtLeast(config.frameSize)
        val available = (rawSamples.size - startIdx).coerceAtLeast(0)
        val copyLen = minOf(available, usableLen)
        val padded = FloatArray(targetLen)
        var sumSq = 0.0
        for (k in 0 until copyLen) {
            val s = rawSamples[startIdx + k]
            padded[k] = s
            sumSq += (s * s).toDouble()
        }
        val rms = sqrt(sumSq / copyLen.coerceAtLeast(1)).toFloat()
        if (rms > 0.002f) {
            val gain = (0.12f / rms).coerceIn(0.25f, 8.0f)
            for (k in 0 until copyLen) {
                padded[k] = (padded[k] * gain).coerceIn(-0.95f, 0.95f)
            }
        }
        // Smooth 30ms fade-out into trailing pause (matching pocket-tts end_on_pause)
        val fadeOut = minOf((config.sampleRate * 0.03f).toInt(), copyLen)
        for (k in 0 until fadeOut) {
            val idx = copyLen - fadeOut + k
            padded[idx] *= 1f - (k.toFloat() / fadeOut.toFloat())
        }

        val inputName = encSess.inputNames.first()
        val audioTensor = OnnxTensor.createTensor(
            env,
            FloatBuffer.wrap(padded),
            longArrayOf(1L, 1L, targetLen.toLong())
        )
        return try {
            encSess.run(mapOf(inputName to audioTensor)).use { result ->
                val outTensor = result[0] as OnnxTensor
                val shape = outTensor.info.shape
                val fb = outTensor.floatBuffer
                val data = FloatArray(fb.remaining())
                fb.get(data)

                // Persist to cache for instant reuse
                runCatching {
                    DataOutputStream(FileOutputStream(cacheFile)).use { dos ->
                        dos.writeInt(shape.size)
                        shape.forEach { dos.writeLong(it) }
                        dos.writeInt(data.size)
                        data.forEach { dos.writeFloat(it) }
                    }
                }
                FloatTensorData(data, shape)
            }
        } finally {
            audioTensor.close()
        }
    }

    private fun synthesizeChunk(
        env: OrtEnvironment,
        tokenIds: LongArray,
        voiceCond: FloatTensorData?,
        textCondSess: OrtSession,
        flowMainSess: OrtSession,
        flowHeadSess: OrtSession,
        mimiDecSess: OrtSession,
        cancellationToken: CancellationToken?
    ): ByteArray? {
        // 1. Run text_conditioner.onnx
        val textEmb: FloatTensorData = run {
            val inName = textCondSess.inputNames.first()
            val tokTensor = OnnxTensor.createTensor(
                env,
                LongBuffer.wrap(tokenIds),
                longArrayOf(1L, tokenIds.size.toLong())
            )
            try {
                textCondSess.run(mapOf(inName to tokTensor)).use { res ->
                    val out = res[0] as OnnxTensor
                    val fb = out.floatBuffer
                    val arr = FloatArray(fb.remaining())
                    fb.get(arr)
                    FloatTensorData(arr, out.info.shape)
                }
            } finally {
                tokTensor.close()
            }
        }

        val embDim = textEmb.shape.last().toInt()
        val ldim = config.latentDim

        // 2. Initialize dynamic KV-cache states for flow_lm_main.onnx
        var lmStates = initZeroStates(env, flowMainSess, skipNames = setOf("sequence", "text_embeddings"))
        val generatedLatents = ArrayList<FloatArray>(128)
        val rng = Random(System.nanoTime())

        try {
            // 2a. Prefill voice conditioning if present
            if (voiceCond != null) {
                lmStates = runFlowLmStep(
                    env = env,
                    session = flowMainSess,
                    sequence = FloatTensorData(FloatArray(0), longArrayOf(1L, 0L, ldim.toLong())),
                    textEmbeddings = voiceCond,
                    states = lmStates
                ).second
            }

            // 2b. Prefill text embeddings
            lmStates = runFlowLmStep(
                env = env,
                session = flowMainSess,
                sequence = FloatTensorData(FloatArray(0), longArrayOf(1L, 0L, ldim.toLong())),
                textEmbeddings = textEmb,
                states = lmStates
            ).second

            // 2c. Autoregressive latent generation starting from BOS (NaN vector)
            var currentLatent = FloatArray(ldim) { Float.NaN }
            val emptyTextEmb = FloatTensorData(FloatArray(0), longArrayOf(1L, 0L, embDim.toLong()))

            for (step in 0 until config.maxFramesPerChunk) {
                if (cancellationToken?.isCancelled == true) return null

                val (stepOut, nextStates) = runFlowLmStep(
                    env = env,
                    session = flowMainSess,
                    sequence = FloatTensorData(currentLatent, longArrayOf(1L, 1L, ldim.toLong())),
                    textEmbeddings = emptyTextEmb,
                    states = lmStates
                )
                lmStates = nextStates

                val condVec = stepOut.first
                val eosLogit = stepOut.second
                if (step >= config.minFrames && eosLogit > config.eosThreshold) {
                    break
                }

                // Sample latent via flow_lm_flow.onnx (1-step drifting sampler or multi-step Euler)
                val nextLatent = runFlowHead(
                    env = env,
                    session = flowHeadSess,
                    cond = condVec,
                    ldim = ldim,
                    rng = rng
                )
                generatedLatents.add(nextLatent)
                currentLatent = nextLatent
            }
        } finally {
            lmStates.values.forEach { runCatching { it.close() } }
        }

        if (generatedLatents.isEmpty() || cancellationToken?.isCancelled == true) return null

        // 3. Decode latents 1 frame at a time into 24kHz PCM via mimi_decoder.onnx
        var decStates = initZeroStates(env, mimiDecSess, skipNames = setOf("latent"))
        val decodedFloats = ArrayList<FloatArray>(generatedLatents.size)
        val muteSamples = (config.sampleRate * 0.07f).toInt()
        val fadeSamples = (config.sampleRate * 0.02f).toInt()
        var totalDecodedSamples = 0
        var peakAbs = 0f
        try {
            for (frameLatent in generatedLatents) {
                if (cancellationToken?.isCancelled == true) return null

                val inputs = HashMap<String, OnnxTensor>(decStates.size + 1)
                val latentTensor = OnnxTensor.createTensor(
                    env,
                    FloatBuffer.wrap(frameLatent),
                    longArrayOf(1L, 1L, ldim.toLong())
                )
                inputs["latent"] = latentTensor
                inputs.putAll(decStates)

                val nextDecStates = HashMap<String, OnnxTensor>(decStates.size)
                try {
                    mimiDecSess.run(inputs).use { res ->
                        val audioOut = res[0] as OnnxTensor
                        val fb = audioOut.floatBuffer
                        val samples = FloatArray(fb.remaining())
                        fb.get(samples)
                        // clean_start matching speak_fa.py: mute initial 70ms click + 20ms smooth fade-in
                        for (sIdx in samples.indices) {
                            val globalIdx = totalDecodedSamples + sIdx
                            if (globalIdx < muteSamples) {
                                samples[sIdx] = 0f
                            } else if (globalIdx < muteSamples + fadeSamples) {
                                val gain = (globalIdx - muteSamples).toFloat() / fadeSamples.toFloat()
                                samples[sIdx] *= gain
                            }
                            val absV = kotlin.math.abs(samples[sIdx])
                            if (absV > peakAbs) peakAbs = absV
                        }
                        totalDecodedSamples += samples.size
                        decodedFloats.add(samples)

                        val outNames = mimiDecSess.outputNames.toList()
                        for (idx in 1 until outNames.size) {
                            val outName = outNames[idx]
                            val stateKey = outName.removePrefix("out_")
                            nextDecStates[stateKey] = cloneTensor(env, res[idx] as OnnxTensor)
                        }
                    }
                } finally {
                    latentTensor.close()
                    decStates.values.forEach { runCatching { it.close() } }
                }
                decStates = nextDecStates
            }
        } finally {
            decStates.values.forEach { runCatching { it.close() } }
        }

        val gainScale = if (peakAbs > 0.01f && peakAbs < 0.72f) {
            (0.75f / peakAbs).coerceAtMost(6.0f)
        } else {
            1.0f
        }
        val pcmStream = ByteArrayOutputStream(totalDecodedSamples * 2)
        for (samples in decodedFloats) {
            if (gainScale != 1.0f) {
                for (i in samples.indices) samples[i] *= gainScale
            }
            writeFloatSamplesAsPcm16(samples, pcmStream)
        }

        return pcmStream.toByteArray()
    }

    private fun runFlowLmStep(
        env: OrtEnvironment,
        session: OrtSession,
        sequence: FloatTensorData,
        textEmbeddings: FloatTensorData,
        states: Map<String, OnnxTensor>
    ): Pair<Pair<FloatTensorData, Float>, Map<String, OnnxTensor>> {
        val inputs = HashMap<String, OnnxTensor>(states.size + 2)
        val seqTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(sequence.data), sequence.shape)
        val embTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(textEmbeddings.data), textEmbeddings.shape)
        inputs["sequence"] = seqTensor
        inputs["text_embeddings"] = embTensor
        inputs.putAll(states)

        val nextStates = HashMap<String, OnnxTensor>(states.size)
        return try {
            session.run(inputs).use { res ->
                val condTensor = res[0] as OnnxTensor
                val condFb = condTensor.floatBuffer
                val condArr = FloatArray(condFb.remaining())
                condFb.get(condArr)
                val condData = FloatTensorData(condArr, condTensor.info.shape)

                val eosTensor = res[1] as OnnxTensor
                val eosLogit = eosTensor.floatBuffer.get(0)

                val outNames = session.outputNames.toList()
                for (idx in 2 until outNames.size) {
                    val outName = outNames[idx]
                    val stateKey = outName.removePrefix("out_")
                    nextStates[stateKey] = cloneTensor(env, res[idx] as OnnxTensor)
                }
                (condData to eosLogit) to nextStates
            }
        } finally {
            seqTensor.close()
            embTensor.close()
            states.values.forEach { runCatching { it.close() } }
        }
    }

    private fun runFlowHead(
        env: OrtEnvironment,
        session: OrtSession,
        cond: FloatTensorData,
        ldim: Int,
        rng: Random
    ): FloatArray {
        val std = sqrt(config.temperature.toDouble()).toFloat()
        val x = FloatArray(ldim) { nextGaussian(rng) * std }
        val steps = config.lsdSteps
        val dt = 1.0f / steps.toFloat()
        val inputNames = session.inputNames

        val cTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(cond.data), cond.shape)
        try {
            for (i in 0 until steps) {
                val sVal = i * dt
                val tVal = (i + 1) * dt
                val xTensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(x), longArrayOf(1L, ldim.toLong()))
                val sTensor = if ("s" in inputNames) {
                    OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(sVal)), longArrayOf(1L, 1L))
                } else null
                val tTensor = if ("t" in inputNames) {
                    OnnxTensor.createTensor(env, FloatBuffer.wrap(floatArrayOf(tVal)), longArrayOf(1L, 1L))
                } else null

                try {
                    val feed = HashMap<String, OnnxTensor>(4)
                    feed["c"] = cTensor
                    feed["x"] = xTensor
                    if (sTensor != null) feed["s"] = sTensor
                    if (tTensor != null) feed["t"] = tTensor

                    session.run(feed).use { res ->
                        val outTensor = res[0] as OnnxTensor
                        val fb = outTensor.floatBuffer
                        val v = FloatArray(fb.remaining())
                        fb.get(v)
                        if (config.flowType == "drifting") {
                            // One-step drifting head outputs the latent sample directly
                            System.arraycopy(v, 0, x, 0, minOf(ldim, v.size))
                        } else {
                            for (j in 0 until ldim) {
                                x[j] += v[j] * dt
                            }
                        }
                    }
                } finally {
                    xTensor.close()
                    sTensor?.close()
                    tTensor?.close()
                }
            }
        } finally {
            cTensor.close()
        }
        return x
    }

    private fun initZeroStates(
        env: OrtEnvironment,
        session: OrtSession,
        skipNames: Set<String>
    ): Map<String, OnnxTensor> {
        val map = LinkedHashMap<String, OnnxTensor>()
        for ((name, nodeInfo) in session.inputInfo) {
            if (name in skipNames) continue
            val tInfo = nodeInfo.info as? TensorInfo ?: continue
            val concreteShape = LongArray(tInfo.shape.size) { idx ->
                val d = tInfo.shape[idx]
                if (d < 0L) 0L else d
            }
            val numElems = concreteShape.fold(1L) { acc, d -> acc * d }.toInt()
            val tensor = when (tInfo.type) {
                OnnxJavaType.BOOL -> {
                    val initVal: Byte = if (name.endsWith("_first")) 1 else 0
                    OnnxTensor.createTensor(
                        env,
                        ByteBuffer.wrap(ByteArray(numElems) { initVal }),
                        concreteShape,
                        OnnxJavaType.BOOL
                    )
                }
                OnnxJavaType.INT64 -> OnnxTensor.createTensor(env, LongBuffer.wrap(LongArray(numElems)), concreteShape)
                OnnxJavaType.INT32 -> OnnxTensor.createTensor(env, IntBuffer.wrap(IntArray(numElems)), concreteShape)
                else -> OnnxTensor.createTensor(env, FloatBuffer.wrap(FloatArray(numElems)), concreteShape)
            }
            map[name] = tensor
        }
        return map
    }

    private fun cloneTensor(env: OrtEnvironment, source: OnnxTensor): OnnxTensor {
        val info = source.info
        val shape = info.shape
        return when (info.type) {
            OnnxJavaType.BOOL -> {
                val bb = source.byteBuffer
                val arr = ByteArray(bb.remaining())
                bb.get(arr)
                OnnxTensor.createTensor(env, ByteBuffer.wrap(arr), shape, OnnxJavaType.BOOL)
            }
            OnnxJavaType.INT64 -> {
                val lb = source.longBuffer
                val arr = LongArray(lb.remaining())
                lb.get(arr)
                OnnxTensor.createTensor(env, LongBuffer.wrap(arr), shape)
            }
            OnnxJavaType.INT32 -> {
                val ib = source.intBuffer
                val arr = IntArray(ib.remaining())
                ib.get(arr)
                OnnxTensor.createTensor(env, IntBuffer.wrap(arr), shape)
            }
            else -> {
                val fb = source.floatBuffer
                val arr = FloatArray(fb.remaining())
                fb.get(arr)
                OnnxTensor.createTensor(env, FloatBuffer.wrap(arr), shape)
            }
        }
    }

    private fun nextGaussian(rng: Random): Float {
        val u1 = rng.nextDouble().coerceAtLeast(1e-7)
        val u2 = rng.nextDouble()
        return (sqrt(-2.0 * ln(u1)) * cos(2.0 * Math.PI * u2)).toFloat()
    }

    /**
     * Downloads a zipped Cilla-Mini ONNX bundle over HTTPS from a user-provided URL and extracts it safely into modelsDir.
     */
    suspend fun downloadAndExtractBundle(bundleUrl: String): Result<CillaModelStatus> = withContext(Dispatchers.IO) {
        val trimmed = bundleUrl.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(SecurityException("Only HTTPS URLs are allowed for ONNX model bundles"))
        }
        val maxBundleBytes = 250L * 1024L * 1024L // 250 MB download cap
        val tmpZip = File(modelsDir, "cilla_bundle_download.zip.tmp")
        try {
            modelsDir.mkdirs()
            var currentUrl = trimmed
            var conn: HttpURLConnection? = null
            for (redirect in 0..5) {
                if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                    return@withContext Result.failure(SecurityException("Blocked non-HTTPS redirect for model bundle"))
                }
                val c = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 180_000
                    instanceFollowRedirects = false
                }
                val code = c.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = c.getHeaderField("Location") ?: break
                    c.disconnect()
                    currentUrl = if (loc.startsWith("http", ignoreCase = true)) loc else URL(URL(currentUrl), loc).toString()
                    continue
                }
                conn = c
                break
            }
            val activeConn = conn ?: return@withContext Result.failure(IllegalStateException("Connection failed"))
            if (activeConn.responseCode !in 200..299) {
                val code = activeConn.responseCode
                activeConn.disconnect()
                return@withContext Result.failure(IllegalStateException("HTTP $code"))
            }
            if (activeConn.contentLengthLong > maxBundleBytes) {
                activeConn.disconnect()
                return@withContext Result.failure(SecurityException("Model bundle exceeds 250 MB limit"))
            }
            val buffer = ByteArray(32_768)
            var totalRead = 0L
            activeConn.inputStream.use { input ->
                FileOutputStream(tmpZip).use { out ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalRead += read
                        if (totalRead > maxBundleBytes) {
                            throw SecurityException("Model bundle download exceeded 250 MB limit")
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }
            activeConn.disconnect()
            val extracted = extractZipIntoModelsDir(tmpZip)
            tmpZip.delete()
            close() // force reload on next synthesis
            if (extracted.isReady) {
                Result.success(extracted)
            } else {
                Result.failure(
                    IllegalStateException("Bundle missing files: ${extracted.missingFiles.joinToString(", ")}")
                )
            }
        } catch (e: Exception) {
            runCatching { tmpZip.delete() }
            Result.failure(e)
        }
    }

    fun extractZipIntoModelsDir(zipFile: File): CillaModelStatus {
        modelsDir.mkdirs()
        val maxEntries = 64
        val maxTotalBytes = 300L * 1024L * 1024L // 300 MB uncompressed cap
        val seenNames = HashSet<String>()
        var entryCount = 0
        var totalUncompressed = 0L
        val buffer = ByteArray(32_768)

        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryCount++
                if (entryCount > maxEntries) {
                    throw SecurityException("Model ZIP exceeds entry count limit ($maxEntries)")
                }
                if (!entry.isDirectory) {
                    val fileName = File(entry.name).name
                    if (fileName in ALLOWED_IMPORT_FILES) {
                        if (!seenNames.add(fileName)) {
                            throw SecurityException("Duplicate model entry rejected: $fileName")
                        }
                        val dest = File(modelsDir, fileName)
                        FileOutputStream(dest).use { out ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                totalUncompressed += read
                                if (totalUncompressed > maxTotalBytes) {
                                    throw SecurityException("Model ZIP exceeds 300 MB uncompressed limit")
                                }
                                out.write(buffer, 0, read)
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        close()
        return inspectStatus()
    }

    companion object {
        const val FILE_MIMI_ENCODER = "mimi_encoder.onnx"
        const val FILE_TEXT_CONDITIONER = "text_conditioner.onnx"
        const val FILE_FLOW_LM_MAIN = "flow_lm_main.onnx"
        const val FILE_FLOW_LM_FLOW = "flow_lm_flow.onnx"
        const val FILE_MIMI_DECODER = "mimi_decoder.onnx"
        const val FILE_TOKENIZER = "tokenizer.json"
        const val FILE_CONFIG = "cilla_config.json"

        val REQUIRED_FILES = listOf(
            FILE_MIMI_ENCODER,
            FILE_TEXT_CONDITIONER,
            FILE_FLOW_LM_MAIN,
            FILE_FLOW_LM_FLOW,
            FILE_MIMI_DECODER,
            FILE_TOKENIZER
        )

        val ALLOWED_IMPORT_FILES = (REQUIRED_FILES + FILE_CONFIG).toSet()

        fun splitPersianForCilla(text: String, maxChars: Int = 220): List<String> {
            val cleaned = SentencePieceUnigramTokenizer.normalizePersianForCilla(text)
            if (cleaned.isEmpty()) return emptyList()
            if (cleaned.length <= maxChars) return listOf(cleaned)

            val chunks = mutableListOf<String>()
            val sentences = cleaned.split(Regex("(?<=[.!؟?؛\n])\\s+"))
            val current = StringBuilder()

            for (sentence in sentences) {
                val s = sentence.trim()
                if (s.isEmpty()) continue
                if (current.isNotEmpty() && current.length + s.length + 1 > maxChars) {
                    chunks.add(current.toString().trim())
                    current.clear()
                }
                if (s.length <= maxChars) {
                    if (current.isNotEmpty()) current.append(' ')
                    current.append(s)
                } else {
                    // Hard-wrap long sentence at word boundaries
                    val words = s.split(' ')
                    for (w in words) {
                        if (current.isNotEmpty() && current.length + w.length + 1 > maxChars) {
                            chunks.add(current.toString().trim())
                            current.clear()
                        }
                        if (current.isNotEmpty()) current.append(' ')
                        current.append(w)
                    }
                }
            }
            if (current.isNotEmpty()) {
                chunks.add(current.toString().trim())
            }
            return chunks.map { ch ->
                if (ch.endsWith(".") || ch.endsWith("؟") || ch.endsWith("!")) ch else "$ch."
            }
        }

        fun readWavAsMono24kFloat(wavFile: File, targetRate: Int = 24000, maxSeconds: Int = 15): FloatArray? {
            return try {
                val bytes = wavFile.readBytes()
                if (bytes.size < 44) return null
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF") return null

                var pos = 12
                var channels = 1
                var sampleRate = targetRate
                var bitsPerSample = 16
                var dataOffset = -1
                var dataSize = 0

                while (pos + 8 <= bytes.size) {
                    val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
                    val chunkSize = bb.getInt(pos + 4)
                    val payloadPos = pos + 8
                    if (chunkId == "fmt " && payloadPos + 16 <= bytes.size) {
                        channels = bb.getShort(payloadPos + 2).toInt().coerceAtLeast(1)
                        sampleRate = bb.getInt(payloadPos + 4).coerceAtLeast(8000)
                        bitsPerSample = bb.getShort(payloadPos + 14).toInt()
                    } else if (chunkId == "data") {
                        dataOffset = payloadPos
                        dataSize = chunkSize.coerceAtMost(bytes.size - payloadPos)
                        break
                    }
                    pos = payloadPos + chunkSize + (chunkSize and 1)
                }

                if (dataOffset < 0 || dataSize <= 0 || bitsPerSample != 16) return null
                val totalFrames = dataSize / (2 * channels)
                val maxFrames = minOf(totalFrames, sampleRate * maxSeconds)
                val mono = FloatArray(maxFrames)

                for (i in 0 until maxFrames) {
                    var sum = 0f
                    for (ch in 0 until channels) {
                        val byteIdx = dataOffset + (i * channels + ch) * 2
                        val sample = bb.getShort(byteIdx).toFloat() / 32768f
                        sum += sample
                    }
                    mono[i] = sum / channels
                }

                if (sampleRate == targetRate) {
                    mono
                } else {
                    resampleLinear(mono, sampleRate, targetRate)
                }
            } catch (_: Exception) {
                null
            }
        }

        fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
            if (input.isEmpty() || srcRate == dstRate) return input
            val outLen = ((input.size.toLong() * dstRate) / srcRate).toInt().coerceAtLeast(1)
            val output = FloatArray(outLen)
            val ratio = srcRate.toDouble() / dstRate.toDouble()
            for (i in 0 until outLen) {
                val srcPos = i * ratio
                val idx = srcPos.toInt().coerceIn(0, input.lastIndex)
                val nextIdx = (idx + 1).coerceAtMost(input.lastIndex)
                val frac = (srcPos - idx).toFloat()
                output[i] = input[idx] * (1f - frac) + input[nextIdx] * frac
            }
            return output
        }

        private fun writeFloatSamplesAsPcm16(samples: FloatArray, out: ByteArrayOutputStream) {
            val buf = ByteArray(samples.size * 2)
            for (i in samples.indices) {
                val clamped = samples[i].coerceIn(-1f, 1f)
                val s = (clamped * 32767f).roundToInt().coerceIn(-32768, 32767)
                buf[i * 2] = (s and 0xFF).toByte()
                buf[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
            }
            out.write(buf)
        }

        fun writeWavFile(destFile: File, pcmData: ByteArray, sampleRate: Int, channels: Int) {
            val byteRate = sampleRate * channels * 2
            val totalDataLen = pcmData.size + 36
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1)
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort((channels * 2).toShort())
                putShort(16)
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(pcmData.size)
            }.array()

            FileOutputStream(destFile).use { out ->
                out.write(header)
                out.write(pcmData)
                out.flush()
            }
        }
    }
}
