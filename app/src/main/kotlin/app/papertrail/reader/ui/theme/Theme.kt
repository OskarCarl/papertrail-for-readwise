package app.papertrail.reader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// E-ink optimized color scheme (ADR-0012):
// - Pure black on pure white, high contrast only
// - No dark mode (causes ghosting on e-ink)
// - No dynamic colors (Material You) — monochrome only

private val EinkColorScheme = lightColorScheme(
    primary = EinkBlack,
    onPrimary = EinkWhite,
    primaryContainer = EinkWhite,
    onPrimaryContainer = EinkBlack,
    secondary = EinkBlack,
    onSecondary = EinkWhite,
    secondaryContainer = EinkWhite,
    onSecondaryContainer = EinkBlack,
    tertiary = EinkBlack,
    onTertiary = EinkWhite,
    background = EinkWhite,
    onBackground = EinkBlack,
    surface = EinkWhite,
    onSurface = EinkBlack,
    surfaceVariant = EinkWhite,
    onSurfaceVariant = EinkBlack,
    outline = EinkBlack,
    error = EinkBlack,
    onError = EinkWhite,
)

@Composable
fun PapertrailTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EinkColorScheme,
        typography = Typography,
        content = content
    )
}
