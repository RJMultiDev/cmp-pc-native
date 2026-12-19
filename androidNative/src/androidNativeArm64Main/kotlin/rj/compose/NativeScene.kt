@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package rj.compose

import androidx.compose.runtime.*
import kotlinx.cinterop.*
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.native.CName

private class Layer {
    val children = mutableListOf<Layer>()
    var render: (CPointer<IntVar>, Int, Int, Int) -> Unit = { _, _, _, _ -> }
}

private class LayerApplier(root: Layer) : AbstractApplier<Layer>(root) {
    override fun insertTopDown(index: Int, instance: Layer) = current.children.add(index, instance)
    override fun insertBottomUp(index: Int, instance: Layer) = Unit
    override fun remove(index: Int, count: Int) = current.children.remove(index, count)
    override fun move(from: Int, to: Int, count: Int) = current.children.move(from, to, count)
    override fun onClear() = root.children.clear()
}

/** Draw into a locked RGBA_8888 buffer. The stride is measured in pixels. */
@Composable
internal fun NativeCanvas(draw: (CPointer<IntVar>, Int, Int, Int) -> Unit) {
    ComposeNode<Layer, LayerApplier>(factory = ::Layer, update = { set(draw) { render = it } })
}

internal class NativeScene : AutoCloseable {
    private val root = Layer()
    private val recomposer = Recomposer(EmptyCoroutineContext)
    private val composition = Composition(LayerApplier(root), recomposer)

    fun render(pixels: CPointer<IntVar>, width: Int, height: Int, stride: Int, content: @Composable () -> Unit) {
        require(width > 0 && height > 0 && stride >= width)
        composition.setContent(content)
        root.children.forEach { it.render(pixels, width, height, stride) }
    }

    override fun close() {
        composition.dispose()
        recomposer.cancel()
    }
}

@CName("cmp_create")
fun createScene(): COpaquePointer = StableRef.create(NativeScene()).asCPointer()

@CName("cmp_destroy")
fun destroyScene(handle: COpaquePointer) {
    val ref = handle.asStableRef<NativeScene>()
    ref.get().close()
    ref.dispose()
}

@CName("cmp_frame")
fun frame(handle: COpaquePointer, pixels: CPointer<IntVar>, width: Int, height: Int, stride: Int, selected: Int) {
    handle.asStableRef<NativeScene>().get().render(pixels, width, height, stride) {
        NativeCanvas { buffer, w, h, pitch ->
            val radius = minOf(w, h) / 10
            for (y in 0 until h) {
                val dy = y - h / 2
                for (x in 0 until w) {
                    val column = (x * 3 / w).coerceIn(0, 2)
                    val dx = x - (2 * column + 1) * w / 6
                    val r = if (column == selected) radius else radius * 2 / 3
                    buffer[y * pitch + x] = when {
                        dx * dx + dy * dy > r * r -> 0xfffaf6ff.toInt()
                        column == selected -> 0xffa45068.toInt()
                        else -> 0xffffdded.toInt()
                    }
                }
            }
        }
    }
}
