package com.r0adkll.cassette.bikes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.r0adkll.cassette.bikes.summary.BikeStatus
import com.r0adkll.cassette.bikes.summary.ComponentRowModel
import com.r0adkll.cassette.bikes.ui.add.AddBikeStep
import com.r0adkll.cassette.bikes.ui.add.AddBikeUi
import com.r0adkll.cassette.bikes.ui.add.AddBikeUiState
import com.r0adkll.cassette.bikes.ui.add.FoundRow
import com.r0adkll.cassette.bikes.ui.add.FoundSystem
import com.r0adkll.cassette.bikes.ui.add.KnownSystem
import com.r0adkll.cassette.bikes.ui.add.MeterRow
import com.r0adkll.cassette.bikes.ui.add.WakeAndFound
import com.r0adkll.cassette.bikes.ui.add.WideAddBike
import com.r0adkll.cassette.bikes.ui.component.ComponentUi
import com.r0adkll.cassette.bikes.ui.component.ComponentUiState
import com.r0adkll.cassette.bikes.ui.component.HistoryRange
import com.r0adkll.cassette.bikes.ui.component.toModel
import com.r0adkll.cassette.bikes.ui.picker.BikeOption
import com.r0adkll.cassette.bikes.ui.picker.BikePicker
import com.r0adkll.cassette.bikes.ui.picker.ComponentOption
import com.r0adkll.cassette.bikes.ui.picker.ComponentPicker
import com.r0adkll.cassette.bikes.ui.rides.RideUi
import com.r0adkll.cassette.bikes.ui.rides.RideUiState
import com.r0adkll.cassette.bikes.ui.rides.RidesUi
import com.r0adkll.cassette.bikes.ui.rides.RidesUiState
import com.r0adkll.cassette.bikes.ui.rides.toModel
import com.r0adkll.cassette.bikes.ui.rides.toPanel
import com.r0adkll.cassette.bikes.ui.rides.toRides
import com.r0adkll.cassette.common.compose.LocalScreenLayout
import com.r0adkll.cassette.common.compose.SizeClasses
import com.r0adkll.cassette.common.compose.currentScreenLayout
import com.r0adkll.cassette.common.compose.theme.CassetteTheme
import com.r0adkll.cassette.common.compose.theme.StatusTone
import com.r0adkll.cassette.core.BikeSession
import com.r0adkll.cassette.core.BikeType
import com.r0adkll.cassette.settings.api.Tip
import java.io.File
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.skia.EncodedImageFormat

/** Renders the add-bike steps to `build/screens/`, light and dark, for review without a device. */
class ScreenRenderTest {
  private val out = File("build/screens").apply { mkdirs() }

