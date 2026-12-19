package androidx.compose.ui.window

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

fun desktopSmoke() = application {
    Window(title = "Native Compose", onCloseRequest = ::exitApplication) {
        MaterialTheme {
            Text("Compose Desktop")
            LaunchedEffect(Unit) {
                withFrameNanos { }
                delay(250)
                println("Native desktop frame passed")
                exitApplication()
            }
        }
    }
}
