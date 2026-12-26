package io.github.haperwu.modernqq.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo

@Composable
fun shouldShowSplitPane(): Boolean {
    val windowInfo = LocalWindowInfo.current
    val deviceDensity = LocalResources.current.displayMetrics.density
    val widthDp = windowInfo.containerSize.width / deviceDensity
    val heightDp = windowInfo.containerSize.height / deviceDensity
    return widthDp >= 840f || (widthDp >= 600f && heightDp / widthDp < 1.2f)
}

/**
 * 是否用「左列表 + 右聊天」双栏。
 *
 * 与 [shouldShowSplitPane]（导航栏改侧栏）的区别：折叠屏内屏展开后常见 660~760dp 宽、
 * 宽高比 1.2~1.5，按方形阈值会漏判；这里单独放宽到 700dp 起，或 600dp 起且宽高比 < 1.5。
 */
@Composable
fun shouldShowDualPane(): Boolean {
    val windowInfo = LocalWindowInfo.current
    val deviceDensity = LocalResources.current.displayMetrics.density
    val widthDp = windowInfo.containerSize.width / deviceDensity
    val heightDp = windowInfo.containerSize.height / deviceDensity
    return widthDp >= 700f || (widthDp >= 600f && heightDp / widthDp < 1.5f)
}
