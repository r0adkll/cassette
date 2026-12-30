package com.r0adkll.cassette.bikes.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.r0adkll.cassette.bikes.summary.ComponentRowModel
import com.r0adkll.cassette.bikes.summary.weakest
import com.r0adkll.cassette.bikes.ui.component.SheetGutter
import com.r0adkll.cassette.bikes.ui.rides.RidesPanel
import com.r0adkll.cassette.bikes.ui.rides.WideRidesPanel
import com.r0adkll.cassette.common.compose.LocalAppUpdates
import com.r0adkll.cassette.common.compose.UpdateStatus
import com.r0adkll.cassette.common.compose.components.BarAction
import com.r0adkll.cassette.common.compose.components.BikeChip
import com.r0adkll.cassette.common.compose.components.BikeRailItem
import com.r0adkll.cassette.common.compose.components.ComponentTile
import com.r0adkll.cassette.common.compose.components.FloatingTopBar
import com.r0adkll.cassette.common.compose.components.Kicker
import com.r0adkll.cassette.common.compose.components.LocalTopBarShown
import com.r0adkll.cassette.common.compose.components.RailAddButton
import com.r0adkll.cassette.common.compose.components.RailLink
import com.r0adkll.cassette.common.compose.components.StatusBlockButton
import com.r0adkll.cassette.common.compose.components.StatusBlockMeta
import com.r0adkll.cassette.common.compose.components.StatusBlockText
import com.r0adkll.cassette.common.compose.components.TopBarActions
import com.r0adkll.cassette.common.compose.components.TopBarButtonSize
import com.r0adkll.cassette.common.compose.components.TopBarNavigation
import com.r0adkll.cassette.common.compose.components.WideStatusBlock
import com.r0adkll.cassette.common.compose.endPane
import com.r0adkll.cassette.common.compose.icons.LucideIcons
import com.r0adkll.cassette.common.compose.safeDrawingEnds
import com.r0adkll.cassette.common.compose.safeDrawingSides
import com.r0adkll.cassette.common.compose.startPane
import com.r0adkll.cassette.common.compose.theme.CassetteTheme
import com.r0adkll.cassette.common.screens.ComponentScreen
import com.slack.circuit.foundation.CircuitContent
import com.slack.circuit.foundation.NavEvent

/**
 * The bike screen on an open foldable or a tablet (decision 0014): the status block with Refresh
 * inside it, then the components as tiles, the one to charge next on a wide tile. With [rail]
 * (large windows) the bikes are listed on the left; otherwise they are chips in the top bar.
 *
 * Tapping a tile opens the component in a sheet over the dashboard, which never re-lays out.
 * [sheetContent] draws the component; renders pass their own, since the app's runs its presenter.
 */
@Composable
internal fun BikeDashboard(
  state: BikeUiState.Loaded,
  rail: Boolean,
  modifier: Modifier = Modifier,
  sheetContent: @Composable (componentId: Long) -> Unit = { id ->
    ComponentInSheet(id, state.eventSink)
  },
) {
  Box(modifier.fillMaxSize()) {
    Dashboard(state, rail)
    ComponentSheet(state, rail, sheetContent)
  }
}

