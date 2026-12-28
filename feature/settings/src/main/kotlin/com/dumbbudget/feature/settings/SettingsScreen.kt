package com.dumbbudget.feature.settings

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dumbbudget.core.ai.SlmCatalogModel
import com.dumbbudget.core.ai.SlmDownloadState
import com.dumbbudget.core.common.ui.AppThemeMode
import com.dumbbudget.core.database.backup.EncryptedBackupCrypto
import java.time.LocalDate
import java.util.Locale

private val SUPPORTED_CURRENCIES = listOf("MXN", "USD", "EUR")

private enum class BackupDialogMode {
    EXPORT,
    IMPORT,
}

@Composable
fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var pendingBackupMode by remember { mutableStateOf<BackupDialogMode?>(null) }
    var pendingBackupUri by remember { mutableStateOf<Uri?>(null) }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fileName = resolveDisplayName(context, uri) ?: "local_slm.onnx"
        val stream = context.contentResolver.openInputStream(uri) ?: return@rememberLauncherForActivityResult
        viewModel.importLocalSlmModel(fileName = fileName, inputStream = stream)
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingBackupUri = uri
        pendingBackupMode = BackupDialogMode.EXPORT
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingBackupUri = uri
        pendingBackupMode = BackupDialogMode.IMPORT
    }

    SettingsScreen(
        uiState = uiState,
        onThemeModeSelected = viewModel::setThemeMode,
        onCurrencySelected = viewModel::setDefaultCurrencyCode,
        onReleaseClassifierRam = viewModel::releaseClassifierMemory,
        onRunSlmSelfTest = viewModel::runLocalSlmSelfTest,
        onDownloadCatalogModel = viewModel::downloadCatalogSlmModel,
        onCancelSlmDownload = viewModel::cancelSlmDownload,
        onImportLocalSlmClick = { modelPickerLauncher.launch(arrayOf("*/*")) },
        onDeleteLocalSlmClick = viewModel::deleteLocalSlmModel,
        onExportBackupClick = {
            exportBackupLauncher.launch("dumbbudget-backup-${LocalDate.now()}.dbkp")
        },
        onImportBackupClick = {
            importBackupLauncher.launch(arrayOf("*/*"))
        },
        modifier = modifier,
    )

    val mode = pendingBackupMode
    val uri = pendingBackupUri
    if (mode != null && uri != null) {
        BackupPassphraseDialog(
            mode = mode,
            onDismiss = {
                pendingBackupMode = null
                pendingBackupUri = null
            },
            onConfirm = { passphrase ->
                when (mode) {
                    BackupDialogMode.EXPORT -> {
                        val outStream = context.contentResolver.openOutputStream(uri)
                        if (outStream != null) {
                            viewModel.exportEncryptedBackup(passphrase, outStream)
                        } else {
                            passphrase.fill('\u0000')
                        }
                    }

                    BackupDialogMode.IMPORT -> {
                        val inStream = context.contentResolver.openInputStream(uri)
                        if (inStream != null) {
                            viewModel.importEncryptedBackup(passphrase, inStream)
                        } else {
                            passphrase.fill('\u0000')
                        }
                    }
                }
                pendingBackupMode = null
                pendingBackupUri = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onThemeModeSelected: (AppThemeMode) -> Unit,
    onCurrencySelected: (String) -> Unit,
    onReleaseClassifierRam: () -> Unit,
    onRunSlmSelfTest: () -> Unit,
    onDownloadCatalogModel: (SlmCatalogModel) -> Unit,
    onCancelSlmDownload: () -> Unit,
    onImportLocalSlmClick: () -> Unit,
    onDeleteLocalSlmClick: () -> Unit,
    onExportBackupClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeDownload = uiState.slmDownloadState as? SlmDownloadState.Downloading
    val cardShape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Apariencia (Bluecoin Clásico)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    text = "Cambia al instante entre Claro (Light), Oscuro, AMOLED puro (#000000) o el tema del sistema.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val modes = listOf(
                    AppThemeMode.LIGHT to "Claro",
                    AppThemeMode.DARK to "Oscuro",
                    AppThemeMode.AMOLED to "AMOLED",
                    AppThemeMode.SYSTEM to "Auto",
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = uiState.themeMode == mode,
                            onClick = { onThemeModeSelected(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = modes.size,
                            ),
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Moneda por defecto",
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SUPPORTED_CURRENCIES.forEach { code ->
                        FilterChip(
                            selected = uiState.defaultCurrencyCode == code,
                            onClick = { onCurrencySelected(code) },
                            shape = CircleShape,
                            label = { Text(code) },
                        )
                    }
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Respaldo cifrado (AES-256-GCM)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Text(
                    text = "Exporta o restaura tus datos en un archivo cifrado de punta a punta con una contraseña que nunca se guarda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onExportBackupClick,
                        enabled = !uiState.isBackupBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Exportar")
                    }
                    OutlinedButton(
                        onClick = onImportBackupClick,
                        enabled = !uiState.isBackupBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Importar")
                    }
                }
                uiState.backupStatusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Inteligencia Artificial 100% Local",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }

                Text(
                    text = "Nivel 1 (Clasificador ONNX): Integrado en el dispositivo (offline).",
                    style = MaterialTheme.typography.bodyMedium,
                )

                OutlinedButton(
                    onClick = onReleaseClassifierRam,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Liberar memoria RAM de IA local")
                }

                HorizontalDivider()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Guardrails activos del SLM",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                uiState.guardrailRules.forEach { rule ->
                    Text(
                        text = "• $rule",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                HorizontalDivider()

                val slmLabel = if (uiState.isLocalSlmInstalled) {
                    val fileLabel = uiState.installedSlmFileName ?: "Modelo local activo"
                    val formattedSize = formatBytes(uiState.installedSlmSizeBytes ?: 0L)
                    if (formattedSize.isNotEmpty()) "$fileLabel ($formattedSize)" else fileLabel
                } else {
                    "No instalado (opcional)"
                }

                Text(
                    text = "Nivel 2 (SLM local para simulador): $slmLabel",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Único acceso a red permitido en toda la app: descarga HTTPS bajo demanda desde Hugging Face sin enviar datos financieros ni telemetría.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (activeDownload != null) {
                    val progress = activeDownload.progress
                    val downloadedLabel = formatBytes(activeDownload.bytesDownloaded)
                    val totalLabel = if (activeDownload.totalBytes > 0L) {
                        " / ${formatBytes(activeDownload.totalBytes)}"
                    } else {
                        ""
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Descargando modelo local... $downloadedLabel$totalLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        OutlinedButton(
                            onClick = onCancelSlmDownload,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cancelar descarga")
                        }
                    }
                } else {
                    uiState.availableSlmModels.forEach { model ->
                        val isThisModelInstalled = uiState.installedSlmFileName == model.fileName
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = model.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = model.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FilledTonalButton(
                                    onClick = { onDownloadCatalogModel(model) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (isThisModelInstalled) {
                                            "Re-descargar (~${model.approximateSizeMb} MB)"
                                        } else {
                                            "Descargar directo (~${model.approximateSizeMb} MB)"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onImportLocalSlmClick,
                    enabled = activeDownload == null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Importar archivo local (.onnx / .gguf)")
                }

                if (uiState.isLocalSlmInstalled && activeDownload == null) {
                    Button(
                        onClick = onRunSlmSelfTest,
                        enabled = !uiState.isRunningSlmTest,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (uiState.isRunningSlmTest) {
                                "Ejecutando modelo en tu dispositivo..."
                            } else {
                                "Probar modelo local ahora"
                            },
                        )
                    }

                    uiState.slmTestOutput?.let { output ->
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Respuesta real del SLM local:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = output.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = output.guardrailNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                )
                                if (output.tokensPerSecond != null && output.generateTimeMs != null) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.1f tok/s · %d ms · %s",
                                            output.tokensPerSecond,
                                            output.generateTimeMs,
                                            output.modelFileName.orEmpty(),
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onDeleteLocalSlmClick,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Eliminar modelo SLM local")
                    }
                }

                uiState.aiStatusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Privacidad y seguridad",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "Núcleo 100% offline: sin telemetría ni sincronización en la nube.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Red restringida exclusivamente a descarga manual de SLM desde Hugging Face.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Cifrado local SQLCipher + Android Keystore: Activo",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun BackupPassphraseDialog(
    mode: BackupDialogMode,
    onDismiss: () -> Unit,
    onConfirm: (CharArray) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }

    val isExport = mode == BackupDialogMode.EXPORT
    val minLen = EncryptedBackupCrypto.MIN_PASSPHRASE_LENGTH
    val validLength = passphrase.length >= minLen
    val matches = !isExport || passphrase == confirmPassphrase
    val canConfirm = validLength && matches

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isExport) "Cifrar respaldo (AES-256-GCM)" else "Descifrar respaldo",
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isExport) {
                        "Ingresa una contraseña de al menos $minLen caracteres. Si la olvidas no podrá recuperarse."
                    } else {
                        "Ingresa la contraseña usada al exportar el archivo de respaldo."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    isError = passphrase.isNotEmpty() && !validLength,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isExport) {
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text("Confirmar contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        isError = confirmPassphrase.isNotEmpty() && !matches,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(passphrase.toCharArray()) },
                enabled = canConfirm,
            ) {
                Text(if (isExport) "Cifrar y guardar" else "Restaurar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        "${bytes / 1024L} KB"
    }
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}
