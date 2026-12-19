package androidx.compose.ui.platform

import kotlinx.cinterop.*
import kotlin.native.SymbolName

@SymbolName("SDL_OpenURL")
private external fun openUrl(url: CPointer<ByteVar>): Int

internal actual fun createPlatformUriHandler(): UriHandler = object : UriHandler {
    override fun openUri(uri: String) = memScoped {
        require(uri.isNotBlank() && '\u0000' !in uri)
        check(openUrl(uri.cstr.ptr) == 0) { "Could not open URI" }
    }
}