  @Test
  fun addBikeSteps() {
    val rows =
      listOf(
        FoundRow("RD", "Rear derailleur", "Hub · reported", "78%", StatusTone.Good),
        FoundRow("FD", "Front derailleur", "Reported by the hub", "≈97%", StatusTone.Good),
        FoundRow("R", "Right shifter", "Reported by the hub", "2.94 V", StatusTone.Good),
        FoundRow("L", "Left shifter", "Reported by the hub", "2.95 V", StatusTone.Good),
      )
    val rd = FoundSystem(1405188718, "Rear derailleur", rows)
    val steps =
      listOf(
        "1-wake" to AddBikeStep.Wake(12, bluetoothReady = true, showTips = false),
        "2-found" to AddBikeStep.Found(listOf(rd)),
        "3-name" to AddBikeStep.Name("Road bike", BikeType.Road),
        "4-power" to
          AddBikeStep.PowerMeter(
            listOf(
              MeterRow("Quarq AGN12387", "Strong signal", 4),
              MeterRow("Quarq AGN20911", "Weak signal", 1),
            ),
            selected = "Quarq AGN12387",
          ),
        "5-fresh" to AddBikeStep.KeepFresh(bluetoothReady = true, saving = false),
      )
    // The tester's MTB (decision 0028): two hubs, each a system.
    val found =
      listOf(
        "2-listening" to AddBikeStep.Found(listOf(dropper), listening = true, listenSeconds = 4),
        "2-two-systems" to AddBikeStep.Found(listOf(dropper, shock)),
        "2-one-off" to AddBikeStep.Found(listOf(dropper, shock.copy(on = false))),
        "2-reading-two" to
          AddBikeStep.Found(listOf(dropper, shock.copy(components = emptyList(), reading = true))),
        "2-failed-one" to
          AddBikeStep.Found(listOf(dropper, shock.copy(components = emptyList(), failed = true))),
      )
    // Adding a system to a bike: waking (with the hub it has) and found.
    val known = listOf(KnownSystem("DP", "Dropper post", 1121114092))
    val system =
      listOf(
        "1-wake" to AddBikeStep.Wake(9, bluetoothReady = true, showTips = false, known = known),
        "1-wake-tips" to
          AddBikeStep.Wake(41, bluetoothReady = true, showTips = true, known = known),
        "2-found" to AddBikeStep.Found(listOf(shock)),
      )
    for (dark in listOf(true, false)) {
      val theme = if (dark) "dark" else "light"
      for ((name, step) in steps + found) {
        render("add-bike-$name-$theme", dark) { AddBikeUi(AddBikeUiState(step) {}) }
      }
      for ((name, step) in system) {
        render("add-system-$name-$theme", dark) {
          AddBikeUi(AddBikeUiState(step, toBike = "Mountain bike") {})
        }
      }
      // Unfolded, waking and found share a screen split at the hinge (decision 0014).
      val fold = RenderSize.Fold
      val hinge = Rect(fold.width.toFloat(), 0f, fold.width.toFloat(), fold.height * 2f)
      val wide =
        listOf(
          "1-wake" to AddBikeStep.Wake(38, bluetoothReady = true, showTips = false),
          "1-wake-tips" to AddBikeStep.Wake(38, bluetoothReady = true, showTips = true),
          "2-reading" to
            AddBikeStep.Found(listOf(rd.copy(components = emptyList(), reading = true))),
          "2-found" to AddBikeStep.Found(listOf(rd)),
        ) + found.take(3)
      for ((name, step) in wide) {
        render("add-bike-fold-$name-$theme", dark, fold) {
          WakeAndFound(AddBikeUiState(step) {}, hinge = hinge)
        }
      }
      for ((name, step) in system) {
        render("add-system-fold-$name-$theme", dark, fold) {
          WakeAndFound(AddBikeUiState(step, toBike = "Mountain bike") {}, hinge = hinge)
        }
      }
      // The steps after them split alike, at the hinge and down the middle of a tablet.
      for ((name, step) in steps.drop(2)) {
        render("add-bike-fold-$name-$theme", dark, fold) {
          WideAddBike(AddBikeUiState(step) {}, hinge = hinge)
        }
        render("add-bike-tablet-$name-$theme", dark, RenderSize.Tablet) {
          AddBikeUi(AddBikeUiState(step) {})
        }
      }
    }
  }

  @Test
  fun componentScreen() {
    for (dark in listOf(true, false)) {
      render("component-${if (dark) "dark" else "light"}", dark) {
        ComponentUi(ComponentUiState(sampleComponent) {})
      }
    }
  }

