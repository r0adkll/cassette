# 0030: Shifts over time and rides

Date: 2026-12-15 · Status: accepted

Mockups: https://claude.ai/artifact/W6hz8LyXLnggR2ch2SKe6N (private; approved with the answers
under "Screens").

## Decision

Cassette keeps each component's actuation count over time and the stretches each bike was awake,
and calls some of those stretches rides. Nothing new is read from the bike: the count is the hub
battery table's `+20` field (protocol §5.1), already read on every hub read, and the stretches come
from the sightings capture already records.

### Shifts

- **Kept** (`actuation_sample`): a component's count whenever a hub read shows it changed, and at
  the first read of each awake stretch even when it hasn't, so every stretch has a count to measure
  from. Zeros aren't kept: controllers, pods and forks count nothing.
- **Which components count:** those whose count has taken two values. The Red front derailleur
  always says 2000 and a tester's rear derailleur 6000, which look like placeholders; a count that
  never moves gets no chart and no figure. This covers rear derailleurs (shifts) and droppers
  (drops) as seen so far, and any front derailleur or shock that turns out to count for real.
- **No backfill.** Only the latest count was kept before, so history starts with this version.

### Awake stretches

- Every recorded sighting of a bike's component (at most one per component every 5 s) and every hub
  read extends the bike's latest stretch, or starts one after **15 minutes** of quiet. A café stop
  or a sleep at a gate stays one stretch; a longer stop makes two.
- A stretch ends at its last sighting less **5 minutes**, the time pack components keep advertising
  after they stop moving (protocol §2).
- **Pedalled:** its power meter was heard. A Quarq only wakes while the crank turns.

### Counting a stretch

A stretch's count runs from its own first read to the **next** stretch's first read. The bike can't
actuate while it sleeps, so that also catches the shifts after the stretch's last read (background
reads are 10 minutes apart). Until the next wake, the figure is a floor ("at least 212 shifts"). A
count that goes down (a reset or a replaced part) isn't counted for that stretch. Battery use is the
component's first and last reading in the stretch.

### Rides

A stretch is a ride when it lasted **10 minutes or more** and either shifted or dropped **10 or more
times** in all, or **was pedalled**. A bike on a car rack is awake for the whole drive with neither;
a few minutes in the work stand is too short. Drops count with shifts, so a mountain bike whose rear
derailleur sends a fixed figure can still tell a ride without a power meter. Whether a stretch is a
ride is decided when it's read, not stored, so the thresholds can change after a ride test without
a migration. Other stretches stay in Diagnostics.

There is no distance, speed or route: Quarq power needs a connection and notifications, and
Cassette's sessions stay short and read-only (0009). Ride screens say how a ride was worked out.

## Screens

- **Component screen:** the history chart runs on a time axis. The battery line sits over the bike's
  rides, shaded over 30 days only (at 90 days and a year a ride is a sliver). A component that counts
  gets bars underneath on the same axis: daily over 30 days, weekly over 90 days and a year, the
  latest lit, with the busiest day's or week's figure above them. Its stat cell shows the count and
  "+5,695 in 30 days"; the caption adds the count since the last charge. A count that never moved
  shows "—" and a note saying why there's no chart; it gets one once the count moves. Droppers say
  "Drops".
- **Bike screen:** a Rides panel below Refresh (the screen's one action stays put): the last ride
  with its time and count, a strip of time ridden on each day of the month, and the month's totals.
  On a tablet with the rail it's one full-width tile under the components.
- **Rides:** this month's rides, time and shifts, a line on what a ride is, then every ride by month,
  newest first. A ride whose count is still a floor says "at least" and is tagged Settling; the
  pedalled mark (⚡) shows only where pedalling is why it counted, since on a bike with a power meter
  it would be on every row. On a phone a ride opens its own page; on its side the totals sit left of
  the list; on an open fold and a tablet the list sits left of the ride it has open.
- **Ride:** its name (by the hour it started: morning, afternoon, evening, night), date and times;
  time, shifts and battery; when the bike was heard, with its longest quiet stretch cut out (stored
  per stretch, as the longest gap and when it began); each component's count and battery before and
  after; how Cassette knows; and a link to Diagnostics. Wider, the components move to the right.
- **One way in:** the Rides list opens from the bike screen only, not a component's; rides belong
  to the bike.
- **Diagnostics** lists two weeks of awake stretches, rides or not, each with its raw figures and
  why it isn't a ride, and opens the same page.

## Retention

Counts and stretches keep a year, like battery history (0010). History down-sampling (0010) isn't
wired up yet; when it is, it has to keep each component's first and last reading in every stretch,
or older rides lose their battery use.

## Why

Shift counts and ride time are what riders look at besides battery, and the data was already
arriving with every hub read and discarded. Settling a stretch's count at the next wake makes it
exact without extra reads.

## Open

- The thresholds (15 min join, 5 min tail, 10 min / 10 actuations) are first guesses from the
  protocol notes; tune them with ride tests and a tester's capture.
- Whether a front derailleur or shock count is real on other groupsets.
- iOS background frames carry no serial; stretches there depend on identifier matching (0017).
