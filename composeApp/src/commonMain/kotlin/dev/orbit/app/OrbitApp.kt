package dev.orbit.app

import androidx.compose.runtime.Composable
import dev.orbit.app.ui.screens.OrbitRootScreen
import dev.orbit.app.ui.theme.OrbitTheme

/**
 * Shared Compose Multiplatform entry point rendered across Android and WebAssembly (`wasmJs`).
 */
@Composable
fun OrbitApp() {
    OrbitTheme {
        OrbitRootScreen()
    }
}
