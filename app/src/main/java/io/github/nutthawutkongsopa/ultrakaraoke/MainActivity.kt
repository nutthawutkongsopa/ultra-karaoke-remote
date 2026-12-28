package io.github.nutthawutkongsopa.ultrakaraoke

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/** The player's colors (src/theme.rs). Always dark, as the player is: it is used in a dim room. */
val Navy = Color(0xFF0A0E2C)
val Navy2 = Color(0xFF121840)
val Navy3 = Color(0xFF1E2658)
/** The player's own `LINE`: edges of strips. `Line` is lighter, for thin outlines on a phone. */
val Edge = Color(0xFF343E78)
val Rail = Color(0xFF06091E)
val Line = Color(0xFF6C78B4)
val Accent = Color(0xFF468CFF)
val Gold = Color(0xFFFFCD46)
val Muted = Color(0xFFA0A8CD)
val Danger = Color(0xFFFF6E64)

private val colors = darkColorScheme(
    primary = Gold, onPrimary = Navy, primaryContainer = Navy3, onPrimaryContainer = Gold,
    secondary = Accent, onSecondary = Navy, secondaryContainer = Color(0xFF2F5FB8), onSecondaryContainer = Color.White,
    background = Navy, onBackground = Color(0xFFE2E6F5), surface = Navy, onSurface = Color(0xFFE2E6F5),
    surfaceVariant = Navy3, onSurfaceVariant = Muted, surfaceContainerLowest = Navy, surfaceContainerLow = Navy2,
    surfaceContainer = Navy2, surfaceContainerHigh = Navy2, surfaceContainerHighest = Navy3,
    inverseSurface = Navy3, inverseOnSurface = Color(0xFFE2E6F5), inversePrimary = Gold, // snackbar
    outline = Line, outlineVariant = Navy3, error = Danger, onError = Navy,
)

class MainActivity : ComponentActivity() {
    private val model by viewModels<RemoteModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            MaterialTheme(colors) {
                Surface { if (model.paired && model.status !in listOf(Status.Denied, Status.Mismatch)) MainScreen(model) else ConnectScreen(model) }
                UpdateDialog(model)
            }
        }
    }

    // connected only while on screen
    override fun onStart() {
        super.onStart()
        if (model.paired && model.status == Status.Off) model.connect()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) model.disconnect()
    }
}
