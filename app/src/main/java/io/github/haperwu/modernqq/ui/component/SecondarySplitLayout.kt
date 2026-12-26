package io.github.haperwu.modernqq.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.haperwu.modernqq.ui.navigation3.LocalNavigator
import io.github.haperwu.modernqq.ui.navigation3.Navigator
import io.github.haperwu.modernqq.ui.navigation3.rememberRightPaneNavigator
import io.github.haperwu.modernqq.ui.util.backSwipeGesture

/** 左栏占宽（与消息页双栏保持一致）。 */
private const val LEFT_PANE_WEIGHT = 0.38f

/**
 * 宽屏（折叠屏展开 / 平板）「一级-二级」分栏容器，用于底栏的联系人页与我的页。
 *
 * - 左栏：一级界面（联系人列表 / 我的页），始终常驻；
 * - 右栏：左栏点开任一条目后的二级界面，未点开时显示空占位；
 * - 悬浮底栏：由上层以 [leftBottomBar] 传入，贴在左栏底部，右栏因此保持整页干净。
 *
 * 左栏内部的所有跳转都被重定向到右栏导航器（覆盖 [LocalNavigator] 并作为参数下发），
 * 因此各一级页面无需感知双栏，单栏与双栏共用同一份页面实现。
 */
@Composable
fun SecondarySplitLayout(
    leftBottomBar: (@Composable () -> Unit)? = null,
    /** 右栏已回到空态后，再次横滑返回的落点（与系统返回一致：回到消息页）。 */
    onBackAtEmptyPane: () -> Unit = {},
    leftPane: @Composable (Navigator) -> Unit,
    rightPane: @Composable (Navigator) -> Unit,
) {
    val rightNavigator = rememberRightPaneNavigator()
    val canBack = rightNavigator.backStackSize() > 1
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // 系统返回：右栏有二级页时先退回空态，避免直接把整个主界面退出。
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = canBack,
        onBackCompleted = { rightNavigator.pop() },
    )

    Row(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(LEFT_PANE_WEIGHT)
                .fillMaxHeight(),
        ) {
            CompositionLocalProvider(LocalNavigator provides rightNavigator) {
                leftPane(rightNavigator)
            }
            // 底栏悬浮在左栏底部：盖在一级界面上方，不参与右栏布局。
            if (leftBottomBar != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(),
                ) {
                    leftBottomBar()
                }
            }
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
        Box(
            modifier = Modifier
                .weight(1f - LEFT_PANE_WEIGHT)
                .fillMaxHeight()
                // 右栏垫一层不透明底色：二级页若某处根背景为透明，也不会把左栏内容透过来。
                .background(MaterialTheme.colorScheme.surface)
                // 右栏内「从左往右滑」逐级返回，与系统返回完全一致：
                // 有二级页时先退回空白右栏，已在空态时再退回消息页。
                .backSwipeGesture(
                    enabled = true,
                    fromRightToLeft = rtl,
                    onBack = {
                        if (rightNavigator.backStackSize() > 1) {
                            rightNavigator.pop()
                        } else {
                            onBackAtEmptyPane()
                        }
                    },
                    edgeExclusion = 20.dp,
                    minDistance = 64.dp,
                ),
        ) {
            CompositionLocalProvider(LocalNavigator provides rightNavigator) {
                rightPane(rightNavigator)
            }
        }
    }
}

/** 右栏空占位：未点开左栏任何条目时右栏保持干净留白。 */
@Composable
fun SecondaryPaneEmptyPane(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "从左侧选择一项查看内容",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
