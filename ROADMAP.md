# Hallow Calculator for Android - roadmap

## Done in 1.0
- The PC's engine rules (docs/ENGINE.md), basic / scientific / programmer / date modes, natural input, unit converter, currency (off by
  default), gamer tools, Quick Settings tile, mini calculator and sens favourite widgets, Hallow Hub status

## Done in 1.1
- Searchable pinned history, named values, Graph tab, unsigned programmer, workdays and age, compound units, digit grouping, typed
  currency rates

## Done in 1.3
- Faster: baseline profile; the ECB rates parsed once per file, their patterns compiled once (SpeedTest: a key press 0.41 → 0.17 ms)

## Done in 1.2
- "Hallow Calculator <version> is ready" from Hallow Hub 1.3 (the shared HubUpdate.kt): Update / Later, "too old to work with your PC
  apps", on the five tabs only; Settings > Updates > Tell me when an update is ready

## Done in 1.4
- Update notes arrive sooner: when Hallow Hub's list is out of date, the app asks Hub to check the PC and looks again a minute later

## Next
- Parametric (`x(t)=..., y(t)=...`) and polar (`r = ...θ`) lines on the Graph tab, matching Hallow Calculator 1.3 on the PC (same
  ENGINE.md cases, checked by `SharedFilesSyncTest`)
- Save / share the graph as a picture (the PC's Save / Copy picture in 1.3)
- A phone cross-test with the PC: the same ENGINE.md cases on both, results compared
- Game yaw values for more games (The Finals, Fortnite, Delta Force) - only with a documented source, shared with the PC

## Not planned
- Currency rates from the internet by default: the app stays offline unless currency is turned on in Settings
