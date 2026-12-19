@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package org.jetbrains.skiko

import kotlinx.cinterop.*
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.PixelGeometry

interface LinuxSurface {
    val width: Int
    val height: Int
    val scale: Float
    fun invalidate()
}

actual open class SkiaLayer {
    private var window: LinuxSurface? = null
    actual var renderApi: GraphicsApi
        get() = GraphicsApi.SOFTWARE_COMPAT
        set(value) { require(value == GraphicsApi.SOFTWARE_COMPAT) }
    actual val contentScale: Float get() = window?.scale ?: 1f
    actual val pixelGeometry: PixelGeometry get() = PixelGeometry.UNKNOWN
    actual var fullscreen: Boolean
        get() = false
        set(value) { require(!value) }
    actual val component: Any? get() = window
    actual var renderDelegate: SkikoRenderDelegate? = null

    actual fun attachTo(container: Any) {
        window = container as LinuxSurface
        needRender()
    }
    actual fun detach() { window = null }
    actual fun needRender(throttledToVsync: Boolean) { window?.invalidate() }
    @Deprecated("Use needRender() instead", ReplaceWith("needRender()"))
    actual fun needRedraw() = needRender()
    internal actual fun draw(canvas: Canvas) {
        val target = window ?: return
        renderDelegate?.onRender(canvas, target.width, target.height, currentNanoTime())
    }
}

actual val currentSystemTheme: SystemTheme get() = SystemTheme.UNKNOWN
