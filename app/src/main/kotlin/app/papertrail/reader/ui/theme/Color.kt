package app.papertrail.reader.ui.theme

import androidx.compose.ui.graphics.Color

// E-ink optimized palette (ADR-0012): pure black on pure white, no grays,
// no subtle shades. One accent color for links/buttons.

val EinkBlack = Color(0xFF000000)
val EinkWhite = Color(0xFFFFFFFF)
val EinkAccent = Color(0xFF000000) // monochrome accent — black for links/buttons
