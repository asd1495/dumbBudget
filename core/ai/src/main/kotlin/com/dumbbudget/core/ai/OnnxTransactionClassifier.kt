package com.dumbbudget.core.ai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import com.dumbbudget.core.common.di.DefaultDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local ONNX Runtime expense classifier (Level 1 AI).
 *
 * Safeguards enforced:
 * - Zero network usage; loads model strictly from local app storage or bundled assets.
 * - Executes exclusively on [defaultDispatcher] (never Dispatchers.Main).
 * - Disposes input tensors and [OrtSession.Result] immediately via `use { ... }`.
 * - Supports explicit RAM reclamation via [releaseSession] and [close].
 */
@Singleton
class OnnxTransactionClassifier @Inject constructor(
    @ApplicationContext private val context: Context,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : TransactionClassifier {

    private val sessionMutex = Mutex()
    private var ortEnv: OrtEnvironment? = null
    private var ortSession: OrtSession? = null

    override suspend fun classify(note: String): CategorySuggestion? = withContext(defaultDispatcher) {
        val featureVector = ExpenseTextTokenizer.vectorize(note)
        if (!ExpenseTextTokenizer.hasKnownTokens(featureVector)) {
            return@withContext null
        }

        sessionMutex.withLock {
            val session = getOrCreateSession() ?: return@withLock null
            val env = ortEnv ?: return@withLock null

            val shape = longArrayOf(1L, featureVector.size.toLong())
            OnnxTensor.createTensor(env, FloatBuffer.wrap(featureVector), shape).use { inputTensor ->
                val inputName = session.inputNames.firstOrNull() ?: DEFAULT_INPUT_NAME
                session.run(mapOf(inputName to inputTensor)).use { result ->
                    extractTopSuggestion(result)
                }
            }
        }
    }

    private fun getOrCreateSession(): OrtSession? {
        ortSession?.let { return it }

        val modelBytes = loadLocalModelBytes() ?: return null
        val env = OrtEnvironment.getEnvironment().also { ortEnv = it }
        val options = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(2)
        }
        return options.use { sessionOptions ->
            env.createSession(modelBytes, sessionOptions).also { ortSession = it }
        }
    }

    private fun loadLocalModelBytes(): ByteArray? {
        val localFile = File(context.noBackupFilesDir, MODEL_FILE_NAME)
        if (localFile.exists() && localFile.isFile) {
            return localFile.readBytes()
        }
        return runCatching {
            context.assets.open(MODEL_ASSET_PATH).use { it.readBytes() }
        }.getOrNull()
    }

    private fun extractTopSuggestion(result: OrtSession.Result): CategorySuggestion? {
        if (result.size() == 0) return null
        val probabilities = when (val value = result[0].value) {
            is Array<*> -> value.firstOrNull() as? FloatArray
            is FloatArray -> value
            else -> null
        } ?: return null

        if (probabilities.isEmpty()) return null

        var bestIndex = 0
        var bestScore = probabilities[0]
        for (index in 1 until probabilities.size) {
            if (probabilities[index] > bestScore) {
                bestScore = probabilities[index]
                bestIndex = index
            }
        }
        return CategorySuggestion(
            categoryIndex = bestIndex,
            confidence = bestScore,
            categoryId = CategoryIndexMapping.categoryIdForIndex(bestIndex),
        )
    }

    override fun releaseSession() {
        ortSession?.close()
        ortSession = null
    }

    override fun close() {
        releaseSession()
        ortEnv?.close()
        ortEnv = null
    }

    companion object {
        const val MODEL_FILE_NAME = "expense_classifier.onnx"
        const val MODEL_ASSET_PATH = "models/expense_classifier.onnx"
        private const val DEFAULT_INPUT_NAME = "input"
    }
}
