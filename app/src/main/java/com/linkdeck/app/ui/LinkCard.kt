package com.linkdeck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.LinkFlag
import com.linkdeck.app.ui.theme.DeckColors

private val BadgePalette = listOf(
    Color(0xFF0E9F6E), Color(0xFFE53935), Color(0xFF6D5AE6), Color(0xFF3B82F6),
    Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF14B8A6), Color(0xFF8B5CF6),
    Color(0xFF0EA5E9), Color(0xFFF97316),
)

/** 출처별 뱃지 색. 잘 알려진 출처는 고정색, 나머지는 이름 해시로 팔레트 배정. */
fun sourceColor(label: String): Color {
    val value = label.trim()
    return when {
        value.contains("GeekNews") -> Color(0xFF0E9F6E)
        value.contains("YouTube") -> Color(0xFFE53935)
        value.contains("GitHub") -> Color(0xFF6D5AE6)
        value == "X" || value.contains("Twitter") -> Color(0xFF3B82F6)
        value.contains("Threads") -> Color(0xFF8B5CF6)
        value.contains("브런치") -> Color(0xFFF59E0B)
        value.contains("네이버") -> Color(0xFF03A94D)
        value.contains("티스토리") -> Color(0xFFF97316)
        value.contains("Reddit") -> Color(0xFFFF5700)
        value.contains("WikiDocs") || value.contains("위키독스") -> Color(0xFF0EA5E9)
        value.contains("파이토치") || value.contains("PyTorch") -> Color(0xFFEE4C2C)
        value.contains("Google") -> Color(0xFF4285F4)
        value == "기타" -> Color(0xFF6B7280)
        else -> BadgePalette[(value.hashCode().let { if (it < 0) -it else it }) % BadgePalette.size]
    }
}

