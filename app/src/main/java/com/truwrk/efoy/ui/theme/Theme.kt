package com.truwrk.efoy.ui.theme

import android.app.Activity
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

private val DarkColorScheme = darkColorScheme(
    primary = Navy80,
    onPrimary = Navy20,
    primaryContainer = Navy40,
    onPrimaryContainer = Color.White,
    secondary = NavyGrey80,
    onSecondary = NavyGrey20,
    secondaryContainer = NavyGrey30,
    onSecondaryContainer = NavyGrey90,
    tertiary = NavyPink80,
    onTertiary = NavyPink40,
    tertiaryContainer = NavyPink40,
    onTertiaryContainer = NavyPink80,
    background = Color(0xFF1C1B1F),
    surface = Color(0xFF1C1B1F),
    onSurface = Color(0xFFE3E2E6),
    onSurfaceVariant = Color(0xFFC4C7D0),
    outline = Color(0xFF8E9099)
)

private val LightColorScheme = lightColorScheme(
    primary = Navy40,
    onPrimary = Color.White,
    primaryContainer = Navy40,
    onPrimaryContainer = Color.White,
    secondary = NavyGrey20,
    onSecondary = Color.White,
    secondaryContainer = NavyGrey90,
    onSecondaryContainer = NavyGrey10,
    tertiary = NavyPink40,
    onTertiary = Color.White,
    tertiaryContainer = NavyPink80,
    onTertiaryContainer = NavyPink40,
    background = Color(0xFFFBFCFE),
    surface = Color(0xFFFBFCFE),
    onSurface = Color(0xFF1C1B1F),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E)
)

@Composable
fun EfoyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
