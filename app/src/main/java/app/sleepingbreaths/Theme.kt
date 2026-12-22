package app.sleepingbreaths

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Counting happens beside a sleeping animal, often in the dark, so that screen is always this. */
object Night {
    val sky = Color(0xFF0B1326)
    val ring = Color(0xFF1C2A4A)
    val glow = Color(0xFF8FB0F5)
    val text = Color(0xFFE8EDF8)
    val quiet = Color(0xFFA3B1CE)
}

private val day = lightColorScheme(
    primary = Color(0xFF2F4F93), onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E3FA), onPrimaryContainer = Color(0xFF152B5C),
    secondaryContainer = Color(0xFFD9E3FA), onSecondaryContainer = Color(0xFF152B5C),
    background = Color(0xFFF3F5FA), onBackground = Color(0xFF16213A),
    surface = Color(0xFFF3F5FA), onSurface = Color(0xFF16213A), onSurfaceVariant = Color(0xFF54607A),
    surfaceContainerLowest = Color.White, surfaceContainer = Color.White, surfaceContainerHigh = Color.White,
    outline = Color(0xFF7B87A1), outlineVariant = Color(0xFFD5DBE8),
    error = Color(0xFFA93A22), onError = Color.White, errorContainer = Color(0xFFFBE5DF), onErrorContainer = Color(0xFF5C1B0D),
)

private val dark = darkColorScheme(
    primary = Night.glow, onPrimary = Color(0xFF0D1D42),
    primaryContainer = Color(0xFF263A68), onPrimaryContainer = Color(0xFFDCE6FC),
    secondaryContainer = Color(0xFF263A68), onSecondaryContainer = Color(0xFFDCE6FC),
    background = Night.sky, onBackground = Night.text,
    surface = Night.sky, onSurface = Night.text, onSurfaceVariant = Night.quiet,
    surfaceContainerLowest = Color(0xFF152038), surfaceContainer = Color(0xFF152038), surfaceContainerHigh = Color(0xFF1B2744),
    outline = Color(0xFF7887A8), outlineVariant = Color(0xFF2B3857),
    error = Color(0xFFFF9D80), onError = Color(0xFF4A1204), errorContainer = Color(0xFF3B1F20), onErrorContainer = Color(0xFFFFDBD0),
)

/** No letter spacing: it loosens Latin text and pulls joined scripts such as Arabic and Hindi apart. */
private val type = Typography().run {
    fun TextStyle.even() = copy(letterSpacing = 0.sp)
    copy(
        headlineMedium = headlineMedium.even().copy(fontWeight = FontWeight.Medium), headlineSmall = headlineSmall.even().copy(fontWeight = FontWeight.Medium),
        titleLarge = titleLarge.even(), titleMedium = titleMedium.even(), titleSmall = titleSmall.even(),
        bodyLarge = bodyLarge.even(), bodyMedium = bodyMedium.even(), bodySmall = bodySmall.even(),
        labelLarge = labelLarge.even(), labelMedium = labelMedium.even(), labelSmall = labelSmall.even(),
    )
}

@Composable
fun AppTheme(night: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (night || isSystemInDarkTheme()) dark else day, typography = type, content = content)