/** 출처 뱃지(다른 시트에서 사용). */
@Composable
fun SourceBadge(label: String, modifier: Modifier = Modifier) {
    val color = sourceColor(label)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            text = label.ifBlank { "기타" },
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** `AI` / `AI 요약` 작은 알약. */
@Composable
private fun AiPill(
    text: String = "AI",
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = container,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/** 목록 한 줄의 작은 아이콘 버튼(★ · ✓ · ⋮). */
@Composable
private fun SlimIcon(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    IconButton(onClick = onClick, modifier = modifier.size(26.dp)) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

/**
 * 초슬림 2줄 목록 한 줄.
 *
 * 1줄: 제목 1줄(14.5sp Medium, 넘치면 …)
 * 2줄: 출처 점 + 출처 이름 + AI 알약 + 태그 1~2개 … 오른쪽에 ★ ✓/○ ⋮
 * 오른쪽: imageUrl 이 있을 때만 48dp 둥근 썸네일. 없으면 아무 자리도 차지하지 않아 제목이 끝까지 쓰인다.
 */
@Composable
fun SlimLinkRow(
    link: Link,
    selected: Boolean,
    fetching: Boolean,
    aiBusy: Boolean,
    ytBusy: Boolean,
    onClick: () -> Unit,
    onRating: (Int) -> Unit,
    onFlag: (LinkFlag) -> Unit,
    onToggleRead: () -> Unit,
    onFetch: () -> Unit,
    onAiClassify: () -> Unit,
    onYoutubeSummary: () -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember(link.id) { mutableStateOf(false) }
    var markOpen by remember(link.id) { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val titleColor = if (link.isRead) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f)
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // 제목은 두 줄까지 보여 준다(한 줄이면 폴드 펼침 왼쪽 목록에서 15자 남짓만 보임).
            // 글자를 14.5 → 13.5sp 로 살짝 줄이고 행 상하 패딩을 10 → 9dp 로 낮춰
            // 한 화면에 보이는 항목 수는 거의 그대로 두었다.
            Text(
                text = if (link.hasTitle) link.title else link.domain.ifBlank { "제목 없음" },
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .background(sourceColor(link.badgeLabel), CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = link.badgeLabel.ifBlank { link.source },
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (link.summaryText.isNotBlank()) {
                    Spacer(Modifier.width(5.dp))
                    AiPill(if (link.isYouTubeSummary) "YT" else "AI")
                }
                val tags = link.tags.take(2)
                Spacer(Modifier.width(6.dp))
                if (tags.isNotEmpty()) {
                    // 태그가 남는 폭을 채우고(넘치면 …), 아이콘은 줄 오른쪽에 붙는다.
                    Text(
                        text = tags.joinToString(" ") { "#$it" },
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                SlimIcon(
                    onClick = onToggleRead,
                    description = if (link.isRead) "읽지 않음으로" else "읽음으로",
                ) {
                    Icon(
                        imageVector = if (link.isRead) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (link.isRead) MaterialTheme.colorScheme.primary else muted.copy(alpha = 0.75f),
                    )
                }
                Box {
                    LinkMarkTrigger(link = link, onClick = { markOpen = true })
                    LinkMarkMenu(
                        expanded = markOpen,
                        rating = link.rating,
                        flag = link.flag,
                        onDismiss = { markOpen = false },
                        onRating = onRating,
                        onFlag = onFlag,
                    )
                }
                Box {
                    SlimIcon(
                        onClick = { menuOpen = true },
                        description = "카드 메뉴",
                    ) {
                        if (fetching || aiBusy || ytBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.6.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = muted.copy(alpha = 0.75f),
                            )
                        }
                    }
                    LinkRowMenu(
                        expanded = menuOpen,
                        link = link,
                        busy = fetching || aiBusy || ytBusy,
                        onDismiss = { menuOpen = false },
                        onFetch = onFetch,
                        onAiClassify = onAiClassify,
                        onYoutubeSummary = onYoutubeSummary,
                        onNote = onNote,
                        onCopy = onCopy,
                        onShare = onShare,
                        onReport = onReport,
                        onDelete = onDelete,
                        onOpenExternal = onOpenExternal,
                    )
                }
            }
        }
        if (link.hasImage) {
            Spacer(Modifier.width(10.dp))
            AsyncThumbnail(
                url = link.imageUrl,
                modifier = Modifier.size(48.dp),
                corner = 10.dp,
            )
        }
    }
}

/**
 * 2열 Discover 격자 카드.
 *
 * 이미지가 있으면 86dp 썸네일(요약이 있으면 `AI 요약` 알약), 없으면 옅은 출처 머리띠.
 * 아래에 출처 뱃지·이름, 제목 2줄, ★ ✓/○ ⋮.
 */
@Composable
fun GridLinkCard(
    link: Link,
    selected: Boolean,
    fetching: Boolean,
    aiBusy: Boolean,
    ytBusy: Boolean,
    onClick: () -> Unit,
    onRating: (Int) -> Unit,
    onFlag: (LinkFlag) -> Unit,
    onToggleRead: () -> Unit,
    onFetch: () -> Unit,
    onAiClassify: () -> Unit,
    onYoutubeSummary: () -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember(link.id) { mutableStateOf(false) }
    var markOpen by remember(link.id) { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(16.dp)
    val summarized = link.summaryText.isNotBlank()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                shape = shape,
            )
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick),
    ) {
        if (link.hasImage) {
            Box(modifier = Modifier.fillMaxWidth().height(86.dp)) {
                AsyncThumbnail(
                    url = link.imageUrl,
                    modifier = Modifier.fillMaxSize(),
                    corner = 0.dp,
                )
                if (summarized) {
                    AiPill(
                        text = "AI 요약",
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(7.dp),
                        container = Color.White.copy(alpha = 0.92f),
                        contentColor = DeckColors.Accent,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sourceColor(link.badgeLabel).copy(alpha = 0.10f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(sourceColor(link.badgeLabel), CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = link.badgeLabel.ifBlank { link.source },
                    fontSize = 11.sp,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (summarized) AiPill("AI")
            }
        }

        Column(modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 6.dp)) {
            if (link.hasImage) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(sourceColor(link.badgeLabel), CircleShape),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = link.badgeLabel.ifBlank { link.source },
                        fontSize = 11.sp,
                        color = muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
            }
            Box(modifier = Modifier.heightIn(min = 38.dp)) {
                Text(
                    text = if (link.hasTitle) link.title else link.domain.ifBlank { "제목 없음" },
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (link.isRead) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = link.shortDate.takeLast(5),
                    fontSize = 10.5.sp,
                    color = muted.copy(alpha = 0.9f),
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                SlimIcon(
                    onClick = onToggleRead,
                    description = if (link.isRead) "읽지 않음으로" else "읽음으로",
                ) {
                    Icon(
                        imageVector = if (link.isRead) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = if (link.isRead) accent else muted.copy(alpha = 0.8f),
                    )
                }
                Box {
                    LinkMarkTrigger(link = link, onClick = { markOpen = true })
                    LinkMarkMenu(
                        expanded = markOpen,
                        rating = link.rating,
                        flag = link.flag,
                        onDismiss = { markOpen = false },
                        onRating = onRating,
                        onFlag = onFlag,
                    )
                }
                Box {
                    SlimIcon(onClick = { menuOpen = true }, description = "카드 메뉴") {
                        if (fetching || aiBusy || ytBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.6.dp,
                                color = accent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = muted.copy(alpha = 0.8f),
                            )
                        }
                    }
                    LinkRowMenu(
                        expanded = menuOpen,
                        link = link,
                        busy = fetching || aiBusy || ytBusy,
                        onDismiss = { menuOpen = false },
                        onFetch = onFetch,
                        onAiClassify = onAiClassify,
                        onYoutubeSummary = onYoutubeSummary,
                        onNote = onNote,
                        onCopy = onCopy,
                        onShare = onShare,
                        onReport = onReport,
                        onDelete = onDelete,
                        onOpenExternal = onOpenExternal,
                    )
                }
            }
        }
    }
}

/** 목록·격자 카드에서 함께 쓰는 `⋮` 메뉴. */
@Composable
private fun LinkRowMenu(
    expanded: Boolean,
    link: Link,
    busy: Boolean,
    onDismiss: () -> Unit,
    onFetch: () -> Unit,
    onAiClassify: () -> Unit,
    onYoutubeSummary: () -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(if (link.summaryText.isNotBlank()) "정보 다시 가져오기" else "정보 가져오기") },
            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
            enabled = !busy,
            onClick = { onDismiss(); onFetch() },
        )
        DropdownMenuItem(
            text = { Text("AI 분류") },
            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
            enabled = !busy,
            onClick = { onDismiss(); onAiClassify() },
        )
        if (link.isYouTube) {
            DropdownMenuItem(
                text = { Text("유튜브 핵심 요약") },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp)) },
                enabled = !busy,
                onClick = { onDismiss(); onYoutubeSummary() },
            )
        }
        DropdownMenuItem(
            text = { Text("메모") },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onNote() },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("외부 앱으로 열기") },
            leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onOpenExternal() },
        )
        DropdownMenuItem(
            text = { Text("주소 복사") },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onCopy() },
        )
        DropdownMenuItem(
            text = { Text("공유") },
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onShare() },
        )
        DropdownMenuItem(
            text = { Text("수집 오류 신고") },
            leadingIcon = {
                Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            onClick = { onDismiss(); onReport() },
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("삭제", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            onClick = { onDismiss(); onDelete() },
        )
    }
}

