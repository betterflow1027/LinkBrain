package com.linkdeck.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.linkdeck.app.data.AiBatch
import com.linkdeck.app.data.AiProvider
import com.linkdeck.app.data.AiScope

private val OkColor = Color(0xFF0E9F6E)
private val FailColor = Color(0xFFE53935)

/** 목록 위에 띄우는 AI 분류 진행률. 진행 중에만 보인다. */
@Composable
fun AiProgressBanner(progress: AiProgress, onStop: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = buildString {
                    append("AI 분류 ${progress.done}/${progress.total}")
                    progress.note?.let { append(" · $it") }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onStop) { Text("중단") }
        }
        LinearProgressIndicator(
            progress = {
                if (progress.total <= 0) 0f else (progress.done.toFloat() / progress.total).coerceIn(0f, 1f)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

/**
 * 메뉴 → AI 자동 분류 설정.
 * 키 원문은 화면 상태에 남기지 않는다: 입력 중에만 필드에 있고, 저장 뒤에는 `••••abcd` 요약만 보인다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSettingsSheet(
    settings: AiSettingsState,
    progress: AiProgress?,
    onSelectProvider: (AiProvider) -> Unit,
    onModelChange: (String) -> Unit,
    onSaveKey: (String) -> Unit,
    onDeleteKey: () -> Unit,
    onTest: (String?) -> Unit,
    onToggleAuto: (Boolean) -> Unit,
    onRun: (AiScope) -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var keyText by remember(settings.provider) { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }
    var modelText by remember(settings.provider) { mutableStateOf(settings.model) }
    val busy = progress != null

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "AI 자동 분류",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "내 AI API 키로 링크의 카테고리·태그·한 줄 요약을 만듭니다. 링크 제목과 주소만 해당 제공자에게 보내고, " +
                    "키는 이 기기 밖으로 나가지 않습니다.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))
            Text("제공자", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProvider.entries.forEach { provider ->
                    FilterChip(
                        selected = settings.provider == provider,
                        onClick = { onSelectProvider(provider) },
                        label = { Text(provider.label, style = MaterialTheme.typography.labelMedium) },
                        shape = RoundedCornerShape(50),
                        enabled = !busy && !settings.testing,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        ),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = modelText,
                onValueChange = { value ->
                    modelText = value.take(64)
                    onModelChange(value)
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("모델") },
                placeholder = { Text(settings.provider.defaultModel) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                settings.provider.presets.forEach { preset ->
                    AssistChip(
                        onClick = {
                            modelText = preset
                            onModelChange(preset)
                        },
                        label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                        enabled = !busy,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("API 키", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = settings.provider.authHeader,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (settings.hasKey) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "저장된 키 ${settings.mask.ifBlank { "••••" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDeleteKey, enabled = !busy) { Text("키 삭제") }
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = keyText,
                onValueChange = { keyText = it.trim().take(300) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(if (settings.hasKey) "새 키로 바꾸려면 여기에 입력" else "API 키 붙여넣기")
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                ),
                trailingIcon = {
                    IconButton(onClick = { keyVisible = !keyVisible }) {
                        Icon(
                            imageVector = if (keyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (keyVisible) "키 가리기" else "키 보기",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        onSaveKey(keyText)
                        keyText = ""
                    },
                    enabled = keyText.isNotBlank() && !busy,
                ) { Text("키 저장") }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { onTest(keyText.ifBlank { null }) },
                    enabled = !settings.testing && !busy && (keyText.isNotBlank() || settings.hasKey),
                ) {
                    if (settings.testing) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("연결 테스트")
                }
            }
            settings.testMessage?.let { message ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (settings.testOk) OkColor else FailColor,
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "새 링크 자동 AI 분류",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "가져오기·공유로 새 링크가 들어오면 제목을 채운 뒤 조용히 분류합니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.autoClassify,
                    onCheckedChange = onToggleAuto,
                    enabled = settings.hasKey && !busy,
                )
            }

            Spacer(Modifier.height(12.dp))
            Text("일괄 분류", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                "링크 ${AiBatch.BATCH_SIZE}건씩 묶어 보냅니다. 요청 한도(429)에 걸리면 잠시 기다렸다가 다시 시도합니다.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { onRun(AiScope.UNCLASSIFIED) },
                modifier = Modifier.fillMaxWidth(),
                enabled = settings.hasKey && !busy && !settings.testing,
            ) { Text("미분류(기타)·제목 있는 링크 AI 일괄 분류") }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { onRun(AiScope.ALL) },
                modifier = Modifier.fillMaxWidth(),
                enabled = settings.hasKey && !busy && !settings.testing,
            ) { Text("전체 AI 재분류") }

            if (progress != null) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = buildString {
                            append("${progress.scope.label} ${progress.done}/${progress.total}")
                            progress.note?.let { append(" · $it") }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onStop) { Text("중단") }
                }
                LinearProgressIndicator(
                    progress = {
                        if (progress.total <= 0) 0f else (progress.done.toFloat() / progress.total).coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "키는 Android Keystore 로 암호화해 앱 전용 저장소에만 두고, 클라우드 백업·JSON 내보내기에도 넣지 않습니다. " +
                        "화면에는 •••• 마스킹만 표시하고, 오류 문구에서도 키를 지웁니다.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
