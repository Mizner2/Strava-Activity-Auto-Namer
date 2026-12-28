// app/src/main/java/com/example/stravaautonamer/ui/theme/Theme.kt
package com.example.stravaautonamer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFFFF8A50))
    } else {
        lightColorScheme(primary = Color(0xFFD84A05))
    }
    MaterialTheme(colorScheme = colors, content = content)
}
