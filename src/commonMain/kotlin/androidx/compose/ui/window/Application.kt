package androidx.compose.ui.window

import androidx.compose.runtime.Composable

interface ApplicationScope {
    fun exitApplication()
}

private class DesktopApplication : ApplicationScope {
    private var launched = false
    private var exited = false
    var close: (() -> Unit)? = null

    override fun exitApplication() {
        if (exited) return
        exited = true
        close?.invoke()
    }

    fun launch(title: String, width: Int, height: Int, onClose: () -> Unit, content: @Composable () -> Unit) {
        check(!launched) { "Native application supports a single Window" }
        require(width > 0 && height > 0)
        launched = true
        if (exited) return
        try {
            runDesktopWindow(title, width, height, onClose, { close = it }, content)
        } finally {
            close = null
        }
    }
}

/** Single-window declaration. Only Window content runs in a Composition. */
fun application(content: ApplicationScope.() -> Unit) {
    DesktopApplication().content()
}

@Suppress("FunctionName")
fun ApplicationScope.Window(
    onCloseRequest: () -> Unit,
    title: String = "Untitled",
    width: Int = 1100,
    height: Int = 750,
    content: @Composable () -> Unit,
) {
    (this as DesktopApplication).launch(title, width, height, onCloseRequest, content)
}

internal expect fun runDesktopWindow(
    title: String,
    width: Int,
    height: Int,
    onClose: () -> Unit,
    installExit: (() -> Unit) -> Unit,
    content: @Composable () -> Unit,
)