  /** The bike and component screens on an open fold and a tablet (decision 0014). */
  @Test
  fun largeScreens() {
    val bike = sampleBike
    // Charge soon: the front derailleur is low, so it takes the wide tile.
    val low =
      bike.copy(
        status =
          BikeStatus(
            StatusTone.Low,
            "Charge soon.",
            "Front derailleur at 18%, about 5 days left (est.)",
            "Seen 2 min ago",
          ),
        components =
          sampleRows.map {
            if (it.code == "FD") it.copy(value = "18%", level = 0.18f, tone = StatusTone.Low)
            else it
          },
        trends =
          sampleRows.associate { it.id to trendTo(if (it.code == "FD") 0.18f else it.level) },
      )
    for (size in listOf(RenderSize.Fold, RenderSize.Tablet)) {
      for (dark in listOf(true, false)) {
        val suffix = "${size.name.lowercase()}-${if (dark) "dark" else "light"}"
        render("bike-$suffix", dark, size) { BikeUi(bike) }
        render("bike-low-$suffix", dark, size) { BikeUi(low) }
        render("bike-title-$suffix", dark, size) {
          BikeUi(bike.copy(title = "Full tape. Press play."))
        }
        // The sheet open on the rear derailleur, drawn with the component screen's own UI.
        render("bike-sheet-$suffix", dark, size) {
          BikeDashboard(
            bike.copy(sheet = 1),
            rail = size == RenderSize.Tablet,
            sheetContent = {
              ComponentUi(ComponentUiState(sampleComponent, inSheet = true) {})
            },
          )
        }
        render("component-$suffix", dark, size) {
          ComponentUi(ComponentUiState(sampleComponent) {})
        }
      }
    }
    // An 11-inch iPad on its side: expanded by Material's size classes, large by iOS's, so the rail
    // (decision 0025).
    for (dark in listOf(true, false)) {
      val suffix = "ipad-landscape-${if (dark) "dark" else "light"}"
      val ipad = RenderSize.IpadLandscape
      render("bike-$suffix", dark, ipad, classes = SizeClasses.Apple) { BikeUi(bike) }
      render("bike-sheet-$suffix", dark, ipad, classes = SizeClasses.Apple) {
        BikeDashboard(
          bike.copy(sheet = 1),
          rail = true,
          sheetContent = { ComponentUi(ComponentUiState(sampleComponent, inSheet = true) {}) },
        )
      }
    }
  }

  /**
   * A phone on its side (decision 0021): two panes. And a short window too narrow for them, the
   * closed iPhone Duo on its side (decision 0024): the phone's column, the dashboard for the bike.
   */
  @Test
  fun phoneLandscape() {
    for ((prefix, size) in
      listOf(
        "landscape" to RenderSize.PhoneLandscape,
        "passport-landscape" to RenderSize.PassportLandscape,
      )) {
      phoneLandscape(prefix, size)
    }
  }

  private fun phoneLandscape(prefix: String, size: RenderSize) {
    val rows = sampleRows.take(4).map { FoundRow(it.code, it.name, it.source, it.value, it.tone) }
    for (dark in listOf(true, false)) {
      val theme = if (dark) "dark" else "light"
      render("$prefix-bike-$theme", dark, size) { BikeUi(sampleBike) }
      render("$prefix-bike-tip-$theme", dark, size) {
        BikeUi(sampleBike.copy(tip = Tip.entries.first()))
      }
      render("$prefix-bike-empty-$theme", dark, size) { BikeUi(BikeUiState.Empty {}) }
      render("$prefix-component-$theme", dark, size) {
        ComponentUi(ComponentUiState(sampleComponent) {})
      }
      val steps =
        listOf(
          "1-wake" to AddBikeStep.Wake(12, bluetoothReady = true, showTips = false),
          "1-wake-tips" to AddBikeStep.Wake(12, bluetoothReady = true, showTips = true),
          "2-found" to AddBikeStep.Found(listOf(FoundSystem(1405188718, "Rear derailleur", rows))),
          "2-two-systems" to AddBikeStep.Found(listOf(dropper, shock)),
          "3-name" to AddBikeStep.Name("Road bike", BikeType.Road),
          "4-power" to
            AddBikeStep.PowerMeter(
              listOf(MeterRow("Quarq AGN12387", "Strong signal", 4)),
              selected = "Quarq AGN12387",
            ),
          "5-fresh" to AddBikeStep.KeepFresh(bluetoothReady = true, saving = false),
        )
      for ((name, step) in steps) {
        render("$prefix-add-bike-$name-$theme", dark, size) { AddBikeUi(AddBikeUiState(step) {}) }
      }
    }
  }