@Composable
private fun Dashboard(state: BikeUiState.Loaded, rail: Boolean) {
  val update by LocalAppUpdates.current.status.collectAsState()
  val updateWaiting = update is UpdateStatus.Available
  val gutter = if (rail) 28.dp else 24.dp
  val sink = state.eventSink
  // The rail, its divider and the scrolling content run under the system bars (decision 0016).
  Row(Modifier.fillMaxSize()) {
    if (rail) {
      BikeRail(
        state,
        updateWaiting,
        Modifier.fillMaxHeight().startPane().safeDrawingPadding().width(240.dp),
      )
      Box(Modifier.width(1.dp).fillMaxHeight().background(CassetteTheme.colors.line))
    }
    Box(Modifier.weight(1f).fillMaxHeight().then(if (rail) Modifier.endPane() else Modifier)) {
      // The status block's colour runs under a bar at the side (the iPhone Duo's); its text and
      // everything else stay clear of it.
      val sides = Modifier.safeDrawingSides().padding(horizontal = gutter)
      Column(
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .safeDrawingEnds()
          .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (rail) {
          Text(
            state.name,
            style = CassetteTheme.type.display,
            color = CassetteTheme.colors.text,
            modifier = sides,
          )
        } else {
          // The wordmark scrolls; the bikes float in the top bar below.
          Box(
            sides.height(TopBarButtonSize),
            contentAlignment = Alignment.CenterStart,
          ) {
            Kicker("Cassette")
          }
        }
        // Screen readers get the plain title (decision 0015).
        WideStatusBlock(
          state.title,
          state.status.tone,
          kicker = state.name.takeUnless { rail },
          titleDescription = state.status.headline,
          horizontalPadding = gutter,
          asideWidth = if (rail) 260.dp else 220.dp,
          content = { StatusBlockText(state.status.summary) },
          aside = {
            StatusBlockMeta(state.status.meta)
            BlockRefresh(state.refresh, onClick = { sink(BikeEvent.Refresh) })
          },
        )
        ComponentGrid(
          state,
          columns = if (rail) 3 else 2,
          gap = if (rail) 12.dp else 10.dp,
          modifier = sides,
        )
        state.rides?.let {
          Box(sides) {
            // The open fold's pane is too narrow for the tile's three columns.
            if (rail) WideRidesPanel(it, onClick = { sink(BikeEvent.OpenRides) })
            else RidesPanel(it, onClick = { sink(BikeEvent.OpenRides) })
          }
        }
        state.tip?.let { tip ->
          Box(sides) {
            TipPanel(
              tip,
              onAccept = { sink(BikeEvent.AcceptTip(tip)) },
              onDismiss = { sink(BikeEvent.DismissTip(tip)) },
            )
          }
        }
      }
      // The bikes, Add bike and Settings float over the content (iteration 14; the rail has its
      // own). The sheet covers them, and iOS's glass would draw over it, so they hide meanwhile.
      if (!rail)
        CompositionLocalProvider(
          LocalTopBarShown provides (LocalTopBarShown.current && state.sheet == null)
        ) {
          FloatingTopBar(
            Modifier.safeDrawingPadding().padding(horizontal = gutter, vertical = 24.dp)
          ) {
            // Keeps the wordmark clear: it stays in the content and scrolls under the bikes.
            Kicker("Cassette", Modifier.alpha(0f).clearAndSetSemantics {})
            BikeChips(state, Modifier.weight(1f))
            TopBarActions(
              listOf(
                BarAction(LucideIcons.BikePlus, "Add bike") { sink(BikeEvent.AddBike) },
                BarAction(
                  LucideIcons.Settings,
                  if (updateWaiting) "Settings, app update available" else "Settings",
                  badge = updateWaiting,
                ) {
                  sink(BikeEvent.OpenSettings)
                },
              )
            )
          }
        }
    }
  }
}

/** The bikes, then Add bike, then Settings at the foot. */
@Composable
private fun BikeRail(state: BikeUiState.Loaded, updateWaiting: Boolean, modifier: Modifier) {
  val sink = state.eventSink
  Column(
    modifier.padding(horizontal = 14.dp, vertical = 24.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      Modifier.height(44.dp).padding(horizontal = 8.dp),
      contentAlignment = Alignment.CenterStart,
    ) {
      Kicker("Cassette")
    }
    Kicker("Bikes", Modifier.padding(start = 8.dp, top = 10.dp, bottom = 4.dp))
    // The bikes and Add bike take the rest of the height, so Settings stays at the foot. A second
    // weight beside the list would split the space with it and float Settings mid-rail.
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        state.choices().forEach { bike ->
          BikeRailItem(
            bike.name,
            bike.tone,
            bike.seen,
            selected = bike.id == state.bikeId,
            onClick = { sink(BikeEvent.SelectBike(bike.id)) },
          )
        }
      }
      RailAddButton(
        "Add bike",
        onClick = { sink(BikeEvent.AddBike) },
        Modifier.padding(top = 6.dp),
      )
    }
    RailLink(
      LucideIcons.Settings,
      if (updateWaiting) "Settings, app update available" else "Settings",
      onClick = { sink(BikeEvent.OpenSettings) },
      badge = updateWaiting,
    )
  }
}

