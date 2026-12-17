package com.r0adkll.cassette.diagnostics.ui

import com.r0adkll.cassette.core.ActuationSample
import com.r0adkll.cassette.core.AwakeStretch
import com.r0adkll.cassette.core.BikeId
import com.r0adkll.cassette.core.ComponentId
import com.r0adkll.cassette.core.StretchId
import com.r0adkll.cassette.core.sessions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class AwakeStretchesTest {
  private val start = Instant.parse("2026-12-13T17:30:00Z")
  private val rd = ComponentId(1)

  @Test
  fun eachStretchSaysWhyItIsOrIsntARide() {
    fun stretch(id: Long, from: Instant, minutes: Int, pedalled: Boolean = false) =
      AwakeStretch(StretchId(id), BikeId(1), from, from + minutes.minutes, pedalled)
    val stretches =
      listOf(
        stretch(1, start, 70), // a car rack
        stretch(2, start + 24.hours, 8), // the work stand
        stretch(3, start + 48.hours, 51, pedalled = true),
      )
    val counts =
      listOf(
        ActuationSample(rd, start + 1.minutes, 100),
        ActuationSample(rd, start + 24.hours + 1.minutes, 100),
        ActuationSample(rd, start + 48.hours + 1.minutes, 146),
        ActuationSample(rd, start + 48.hours + 40.minutes, 358),
      )
    val rows =
      sessions(stretches, counts, emptyList(), setOf(rd))
        .toStretchRows(start + 72.hours, TimeZone.UTC)

    assertEquals(
      listOf("Ride", "Not a ride: too short", "Not a ride: no shifts or pedalling"),
      rows.map { it.title },
    )
    assertEquals(
      "Tue 15 Dec 17:30–18:21 heard · 46 min · 212+ actuations · pedalled",
      rows[0].subtitle,
    )
  }
}
