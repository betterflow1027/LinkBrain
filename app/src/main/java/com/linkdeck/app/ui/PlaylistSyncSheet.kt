package com.linkdeck.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import com.linkdeck.app.data.Classifier
import com.linkdeck.app.data.PlaylistSettings
import com.linkdeck.app.data.PlaylistSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SuccessColor = Color(0xFF0E9F6E)

/**
 * 유튜브 재생목록 연동 시트.
 *
 * 재생목록 주소(`…?list=PL…`)를 붙여넣으면 유튜브 RSS 로 새 영상을 받아 보관함에 넣는다.
 * 로그인·API 키가 필요 없고, 재생목록이 `공개` 또는 `일부공개` 여야 읽힌다.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PlaylistSyncSheet(
    state: PlaylistUiState,
    onAdd: (String, String, String, String) -> Unit,
    onSync: (String?) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onSettings: (PlaylistSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var url by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var categoryMenu by remember { mutableStateOf(false) }
    var lastCount by remember { mutableStateOf(state.items.size) }

    // 추가에 성공해 목록이 늘었을 때만 입력칸을 비운다(실패하면 그대로 두어 고쳐 쓸 수 있게).
    LaunchedEffect(state.items.size) {
        if (state.items.size > lastCount) {
            url = ""
            label = ""
            tag = ""
            category = ""
        }
        lastCount = state.items.size
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Text(
                "유튜브 재생목록 연동",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "재생목록을 '공개' 또는 '일부공개'로 두면 로그인 없이 새 영상을 받아 보관함에 넣어요. " +
                    "유튜브 RSS 는 재생목록의 최신 15개까지만 알려줘서, 처음 연결하면 최근 영상부터 들어옵니다.",
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            state.notice?.let { notice ->
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (state.noticeIsError) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
                    } else {
                        SuccessColor.copy(alpha = 0.12f)
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = notice,
                            modifier = Modifier.weight(1f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = if (state.noticeIsError) {
                                MaterialTheme.colorScheme.error
                            } else {
                                SuccessColor
                            },
                        )
                        TextButton(onClick = onDismiss) {
                            Text("확인", fontSize = 11.5.sp)
                        }
                    }
                }
            }

            // ---------------------------------------------------------- 자동 동기화
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("앱을 열 때 자동 동기화", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "앱을 열면 한 번씩 새 영상을 확인해요(10분에 한 번까지만).",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.settings.autoOnOpen,
                    onCheckedChange = { onSettings(state.settings.copy(autoOnOpen = it)) },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "백그라운드 주기",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PlaylistSettings.INTERVALS.forEach { hours ->
                    TagPill(
                        label = PlaylistSettings.labelOf(hours),
                        selected = state.settings.intervalHours == hours,
                    ) { onSettings(state.settings.copy(intervalHours = hours)) }
                }
            }
            Text(
                "안드로이드 배터리 절약 설정에 따라 몇 분~몇 시간 늦을 수 있어요. 급하면 아래 '지금 동기화'.",
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // ---------------------------------------------------------- 등록된 재생목록
            Spacer(Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "연결한 재생목록 ${state.items.size}개",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { onSync(null) },
                    enabled = state.items.any { it.enabled } && !state.syncing,
                ) {
                    if (state.syncing) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(5.dp))
                    } else {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text("전체 지금 동기화", fontSize = 12.sp)
                }
            }

            if (state.items.isEmpty()) {
                Text(
                    "아직 연결한 재생목록이 없어요. 아래에 재생목록 주소를 붙여넣어 주세요.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                state.items.forEach { item ->
                    PlaylistRow(
                        item = item,
                        busy = item.id in state.busyIds || state.syncing,
                        onToggle = { onToggle(item.id, it) },
                        onSync = { onSync(item.id) },
                        onDelete = { onDelete(item.id) },
                    )
                }
            }

            // ---------------------------------------------------------- 추가
            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))
            Text("재생목록 추가", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = url,
                onValueChange = { url = it.take(300) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("재생목록 주소 또는 ID") },
                placeholder = { Text("https://www.youtube.com/playlist?list=PL…") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(40) },
                    modifier = Modifier.weight(1f),
                    label = { Text("이름 (선택)") },
                    placeholder = { Text("예: 주식 채널") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it.take(20) },
                    modifier = Modifier.weight(1f),
                    label = { Text("태그 (선택)") },
                    placeholder = { Text("예: 관심") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    OutlinedButton(onClick = { categoryMenu = true }) {
                        Text(
                            text = if (category.isBlank()) "카테고리: 자동(영상)" else "카테고리: $category",
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                    DropdownMenu(expanded = categoryMenu, onDismissRequest = { categoryMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("자동 (영상)") },
                            onClick = {
                                category = ""
                                categoryMenu = false
                            },
                        )
                        Classifier.CATEGORIES.forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    category = name
                                    categoryMenu = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { onAdd(url.trim(), label.trim(), tag.trim(), category) },
                    enabled = url.isNotBlank() && !state.adding,
                ) {
                    if (state.adding) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("확인 중…")
                    } else {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("추가")
                    }
                }
            }
            Text(
                "추가하면 바로 한 번 읽어 최근 영상을 보관함에 넣어요. 이미 있는 영상은 다시 넣지 않아요.",
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun PlaylistRow(
    item: PlaylistSource,
    busy: Boolean,
    onToggle: (Boolean) -> Unit,
    onSync: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (item.enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = buildString {
                        append(item.shortId)
                        if (item.label.isNotBlank() && item.feedTitle.isNotBlank() &&
                            item.feedTitle != item.label
                        ) {
                            append(" · ").append(item.feedTitle)
                        }
                    },
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = item.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = "${item.displayName} 연결 해제",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = syncSummary(item),
                modifier = Modifier.weight(1f),
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = if (item.lastError.isNotBlank()) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            TextButton(onClick = onSync, enabled = !busy) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(4.dp))
                }
                Text("지금", fontSize = 11.5.sp)
            }
        }
        if (item.lastError.isNotBlank()) {
            Text(
                text = item.lastError,
                fontSize = 10.5.sp,
                lineHeight = 14.sp,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (item.tag.isNotBlank() || item.category.isNotBlank()) {
            Text(
                text = buildString {
                    append("새 영상에 ")
                    if (item.tag.isNotBlank()) append("태그 #${item.tag} ")
                    append(if (item.category.isNotBlank()) "카테고리 ${item.category}" else "분류기 태그")
                },
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun syncSummary(item: PlaylistSource): String {
    val when_ = if (item.lastSyncAt <= 0L) "아직 안 읽음" else {
        "마지막 " + SimpleDateFormat("MM.dd HH:mm", Locale.KOREA).format(Date(item.lastSyncAt))
    }
    val added = when {
        item.lastSyncAt <= 0L -> ""
        item.lastAdded > 0 -> " · 새 영상 ${item.lastAdded}개"
        else -> " · 새 영상 없음"
    }
    return when_ + added
}
