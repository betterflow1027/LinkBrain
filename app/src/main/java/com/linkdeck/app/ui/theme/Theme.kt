package com.linkdeck.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Google Discover 를 참고한 색.
 *
 * 흰 바탕(#FFFFFF) · 아주 옅은 회색 면(#F4F6F9) · 1dp 헤어라인(#E8EAED) ·
 * 본문 #1F1F1F / 보조 #5F6368 · 강조 #1A73E8 · 옅은 강조 #E8F0FE.
 * 다크 모드는 같은 역할을 어두운 값으로 옮겨 시스템 테마를 그대로 따른다.
 */
object DeckColors {
    val Accent = Color(0xFF1A73E8)
    val AccentTint = Color(0xFFE8F0FE)
    val Hairline = Color(0xFFE8EAED)
    val TextPrimary = Color(0xFF1F1F1F)
    val TextSecondary = Color(0xFF5F6368)
    val SurfaceSubtle = Color(0xFFF4F6F9)
    val Star = Color(0xFFF5A623)
}

private val LightScheme = lightColorScheme(
    primary = DeckColors.Accent,
    onPrimary = Color.White,
    primaryContainer = DeckColors.AccentTint,
    onPrimaryContainer = Color(0xFF174EA6),
    secondary = DeckColors.TextSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1F3F4),
    onSecondaryContainer = Color(0xFF202124),
    tertiary = Color(0xFF188038),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6F4EA),
    onTertiaryContainer = Color(0xFF0D652D),
    background = Color(0xFFFFFFFF),
    onBackground = DeckColors.TextPrimary,
    surface = Color(0xFFFFFFFF),
    onSurface = DeckColors.TextPrimary,
    surfaceVariant = DeckColors.SurfaceSubtle,
    onSurfaceVariant = DeckColors.TextSecondary,
    surfaceTint = DeckColors.Accent,
    outline = Color(0xFF9AA0A6),
    outlineVariant = DeckColors.Hairline,
    error = Color(0xFFD93025),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFFA50E0E),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF1F3A5F),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF9AA0A6),
    onSecondary = Color(0xFF202124),
    secondaryContainer = Color(0xFF2A2B2E),
    onSecondaryContainer = Color(0xFFE8EAED),
    tertiary = Color(0xFF81C995),
    onTertiary = Color(0xFF0D652D),
    tertiaryContainer = Color(0xFF173A24),
    onTertiaryContainer = Color(0xFFCEEAD6),
    background = Color(0xFF1F1F1F),
    onBackground = Color(0xFFE8EAED),
    surface = Color(0xFF1F1F1F),
    onSurface = Color(0xFFE8EAED),
    surfaceVariant = Color(0xFF2A2B2E),
    onSurfaceVariant = Color(0xFF9AA0A6),
    surfaceTint = Color(0xFF8AB4F8),
    outline = Color(0xFF5F6368),
    outlineVariant = Color(0xFF3C4043),
    error = Color(0xFFF28B82),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
)

/**
 * 앱 전체 테마.
 *
 * dynamicColor 는 기본으로 끈다: 기기 배경화면 색을 따라가면 Discover 팔레트(흰 바탕·파란 강조)가
 * 기기마다 달라져, 화면이 의도한 모양으로 보이지 않는다. 필요하면 인자로 켤 수 있다.
 */
@Composable
fun LinkDeckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = androidx.compose.ui.platform.LocalContext.current
            if (darkTheme) {
                androidx.compose.material3.dynamicDarkColorScheme(context)
            } else {
                androidx.compose.material3.dynamicLightColorScheme(context)
            }
        }

        darkTheme -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}
