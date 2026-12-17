package com.r0adkll.cassette.capture.impl

import app.cash.turbine.test
import com.r0adkll.cassette.capture.api.RefreshProgress
import com.r0adkll.cassette.core.BikeType
import com.r0adkll.cassette.core.CassetteDispatchers
import com.r0adkll.cassette.core.ReadMethod
import com.r0adkll.cassette.data.ble.BATTERY_LEVEL_CHARACTERISTIC
import com.r0adkll.cassette.data.db.CassetteDatabase
import com.r0adkll.cassette.data.db.createInMemoryDriver
import com.r0adkll.cassette.data.db.toDomain
import com.r0adkll.cassette.protocol.AdvertBattery
import com.r0adkll.cassette.protocol.AxsReading
import com.r0adkll.cassette.protocol.BatteryStatus
import com.r0adkll.cassette.protocol.ComponentKind
import com.r0adkll.cassette.protocol.FrameType
import com.r0adkll.cassette.protocol.SystemBatteryTable
import com.r0adkll.cassette.settings.test.InMemorySettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

class CaptureTest {
  private val driver = createInMemoryDriver()
  private val db = CassetteDatabase(driver)
  private val dispatchers =
    CassetteDispatchers(Dispatchers.Unconfined, Dispatchers.Unconfined, Dispatchers.Unconfined)
  private var now = Instant.fromEpochMilliseconds(1_792_200_000_000)
  private val clock =
    object : Clock {
      override fun now() = this@CaptureTest.now
    }
  private val gatt = FakeGatt()
  private val captureLog = InMemoryCaptureLog()
  private val alerts = RecordingAlerts()
  private val recorder = CaptureRecorder(db, dispatchers)
  private val refresher = BatteryRefresher(recorder, gatt, db, captureLog, clock)

  @AfterTest fun close() = driver.close()

  @Test
  fun recordsKnownComponentsAndIgnoresOthers() = runTest {
    val bike = bikeWithHub()

    val heard = recorder.record(listOf(rdStatus(), stranger()))

    assertEquals(listOf(Fixtures.HUB.toString()), heard.map { it.component.key })
    val rd = db.componentQueries.selectByKey(Fixtures.HUB.toString()).executeAsOne()
    assertEquals(Fixtures.RD_ADDRESS, rd.address)
    val sample = db.batterySampleQueries.latestForComponent(rd.id).executeAsOne().toDomain()
    assertEquals(78, sample.percent)
    assertEquals(ReadMethod.Advert, sample.method)
    assertEquals(
      now.toEpochMilliseconds(),
      db.bikeQueries.selectById(bike).executeAsOne().last_seen_at,
    )
  }

  @Test
  fun serialLessFramesResolveByAddress() = runTest {
    bikeWithHub()
    recorder.record(listOf(rdStatus()))

    val heard = recorder.record(listOf(rdStatus(serial = null, at = now + 1.minutes)))

    assertEquals(Fixtures.HUB.toString(), heard.single().component.key)
  }

  @Test
  fun aFrameWithoutADeviceTypeDoesNotReplaceTheModel() = runTest {
    bikeWithHub()
    // The tester's fork once sent `0d 00 e2 77 a2 44 00 82`: no device type, model 33280.
    val typeless =
      rdStatus().copy(frame = FrameType.BEACON, battery = null, classByte = null, modelId = 33_280)

    recorder.record(listOf(typeless))
    assertEquals(1066L, modelOf(Fixtures.HUB))

    // Drop-bar shifters only ever send a model, so one we don't have yet still fills in.
    driver.execute(null, "UPDATE component SET model_id = NULL", 0)
    val later = (now + 1.minutes).toEpochMilliseconds()
    recorder.record(listOf(typeless.copy(timestampMillis = later)))
    assertEquals(33_280L, modelOf(Fixtures.HUB))
  }

