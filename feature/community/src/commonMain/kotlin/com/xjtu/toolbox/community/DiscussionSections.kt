package com.xjtu.toolbox.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xjtu.toolbox.ui.components.TextLink
import com.xjtu.toolbox.ui.glass.CouiIconMenu
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// GitHub 的公开分类接口不返回所属分区，按仓库网页端对照；名字和 slug 会改，按分类 ID 认。
enum class DiscussionSection(val title: String, internal val categoryIds: List<String> = emptyList()) {
    CHAT("闲聊", listOf("DIC_kwDORTKuMs4DGRrg")), // 校园闲聊
    ANNOUNCEMENTS("公告与自动管理", listOf("DIC_kwDORTKuMs4DL2Fk", ANNOUNCEMENT_CATEGORY_ID)), // 用户反馈、通知公告
    FEEDBACK("建议与反馈", listOf("DIC_kwDORTKuMs4DGRrf", "DIC_kwDORTKuMs4DGBYQ")), // 功能建议、求助与反馈
    DEVELOPMENT("开发与维护", listOf("DIC_kwDORTKuMs4DMHmN", "DIC_kwDORTKuMs4DMKO_")), // 加入我们、开发讨论
    // 插件公告、插件开发与发布、插件请求
    PLUGINS("插件分享", listOf("DIC_kwDORTKuMs4DMKQP", "DIC_kwDORTKuMs4DME9G", "DIC_kwDORTKuMs4DMKQO")),
    OTHER("其他分类"),
}

internal fun discussionSections(categories: List<GithubDiscussionCategory>): Map<DiscussionSection, List<GithubDiscussionCategory>> {
    val byId = categories.associateBy { it.id }
    val knownIds = DiscussionSection.entries.flatMap { it.categoryIds }.toSet()
    return buildMap {
        for (section in DiscussionSection.entries) {
            val matches = if (section == DiscussionSection.OTHER) {
                byId.values.filter { it.id !in knownIds }
            } else {
                section.categoryIds.mapNotNull { byId[it] }
            }
            if (matches.isNotEmpty()) put(section, matches)
        }
    }
}

@Composable
internal fun DiscussionSectionSidebar(
    sections: Set<DiscussionSection>,
    selected: Set<DiscussionSection>,
    categoriesError: Boolean,
    onSelect: (Set<DiscussionSection>) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DiscussionSectionRow("全部讨论", sectionIcon(null), selected.isEmpty(), toggle = false) { onSelect(emptySet()) }
        for (section in sections) {
            DiscussionSectionRow(section.title, sectionIcon(section), section in selected, toggle = true) { onSelect(selected.toggle(section)) }
        }
        if (categoriesError) {
            TextLink(
                text = "分类加载失败，点此重试",
                onClick = onRetry,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

/** 手机顶栏的分区浮层：勾选分区时不收起，收起时一次应用；「全部讨论」点了就收起。 */
@Composable
internal fun DiscussionSectionMenu(
    sections: Set<DiscussionSection>,
    selected: Set<DiscussionSection>,
    categoriesError: Boolean,
    onSelect: (Set<DiscussionSection>) -> Unit,
    onRetry: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(selected) }
    // 收起那一帧才应用：点「全部讨论」时菜单先收起、后改草稿，只发一次
    LaunchedEffect(expanded) { if (!expanded && draft != selected) onSelect(draft) }
    CouiIconMenu(
        expanded = expanded,
        onExpandedChange = {
            if (it) draft = selected
            expanded = it
        },
        icon = { Icon(Icons.Outlined.Menu, contentDescription = "打开社区分区", tint = MiuixTheme.colorScheme.onSurface) },
    ) {
        option("全部讨论", selected = draft.isEmpty(), icon = sectionIcon(null)) { draft = emptySet() }
        for (section in sections) {
            check(section.title, section in draft, icon = sectionIcon(section)) { draft = draft.toggle(section) }
        }
        if (categoriesError) option("分类加载失败，点此重试", onClick = onRetry)
    }
}

private fun Set<DiscussionSection>.toggle(section: DiscussionSection) = if (section in this) this - section else this + section

private fun sectionIcon(section: DiscussionSection?): ImageVector = when (section) {
    null -> Icons.Outlined.Forum
    DiscussionSection.CHAT -> Icons.Outlined.ChatBubbleOutline
    DiscussionSection.ANNOUNCEMENTS -> Icons.Outlined.Campaign
    DiscussionSection.FEEDBACK -> Icons.Outlined.Lightbulb
    DiscussionSection.DEVELOPMENT -> Icons.Outlined.Code
    DiscussionSection.PLUGINS -> Icons.Outlined.Extension
    DiscussionSection.OTHER -> Icons.Outlined.MoreHoriz
}

@Composable
private fun DiscussionSectionRow(title: String, icon: ImageVector, selected: Boolean, toggle: Boolean, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val interaction = if (toggle) {
        Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
    } else {
        Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick)
    }
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
            .then(interaction)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariantSummary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            color = colors.onSurface,
            style = MiuixTheme.textStyles.body2,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}