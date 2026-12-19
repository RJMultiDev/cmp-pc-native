@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

import kotlinx.cinterop.*
import rj.compose.*

fun main() = memScoped {
    val handle = createScene()
    try {
        val pixels = allocArray<IntVar>(320 * 160)
        repeat(320 * 160) { pixels[it] = 42 }
        for (selected in listOf(1, 0, 2)) {
            frame(handle, pixels, 300, 160, 320, selected)
            repeat(3) { index ->
                val expected = if (index == selected) 0xffa45068.toInt() else 0xffffdded.toInt()
                check(pixels[80 * 320 + 50 + 100 * index] == expected)
            }
            repeat(160) { check(pixels[it * 320 + 300] == 42) }
        }
        println("Native Compose frame updates and row stride passed")
    } finally {
        destroyScene(handle)
    }
}
