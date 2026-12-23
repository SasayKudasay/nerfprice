package dev.ars.egsfreebies.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class EgsExtraColors(
    val free: Color,
    val freeContainer: Color,
    val onFreeContainer: Color,
    val discount: Color,
    val discountContainer: Color,
    val onDiscountContainer: Color,
    val epic: Color,
    val steam: Color,
    val gog: Color,
    val prime: Color,
    val humble: Color,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7AD3CC),
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF174B48),
    onPrimaryContainer = Color(0xFFB8E6E0),
    secondary = Color(0xFFB1CCC8),
    onSecondary = Color(0xFF1C3532),
    secondaryContainer = Color(0xFF274744),
    onSecondaryContainer = Color(0xFFCCE8E4),
    tertiary = Color(0xFFFFB86B),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF5D3A10),
    onTertiaryContainer = Color(0xFFFFDDB8),
    background = Color(0xFF0D1115),
    onBackground = Color(0xFFE2E6E8),
    surface = Color(0xFF141B21),
    onSurface = Color(0xFFE2E6E8),
    surfaceVariant = Color(0xFF1C262E),
    onSurfaceVariant = Color(0xFFA9B6BE),
    outline = Color(0xFF7C8A93),
    outlineVariant = Color(0xFF34414A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF3B1513),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B66),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB8E6E0),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF4A6360),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCE8E4),
    onSecondaryContainer = Color(0xFF061F1D),
    tertiary = Color(0xFF9A4F00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB8),
    onTertiaryContainer = Color(0xFF311B00),
    background = Color(0xFFF4F6F7),
    onBackground = Color(0xFF171C1E),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171C1E),
    surfaceVariant = Color(0xFFE6ECEE),
    onSurfaceVariant = Color(0xFF526067),
    outline = Color(0xFF7A878E),
    outlineVariant = Color(0xFFCFD8DC),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkExtraColors = EgsExtraColors(
    free = Color(0xFF8CE99A),
    freeContainer = Color(0xFF173B25),
    onFreeContainer = Color(0xFFA2F2AE),
    discount = Color(0xFFFFB86B),
    discountContainer = Color(0xFFFFB86B),
    onDiscountContainer = Color(0xFF3C2100),
    epic = Color(0xFFE6EDF3),
    steam = Color(0xFF66C0F4),
    gog = Color(0xFFB69CFF),
    prime = Color(0xFF58C7F3),
    humble = Color(0xFFFF8A7A),
)

private val LightExtraColors = EgsExtraColors(
    free = Color(0xFF167A3A),
    freeContainer = Color(0xFFD5F3DE),
    onFreeContainer = Color(0xFF0B4D24),
    discount = Color(0xFFB45309),
    discountContainer = Color(0xFFB45309),
    onDiscountContainer = Color(0xFFFFFFFF),
    epic = Color(0xFF1F2937),
    steam = Color(0xFF176B9E),
    gog = Color(0xFF6D28D9),
    prime = Color(0xFF0B7FAB),
    humble = Color(0xFFC62828),
)

val LocalEgsExtraColors = staticCompositionLocalOf { DarkExtraColors }

@Composable
fun EgsFreebiesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors
    CompositionLocalProvider(LocalEgsExtraColors provides extraColors) {
        MaterialTheme(colorScheme = colors, content = content)
    }
}
