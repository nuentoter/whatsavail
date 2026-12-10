package com.whatsavail

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun WhatsAvailTheme(
    mode: String,
    palette: String,
    content: @Composable () -> Unit
) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colors = when (palette) {
        "forest" -> Pair(Color(0xFF39745B), Color(0xFF8FC9A8))
        "sunset" -> Pair(Color(0xFFB85C38), Color(0xFFE7A66B))
        "violet" -> Pair(Color(0xFF7356A8), Color(0xFFB9A1E3))
        else -> Pair(Color(0xFF287A9B), Color(0xFF83C7E0))
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.first,
            secondary = colors.second,
            tertiary = Color(0xFFE0B66F),
            background = Color(0xFF101418),
            surface = Color(0xFF171E24),
            surfaceVariant = Color(0xFF26323B)
        )
    } else {
        lightColorScheme(
            primary = colors.first,
            secondary = colors.second,
            tertiary = Color(0xFF9A6A32),
            background = Color(0xFFF5F7F8),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFE5EDF1)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
