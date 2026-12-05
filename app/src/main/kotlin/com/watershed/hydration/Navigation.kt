package com.watershed.hydration

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.watershed.hydration.ui.main.MainScreen
import com.watershed.hydration.ui.main.WatershedViewModel

@Composable
fun MainNavigation(viewModel: WatershedViewModel) {
    val backStack = rememberNavBackStack(Main)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<Main> {
                MainScreen(viewModel = viewModel)
            }
        },
    )
}
