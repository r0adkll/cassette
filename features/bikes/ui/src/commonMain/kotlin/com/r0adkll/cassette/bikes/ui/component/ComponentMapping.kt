package com.r0adkll.cassette.bikes.ui.component

import com.r0adkll.cassette.bikes.api.ComponentDetail
import com.r0adkll.cassette.bikes.summary.ago
import com.r0adkll.cassette.bikes.summary.tone
import com.r0adkll.cassette.bikes.ui.rides.actuationNoun
import com.r0adkll.cassette.bikes.ui.rides.label
import com.r0adkll.cassette.bikes.ui.rides.local
import com.r0adkll.cassette.bikes.ui.rides.plural
import com.r0adkll.cassette.bikes.ui.rides.thousands
import com.r0adkll.cassette.common.compose.components.ChartPoint
import com.r0adkll.cassette.common.compose.theme.StatusTone
import com.r0adkll.cassette.core.ReadMethod
import com.r0adkll.cassette.core.charges
import com.r0adkll.cassette.core.isEstimate
import com.r0adkll.cassette.core.isStale
import com.r0adkll.cassette.core.level
import com.r0adkll.cassette.core.status
import com.r0adkll.cassette.core.valueText
import com.r0adkll.cassette.protocol.PACK_MIN_MILLIVOLTS
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus

internal fun ComponentDetail.toModel(
  range: HistoryRange,
  now: Instant,
  zone: TimeZone = TimeZone.currentSystemDefault(),
): ComponentDetailModel {
  val reading = latest
  val stale = reading != null && isStale(reading.at, now)
  val tone =
    when {
      reading == null -> StatusTone.Unknown
      stale -> StatusTone.Stale
      else -> reading.status.tone
    }
  val lastCharge = charges(history).lastOrNull()
  val coinCell = reading?.millivolts?.let { it < PACK_MIN_MILLIVOLTS } == true
  val noun = component.kind.actuationNoun
  val countIn = { from: Instant ->
    sessions.filter { it.startedAt >= from }.sumOf { it.actuations[component.id]?.count ?: 0L }
  }
  val rangeStart = now - range.days.days
  val rides = sessions.filter { it.isRide && it.endedAt >= rangeStart }
  val chart = chart(range, now, zone)
  val chargeText =
    when {
      lastCharge != null ->
        "${if (coinCell) "Battery replaced" else "Charged"} ${ago(now - lastCharge.at)}" +
          (if (countsActuations) " · ${thousands(countIn(lastCharge.at))} $noun since." else "")
      history.size < 2 -> "History builds as Cassette hears the bike."
      else ->
        "No ${if (coinCell) "battery change" else "charge"} in " +
          if (range == HistoryRange.Year) "the last year" else "the last ${range.span}"
    }
  return ComponentDetailModel(
    bikeName = bike.name,
    name = component.kind.label,
    // Estimates keep their ≈ everywhere (decision 0003).
    value = reading?.valueText() ?: "—",
    headline =
      when (tone) {
        StatusTone.Good -> "Good."
        StatusTone.Low -> "Low."
        StatusTone.Critical -> "Charge now."
        StatusTone.Stale -> "Old reading."
        StatusTone.Unknown -> "No reading yet."
      },
    source =
      when {
        reading == null -> "Wake the bike and refresh to read it"
        reading.isEstimate -> "Estimated from voltage, ${ago(now - reading.at)}"
        reading.method == ReadMethod.Hub -> "Reported by the hub, ${ago(now - reading.at)}"
        else -> "Reported by the ${component.kind.label.lowercase()}, ${ago(now - reading.at)}"
      },
    level = reading?.level ?: 0f,
    tone = tone,
    stats =
      listOf(
        Stat("Voltage", reading?.millivolts?.let { volts(it) } ?: "—"),
        // Only a count that moves is real: controllers send 0, some parts a fixed figure
        // (decision 0030).
        Stat(
          noun.replaceFirstChar { it.uppercase() },
          component.actuations?.takeIf { countsActuations }?.let(::thousands) ?: "—",
          detail =
            "+${thousands(countIn(rangeStart))} in ${range.span}".takeIf { countsActuations },
        ),
        Stat("Firmware", component.firmware ?: "—"),
        Stat("Model", component.modelId?.toString() ?: "—"),
        Stat("Serial", component.serial?.toString() ?: component.key),
        Stat("Last read", reading?.let { ago(now - it.at).removeSuffix(" ago") } ?: "—"),
      ),
    range = range,
    chart = chart,
    chartCaption = chargeText,
    chartNote =
      if (sessions.isEmpty()) null
      else
        buildString {
          append("${plural(rides.size, "ride")} in ${range.span}.")
          val bars =
            "Bars are ${if (range == HistoryRange.Month) "daily" else "weekly"} $noun"
              .takeIf { countsActuations }
          val shading = range == HistoryRange.Month && rides.isNotEmpty()
          when {
            bars != null && shading -> append(" $bars; shading marks each ride.")
            bars != null -> append(" $bars.")
            shading -> append(" Shading marks each ride.")
          }
        },
    countNote =
      component.actuations
        ?.takeIf { it > 0 && !countsActuations }
        ?.let {
          "No ${noun.dropLast(1)} chart: this ${component.kind.label.lowercase()}'s count has " +
            "stayed at ${thousands(it)} since Cassette started keeping it, so it doesn't seem " +
            "to count its $noun. It gets a chart once the count moves."
        },
  )
}

