package com.studywithai.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Deep indigo (focus) with a teal accent (progress). Chosen to stay legible under
 * long reading sessions and to keep quiz feedback colours — green/amber/red — distinct
 * from the brand colours, so "correct" never reads as "just another button".
 */
private val Indigo = Color(0xFF3D5AFE)
private val IndigoDark = Color(0xFF9FB0FF)
private val Teal = Color(0xFF00897B)
private val TealDark = Color(0xFF6FD9C8)
private val Ink = Color(0xFF12263F)

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FF),
    onPrimaryContainer = Color(0xFF00105C),
    secondary = Teal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB8F1E7),
    onSecondaryContainer = Color(0xFF00201C),
    background = Color(0xFFFBFBFE),
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE6E8F2),
    onSurfaceVariant = Color(0xFF454A5B),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = IndigoDark,
    onPrimary = Color(0xFF001A76),
    primaryContainer = Color(0xFF2438A8),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = TealDark,
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF005046),
    onSecondaryContainer = Color(0xFFB8F1E7),
    background = Color(0xFF11131A),
    onBackground = Color(0xFFE3E2E9),
    surface = Color(0xFF11131A),
    onSurface = Color(0xFFE3E2E9),
    surfaceVariant = Color(0xFF44464F),
    onSurfaceVariant = Color(0xFFC5C6D0),
    error = Color(0xFFFFB4AB)
)

/** Semantic colours for marking, kept out of the M3 scheme so they never get themed away. */
object MarkColors {
    val correct = Color(0xFF2E7D32)
    val correctContainer = Color(0x332E7D32)
    val partial = Color(0xFFE8830C)
    val partialContainer = Color(0x33E8830C)
    val wrong = Color(0xFFC62828)
    val wrongContainer = Color(0x33C62828)
}

@Composable
fun StudyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colors,
        typography = StudyTypography,
        content = content
    )
}
