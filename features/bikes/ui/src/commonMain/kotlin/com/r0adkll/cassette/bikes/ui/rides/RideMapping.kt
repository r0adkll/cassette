package com.r0adkll.cassette.bikes.ui.rides

import com.r0adkll.cassette.bikes.api.SessionDetail
import com.r0adkll.cassette.bikes.summary.code
import com.r0adkll.cassette.bikes.summary.tone
import com.r0adkll.cassette.common.compose.theme.StatusTone
import com.r0adkll.cassette.core.BatteryUse
import com.r0adkll.cassette.core.BikeSession
import com.r0adkll.cassette.core.Component
import com.r0adkll.cassette.core.ComponentId
import com.r0adkll.cassette.core.JOIN_GAP
import com.r0adkll.cassette.core.RIDE_MIN_DURATION
import com.r0adkll.cassette.core.displayPercent
import com.r0adkll.cassette.core.level
import com.r0adkll.cassette.core.status
import com.r0adkll.cassette.core.valueText
import com.r0adkll.cassette.core.volts
import com.r0adkll.cassette.protocol.ComponentKind
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/** A quiet gap shorter than this is just the scan's cadence, not a stop. */
private val STOP_MIN = 2.minutes

/** The bike screen's panel from the bike's recent sessions (oldest first). */
internal fun List<BikeSession>.toPanel(
  components: Map<ComponentId, Component>,
  now: Instant,
  zone: TimeZone,
): RidesPanelModel {
  val today = now.local(zone).date
  val monthStart = LocalDate(today.year, today.month, 1)
  val monthDays = monthStart.daysUntil(monthStart.plus(DatePeriod(months = 1)))
  val rides = filter { it.isRide }
  val thisMonth = rides.filter { it.startedAt.local(zone).date >= monthStart }
  val minutesByDay = FloatArray(monthDays)
  for (ride in thisMonth) {
    val day = monthStart.daysUntil(ride.startedAt.local(zone).date)
    if (day in 0 until monthDays) minutesByDay[day] += ride.duration.inWholeMinutes.toFloat()
  }
  val longest = minutesByDay.maxOrNull()?.takeIf { it > 0f } ?: 1f
  val last = rides.lastOrNull()
  val totals = thisMonth.totals(components)
  val short = today.month.label.take(3).uppercase()
  return RidesPanelModel(
    count = "${thisMonth.size} this month",
    lastTitle =
      last?.let { "${rideName(it.startedAt.local(zone))}, ${dayWord(it.startedAt, now, zone)}" },
    lastDetail =
      last?.let { ride ->
        listOfNotNull(
            ride.timeRange(now, zone),
            ride.actuationsBy(components).text(soFar = true),
          )
          .joinToString(" · ")
      }
        ?: "No rides lately. Cassette counts one when the bike stays awake for 10 minutes and " +
          "shifts or pedals.",
    lastLength = last?.duration?.rideLength(),
    days = minutesByDay.map { it / longest },
    today = monthStart.daysUntil(today),
    axis = listOf("1 $short", "15 $short", "$monthDays $short"),
    totals = totals,
    summary =
      "${today.month.label}: ${plural(thisMonth.size, "ride")} · ${totals[1].value} · " +
        "${totals[2].value} ${totals[2].label.lowercase()}",
  )
}

/** Rides, time and shifts (drops where nothing shifts) across [this]. */
private fun List<BikeSession>.totals(components: Map<ComponentId, Component>): List<RideStat> {
  val counts = map { it.actuationsBy(components) }
  val shifts = counts.sumOf { it.shifts }
  val drops = counts.sumOf { it.drops }
  val time = fold(Duration.ZERO) { sum, ride -> sum + ride.duration }
  return listOf(
    RideStat("Rides", size.toString()),
    RideStat("Time", if (isEmpty()) "0 min" else time.rideLength()),
    if (shifts == 0L && drops > 0) RideStat("Drops", thousands(drops))
    else RideStat("Shifts", thousands(shifts)),
  )
}

