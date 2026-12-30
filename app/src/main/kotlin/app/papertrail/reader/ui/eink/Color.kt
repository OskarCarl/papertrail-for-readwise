package app.papertrail.reader.ui.eink

import androidx.compose.ui.graphics.Color

// E-ink optimized palette (ADR-0012): pure black on pure white. ADR-0037
// permits disabled switch graphics and ADR-0038 permits disabled segmented
// labels, checkmarks, and strokes to share this single light gray.

val EinkBlack = Color(0xFF000000)
val EinkWhite = Color(0xFFFFFFFF)
val EinkAccent = Color(0xFF000000) // monochrome accent — black for links/buttons
internal val EinkDisabledContent = EinkBlack.copy(alpha = 0.33f)
