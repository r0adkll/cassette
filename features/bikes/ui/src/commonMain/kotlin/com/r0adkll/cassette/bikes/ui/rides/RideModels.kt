package com.r0adkll.cassette.bikes.ui.rides

import com.r0adkll.cassette.common.compose.theme.StatusTone

/** A labelled figure: "TIME", "2 h 34", "awake, one stop". */
data class RideStat(val label: String, val value: String, val detail: String? = null)

/** The bike screen's Rides panel (decision 0030). */
data class RidesPanelModel(
  /** "8 this month". */
  val count: String,
  /** "Morning ride, today"; null when there's been no ride lately. */
  val lastTitle: String?,
  /** "07:58–08:44 · at least 212 shifts so far", or why there's nothing. */
  val lastDetail: String,
  /** "46 min". */
  val lastLength: String?,
  /** Time ridden on each day of the month, 0 to 1 of the month's longest day. */
  val days: List<Float>,
  /** Today's index in [days]. */
  val today: Int,
  /** First, middle and last day: "1 DEC", "15 DEC", "31 DEC". */
  val axis: List<String>,
  /** Rides, time and shifts this month. */
  val totals: List<RideStat>,
  /** "December: 8 rides · 11 h 03 · 2,678 shifts". */
  val summary: String,
)

/** The Rides screen: this month's totals and every ride, newest first, by month. */
data class RidesModel(
  val bikeName: String,
  val month: List<RideStat>,
  val sections: List<RideSection>,
)

data class RideSection(
  /** "December", with the year when it isn't this one. */
  val title: String,
  /** "8 rides · 11 h 03". */
  val meta: String,
  val rides: List<RideRowModel>,
)

data class RideRowModel(
  val id: Long,
  /** "15". */
  val day: String,
  /** "Tue". */
  val weekday: String,
  val title: String,
  /** "07:58–08:44 · at least 212 shifts". */
  val detail: String,
  val length: String,
  val tag: RideTag?,
)

enum class RideTag {
  /** Its count is a floor until the bike next wakes. */
  Settling,
  /** It counted because the power meter turned, not for its shifts. */
  Pedalled,
}

/** One ride (or, from Diagnostics, any awake stretch). */
data class RideDetailModel(
  val bikeName: String,
  val title: String,
  /** "Saturday 12 December · 08:12–10:46". */
  val date: String,
  val stats: List<RideStat>,
  val heard: HeardModel,
  val components: List<RideComponentModel>,
  /** Not a ride: why, in a sentence (Diagnostics shows every stretch). */
  val notARide: String? = null,
)

/** When the bike was heard across the ride, and its longest quiet stretch. */
data class HeardModel(
  val start: String,
  val end: String,
  /**
   * The longest quiet gap as fractions of the stretch; null when there wasn't one worth showing.
   */
  val gap: ClosedFloatingPointRange<Float>?,
  val gapLabel: String?,
  val caption: String,
)

data class RideComponentModel(
  val code: String,
  val name: String,
  /** "612 shifts", "Doesn't count shifts", "No change", "2.94 → 2.93 V". */
  val detail: String,
  /** "84% → 81%", or its value when it didn't change. */
  val value: String,
  /** Level at the end, and at the start when it changed. */
  val level: Float,
  val levelBefore: Float?,
  val tone: StatusTone,
)
