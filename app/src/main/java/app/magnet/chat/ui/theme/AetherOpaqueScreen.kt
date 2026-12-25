package app.magnet.chat.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

/** Full-screen destinations never sample the underlying conversation or its wallpaper. */
@Composable
internal fun AetherOpaqueScreen(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val glass = LocalAetherGlass.current
    val surface = (if (glass.mode == AetherGlassMode.OFF) colors.surface else glass.surface).copy(alpha = 1f)
    CompositionLocalProvider(
        LocalAetherGlass provides glass.copy(mode = AetherGlassMode.OFF, surface = surface),
        LocalAetherGlassBackdrop provides null,
        LocalAetherGlassChromeBackdrop provides null,
        LocalAetherGlassOverlayBackdrop provides null,
        LocalAetherGlassScene provides null,
        LocalAetherGlassCaptureActive provides false,
        LocalAetherCanvasVisible provides false,
    ) {
        MaterialTheme(colorScheme = colors.copy(surface = surface, background = surface), content = content)
    }
}
