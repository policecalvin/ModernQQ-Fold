package io.github.haperwu.modernqq.data.repository

import java.util.concurrent.ConcurrentHashMap

/**
 * 进入聊天瞬间的未读快照。
 *
 * 两个现实约束让聊天页自己拿不到未读数：
 * 1) 点开会话后 QQ 内核立刻把该会话标已读，`chat.unreadCount` 往往在首帧前就变成 0；
 * 2) 被群助手折叠的群不在「最近会话」里，`LiveChats.chatById` 取不到，聊天页只能用临时
 *    `ChatItem`（unreadCount 恒为 0）。
 * 因此在列表/群助手的点击处记一份快照，聊天页优先用它。
 */
object ChatUnreadSnapshot {

    private val map = ConcurrentHashMap<String, Int>()

    /** 记录进入瞬间的未读数；<=0 视为没有未读，直接清掉旧值。 */
    fun put(chatId: String, unreadCount: Int) {
        if (chatId.isBlank()) return
        if (unreadCount > 0) map[chatId] = unreadCount else map.remove(chatId)
    }

    fun peek(chatId: String): Int? = map[chatId]

    fun clear(chatId: String) {
        map.remove(chatId)
    }
}
