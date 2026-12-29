package app.papertrail.reader.data

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArticleTimestampTest {

  @Test
  fun nullAndMalformedValuesBecomeNull() {
    assertNull(null.toEpochMillis())
    assertNull("".toEpochMillis())
    assertNull("not-a-timestamp".toEpochMillis())
  }

  @Test
  fun instantAndOffsetValuesUseTheSameEpochRepresentation() {
    val expected = Instant.parse("2026-12-20T08:00:00Z").toEpochMilli()

    assertEquals(expected, "2026-12-20T08:00:00Z".toEpochMillis())
    assertEquals(expected, "2026-12-20T09:00:00+01:00".toEpochMillis())
  }
}