  /** No bike yet: the phone's column, then split at the fold's hinge and on a tablet. */
  @Test
  fun emptyBike() {
    val fold = RenderSize.Fold
    for (dark in listOf(true, false)) {
      val theme = if (dark) "dark" else "light"
      render("bike-empty-$theme", dark) { BikeUi(BikeUiState.Empty {}) }
      render("bike-empty-fold-$theme", dark, fold) {
        WideEmptyBike(
          {},
          hinge = Rect(fold.width.toFloat(), 0f, fold.width.toFloat(), fold.height * 2f),
        )
      }
      render("bike-empty-tablet-$theme", dark, RenderSize.Tablet) { BikeUi(BikeUiState.Empty {}) }
    }
  }

  /** The tabletop refresh (iteration 10d): each state, with the fold across the middle. */
  @Test
  fun tabletop() {
    val bike =
      BikeUiState.Loaded(
        bikeId = 1,
        name = "Road bike",
        status =
          BikeStatus(
            StatusTone.Good,
            "All good.",
            "Next to charge: rear derailleur, in about 3 weeks (est.)",
            "Seen 2 h ago",
          ),
        components = sampleRows,
        lastRead = "2 h ago",
      ) {}
    val all = sampleRows.map { it.id }.toSet()
    val states =
      listOf(
        "1-ready" to bike,
        "2-listening" to bike.copy(refresh = RefreshButton.Scanning(52), heard = emptySet()),
        "3-reading" to bike.copy(refresh = RefreshButton.Scanning(41), heard = all.take(3).toSet()),
        "4-done" to
          bike.copy(
            refresh = RefreshButton.Done(19),
            heard = all,
            status = bike.status.copy(meta = "Seen just now"),
            lastRead = "just now",
          ),
        "5-done-partly" to bike.copy(refresh = RefreshButton.Done(60), heard = all.take(4).toSet()),
        "6-bluetooth-off" to bike.copy(refresh = RefreshButton.Unavailable),
      )
    val size = RenderSize.Tabletop
    for ((name, state) in states) {
      for (dark in listOf(true, false)) {
        // Late enough that Done has landed.
        render("tabletop-$name-${if (dark) "dark" else "light"}", dark, size, atMillis = 1_500) {
          BikeTabletop(state, foldTop = (size.height / 2).dp, foldBottom = (size.height / 2).dp)
        }
      }
    }
  }

