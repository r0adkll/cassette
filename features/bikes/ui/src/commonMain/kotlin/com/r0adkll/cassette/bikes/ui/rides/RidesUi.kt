package com.r0adkll.cassette.bikes.ui.rides

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.r0adkll.cassette.common.compose.LocalScreenLayout
import com.r0adkll.cassette.common.compose.ScreenLayout
import com.r0adkll.cassette.common.compose.components.FloatingTopBar
import com.r0adkll.cassette.common.compose.components.Kicker
import com.r0adkll.cassette.common.compose.components.PanelItem
import com.r0adkll.cassette.common.compose.components.SplitPanes
import com.r0adkll.cassette.common.compose.components.StatCell
import com.r0adkll.cassette.common.compose.components.TopBarButtonSize
import com.r0adkll.cassette.common.compose.components.TopBarNavigation
import com.r0adkll.cassette.common.compose.icons.LucideIcons
import com.r0adkll.cassette.common.compose.theme.CassetteTheme
import com.r0adkll.cassette.common.screens.RidesScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import dev.zacsweers.metro.AppScope

/** The phone layout's width (decision 0014). */
private val PhoneWidth = 480.dp

/**
 * A bike's rides (decision 0030). A phone lists them and opens each on its own screen; on its side
 * the month and the explainer sit left of the list; wider, the list sits left of the ride it has
 * open (decision 0022).
 */
@CircuitInject(RidesScreen::class, AppScope::class)
@Composable
fun RidesUi(state: RidesUiState, modifier: Modifier = Modifier) {
  val sink = state.eventSink
  when (LocalScreenLayout.current) {
    ScreenLayout.Column ->
      Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        RideList(
          state,
          header = true,
          onRide = { sink(RidesEvent.Open(it)) },
          modifier = Modifier.widthIn(max = PhoneWidth),
        )
        BackBar(sink, Modifier.widthIn(max = PhoneWidth))
      }
    ScreenLayout.Landscape ->
      SplitPanes(
        start = {
          Box {
            Column(
              Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              state.rides?.let {
                BikeNameRow(it.bikeName)
                Summary(it)
              }
            }
            BackBar(sink, Modifier, vertical = 16.dp)
          }
        },
        end = {
          RideList(state, header = false, onRide = { sink(RidesEvent.Open(it)) }, top = 16.dp)
        },
        modifier = modifier.fillMaxSize(),
        divider = true,
      )
    ScreenLayout.Dashboard,
    ScreenLayout.DashboardWithRail ->
      SplitPanes(
        start = {
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
            RideList(
              state,
              header = true,
              onRide = { sink(RidesEvent.Select(it)) },
              modifier = Modifier.widthIn(max = PhoneWidth),
            )
            BackBar(sink, Modifier.widthIn(max = PhoneWidth))
          }
        },
        end = {
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
            Column(
              Modifier.widthIn(max = PhoneWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              // Level with the list's title.
              Spacer(Modifier.height(TopBarButtonSize + 2.dp))
              state.detail?.let {
                RideBody(it, onDiagnostics = { sink(RidesEvent.OpenDiagnostics) })
              }
            }
          }
        },
        modifier = modifier.fillMaxSize(),
      )
  }
}

/**
 * The list: the title and this month first when [header], then each month's rides. A lazy column
 * that pads its sides by the bars as a modifier (a pane has dropped the other side's) and its top
 * and bottom as content padding, so it scrolls under them.
 */
@Composable
private fun RideList(
  state: RidesUiState,
  header: Boolean,
  onRide: (Long) -> Unit,
  modifier: Modifier = Modifier,
  top: Dp = 24.dp,
) {
  val vertical = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical).asPaddingValues()
  val selected = state.selected.takeIf { LocalScreenLayout.current.isWide }
  LazyColumn(
    modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    contentPadding =
      PaddingValues(
        start = 20.dp,
        top = vertical.calculateTopPadding() + top,
        end = 20.dp,
        bottom = vertical.calculateBottomPadding() + 24.dp,
      ),
  ) {
    val rides = state.rides ?: return@LazyColumn
    if (header)
      item(key = "header") {
        Column(
          Modifier.padding(bottom = 10.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          BikeNameRow(rides.bikeName)
          Summary(rides)
        }
      }
    sections(rides, selected, onRide)
  }
}

