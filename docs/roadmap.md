# Roadmap

## M0: Design and spikes (done)

Design iterations (direction and every v1 surface approved, [0012](decisions/0012-visual-direction.md)) and
`docs/protocol.md`, the AXS protocol in our own words with its sources. The CompanionDeviceManager spike and
the longer ride tests carried over to the [loose ends](#loose-ends).

## M1: Android core (done)

KMP scaffold and convention plugins, design system, onboarding, add bike, bike and component screens,
history and charge detection, alerts and notifications, Glance widgets, Quick Settings tile, diagnostics
(including export), background capture, CI with ktfmt, Danger and Drop uploads.

## M2: Wear (done)

Wear app, tile and complications fed from the phone over the Data Layer
([0013](decisions/0013-wear.md)):

1. Sync: the phone publishes its bikes and runs refreshes the watch asks for; Diagnostics shows Wear.
2. The Wear app: bikes and bike screens.
3. The Wear tile.
4. Complications.
5. The Wear APK on Drop, as a Wear Build beside the phone's.
6. Updates on the watch, from Drop (iteration 9, A).

Checked on a real watch paired to a phone, including an update from Drop (2026-10-17). Later: automatic
updates on the charger (iteration 9, B).

## M2.5: Foldables and tablets (done)

Layouts for open foldables and tablets, before iOS so the iPhone foldable starts from them
([0014](decisions/0014-large-screens.md)):

1. Layouts from Material's window size classes in `:common:compose` (`ScreenLayout`), and screen
   renders at fold and tablet sizes beside the phone ones.
2. The bike screen as a dashboard, the bike rail on large windows.
3. The component sheet over the dashboard.
4. Settings by category, on every size, with the garage and App updates pages (iteration 13).
5. Tabletop refresh on a half-open fold.
6. Welcome, permissions, add bike and the empty bike screen split at the hinge.

Along the way: Settings → Appearance (System, Light or Dark). Checked on the Pixel 10 Pro Fold and a
tablet emulator (2026-10-18). Later: Settings opening beside the bike rail on large windows (the rail
would need to live outside the bike screen), keeping the open Settings category when the phone is
folded, and a "Raw data in diagnostics" link in the component sheet.

## M3: iOS (done)

An iPhone app sharing everything up to the screens ([0017](decisions/0017-ios.md)), from a Core
Bluetooth spike on the bike (2026-10-18; its findings are in 0017, and the spike is deleted):

1. The app shell: `:app:ios` and the Xcode project, the iOS graph, the shared screens on an iPhone.
   Built; runs on the Simulator, including iPads (the tablet rail, its sheet and Settings, by the
   iPad UI test).
2. Core Bluetooth: live scan and GATT reads, identifiers as addresses, the permission ask. Built,
   not yet run on an iPhone.
3. Background capture: the `FE51` scan with restoration, background hub reads (after the ride test).
   The scan and restoration are built; tuning waits for the ride test.
4. Notifications and the daily reminders. Built (`UNUserNotificationCenter`, a daily background app
   refresh), not yet run on an iPhone.
5. TestFlight from CI. The workflow is in (the `iOS app` job runs the UI test; `TestFlight` archives
   and uploads from main), waiting for the App Store Connect app and API key.
6. Liquid Glass buttons and actions, and the iOS-only screens: mockups, then the components.
7. WidgetKit widgets, then the Live Activity, then the Apple Watch app, each with its mockups first.
   Widgets are built (iteration 15): home screen, all bikes, Lock Screen and StandBy, rendered by
   the widget test; not yet seen on a home screen or an iPhone. The Live Activity is built
   (iteration 16): Lock Screen, Dynamic Island and StandBy, rendered by the widget test; not yet
   seen on an iPhone. The Apple Watch app is built (iteration 17): a page per bike, complications
   and the Smart Stack card, fed over WatchConnectivity; rendered by the watch render test, not
   yet run on a watch.

Checked without a device: the Simulator UI test (`scripts/ios-uitest`) and iOS screen renders. What still
needs an iPhone, a watch and the bike moved to M4's [on hardware](#on-hardware).

## M4: Store release

Cassette on Google Play (phone and Wear) and the App Store (iPhone, iPad and Apple Watch), from an audit of
the repo on 2026-10-19. The release's decisions are in [0019](decisions/0019-store-release.md).

### Decisions

- ~~Developer tools in store builds~~: kept, so reviewers without AXS components can use the sample bike
  (0019).
- ~~iPad~~: ships, as do Android tablets and foldables, each with screenshot sets (0019).
- ~~Versioning~~: every app's version is `cassette.version` in gradle.properties (#56): Android release
  codes derive from it, Drop builds count commits (#57), iOS build numbers are the commit count. The
  first public version is 1.0.0, and `scripts/release` cuts each release: the changelog, the store
  notes, a GitHub release tagged `1.0.0` and the next version (0019).
- **Languages.** English only, with strings in Kotlin; fine for v1, but say so in both consoles.
- ~~Backups~~: automatic, everything but the capture log; none on Wear (0019).

### Both stores

- ~~Listing text~~: in `fastlane/metadata` for supply and deliver; the descriptions say unofficial and
  not affiliated with SRAM, and SRAM and AXS stay out of the names and App Store keywords.
- ~~Screenshots and listing art~~: `scripts/store-assets` builds them all into `fastlane/` (its
  README). The iPad set is portrait: its Simulator doesn't rotate.
- Privacy answers: no tracking or analytics; crash reports are the one thing collected
  ([0020](decisions/0020-crash-reports.md); `fastlane/README.md` has both stores' answers and
  `fastlane ios privacy` uploads Apple's). The privacy policy covers crash reports (2026-10-20); the
  terms page exists; the support URL is the GitHub issues page.
- Firebase: `scripts/firebase-wizard` makes the project, the two configs and their CI secrets; then
  a first crash from an internal build and a TestFlight build in the Crashlytics dashboard.
- Content rating questionnaires.
- ~~Review notes~~: `fastlane/metadata/ios/review_information/notes.txt` (the sample bike, background
  Bluetooth, time-sensitive notifications); the same steps go in Play's App access.

### Google Play

- ~~The release build's label~~: "Cassette", with "(dev)" only on debug and internal builds (#56).
- Release signing: an upload key and Play App Signing, which signs the phone and Wear apps with one key,
  as the Data Layer needs ([0013](decisions/0013-wear.md)). Release builds take the upload key from
  the environment; `scripts/release-signing-wizard` makes it and sets the CI secrets. The key and
  secrets exist (2026-10-19; both bundles checked against its fingerprint). Still to do: create the
  listing in the Play Console.
- ~~Version codes~~: release's are `MMmmpp0F`, so the phone and Wear bundles never share one (#56, #57).
- ~~AABs~~: the Release workflow (`.github/workflows/release.yml`, started by `scripts/release`'s GitHub
  release, or by hand) builds both bundles with
  the upload key, checks them and keeps them with their R8 mappings.
- ~~Play upload~~: the Release workflow uploads both bundles (`fastlane android release`: production
  and `wear:production`, sent for review) with a service account from `scripts/play-wizard`
  (2026-12-17).
- Play Console: the app, the Wear form factor opt-in, internal testing track first.
- ~~Rebuild the release manifests and check them~~: `scripts/check-release-manifests`, run by the
  Release workflow. Neither app asks for `REQUEST_INSTALL_PACKAGES` or ships a debug component
  (2026-10-20); only the phone app asks for `INTERNET`, for Crashlytics
  ([0020](decisions/0020-crash-reports.md)).

### App Store

- The App Store Connect app and API key, which turn on the TestFlight job; then a build installed from
  TestFlight.
- ~~Privacy manifests~~: one per target, no tracking; the app collects crash data and other diagnostic
  data (0020), and declares file timestamps (C617.1) and user defaults (CA92.1). Re-run
  `scripts/ios-privacy-scan` now that Firebase is linked.
- iPhone landscape is allowed; check the shared screens in it (or lock to portrait).
- ~~Review notes~~ for `bluetooth-central` in the background and the time-sensitive notification
  entitlement (above).
- dSYMs for the Kotlin framework, so crashes from App Store builds can be read: `CassetteKit` builds
  with light debug info and the Crashlytics phase uploads the app's dSYM (0020); check a TestFlight
  crash shows Kotlin line numbers.

### On hardware

Before submitting, on an iPhone and an Apple Watch with the bike (deferred from M3, 2026-10-18):

- The Bluetooth prompt (the Simulator reports Bluetooth as allowed without asking), adding a bike, a
  refresh, live adverts and hub reads.
- Notifications posting, the snooze action and taps opening the bike; the reminders' refresh.
- The widgets on a home screen and the Lock Screen: their reloads after a background capture, the
  bike picker, taps, and the tinted, clear and StandBy looks.
- The Live Activity during a real refresh: the Dynamic Island drawn by the system, the ring's
  countdown, Stop and Add 60 s from the island, how long the scan keeps going with the phone locked,
  StandBy and its night mode.
- A ride test with the app (Diagnostics' ride tests and capture log, in place of the spike), the
  identifiers across days, a battery swap and a restore to a new iPhone, and a hub read from a background discovery; then
  background capture's tuning in 0017.
- The Apple Watch app on a watch paired to the iPhone: the snapshot arriving, the complications on
  faces (tinted too) and in the Smart Stack, its rise when the bike wakes, and Refresh from the watch
  with the phone locked.
- The Play release build (R8, release key) on the Pixel and the watch, phone and Wear from Play's internal
  track.

## Loose ends

Not needed for M4; picked up when they fit.

- Background capture on Android: the CompanionDeviceManager spike
  ([0009](decisions/0009-background-capture.md), still proposed), the Batched 30 s scan profile and a ride
  longer than 30 minutes.
- Wear: automatic updates on the charger (M2, iteration 9 B).
- Large screens (M2.5): Settings beside the bike rail, keeping the open Settings category when the phone
  folds, and a "Raw data in diagnostics" link in the component sheet.
- iOS: the glass buttons' look during push and pop transitions, and on a physical iPhone (0017).
- Android-only wording (Drop, App updates) still lives in shared Settings code, hidden on iOS by a flag;
  move it behind `LocalAppPlatform` if it grows.
- `:poc` goes once its capture and diagnostics are ported.