/** The Rides screen: [sessions] are oldest first; rides come out newest first, by month. */
internal fun List<BikeSession>.toRides(
  bikeName: String,
  components: Map<ComponentId, Component>,
  now: Instant,
  zone: TimeZone,
): RidesModel {
  val today = now.local(zone).date
  val rides = filter { it.isRide }.reversed()
  val monthStart = LocalDate(today.year, today.month, 1)
  return RidesModel(
    bikeName = bikeName,
    month = rides.filter { it.startedAt.local(zone).date >= monthStart }.totals(components),
    sections =
      rides
        .groupBy { it.startedAt.local(zone).let { start -> start.year to start.month } }
        .map { (month, list) ->
          val time = list.fold(Duration.ZERO) { sum, ride -> sum + ride.duration }
          RideSection(
            title = month.second.label + if (month.first != today.year) " ${month.first}" else "",
            meta = "${plural(list.size, "ride")} · ${time.rideLength()}",
            rides = list.map { it.toRow(components, now, zone) },
          )
        },
  )
}

private fun BikeSession.toRow(
  components: Map<ComponentId, Component>,
  now: Instant,
  zone: TimeZone,
): RideRowModel {
  val start = startedAt.local(zone)
  val counts = actuationsBy(components)
  return RideRowModel(
    id = stretch.id.value,
    day = start.day.toString(),
    weekday = start.dayOfWeek.label.take(3),
    title = rideName(start),
    detail = listOfNotNull(timeRange(now, zone), counts.text()).joinToString(" · "),
    length = duration.rideLength(),
    tag =
      when {
        !counts.settled && counts.any -> RideTag.Settling
        pedalledIsWhy -> RideTag.Pedalled
        else -> null
      },
  )
}

/** "07:58–08:44", or "Since 07:58" while it goes on. */
private fun BikeSession.timeRange(now: Instant, zone: TimeZone): String {
  val start = startedAt.local(zone).clock()
  return if (isOngoing(now)) "Since $start" else "$start–${endedAt.local(zone).clock()}"
}

/** "today", "yesterday", "Saturday" within the week, else "12 Nov". */
private fun dayWord(at: Instant, now: Instant, zone: TimeZone): String {
  val day = at.local(zone).date
  return when (day.daysUntil(now.local(zone).date)) {
    0 -> "today"
    1 -> "yesterday"
    in 2..6 -> day.dayOfWeek.label
    else -> "${day.day} ${day.month.label.take(3)}"
  }
}

/** A ride's page, or an awake stretch's from Diagnostics. */
internal fun SessionDetail.toModel(now: Instant, zone: TimeZone): RideDetailModel {
  val s = session
  val start = s.startedAt.local(zone)
  val byId = components.associateBy { it.id }
  val counts = s.actuationsBy(byId)
  val ongoing = s.isOngoing(now)
  val end = if (ongoing) "now" else s.endedAt.local(zone).clock()
  val stop = s.stretch.longestQuiet.takeIf { it >= STOP_MIN }
  val counters = s.actuations.keys.mapNotNull { byId[it] }
  val countLabel = if (counts.shifts == 0L && counts.drops > 0) "Drops" else "Shifts"
  val countValue = if (countLabel == "Drops") counts.drops else counts.shifts
  val used =
    s.battery.entries
      .mapNotNull { (id, use) -> byId[id]?.let { it to use } }
      .maxByOrNull { (_, use) -> use.from.level - use.to.level }
  return RideDetailModel(
    bikeName = bike.name,
    title = if (s.isRide) rideName(start) else "Awake stretch",
    date = "${start.longDate(now.local(zone).year)} · ${start.clock()}–$end",
    stats =
      listOf(
        RideStat(
          "Time",
          s.duration.rideLength(),
          if (stop == null) "awake throughout" else "awake, longest stop ${stop.rideLength()}",
        ),
        RideStat(
          countLabel,
          if (counters.isEmpty()) "—" else thousands(countValue) + if (counts.settled) "" else "+",
          when {
            counters.isEmpty() -> "not counted"
            !counts.settled -> "so far"
            counters.size == 1 -> counters.single().kind.label.lowercase()
            else -> "${counters.size} components"
          },
        ),
        used?.let { (component, use) ->
          RideStat("Battery", use.drop(), component.kind.label.lowercase())
        } ?: RideStat("Battery", "—", "not read on this ride"),
      ),
    heard =
      HeardModel(
        start = start.clock(),
        end = end,
        gap =
          stop?.let {
            // The strip runs to the ride's end, as the date line does.
            val until = if (ongoing) s.stretch.lastHeardAt else s.endedAt
            val span = (until - s.startedAt).inWholeMilliseconds.coerceAtLeast(1).toFloat()
            val from = s.stretch.longestQuietAt ?: return@let null
            val a = ((from - s.startedAt).inWholeMilliseconds / span).coerceIn(0f, 1f)
            a..((a + it.inWholeMilliseconds / span).coerceAtMost(1f))
          },
        gapLabel = s.stretch.longestQuietAt?.takeIf { stop != null }?.local(zone)?.clock(),
        caption =
          s.stretch.longestQuietAt
            ?.takeIf { stop != null }
            ?.let { from ->
              "Quiet from ${from.local(zone).clock()} to ${(from + stop!!).local(zone).clock()}. " +
                "Under ${JOIN_GAP.inWholeMinutes} minutes, so Cassette kept it as one " +
                if (s.isRide) "ride." else "stretch."
            } ?: "Heard throughout: no quiet stretch over ${STOP_MIN.inWholeMinutes} minutes.",
      ),
    components = components.map { it.toRideRow(s, ongoing) },
    notARide =
      when {
        s.isRide -> null
        s.duration < RIDE_MIN_DURATION ->
          "Not a ride: awake for ${s.duration.rideLength()}, under " +
            "${RIDE_MIN_DURATION.inWholeMinutes} minutes."
        else -> "Not a ride: no shifts and no pedalling. A drive on a car rack looks like this."
      },
  )
}

