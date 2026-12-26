package io.github.haperwu.modernqq.ui.screen.chat

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.haperwu.modernqq.R
import io.github.haperwu.modernqq.data.model.ChatItem
import io.github.haperwu.modernqq.data.model.GroupAssistantData
import io.github.haperwu.modernqq.data.repository.LiveChats
import io.github.haperwu.modernqq.data.source.AppDataSources
import io.github.haperwu.modernqq.ui.LocalUiMode
import io.github.haperwu.modernqq.ui.UiMode
import io.github.haperwu.modernqq.ui.navigation3.LocalNavigator
import io.github.haperwu.modernqq.ui.navigation3.Route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 消息列表里「群助手」伪会话的固定 id（与 bridge 映射一致）。 */
internal const val GroupAssistantChatId = "tim_troop_assistant"

/**
 * 群助手二级页入口（消息列表群助手卡片点击进入）：
 * 数据来自 [AppDataSources.chatSource]?.loadGroupAssistant（阻塞 IO），按 [LocalUiMode] 分发两套实现。
 */
@Composable
fun GroupAssistantScreen(
    forwardSrcChatId: String? = null,
    forwardMsgIds: List<Long> = emptyList(),
    forwardPreview: String = "",
    /** 双栏右栏嵌入时的返回动作（回到空占位）；null 表示独立页面，返回即 pop。 */
    embeddedOnBack: (() -> Unit)? = null,
    /** 双栏右栏嵌入时由外层接管「点开群」：返回 true 表示已处理（右侧换成聊天）。 */
    onOpenGroupHandled: ((String) -> Boolean)? = null,
    /** 双栏右栏当前打开的会话 id：该会话未读恒为 0，回到列表也不残留。 */
    activeChatId: String? = null,
    /** 双栏左栏底部悬浮底栏的高度：列表底部预留，避免末组群被底栏遮挡。 */
    embeddedBottomReserve: Dp = 0.dp,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val forwardMode = forwardSrcChatId != null
    var sending by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<GroupAssistantData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    // 群助手数据是「进页快照」：点开群后本地记已读，避免未读数残留。
    var clearedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 宿主实时会话：某群在内核处被标已读后，这里能同步到 0。
    val liveChats by LiveChats.liveFlow.collectAsState()

    LaunchedEffect(refreshTick) {
        loading = true
        failed = false
        val source = AppDataSources.chatSource
        if (source == null) {
            // 独立 App / 宿主未就绪：无群助手数据 → 空态。
            data = null
            loading = false
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching { source.loadGroupAssistant() }.getOrNull()
        }
        data = loaded
        failed = loaded == null
        loading = false
    }

    // 未读数口径：正在看的群 / 已点开过的群恒为 0；宿主实时会话优先；否则用快照值。
    val groups = remember(data, liveChats, clearedIds, activeChatId) {
        data?.groups.orEmpty().map { group ->
            val liveUnread = liveChats?.firstOrNull { it.id == group.id }?.unreadCount
            val effective = when {
                group.id == activeChatId -> 0
                group.id in clearedIds -> 0
                liveUnread != null -> liveUnread
                else -> group.unreadCount
            }
            if (effective == group.unreadCount) group else group.copy(unreadCount = effective)
        }
    }
    val onBack: () -> Unit = {
        val embeddedBack = embeddedOnBack
        if (embeddedBack != null) embeddedBack() else navigator.pop()
    }
    val onOpenGroup: (ChatItem) -> Unit = if (forwardMode) {
        { group ->
            if (!sending) {
                val messageSource = AppDataSources.messageSource
                if (messageSource == null) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.forward_unavailable),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    sending = true
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                messageSource.forwardMessages(
                                    forwardSrcChatId!!,
                                    forwardMsgIds,
                                    listOf(group.id),
                                )
                            }.getOrDefault(false)
                        }
                        Toast.makeText(
                            context,
                            if (ok) {
                                context.getString(R.string.forward_success_format, 1)
                            } else {
                                context.getString(R.string.forward_failed)
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                        sending = false
                        if (ok) {
                            // 关掉转发页/群助手选择页，回到来源聊天页。
                            navigator.popUntil { it is Route.ChatDetail }
                        }
                    }
                }
            }
        }
    } else {
        { group ->
            // 点开即视为已读：群助手快照不会随内核清读自动更新，这里本地先清零。
            // 清零前先把未读快照交给聊天页——折叠群不在最近会话里，聊天页自己取不到未读数。
            io.github.haperwu.modernqq.data.repository.ChatUnreadSnapshot.put(group.id, group.unreadCount)
            clearedIds = clearedIds + group.id
            if (onOpenGroupHandled?.invoke(group.id) != true) navigator.push(Route.ChatDetail(group.id))
        }
    }
    val onRetry: () -> Unit = { refreshTick += 1 }

    when (LocalUiMode.current) {
        UiMode.Material -> GroupAssistantMaterial(
            groups = groups,
            loading = loading,
            failed = failed,
            onBack = onBack,
            onRetry = onRetry,
            onOpenGroup = onOpenGroup,
            title = if (forwardMode) androidx.compose.ui.res.stringResource(R.string.forward_group_assistant_title) else null,
            embedded = embeddedOnBack != null,
            bottomReserve = embeddedBottomReserve,
        )

        UiMode.Miuix -> GroupAssistantMiuix(
            groups = groups,
            loading = loading,
            failed = failed,
            onBack = onBack,
            onRetry = onRetry,
            onOpenGroup = onOpenGroup,
            title = if (forwardMode) androidx.compose.ui.res.stringResource(R.string.forward_group_assistant_title) else null,
            embedded = embeddedOnBack != null,
            bottomReserve = embeddedBottomReserve,
        )
    }
}
