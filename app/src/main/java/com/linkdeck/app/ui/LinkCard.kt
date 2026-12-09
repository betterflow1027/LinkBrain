package com.linkdeck.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.UrlUtils
import com.linkdeck.app.data.formatShortDate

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

@Composable
fun LinkCardItem(
    link: Link,
    fetching: Boolean,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleRead: () -> Unit,
    onFetch: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onNote: () -> Unit,
    aiBusy: Boolean = false,
    onAiClassify: () -> Unit = {},
) {
    val container = if (link.isRead) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = if (link.isRead) 0.dp else 1.dp),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SourceBadge(label = link.badgeLabel)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatShortDate(link.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (link.note.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "메모 있음",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (link.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (link.isFavorite) "즐겨찾기 해제" else "즐겨찾기",
                        tint = if (link.isFavorite) Color(0xFFF5A623) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onToggleRead, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = if (link.isRead) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (link.isRead) "읽지 않음으로" else "읽음으로",
                        tint = if (link.isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(2.dp))

            if (link.hasTitle) {
                Text(
                    text = link.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = "제목 없음",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "“정보 가져오기”를 누르면 제목과 설명을 채워요",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = UrlUtils.prettyUrl(link.openUrl),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (link.summaryText.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.Top) {
                    if (link.aiSummary.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI 요약",
                            modifier = Modifier.padding(top = 1.dp).size(12.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = link.summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (link.tags.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = link.tagLine(4),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (link.note.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = link.notePreview(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                TextButton(onClick = onFetch, enabled = !fetching) {
                    if (fetching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("불러오는 중", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Text(
                            text = if (link.hasTitle) "다시 가져오기" else "정보 가져오기",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onAiClassify, enabled = !aiBusy, modifier = Modifier.size(34.dp)) {
                    if (aiBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI 분류",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onNote, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "메모",
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onCopy, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "주소 복사",
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "공유",
                        modifier = Modifier.size(17.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