private fun Component.toRideRow(session: BikeSession, ongoing: Boolean): RideComponentModel {
  val count = session.actuations[id]
  val use = session.battery[id]
  val coinCell = use != null && use.to.displayPercent == null
  val changed = use != null && use.from.valueText() != use.to.valueText()
  val detail =
    when {
      count != null ->
        (if (count.settled) "" else "at least ") + "${thousands(count.count)} ${kind.actuationNoun}"
      kind == ComponentKind.POWER_METER ->
        if (session.stretch.pedalled) "Heard pedalling" else "Not heard"
      kind.couldCount -> "Doesn't count ${kind.actuationNoun}"
      use == null -> if (ongoing) "Not read yet" else "Not read on this ride"
      changed && coinCell -> "${volts(use.from.millivolts!!)} → ${use.to.valueText()}"
      changed -> "Used ${use.drop().removePrefix("−")}"
      else -> "No change"
    }
  return RideComponentModel(
    code = kind.code,
    name = kind.label,
    detail = detail,
    value =
      when {
        use == null -> "—"
        changed && !coinCell -> "${use.from.valueText()} → ${use.to.valueText()}"
        else -> use.to.valueText()
      },
    level = use?.to?.level ?: 0f,
    levelBefore = use?.from?.level?.takeIf { changed },
    tone = use?.to?.status?.tone ?: StatusTone.Unknown,
  )
}

/** Kinds whose count could be real: derailleurs, droppers and shocks (decision 0030). */
private val ComponentKind.couldCount: Boolean
  get() =
    this == ComponentKind.REAR_DERAILLEUR ||
      this == ComponentKind.FRONT_DERAILLEUR ||
      this == ComponentKind.DROPPER_POST ||
      this == ComponentKind.REAR_SHOCK

/** "−3%", or "−0.02 V" for a coin cell; "+5%" when it went up. */
private fun BatteryUse.drop(): String {
  val before = from.displayPercent
  val after = to.displayPercent
  val sign = { value: Int -> if (value > 0) "−" else if (value < 0) "+" else "" }
  if (before != null && after != null) {
    val d = before - after
    return "${sign(d)}${kotlin.math.abs(d)}%"
  }
  val d = (from.millivolts ?: 0) - (to.millivolts ?: 0)
  return "${sign(d)}${volts(kotlin.math.abs(d))} V"
}
