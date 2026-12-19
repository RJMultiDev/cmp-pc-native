@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package androidx.compose.ui.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import platform.AppKit.*
import platform.Foundation.NSThread
import platform.darwin.NSObject

internal actual fun runDesktopWindow(
    title: String,
    width: Int,
    height: Int,
    onClose: () -> Unit,
    installExit: (() -> Unit) -> Unit,
    content: @Composable () -> Unit,
) {
    check(NSThread.isMainThread) { "AppKit requires the main thread" }
    val app = NSApplication.sharedApplication()
    app.setActivationPolicy(NSApplicationActivationPolicy.NSApplicationActivationPolicyRegular)
    installExit { app.terminate(null) }
    val delegate = object : NSObject(), NSWindowDelegateProtocol {
        override fun windowShouldClose(sender: NSWindow): Boolean {
            onClose()
            return false
        }
    }
    Window(title, DpSize(width.dp, height.dp)) {
        DisposableEffect(window) {
            val previous = window.delegate
            window.delegate = delegate
            onDispose { window.delegate = previous }
        }
        content()
    }
    app.activateIgnoringOtherApps(true)
    app.run()
}