/**
 * The open foldable's bikes, a chip each, in the floating top bar before Add bike and Settings, so
 * they stay when the content scrolls. More than fit scroll sideways.
 */
@Composable
private fun BikeChips(state: BikeUiState.Loaded, modifier: Modifier) {
  val sink = state.eventSink
  Row(
    modifier.horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    state.choices().forEach { bike ->
      BikeChip(
        bike.name,
        bike.tone,
        selected = bike.id == state.bikeId,
        onClick = { sink(BikeEvent.SelectBike(bike.id)) },
      )
    }
  }
}

/**
 * The tiles: the component to charge next first, on a tile two columns wide with a taller trend,
 * then the rest in [columns] columns.
 */
@Composable
private fun ComponentGrid(
  state: BikeUiState.Loaded,
  columns: Int,
  gap: Dp,
  modifier: Modifier = Modifier,
) {
  val next = state.components.weakest()
  val ordered = listOfNotNull(next) + state.components.filter { it != next }
  BoxWithConstraints(modifier) {
    val cell = (maxWidth - gap * (columns - 1)) / columns
    val wide = cell * 2 + gap
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
      // The wide tile fills two columns, so the first row holds one fewer.
      val firstRow = ordered.take(columns - 1)
      val rest = ordered.drop(columns - 1).chunked(columns)
      (listOf(firstRow) + rest).forEachIndexed { rowIndex, row ->
        Row(
          Modifier.height(IntrinsicSize.Min),
          horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
          row.forEachIndexed { i, component ->
            val isWide = rowIndex == 0 && i == 0
            Tile(
              component,
              trend = state.trends[component.id].orEmpty(),
              nextToCharge = isWide && component == next,
              trendHeight = if (isWide) 64.dp else 44.dp,
              modifier = Modifier.width(if (isWide) wide else cell).fillMaxHeight(),
              selected = state.sheet == component.id,
              onClick = { state.eventSink(BikeEvent.ShowComponent(component.id)) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun Tile(
  component: ComponentRowModel,
  trend: List<Float>,
  nextToCharge: Boolean,
  trendHeight: Dp,
  modifier: Modifier,
  selected: Boolean,
  onClick: () -> Unit,
) {
  ComponentTile(
    code = component.code,
    name = component.name,
    source = if (nextToCharge) "Next to charge · ${component.source}" else component.source,
    value = component.value,
    level = component.level,
    tone = component.tone,
    trend = trend,
    trendHeight = trendHeight,
    modifier = modifier,
    selected = selected,
    onClick = onClick,
  )
}

/** Material's emphasized curves: the sheet decelerates in and accelerates out. */
internal val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
internal val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
internal const val SheetInMillis = 340
internal const val SheetOutMillis = 220

private val SheetShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)

/**
 * The component sheet, sliding in from the right edge. On the open foldable it covers about three
 * quarters of the width and dims the dashboard strip left showing, which closes it when tapped.
 * With the rail it is 480 dp wide and not dimmed, so tapping another tile switches it. System back
 * closes it either way.
 */
@Composable
private fun BoxScope.ComponentSheet(
  state: BikeUiState.Loaded,
  rail: Boolean,
  content: @Composable (componentId: Long) -> Unit,
) {
  val colors = CassetteTheme.colors
  val sink = state.eventSink
  val open = state.sheet
  // Keeps the last component drawn while the sheet slides out.
  val shown = remember { Held<Long?>(null) }
  if (open != null) shown.value = open

  NavigationBackHandler(
    rememberNavigationEventState(NavigationEventInfo.None),
    isBackEnabled = open != null,
    onBackCompleted = { sink(BikeEvent.CloseSheet) },
  )

  // The scrim and the sheet run under the system bars (decision 0016). The sheet pads its header
  // below the top bar and clear of the end one; the component scrolls under the bottom bar and pads
  // its own content clear of it and the end one, which its status block's colour runs under.
  Box(Modifier.matchParentSize()) {
    if (!rail) {
      AnimatedVisibility(
        open != null,
        enter = fadeIn(tween(SheetInMillis)),
        exit = fadeOut(tween(SheetOutMillis)),
      ) {
        Box(
          Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.22f))
            .clickable(
              interactionSource = null,
              indication = null,
              onClickLabel = "Close component",
              onClick = { sink(BikeEvent.CloseSheet) },
            )
        )
      }
    }

    AnimatedVisibility(
      open != null,
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .fillMaxHeight()
          .then(if (rail) Modifier.width(480.dp) else Modifier.fillMaxWidth(0.76f)),
      enter = slideInHorizontally(tween(SheetInMillis, easing = EmphasizedDecelerate)) { it },
      exit = slideOutHorizontally(tween(SheetOutMillis, easing = EmphasizedAccelerate)) { it },
    ) {
      val id = shown.value ?: return@AnimatedVisibility
      // No border: it would frame the status block, which runs to the sheet's edges. The shadow
      // and the panel colour set the sheet apart.
      Column(
        Modifier.fillMaxSize()
          .shadow(16.dp, SheetShape)
          .clip(SheetShape)
          .background(colors.panel)
          .endPane()
          .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
          .padding(top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        SheetHeader(state, id, Modifier.safeDrawingSides().padding(horizontal = SheetGutter))
        key(id) { Box(Modifier.weight(1f)) { content(id) } }
      }
    }
  }
}

/**
 * Close, which component of how many, and previous and next to step through them. The buttons go in
 * the system's bar where there is one (a sheet from the right edge gets it on the iPhone Duo), and
 * give it back as the sheet starts to close.
 */
@Composable
private fun SheetHeader(state: BikeUiState.Loaded, id: Long, modifier: Modifier) {
  val sink = state.eventSink
  val components = state.components
  val index = components.indexOfFirst { it.id == id }.coerceAtLeast(0)
  val count = components.size
  Row(
    modifier.heightIn(min = TopBarButtonSize),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    CompositionLocalProvider(
      LocalTopBarShown provides (LocalTopBarShown.current && state.sheet != null)
    ) {
      TopBarNavigation(LucideIcons.X, "Close", onClick = { sink(BikeEvent.CloseSheet) })
      Kicker(
        "${components.getOrNull(index)?.code.orEmpty()} · ${index + 1} of $count",
        Modifier.weight(1f).padding(start = 4.dp),
      )
      if (count > 1) {
        TopBarActions(
          listOf(
            BarAction(LucideIcons.ChevronLeft, "Previous component") {
              sink(BikeEvent.ShowComponent(components[(index + count - 1) % count].id))
            },
            BarAction(LucideIcons.ChevronRight, "Next component") {
              sink(BikeEvent.ShowComponent(components[(index + 1) % count].id))
            },
          )
        )
      }
    }
  }
}

/** The app's sheet body: the component screen itself, whose back closes the sheet. */
@Composable
private fun ComponentInSheet(id: Long, sink: (BikeEvent) -> Unit) {
  CircuitContent(
    ComponentScreen(id, inSheet = true),
    onNavEvent = { event ->
      if (event is NavEvent.Pop) sink(BikeEvent.CloseSheet)
      else sink(BikeEvent.SheetNavigation(event))
    },
  )
}

/** A value kept across recompositions without causing them. */
private class Held<T>(var value: T)

/** Refresh inside the status block: the same three states as the phone's button. */
@Composable
private fun BlockRefresh(refresh: RefreshButton, onClick: () -> Unit) {
  when (refresh) {
    RefreshButton.Idle,
    is RefreshButton.Done -> StatusBlockButton("Refresh now", onClick, trailing = "60 s")
    is RefreshButton.Scanning ->
      StatusBlockButton(
        "Wake the bike",
        onClick = {},
        icon = LucideIcons.BluetoothSearching,
        trailing = "0:${refresh.secondsLeft.toString().padStart(2, '0')}",
      )
    RefreshButton.Unavailable ->
      StatusBlockButton("Turn on Bluetooth", onClick, icon = LucideIcons.Bluetooth)
  }
}

/** The bikes to switch between; just this one until the list has loaded. */
internal fun BikeUiState.Loaded.choices(): List<BikeChoice> = bikes.ifEmpty {
  listOf(BikeChoice(bikeId, name, status.tone, status.meta.removePrefix("Seen "), status.summary))
}
