package com.r0adkll.cassette.core

import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@JvmInline value class StretchId(val value: Long)

/**
 * A stretch of time the bike was awake (decision 0030): heard with no quiet gap of [JOIN_GAP] or
 * more. Pack components advertise while they move and for about five minutes after, so a stretch
 * runs from the first sighting to the last.
 */
data class AwakeStretch(
  val id: StretchId,
  val bikeId: BikeId,
  val startedAt: Instant,
  val lastHeardAt: Instant,
  /** Its power meter was heard, which only wakes while the crank turns. */
  val pedalled: Boolean,
  /** The longest quiet gap inside it (a stop, shorter than [JOIN_GAP]). */
  val longestQuiet: Duration = Duration.ZERO,
  /** When [longestQuiet] began. */
  val longestQuietAt: Instant? = null,
)

/**
 * A component's actuation count from its hub's table: shifts on a derailleur, drops on a dropper.
 * Kept when it changes and at the first read of each awake stretch.
 */
data class ActuationSample(val componentId: ComponentId, val at: Instant, val count: Long)

/**
 * How many times a component actuated during one stretch. Until the next stretch starts, the last
 * read of this one may have missed its final minutes, so [count] is a floor; the bike can't shift
 * while it sleeps, so the next stretch's first count settles it.
 */
data class StretchActuations(val count: Long, val settled: Boolean)

/** A component's first and last reading during a stretch. */
data class BatteryUse(val from: BatteryReading, val to: BatteryReading)

/** An awake stretch with what happened in it. */
data class BikeSession(
  val stretch: AwakeStretch,
  /** Per component whose count moves ([movingCounters]); missing where no read worked. */
  val actuations: Map<ComponentId, StretchActuations>,
  /** Per component with two or more readings in the stretch. */
  val battery: Map<ComponentId, BatteryUse>,
) {
  val startedAt: Instant
    get() = stretch.startedAt

  /** The last sighting less the [AWAKE_TAIL] the bike stays awake after it stops moving. */
  val endedAt: Instant
    get() = maxOf(stretch.startedAt, stretch.lastHeardAt - AWAKE_TAIL)

  val duration: Duration
    get() = endedAt - startedAt

  val totalActuations: Long
    get() = actuations.values.sumOf { it.count }

  /** Every count is final: a later stretch has started. */
  val settled: Boolean
    get() = actuations.values.all { it.settled }

  /**
   * A ride (decision 0030): long enough, and it shifted or pedalled. A bike on a car rack stays
   * awake for the whole drive without either.
   */
  val isRide: Boolean
    get() =
      duration >= RIDE_MIN_DURATION && (stretch.pedalled || totalActuations >= RIDE_MIN_ACTUATIONS)

  /** Still awake at [now]: a sighting within [JOIN_GAP] would extend it. */
  fun isOngoing(now: Instant): Boolean = now - stretch.lastHeardAt < JOIN_GAP
}

/**
 * Components whose count has taken two or more values above zero. Controllers, pods and forks send
 * 0, and some components send a fixed figure (a front derailleur's 2000, a rear derailleur's 6000),
 * so a count that never moves isn't drawn or counted.
 */
fun movingCounters(samples: List<ActuationSample>): Set<ComponentId> =
  samples
    .filter { it.count > 0 }
    .groupBy { it.componentId }
    .filterValues { list -> list.map { it.count }.distinct().size > 1 }
    .keys

/**
 * What happened in each stretch, oldest first. [stretches] are one bike's, oldest first; [counts]
 * and [battery] cover them (any order). Only components in [counters] get actuations.
 *
 * A stretch's count runs from its first read to the next stretch's first read: nothing actuates
 * while the bike sleeps, so that captures shifts after this stretch's last read. A count that goes
 * down (a reset or a replaced part) isn't counted.
 */
fun sessions(
  stretches: List<AwakeStretch>,
  counts: List<ActuationSample>,
  battery: List<BatteryReading>,
  counters: Set<ComponentId>,
): List<BikeSession> {
  val countsBy =
    counts
      .filter { it.componentId in counters }
      .groupBy { it.componentId }
      .mapValues { (_, list) ->
        list.sortedBy { it.at }
      }
  val batteryBy =
    battery
      .filter { it.millivolts != null || it.percent != null }
      .groupBy { it.componentId }
      .mapValues { (_, list) -> list.sortedBy { it.at } }
  val ordered = stretches.sortedBy { it.startedAt }
  return ordered.mapIndexed { index, stretch ->
    val next = ordered.getOrNull(index + 1)
    val actuations =
      countsBy
        .mapNotNull { (component, list) ->
          val inStretch = list.within(stretch) { it.at }
          val first = inStretch.firstOrNull() ?: return@mapNotNull null
          val settledBy = next?.let { list.within(it) { s -> s.at }.firstOrNull() }
          val last = settledBy ?: inStretch.last()
          val count = last.count - first.count
          if (count < 0) null else component to StretchActuations(count, settled = next != null)
        }
        .toMap()
    val use =
      batteryBy
        .mapNotNull { (component, list) ->
          val inStretch = list.within(stretch) { it.at }
          if (inStretch.size < 2) null
          else component to BatteryUse(inStretch.first(), inStretch.last())
        }
        .toMap()
    BikeSession(stretch, actuations, use)
  }
}

/** The items of a list sorted by [at] that fall in [stretch], inclusive. */
private fun <T> List<T>.within(stretch: AwakeStretch, at: (T) -> Instant): List<T> {
  val from = binarySearchFirst { at(it) >= stretch.startedAt }
  val to = binarySearchFirst { at(it) > stretch.lastHeardAt }
  return if (from >= to) emptyList() else subList(from, to)
}

/** The first index where [predicate] holds, for a predicate false then true along the list. */
private inline fun <T> List<T>.binarySearchFirst(predicate: (T) -> Boolean): Int {
  var low = 0
  var high = size
  while (low < high) {
    val mid = (low + high) ushr 1
    if (predicate(this[mid])) high = mid else low = mid + 1
  }
  return low
}

/**
 * Sightings closer than this are one stretch: a café stop, a red light, a bike asleep at a gate.
 */
val JOIN_GAP: Duration = 15.minutes

/** Pack components keep advertising about five minutes after they stop moving (protocol §2). */
val AWAKE_TAIL: Duration = 5.minutes

val RIDE_MIN_DURATION: Duration = 10.minutes

const val RIDE_MIN_ACTUATIONS = 10L
