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
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val SUPPORTED_CURRENCIES = listOf("MXN", "USD", "EUR")

@Composable
fun SettingsRoute(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fileName = resolveDisplayName(context, uri) ?: "local_slm.onnx"
        val stream = context.contentResolver.openInputStream(uri) ?: return@rememberLauncherForActivityResult
        viewModel.importLocalSlmModel(fileName = fileName, inputStream = stream)
    }

    SettingsScreen(
        uiState = uiState,
        onToggleAmoledPureBlack = viewModel::setAmoledPureBlack,
        onCurrencySelected = viewModel::setDefaultCurrencyCode,
        onReleaseClassifierRam = viewModel::releaseClassifierMemory,
        onImportLocalSlmClick = { modelPickerLauncher.launch(arrayOf("*/*")) },
        onDeleteLocalSlmClick = viewModel::deleteLocalSlmModel,
        modifier = modifier,
    )
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onToggleAmoledPureBlack: (Boolean) -> Unit,
    onCurrencySelected: (String) -> Unit,
    onReleaseClassifierRam: () -> Unit,
    onImportLocalSlmClick: () -> Unit,
    onDeleteLocalSlmClick: () -> Unit,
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

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return cursor.getString(idx)
        }
    }
    return uri.lastPathSegment
}
