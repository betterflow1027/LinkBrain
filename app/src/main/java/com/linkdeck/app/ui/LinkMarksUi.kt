package com.linkdeck.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.OutlinedFlag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkdeck.app.data.Link
import com.linkdeck.app.data.LinkFlag
import com.linkdeck.app.data.LinkMarks
import com.linkdeck.app.ui.theme.DeckColors

/** 깃발 색(빨강·파랑·하양 테두리). 1.7.0 팔레트. */
val FlagRed = Color(0xFFEA4335)
val FlagBlue = Color(0xFF1A73E8)
val FlagWhiteBorder = Color(0xFF9AA0A6)

/**
 * 깃발 하나를 그린다.
 * 하양은 흰 카드 위에서도 보이도록 회색 테두리를 뒤에 살짝 깔고 흰 깃발을 얹는다.
 */
@Composable
fun FlagGlyph(flag: LinkFlag, size: Dp, modifier: Modifier = Modifier) {
    when (flag) {
        LinkFlag.NONE -> Icon(
            imageVector = Icons.Rounded.OutlinedFlag,
            contentDescription = "깃발 없음",
            modifier = modifier.size(size),
            tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
        )
        LinkFlag.RED -> Icon(
            imageVector = Icons.Rounded.Flag,
            contentDescription = "빨간 깃발",
            modifier = modifier.size(size),
            tint = FlagRed,
        )
        LinkFlag.BLUE -> Icon(
            imageVector = Icons.Rounded.Flag,
            contentDescription = "파란 깃발",
            modifier = modifier.size(size),
            tint = FlagBlue,
        )
        LinkFlag.WHITE -> Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Flag,
                contentDescription = null,
                modifier = Modifier.size(size),
                tint = FlagWhiteBorder,
            )
            Icon(
                imageVector = Icons.Rounded.Flag,
                contentDescription = "하얀 깃발",
                modifier = Modifier.size(size * 0.74f),
                tint = Color.White,
            )
        }
    }
}

/**
 * 목록·격자 한 줄의 별점·깃발 표시 겸 빠른 선택 버튼.
 *
 * 별점이 있으면 `★4`(금색), 깃발이 있으면 그 색의 깃발 아이콘을 보여준다.
 * 둘 다 없으면 아주 옅은 별 테두리 하나만 남겨, 예전 ★ 버튼과 같은 자리를 쓰면서도 눈에 띄지 않는다.
 * 누르면 [LinkMarkMenu] 가 열린다.
 */
@Composable
fun LinkMarkTrigger(link: Link, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (link.rating > 0 || link.flag.isSet) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (link.rating > 0) {
                    Text(
                        text = LinkMarks.badge(link.rating),
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeckColors.Star,
                    )
                }
                if (link.flag.isSet) {
                    if (link.rating > 0) Spacer(Modifier.width(2.dp))
                    FlagGlyph(flag = link.flag, size = 12.dp)
                }
            }
        } else {
            Icon(
                imageVector = Icons.Rounded.StarBorder,
                contentDescription = "별점 · 깃발",
                modifier = Modifier.size(14.dp),
                tint = muted.copy(alpha = 0.6f),
            )
        }
    }
}

/** 별점·깃발 빠른 선택 팝업. 별을 한 번 더 누르면 그 별점이 지워진다(0점). */
@Composable
fun LinkMarkMenu(
    expanded: Boolean,
    rating: Int,
    flag: LinkFlag,
    onDismiss: () -> Unit,
    onRating: (Int) -> Unit,
    onFlag: (LinkFlag) -> Unit,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(248.dp)
                .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "별점",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = muted,
                    modifier = Modifier.weight(1f),
                )
                if (rating > 0) {
                    TextButton(
                        onClick = {
                            onRating(0)
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier.height(26.dp),
                    ) {
                        Text("없음", fontSize = 11.sp, color = muted)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                for (n in 1..LinkMarks.MAX_RATING) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable {
                                onRating(n)
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (n <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = "별점 $n",
                            modifier = Modifier.size(24.dp),
                            tint = if (n <= rating) DeckColors.Star else muted.copy(alpha = 0.7f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "깃발",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = muted,
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LinkFlag.choices.forEach { option ->
                    FlagChoicePill(flag = option, selected = option == flag) {
                        onFlag(option)
                        onDismiss()
                    }
                }
            }
        }
    }
}

/** 깃발 선택 알약. */
@Composable
fun FlagChoicePill(flag: LinkFlag, selected: Boolean, onClick: () -> Unit) {
    val accent = when (flag) {
        LinkFlag.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
        LinkFlag.RED -> FlagRed
        LinkFlag.BLUE -> FlagBlue
        LinkFlag.WHITE -> FlagWhiteBorder
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (flag.isSet) {
                FlagGlyph(flag = flag, size = 11.dp)
                Spacer(Modifier.width(3.dp))
            }
            Text(
                text = flag.label,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 상세 창·공유 시트의 큰 선택 줄: 한 번에 누르는 `★ 1 2 3 4 5` + 깃발 4색.
 * 별을 다시 누르면 그 별점이 지워진다.
 */
@Composable
fun LinkMarkControls(
    rating: Int,
    flag: LinkFlag,
    onRating: (Int) -> Unit,
    onFlag: (LinkFlag) -> Unit,
    modifier: Modifier = Modifier,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "별점",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = muted,
                modifier = Modifier.width(30.dp),
            )
            for (n in 1..LinkMarks.MAX_RATING) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onRating(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (n <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (n <= rating) "별점 $n (다시 누르면 없음)" else "별점 $n",
                        modifier = Modifier.size(23.dp),
                        tint = if (n <= rating) DeckColors.Star else muted.copy(alpha = 0.55f),
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (rating > 0) "${rating}/5" else "없음",
                fontSize = 11.sp,
                color = if (rating > 0) DeckColors.Star else muted,
                fontWeight = if (rating > 0) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "깃발",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = muted,
                modifier = Modifier.width(30.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LinkFlag.choices.forEach { option ->
                    FlagChoicePill(flag = option, selected = option == flag) { onFlag(option) }
                }
            }
        }
    }
}

/** 별점만 작게 보여주는 배지(`★4`). 없으면 그리지 않는다. */
@Composable
fun RatingBadge(rating: Int, modifier: Modifier = Modifier) {
    if (rating <= 0) return
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = DeckColors.Star.copy(alpha = 0.14f),
    ) {
        Text(
            text = LinkMarks.badge(rating),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
            fontSize = 9.5.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            color = DeckColors.Star,
        )
    }
}
