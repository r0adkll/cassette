package com.r0adkll.cassette.bikes.ui.component

import com.r0adkll.cassette.common.compose.components.ChartPoint
import com.r0adkll.cassette.common.compose.theme.StatusTone
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState

data class ComponentUiState(
  val loaded: ComponentDetailModel?,
  /** Inside the dashboard's sheet: no back button, and the content fills the sheet. */
  val inSheet: Boolean = false,
  val eventSink: (ComponentEvent) -> Unit,
) : CircuitUiState

data class ComponentDetailModel(
  val bikeName: String,
  val name: String,
  val value: String,
  val headline: String,
  val source: String,
  val level: Float,
  val tone: StatusTone,
  /** In grid order. */
  val stats: List<Stat>,
  val range: HistoryRange,
  val chart: ComponentChartModel,
  /** The last charge, and the count since it. */
  val chartCaption: String,
  /** What the bars and shading show: "17 rides in 30 days. Bars are daily shifts; …". */
  val chartNote: String? = null,
  /** Why a count that never moved has no chart (decision 0030). */
  val countNote: String? = null,
)

/** A cell of the stat grid; [detail] is a line under the value ("+5,695 in 30 days"). */
data class Stat(val label: String, val value: String, val detail: String? = null)

/** The history chart on a time axis (decision 0030); see `ActivityChart`. */
data class ComponentChartModel(
  /** Fewer than two means there's no battery line yet. */
  val points: List<ChartPoint>,
  /** Rides, shaded at 30 days. */
  val bands: List<ClosedFloatingPointRange<Float>> = emptyList(),
  /** Counts per day or week, 0 to 1; null for a component that doesn't count. */
  val bars: List<Float>? = null,
  val barsLabel: String? = null,
  val axis: List<String> = emptyList(),
  /** "Shifts" or "Drops" beside Battery in the legend; null without bars. */
  val legend: String? = null,
)

/** History ranges; samples are kept for a year (decision 0010). */
enum class HistoryRange(val days: Int, val label: String) {
  Month(30, "30D"),
  Quarter(90, "90D"),
  Year(365, "1Y"),
}

sealed interface ComponentEvent : CircuitUiEvent {
  data object Back : ComponentEvent

  data class SelectRange(val range: HistoryRange) : ComponentEvent
}
