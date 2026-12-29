package app.papertrail.reader.ui.eink

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class EinkToastTest {

  @Test
  fun bottomGapIsHalfOfMinimumSingleLinePillHeight() {
    assertEquals(28.dp, einkToastBottomGap(singleLineTextHeight = 24.dp))
  }

  @Test
  fun bottomGapGrowsWithSingleLinePillHeight() {
    assertEquals(36.dp, einkToastBottomGap(singleLineTextHeight = 48.dp))
  }
}
