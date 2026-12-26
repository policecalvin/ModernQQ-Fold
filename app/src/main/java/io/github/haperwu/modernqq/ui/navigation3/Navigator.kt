package io.github.haperwu.modernqq.ui.navigation3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack

/**
 * Simple navigation helper that owns a miuix-nav back stack.
 * Supports push/replace/pop/popUntil over the shared [NavBackStack].
 */
@Suppress("unused")
open class Navigator(
    val backStack: NavBackStack,
) {

    private val resultBus = mutableMapOf<String, MutableSharedFlow<Any>>()

    /**
     * Push a key onto the back stack, idempotently: a double tap pushing the same route value
     * twice is a duplicate contentKey (rejected by the runtime), so skip keys already present.
     * Routes needing multiple live instances carry unique values instead.
     */
    open fun push(key: NavKey) {
        if (key !in backStack) {
            backStack.add(key)
        }
    }

    /**
     * Replace the top key, or push if the stack is empty.
     */
    fun replace(key: NavKey) {
        if (backStack.isNotEmpty()) {
            backStack[backStack.lastIndex] = key
        } else {
            backStack.add(key)
        }
    }

    /**
     * Replace the backstack with a new list of keys if the stack is not empty.
     */
    fun replaceAll(keys: List<NavKey>) {
        if (keys.isEmpty()) {
            return
        }
        if (backStack.isNotEmpty()) {
            backStack.clear()
            backStack.addAll(keys)
        }
    }


    /**
     * Pop the top key if present.
     */
    fun pop() {
        if (backStack.size > 1) {
            backStack.removeLastOrNull()
        }
    }

    /**
     * Pop until predicate matches the top key.
     */
    fun popUntil(predicate: (NavKey) -> Boolean) {
        while (backStack.size > 1 && !predicate(backStack.last())) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    /**
     * Navigate expecting a result. Caller should subscribe via observeResult(requestKey).
     */
    fun navigateForResult(route: Route, requestKey: String) {
        ensureChannel(requestKey)
        push(route)
    }

    /**
     * Set a result for the given request and then pop.
     */
    fun <T : Any> setResult(requestKey: String, value: T) {
        ensureChannel(requestKey).tryEmit(value)
        pop()
    }

    /**
     * Observe results for a given request key as a SharedFlow.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> observeResult(requestKey: String): SharedFlow<T> {
        return ensureChannel(requestKey) as SharedFlow<T>
    }

    /**
     * Clear the last emitted result for the request key.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun clearResult(requestKey: String) {
        ensureChannel(requestKey).resetReplayCache()
    }

    /**
     * Get current NavKey on the back stack.
     */
    fun current() = backStack.lastOrNull()

    /**
     * Get current size of back stack.
     */
    fun backStackSize() = backStack.size

    private fun ensureChannel(key: String): MutableSharedFlow<Any> {
        return resultBus.getOrPut(key) { MutableSharedFlow(replay = 1, extraBufferCapacity = 0) }
    }

}

@Composable
fun rememberNavigator(startRoute: Route): Navigator {
    val backStack = rememberNavBackStack<Route>(startRoute)
    return androidx.compose.runtime.remember(backStack) { Navigator(backStack) }
}

/**
 * 双栏右栏专用导航器：右栏同时只保留一个二级页，push 语义是「替换栈顶」而不是堆栈增长。
 * 左栏连续点开不同条目时右栏直接换成新页面，返回一次即回到空态（对齐 QQ 平板的分栏交互）。
 */
class RightPaneNavigator(backStack: NavBackStack) : Navigator(backStack) {
    override fun push(key: NavKey) {
        if (backStack.size > 1) {
            if (backStack.last() == key) return
            backStack[backStack.lastIndex] = key
        } else if (key !in backStack) {
            backStack.add(key)
        }
    }
}

/** 双栏右栏导航器：栈底固定是 [Route.SecondaryHome] 空态。 */
@Composable
fun rememberRightPaneNavigator(): Navigator {
    val backStack = rememberNavBackStack<Route>(Route.SecondaryHome)
    return androidx.compose.runtime.remember(backStack) { RightPaneNavigator(backStack) }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> {
    error("LocalNavigator not provided")
}