/** The bike's name scrolls with the content; Back floats over this row (iteration 14). */
@Composable
private fun BikeNameRow(name: String) {
  Row(
    Modifier.fillMaxWidth().height(TopBarButtonSize),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Spacer(Modifier.weight(1f))
    Kicker(name)
  }
}

private val ScreenLayout.isWide: Boolean
  get() = this == ScreenLayout.Dashboard || this == ScreenLayout.DashboardWithRail

/** The title, this month's totals and what a ride is. */
@Composable
private fun ColumnScope.Summary(rides: RidesModel) {
  val colors = CassetteTheme.colors
  Text("Rides", style = CassetteTheme.type.title, color = colors.text)
  Kicker("This month", Modifier.padding(top = 4.dp))
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    rides.month.forEach { StatCell(it.label, it.value, Modifier.weight(1f)) }
  }
  val explainer = buildAnnotatedString {
    append("A ride is the bike awake for 10 minutes or more that shifted or pedalled (")
    appendInlineContent("zap", "lightning bolt:")
    append(" the power meter turned). Cassette can't see distance, speed or route.")
  }
  Text(
    explainer,
    style = CassetteTheme.type.bodySmall,
    color = colors.muted,
    inlineContent =
      mapOf(
        "zap" to
          InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
            Icon(LucideIcons.Zap, contentDescription = null, tint = colors.muted)
          }
      ),
  )
  if (rides.sections.isEmpty())
    Text(
      "No rides yet. Wake the bike and ride: Cassette notices on its own.",
      style = CassetteTheme.type.body,
      color = colors.text,
      modifier = Modifier.padding(top = 8.dp),
    )
}

private fun LazyListScope.sections(
  rides: RidesModel,
  selected: Long?,
  onRide: (Long) -> Unit,
) {
  for (section in rides.sections) {
    item(key = "month-${section.title}") {
      Row(
        Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Kicker(section.title, Modifier.weight(1f))
        Text(
          section.meta.uppercase(),
          style = CassetteTheme.type.status,
          color = CassetteTheme.colors.muted,
        )
      }
    }
    itemsIndexed(section.rides, key = { _, ride -> ride.id }) { index, ride ->
      PanelItem(index, section.rides.size) {
        if (index > 0)
          Box(
            Modifier.fillMaxWidth()
              .padding(bottom = 6.dp)
              .height(1.dp)
              .background(CassetteTheme.colors.line)
          )
        RideRow(ride, selected = ride.id == selected, onClick = { onRide(ride.id) })
      }
    }
  }
}

@Composable
private fun RideRow(ride: RideRowModel, selected: Boolean, onClick: () -> Unit) {
  val colors = CassetteTheme.colors
  val type = CassetteTheme.type
  val shape = RoundedCornerShape(12.dp)
  Row(
    Modifier.fillMaxWidth()
      .then(if (selected) Modifier.border(2.dp, colors.text, shape) else Modifier)
      .clickable(onClick = onClick)
      .padding(horizontal = if (selected) 8.dp else 0.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Column(Modifier.width(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        ride.day,
        style = type.numeral.copy(fontSize = type.numeral.fontSize * 0.75f),
        color = colors.text,
      )
      Text(ride.weekday.uppercase(), style = type.status, color = colors.muted)
    }
    Column(Modifier.weight(1f)) {
      Text(ride.title, style = type.itemTitle, color = colors.text)
      Text(ride.detail, style = type.bodySmall, color = colors.muted)
    }
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        ride.length,
        style = type.numeral.copy(fontSize = type.numeral.fontSize * 0.75f),
        color = colors.text,
      )
      when (ride.tag) {
        RideTag.Settling ->
          Text(
            "SETTLING",
            style = type.status,
            color = colors.muted,
            textAlign = TextAlign.Center,
            modifier =
              Modifier.border(1.dp, colors.line, RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 1.dp),
          )
        RideTag.Pedalled ->
          Icon(
            LucideIcons.Zap,
            contentDescription = null,
            tint = colors.muted,
            modifier = Modifier.size(14.dp).semantics { contentDescription = "Pedalled" },
          )
        null -> Unit
      }
    }
  }
}

@Composable
private fun BackBar(sink: (RidesEvent) -> Unit, modifier: Modifier, vertical: Dp = 24.dp) {
  FloatingTopBar(modifier.safeDrawingPadding().padding(horizontal = 20.dp, vertical = vertical)) {
    TopBarNavigation(LucideIcons.ArrowLeft, "Back", onClick = { sink(RidesEvent.Back) })
  }
}
