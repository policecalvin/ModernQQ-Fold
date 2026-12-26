package io.github.haperwu.modernqq.ui.screen.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.haperwu.modernqq.R
import io.github.haperwu.modernqq.ui.LocalUiMode
import io.github.haperwu.modernqq.ui.UiMode
import io.github.haperwu.modernqq.ui.component.SearchStatus
import io.github.haperwu.modernqq.ui.navigation3.Navigator
import io.github.haperwu.modernqq.ui.navigation3.Route
import io.github.haperwu.modernqq.ui.util.rememberCreateGroupEntry

/**
 * 消息页入口：持有 [ChatViewModel]，按 [LocalUiMode] 分发到 Material / Miuix 两套列表形式。
 * 列表视觉参考 KernelSU Manager 的超级用户列表。
 */
@Composable
fun ChatPager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
    /**
     * 双栏（折叠屏 / 平板）场景下由外层接管「点开会话」：返回 true 表示已处理（通常 replace 当前聊天），
     * 返回 false 则仍按普通路径 push。窄屏保持默认 null，行为不变。
     */
    onOpenChatHandled: ((String) -> Boolean)? = null,
    /**
     * 双栏场景下由外层接管「群助手」卡片：返回 true 表示已处理（右侧切到群助手列表）。
     * 窄屏保持默认 null，仍跳二级页。
     */
    onOpenGroupAssistantHandled: (() -> Boolean)? = null,
    // 双栏左栏：忽略输入法 insets，避免弹收键盘时左栏列表长度忽长忽短。
    ignoreImeInsets: Boolean = false,
) {
    val viewModel = viewModel<ChatViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val latestUiState by rememberUpdatedState(uiState)
    val context = LocalContext.current
    // 会话卡片菜单动作失败（置顶/标未读/删除）统一 Toast 提示。
    val onChatActionFailure: () -> Unit = {
        Toast.makeText(context, R.string.chat_card_action_failed, Toast.LENGTH_SHORT).show()
    }

    // 切换到其他页时收起 Miuix 搜索浮层，避免滑回来还是展开状态。
    LaunchedEffect(isCurrentPage) {
        val status = latestUiState.searchStatus
        if (!isCurrentPage && !status.isCollapsed()) {
            viewModel.updateSearchStatus(
                status.copy(searchText = "", current = SearchStatus.Status.COLLAPSED)
            )
        }
    }

    val createGroupEntry = rememberCreateGroupEntry()
    val actions = ChatActions(
        onRefresh = viewModel::onRefresh,
        onSearchTextChange = viewModel::updateSearchText,
        onSearchStatusChange = viewModel::updateSearchStatus,
        onClearSearch = viewModel::clearSearch,
        // 频道（tim_16_*）和「我的关联QQ账号」（tim_131_9992）不是普通聊天，点进去要进宿主原页面。
        onOpenChat = { chatId ->
            // 记录进入瞬间的未读：内核会在点开后立刻标已读，聊天页再读就是 0。
            uiState.chats.firstOrNull { it.id == chatId }?.let { chat ->
                io.github.haperwu.modernqq.data.repository.ChatUnreadSnapshot.put(chat.id, chat.unreadCount)
            }
            val host = io.github.haperwu.modernqq.data.source.AppDataSources.hostPageSource
            val hostHandled = when {
                chatId.startsWith("tim_16_") -> host?.openNativeGuild(chatId.removePrefix("tim_16_")) == true
                chatId == "tim_131_9992" -> host?.openNativeAssociatedAccounts() == true
                else -> false
            }
            if (!hostHandled && onOpenChatHandled?.invoke(chatId) != true) {
                navigator.push(Route.ChatDetail(chatId))
            }
        },
        onOpenGroupAssistant = {
            if (onOpenGroupAssistantHandled?.invoke() != true) navigator.push(Route.GroupAssistant)
        },
        // 建群入口与「群聊」页汇总卡共用同一份逻辑（原生页优先，失败回退自选人页）。
        onCreateGroup = createGroupEntry,
        onAddFriend = { navigator.push(Route.AddFriend) },
        onScan = { navigator.push(Route.ScanQr) },
        onSetPinned = { chat, pinned -> viewModel.setPinned(chat, pinned, onChatActionFailure) },
        onSetUnread = { chat, unread -> viewModel.setUnread(chat, unread, onChatActionFailure) },
        onDeleteChat = { chat -> viewModel.deleteChat(chat, onChatActionFailure) },
        // 列表滑动状态：滑动中暂停应用 LiveChats 推送，停止后一次性补刷（不冻结动图/图片加载）。
        onListScrollStateChange = viewModel::setListScrollInProgress,
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> ChatPagerMiuix(
            uiState = uiState,
            actions = actions,
            bottomInnerPadding = bottomInnerPadding,
            ignoreImeInsets = ignoreImeInsets,
        )

        UiMode.Material -> ChatPagerMaterial(
            uiState = uiState,
            actions = actions,
            bottomInnerPadding = bottomInnerPadding,
            ignoreImeInsets = ignoreImeInsets,
        )
    }
}
