package com.dumbbudget.core.ai

import android.content.Context
import com.dumbbudget.core.common.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

data class SlmCatalogModel(
    val id: String,
    val displayName: String,
    val description: String,
    val fileName: String,
    val approximateSizeMb: Int,
    val downloadUrl: String,
)

sealed interface SlmDownloadState {
    data object Idle : SlmDownloadState
    data class Downloading(
        val modelId: String,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : SlmDownloadState {
        val progress: Float?
            get() = if (totalBytes > 0L) {
                (bytesDownloaded.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class Completed(val modelInfo: LocalSlmModelInfo) : SlmDownloadState
    data class Failed(val message: String) : SlmDownloadState
}

/**
 * Curated open-source small local models downloadable strictly on explicit user opt-in.
 */
object LocalSlmCatalog {
    val models: List<SlmCatalogModel> = listOf(
        SlmCatalogModel(
            id = "smollm2-360m-q4",
            displayName = "SmolLM2 360M (Ultraligero)",
            description = "Compacto y rápido (~258 MB). Ideal para teléfonos con menor memoria RAM.",
            fileName = "SmolLM2-360M-Instruct-Q4_K_M.gguf",
            approximateSizeMb = 258,
            downloadUrl = "https://huggingface.co/unsloth/SmolLM2-360M-Instruct-GGUF/resolve/main/SmolLM2-360M-Instruct-Q4_K_M.gguf",
        ),
        SlmCatalogModel(
            id = "qwen2.5-0.5b-q4",
            displayName = "Qwen 2.5 0.5B (Recomendado ES)",
            description = "Excelente redacción en español (~469 MB) para explicar planes de pago.",
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            approximateSizeMb = 469,
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
        ),
    )
}

/**
 * Isolated HTTPS-only downloader for optional on-device SLM model weights.
 *
 * Security & Privacy Safeguards (SAFEGUARD.md):
 * - Uses JDK [HttpURLConnection] directly (ZERO OkHttp/Retrofit/Ktor/telemetry SDKs).
 * - Strictly HTTPS-only + strict host allowlist validated on the initial URL AND every redirect.
 * - Strict GET-only (`doOutput = false`), transmitting ZERO financial data, prompts, or IDs.
 * - Invoked ONLY on explicit user action from Settings.
 */
interface LocalSlmDownloader {
    fun downloadModel(model: SlmCatalogModel): Flow<SlmDownloadState>
}

@Singleton
class AndroidLocalSlmDownloader @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LocalSlmDownloader {

    private val modelsDir: File
        get() = File(context.noBackupFilesDir, SLM_SUBDIR)

    override fun downloadModel(model: SlmCatalogModel): Flow<SlmDownloadState> = flow {
        requireAllowedModelUrl(model.downloadUrl)
        require(AndroidLocalSlmManager.isSupportedExtension(model.fileName)) {
            "Extensión de modelo no permitida: ${model.fileName}"
        }

        val dir = modelsDir
        if (!dir.exists()) dir.mkdirs()

        val tempFile = File(dir, "${model.fileName}.part")
        if (tempFile.exists()) tempFile.delete()

        emit(SlmDownloadState.Downloading(model.id, bytesDownloaded = 0L, totalBytes = -1L))

        var connection: HttpURLConnection? = null
        try {
            connection = openValidatedHttpsConnection(model.downloadUrl)
            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            var lastEmittedBytes = 0L

            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE_BYTES)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastEmittedBytes >= PROGRESS_EMIT_STEP_BYTES) {
                            lastEmittedBytes = downloaded
                            emit(
                                SlmDownloadState.Downloading(
                                    modelId = model.id,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes,
                                ),
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                tempFile.delete()
                emit(SlmDownloadState.Failed("La descarga no recibió datos del modelo."))
                return@flow
            }

            // Remove previous installed model files and promote .part atomically
            dir.listFiles()?.forEach { existing ->
                if (existing != tempFile) existing.delete()
            }
            val finalFile = File(dir, model.fileName)
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            emit(
                SlmDownloadState.Completed(
                    LocalSlmModelInfo(
                        fileName = finalFile.name,
                        sizeBytes = finalFile.length(),
                    ),
                ),
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            emit(SlmDownloadState.Failed(e.message ?: "Error al descargar el modelo local."))
        } finally {
            connection?.disconnect()
        }
    }.flowOn(ioDispatcher)

    private fun openValidatedHttpsConnection(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val uri = requireAllowedModelUrl(currentUrl)
            val conn = (uri.toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                doOutput = false
                useCaches = false
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "dumbBudget-LocalModelDownloader/1.0")
            }

            val code = conn.responseCode
            if (code in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                require(!location.isNullOrBlank()) { "Redirección HTTPS inválida sin destino." }
                currentUrl = uri.resolve(location).toString()
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IllegalStateException("El servidor devolvió HTTP $code al descargar el modelo.")
            }
        }
        throw IllegalStateException("Demasiadas redirecciones al descargar el modelo.")
    }

    companion object {
        private const val SLM_SUBDIR = "models/slm"
        private const val BUFFER_SIZE_BYTES = 32 * 1024
        private const val PROGRESS_EMIT_STEP_BYTES = 256 * 1024L
        private const val CONNECT_TIMEOUT_MS = 20_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        private val ALLOWED_EXACT_HOSTS = setOf("huggingface.co")
        private val ALLOWED_HOST_SUFFIXES = listOf(".huggingface.co", ".hf.co")

        /**
         * Validates that a download URL strictly uses HTTPS and points exclusively
         * to an allowlisted Hugging Face model-hosting domain.
         */
        fun requireAllowedModelUrl(rawUrl: String): URI {
            val uri = URI(rawUrl.trim())
            require(uri.scheme.equals("https", ignoreCase = true)) {
                "Solo se permiten descargas HTTPS seguras para modelos locales."
            }
            val host = uri.host?.lowercase()
                ?: throw IllegalArgumentException("URL de modelo sin host válido.")
            val allowed = host in ALLOWED_EXACT_HOSTS ||
                ALLOWED_HOST_SUFFIXES.any { suffix -> host.endsWith(suffix) }
            require(allowed) {
                "Host no autorizado ($host). Solo se permiten descargas de modelos desde Hugging Face."
            }
            return uri
        }
    }
}
