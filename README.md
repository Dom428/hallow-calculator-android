# Hallow Calculator for Android

The phone version of Hallow Calculator: the same engine rules as the PC app (`docs/ENGINE.md`), basic / scientific / programmer / date
modes, natural-ish input ("12% of 84", "3h 20m + 45m", "5 km in miles"), a unit converter, currency (off by default; ECB daily rates),
gamer tools (sensitivity by game, DPI and cm/360; FPS and frame time; aspect ratio and render scale; stream bitrate), a Quick Settings tile,
a mini calculator widget, a sens favourite widget and a Hallow Hub status provider.

## What's new in 1.4
- Update notes arrive sooner: when Hallow Hub's list is out of date, the app asks Hub to check your PC and looks again a minute later, so "Hallow Calculator 1.4 is ready" shows while the app is still open, not the next time. It also asks Hub again whenever you come back to the app after 15 minutes. (shared file `com/hallow/hubupdate/HubUpdate.kt`, version 2: asks Hub every 15 minutes at most, asks it to check the PC when its list is over an hour old, then asks again after 1 minute, up to 3 times.)

## What's new in 1.3
- **Faster.** A **baseline profile** (`app/src/main/baseline-prof.txt`, through `androidx.profileinstaller`) lets Android compile the
  app's code when it installs or updates it. With currency on, the ECB file is parsed once and kept until it changes (the answer under
  the line parsed it again on every key press) and its patterns are compiled once. Everything full (the whole ECB table, 250 history
  lines, 30 names; `SpeedTest`, JVM): a key press 0.41 → 0.17 ms; the rest (history search 0.05 ms, = 0.2 ms) was already quick.

## What's new in 1.2
- **Tells you when an update is ready** (with **Hallow Hub for Android 1.3**): when your PC has a newer Hallow Calculator, a calm sheet at
  the bottom of the calculator says "Hallow Calculator 1.3 is ready", with the notes, **Update** (opens Hallow Hub on this app and starts
  the update - Android still asks when it needs to) and **Later** (24 hours; a newer version shows again). When this version is too old
  to work with your PC apps it says so, and Later lasts an hour at most. Only on the five tabs - never over History or Settings.
- **Settings > Updates > Tell me when an update is ready** (on). It's kept in its own small preferences file, so 1.1's settings load
  as they were.
- It asks only the real Hallow Hub (`com.hallow.hub` signed with Hub's certificate), when the app opens and at most every 6 hours while
  it stays open - no new permission. Without Hub, or with Hub 1.2 or older, nothing shows and nothing changes.
- The shared file `app/src/main/java/com/hallow/hubupdate/HubUpdate.kt` is Hallow Hub for Android's reference copy, unchanged;
  `HubUpdateTest` checks it matches Hub's when Hub's repo is next to this one.

## What's new in 1.1
The phone side of Hallow Calculator 1.2 for the PC - the same rules (docs/ENGINE.md sections 3-11) and the same shared test cases:
- **History**: search it (it also finds `1,450` when you type `1450`), pin lines to the top (pins don't count toward the 200 and stay
  when you clear), tap a line to use it again.
- **Named values**: `rent = 1450`, then `rent * 12`. Listed on the History page (forget one with its x); kept with the history.
- **Graph** tab: up to four lines y = f(x); drag to move, pinch or + / - to zoom, Reset; tap to find the root or the crossing nearest
  your finger (the same rule as the PC, so both give the same x).
- **Programmer**: Signed / Unsigned at 8, 16, 32 and 64 bits.
- **Date**: workdays (a date plus or minus N Monday-to-Friday days) and age (with the next birthday).
- **Compound units** (`5 ft 11 in in cm`) and **digit grouping in the box** (Settings, off by default).
- **Currency without a download**: with currency on, the default is now rates you type in Convert > Currency (`USD 1.08` a line against
  a base you pick), kept on the phone - nothing is downloaded. The ECB download is still a choice in Settings (if you had currency on in
  1.0 it stays on the ECB).

## Shared files (keep them identical to the PC's)
- `docs/ENGINE.md` - the rules and the shared test cases (`SharedRulesTest` and `SharedRules11Test` run them all)
- `app/src/main/resources/data/units.tsv`, `app/src/main/resources/data/games.tsv` - the unit and game tables

They are copies of `HallowCalculator\docs\ENGINE.md` and `HallowCalculator\data\*.tsv`. Change the PC's first, then copy them here;
`SharedFilesSyncTest` fails when a copy differs from the PC's (it's skipped when the PC repo isn't next to this one).

## Build
JDK in `C:\Users\<you>\Android\jdk`, offline: `gradlew --offline testDebugUnitTest assembleRelease`. Release signing reads the
git-ignored `signing.properties` (keystore, alias and a password file outside the repo). Screenshots: `gradlew --offline recordPaparazziDebug`.
