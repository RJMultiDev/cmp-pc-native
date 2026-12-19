@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package androidx.compose.ui.window

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainCoroutineDispatcher
import kotlinx.coroutines.Runnable
import platform.posix.pthread_self
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext

/** Supplies Dispatchers.Main on linuxX64, which has no provider in kotlinx.coroutines. */
internal fun installLinuxMainDispatcher(context: CoroutineContext): AutoCloseable {
    val previous = Dispatchers.Main
    val loop = context[ContinuationInterceptor] as CoroutineDispatcher
    val threadId = pthread_self()
    val main = LinuxMainDispatcher(loop, threadId, runImmediately = false)

    // Kotlin/Native exposes this internal hook to kotlinx-coroutines-test. Use the
    // pinned coroutines implementation without adding a testing scheduler at runtime.
    Dispatchers.injectMain(main)
    return AutoCloseable { Dispatchers.injectMain(previous) }
}

private class LinuxMainDispatcher(
    private val loop: CoroutineDispatcher,
    private val threadId: ULong,
    private val runImmediately: Boolean,
) : MainCoroutineDispatcher() {
    override val immediate: MainCoroutineDispatcher by lazy {
        if (runImmediately) this else LinuxMainDispatcher(loop, threadId, runImmediately = true)
    }

    override fun isDispatchNeeded(context: CoroutineContext): Boolean =
        !runImmediately || pthread_self() != threadId

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        loop.dispatch(context, block)
    }
}
