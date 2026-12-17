package com.r0adkll.cassette.bikes.ui

import com.r0adkll.cassette.bikes.api.BikeOverview
import com.r0adkll.cassette.bikes.api.BikeRepository
import com.r0adkll.cassette.bikes.api.ComponentDetail
import com.r0adkll.cassette.bikes.ui.add.ADD_SYSTEM_STEPS
import com.r0adkll.cassette.bikes.ui.add.AddBikeEvent
import com.r0adkll.cassette.bikes.ui.add.AddBikePresenter
import com.r0adkll.cassette.bikes.ui.add.AddBikeStep
import com.r0adkll.cassette.bikes.ui.add.AddBikeUiState
import com.r0adkll.cassette.capture.api.BikeDiscovery
import com.r0adkll.cassette.capture.api.CaptureController
import com.r0adkll.cassette.capture.api.CaptureEvent
import com.r0adkll.cassette.capture.api.CaptureLog
import com.r0adkll.cassette.capture.api.Discovered
import com.r0adkll.cassette.capture.api.FoundHub
import com.r0adkll.cassette.capture.api.FoundPowerMeter
import com.r0adkll.cassette.capture.api.HubDetails
import com.r0adkll.cassette.capture.api.KnownHub
import com.r0adkll.cassette.capture.api.RefreshProgress
import com.r0adkll.cassette.common.screens.AddBikeScreen
import com.r0adkll.cassette.common.screens.BikeScreen
import com.r0adkll.cassette.core.Bike
import com.r0adkll.cassette.core.BikeId
import com.r0adkll.cassette.core.BikeType
import com.r0adkll.cassette.core.ComponentId
import com.r0adkll.cassette.protocol.AdvertBattery
import com.r0adkll.cassette.protocol.BatteryStatus
import com.r0adkll.cassette.protocol.ComponentKind
import com.r0adkll.cassette.protocol.SystemComponent
import com.r0adkll.cassette.protocol.SystemTable
import com.slack.circuit.test.FakeNavigator
import com.slack.circuit.test.test
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest

class AddBikePresenterTest {
  private val hub =
    FoundHub(
      1405188718,
      "AA:BB",
      ComponentKind.REAR_DERAILLEUR,
      1066,
      -55,
      AdvertBattery(7_870, 78, BatteryStatus.OK),
      "2.55.8",
    )
  private val table =
    SystemTable(
      1405188718,
      listOf(
        SystemComponent(0x80, 1002, 1315137227, BatteryStatus.OK, 8_087, 0, 0, 0),
        SystemComponent(0x81, 1066, 1405188718, BatteryStatus.OK, 7_884, 0, 0, 12_324),
      ),
    )
  private val found = MutableStateFlow(Discovered(emptyList(), emptyList()))
  private var added: Triple<String, BikeType, FoundPowerMeter?>? = null
  private var addedHubs: List<Long> = emptyList()
  private var addedTo: BikeId? = null
  private val discovery =
    object : BikeDiscovery {
      override fun discover(): Flow<Discovered> = found

      override suspend fun readHub(hub: FoundHub) =
        HubDetails(hub, tables[hub.serial] ?: table, null)

      override suspend fun addBike(
        name: String,
        type: BikeType,
        hubs: List<HubDetails>,
        powerMeter: FoundPowerMeter?,
      ): BikeId {
        added = Triple(name, type, powerMeter)
        addedHubs = hubs.map { it.hub.serial }
        return BikeId(42)
      }

      override suspend fun addSystems(bike: BikeId, hubs: List<HubDetails>) {
        addedTo = bike
        addedHubs = hubs.map { it.hub.serial }
      }
    }

  // The tester's MTB (decision 0028): the dropper's system and the rear shock's.
  private val dropper = hubOf(DROPPER, ComponentKind.DROPPER_POST, rssi = -56)
  private val shock = hubOf(SHOCK, ComponentKind.REAR_SHOCK, rssi = -58)
  private val tables =
    mapOf(
      DROPPER to
        SystemTable(
          DROPPER,
          listOf(
            SystemComponent(0x84, 1019, DROPPER, BatteryStatus.OK, 7_579, 0, 0, 0),
            SystemComponent(0x82, 1086, 1151498210, BatteryStatus.OK, 7_718, 0, 0, 0),
            SystemComponent(115, 1073, 1346282619, BatteryStatus.OK, 2_701, 0, 0, 0),
          ),
        ),
      SHOCK to
        SystemTable(
          SHOCK,
          listOf(
            SystemComponent(0x83, 1085, SHOCK, BatteryStatus.OK, 8_096, 0, 0, 0),
            // The tester's shock lists the dropper too, with an older voltage than its own.
            SystemComponent(0x84, 1019, DROPPER, BatteryStatus.OK, 7_606, 0, 0, 0),
            SystemComponent(0x81, 1013, 1224168767, BatteryStatus.OK, 8_249, 0, 0, 0),
            SystemComponent(4, 1016, 1224155901, BatteryStatus.OK, 2_996, 0, 0, 0),
          ),
        ),
    )
  private val bikes =
    object : BikeRepository {
      override fun observeBikes(): Flow<List<Bike>> =
        flowOf(
          listOf(
            Bike(
              BikeId(7),
              "Mountain bike",
              BikeType.Mtb,
              null,
              DROPPER,
              Instant.fromEpochMilliseconds(0),
              null,
            )
          )
        )