  /**
   * Starting a tabletop refresh as a filmstrip: ready, then frames after Refresh as the circle
   * turns into the ring and the pulses start, so the motion can be checked without a device.
   */
  @Test
  fun tabletopStartFilmstrip() {
    val size = RenderSize.Tabletop
    val ready =
      BikeUiState.Loaded(
        bikeId = 1,
        name = "Road bike",
        status =
          BikeStatus(
            StatusTone.Good,
            "All good.",
            "Next to charge: rear derailleur, in about 3 weeks (est.)",
            "Seen 2 h ago",
          ),
        components = sampleRows,
        lastRead = "2 h ago",
      ) {}
    var state by mutableStateOf(ready)
    val scene =
      ImageComposeScene(width = size.width * 2, height = size.height * 2, density = Density(2f)) {
        CassetteTheme(darkTheme = true) {
          Box(Modifier.fillMaxSize().background(CassetteTheme.colors.background)) {
            BikeTabletop(state, foldTop = (size.height / 2).dp, foldBottom = (size.height / 2).dp)
          }
        }
      }
    var at = 0L
    fun advanceTo(millis: Long) {
      while (at < millis) {
        at = minOf(millis, at + 16)
        scene.render(at * 1_000_000L)
      }
    }
    advanceTo(1_000)
    state = ready.copy(refresh = RefreshButton.Scanning(60), heard = emptySet())
    val frames = listOf(0L, 150, 300, 450, 700, 1_000, 1_800, 3_000)
    val start = at
    for (frame in frames) {
      advanceTo(start + frame)
      // The countdown ticks once a second, as capture reports it.
      state = state.copy(refresh = RefreshButton.Scanning(60 - (frame / 1_000).toInt()))
      File(out, "tabletop-start-${frame.toString().padStart(4, '0')}ms.png")
        .writeBytes(scene.render(at * 1_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
    scene.close()
  }

  /**
   * The add-bike wake pulse as a filmstrip: rings leaving the Bluetooth circle as it beats, then
   * the hub answering, when the last rings finish and the circle settles green.
   */
  @Test
  fun wakePulseFilmstrip() {
    var step by
      mutableStateOf<AddBikeStep>(AddBikeStep.Wake(38, bluetoothReady = true, showTips = false))
    val scene =
      // Unfolded, where the pulse stays on screen once the hub answers.
      ImageComposeScene(width = 852 * 2, height = 883 * 2, density = Density(2f)) {
        CassetteTheme(darkTheme = true) {
          Box(Modifier.fillMaxSize().background(CassetteTheme.colors.background)) {
            WakeAndFound(AddBikeUiState(step) {}, hinge = Rect(852f, 0f, 852f, 883f * 2))
          }
        }
      }
    var at = 0L
    fun shoot(millis: Long, name: String) {
      while (at < millis) {
        at = minOf(millis, at + 16)
        scene.render(at * 1_000_000L)
      }
      File(out, "add-bike-pulse-$name.png")
        .writeBytes(scene.render(at * 1_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
    for (frame in listOf(60L, 150, 450, 900, 1_800, 3_000)) {
      shoot(frame, "${frame.toString().padStart(4, '0')}ms")
    }
    step =
      AddBikeStep.Found(
        listOf(FoundSystem(1405188718, "Rear derailleur", emptyList(), reading = true))
      )
    shoot(3_600, "found-0600ms")
    shoot(6_500, "found-3500ms")
    scene.close()
  }

  /** Thirty days falling to [level], with a charge on day 8 (sample data). */
  private fun trendTo(level: Float): List<Float> =
    listOf(0.62f, 0.58f, 0.55f, 0.51f, 0.48f, 0.44f, 0.41f, 0.37f) +
      (0..12).map { 0.99f + (level - 0.99f) * it / 12 }

  @Test
  fun bikeWithTip() {
    val rows =
      listOf(
        ComponentRowModel(
          1,
          "RD",
          "Rear derailleur",
          "Reported · fw 2.55.8",
          "78%",
          0.78f,
          StatusTone.Good,
        ),
        ComponentRowModel(
          2,
          "FD",
          "Front derailleur",
          "Estimated from 7.40 V",
          "≈11%",
          0.11f,
          StatusTone.Low,
        ),
      )
    for (tip in Tip.entries) {
      for (dark in listOf(true, false)) {
        render("bike-tip-${tip.name.lowercase()}-${if (dark) "dark" else "light"}", dark) {
          BikeUi(
            BikeUiState.Loaded(
              bikeId = 1,
              name = "Road bike",
              status =
                BikeStatus(
                  StatusTone.Low,
                  "Charge soon.",
                  "Front derailleur at ≈11%.",
                  "Seen 2 min ago",
                ),
              components = rows,
              tip = tip,
            ) {}
          )
        }
      }
    }
  }

  /** Decision 0015: a playful title that breaks after its inner punctuation. */
  @Test
  fun bikeWithPlayfulTitle() {
    val rows =
      listOf(
        ComponentRowModel(
          1,
          "RD",
          "Rear derailleur",
          "Reported · fw 2.55.8",
          "78%",
          0.78f,
          StatusTone.Good,
        )
      )
    for (title in listOf("Full tape. Press play.", "No single-speed today.")) {
      for (dark in listOf(true, false)) {
        val slug = title.lowercase().replace(Regex("[^a-z]+"), "-").trim('-')
        render("bike-title-$slug-${if (dark) "dark" else "light"}", dark) {
          BikeUi(
            BikeUiState.Loaded(
              bikeId = 1,
              name = "Road bike",
              status =
                BikeStatus(
                  StatusTone.Good,
                  "All good.",
                  "Lowest: rear derailleur, 78%.",
                  "Seen 2 min ago",
                ),
              title = title,
              components = rows,
            ) {}
          )
        }
      }
    }
  }

  /**
   * Switching bikes on a phone (decision 0026): the bikes pill in the top bar, saying when another
   * bike needs charging, and the bikes sheet it opens, upright and on its side.
   */
  @Test
  fun bikeSwitcher() {
    val bikes =
      listOf(
        BikeChoice(1, "Road bike", StatusTone.Good, "2 min ago", "Lowest: rear derailleur, 78%."),
        BikeChoice(
          2,
          "Gravel bike",
          StatusTone.Low,
          "3 days ago",
          "Front derailleur at 18%, about 5 days left (est.)",
        ),
        BikeChoice(3, "Commuter", StatusTone.Good, "Yesterday", "Lowest: right shifter, 2.89 V."),
      )
    val low = sampleBike.copy(bikes = bikes)
    val critical =
      sampleBike.copy(
        bikes =
          bikes.map {
            if (it.id == 2L) it.copy(tone = StatusTone.Critical, summary = "Rear derailleur at 4%.")
            else it
          }
      )
    val good = sampleBike.copy(bikes = bikes.map { it.copy(tone = StatusTone.Good) })
    for (dark in listOf(true, false)) {
      val theme = if (dark) "dark" else "light"
      render("bike-bikes-pill-$theme", dark) { BikeUi(low) }
      render("bike-bikes-pill-critical-$theme", dark) { BikeUi(critical) }
      render("bike-bikes-pill-good-$theme", dark) { BikeUi(good) }
      // Too narrow for CHARGE NOW beside the buttons: the icon and number stay.
      render("bike-bikes-pill-critical-small-$theme", dark, RenderSize.SmallPhone) {
        BikeUi(critical)
      }
      for ((prefix, size) in
        listOf("bike" to RenderSize.Phone, "landscape-bike" to RenderSize.PhoneLandscape)) {
        render("$prefix-bikes-sheet-$theme", dark, size) {
          Box(Modifier.fillMaxSize()) {
            BikeUi(low)
            BikesSheet(low, open = true, onClose = {})
          }
        }
      }
    }
  }

  @Test
  fun widgetBikePicker() {
    val options =
      listOf(
        BikeOption(null, "Default bike", "Follows Settings · now Road bike", null),
        BikeOption(1, "Road bike", "Charge soon. Seen 2 min ago", StatusTone.Low),
        BikeOption(2, "Gravel bike", "All good. Seen 3 days ago", StatusTone.Good),
      )
    for ((size, name) in pickerSizes) {
      for (dark in listOf(true, false)) {
        render("widget-bike-picker$name-${if (dark) "dark" else "light"}", dark, size) {
          BikePicker(options, selected = 2, onPick = {}, onClose = {})
        }
      }
    }
  }

  @Test
  fun widgetComponentPicker() {
    val options =
      listOf(
        ComponentOption(null, null, "Weakest", "Whichever is lowest · now RD 78%", null, null),
        ComponentOption(
          "REAR_DERAILLEUR",
          "RD",
          "Rear derailleur",
          "Reported · fw 2.55.8",
          "78%",
          StatusTone.Good,
        ),
        ComponentOption(
          "FRONT_DERAILLEUR",
          "FD",
          "Front derailleur",
          "Estimated from 8.09 V",
          "≈96%",
          StatusTone.Good,
        ),
        ComponentOption(
          "LEFT_SHIFTER",
          "L",
          "Left shifter",
          "Coin cell",
          "2.91 V",
          StatusTone.Good,
        ),
        ComponentOption(
          "RIGHT_SHIFTER",
          "R",
          "Right shifter",
          "Coin cell",
          "2.89 V",
          StatusTone.Good,
        ),
        ComponentOption(
          "POWER_METER",
          "PM",
          "Power meter",
          "Reported by the power meter",
          "92%",
          StatusTone.Good,
        ),
      )
    for ((size, name) in pickerSizes) {
      for (dark in listOf(true, false)) {
        render("widget-component-picker$name-${if (dark) "dark" else "light"}", dark, size) {
          ComponentPicker("Road bike", options, selected = null, onPick = {}, onBack = {})
        }
      }
    }
    render("widget-component-picker-picked-dark", true) {
      ComponentPicker("Road bike", options, selected = "POWER_METER", onPick = {}, onBack = {})
    }
  }

  /**
   * Rides (decision 0030): the list, a ride, and the component screens' charts, at every size. The
   * list opens a ride beside it on a fold and a tablet.
   */
  @Test
  fun rides() {
    val f = RideFixtures
    val rides = f.all.toRides(f.bike.name, f.byId, f.now, f.zone)
    val ride = f.session(f.longRide).toModel(f.now, f.zone)
    val sizes =
      listOf(
        Triple("", RenderSize.Phone, SizeClasses.Material),
        Triple("-landscape", RenderSize.PhoneLandscape, SizeClasses.Material),
        Triple("-passport-landscape", RenderSize.PassportLandscape, SizeClasses.Material),
        Triple("-fold", RenderSize.Fold, SizeClasses.Material),
        Triple("-tablet", RenderSize.Tablet, SizeClasses.Material),
        Triple("-ipad-landscape", RenderSize.IpadLandscape, SizeClasses.Apple),
      )
    for ((suffix, size, classes) in sizes) {
      for (dark in listOf(true, false)) {
        val theme = if (dark) "dark" else "light"
        render("rides$suffix-$theme", dark, size, classes = classes) {
          RidesUi(RidesUiState(rides, selected = f.longRide.stretch.id.value, detail = ride) {})
        }
        render("ride$suffix-$theme", dark, size, classes = classes) { RideUi(RideUiState(ride) {}) }
      }
    }
    val drive = f.all.first { !it.isRide && it.duration > 30.minutes }
    val fd = f.componentDetail(f.fd, counts = false).toModel(HistoryRange.Month, f.now, f.zone)
    val quarter =
      f.componentDetail(f.rd, counts = true, days = 90).toModel(HistoryRange.Quarter, f.now, f.zone)
    for (dark in listOf(true, false)) {
      val theme = if (dark) "dark" else "light"
      render("ride-not-a-ride-$theme", dark) {
        RideUi(RideUiState(f.session(drive).toModel(f.now, f.zone)) {})
      }
      render("rides-empty-$theme", dark) {
        RidesUi(
          RidesUiState(emptyList<BikeSession>().toRides(f.bike.name, f.byId, f.now, f.zone)) {}
        )
      }
      render("component-fd-$theme", dark) { ComponentUi(ComponentUiState(fd) {}) }
      render("component-90d-$theme", dark) { ComponentUi(ComponentUiState(quarter) {}) }
    }
  }

  /** The widget pickers' sizes: a phone, then split in two from a phone on its side up. */
  private val pickerSizes =
    listOf(
      RenderSize.Phone to "",
      RenderSize.PhoneLandscape to "-landscape",
      RenderSize.PassportLandscape to "-passport-landscape",
      RenderSize.Fold to "-fold",
      RenderSize.Tablet to "-tablet",
    )

  private fun render(
    name: String,
    dark: Boolean,
    size: RenderSize = RenderSize.Phone,
    atMillis: Long = 100,
    classes: SizeClasses = SizeClasses.Material,
    content: @Composable () -> Unit,
  ) {
    val scene =
      ImageComposeScene(width = size.width * 2, height = size.height * 2, density = Density(2f)) {
        CassetteTheme(darkTheme = dark) {
          // The scene is the window, so its size class picks the layout as on a device.
          CompositionLocalProvider(LocalScreenLayout provides currentScreenLayout(classes)) {
            Box(Modifier.fillMaxSize().background(CassetteTheme.colors.background)) { content() }
          }
        }
      }
    repeat(4) { scene.render(it * 16_000_000L) }
    // Steps up to the frame, so animations that start on the first frames get there.
    (100L..atMillis step 100).forEach { scene.render(it * 1_000_000L) }
    File(out, "$name.png")
      .writeBytes(scene.render(atMillis * 1_000_000L).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    scene.close()
  }

  /**
   * Window sizes in dp. The fold's is its panel at the density it seems to use (the first build put
   * it over 840 dp); not yet read off the device.
   */
  private enum class RenderSize(val width: Int, val height: Int) {
    Phone(412, 892),
    /** A small phone, 360 dp wide (many Android phones at their default display size). */
    SmallPhone(360, 780),
    Fold(852, 883),
    Tablet(1280, 800),
    /** The open fold turned so its hinge runs across, standing half open. */
    Tabletop(883, 852),
    /** A phone on its side: compact height, so still the phone layouts. */
    PhoneLandscape(892, 412),
    /**
     * A passport-shaped fold's outer screen on its side: the iPhone Duo closed, 678 × 466 pt.
     * Compact height but only medium width, too narrow to split: the phone's column, and the
     * dashboard for the bike (decision 0024).
     */
    PassportLandscape(678, 466),
    /** An 11-inch iPad on its side, 1180 × 820 pt: rendered with iOS's size classes. */
    IpadLandscape(1180, 820),
  }

  private val sampleBike
    get() =
      BikeUiState.Loaded(
        bikeId = 1,
        name = "Road bike",
        status =
          BikeStatus(
            StatusTone.Good,
            "All good.",
            "Next to charge: rear derailleur, in about 3 weeks (est.)",
            "Seen 2 min ago",
          ),
        components = sampleRows,
        bikes =
          listOf(
            BikeChoice(1, "Road bike", StatusTone.Good, "2 min ago"),
            BikeChoice(2, "Gravel bike", StatusTone.Good, "3 days ago"),
          ),
        trends = sampleRows.associate { it.id to trendTo(it.level) },
        rides = RideFixtures.all.toPanel(RideFixtures.byId, RideFixtures.now, RideFixtures.zone),
      ) {}

  private val sampleRows =
    listOf(
      ComponentRowModel(
        1,
        "RD",
        "Rear derailleur",
        "Reported · fw 2.55.8",
        "78%",
        0.78f,
        StatusTone.Good,
      ),
      ComponentRowModel(
        2,
        "FD",
        "Front derailleur",
        "Estimated from 8.09 V",
        "≈96%",
        0.96f,
        StatusTone.Good,
      ),
      ComponentRowModel(
        3,
        "L",
        "Left shifter",
        "CR2032 coin cell",
        "2.91 V",
        0.89f,
        StatusTone.Good,
      ),
      ComponentRowModel(
        4,
        "R",
        "Right shifter",
        "CR2032 coin cell",
        "2.89 V",
        0.86f,
        StatusTone.Good,
      ),
      ComponentRowModel(5, "PM", "Power meter", "Quarq DZero", "85%", 0.85f, StatusTone.Good),
    )

  /** The rear derailleur over the fixture's month of rides (decision 0030). */
  private val sampleComponent
    get() =
      RideFixtures.componentDetail(RideFixtures.rd, counts = true)
        .toModel(HistoryRange.Month, RideFixtures.now, RideFixtures.zone)

  /** The tester's MTB, from their diagnostics export (decision 0028): the dropper's system. */
  private val dropper =
    FoundSystem(
      1121114092,
      "Dropper post",
      listOf(
        FoundRow("DP", "Dropper post", "Hub · reported", "31%", StatusTone.Good),
        FoundRow("FK", "Fork", "Reported by the hub", "≈54%", StatusTone.Good),
        FoundRow("R", "Right pod", "Reported by the hub", "2.70 V", StatusTone.Good),
      ),
    )

  /** And the rear shock's. */
  private val shock =
    FoundSystem(
      1013571428,
      "Rear shock",
      listOf(
        FoundRow("SH", "Rear shock", "Hub · reported", "100%", StatusTone.Good),
        FoundRow("RD", "Rear derailleur", "Reported by the hub", "≈100%", StatusTone.Good),
        FoundRow("R", "Right AXS controller", "Reported by the hub", "3.00 V", StatusTone.Good),
      ),
    )
}
