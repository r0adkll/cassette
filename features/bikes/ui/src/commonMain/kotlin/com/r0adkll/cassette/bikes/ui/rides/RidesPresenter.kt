package com.r0adkll.cassette.bikes.ui.rides

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.r0adkll.cassette.bikes.api.BikeRepository
import com.r0adkll.cassette.common.screens.DiagnosticsScreen
import com.r0adkll.cassette.common.screens.RideScreen
import com.r0adkll.cassette.common.screens.RidesScreen
import com.r0adkll.cassette.core.BikeId
import com.r0adkll.cassette.core.StretchId
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.collectAsRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.CircuitUiEvent
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.TimeZone

data class RidesUiState(
  /** Null while it loads. */
  val rides: RidesModel?,
  /** The ride open beside the list on a wide window: the picked one, else the newest. */
  val selected: Long? = null,
  val detail: RideDetailModel? = null,
  val eventSink: (RidesEvent) -> Unit,
) : CircuitUiState

sealed interface RidesEvent : CircuitUiEvent {
  data object Back : RidesEvent

  /** A phone: the ride's own screen. */
  data class Open(val id: Long) : RidesEvent

  /** A wide window: the ride beside the list. */
  data class Select(val id: Long) : RidesEvent

  data object OpenDiagnostics : RidesEvent
}

@CircuitInject(RidesScreen::class, AppScope::class)
@Inject
class RidesPresenter(
  private val screen: RidesScreen,
  private val navigator: Navigator,
  private val repository: BikeRepository,
  private val clock: Clock,
) : Presenter<RidesUiState> {

  @Composable
  override fun present(): RidesUiState {
    val bikeId = BikeId(screen.bikeId)
    var picked by rememberRetained { mutableStateOf(screen.rideId) }
    val overview by remember {
      repository.observeOverview(bikeId)
    }
      .collectAsRetainedState(initial = null)
    // Rides keep a year, like the rest of history (decision 0010).
    val sessions by remember {
      repository.observeSessions(bikeId, clock.now() - 365.days)
    }
      .collectAsRetainedState(initial = null)
    val newest = sessions?.lastOrNull { it.isRide }?.stretch?.id?.value
    val selected = picked ?: newest
    val detail by
      remember(selected) {
          selected?.let { repository.observeSession(StretchId(it)) } ?: flowOf(null)
        }
        .collectAsRetainedState(initial = null)

    val now = clock.now()
    val zone = TimeZone.currentSystemDefault()
    val bike = overview
    val list = sessions
    return RidesUiState(
      rides =
        if (bike == null || list == null) null
        else
          list.toRides(
            bike.bike.name,
            bike.components.associate { it.component.id to it.component },
            now,
            zone,
          ),
      selected = selected,
      detail = detail?.toModel(now, zone),
    ) { event ->
      when (event) {
        RidesEvent.Back -> navigator.pop()
        is RidesEvent.Open -> navigator.goTo(RideScreen(event.id))
        is RidesEvent.Select -> picked = event.id
        RidesEvent.OpenDiagnostics -> navigator.goTo(DiagnosticsScreen())
      }
    }
  }
}

data class RideUiState(
  /** Null while it loads, or once the ride is gone. */
  val ride: RideDetailModel?,
  val eventSink: (RideEvent) -> Unit,
) : CircuitUiState

sealed interface RideEvent : CircuitUiEvent {
  data object Back : RideEvent

  data object OpenDiagnostics : RideEvent
}

@CircuitInject(RideScreen::class, AppScope::class)
@Inject
class RidePresenter(
  private val screen: RideScreen,
  private val navigator: Navigator,
  private val repository: BikeRepository,
  private val clock: Clock,
) : Presenter<RideUiState> {

  @Composable
  override fun present(): RideUiState {
    val detail by remember {
      repository.observeSession(StretchId(screen.stretchId))
    }
      .collectAsRetainedState(initial = null)
    return RideUiState(detail?.toModel(clock.now(), TimeZone.currentSystemDefault())) { event ->
      when (event) {
        RideEvent.Back -> navigator.pop()
        RideEvent.OpenDiagnostics -> navigator.goTo(DiagnosticsScreen())
      }
    }
  }
}