      override fun observeOverview(id: BikeId?): Flow<BikeOverview?> = emptyFlow()

      override fun observeComponent(id: ComponentId, since: Instant) = emptyFlow<ComponentDetail?>()

      override fun observeSessions(id: BikeId, since: Instant) =
        emptyFlow<List<com.r0adkll.cassette.core.BikeSession>>()

      override fun observeSession(id: com.r0adkll.cassette.core.StretchId) =
        emptyFlow<com.r0adkll.cassette.bikes.api.SessionDetail?>()

      override suspend fun updateBike(id: BikeId, name: String, type: BikeType) = Unit

      override suspend fun deleteBike(id: BikeId) = Unit

      override suspend fun removeSystem(id: BikeId, hubSerial: Long) = Unit
    }
  private val capture =
    object : CaptureController {
      override val isReady = true

      override fun refresh(): Flow<RefreshProgress> = emptyFlow()

      override suspend fun ensureBackgroundCapture(reason: String) = Unit
    }
  private val log =
    object : CaptureLog {
      val list = MutableStateFlow(emptyList<CaptureEvent>())
      override val events = list

      override suspend fun append(event: CaptureEvent) {
        list.value += event
      }

      override suspend fun clear() {
        list.value = emptyList()
      }

      override suspend fun export() = ""
    }
  private val lines
    get() = log.list.value.filterIsInstance<CaptureEvent.AddBike>().map { it.detail }

  private var now = Instant.fromEpochMilliseconds(0)
  private val clock =
    object : Clock {
      override fun now() = this@AddBikePresenterTest.now
    }

