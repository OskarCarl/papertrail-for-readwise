package app.papertrail.reader.data

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

/** Converts ISO-8601 values at the cache boundary; null and malformed values become null. */
fun String?.toEpochMillis(): Long? = this?.let { value ->
  try {
    Instant.parse(value).toEpochMilli()
  } catch (_: DateTimeParseException) {
    try {
      OffsetDateTime.parse(value).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
      null
    }
  }
}

fun Long?.toIsoTimestamp(): String? = this?.let { Instant.ofEpochMilli(it).toString() }
