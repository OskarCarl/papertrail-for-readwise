package app.papertrail.reader.ui.eink

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Shared e-ink corner radius; adjust this value to experiment with different rounding. */
internal val EinkCornerRadius = 4.dp

internal val EinkControlShape = RoundedCornerShape(EinkCornerRadius)
internal val EinkExpansionPanelShape = RoundedCornerShape(8.dp)
internal val EinkFullRoundShape = RoundedCornerShape(percent = 100)