  @Test
  fun eachOfABikesHubsIsReadOnItsOwnSchedule() = runTest {
    val bike = mountainBike()
    gatt.byAddress =
      mapOf(
        Fixtures.DROPPER_ADDRESS to
          mapOf(SystemBatteryTable.CHARACTERISTIC to Fixtures.DROPPER_TABLE),
        Fixtures.SHOCK_ADDRESS to mapOf(SystemBatteryTable.CHARACTERISTIC to Fixtures.SHOCK_TABLE),
      )
    val dropper = hubStatus(Fixtures.DROPPER, Fixtures.DROPPER_ADDRESS, 0x84)
    val shock = hubStatus(Fixtures.SHOCK, Fixtures.SHOCK_ADDRESS, 0x83)

    val outcome = refresher.refresh(recorder.record(listOf(dropper, shock)), CaptureMode.Live)

    assertTrue(outcome.hubRead)
    assertEquals(listOf(Fixtures.DROPPER_ADDRESS, Fixtures.SHOCK_ADDRESS), gatt.addresses)
    val systems =
      db.componentQueries.selectForBike(bike).executeAsList().associate {
        it.serial to it.hub_serial
      }
    assertEquals(Fixtures.SHOCK, systems[Fixtures.MTB_RD])
    assertEquals(Fixtures.DROPPER, systems[Fixtures.POD])
    assertEquals(
      now.toEpochMilliseconds(),
      db.hubQueries.selectBySerial(Fixtures.SHOCK).executeAsOne().read_at,
    )

    // Two minutes on, only the dropper wakes: it alone is read.
    now += 2.minutes
    refresher.refresh(
      recorder.record(listOf(dropper.copy(timestampMillis = now.toEpochMilliseconds()))),
      CaptureMode.Live,
    )
    assertEquals(Fixtures.DROPPER_ADDRESS, gatt.addresses.last())
    assertEquals(3, gatt.reads)
  }

  @Test
  fun hubTableBringsInEveryComponentWithBatteryAndFirmware() = runTest {
    bikeWithHub()
    gatt.values =
      mapOf(
        SystemBatteryTable.CHARACTERISTIC to Fixtures.RED_TABLE,
        SystemBatteryTable.VERSIONS_CHARACTERISTIC to Fixtures.RED_VERSIONS,
      )

    val outcome = refresher.refresh(recorder.record(listOf(rdStatus())), CaptureMode.Live)

    assertTrue(outcome.hubRead)
    val components = db.componentQueries.selectForBike(1).executeAsList().map { it.toDomain() }
    assertEquals(
      setOf(
        ComponentKind.REAR_DERAILLEUR,
        ComponentKind.FRONT_DERAILLEUR,
        ComponentKind.LEFT_SHIFTER,
        ComponentKind.RIGHT_SHIFTER,
      ),
      components.map { it.kind }.toSet(),
    )
    val left = components.single { it.kind == ComponentKind.LEFT_SHIFTER }
    assertEquals("2.7.3", left.firmware)
    val leftSample =
      db.batterySampleQueries.latestForComponent(left.id.value).executeAsOne().toDomain()
    assertEquals(2_946, leftSample.millivolts)
    assertEquals(BatteryStatus.OK, leftSample.reportedStatus)
    assertEquals(ReadMethod.Hub, leftSample.method)
    assertEquals(
      12_324L,
      components.single { it.kind == ComponentKind.REAR_DERAILLEUR }.actuations,
    )
    assertEquals(1, gatt.reads)
    val logged =
      captureLog.list.value
        .filterIsInstance<com.r0adkll.cassette.capture.api.CaptureEvent.Gatt>()
        .single()
    assertEquals(com.r0adkll.cassette.capture.api.GattOutcome.Ok, logged.outcome)
    assertTrue(logged.hex!!.startsWith("01 04 6e 7a c1 53"))
  }

  @Test
  fun hubIsNotReadAgainUntilItIsDue() = runTest {
    bikeWithHub()
    gatt.values = mapOf(SystemBatteryTable.CHARACTERISTIC to Fixtures.RED_TABLE)
    refresher.refresh(recorder.record(listOf(rdStatus())), CaptureMode.Background)

    now += 5.minutes
    refresher.refresh(recorder.record(listOf(rdStatus(at = now))), CaptureMode.Background)
    assertEquals(1, gatt.reads)

    now += 6.minutes
    refresher.refresh(recorder.record(listOf(rdStatus(at = now))), CaptureMode.Background)
    assertEquals(2, gatt.reads)
  }

