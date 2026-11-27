package dev.orbit.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import dev.orbit.app.platform.dismissWebSplashOverlay
import kotlinx.browser.document

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val root = document.body ?: return
    dismissWebSplashOverlay()
    ComposeViewport(root) {
        OrbitApp()
    }
}
