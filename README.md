# Hallow Calculator for Android

The phone version of Hallow Calculator: the same engine rules as the PC app (`docs/ENGINE.md`), basic / scientific / programmer / date
modes, natural-ish input ("12% of 84", "3h 20m + 45m", "5 km in miles"), a unit converter, currency (off by default; ECB daily rates),
gamer tools (sensitivity by game, DPI and cm/360; FPS and frame time; aspect ratio and render scale; stream bitrate), a Quick Settings tile,
a mini calculator widget, a sens favourite widget and a Hallow Hub status provider.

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
