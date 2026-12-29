package app.papertrail.reader.ui.main

import app.papertrail.reader.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingProgressIndicatorTest {

  @Test
  fun unopenedArticlesUseEmptyIcon() {
    assertEquals(R.drawable.clock_loader_0, clockLoaderIcon(0.0))
    assertEquals(R.drawable.clock_loader_0, clockLoaderIcon(-0.1))
  }

  @Test
  fun progressSelectsGraduallyFillingIcons() {
    val expectations = listOf(
      0.01 to R.drawable.clock_loader_10,
      0.15 to R.drawable.clock_loader_20,
      0.30 to R.drawable.clock_loader_40,
      0.50 to R.drawable.clock_loader_60,
      0.70 to R.drawable.clock_loader_80,
      0.85 to R.drawable.clock_loader_90,
      0.95 to R.drawable.clock_loader_100,
      1.0 to R.drawable.clock_loader_100,
    )

    expectations.forEach { (progress, expectedIcon) ->
      assertEquals(expectedIcon, clockLoaderIcon(progress))
    }
  }

  @Test
  fun progressAboveFullUsesFullIcon() {
    assertEquals(R.drawable.clock_loader_100, clockLoaderIcon(1.5))
  }
}
