package com.dumbbudget.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsRoute(
    amoledPureBlackEnabled: Boolean,
    onToggleAmoledPureBlack: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState.copy(amoledPureBlackEnabled = amoledPureBlackEnabled),
        onToggleAmoledPureBlack = { enabled ->
            viewModel.setAmoledPureBlack(enabled)
            onToggleAmoledPureBlack(enabled)
        },
        modifier = modifier,
    )
}

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onToggleAmoledPureBlack: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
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
