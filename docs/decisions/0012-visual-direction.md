# 0012: Visual direction

Date: 2026-10-16 · Status: accepted

Chosen after four design iterations ([design process](../design-process.md), issue #1). Mockups:
https://claude.ai/artifact/V4ZxNUPRnWq524H7FpHRYu (private; iteration 4 is the approved row).

## Direction

The instrument-cluster base (dark-first, condensed numerals, panel rows), with the editorial big header and
full-width status block, and soft-modern charts (thick lines, filled area).

## Colour

Status uses traffic-light colours, and the status block's colour is the status:

| Status | Block | Text on block | Bars and labels (dark / light) |
|---|---|---|---|
| Good | `#2DB36A` | `#03200F` | `#4ADE80` / `#1E8E3E` |
| Low | `#FFB020` | `#1A1200` | `#FFB020` / `#B86E00` |
| Charge now | SRAM red `#E4002B` | white | SRAM red |
| Old reading (not seen in 14+ days) | panel grey, outlined | muted | grey |

SRAM red is also the brand accent (live dot, charge markers in brand surfaces, app identity), so the only
time it fills a large area is when something needs charging now. Colour is never the only signal: every
status also has an icon and a word.

Neutrals: dark `#0A0A0B` background, `#141416` panels, `#2A2A2F` lines; light `#EDEDEB` background, white
panels, `#D6D6D2` lines. Light and dark follow the system unless Settings → Appearance picks one (the
app only; widgets, the tile and the watch follow the system); no dynamic colour.

## Type

- **Barlow Condensed 700** for display (bike name, status, titles), numerals and small uppercase labels.
- **Barlow** 400–600 for body text.

Archivo was tried for display and rejected: wider, so long bike names and statuses wrap.

## Icons

[Lucide](https://lucide.dev) (ISC licence; ship its notice) for every icon. Status: `circle-check` good,
`battery-low` low, `battery-warning` charge now, `history` old reading. 2 px stroke.

Component icons are parked. Components show their code (RD, FD, L, R, PM) until we have outline icons of
SRAM-app quality, which must be our own (never SRAM's artwork).

## Screens

- **Bike**: bike name (with several bikes, the top bar's bikes pill switches them: decision 0026), then
  the status block. The block summarises instead of repeating the
  list: overall status, what to charge next and roughly when, last seen and whether background capture is
  on. Below it, one panel row per component: code badge, name, source line, value, status icon and word, a
  thin status-coloured bar. Refresh is the one primary button.
- **Component**: name, status block with the big value and its source, a stat grid (voltage, shifts,
  firmware, model, serial, last read), history chart (4 px line, filled area, charge markers, dashed 20%
  line, 30 D / 90 D / 1 Y), link to raw data in diagnostics.
- **Widgets**: small is the status block; medium is one vertical bar per component; large and all-bikes use
  thick bars with the name and value inside the bar (like Pixel's battery widget).

Foldables and tablets (iteration 10): [0014](0014-large-screens.md). Settings there, and on phones, become
categories.

## Remaining surfaces (iteration 5, approved)

- **Add bike**: wake (listening pulse, timer, "not finding it?"), found (components read from the hub),
  the system companion-link dialog, name and type (road / gravel / MTB / other) with an optional local
  photo, power meter picked from nearby Quarqs by signal strength (spin the crank to confirm), then the
  background-capture permissions (one screen, see Onboarding below).
- **Quick Settings tile**: Android draws it, so status shows as the Lucide status icon plus words in the
  subtitle. States: good, low, refreshing (60 s countdown), not seen (inactive).
- **Notifications**: SRAM red accent; pre-ride heads-up with "Snooze until tomorrow", status-change alerts,
  not-seen reminders, and a minimised capture notice. The small icon is the app icon's mark.
- **Settings**: default bike, background capture and refresh length, one switch per notification channel,
  diagnostics, licences (Barlow, Lucide), "Unofficial. Not affiliated with SRAM."
- **Diagnostics**: capture-health panel, then live adverts (monospace hex, frame tag, RSSI, filters), nearby
  devices, hub tables (decoded battery and firmware tables plus raw hex), ride tests, scan profile, and
  "Share diagnostics". Monospace is JetBrains Mono.
- **Wear**: bike list, bike screen (status block then one bar per component), a tile with Refresh (asks the
  phone to scan), and complications (weakest component as a ranged value, status as short text). Watch
  faces may override our colours, so icons and words carry status there too.

## Onboarding (iteration 6, approved 2026-10-17)

- **Welcome (C · Poster)**: a full-bleed SRAM red block ("Never ride single-speed by accident.", chosen
  2026-10-17 over the earlier "Know before you ride."; up to 54 sp, shrinking on narrow phones so
  "single-speed" stays on one line beside the tape; up to 92 sp on the unfolded poster) running up under the
  status bar, three numbered points (hears the bike when it wakes, shows it at a glance, warns you before a
  ride), Get started, and the unofficial notice as a one-line footnote.
- **Permissions (P1 · Checklist)**: "Two things to allow." Each permission is a panel with its own Allow chip,
  one system prompt per tap; granted shows a green check and ALLOWED, blocked shows a Settings chip and a
  line in amber. Continue is always enabled. States are re-read when the app resumes, so a change made in
  system settings shows straight away.
  On iOS the chip says Continue and the title "Two things to decide.": App Review (guideline
  5.1.1(iv), December 2026) refuses an Allow button before the system prompt.
- Two screens, then add bike. Rejected: A · Product hero, B · Everywhere, P2 · One button.

## App icon (iterations 7 and 8, approved 2026-10-17)

- **Launcher icon (iteration 8, A2 · Red shell)**: a cassette tape filling the icon. The red background is
  the shell; a white label (its top shade follows the rounded corners) holds a dark window with two white
  cog reels (U-shaped valleys, plain round hubs); a rounded tape head in darker red sits just below. Its four
  screw dots were dropped on 2026-10-17. Adaptive icon with a monochrome layer (the tape in outline, solid
  reels) for themed icons.
- **Small surfaces (iteration 7, D · Battery cassette)**: a battery outline whose fill is a cassette seen
  side-on. Used as the notification small icon, as a white silhouette.
- The debug build inverts it, to tell it apart from a release install: a black shell, a red label, white reels
  and a white tape head (`src/debug` overrides the foreground and background).
- The welcome poster shows the tape to the right of its title, drawn straight on the red (the poster is its
  shell); `CassetteMarks.Tape` in `:common:compose` mirrors the launcher foreground.
- Rejected: iteration 7's cog stacks (they read as a speaker when small) and monogram, battery cassette as the
  launcher icon; iteration 8's black shell, line art and reels-only concepts; splined reel hubs (noise at
  launcher size).

Defaults taken where nothing was decided: power-meter choice by signal strength; scan profile lives only in
Diagnostics (since 2026-10-19, only in a ride test's setup, [0018](0018-ride-tests.md)); no activity log on the bike screen yet.

## Watch app updates (iteration 9, approved 2026-10-17)

- **A · Offer it in the app** (chosen): an "Update ready" row under the bikes ("BUILD 37 · 4.1 MB", then
  "DOWNLOADING 62%"); the update screen says the build, the installed build, the Channel and the size,
  with Install as the edge button; then a progress ring while it downloads and installs, and "Updated to
  build 37." under the bikes on the next run.
- **Allow updates, once**: "Allow updates." with Open settings, then "On the next screen: 1 Advanced,
  2 Install unknown apps" for a moment before App info opens, then "Updates allowed." when the app is back
  in front. A Pixel Watch keeps the switch under App info, Advanced.
- B · Automatic (installs on the charger, on Wi-Fi) comes later, once A has run on the watch. Rejected:
  C · Send from the phone.
- The progress ring is drawn by Cassette (6 dp, on the line colour), not Wear's indicator, which lags
  behind a download's frequent updates.