  @Test
  fun powerMeterBatteryLevel() = runTest {
    val bike = bikeWithHub()
    db.componentQueries.insert(
      bike,
      "Quarq AGN12387",
      null,
      ComponentKind.POWER_METER.name,
      7,
      null,
      null,
      null,
      0,
      null,
      null,
    )
    gatt.values = mapOf(BATTERY_LEVEL_CHARACTERISTIC to byteArrayOf(85))

    val outcome = refresher.refresh(recorder.record(listOf(quarq())), CaptureMode.Live)

    assertTrue(outcome.powerMeterRead)
    val pm = db.componentQueries.selectByKey("Quarq AGN12387").executeAsOne()
    assertEquals(85L, db.batterySampleQueries.latestForComponent(pm.id).executeAsOne().percent)
  }

  @Test
  fun aFailedReadBacksOff() = runTest {
    bikeWithHub()
    gatt.fail = true
    refresher.refresh(recorder.record(listOf(rdStatus())), CaptureMode.Live)
    refresher.refresh(recorder.record(listOf(rdStatus(at = now))), CaptureMode.Live)
    assertEquals(1, gatt.reads)
    assertNull(db.bikeQueries.selectById(1).executeAsOne().hub_read_at)
  }

  @Test
  fun refreshEndsOnceEverythingIsRead() = runTest {
    bikeWithHub()
    gatt.values = mapOf(SystemBatteryTable.CHARACTERISTIC to Fixtures.RED_TABLE)
    val scanner = FakeScanner()
    val controller =
      DefaultCaptureController(
        scanner,
        recorder,
        refresher,
        db,
        InMemorySettings(),
        captureLog,
        alerts,
        clock,
      )

    controller.refresh().test {
      scanner.adverts.emit(rdStatus())
      var item = awaitItem()
      while (item is RefreshProgress.Scanning) item = awaitItem()
      val done = assertIs<RefreshProgress.Done>(item)
      assertTrue(done.hubRead)
      awaitComplete()
    }
  }

  @Test
  fun addSixtySecondsLengthensTheScanUpToTheCap() = runTest {
    bikeWithHub()
    val controller =
      DefaultCaptureController(
        FakeScanner(),
        recorder,
        refresher,
        db,
        InMemorySettings(),
        captureLog,
        alerts,
        clock,
      )
    val more = kotlinx.coroutines.flow.MutableSharedFlow<Unit>()

    controller.refresh(more).test {
      assertEquals(60, assertIs<RefreshProgress.Scanning>(awaitItem()).totalSeconds)
      more.emit(Unit)
      var item = assertIs<RefreshProgress.Scanning>(awaitItem())
      assertEquals(120, item.totalSeconds)
      // Three more would leave 300 s to go; the cap keeps it to 180.
      repeat(3) { more.emit(Unit) }
      item = assertIs<RefreshProgress.Scanning>(awaitItem())
      assertEquals(RefreshProgress.MaxSecondsLeft, item.secondsLeft)

      now += kotlin.time.Duration.parse("3m")
      var last: RefreshProgress = awaitItem()
      while (last is RefreshProgress.Scanning) last = awaitItem()
      assertIs<RefreshProgress.Done>(last)
      awaitComplete()
    }
  }

