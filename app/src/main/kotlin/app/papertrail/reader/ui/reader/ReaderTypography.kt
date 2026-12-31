package app.papertrail.reader.ui.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.papertrail.reader.R
import app.papertrail.reader.settings.ReaderSettings
import app.papertrail.reader.settings.ReaderTextDirection
import app.papertrail.reader.settings.ReaderTypeface

@Composable
fun rememberReaderFontFamily(typeface: ReaderTypeface): FontFamily = remember(typeface) {
  when (typeface) {
    ReaderTypeface.LITERATA -> fontFamily(
      R.font.literata_regular,
      R.font.literata_bold,
      R.font.literata_italic,
      R.font.literata_bold_italic,
    )

    ReaderTypeface.PIAZZOLLA -> fontFamily(
      R.font.piazzolla_regular,
      R.font.piazzolla_bold,
      R.font.piazzolla_italic,
      R.font.piazzolla_bold_italic,
    )

    ReaderTypeface.SOURCE_SERIF_4 -> fontFamily(
      R.font.source_serif_4_regular,
      R.font.source_serif_4_bold,
      R.font.source_serif_4_italic,
      R.font.source_serif_4_bold_italic,
    )

    ReaderTypeface.INTER -> fontFamily(
      R.font.inter_regular,
      R.font.inter_bold,
      R.font.inter_italic,
      R.font.inter_bold_italic,
    )

    ReaderTypeface.SOURCE_SANS_3 -> fontFamily(
      R.font.source_sans_3_regular,
      R.font.source_sans_3_bold,
      R.font.source_sans_3_italic,
      R.font.source_sans_3_bold_italic,
    )

    ReaderTypeface.ATKINSON_HYPERLEGIBLE -> fontFamily(
      R.font.atkinson_hyperlegible_regular,
      R.font.atkinson_hyperlegible_bold,
      R.font.atkinson_hyperlegible_italic,
      R.font.atkinson_hyperlegible_bold_italic,
    )

    ReaderTypeface.OPENDYSLEXIC -> fontFamily(
      R.font.open_dyslexic_regular,
      R.font.open_dyslexic_bold,
      R.font.open_dyslexic_italic,
      R.font.open_dyslexic_bold_italic,
    )
  }
}

private fun fontFamily(regular: Int, bold: Int, italic: Int, boldItalic: Int): FontFamily =
  FontFamily(
    Font(regular, FontWeight.Normal, FontStyle.Normal),
    Font(bold, FontWeight.Bold, FontStyle.Normal),
    Font(italic, FontWeight.Normal, FontStyle.Italic),
    Font(boldItalic, FontWeight.Bold, FontStyle.Italic),
  )

internal fun readerTextStyle(
  block: ReaderBlock,
  settings: ReaderSettings,
  fontFamily: FontFamily,
): TextStyle {
  val scale = when (block.kind) {
    ReaderBlockKind.TITLE, ReaderBlockKind.HEADING_1 -> 1.6f

    ReaderBlockKind.AUTHOR -> 0.85f

    ReaderBlockKind.HEADING_2 -> 1.35f

    ReaderBlockKind.HEADING_3 -> 1.2f

    ReaderBlockKind.HEADING_4,
    ReaderBlockKind.HEADING_5,
    ReaderBlockKind.HEADING_6,
    -> 1.1f

    else -> 1.0f
  }
  val isHeading = block.kind in HEADING_KINDS || block.kind == ReaderBlockKind.TITLE
  val fontSize = settings.fontSizeSp * scale
  return TextStyle(
    fontFamily = if (block.kind == ReaderBlockKind.CODE) FontFamily.Monospace else fontFamily,
    fontWeight = if (isHeading) FontWeight.Bold else FontWeight.Normal,
    fontSize = fontSize.sp,
    letterSpacing = 0.sp,
    lineHeight = (fontSize * settings.lineSpacing).sp,
    textAlign = if (settings.justifyText && block.kind in JUSTIFIABLE_KINDS) {
      TextAlign.Justify
    } else {
      TextAlign.Start
    },
    textDirection = when (settings.textDirection) {
      ReaderTextDirection.LTR -> TextDirection.Ltr
      ReaderTextDirection.RTL -> TextDirection.Rtl
    },
  )
}

internal data class ReaderBlockMetrics(
  val spaceBefore: Dp,
  val spaceAfter: Dp,
  val horizontalInset: Dp,
  val contentPadding: Dp,
  val borderWidth: Dp,
  val startBorderOnly: Boolean,
)

internal fun readerBlockMetrics(block: ReaderBlock): ReaderBlockMetrics {
  val isHeading = block.kind in HEADING_KINDS
  return when (block.kind) {
    ReaderBlockKind.TITLE -> ReaderBlockMetrics(
      spaceBefore = 0.dp,
      spaceAfter = 4.dp,
      horizontalInset = 0.dp,
      contentPadding = 0.dp,
      borderWidth = 0.dp,
      startBorderOnly = false,
    )

    ReaderBlockKind.AUTHOR -> ReaderBlockMetrics(
      spaceBefore = 0.dp,
      spaceAfter = 24.dp,
      horizontalInset = 0.dp,
      contentPadding = 0.dp,
      borderWidth = 0.dp,
      startBorderOnly = false,
    )

    ReaderBlockKind.BLOCK_QUOTE -> ReaderBlockMetrics(
      spaceBefore = 8.dp,
      spaceAfter = 16.dp,
      horizontalInset = 0.dp,
      contentPadding = 12.dp,
      borderWidth = 2.dp,
      startBorderOnly = true,
    )

    ReaderBlockKind.CODE -> ReaderBlockMetrics(
      spaceBefore = 8.dp,
      spaceAfter = 16.dp,
      horizontalInset = 0.dp,
      contentPadding = 12.dp,
      borderWidth = 1.dp,
      startBorderOnly = false,
    )

    ReaderBlockKind.LIST_ITEM -> ReaderBlockMetrics(
      spaceBefore = 0.dp,
      spaceAfter = 8.dp,
      horizontalInset = 24.dp * block.depth,
      contentPadding = 0.dp,
      borderWidth = 0.dp,
      startBorderOnly = false,
    )

    ReaderBlockKind.IMAGE -> ReaderBlockMetrics(
      spaceBefore = 8.dp,
      spaceAfter = 16.dp,
      horizontalInset = 0.dp,
      contentPadding = 0.dp,
      borderWidth = 0.dp,
      startBorderOnly = false,
    )

    else -> ReaderBlockMetrics(
      spaceBefore = if (isHeading) 24.dp else 0.dp,
      spaceAfter = if (isHeading) 12.dp else 16.dp,
      horizontalInset = 0.dp,
      contentPadding = 0.dp,
      borderWidth = 0.dp,
      startBorderOnly = false,
    )
  }
}

internal val HEADING_KINDS = setOf(
  ReaderBlockKind.HEADING_1,
  ReaderBlockKind.HEADING_2,
  ReaderBlockKind.HEADING_3,
  ReaderBlockKind.HEADING_4,
  ReaderBlockKind.HEADING_5,
  ReaderBlockKind.HEADING_6,
)

private val JUSTIFIABLE_KINDS = setOf(
  ReaderBlockKind.PARAGRAPH,
  ReaderBlockKind.BLOCK_QUOTE,
  ReaderBlockKind.LIST_ITEM,
)
