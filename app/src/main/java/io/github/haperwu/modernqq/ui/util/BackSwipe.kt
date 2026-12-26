package io.github.haperwu.modernqq.ui.util

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * 页面级「从左往右滑动返回上一级」手势，对齐 QQ 原生的会话页/二级页横滑返回。
 *
 * 与边缘返回（系统手势、NavDisplay 的 swipeDismiss）的区别：
 * 1. **任意位置起手**都可用，不要求从屏幕边缘滑入；
 * 2. 只在横向位移明显占优时触发，不影响列表竖向滚动；
 * 3. 手势若已被内容（消息横滑、文本选择、图片拖动等）消费，则主动放弃，避免误退；
 * 4. 最左侧 [edgeExclusion] 宽度让给系统边缘返回 / swipeDismiss，避免同一手势退两层；
 * 5. 一旦判定为返回手势就消费事件，压住外层翻页容器（底栏 HorizontalPager），
 *    避免「右滑返回」同时被当成页面切换。
 *
 * 未判定为返回前只观察不消费，因此不影响子组件的拖拽与滚动。
 */
fun Modifier.backSwipeGesture(
    enabled: Boolean,
    onBack: () -> Unit,
    /** RTL 布局下改为从右往左滑动返回。 */
    fromRightToLeft: Boolean = false,
    /** 起手位置距离返回起点方向边缘多少距离内交给系统边缘返回处理。 */
    edgeExclusion: Dp = 24.dp,
    /** 触发返回的最小横向位移。 */
    minDistance: Dp = 72.dp,
    /** 触发返回的最小横向位移，占容器宽度的比例（与 [minDistance] 取较大者）。 */
    distanceRatio: Float = 0.18f,
    /** 判定为横向手势的方向占优倍数（横向位移需大于纵向位移的该倍数）。 */
    directionRatio: Float = 1.4f,
): Modifier {
    if (!enabled) return this
    return pointerInput(enabled, fromRightToLeft, edgeExclusion, minDistance, distanceRatio, directionRatio) {
        val sign = if (fromRightToLeft) -1f else 1f
        val edgePx = edgeExclusion.toPx()
        val minPx = minDistance.toPx()
        val slopPx = 12.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val startX = down.position.x
            val startY = down.position.y
            val width = size.width.toFloat()
            // 边缘起手：交给系统边缘返回 / NavDisplay 的 swipeDismiss。
            if (sign > 0f && startX <= edgePx) return@awaitEachGesture
            if (sign < 0f && startX >= width - edgePx) return@awaitEachGesture
            val thresholdPx = maxOf(minPx, width * distanceRatio)
            var decided = false
            while (true) {
                // 在 Main 阶段观察：此时子组件已完成消费，isConsumed 可信。
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                val dx = (change.position.x - startX) * sign
                val dy = change.position.y - startY
                if (!decided) {
                    if (abs(dx) < slopPx && abs(dy) < slopPx) continue
                    // 竖向为主或反向横滑：本次手势不归本手势处理。
                    if (dx <= 0f || abs(dx) <= abs(dy) * directionRatio) return@awaitEachGesture
                    decided = true
                }
                if (change.isConsumed) return@awaitEachGesture
                // 已判定为本手势：消费掉，避免外层翻页容器把同一次滑动当成切页。
                change.consume()
                if (!change.pressed) {
                    if (dx >= thresholdPx) onBack()
                    return@awaitEachGesture
                }
                // 明显超阈值后放手不再追加触发，交给一次 onBack 即可。
                if (dx > thresholdPx * 3f) return@awaitEachGesture
            }
        }
    }
}