/** 상세 화면에서 함께 쓰는 `⋮` 메뉴(기존 이름 유지). */
@Composable
fun CardMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isYoutube: Boolean,
    hasSummary: Boolean,
    busy: Boolean,
    onFetch: () -> Unit,
    onAiClassify: () -> Unit,
    onYoutubeSummary: () -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
    onDelete: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(if (hasSummary) "정보 다시 가져오기" else "정보 가져오기") },
            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp)) },
            enabled = !busy,
            onClick = onFetch,
        )
        DropdownMenuItem(
            text = { Text("AI 분류") },
            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
            enabled = !busy,
            onClick = onAiClassify,
        )
        if (isYoutube) {
            DropdownMenuItem(
                text = { Text("유튜브 핵심 요약") },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp)) },
                enabled = !busy,
                onClick = onYoutubeSummary,
            )
        }
        DropdownMenuItem(
            text = { Text("메모") },
            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onNote,
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("외부 앱으로 열기") },
            leadingIcon = { Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onOpenExternal,
        )
        DropdownMenuItem(
            text = { Text("주소 복사") },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onCopy,
        )
        DropdownMenuItem(
            text = { Text("공유") },
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onShare,
        )
        DropdownMenuItem(
            text = { Text("수집 오류 신고") },
            leadingIcon = {
                Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
            },
            onClick = onReport,
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("삭제", color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            onClick = onDelete,
        )
    }
}
