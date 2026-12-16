package com.r0adkll.cassette.bikes.ui.rides

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.r0adkll.cassette.common.compose.LocalScreenLayout
import com.r0adkll.cassette.common.compose.ScreenLayout
import com.r0adkll.cassette.common.compose.components.FloatingTopBar
import com.r0adkll.cassette.common.compose.components.Kicker
import com.r0adkll.cassette.common.compose.components.SplitPanes
import com.r0adkll.cassette.common.compose.components.TopBarButtonSize
import com.r0adkll.cassette.common.compose.components.TopBarNavigation
import com.r0adkll.cassette.common.compose.icons.LucideIcons
import com.r0adkll.cassette.common.screens.RideScreen
import com.slack.circuit.codegen.annotations.CircuitInject
import dev.zacsweers.metro.AppScope

/**
 * One ride (decision 0030): on a phone, top to bottom; wider, what it was (name, time, stats, when
 * it was heard) on the left and its components on the right.
 */
@CircuitInject(RideScreen::class, AppScope::class)
@Composable
fun RideUi(state: RideUiState, modifier: Modifier = Modifier) {
  val model = state.ride
  val sink = state.eventSink
  val diagnostics = { sink(RideEvent.OpenDiagnostics) }
  if (LocalScreenLayout.current == ScreenLayout.Column) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      Column(
        Modifier.widthIn(max = 480.dp)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .safeDrawingPadding()
          .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        BikeName(model?.bikeName)
        if (model != null) RideBody(model, diagnostics)
      }
      BackBar(sink, Modifier.widthIn(max = 480.dp), vertical = 24.dp)
    }
    return
  }
  val landscape = LocalScreenLayout.current == ScreenLayout.Landscape
  val vertical = if (landscape) 16.dp else 24.dp
  SplitPanes(
    start = {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        Pane(vertical) {
          BikeName(model?.bikeName)
          if (model != null) {
            RideHeader(model)
            model.notARide?.let { NotARide(it) }
            RideStats(model.stats)
            HeardPanel(model.heard)
          }
        }
        BackBar(sink, Modifier.widthIn(max = 480.dp), vertical)
      }
    },
    end = {
      Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
        Pane(vertical) {
          // Level with the bike's name across the panes.
          Spacer(Modifier.height(TopBarButtonSize))
          if (model != null) {
            RideComponents(model.components)
            HowCassetteKnows()
            DiagnosticsLink(diagnostics)
          }
        }
      }
    },
    modifier = modifier.fillMaxSize(),
    divider = landscape,
  )
}

/** A pane's column, capped at the phone's width against the split (decision 0022). */
@Composable
private fun Pane(vertical: Dp, content: @Composable () -> Unit) {
  Column(
    Modifier.widthIn(max = 480.dp)
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .safeDrawingPadding()
      .padding(horizontal = 20.dp, vertical = vertical),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    content()
  }
}

/** The bike's name scrolls; Back floats over its row (iteration 14). */
@Composable
private fun BikeName(name: String?) {
  Row(
    Modifier.fillMaxWidth().height(TopBarButtonSize),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Spacer(Modifier.weight(1f))
    name?.let { Kicker(it) }
  }
}

@Composable
private fun BackBar(sink: (RideEvent) -> Unit, modifier: Modifier, vertical: Dp) {
  FloatingTopBar(modifier.safeDrawingPadding().padding(horizontal = 20.dp, vertical = vertical)) {
    TopBarNavigation(LucideIcons.ArrowLeft, "Back", onClick = { sink(RideEvent.Back) })
  }
}
