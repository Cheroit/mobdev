package io.github.mobdev

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E3A5F),
    onPrimary = Color.White,
    secondary = Color(0xFF2E7D6B),
    onSecondary = Color.White,
    background = Color(0xFFF2F5F7),
    onBackground = Color(0xFF17212B),
    surface = Color.White,
    onSurface = Color(0xFF17212B),
    surfaceVariant = Color(0xFFDCE6EC),
    onSurfaceVariant = Color(0xFF263540),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CB5FF),
    onPrimary = Color(0xFF08213A),
    secondary = Color(0xFF73D5BE),
    onSecondary = Color(0xFF06372E),
    background = Color(0xFF10151B),
    onBackground = Color(0xFFE4EDF3),
    surface = Color(0xFF18212B),
    onSurface = Color(0xFFE4EDF3),
    surfaceVariant = Color(0xFF243240),
    onSurfaceVariant = Color(0xFFC9D5DE),
)

@Composable
fun ContactsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
