package com.dumbbudget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.dumbbudget.ui.DumbBudgetApp
import com.dumbbudget.ui.theme.DumbBudgetTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            var amoledPureBlackEnabled by rememberSaveable { mutableStateOf(false) }
            val windowSizeClass = calculateWindowSizeClass(this)

            DumbBudgetTheme(amoledPureBlack = amoledPureBlackEnabled) {
                DumbBudgetApp(
                    windowSizeClass = windowSizeClass,
                    amoledPureBlackEnabled = amoledPureBlackEnabled,
                    onToggleAmoledPureBlack = { amoledPureBlackEnabled = it },
                )
            }
        }
    }
}
