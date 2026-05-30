package dev.picon.mobile.ondevice.kataribenano.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ArcaneColorScheme: ColorScheme = darkColorScheme(
    background = Color(0xFF131313),
    surface = Color(0xFF131313),
    surfaceDim = Color(0xFF0E0E0E),
    surfaceBright = Color(0xFF3A3939),
    surfaceContainerLowest = Color(0xFF0E0E0E),
    surfaceContainerLow = Color(0xFF1C1B1B),
    surfaceContainer = Color(0xFF201F1F),
    surfaceContainerHigh = Color(0xFF2A2A2A),
    surfaceContainerHighest = Color(0xFF353534),
    surfaceVariant = Color(0xFF353534),
    primary = Color(0xFFEBFFE2),
    primaryContainer = Color(0xFF00FF41),
    secondary = Color(0xFFFFD393),
    secondaryContainer = Color(0xFFFDAF00),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    outline = Color(0xFF84967E),
    outlineVariant = Color(0xFF3B4B37),
    onBackground = Color(0xFFE5E2E1),
    onSurface = Color(0xFFE5E2E1),
    onSurfaceVariant = Color(0xFFB9CCB2),
    onPrimary = Color(0xFF0E0E0E),
    onPrimaryContainer = Color(0xFF05210A),
    onSecondary = Color(0xFF1B150A),
    onSecondaryContainer = Color(0xFF201000),
    onError = Color(0xFF380001),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val ArcaneTypography: Typography by lazy {
    val o = platformTypographyOffsetSp
    Typography(
        displayMedium = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = (28f + o).sp,
            lineHeight = 32.sp,
            letterSpacing = 1.2.sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f + o).sp,
            lineHeight = 26.sp,
            letterSpacing = 0.8.sp,
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f + o).sp,
            lineHeight = 24.sp,
            letterSpacing = 0.6.sp,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = (15f + o).sp,
            lineHeight = 22.sp,
            letterSpacing = 0.5.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = (15f + o).sp,
            lineHeight = 24.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = (14f + o).sp,
            lineHeight = 22.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = (12f + o).sp,
            lineHeight = 16.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = (13f + o).sp,
            lineHeight = 18.sp,
            letterSpacing = 0.8.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
            fontSize = (12f + o).sp,
            lineHeight = 16.sp,
            letterSpacing = 1.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = (11f + o).sp,
            lineHeight = 14.sp,
            letterSpacing = 1.sp,
        ),
    )
}

private val ArcaneShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(2.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(2.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(2.dp),
)

@Immutable
data class ArcaneSpacing(
    val xSmall: androidx.compose.ui.unit.Dp = 4.dp,
    val small: androidx.compose.ui.unit.Dp = 8.dp,
    val medium: androidx.compose.ui.unit.Dp = 12.dp,
    val large: androidx.compose.ui.unit.Dp = 16.dp,
    val xLarge: androidx.compose.ui.unit.Dp = 24.dp,
    val xxLarge: androidx.compose.ui.unit.Dp = 32.dp,
)

val LocalArcaneSpacing = staticCompositionLocalOf { ArcaneSpacing() }

object ArcaneTheme {
    val spacing: ArcaneSpacing
        @Composable get() = LocalArcaneSpacing.current
}

@Composable
fun ArcaneConsoleTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (useDarkTheme) ArcaneColorScheme else ArcaneColorScheme,
        typography = ArcaneTypography,
        shapes = ArcaneShapes,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalArcaneSpacing provides ArcaneSpacing(),
            content = content,
        )
    }
}
