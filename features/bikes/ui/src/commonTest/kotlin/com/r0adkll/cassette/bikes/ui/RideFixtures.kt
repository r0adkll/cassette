package com.r0adkll.cassette.bikes.ui

import com.r0adkll.cassette.bikes.api.ComponentDetail
import com.r0adkll.cassette.bikes.api.SessionDetail
import com.r0adkll.cassette.core.ActuationSample
import com.r0adkll.cassette.core.AwakeStretch
import com.r0adkll.cassette.core.BatteryReading
import com.r0adkll.cassette.core.Bike
import com.r0adkll.cassette.core.BikeId
import com.r0adkll.cassette.core.BikeSession
import com.r0adkll.cassette.core.BikeType
import com.r0adkll.cassette.core.Component
import com.r0adkll.cassette.core.ComponentId
import com.r0adkll.cassette.core.ReadMethod
import com.r0adkll.cassette.core.StretchId
import com.r0adkll.cassette.core.sessions
import com.r0adkll.cassette.protocol.BatteryStatus
import com.r0adkll.cassette.protocol.ComponentKind
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/**
 * Six weeks of the validation bike's riding (decision 0030), in UTC: commutes, weekend rides, a
 * drive on a car rack and a few minutes in the work stand, ending with this morning's commute,
 * whose count is still settling. The rear derailleur counts; the front derailleur says 2000
 * throughout.
 */
object RideFixtures {
  val zone = TimeZone.UTC

  /** Tuesday 15 December 2026, 09:30 UTC: this morning's ride is over, its count not settled. */
  val now: Instant = Instant.parse("2026-12-15T09:30:00Z")

  val bike = Bike(BikeId(1), "Road bike", BikeType.Road, null, 1405188718, now - 90.days, now)

  private fun component(id: Long, kind: ComponentKind, model: Int, actuations: Long?) =
    Component(
      ComponentId(id),
      bike.id,
      "$id",
      1405188718 + id,
      kind,
      model,
      null,
      "2.55.8",
      actuations,
      now - 90.days,
      now,
      null,
    )

  val rd = component(1, ComponentKind.REAR_DERAILLEUR, 1066, 12_324)
  val fd = component(2, ComponentKind.FRONT_DERAILLEUR, 1002, 2_000)
  val left = component(3, ComponentKind.LEFT_SHIFTER, 1005, null)
  val right = component(4, ComponentKind.RIGHT_SHIFTER, 1004, null)
  val pm = component(5, ComponentKind.POWER_METER, 7, null)
  val components = listOf(rd, fd, left, right, pm)
  val byId = components.associateBy { it.id }

  /** By days ago modulo 7: (start minute of day, minutes awake incl. the 5-min tail, shifts). */
  private val week =
    mapOf(
      0 to Triple(8 * 60 + 12, 159, 612L), // Saturday-ish long ride
      1 to Triple(7 * 60 + 51, 47, 177L),
      2 to Triple(9 * 60 + 2, 125, 491L),
      3 to Triple(17 * 60 + 30, 70, 0L), // car rack
      4 to Triple(8 * 60 + 3, 49, 164L),
      5 to Triple(18 * 60, 8, 46L), // work stand
      6 to Triple(8 * 60, 47, 198L),
    )

  private data class Plan(val id: Long, val start: Instant, val end: Instant, val shifts: Long)

  private val plans: List<Plan> = buildList {
    var id = 1L
    for (days in 42 downTo 1) {
      val (minute, length, shifts) = week.getValue(days % 7)
      val start = midnight(days) + minute.minutes
      add(Plan(id++, start, start + length.minutes, shifts))
    }
    // This morning's commute: 07:58, last heard 08:49, its count not settled yet.
    val start = midnight(0) + (7 * 60 + 58).minutes
    add(Plan(id, start, start + 51.minutes, 212))
  }

  private fun midnight(daysAgo: Int): Instant = Instant.parse("2026-12-15T00:00:00Z") - daysAgo.days

  val stretches: List<AwakeStretch> = plans.map { plan ->
    val stop = plan.id == LONG_RIDE
    AwakeStretch(
      StretchId(plan.id),
      bike.id,
      plan.start,
      plan.end,
      pedalled = plan.shifts > 50,
      longestQuiet = if (stop) 11.minutes else 1.minutes,
      longestQuietAt = if (stop) plan.start + 79.minutes else null,
    )
  }

  val counts: List<ActuationSample> = buildList {
    var count = 12_324L - plans.sumOf { it.shifts }
    for (plan in plans) {
      add(ActuationSample(rd.id, plan.start + 30.seconds, count))
      add(ActuationSample(fd.id, plan.start + 30.seconds, 2_000))
      // The last read of the ride, ten minutes before it went quiet.
      count += plan.shifts
      if (plan.id == plans.last().id) add(ActuationSample(rd.id, plan.end - 2.minutes, count))
    }
  }

  /** Battery at each ride's start and end: the RD falls a point an hour, the shifters barely. */
  val battery: List<BatteryReading> = buildList {
    var rdPercent = 98.0
    var left = 2_960
    var right = 2_950
    var pmPercent = 92.0
    for (plan in plans) {
      val hours = (plan.end - plan.start).inWholeMinutes / 60.0
      fun reading(c: Component, at: Instant, mV: Int?, percent: Int?) =
        add(BatteryReading(c.id, at, mV, percent, BatteryStatus.OK, ReadMethod.Hub))
      reading(rd, plan.start + 1.minutes, 7_900, rdPercent.toInt())
      reading(fd, plan.start + 1.minutes, 8_090, null)
      reading(this@RideFixtures.left, plan.start + 1.minutes, left, null)
      reading(this@RideFixtures.right, plan.start + 1.minutes, right, null)
      reading(pm, plan.start + 2.minutes, null, pmPercent.toInt())
      rdPercent -= 1.3 * hours + 0.2
      pmPercent -= 0.4 * hours
      if (hours > 1.5) right -= 10
      reading(rd, plan.end - 3.minutes, 7_880, rdPercent.toInt())
      reading(fd, plan.end - 3.minutes, 8_090, null)
      reading(this@RideFixtures.left, plan.end - 3.minutes, left, null)
      reading(this@RideFixtures.right, plan.end - 3.minutes, right, null)
      reading(pm, plan.end - 3.minutes, null, pmPercent.toInt())
      // Charged once, three and a half weeks ago.
      if (plan.id == 17L) rdPercent = 98.0
    }
  }

  val all: List<BikeSession> = sessions(stretches, counts, battery, setOf(rd.id))

  /** A week ago: 2 h 34 with an 11-minute café stop. */
  private const val LONG_RIDE = 36L

  val longRide: BikeSession = all.first { it.stretch.id == StretchId(LONG_RIDE) }

  fun session(session: BikeSession) = SessionDetail(bike, session, components)

  fun componentDetail(component: Component, counts: Boolean, days: Int = 30) =
    ComponentDetail(
      component = component,
      bike = bike,
      latest = battery.last { it.componentId == component.id }.copy(at = now - 2.minutes),
      history = battery.filter { it.componentId == component.id && it.at >= now - days.days },
      sessions = all.filter { it.stretch.lastHeardAt >= now - days.days },
      countsActuations = counts,
    )
}
