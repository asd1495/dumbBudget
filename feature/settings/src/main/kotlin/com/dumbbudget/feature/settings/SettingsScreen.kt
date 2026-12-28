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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import com.dumbbudget.core.database.backup.EncryptedBackupCrypto
import java.time.LocalDate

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
        onToggleAmoledPureBlack = viewModel::setAmoledPureBlack,
        onCurrencySelected = viewModel::setDefaultCurrencyCode,
        onReleaseClassifierRam = viewModel::releaseClassifierMemory,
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

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onToggleAmoledPureBlack: (Boolean) -> Unit,
    onCurrencySelected: (String) -> Unit,
    onReleaseClassifierRam: () -> Unit,
    onImportLocalSlmClick: () -> Unit,
    onDeleteLocalSlmClick: () -> Unit,
    onExportBackupClick: () -> Unit,
    onImportBackupClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tema oscuro AMOLED puro",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Fondo negro absoluto (#000000) para pantallas OLED.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = uiState.amoledPureBlackEnabled,
                    onCheckedChange = onToggleAmoledPureBlack,
                )
            }
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Moneda por defecto",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SUPPORTED_CURRENCIES.forEach { code ->
                        FilterChip(
                            selected = uiState.defaultCurrencyCode == code,
                            onClick = { onCurrencySelected(code) },
                            label = { Text(code) },
                        )
                    }
                }
            }
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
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

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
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
                    Text("Liberar memoria RAM de ONNX")
                }

                HorizontalDivider()

                val slmLabel = if (uiState.isLocalSlmInstalled) {
                    val fileLabel = uiState.installedSlmFileName ?: "Modelo local activo"
                    val sizeKb = (uiState.installedSlmSizeBytes ?: 0L) / 1024L
                    if (sizeKb > 0L) "$fileLabel ($sizeKb KB)" else fileLabel
                } else {
                    "No instalado (opcional)"
                }

                Text(
                    text = "Nivel 2 (SLM local para simulador): $slmLabel",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = "Importa un modelo .onnx o .gguf desde tu almacenamiento local sin permisos de red.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FilledTonalButton(
                    onClick = onImportLocalSlmClick,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (uiState.isLocalSlmInstalled) {
                            "Reemplazar modelo local (.onnx / .gguf)"
                        } else {
                            "Importar modelo local (.onnx / .gguf)"
                        },
                    )
                }

                if (uiState.isLocalSlmInstalled) {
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

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Privacidad y seguridad",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "Modo 100% sin internet: Activo",
                    style = MaterialTheme.typography.bodyMedium,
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

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}
