package com.dumbbudget.core.ai

import com.dumbbudget.core.common.di.DefaultDispatcher
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import dev.ffmpegkit.llama.LlamaModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton

data class SlmInferenceOutput(
    val rawText: String,
    val tokensGenerated: Int,
    val tokensPerSecond: Float,
    val generateTimeMs: Long,
    val modelFileName: String,
)

/**
 * On-device GGUF SLM inference engine.
 * Runs exclusively off the main thread, enforces [LocalAiGuardrails], and releases RAM via [close].
 */
interface LocalSlmEngine : AutoCloseable {
    fun isGgufModelReady(): Boolean

    suspend fun generate(
        scope: LocalAiTaskScope,
        userPrompt: String,
        maxTokens: Int = LocalAiGuardrails.DEFAULT_MAX_OUTPUT_TOKENS,
    ): Result<SlmInferenceOutput>

    fun releaseModel()
}

@Singleton
class LlamaCppSlmEngine @Inject constructor(
    private val localSlmManager: LocalSlmManager,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : LocalSlmEngine {

    private val inferenceMutex = Mutex()
    private var loadedModel: LlamaModel? = null
    private var loadedModelPath: String? = null

    override fun isGgufModelReady(): Boolean {
        val file = localSlmManager.getInstalledModelFile() ?: return false
        return file.extension.equals("gguf", ignoreCase = true) && file.length() > 0L
    }

    override suspend fun generate(
        scope: LocalAiTaskScope,
        userPrompt: String,
        maxTokens: Int,
    ): Result<SlmInferenceOutput> = withContext(defaultDispatcher) {
        val sanitizedPrompt = LocalAiGuardrails.validateAndSanitizePrompt(scope, userPrompt)
            .getOrElse { return@withContext Result.failure(it) }

        val modelFile = localSlmManager.getInstalledModelFile()
            ?: return@withContext Result.failure(
                IllegalStateException("No hay ningún modelo SLM instalado en el dispositivo."),
            )

        if (!modelFile.extension.equals("gguf", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalStateException("El motor SLM local requiere un modelo en formato .gguf."),
            )
        }

        val boundedMaxTokens = maxTokens.coerceIn(32, LocalAiGuardrails.DEFAULT_MAX_OUTPUT_TOKENS)
        val systemPrompt = LocalAiGuardrails.systemPromptFor(scope)

        inferenceMutex.withLock {
            runCatching {
                withTimeout(INFERENCE_TIMEOUT_MS) {
                    val model = ensureModelLoaded(modelFile.absolutePath)
                    val result = Llama.complete(
                        model = model,
                        prompt = sanitizedPrompt,
                        systemPrompt = systemPrompt,
                        maxTokens = boundedMaxTokens,
                    )
                    SlmInferenceOutput(
                        rawText = result.text,
                        tokensGenerated = result.tokensGenerated,
                        tokensPerSecond = result.tokensPerSecond,
                        generateTimeMs = result.generateTimeMs,
                        modelFileName = modelFile.name,
                    )
                }
            }
        }
    }

    private suspend fun ensureModelLoaded(modelPath: String): LlamaModel {
        val current = loadedModel
        if (current != null && current.isLoaded && loadedModelPath == modelPath) {
            return current
        }

        releaseModelInternal()

        val config = LlamaConfig(
            contextSize = MOBILE_CONTEXT_SIZE,
            threads = MOBILE_THREADS,
            gpuLayers = 0,
            temperature = DETERMINISTIC_TEMPERATURE,
            topP = 0.9f,
            topK = 40,
            seed = 42,
        )
        return Llama.loadModel(modelPath, config).also {
            loadedModel = it
            loadedModelPath = modelPath
        }
    }

    override fun releaseModel() {
        releaseModelInternal()
    }

    override fun close() {
        releaseModelInternal()
    }

    private fun releaseModelInternal() {
        loadedModel?.let { model ->
            runCatching { Llama.releaseModel(model) }
        }
        loadedModel = null
        loadedModelPath = null
    }

    private companion object {
        const val MOBILE_CONTEXT_SIZE = 1024
        const val MOBILE_THREADS = 4
        const val DETERMINISTIC_TEMPERATURE = 0.2f
        const val INFERENCE_TIMEOUT_MS = 45_000L
    }
}
