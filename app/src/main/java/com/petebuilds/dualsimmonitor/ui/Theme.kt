package com.petebuilds.dualsimmonitor.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.petebuilds.dualsimmonitor.model.CarrierKind

/** Identity colours are fixed (not Material You) so Fi is always blue and AT&T always green. */
object CarrierColors {
    private val fiLight = Color(0xFF1A62D6)
    private val fiDark = Color(0xFF8AB4F8)
    private val attLight = Color(0xFF1B7F3B)
    private val attDark = Color(0xFF81C995)

    @Composable
    fun accent(kind: CarrierKind): Color {
        val dark = isSystemInDarkTheme()
        return when (kind) {
            CarrierKind.GOOGLE_FI -> if (dark) fiDark else fiLight
            CarrierKind.ATT -> if (dark) attDark else attLight
            CarrierKind.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    }
}

@Composable
fun DualSimTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    // minSdk is 34, so Material You dynamic colour is always available.
    val context = LocalContext.current
    val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    MaterialTheme(colorScheme = scheme, content = content)
}
