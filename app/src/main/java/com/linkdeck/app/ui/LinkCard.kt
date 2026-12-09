package com.linkdeck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linkdeck.app.data.Link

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

/**
 * 컴팩트 링크 카드.
 *
 * 하단 4버튼 바를 없애고 우측 상단 `⋮` 메뉴로 접었다.
 * 1줄: 컬러 도트 + 출처·도메인·날짜 + `★ ✓ ⋮`
 * 2줄: 제목(최대 2줄)
 * 3줄: 요약 1줄(있으면) + 태그
 */
@Composable
fun CompactLinkCard(
    link: Link,
    selected: Boolean,
    fetching: Boolean,
    aiBusy: Boolean,
    ytBusy: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleRead: () -> Unit,
    onFetch: () -> Unit,
    onAiClassify: () -> Unit,
    onYoutubeSummary: () -> Unit,
    onNote: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember(link.id) { mutableStateOf(false) }
    val accent = MaterialTheme.colorScheme.primary
    val container = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
        link.isRead -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f)
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(1.5.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                else Modifier,
            ),
        shape = RoundedCornerShape(14.dp),
        color = container,
        tonalElevation = if (link.isRead) 0.dp else 1.dp,
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 7.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(sourceColor(link.badgeLabel), CircleShape),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = buildString {
                        append(link.badgeLabel.ifBlank { link.source })
                        if (link.domainLabel.isNotBlank() && link.domainLabel != link.badgeLabel) {
                            append(" · ")
                            append(link.domainLabel)
                        }
                        if (link.shortDate.isNotBlank()) {
                            append(" · ")
                            append(link.shortDate.takeLast(5))
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = if (link.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (link.isFavorite) "즐겨찾기 해제" else "즐겨찾기",
                        tint = if (link.isFavorite) Color(0xFFF5A623) else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(onClick = onToggleRead, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = if (link.isRead) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (link.isRead) "읽지 않음으로" else "읽음으로",
                        tint = if (link.isRead) accent else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(28.dp)) {
                        if (fetching || aiBusy || ytBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = accent,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "카드 메뉴",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    CardMenu(
                        expanded = menuOpen,
                        onDismiss = { menuOpen = false },
                        isYoutube = link.isYouTube,
                        hasSummary = link.summaryText.isNotBlank(),
                        busy = fetching || aiBusy || ytBusy,
                        onFetch = { menuOpen = false; onFetch() },
                        onAiClassify = { menuOpen = false; onAiClassify() },
                        onYoutubeSummary = { menuOpen = false; onYoutubeSummary() },
                        onNote = { menuOpen = false; onNote() },
                        onCopy = { menuOpen = false; onCopy() },
                        onShare = { menuOpen = false; onShare() },
                        onDelete = { menuOpen = false; onDelete() },
                    )
                }
            }

            Spacer(Modifier.width(1.dp))

            if (link.hasTitle) {
                Text(
                    text = link.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (link.isRead) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            } else {
                Text(
                    text = "제목 없음 · ⋮ 에서 정보 가져오기",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            val summary = link.summaryOneLine
            if (summary.isNotBlank() || link.tags.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 1.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (summary.isNotBlank()) {
                        Icon(
                            imageVector = if (link.isYouTubeSummary) Icons.Rounded.PlayArrow else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = accent.copy(alpha = 0.75f),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (link.tags.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = link.tagLine(2),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 카드·상세에서 함께 쓰는 `⋮` 메뉴. */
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
    onDelete: () -> Unit,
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
            text = { Text("주소 복사") },
            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onCopy,
        )
        DropdownMenuItem(
            text = { Text("공유") },
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = onShare,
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
