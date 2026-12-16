package com.r0adkll.cassette.bikes.ui

import com.r0adkll.cassette.bikes.ui.RideFixtures.all
import com.r0adkll.cassette.bikes.ui.RideFixtures.byId
import com.r0adkll.cassette.bikes.ui.RideFixtures.now
import com.r0adkll.cassette.bikes.ui.RideFixtures.zone
import com.r0adkll.cassette.bikes.ui.component.HistoryRange
import com.r0adkll.cassette.bikes.ui.component.toModel
import com.r0adkll.cassette.bikes.ui.rides.RideStat
import com.r0adkll.cassette.bikes.ui.rides.RideTag
import com.r0adkll.cassette.bikes.ui.rides.rideLength
import com.r0adkll.cassette.bikes.ui.rides.toModel
import com.r0adkll.cassette.bikes.ui.rides.toPanel
import com.r0adkll.cassette.bikes.ui.rides.toRides
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class RideMappingTest {
  @Test
  fun lengths() {
    assertEquals("46 min", 46.minutes.rideLength())
    assertEquals("2 h", 2.hours.rideLength())
    assertEquals("2 h 04", (2.hours + 4.minutes).rideLength())
  }

  @Test
  fun thePanelShowsTheLastRideAndThisMonth() {
    val panel = all.toPanel(byId, now, zone)

    // The 1st to the 15th: ten rides plus this morning's; the car rack and the work stand aren't.
    assertEquals("11 this month", panel.count)
    assertEquals("Morning ride, today", panel.lastTitle)
    assertEquals("07:58–08:44 · at least 212 shifts so far", panel.lastDetail)
    assertEquals("46 min", panel.lastLength)
    assertEquals(31, panel.days.size)
    assertEquals(14, panel.today)
    assertEquals(listOf("1 DEC", "15 DEC", "31 DEC"), panel.axis)
    assertEquals(0f, panel.days[20])
    assertEquals("Rides", panel.totals.first().label)
    assertTrue(panel.summary.startsWith("December: 11 rides · "))
  }

  @Test
  fun ridesAreNewestFirstByMonth() {
    val rides = all.toRides("Road bike", byId, now, zone)

    assertEquals(listOf("December", "November"), rides.sections.map { it.title })
    val today = rides.sections.first().rides.first()
    assertEquals("15", today.day)
    assertEquals("Tue", today.weekday)
    assertEquals("Morning ride", today.title)
    assertEquals("07:58–08:44 · at least 212 shifts", today.detail)
    assertEquals(RideTag.Settling, today.tag)
    // Pedalled is only marked where it's why the ride counted: these all shifted plenty.
    assertTrue(rides.sections.flatMap { it.rides }.drop(1).none { it.tag != null })
    assertEquals(RideStat("Rides", "11"), rides.month.first())
  }

  @Test
  fun aRideWithAStop() {
    val ride = RideFixtures.session(RideFixtures.longRide).toModel(now, zone)

    assertEquals("Morning ride", ride.title)
    assertEquals("Tuesday 8 December · 08:12–10:46", ride.date)
    assertEquals(
      listOf(
        RideStat("Time", "2 h 34", "awake, longest stop 11 min"),
        RideStat("Shifts", "612", "rear derailleur"),
      ),
      ride.stats.take(2),
    )
    assertEquals("Battery", ride.stats[2].label)
    assertEquals("rear derailleur", ride.stats[2].detail)
    assertEquals(
      "Quiet from 09:31 to 09:42. Under 15 minutes, so Cassette kept it as one ride.",
      ride.heard.caption,
    )
    assertNotNull(ride.heard.gap)
    val rows = ride.components.associateBy { it.code }
    assertEquals("612 shifts", rows.getValue("RD").detail)
    assertTrue(rows.getValue("RD").value.contains(" → "))
    assertEquals("Doesn't count shifts", rows.getValue("FD").detail)
    assertEquals("Heard pedalling", rows.getValue("PM").detail)
    assertTrue(Regex("""\d\.\d\d → \d\.\d\d V""").matches(rows.getValue("R").detail))
    assertEquals("No change", rows.getValue("L").detail)
    assertNull(ride.notARide)
  }

  @Test
  fun aDriveOnACarRackIsNotARide() {
    val drive = all.first { it.stretch.pedalled.not() && it.duration > 30.minutes }
    val model = RideFixtures.session(drive).toModel(now, zone)
    assertEquals("Awake stretch", model.title)
    assertEquals(
      "Not a ride: no shifts and no pedalling. A drive on a car rack looks like this.",
      model.notARide,
    )
  }

  @Test
  fun theRearDerailleursChartHasItsShifts() {
    val model =
      RideFixtures.componentDetail(RideFixtures.rd, counts = true)
        .toModel(HistoryRange.Month, now, zone)

    val shifts = model.stats[1]
    assertEquals("Shifts", shifts.label)
    assertEquals("12,324", shifts.value)
    assertTrue(shifts.detail!!.startsWith("+") && shifts.detail!!.endsWith(" in 30 days"))
    assertEquals(30, model.chart.bars?.size)
    assertEquals("Shifts", model.chart.legend)
    assertTrue(model.chart.barsLabel!!.startsWith("Most 612 a day"))
    assertTrue(model.chart.bands.isNotEmpty())
    assertEquals("Today", model.chart.axis.last())
    assertTrue(model.chartNote!!.endsWith("Bars are daily shifts; shading marks each ride."))
    assertNull(model.countNote)

    val quarter =
      RideFixtures.componentDetail(RideFixtures.rd, counts = true, days = 90)
        .toModel(HistoryRange.Quarter, now, zone)
    assertEquals(13, quarter.chart.bars?.size)
    // Shading is for 30 days only: at 90 a ride is a sliver.
    assertTrue(quarter.chart.bands.isEmpty())
  }

  @Test
  fun aFixedCountGetsANoteInsteadOfAChart() {
    val model =
      RideFixtures.componentDetail(RideFixtures.fd, counts = false)
        .toModel(HistoryRange.Month, now, zone)

    assertEquals("—", model.stats[1].value)
    assertNull(model.chart.bars)
    assertNull(model.chart.legend)
    assertTrue(model.countNote!!.contains("stayed at 2,000"))
    assertTrue(model.chartNote!!.endsWith("Shading marks each ride."))
  }
}