/** "30 days", "90 days", "a year". */
private val HistoryRange.span: String
  get() = if (this == HistoryRange.Year) "a year" else "$days days"

/** The time-axis chart: battery, rides shaded at 30 days, and the component's counts as bars. */
private fun ComponentDetail.chart(
  range: HistoryRange,
  now: Instant,
  zone: TimeZone,
): ComponentChartModel {
  val start = now - range.days.days
  val total = (now - start).inWholeMilliseconds.toFloat()
  fun x(at: Instant) = ((at - start).inWholeMilliseconds / total).coerceIn(0f, 1f)
  val today = now.local(zone).date
  val daily = range == HistoryRange.Month
  val bucketDays = if (daily) 1 else 7
  val buckets = (range.days + bucketDays - 1) / bucketDays
  // Bucket 0 is the oldest; the last ends today.
  val firstDay = today.minus(DatePeriod(days = buckets * bucketDays - 1))
  val counts = LongArray(buckets)
  if (countsActuations)
    for (session in sessions) {
      val count = session.actuations[component.id]?.count ?: continue
      val index = firstDay.daysUntil(session.startedAt.local(zone).date) / bucketDays
      if (index in 0 until buckets) counts[index] += count
    }
  val most = counts.maxOrNull() ?: 0L
  return ComponentChartModel(
    points =
      history
        .filter { (it.millivolts != null || it.percent != null) && it.at >= start }
        .map { ChartPoint(x(it.at), it.level) },
    bands =
      if (daily)
        sessions
          .filter { it.isRide }
          .map { x(it.startedAt)..x(it.endedAt) }
          .filter {
            it.endInclusive > 0f
          }
      else emptyList(),
    bars = counts.map { if (most > 0) it.toFloat() / most else 0f }.takeIf { countsActuations },
    barsLabel =
      if (!countsActuations) null
      else if (most == 0L) "None in ${range.span}"
      else "Most ${thousands(most)} a ${if (daily) "day" else "week"}",
    axis = listOf(firstDay.short(), firstDay.plusDays(buckets * bucketDays / 2).short(), "Today"),
    legend =
      component.kind.actuationNoun.replaceFirstChar { it.uppercase() }.takeIf { countsActuations },
  )
}

private fun LocalDate.short(): String = "$day ${month.label.take(3)}"

private fun LocalDate.plusDays(days: Int): LocalDate =
  kotlinx.datetime.LocalDate.fromEpochDays(toEpochDays() + days)

private fun volts(millivolts: Int): String {
  val hundredths = (millivolts / 10.0).roundToInt()
  return "${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')} V"
}
