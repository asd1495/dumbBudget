package com.dumbbudget.core.ai

import android.content.Context
import com.dumbbudget.core.common.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

data class LocalSlmModelInfo(
    val fileName: String,
    val sizeBytes: Long,
)

/**
 * Manages optional on-device Level-2 SLM model binaries stored strictly inside
 * [Context.getNoBackupFilesDir] (offline-first, zero cloud backups, zero network required).
 */
interface LocalSlmManager {
    fun getInstalledModelInfo(): LocalSlmModelInfo?
    fun getInstalledModelFile(): File?
    suspend fun importLocalModel(fileName: String, inputStream: InputStream): Result<LocalSlmModelInfo>
    suspend fun deleteInstalledModel(): Boolean
}

@Singleton
class AndroidLocalSlmManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LocalSlmManager {

    private val modelsDir: File
        get() = File(context.noBackupFilesDir, SLM_SUBDIR)

    override fun getInstalledModelInfo(): LocalSlmModelInfo? {
        val modelFile = getInstalledModelFile() ?: return null
        return LocalSlmModelInfo(
            fileName = modelFile.name,
            sizeBytes = modelFile.length(),
        )
    }

    override fun getInstalledModelFile(): File? {
        val dir = modelsDir
        if (!dir.exists() || !dir.isDirectory) return null
        return dir.listFiles()
            ?.firstOrNull { it.isFile && isSupportedExtension(it.name) && it.length() > 0L }
    }

    override suspend fun importLocalModel(
        fileName: String,
        inputStream: InputStream,
    ): Result<LocalSlmModelInfo> = withContext(ioDispatcher) {
        runCatching {
            val safeName = File(fileName).name
            require(isSupportedExtension(safeName)) {
                "Formato no soportado. Usa un archivo .onnx o .gguf local."
            }

            val dir = modelsDir
            if (!dir.exists()) {
                dir.mkdirs()
            }
            dir.listFiles()?.forEach { it.delete() }

            val targetFile = File(dir, safeName)
            inputStream.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            val size = targetFile.length()
            if (size <= 0L) {
                targetFile.delete()
                throw IllegalArgumentException("El archivo del modelo está vacío.")
            }
            LocalSlmModelInfo(fileName = safeName, sizeBytes = size)
        }
    }

    override suspend fun deleteInstalledModel(): Boolean = withContext(ioDispatcher) {
        val dir = modelsDir
        if (!dir.exists()) return@withContext false
        var deletedAny = false
        dir.listFiles()?.forEach { file ->
            if (file.delete()) deletedAny = true
        }
        deletedAny
    }

    companion object {
        private const val SLM_SUBDIR = "models/slm"
        private val SUPPORTED_EXTENSIONS = setOf("onnx", "gguf")

        fun isSupportedExtension(fileName: String): Boolean {
            val ext = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
            return ext in SUPPORTED_EXTENSIONS
        }
    }
}
