package com.r0adkll.cassette.bikes.ui.rides

import com.r0adkll.cassette.core.BikeSession
import com.r0adkll.cassette.core.Component
import com.r0adkll.cassette.core.ComponentId
import com.r0adkll.cassette.core.RIDE_MIN_ACTUATIONS
import com.r0adkll.cassette.protocol.ComponentKind
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** "46 min", "2 h", "2 h 34"; totals run on ("11 h 03"). */
internal fun Duration.rideLength(): String {
  val minutes = inWholeMinutes
  return when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0L -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')}"
  }
}

/** Named by when it started, since there's nothing better to name it by. */
internal fun rideName(start: LocalDateTime): String =
  when (start.hour) {
    in 5..11 -> "Morning ride"
    in 12..16 -> "Afternoon ride"
    in 17..20 -> "Evening ride"
    else -> "Night ride"
  }

/** "07:58". */
internal fun LocalDateTime.clock(): String =
  "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

internal fun Instant.local(zone: TimeZone): LocalDateTime = toLocalDateTime(zone)

internal val Month.label: String
  get() = name.lowercase().replaceFirstChar { it.uppercase() }

internal val DayOfWeek.label: String
  get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** "Saturday 12 December", with the year when it isn't [thisYear]'s. */
internal fun LocalDateTime.longDate(thisYear: Int): String =
  "${dayOfWeek.label} $day ${month.label}" + if (year != thisYear) " $year" else ""

/** 12324 → "12,324". */
internal fun thousands(value: Long): String {
  val digits = kotlin.math.abs(value).toString().reversed().chunked(3).joinToString(",").reversed()
  return if (value < 0) "-$digits" else digits
}

/** What a component's count counts: a dropper's drops, everything else's shifts. */
internal val ComponentKind.actuationNoun: String
  get() = if (this == ComponentKind.DROPPER_POST) "drops" else "shifts"

/** "1 ride", "8 rides". */
internal fun plural(count: Int, one: String, many: String = "${one}s"): String =
  "$count ${if (count == 1) one else many}"

/**
 * A session's counts split into shifts and drops, by what each component counts. Settled is false
 * while any count is a floor.
 */
internal data class Actuations(val shifts: Long, val drops: Long, val settled: Boolean) {
  val any: Boolean
    get() = shifts > 0 || drops > 0

  /** "612 shifts", "at least 212 shifts", "177 shifts · 21 drops"; null when nothing counted. */
  fun text(soFar: Boolean = false): String? {
    val parts = buildList {
      if (shifts > 0) add("${thousands(shifts)} shifts")
      if (drops > 0) add("${thousands(drops)} drops")
    }
    if (parts.isEmpty()) return null
    val prefix = if (settled) "" else "at least "
    val suffix = if (!settled && soFar) " so far" else ""
    return prefix + parts.joinToString(" · ") + suffix
  }
}

internal fun BikeSession.actuationsBy(components: Map<ComponentId, Component>): Actuations {
  var shifts = 0L
  var drops = 0L
  for ((id, count) in actuations) {
    if (components[id]?.kind == ComponentKind.DROPPER_POST) drops += count.count
    else shifts += count.count
  }
  return Actuations(shifts, drops, settled)
}

/** The ⚡ marker only where pedalling is why it counted (decision 0030): too few shifts alone. */
internal val BikeSession.pedalledIsWhy: Boolean
  get() = stretch.pedalled && totalActuations < RIDE_MIN_ACTUATIONS
