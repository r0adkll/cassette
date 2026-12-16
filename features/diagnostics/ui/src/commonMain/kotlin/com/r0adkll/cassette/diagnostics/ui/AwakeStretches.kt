package com.r0adkll.cassette.diagnostics.ui

import com.r0adkll.cassette.core.BikeSession
import com.r0adkll.cassette.core.RIDE_MIN_DURATION
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** One awake stretch in Diagnostics (decision 0030): its verdict and the raw figures behind it. */
data class StretchRow(val id: Long, val title: String, val subtitle: String)

/** Newest first, with why each is or isn't a ride. */
internal fun List<BikeSession>.toStretchRows(now: Instant, zone: TimeZone): List<StretchRow> =
  reversed().map { session ->
    val start = session.startedAt.toLocalDateTime(zone)
    val clock = { at: Instant ->
      at.toLocalDateTime(zone).let {
        "${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}"
      }
    }
    val title =
      when {
        session.isOngoing(now) -> "Awake now"
        session.isRide -> "Ride"
        session.duration < RIDE_MIN_DURATION -> "Not a ride: too short"
        else -> "Not a ride: no shifts or pedalling"
      }
    val counts =
      if (session.actuations.isEmpty()) "no count read"
      else
        session.actuations.values.sumOf { it.count }.toString() +
          (if (session.settled) "" else "+") +
          " actuations"
    StretchRow(
      id = session.stretch.id.value,
      title = title,
      subtitle =
        listOfNotNull(
            "${start.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} " +
              "${start.day} ${start.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} " +
              "${clock(session.startedAt)}–${clock(session.stretch.lastHeardAt)} heard",
            session.duration.short(),
            counts,
            "pedalled".takeIf { session.stretch.pedalled },
            session.stretch.longestQuiet
              .takeIf { it >= 1.minutes }
              ?.let { "quiet ${it.inWholeMinutes} min" },
          )
          .joinToString(" · "),
    )
  }

private fun Duration.short(): String =
  if (inWholeMinutes < 60) "${inWholeMinutes} min"
  else "${inWholeHours} h ${(inWholeMinutes % 60).toString().padStart(2, '0')}"
