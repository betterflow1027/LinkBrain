package com.linkdeck.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.LinkFlag

/**
 * 폴더블 펼친 화면(600.dp 이상)의 우측 상세 창.
 * 제목·주소·칩·요약·메모와 하단 액션 버튼을 보여준다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkDetailPanel(
    link: Link?,
    fetching: Boolean,
    aiBusy: Boolean,
    ytBusy: Boolean,
    onOpenBrowser: () -> Unit,
    onOpenExternal: () -> Unit,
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
    modifier: Modifier = Modifier,
) {
    if (link == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "왼쪽에서 링크를 고르면 여기에 자세히 보여요",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "주소·요약·메모를 크게 보고 바로 열 수 있어요",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
        return
    }

    var menuOpen by remember(link.id) { mutableStateOf(false) }
    // 1.8.6: 스크롤 위치도 게시물마다 새로 시작한다. 키가 없으면 다른 게시물을 골라도
    // 앞 게시물에서 내려 둔 위치가 그대로 남아 중간부터 보였다.
    val scroll = remember(link.id) { ScrollState(0) }
    val busy = fetching || aiBusy || ytBusy

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 18.dp, top = 12.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceBadge(label = link.badgeLabel)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${link.shortDate} · ${link.category}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onToggleRead, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (link.isRead) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (link.isRead) "읽지 않음으로" else "읽음으로",
                    tint = if (link.isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(19.dp),
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(32.dp)) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(15.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "상세 메뉴",
                            modifier = Modifier.size(19.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                CardMenu(
                    expanded = menuOpen,
                    onDismiss = { menuOpen = false },
                    isYoutube = link.isYouTube,
                    hasSummary = link.summaryText.isNotBlank(),
                    busy = busy,
                    onFetch = { menuOpen = false; onFetch() },
                    onAiClassify = { menuOpen = false; onAiClassify() },
                    onYoutubeSummary = { menuOpen = false; onYoutubeSummary() },
                    onNote = { menuOpen = false; onNote() },
                    onCopy = { menuOpen = false; onCopy() },
                    onShare = { menuOpen = false; onShare() },
                    onReport = { menuOpen = false; onReport() },
                    onDelete = { menuOpen = false; onDelete() },
                    onOpenExternal = { menuOpen = false; onOpenExternal() },
                )
            }
        }

        if (link.hasImage) {
            Spacer(Modifier.height(10.dp))
            AsyncThumbnail(
                url = link.imageUrl,
                modifier = Modifier.fillMaxWidth().height(150.dp),
                corner = 14.dp,
            )
        }

        Spacer(Modifier.height(6.dp))
        // 상세 패널(폴드 펼침 오른쪽)에서는 22sp·4줄 제한 때문에 긴 제목이 잘렸다.
        // 17sp 로 살짝 줄이고 줄 수 제한을 없애 제목 전체가 보이게 한다.
        Text(
            text = link.title.ifBlank { link.domain.ifBlank { "제목 없음" } },
            fontSize = 17.sp,
            lineHeight = 23.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Spacer(Modifier.height(6.dp))
        Text(
            text = link.openUrl,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { onOpenBrowser() },
        )

        Spacer(Modifier.height(12.dp))
        LinkMarkControls(
            rating = link.rating,
            flag = link.flag,
            onRating = onRating,
            onFlag = onFlag,
        )

        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DetailChip(link.category)
            link.tags.take(6).forEach { tag -> DetailChip("#$tag", accent = true) }
        }

        if (link.summaryText.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (link.isYouTubeSummary) Icons.Rounded.PlayArrow else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (link.isYouTubeSummary) "유튜브 핵심 요약" else "AI 요약",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(text = link.summaryText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (link.note.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "내 메모",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(text = link.note, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpenBrowser) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("브라우저로 열기")
            }
            if (link.isYouTube) {
                FilledTonalButton(onClick = onYoutubeSummary, enabled = !busy) {
                    if (ytBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("유튜브 요약")
                }
            } else {
                FilledTonalButton(onClick = onAiClassify, enabled = !busy) {
                    if (aiBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("AI 재분류")
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenExternal, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("외부 앱으로 열기", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("복사")
            }
            OutlinedButton(onClick = onShare) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("공유")
            }
            OutlinedButton(onClick = onNote) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("메모")
            }
            OutlinedButton(onClick = onReport) {
                Icon(Icons.Rounded.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("오류 신고")
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onFetch, enabled = !fetching) {
                if (fetching) {
                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                }
                Text("정보 다시 가져오기", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(5.dp))
                Text("삭제", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun DetailChip(label: String, accent: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (accent) {
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (accent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
