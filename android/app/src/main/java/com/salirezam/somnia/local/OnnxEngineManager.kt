package com.salirezam.somnia.local

import java.io.File

/**
 * Owns the lifecycle of all on-device ONNX engines ([LocalCillaMiniEngine],
 * [LocalPersianEzafeEngine], and [LocalPersianG2pDiacritizer]) and guarantees every native
 * `OrtSession` is closed cleanly when released.
 */
class OnnxEngineManager(
    cillaModelsDir: File,
    cillaVoiceCacheDir: File
) : AutoCloseable {
    val cillaEngine = LocalCillaMiniEngine(
        modelsDir = cillaModelsDir,
        voiceCacheDir = cillaVoiceCacheDir
    )
    private val modelsRoot: File = cillaModelsDir.parentFile ?: cillaModelsDir
    val ezafeEngine = LocalPersianEzafeEngine(modelsRootDir = modelsRoot)
    val g2pDiacritizer = LocalPersianG2pDiacritizer(modelsRootDir = modelsRoot)

    override fun close() {
        runCatching { cillaEngine.close() }
        runCatching { ezafeEngine.close() }
        runCatching { g2pDiacritizer.close() }
    }
}
