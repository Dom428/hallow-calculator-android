# Hallow Calculator for Android

The phone version of Hallow Calculator: the same engine rules as the PC app (`docs/ENGINE.md`), basic / scientific / programmer / date
modes, natural-ish input ("12% of 84", "3h 20m + 45m", "5 km in miles"), a unit converter, currency (off by default; ECB daily rates),
gamer tools (sensitivity by game, DPI and cm/360; FPS and frame time; aspect ratio and render scale; stream bitrate), a Quick Settings tile,
a mini calculator widget, a sens favourite widget and a Hallow Hub status provider.

## Shared files (keep them identical to the PC's)
- `docs/ENGINE.md` - the rules and the shared test cases (`SharedRulesTest` runs them all)
- `app/src/main/resources/data/units.tsv`, `app/src/main/resources/data/games.tsv` - the unit and game tables

They are copies of `HallowCalculator\docs\ENGINE.md` and `HallowCalculator\data\*.tsv`. Change the PC's first, then copy them here;
`SharedFilesSyncTest` fails when a copy differs from the PC's (it's skipped when the PC repo isn't next to this one).

## Build
JDK in `C:\Users\<you>\Android\jdk`, offline: `gradlew --offline testDebugUnitTest assembleRelease`. Release signing reads the
git-ignored `signing.properties` (keystore, alias and a password file outside the repo). Screenshots: `gradlew --offline recordPaparazziDebug`.
