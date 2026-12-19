@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class,
    androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package androidx.compose.ui.window

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.FrameRecomposer
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.scene.ComposeScene
import androidx.compose.ui.unit.IntSize
import kotlinx.cinterop.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.*
import kotlin.native.SymbolName
import kotlin.time.TimeSource

@SymbolName("cmp_open")
private external fun openWindow(title: CPointer<ByteVar>, width: Int, height: Int): COpaquePointer?
@SymbolName("cmp_close")
private external fun closeWindow(window: COpaquePointer)
@SymbolName("cmp_size")
private external fun windowSize(window: COpaquePointer, size: CPointer<IntVar>)
@SymbolName("cmp_poll")
private external fun poll(data: CPointer<IntVar>, scroll: CPointer<FloatVar>, text: CPointer<ByteVar>): Int
@SymbolName("cmp_present")
private external fun present(window: COpaquePointer, pixels: COpaquePointer, width: Int, height: Int): Int
@SymbolName("cmp_error")
private external fun sdlError(): CPointer<ByteVar>

internal actual fun runDesktopWindow(
    title: String,
    width: Int,
    height: Int,
    onClose: () -> Unit,
    installExit: (() -> Unit) -> Unit,
    content: @Composable () -> Unit,
) = runBlocking {
    memScoped {
        val window = checkNotNull(openWindow(title.cstr.ptr, width, height)) { sdlError().toKString() }
        var running = true
        installExit { running = false }
        val dispatcher = installLinuxMainDispatcher(coroutineContext)
        val clock = TimeSource.Monotonic.markNow()
        var dirty = true
        val invalidate = { dirty = true }
        try {
            val recomposer = FrameRecomposer(coroutineContext, invalidate)
            try {
                val scene = CanvasLayersComposeScene(
                    frameRecomposer = recomposer, invalidateLayout = invalidate, invalidateDraw = invalidate,
                )
                var raster: Raster? = null
                try {
                    val size = allocArray<IntVar>(2)
                    val events = Events(this, scene)
                    scene.setContent(content = content)
                    while (running) {
                        for (i in 0 until 128) {
                            val event = events.next()
                            if (event == 0) break
                            if (event == 1) onClose()
                            if (!running) break
                            dirty = true
                        }
                        if (running && (dirty || recomposer.hasPendingWork() ||
                                scene.hasPendingDraw || scene.hasPendingMeasureOrLayout)) {
                            dirty = false
                            windowSize(window, size)
                            val bounds = IntSize(size[0], size[1])
                            if (bounds.width > 0 && bounds.height > 0) {
                                if (raster?.size != bounds) {
                                    raster?.close()
                                    raster = null
                                    raster = Raster(bounds)
                                    scene.size = bounds
                                }
                                recomposer.performFrame(clock.elapsedNow().inWholeNanoseconds)
                                scene.measureAndLayout()
                                if (!raster.draw(scene, window)) dirty = true
                            }
                        }
                        delay(8)
                    }
                } finally {
                    scene.close()
                    raster?.close()
                }
            } finally {
                recomposer.close()
            }
        } finally {
            dispatcher.close()
            closeWindow(window)
        }
    }
}

private class Raster(val size: IntSize) : AutoCloseable {
    private val pixels = nativeHeap.allocArray<UByteVar>(size.width.toLong() * size.height * 4)
    private val surface = try {
        Surface.makeRasterDirect(
            ImageInfo(size.width, size.height, ColorType.BGRA_8888, ColorAlphaType.PREMUL),
            pixels.rawValue, size.width * 4,
        )
    } catch (error: Throwable) {
        nativeHeap.free(pixels)
        throw error
    }

    fun draw(scene: ComposeScene, window: COpaquePointer): Boolean {
        surface.canvas.clear(-1)
        scene.draw(surface.canvas.asComposeCanvas())
        val result = present(window, pixels, size.width, size.height)
        check(result >= 0) { sdlError().toKString() }
        return result == 0
    }

    override fun close() {
        surface.close()
        nativeHeap.free(pixels)
    }
}

private class Events(scope: MemScope, private val scene: ComposeScene) {
    private val data = scope.allocArray<IntVar>(5)
    private val scroll = scope.allocArray<FloatVar>(2)
    private val text = scope.allocArray<ByteVar>(32)
    private val pressed = mutableSetOf<PointerButton>()
    private var position = Offset.Zero

    fun next(): Int {
        val event = poll(data, scroll, text)
        when (event) {
            in 3..6 -> {
                position = Offset(data[0].toFloat(), data[1].toFloat())
                val button = if (event == 4 || event == 5) when (data[2]) {
                    1 -> PointerButton.Primary
                    2 -> PointerButton.Tertiary
                    3 -> PointerButton.Secondary
                    else -> return event
                } else null
                val type = when (event) {
                    4 -> { pressed.add(checkNotNull(button)); PointerEventType.Press }
                    5 -> { pressed.remove(button); PointerEventType.Release }
                    6 -> PointerEventType.Scroll
                    else -> PointerEventType.Move
                }
                scene.sendPointerEvent(
                    type, position, if (event == 6) Offset(scroll[0], scroll[1]) else Offset.Zero,
                    button = button, buttons = PointerButtons(
                        isPrimaryPressed = PointerButton.Primary in pressed,
                        isSecondaryPressed = PointerButton.Secondary in pressed,
                        isTertiaryPressed = PointerButton.Tertiary in pressed,
                    ),
                )
            }
            7, 8 -> scene.sendKeyEvent(KeyEvent(
                Key(data[0].toLong()), if (event == 7) KeyEventType.KeyDown else KeyEventType.KeyUp,
                isCtrlPressed = data[1] != 0, isShiftPressed = data[2] != 0,
                isAltPressed = data[3] != 0, isMetaPressed = data[4] != 0,
            ))
            9 -> scene.sendPointerEvent(PointerEventType.Exit, position)
            10 -> {
                val value = text.toKString()
                var i = 0
                while (i < value.length) {
                    val c = value[i++]
                    val point = if (c.isHighSurrogate() && i < value.length && value[i].isLowSurrogate()) {
                        0x10000 + ((c.code - 0xd800) shl 10) + value[i++].code - 0xdc00
                    } else c.code
                    scene.sendKeyEvent(KeyEvent(Key.Unknown, KeyEventType.KeyDown, codePoint = point))
                }
            }
        }
        return event
    }
}
