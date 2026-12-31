package app.papertrail.reader.settings

data class ReaderSettings(
  val typeface: ReaderTypeface = ReaderTypeface.LITERATA,
  val fontSizeSp: Int = 20,
  val lineSpacing: Float = 1.5f,
  val horizontalMarginsDp: Int = 32,
  val justifyText: Boolean = false,
  val textDirection: ReaderTextDirection = ReaderTextDirection.LTR,
  val showPagingButtons: Boolean = true,
  val pageTurnTapRegionsEnabled: Boolean = true,
  val pageTurnLayout: ReaderPageTurnLayout = ReaderPageTurnLayout.STANDARD,
)

enum class ReaderTypeface(val storageValue: String) {
  LITERATA("literata"),
  PIAZZOLLA("piazzolla"),
  SOURCE_SERIF_4("source_serif_4"),
  INTER("inter"),
  SOURCE_SANS_3("source_sans_3"),
  ATKINSON_HYPERLEGIBLE("atkinson_hyperlegible"),
  OPENDYSLEXIC("opendyslexic"),
  ;

  companion object {
    fun fromStorageValue(value: String?): ReaderTypeface? =
      entries.firstOrNull { it.storageValue == value }
  }
}

enum class ReaderTextDirection(val storageValue: String) {
  LTR("ltr"),
  RTL("rtl"),
  ;

  companion object {
    fun fromStorageValue(value: String?): ReaderTextDirection? =
      entries.firstOrNull { it.storageValue == value }
  }
}

enum class ReaderPageTurnLayout(val storageValue: String) {
  STANDARD("standard"),
  SWITCHED("switched"),
  ;

  companion object {
    fun fromStorageValue(value: String?): ReaderPageTurnLayout? =
      entries.firstOrNull { it.storageValue == value }
  }
}
