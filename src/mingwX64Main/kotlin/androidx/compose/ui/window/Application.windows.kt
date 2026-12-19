package androidx.compose.ui.window

import androidx.compose.runtime.Composable
import rj.compose.windows.closeWin32ComposeApplication
import rj.compose.windowsApplication

internal actual fun runDesktopWindow(
    title: String,
    width: Int,
    height: Int,
    onClose: () -> Unit,
    installExit: (() -> Unit) -> Unit,
    content: @Composable () -> Unit,
) {
    installExit(::closeWin32ComposeApplication)
    windowsApplication(title, width, height, onCloseRequest = {
        onClose()
        false
    }, content = content)
}
