@file:Suppress("DEPRECATION")

package androidx.compose.ui.platform

import androidx.compose.ui.text.AnnotatedString
import kotlinx.cinterop.*
import kotlin.native.SymbolName

actual typealias NativeClipboard = LinuxClipboard

actual class ClipEntry internal constructor(private val text: String) {
    actual val clipMetadata: ClipMetadata = ClipMetadata()

    fun getPlainText(): String = text

    companion object {
        fun withPlainText(text: String): ClipEntry = ClipEntry(text)
    }
}

@SymbolName("SDL_GetClipboardText")
private external fun getText(): CPointer<ByteVar>?
@SymbolName("SDL_SetClipboardText")
private external fun setText(value: CPointer<ByteVar>): Int
@SymbolName("SDL_free")
private external fun release(value: CPointer<ByteVar>)

class LinuxClipboard {
    fun readText(): String? {
        val text = getText() ?: return null
        return try { text.toKString().ifEmpty { null } } finally { release(text) }
    }

    fun writeText(text: String?) = memScoped {
        check(setText(text.orEmpty().cstr.ptr) == 0)
    }
}

internal actual fun createPlatformClipboard(): Clipboard {
    val clipboard = LinuxClipboard()
    return object : Clipboard {
        override val nativeClipboard: NativeClipboard = clipboard

        override suspend fun getClipEntry(): ClipEntry? = clipboard.readText()?.let(ClipEntry::withPlainText)

        override suspend fun setClipEntry(clipEntry: ClipEntry?) {
            clipboard.writeText(clipEntry?.getPlainText())
        }
    }
}

internal actual fun createPlatformClipboardManager(): ClipboardManager {
    val clipboard = LinuxClipboard()
    return object : ClipboardManager {
        override val nativeClipboard: NativeClipboard = clipboard

        override fun getText(): AnnotatedString? = clipboard.readText()?.let(::AnnotatedString)

        override fun setText(annotatedString: AnnotatedString) = clipboard.writeText(annotatedString.text)

        override fun getClip(): ClipEntry? = clipboard.readText()?.let(ClipEntry::withPlainText)

        override fun setClip(clipEntry: ClipEntry?) = clipboard.writeText(clipEntry?.getPlainText())
    }
}