  @Test
  fun stopAndMoreReachTheRunningRefreshAndItsRunIsPublished() = runTest {
    bikeWithHub()
    val controller =
      DefaultCaptureController(
        FakeScanner(),
        recorder,
        refresher,
        db,
        InMemorySettings(),
        captureLog,
        alerts,
        clock,
      )
    val started = now

    controller.refresh().test {
      awaitItem()
      awaitItem()
      assertEquals(started, controller.latestRefresh.value?.startedAt)
      assertNull(controller.latestRefresh.value?.endedAt)

      // The Live Activity's Add 60 s, then its Stop.
      controller.addRefreshTime()
      var item = awaitItem()
      while (item is RefreshProgress.Scanning && item.totalSeconds == 60) item = awaitItem()
      assertEquals(120, assertIs<RefreshProgress.Scanning>(item).totalSeconds)
      controller.stopRefresh()
      while (item is RefreshProgress.Scanning) item = awaitItem()
      assertTrue(assertIs<RefreshProgress.Done>(item).stopped)
      awaitComplete()
    }
    val run = assertNotNull(controller.latestRefresh.value)
    assertTrue(assertIs<RefreshProgress.Done>(run.progress).stopped)
    assertEquals(now, run.endedAt)
  }

  @Test
  fun aRefreshCancelledByItsCollectorEndsItsRun() = runTest {
    bikeWithHub()
    val controller =
      DefaultCaptureController(
        FakeScanner(),
        recorder,
        refresher,
        db,
        InMemorySettings(),
        captureLog,
        alerts,
        clock,
      )

    controller.refresh().test {
      awaitItem()
      cancelAndIgnoreRemainingEvents()
    }

    val run = assertNotNull(controller.latestRefresh.value)
    assertTrue(assertIs<RefreshProgress.Done>(run.progress).stopped)
    assertNotNull(run.endedAt)
  }

  @Test
  fun theDemoRefreshHasOnlyTheSampleBikeAnswer() = runTest {
    val road = bikeWithHub()
    val earlier = (now - 2.minutes).toEpochMilliseconds()
    db.bikeQueries.insert("Sample bike", BikeType.Road.name, null, -1, earlier, earlier)
    val sample = db.bikeQueries.lastInsertedId().executeAsOne()
    listOf(ComponentKind.REAR_DERAILLEUR, ComponentKind.LEFT_SHIFTER, ComponentKind.POWER_METER)
      .forEach { kind ->
        db.componentQueries.insert(
          sample,
          "sample:$kind",
          null,
          kind.name,
          null,
          null,
          null,
          null,
          earlier,
          earlier,
          null,
        )
        val component = db.componentQueries.lastInsertedId().executeAsOne()
        db.batterySampleQueries.insert(component, earlier, null, 78, "OK", ReadMethod.Hub.name)
      }
    val controller =
      DefaultCaptureController(
        FakeScanner(),
        recorder,
        refresher,
        db,
        InMemorySettings(),
        captureLog,
        alerts,
        clock,
      )
    val started = now

    controller.demoRefresh().test {
      assertEquals(0, assertIs<RefreshProgress.Scanning>(awaitItem()).componentsHeard)
      // The derailleur first, then the shifter, then the meter, which ends it.
      now = started + kotlin.time.Duration.parse("6s")
      var item = awaitItem()
      assertEquals(1, assertIs<RefreshProgress.Scanning>(item).componentsHeard)
      now = started + kotlin.time.Duration.parse("15s")
      item = awaitItem()
      assertEquals(2, assertIs<RefreshProgress.Scanning>(item).componentsHeard)
      now = started + kotlin.time.Duration.parse("30s")
      while (item !is RefreshProgress.Done) item = awaitItem()
      assertEquals(3, item.componentsHeard)
      awaitComplete()
    }
    assertNotNull(controller.latestRefresh.value?.endedAt)
    // The road bike's components were never touched.
    val rd = db.componentQueries.selectForBike(road).executeAsList().single()
    assertNull(db.batterySampleQueries.latestForComponent(rd.id).executeAsOneOrNull())
  }

  @Test
  fun backgroundCaptureNeedsABike() = runTest {
    val scanner = FakeScanner()
    val controller =
      DefaultCaptureController(
        scanner,
        recorder,
        refresher,
        db,
        InMemorySettings(),
        captureLog,
        alerts,
        clock,
      )
    controller.ensureBackgroundCapture("test")
    assertNull(scanner.armed)

    bikeWithHub()
    controller.ensureBackgroundCapture("test")
    assertNotNull(scanner.armed)
  }

