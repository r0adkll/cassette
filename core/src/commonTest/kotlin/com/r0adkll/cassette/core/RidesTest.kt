package com.r0adkll.cassette.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class RidesTest {
  private val start = Instant.fromEpochMilliseconds(1_792_200_000_000)
  private val rd = ComponentId(1)
  private val fd = ComponentId(2)
  private val dropper = ComponentId(3)

  private fun stretch(id: Long, fromMin: Int, toMin: Int, pedalled: Boolean = false) =
    AwakeStretch(
      StretchId(id),
      BikeId(1),
      start + fromMin.minutes,
      start + toMin.minutes,
      pedalled,
    )

  private fun count(component: ComponentId, atMin: Int, count: Long) =
    ActuationSample(component, start + atMin.minutes, count)

  private fun reading(component: ComponentId, atMin: Int, percent: Int) =
    BatteryReading(component, start + atMin.minutes, 7_800, percent, null, ReadMethod.Advert)

  @Test
  fun onlyCountsThatMoveAreTracked() {
    val samples =
      listOf(
        count(rd, 0, 12_324),
        count(rd, 50, 12_500),
        // The Red front derailleur always says 2000; controllers say 0.
        count(fd, 0, 2_000),
        count(fd, 50, 2_000),
        count(ComponentId(4), 0, 0),
      )
    assertEquals(setOf(rd), movingCounters(samples))
  }

  @Test
  fun theNextStretchsFirstReadSettlesTheCount() {
    val stretches = listOf(stretch(1, 0, 60), stretch(2, 24 * 60, 24 * 60 + 30))
    val counts =
      listOf(
        count(rd, 1, 12_324),
        count(rd, 41, 12_500),
        // Shifts after the last read of the first ride show up at the next wake.
        count(rd, 24 * 60 + 1, 12_540),
      )

    val (first, second) = sessions(stretches, counts, emptyList(), setOf(rd))

    assertEquals(StretchActuations(216, settled = true), first.actuations[rd])
    assertEquals(StretchActuations(0, settled = false), second.actuations[rd])
    assertTrue(first.settled)
    assertFalse(second.settled)
  }

  @Test
  fun anUnsettledStretchCountsUpToItsLastRead() {
    val counts = listOf(count(rd, 1, 100), count(rd, 30, 180))
    val session = sessions(listOf(stretch(1, 0, 45)), counts, emptyList(), setOf(rd)).single()
    assertEquals(StretchActuations(80, settled = false), session.actuations[rd])
  }

  @Test
  fun aCountThatGoesDownIsNotCounted() {
    val stretches = listOf(stretch(1, 0, 60), stretch(2, 120, 180))
    val counts = listOf(count(rd, 1, 5_000), count(rd, 121, 12))
    assertNull(sessions(stretches, counts, emptyList(), setOf(rd)).first().actuations[rd])
  }

  @Test
  fun aStretchWithoutAReadHasNoCount() {
    val stretches = listOf(stretch(1, 0, 60), stretch(2, 120, 180))
    val counts = listOf(count(rd, 121, 300))
    val (first, second) = sessions(stretches, counts, emptyList(), setOf(rd))
    assertNull(first.actuations[rd])
    assertEquals(0, second.actuations[rd]?.count)
  }

  @Test
  fun aRideLastsTenMinutesAndShiftsOrPedals() {
    fun session(toMin: Int, shifts: Long, pedalled: Boolean = false) =
      sessions(
          listOf(stretch(1, 0, toMin, pedalled)),
          listOf(count(rd, 0, 1_000), count(rd, toMin, 1_000 + shifts)),
          emptyList(),
          setOf(rd),
        )
        .single()

    assertTrue(session(toMin = 50, shifts = 180).isRide)
    // Pedalling counts without shifts (a single speed, or a long climb in one gear).
    assertTrue(session(toMin = 50, shifts = 0, pedalled = true).isRide)
    // A drive on a car rack: awake an hour, no shifts, no crank.
    assertFalse(session(toMin = 60, shifts = 0).isRide)
    // Garage tinkering: shifts, but the bike was only awake a few minutes once its tail is off.
    assertFalse(session(toMin = 12, shifts = 40).isRide)
    assertFalse(session(toMin = 50, shifts = 9).isRide)
  }

  @Test
  fun dropsCountTowardsARide() {
    val session =
      sessions(
          listOf(stretch(1, 0, 90)),
          listOf(count(dropper, 1, 5_455), count(dropper, 80, 5_476)),
          emptyList(),
          setOf(dropper),
        )
        .single()
    assertEquals(21, session.totalActuations)
    assertTrue(session.isRide)
  }

  @Test
  fun theAwakeTailIsTrimmed() {
    val session = sessions(listOf(stretch(1, 0, 50)), emptyList(), emptyList(), emptySet()).single()
    assertEquals(start + 45.minutes, session.endedAt)
    assertEquals(45.minutes, session.duration)

    val blip = sessions(listOf(stretch(1, 0, 3)), emptyList(), emptyList(), emptySet()).single()
    assertEquals(start, blip.endedAt)
  }

  @Test
  fun batteryUseIsTheFirstAndLastReadingInTheStretch() {
    val battery =
      listOf(
        reading(rd, -60, 80),
        reading(rd, 1, 79),
        reading(rd, 30, 78),
        reading(rd, 100, 77),
        reading(rd, 170, 76),
        reading(fd, 20, 90),
      )
    val session = sessions(listOf(stretch(1, 0, 120)), emptyList(), battery, emptySet()).single()
    assertEquals(79, session.battery[rd]?.from?.percent)
    assertEquals(77, session.battery[rd]?.to?.percent)
    // One reading isn't a change.
    assertNull(session.battery[fd])
  }

  @Test
  fun ongoingUntilFifteenQuietMinutes() {
    val session = sessions(listOf(stretch(1, 0, 60)), emptyList(), emptyList(), emptySet()).single()
    assertTrue(session.isOngoing(start + 70.minutes))
    assertFalse(session.isOngoing(start + 1.hours + 15.minutes))
  }
}
