package io.github.haperwu.modernqq.ui.screen.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.haperwu.modernqq.R
import io.github.haperwu.modernqq.data.model.ChatItem
import io.github.haperwu.modernqq.ui.component.material.ExpressiveScaffold
import io.github.haperwu.modernqq.ui.component.material.SegmentedItem
import io.github.haperwu.modernqq.ui.component.material.TopBarBackButton
import io.github.haperwu.modernqq.ui.component.material.expressiveTopAppBarColors

/**
 * 群助手页（M3E）：标题「群助手」+ 返回；群列表复用消息列表的会话行样式
 * （[ChatListRowMaterial]：群头像/群名/未读/摘要/时间），点群进入对应群聊。
 */
@Composable
internal fun GroupAssistantMaterial(
    groups: List<ChatItem>,
    loading: Boolean,
    failed: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenGroup: (ChatItem) -> Unit,
    title: String? = null,
    embedded: Boolean = false,
    // 双栏左栏底部悬浮底栏占用的高度：列表底部预留出来，避免最后一组群被底栏盖住。
    bottomReserve: Dp = 0.dp,
) {
    // 嵌入双栏左栏时不吃屏幕右端（end）inset，避免被 140px displayCutout 保护区挤压留白
    val insetSides = if (embedded) {
        WindowInsetsSides.Top + WindowInsetsSides.Start
    } else {
        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
    }
    // 只读 ChatActions：复用会话行样式，长按菜单动作不生效（群助手页只做列表跳转）。
    val rowActions = remember {
        ChatActions(
            onRefresh = {},
            onSearchTextChange = {},
            onSearchStatusChange = { _ -> },
            onClearSearch = {},
            onOpenChat = { _ -> },
        )
    }
    ExpressiveScaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title ?: stringResource(R.string.group_assistant_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    TopBarBackButton(
                        onClick = onBack,
                        contentDescription = stringResource(R.string.chat_detail_back),
                    )
                },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.systemBars.only(insetSides),
            )
        },
        contentWindowInsets = WindowInsets.systemBars.only(insetSides),
    ) { innerPadding ->
        when {
            loading && groups.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            failed && groups.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = stringResource(R.string.group_files_load_failed),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.group_files_retry))
                }
            }
            groups.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.group_assistant_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 24.dp + bottomReserve,
                ),
            ) {
                itemsIndexed(groups, key = { _, chat -> chat.id }) { index, group ->
                    SegmentedItem(index = index, count = groups.size) {
                        ChatListRowMaterial(chat = group, actions = rowActions) {
                            onOpenGroup(group)
                        }
                    }
                }
            }
        }
    }
}