  @Test
  fun backgroundWakesTellAlertsWhichBikesWoke() = runTest {
    val bike = bikeWithHub()
    db.bikeQueries.markSeen((now - kotlin.time.Duration.parse("2h")).toEpochMilliseconds(), bike)
    val controller =
      DefaultCaptureController(
        FakeScanner(),
        recorder,
        refresher,
        db,
        InMemorySettings(),
        captureLog,
        alerts,
        clock,
      )

    controller.onBackgroundDelivery(listOf(rdStatus()))
    now += kotlin.time.Duration.parse("1m")
    controller.onBackgroundDelivery(listOf(rdStatus(at = now)))

    val id = com.r0adkll.cassette.core.BikeId(bike)
    assertEquals(listOf(setOf(id) to setOf(id), setOf(id) to emptySet()), alerts.captured)
  }

  @Test
  fun sightingsMakeAwakeStretchesThatSplitAfterFifteenQuietMinutes() = runTest {
    val bike = bikeWithHub()
    val start = now
    for (minutes in listOf(0, 5, 19, 40, 41)) {
      now = start + minutes.minutes
      recorder.record(listOf(rdStatus(at = now)))
    }

    val stretches =
      db.awakeStretchQueries.forBike(bike, since = 0).executeAsList().map { it.toDomain() }
    assertEquals(
      listOf(start to start + 19.minutes, start + 40.minutes to start + 41.minutes),
      stretches.map { it.startedAt to it.lastHeardAt },
    )
    assertTrue(stretches.none { it.pedalled })
    // The 14 quiet minutes from 5 to 19 were its stop.
    assertEquals(14.minutes, stretches.first().longestQuiet)
    assertEquals(start + 5.minutes, stretches.first().longestQuietAt)
  }

  @Test
  fun hearingThePowerMeterMeansTheBikeWasPedalled() = runTest {
    val bike = bikeWithHub()
    db.componentQueries.insert(
      bike,
      "Quarq AGN12387",
      null,
      ComponentKind.POWER_METER.name,
      7,
      null,
      null,
      null,
      0,
      null,
      null,
    )
    recorder.record(listOf(rdStatus()))
    now += 2.minutes
    recorder.record(listOf(quarq()))

    assertEquals(1L, db.awakeStretchQueries.latestForBike(bike).executeAsOne().pedalled)
  }

  @Test
  fun hubReadsKeepCountsWhenTheyChangeAndAtEachStretchsFirstRead() = runTest {
    val bike = bikeWithHub()
    val fd = 1315137227L
    fun read(rdCount: Long) {
      gatt.values =
        mapOf(
          SystemBatteryTable.CHARACTERISTIC to
            Fixtures.batteryTable(
              Fixtures.HUB,
              Fixtures.Row(0x81, Fixtures.HUB, 7_884, rdCount),
              // The Red front derailleur's fixed figure.
              Fixtures.Row(0x80, fd, 8_087, 2_000),
              // Shifters count nothing.
              Fixtures.Row(1, 1132134130, 2_936),
            )
        )
    }
    suspend fun wake() =
      refresher.refresh(recorder.record(listOf(rdStatus(at = now))), CaptureMode.Background)

    read(100)
    wake()
    now += 11.minutes
    wake() // same count: nothing new
    now += 11.minutes
    read(150)
    wake()
    now += 1.days
    read(160)
    wake() // a new stretch: every count is kept, changed or not

    fun counts(serial: Long): List<Long> {
      val id = db.componentQueries.selectByKey(serial.toString()).executeAsOne().id
      return db.actuationSampleQueries
        .forBike(bike, since = 0)
        .executeAsList()
        .filter {
          it.component_id == id
        }
        .map { it.actuations }
    }
    assertEquals(4, gatt.reads)
    assertEquals(listOf(100L, 150L, 160L), counts(Fixtures.HUB))
    assertEquals(listOf(2_000L, 2_000L), counts(fd))
    assertEquals(emptyList(), counts(1132134130))
  }