  @Test
  fun wakeFindNamePickFinish() = runTest {
    val navigator = FakeNavigator(AddBikeScreen())
    AddBikePresenter(AddBikeScreen(), navigator, discovery, capture, bikes, log, clock).test {
      assertIs<AddBikeStep.Wake>(awaitItem().step)

      found.value =
        Discovered(listOf(hub), listOf(FoundPowerMeter("Quarq AGN12387", "CC:DD", 7, -58)))
      val ready = awaitStep<AddBikeStep.Found> { !it.reading }
      val system = (ready.step as AddBikeStep.Found).systems.single()
      assertEquals("Rear derailleur", system.hubName)
      assertEquals(listOf("RD", "FD"), system.components.map { it.code })
      assertEquals(listOf("78%", "≈99%"), system.components.map { it.value })

      ready.eventSink(AddBikeEvent.Continue)
      val name = awaitStep<AddBikeStep.Name>()
      name.eventSink(AddBikeEvent.TypeSelected(BikeType.Gravel))
      val gravel = awaitStep<AddBikeStep.Name> { it.type == BikeType.Gravel }
      assertEquals("Gravel bike", (gravel.step as AddBikeStep.Name).name)
      gravel.eventSink(AddBikeEvent.Continue)

      val meters = awaitStep<AddBikeStep.PowerMeter>()
      meters.eventSink(AddBikeEvent.MeterSelected("Quarq AGN12387"))
      awaitStep<AddBikeStep.PowerMeter> { it.selected != null }.eventSink(AddBikeEvent.Continue)

      awaitStep<AddBikeStep.KeepFresh>().eventSink(AddBikeEvent.Continue)
      assertEquals(
        listOf(BikeScreen(42)),
        navigator.awaitResetRoot().newRoot.let { listOf(it) },
      )
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals("Gravel bike", added?.first)
    assertEquals("Quarq AGN12387", added?.third?.name)
    assertEquals(listOf(1405188718L), addedHubs)
  }

  @Test
  fun everyHubThatAnswersIsASystemAndStartsOn() = runTest {
    val navigator = FakeNavigator(AddBikeScreen())
    AddBikePresenter(AddBikeScreen(), navigator, discovery, capture, bikes, log, clock).test {
      found.value = Discovered(listOf(dropper), emptyList())
      awaitStep<AddBikeStep.Found> { it.listening }
      // The shock, and a road bike's hub far off in the same garage.
      found.value = Discovered(listOf(dropper, shock, hub.copy(rssi = -90)), emptyList())
      val all = awaitStep<AddBikeStep.Found> { it.systems.size == 3 && !it.reading }
      val systems = (all.step as AddBikeStep.Found).systems
      assertEquals(
        listOf("Dropper post", "Rear shock", "Rear derailleur"),
        systems.map { it.hubName },
      )
      // However faint: signal strength can't tell a bike's second hub from another bike's.
      assertEquals(listOf(true, true, true), systems.map { it.on })
      // The dropper shows once, in its own system with its own reading.
      assertEquals(listOf("SH", "RD", "R"), systems[1].components.map { it.code })

      // With its system off, the shock's system is where it joins the bike.
      all.eventSink(AddBikeEvent.ToggleSystem(DROPPER))
      val dropperOff =
        awaitStep<AddBikeStep.Found> { f -> f.systems.none { it.on && it.hubSerial == DROPPER } }
      assertEquals(
        listOf("SH", "DP", "RD", "R"),
        (dropperOff.step as AddBikeStep.Found).systems[1].components.map { it.code },
      )
      dropperOff.eventSink(AddBikeEvent.ToggleSystem(DROPPER))
      val back = awaitStep<AddBikeStep.Found> { f -> f.systems.first().on }

      // The road bike isn't this one: only the MTB's two systems are saved.
      back.eventSink(AddBikeEvent.ToggleSystem(ROAD))
      awaitStep<AddBikeStep.Found> { f -> f.systems.none { it.hubSerial == ROAD && it.on } }
        .eventSink(AddBikeEvent.Continue)
      awaitStep<AddBikeStep.Name>().eventSink(AddBikeEvent.Continue)
      awaitStep<AddBikeStep.PowerMeter>().eventSink(AddBikeEvent.Skip)
      awaitStep<AddBikeStep.KeepFresh>().eventSink(AddBikeEvent.Continue)
      navigator.awaitResetRoot()
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(listOf(DROPPER, SHOCK), addedHubs)
    // The export says what each hub was heard at and what the rider did.
    assertEquals(
      listOf(
        "Add bike opened",
        "Hub $DROPPER (Dropper post) at -56 dBm heard after 0 s of waking: the first system",
        "Hub $SHOCK (Rear shock) at -58 dBm heard 0 s after the first (-56 dBm): starts on",
        "Hub $ROAD (Rear derailleur) at -90 dBm heard 0 s after the first (-56 dBm): starts on",
        "Hub $DROPPER switched off",
        "Hub $DROPPER switched on",
        "Hub $ROAD switched off",
        "Continue after 0 s, still listening: $DROPPER on, $SHOCK on, $ROAD off",
      ),
      lines,
    )
  }

  @Test
  fun aHubHeardOnceListeningStoppedIsLoggedNotOffered() = runTest {
    val navigator = FakeNavigator(AddBikeScreen(7))
    AddBikePresenter(AddBikeScreen(7), navigator, discovery, capture, bikes, log, clock).test {
      found.value = Discovered(listOf(shock), emptyList())
      awaitStep<AddBikeStep.Found> { it.listening }
      now = Instant.fromEpochMilliseconds(11_000)
      val done = awaitStep<AddBikeStep.Found> { !it.listening && !it.reading }

      found.value = Discovered(listOf(shock, hub), emptyList())
      log.list.first { events ->
        events.any { it is CaptureEvent.AddBike && "not offered" in it.detail }
      }
      done.eventSink(AddBikeEvent.Continue)
      navigator.awaitPop()
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(listOf(SHOCK), addedHubs)
    assertTrue(
      "Hub $ROAD (Rear derailleur) at -55 dBm heard after listening stopped: not offered" in lines
    )
  }

  @Test
  fun aSystemIsAddedToABike() = runTest {
    val navigator = FakeNavigator(AddBikeScreen(7))
    AddBikePresenter(AddBikeScreen(7), navigator, discovery, capture, bikes, log, clock).test {
      // The dropper is the bike's already: heard, but not offered.
      found.value =
        Discovered(emptyList(), emptyList(), known = listOf(KnownHub(dropper, BikeId(7))))
      val wake = awaitStep<AddBikeStep.Wake> { it.known.isNotEmpty() }
      assertEquals(ADD_SYSTEM_STEPS, wake.steps)
      assertEquals("Dropper post", (wake.step as AddBikeStep.Wake).known.single().hubName)

      found.value =
        Discovered(listOf(shock), emptyList(), known = listOf(KnownHub(dropper, BikeId(7))))
      val ready = awaitStep<AddBikeStep.Found> { !it.reading }
      assertEquals("Mountain bike", ready.toBike)
      // The shock lists the dropper, which is the bike's own system already.
      assertEquals(
        listOf("SH", "RD", "R"),
        (ready.step as AddBikeStep.Found).systems.single().components.map { it.code },
      )
      ready.eventSink(AddBikeEvent.Continue)
      navigator.awaitPop()
      cancelAndIgnoreRemainingEvents()
    }
    assertEquals(BikeId(7), addedTo)
    assertEquals(listOf(SHOCK), addedHubs)
  }

  private fun hubOf(serial: Long, kind: ComponentKind, rssi: Int) =
    FoundHub(serial, "AA:$serial", kind, null, rssi, null, null)

  private suspend inline fun <reified T : AddBikeStep> com.slack.circuit.test.CircuitReceiveTurbine<
    AddBikeUiState
  >
    .awaitStep(crossinline matches: (T) -> Boolean = { true }): AddBikeUiState {
    while (true) {
      val item = awaitItem()
      val step = item.step
      if (step is T && matches(step)) return item
    }
  }

  private companion object {
    const val DROPPER = 1121114092L
    const val SHOCK = 1013571428L
    const val ROAD = 1405188718L
  }
}