  private fun bikeWithHub(): Long {
    db.bikeQueries.insert("Road bike", BikeType.Road.name, null, Fixtures.HUB, 0, null)
    val bike = db.bikeQueries.lastInsertedId().executeAsOne()
    db.hubQueries.insert(Fixtures.HUB, bike, 0)
    db.componentQueries.insert(
      bike,
      Fixtures.HUB.toString(),
      Fixtures.HUB,
      ComponentKind.REAR_DERAILLEUR.name,
      1066,
      0x81,
      null,
      null,
      0,
      null,
      Fixtures.HUB,
    )
    return bike
  }

  /** The tester's MTB with both of its hubs as systems (decision 0028), each heard once. */
  private fun mountainBike(): Long {
    db.bikeQueries.insert("Mountain bike", BikeType.Mtb.name, null, Fixtures.DROPPER, 0, null)
    val bike = db.bikeQueries.lastInsertedId().executeAsOne()
    listOf(
        Triple(Fixtures.DROPPER, ComponentKind.DROPPER_POST, Fixtures.DROPPER_ADDRESS),
        Triple(Fixtures.SHOCK, ComponentKind.REAR_SHOCK, Fixtures.SHOCK_ADDRESS),
      )
      .forEach { (serial, kind, address) ->
        db.hubQueries.insert(serial, bike, 0)
        db.componentQueries.insert(
          bike,
          serial.toString(),
          serial,
          kind.name,
          null,
          null,
          null,
          null,
          0,
          null,
          serial,
        )
        db.componentQueries.setAddress(address, db.componentQueries.lastInsertedId().executeAsOne())
      }
    return bike
  }

  private fun hubStatus(serial: Long, address: String, deviceType: Int) =
    rdStatus(serial)
      .copy(
        address = address,
        kind = ComponentKind.fromDeviceType(deviceType),
        classByte = deviceType,
        modelId = null,
      )

  private fun rdStatus(serial: Long? = Fixtures.HUB, at: Instant = now) =
    AxsReading(
      key = serial?.toString() ?: Fixtures.RD_ADDRESS,
      serial = serial,
      address = Fixtures.RD_ADDRESS,
      name = null,
      rssi = -60,
      timestampMillis = at.toEpochMilliseconds(),
      frame = FrameType.STATUS,
      kind = if (serial == null) ComponentKind.UNKNOWN else ComponentKind.REAR_DERAILLEUR,
      battery = AdvertBattery(7_870, 78, BatteryStatus.OK),
      firmware = null,
      manufacturerHex = null,
      serviceDataHex = null,
      classByte = 0x81,
      modelId = 1066,
      bridge = true,
    )

  private fun stranger() = rdStatus().copy(key = "999", serial = 999, address = "11:22:33:44:55:66")

  private fun modelOf(serial: Long) =
    db.componentQueries.selectByKey(serial.toString()).executeAsOne().model_id

  private fun quarq() =
    AxsReading(
      key = "Quarq AGN12387",
      serial = null,
      address = "C0:FF:EE:00:00:01",
      name = "Quarq AGN12387",
      rssi = -60,
      timestampMillis = now.toEpochMilliseconds(),
      frame = FrameType.POWER_METER,
      kind = ComponentKind.POWER_METER,
      battery = null,
      firmware = null,
      manufacturerHex = null,
      serviceDataHex = null,
      modelId = 7,
    )

  @Test
  fun backgroundCaptureFollowsSettings() = runTest {
    bikeWithHub()
    val scanner = FakeScanner()
    val settings = InMemorySettings()
    val controller =
      DefaultCaptureController(
        scanner,
        recorder,
        refresher,
        db,
        settings,
        captureLog,
        alerts,
        clock,
      )

    settings.setScanProfile(com.r0adkll.cassette.data.ble.ScanProfile.Batched30s)
    controller.ensureBackgroundCapture("test")
    assertEquals(com.r0adkll.cassette.data.ble.ScanProfile.Batched30s, scanner.armed)
    assertTrue(settings.captureHealth.value.armResult!!.startsWith("Armed"))

    settings.setBackgroundCapture(false)
    controller.ensureBackgroundCapture("test")
    assertNull(scanner.armed)
    assertEquals("Off in Settings", settings.captureHealth.value.armResult)
  }
}
