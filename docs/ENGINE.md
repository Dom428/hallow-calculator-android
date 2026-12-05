# Hallow Calculator - engine rules (v1.2)

The calculation rules shared by **Hallow Calculator for Windows** and **Hallow Calculator for Android**. Both apps follow this file
and the two data files next to it, so the same input gives the same answer on the PC and on the phone:

- `data/games.tsv` - the game sensitivity (yaw) table
- `data/units.tsv` - the unit table (exact decimal factors)

If an app and this file disagree, this file wins and the app is fixed. Change this file first, then both apps.
The "Test cases" section at the end is the shared list every app's tests must pass.

---

## 1. Numbers

- Arithmetic is **decimal**, not binary floating point: at least 28 significant digits (Windows: `System.Decimal`; Android:
  `BigDecimal` with `MathContext.DECIMAL128`). `0.1 + 0.2` is exactly `0.3`.
- A value is either **exact** (decimal) or **approximate** (double). It becomes approximate only when:
  - a function needs it (trig, logs, `exp`, a non-whole power, a root that isn't exact), or
  - a decimal result would overflow (bigger than about 7.9e28, e.g. `30!`, `2^100`).
  Once approximate, the value stays approximate for the rest of the expression.
- A double result is turned back into a decimal by **rounding to 15 significant digits** (so `sin(30)` in degrees is `0.5`, not
  `0.49999999999999994`), when it fits in a decimal; otherwise it stays a double.
- `sqrt`, `cbrt`: if the 15-digit result squared (cubed) gives back the input exactly, the result is exact.
- Number input: digits with an optional `.` fraction (`.5` is fine) and an optional exponent `e`/`E` followed by an optional sign
  and digits (`1.5e3`). A comma between digits followed by exactly three digits is a thousands separator (`1,234,567.5`);
  any other comma is an error ("Unexpected ','").

### Display

- Exact results: rounded to **20 significant digits** (half away from zero), trailing zeros removed. `1/3*3` shows `1`.
- Approximate results: **15 significant digits**.
- Scientific notation when the absolute value is `>= 1e21` or (non-zero and) `< 1e-9`: mantissa up to 15 significant digits,
  `e+NN` / `e-NN` (`2^100` -> `1.26765060022823e+30`).
- No thousands separators in the result box unless the user turns on digit grouping (section 11; off by default). The history
  and the mini window may group digits for reading; copy always copies the plain form. Decimal point is always `.` (input also accepts `.` only).
- `-0` shows as `0`.

## 2. Expressions

### Tokens
| Kind | Accepted |
|---|---|
| numbers | see 1 |
| add / subtract | `+`  `-`  `−` (U+2212) |
| multiply | `*`  `×`  `x` (only between two numbers / closing brackets and numbers: `3x4`, `(2)x(3)`), `·` |
| divide | `/`  `÷` |
| modulo | `mod` (result has the sign of the left side, like C#'s `%`: `-7 mod 3 = -1`) |
| power | `^`  `**` |
| postfix | `!` (factorial), `%` (percent) |
| brackets | `(` `)` - missing closing brackets at the end are added automatically (`2*(3+4` = 14) |
| constants | `pi` `π` `e` `tau` `τ` (28-digit decimals, approximate) `ans` (the last result, 0 if none) `mem` (the memory value) |
| functions | `sin cos tan asin acos atan sinh cosh tanh ln log log2 sqrt √ cbrt ∛ abs exp floor ceil round` |

Names are case-insensitive. Spaces are ignored (except inside the natural-language forms in section 4).

### Precedence (lowest first)
1. `+`  `-` (binary, left to right)
2. `*`  `/`  `mod`  and **implicit multiplication** (left to right): `2pi`, `3(4)`, `(1+1)(2+2)`, `2sqrt(9)`, `(2)3`
3. unary `-` / `+` (prefix)
4. `^` (right to left: `2^3^2 = 512`). The exponent may start with a unary sign: `2^-1 = 0.5`.
   Because unary binds looser than `^`: `-2^2 = -4`, `(-2)^2 = 4`.
5. postfix `!` and `%` (tightest): `3!^2 = 36`, `2^3! = 64`, `50%^2 = 0.25`
6. function calls: a function name needs brackets (`sqrt(9)`; `sin 30` is the error "sin needs brackets, like sin(30)"), except `√` / `∛` which take the next number or bracket: `√9 = 3`,
   `√(9+7) = 4`, `2√9 = 6`.

### Percent
`x%` is a marked value: on its own it is `x / 100`. What it means depends on what it's attached to:
| Input | Means | Example |
|---|---|---|
| `a + b%` | `a + a * b / 100` | `84 + 15% = 96.6` |
| `a - b%` | `a - a * b / 100` | `200 - 10% = 180` |
| `a * b%` | `a * b / 100` | `84 * 15% = 12.6` |
| `a / b%` | `a / (b / 100)` | `30 / 50% = 60` |
| `b% of a` | `b / 100 * a` | `12% of 84 = 10.08` |
| `b%` alone | `b / 100` | `15% = 0.15` |
- "Attached" means the `%` term is the *direct* right operand of that `+` / `-`. `a` is the whole left side evaluated so far:
  `10 + 20 + 10% = 33`.
- Brackets drop the mark: `84 + (15%) = 84.15`.
- `of` is only allowed right after a percent (`12 of 84` is an error "'of' needs a percent before it, like 12% of 84"). The
  percent and the value after `of` (one factor: a number, bracket, constant or function, with its postfix / power) form one value,
  so it binds tighter than `*`: `2 * 50% of 10 = 10`, `12% of 84 + 1 = 11.08`.

### Functions
- Angles: `sin cos tan` take, and `asin acos atan` return, **degrees** or **radians** (the app's DEG / RAD switch; default DEG).
- In DEG mode, multiples of 90 are exact: `sin(180) = 0`, `cos(90) = 0`, `sin(270) = -1`. `tan(90)` (and 270 ...) is an error
  "tan isn't defined there". Any trig result with absolute value under `1e-15` becomes `0` (so `sin(pi)` in RAD is `0`).
- `ln`, `log` (base 10), `log2` need a value > 0 ("log needs a number above 0"). `log(1000) = 3` exactly (results that round to a
  whole number at 15 digits are whole).
- `sqrt` of a negative number: error "Square root of a negative number". `cbrt(-27) = -3`.
- `n!`: whole numbers 0..170 only ("Factorial needs a whole number from 0 to 170"). Exact up to `27!`, approximate after.
- `round` rounds half away from zero; `floor` / `ceil` as usual. `abs`, `exp` as usual.
- `x^y`: if `y` is a whole number with `|y| <= 1000` and `x` is exact, the power is computed exactly (repeated squaring; negative
  `y` divides). `0^0 = 1`. `0^-1` is "Can't divide by zero". A negative base with a non-whole exponent is an error
  "That power isn't a real number".

### Errors (exact wording, shown under the box; the box keeps what you typed)
`Can't divide by zero` · `Unexpected 'X'` · `Missing a number at the end` · `Too many closing brackets` · `Unknown name 'X'` ·
`Factorial needs a whole number from 0 to 170` · `Square root of a negative number` · `log needs a number above 0` ·
`tan isn't defined there` · `'of' needs a percent before it, like 12% of 84` · `That power isn't a real number` · `Number too big` · `asin / acos need a number from -1 to 1`.
An empty box is not an error (no result).

## 3. Memory and history

- Memory: `MC` (clear), `MR` (insert the memory value), `M+` / `M-` (add / subtract the current result), `MS` (store). Starts at 0;
  the "M" marker shows while it isn't 0. `mem` in an expression is the memory value.
- History: every evaluated line (input and result) is added at the top; at most 200 entries (oldest dropped). Clicking an entry
  puts its **input** back in the box; "copy" copies its result. Clearing asks first and can be undone right after.
- (1.2) **Pins**: an entry can be pinned. Pinned entries are listed first (newest pin first), don't count toward the 200, are
  never dropped and stay when the history is cleared (at most 50 pins). Unpinning puts the entry back among the others by its time.
- (1.2) **Search**: a search text keeps the entries whose input or result contains it (case-insensitive; spaces at the ends are
  ignored; digits also match the grouped form, so `1234` finds `1,234`). An empty search shows everything.
- (1.2) Copy can also copy the result **formatted** (digits grouped, `1,234,567.5`) on the PC; plain copy stays the default.
- `ans` = the newest history result.

## 4. Natural-language input (same box)

Tried **in this order** before the plain expression rules; the first that matches wins. Words are case-insensitive, spaces between
parts are free.

1. **Unit conversion**: `<expression> <unit> in|to|as <unit>` - e.g. `5 km in miles`, `2 GB in MB`, `100 F to C`, `(2+3) kg in lb`.
   The part before the first unit is an expression (section 2). The *last* ` in ` / ` to ` / ` as ` splits the target (`5 in in cm`;
   1.2: the words may overlap, so `5 ft 11 in in cm` splits before `cm`).
   (1.2) **Compound amounts**: the left side may be two or more `<number> <unit>` terms of one category, added up:
   `5 ft 11 in in cm` -> `180.34 cm`, `2 lb 8 oz in kg`, `1 h 30 min in min`, `5' 11" in cm`. A number here is plain digits
   with an optional `.` fraction (no expressions); a unit is everything up to the next number. Units of different categories:
   "Can't add ft and kg - length vs mass".
   Units come from `data/units.tsv`; both must be in the same category ("Can't convert km to kg - length vs mass").
   Unknown unit: "Unknown unit 'xyz'". Result: the number rounded to **10 significant digits**, a space, the target symbol
   (`3.106855961 mi`, `2000 MB`, `37.77777778 °C`). Temperature uses the offset column. Currency codes (`100 usd in eur`) go here
   too when currency is on (section 7); when it's off: "Currency is off - turn it on in Settings".
2. **Durations**: one or more duration terms joined by `+` / `-` (juxtaposed terms add: `3h 20m` = 3 h + 20 m). A term is a number
   directly followed by `d`, `h`, `m`, `min`, `s`, `ms` (here `m` = minutes). Plain numbers may multiply / divide a duration
   (`45m * 3`, `2h / 4`). Optional ` in <time unit>` at the end converts (`3h 20m in min` -> `200 min`).
   Result: `1d 2h 5m 30s` style - largest unit first, zero parts left out, seconds may have decimals (`1.5s`), `0s` for zero,
   a leading `-` when negative. Example: `3h 20m + 45m` -> `4h 5m`.
3. **Resolution scale**: `<W>x<H> at <P>%` (also `×`, `*`) -> `round(W*P/100) × round(H*P/100)` with half away from zero:
   `1920x1080 at 150%` -> `2880 × 1620`. (Shown with ` × `.)
4. **Percent of** and **percent add** are part of the expression rules (section 2): `12% of 84`, `84 + 15%`.

5. (1.2) **Named values**: `name = <line>` keeps a number under a name (section 9).

Anything else goes to the plain expression rules. A natural-language result is text; `ans` stays the last numeric result
(a conversion's number counts, a duration counts in seconds, a resolution doesn't change `ans`).

## 5. Programmer mode

- Whole numbers only, two's complement in the chosen **word size**: 8, 16, 32 or 64 bits (default 64), signed. Every result wraps
  to the word size (`127 + 1` in 8 bits = `-128`).
- (1.2) **Unsigned**: a switch next to the word size. The same bits, read as 0 .. 2^bits - 1: DEC shows the unsigned value, `/` and
  `mod` divide unsigned, `>>` fills with 0 (like `>>>`), unary `-` still wraps (`-1` = all ones). Changing signed / unsigned keeps
  the bits.
- A typed decimal number must fit 64 bits: signed up to 2^63 (which wraps to the lowest value), unsigned up to 2^64 - 1; bigger is
  "Number too big". HEX / OCT / BIN input is a bit pattern of up to 64 bits.
- Input base: HEX / DEC / OCT / BIN (digits of that base; `0x..`, `0b..`, `0o..` prefixes work in any base). The result shows in all
  four at once; HEX / OCT / BIN show the word's bits (no minus sign), DEC shows the signed value.
- Operators (lowest first): `|` / `or` · `xor` · `&` / `and` · `<<` `>>` · `+` `-` · `*` `/` `mod` (division truncates toward zero;
  "Can't divide by zero") · unary `-` `~` / `not` · brackets. `>>` is arithmetic (keeps the sign), `>>>` is logical. Shifts use
  the count modulo the word size. `nand` / `nor` = `not (a and b)` / `not (a or b)` at the `and` / `or` level.
- Changing the word size re-wraps the current value. Clicking a bit flips it.

## 6. Date mode

- **Between two dates**: years, months and days (calendar way: add whole years, then whole months, then days, from the earlier date;
  Jan 31 + 1 month = Feb 28/29), plus total days, total weeks + days, and **weekdays** = Monday-Friday dates in
  `[start, end)` (start counted, end not). Order doesn't matter (the result says "earlier/later").
- **Add / subtract**: a date plus or minus years, months, weeks and days (applied in that order; month ends clamp: Jan 31 + 1 month =
  Feb 28 (or 29)). Shows the date and its weekday.
- (1.2) **Workdays**: a date plus or minus N workdays: move one day at a time, counting each Monday-Friday date reached, until N
  are counted (`Fri 2024-12-27 + 3 workdays` = `Wed 2025-01-01`; from a weekend, `+ 1` is the next Monday; `+ 0` is the same date).
  No public holidays (they differ by country). N is a whole number from 0 to 100000.
- (1.2) **Age**: a birth date on a day (default today): years, months and days by the "between" rule; then the next birthday = the birth
  date plus (years + 1) years (a 29 February birthday falls on 28 February in other years) and the days until it, or "birthday today"
  when the birth date plus `years` years is that day. A birth date after the day is an error: "The birth date is after that day".
- Dates are calendar dates (no time of day, no time zones). Range 0001-01-01 to 9999-12-31 ("That date is out of range").

## 7. Units and currency

- The unit converter uses `data/units.tsv` only (exact decimals or fractions). Value -> base: `(x + offset) * num / den`;
  base -> value: `base * den / num - offset`. Results: 10 significant digits.
- Data sizes: `kB / MB / GB / TB / PB` are powers of 1000 (SI, what drive makers use), `KiB / MiB / GiB / TiB` are powers of 1024
  (what Windows Explorer shows, labelled "KB / MB / GB" there). `bit`, `kbit`, `Mbit`, `Gbit` are bits (8 per byte).
- **Currency is OFF by default.** Turned on, the rates come from one of two sources (1.2): **rates you type** (the default for a
  new start - nothing is downloaded) or the ECB. With the ECB as the source, the app fetches the European Central Bank's daily reference rates
  (`https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml`, no key, no account) **at most once per calendar day**,
  keeps the last good file, shows "Rates from the ECB, <date>" and works offline from the last fetch. A failed fetch keeps the old
  rates and says so. Rates are EUR-based: `amount * rate(to) / rate(from)` (EUR = 1). Currency results: 2 decimals
  (half away from zero) plus the code: `100 USD in EUR` -> `92.59 EUR`. Codes are the ECB's list plus EUR.
- (1.2) **Rates you type** (nothing is downloaded): a base code and lines of `<CODE> <rate>` (also `CODE = rate`, `CODE: rate`,
  `CODE<TAB>rate`) meaning 1 base = rate CODE. A code is 3 letters (any, not just the ECB's), a rate a positive decimal with `.`.
  Empty lines and lines starting with `#` are skipped; any other line that isn't a rate is an error "Line N isn't a rate - type it
  like USD 1.08", and the old rates stay. Saved on the device with the day they were saved ("Your rates, saved <date>"). The
  conversion is the same formula with the base = 1. When "rates you type" is the source, the app never fetches anything.
- ECB XML: `<Cube time="YYYY-MM-DD">` holds `<Cube currency="USD" rate="1.0800"/>` entries; anything else in the file is ignored.
  A file without a date or without any rate is "not usable" and the old rates stay.

## 8. Gamer tools

Sensitivity uses **yaw** = degrees turned per mouse count at in-game sensitivity 1, from `data/games.tsv` (or a custom yaw typed by
the user). Values marked `approximate` are shown with that word. Games with an empty yaw are listed as "not known yet".

| Tool | Formula |
|---|---|
| cm per 360 | `cm360 = 360 / (sens * yaw * dpi) * 2.54` |
| inches per 360 | `in360 = 360 / (sens * yaw * dpi)` |
| game A -> game B (same DPI) | `sensB = sensA * yawA / yawB` |
| game A -> game B, new DPI too | `sensB = sensA * yawA * dpiA / (yawB * dpiB)` |
| new DPI, same feel | `newSens = sens * oldDpi / newDpi` |
| frame time | `ms = 1000 / fps`; `fps = 1000 / ms` |
| refresh-rate budget | `ms per frame = 1000 / Hz` (also shown for 60, 120, 144, 165, 240, 360 Hz) |
| aspect ratio | `W:H` reduced by their greatest common divisor (`2560x1080` -> `64:27`), plus the decimal `W/H` and the nearest common name (16:9, 16:10, 21:9, 32:9, 4:3, 5:4, 3:2) when within 3% (the closest one) |
| resolution scale | per-axis `%`: `round(W*p/100) × round(H*p/100)`; pixels = `p^2 / 100` % of native |
| stream / recording size | `GB per hour = Mbps * 3600 / 8 / 1000` (bitrate in kbps: divide by 1000 first); size for a length = GB per hour * hours. Also MiB/GiB. |

Rounding for display: sensitivities 4 decimals (trailing zeros removed), cm/in per 360 two decimals, ms three decimals, GB two
decimals. VRAM estimates are deliberately **not** included (too unreliable).

## 9. Named values (1.2)

- `name = <line>` keeps the number of the line under `name` (also in the mini window and the phone's typed line). A name is 1 to 24
  letters or `_`, starting with a letter; case doesn't matter (`Rent` = `rent`). The line on the right is anything the box understands
  that gives a number (an expression, a conversion's number, a duration's seconds); one without a number (a resolution) is the error
  "Only a number can be kept in a name". The result shown is the right side's result; `ans` becomes its number.
- Built-in names can't be used: the functions, `pi π e tau τ ans mem x mod of in to as at` - "'pi' is a built-in name - pick another".
- In any line a kept name is a value: `rent * 12`, `2rent` (implicit multiplication), `rent + 10%`. A name that isn't kept is still
  "Unknown name 'X'". The names are kept on the device with the history (and removed with it when "keep the history" is off), at most
  100; each can be forgotten from the list. `name =` with nothing after it is "Missing a number at the end".

## 10. Graphs (1.2)

- One or more lines `y = <expression>` (the `y =` or `f(x) =` in front is optional) drawn over x. In a graph line `x` is the variable,
  never "times" (`2x` = 2 * x, `x^2`). Everything else is section 2: functions, DEG / RAD, named values, percent.
- Each line is evaluated at every pixel column (as a decimal value, then a double). Where it is an error (`sqrt(-1)`, `1/0`) there is
  a gap; a jump of more than the visible height between two columns isn't joined.
- Pan by dragging, zoom with the wheel / pinch or the + and - buttons (around the pointer / the middle); "Reset" goes back to
  x -10..10 and y -10..10 (y keeps the screen's aspect).
- **Roots and crossings** on a click / tap at `x0`, over the visible `[lo, hi]`: h(x) = f(x) for the roots of the line nearest the
  tap, h(x) = f(x) - g(x) for every pair of lines. With N = 400: `a = lo + (hi - lo) * i / N`, `b = lo + (hi - lo) * (i + 1) / N`
  for i = 0 .. N - 1 (computed in that order, in doubles). `a` is a candidate when h(a) = 0; [a, b] is bisected when h(a) and h(b)
  have opposite signs and |h((a + b) / 2)| <= |h(a)| + |h(b)| (so a pole like 1/x isn't a root); the last `b` = hi is a candidate when
  h(hi) = 0. Bisection: m = (a + b) / 2; stop when h(m) = 0, m equals a or b, or after 200 steps; keep the half where the sign
  changes; an undefined h(m) drops the candidate. The candidate nearest `x0` wins (the first one on a tie).
- Shown: `x = <x>` for a root, `x = <x>, y = <f(x)>` for a crossing, each value as a double brought back to a decimal (section 1)
  then rounded to **10 significant digits**; a value with |v| < (hi - lo) * 1e-9 shows as `0`. Nothing found: "No root here" /
  "No crossing here".

## 11. Digit grouping in the box (1.2)

- A setting (off by default). When on, the box shows the whole-number part of every number with `,` every three digits while you
  type, and a result put back in the box is grouped too. The engine already reads `1,234` (section 1); history, copy and `ans` keep
  the plain form.
- A number starts at a digit that doesn't follow a letter, a digit, `.`, `,` or `_`. Its whole part is its digits plus the
  commas that are thousands separators (section 1); those are regrouped. The fraction (`.` and digits) and an exponent (`e` / `E`,
  an optional sign, digits) are left as they are, and so is every other character.
- The caret stays after the same digit.

---

## Test cases (both apps must pass these)

Expression -> shown result (DEG mode unless noted).

```
1+2*3                 -> 7
(1+2)*3               -> 9
2^3^2                 -> 512
-2^2                  -> -4
(-2)^2                -> 4
2^-1                  -> 0.5
0.1+0.2               -> 0.3
1/3*3                 -> 1
10/4                  -> 2.5
7 mod 3               -> 1
-7 mod 3              -> -1
2(3+4)                -> 14
2pi                   -> 6.28318530717959
3!                    -> 6
3!^2                  -> 36
2^3!                  -> 64
20!                   -> 2432902008176640000
30!                   -> 2.65252859812191e+32
sqrt(16)              -> 4
√9                    -> 3
2√9                   -> 6
cbrt(-27)             -> -3
sin(30)               -> 0.5
cos(90)               -> 0
sin(180)              -> 0
tan(45)               -> 1
asin(1)               -> 90
log(1000)             -> 3
ln(e)                 -> 1
log2(1024)            -> 10
1,234+1               -> 1235
1.5e3                 -> 1500
2*(3+4                -> 14
15%                   -> 0.15
84 + 15%              -> 96.6
200 - 10%             -> 180
84 * 15%              -> 12.6
30 / 50%              -> 60
12% of 84             -> 10.08
10 + 20 + 10%         -> 33
84 + (15%)            -> 84.15
1/0                   -> error: Can't divide by zero
2+                    -> error: Missing a number at the end
(1+2))                -> error: Too many closing brackets
foo(2)                -> error: Unknown name 'foo'
(-1)!                 -> error: Factorial needs a whole number from 0 to 170
sqrt(-4)              -> error: Square root of a negative number
tan(90)               -> error: tan isn't defined there
5 km in miles         -> 3.106855961 mi
2 GB in MB            -> 2000 MB
2 GiB in MiB          -> 2048 MiB
1 GB in MiB           -> 953.6743164 MiB
100 F to C            -> 37.77777778 °C
100 C in F            -> 212 °F
0 C in K              -> 273.15 K
1 mi in km            -> 1.609344 km
60 mph in km/h        -> 96.56064 km/h
1 lb in kg            -> 0.45359237 kg
1 gal in L            -> 3.785411784 L
8 Mbit in MB          -> 1 MB
5 km in kg            -> error: Can't convert km to kg - length vs mass
5 km in parsecs       -> error: Unknown unit 'parsecs'
3h 20m + 45m          -> 4h 5m
1h 30m * 2            -> 3h
90m                   -> 1h 30m
3h 20m in min         -> 200 min
1920x1080 at 150%     -> 2880 × 1620
2560x1440 at 75%      -> 1920 × 1080
```

Gamer tools (from `data/games.tsv`):

```
CS2 sens 1, 800 DPI           -> 51.95 cm/360, 20.45 in/360
CS2 2 -> Valorant             -> 0.6286
CS2 1 -> Overwatch 2          -> 3.3333
Valorant 0.35 -> CS2          -> 1.1136
Apex 1.5 -> CS2               -> 1.5
CS2 1 @ 800 -> CS2 @ 1600     -> 0.5
144 fps                       -> 6.944 ms
6.944 ms                      -> 144.01 fps   (2 decimals for fps)
1920x1080 aspect              -> 16:9
2560x1080 aspect              -> 64:27 (about 21:9)
6000 kbps                     -> 2.7 GB per hour
```

Programmer (64-bit unless noted):

```
0xFF + 1                      -> DEC 256, HEX 100
5 and 3                       -> 1
5 or 3                        -> 7
5 xor 3                       -> 6
not 0                         -> -1  (HEX FFFF FFFF FFFF FFFF)
1 << 4                        -> 16
-16 >> 2                      -> -4
-16 >>> 60                    -> 15
127 + 1 (8-bit)               -> -128 (HEX 80)
```

Dates:

```
2024-01-01 .. 2024-12-31      -> 11 months 30 days; 365 days; 52 weeks 1 day; 261 weekdays
2024-01-31 + 1 month          -> 2024-02-29 (Thursday)
2023-01-31 + 1 month          -> 2023-02-28 (Tuesday)
2024-03-01 - 1 day            -> 2024-02-29 (Thursday)
```

Currency (with the test file: EUR base, USD 1.08, GBP 0.85, JPY 160):

```
100 USD in EUR                -> 92.59 EUR
100 EUR in USD                -> 108.00 USD
50 GBP in USD                 -> 63.53 USD
```

Named values (run in order; each line is entered, so a kept name stays for the next lines):

```
rent = 1450                   -> 1450
rent * 12                     -> 17400
Rent + 10%                    -> 1595
tax = 20%                     -> 0.2
rent + tax*rent               -> 1740
2rent                         -> 2900
km = 5 km in m                -> 5000 m
km / 1000                     -> 5
pi = 3                        -> error: 'pi' is a built-in name - pick another
x = 2                         -> error: 'x' is a built-in name - pick another
nope + 1                      -> error: Unknown name 'nope'
h = 1920x1080 at 50%          -> error: Only a number can be kept in a name
rent =                        -> error: Missing a number at the end
```

Compound units:

```
5 ft 11 in in cm              -> 180.34 cm
6 ft 2 in in m                -> 1.8796 m
5' 11" in cm                  -> 180.34 cm
2 lb 8 oz in kg               -> 1.133980925 kg
1 km 500 m in mi              -> 0.9320567884 mi
1 h 30 min in min             -> 90 min
5 in in cm                    -> 12.7 cm
5 ft 3 kg in cm               -> error: Can't add ft and kg - length vs mass
```

Digit grouping in the box (section 11):

```
1234567.891+12345             -> 1,234,567.891+12,345
-9876543                      -> -9,876,543
1,234,5678                    -> 1,234,5678
12,34+1                       -> 12,34+1
2.5e1000*1000                 -> 2.5e1000*1,000
1e+1000                       -> 1e+1000
log2(1024)+sqrt(10000)        -> log2(1,024)+sqrt(10,000)
0.00012345                    -> 0.00012345
```

Programmer, signed and unsigned (1.2):

```
255 + 1 (8-bit unsigned)                 -> DEC 0, HEX 0
0 - 1 (8-bit unsigned)                   -> DEC 255, HEX FF
-1 (16-bit unsigned)                     -> DEC 65535, HEX FFFF
not 0 (8-bit unsigned)                   -> DEC 255, HEX FF
0x80 >> 4 (8-bit unsigned)               -> DEC 8, HEX 8
0x80 >> 4 (8-bit)                        -> DEC -8, HEX F8
200 / 3 (8-bit unsigned)                 -> DEC 66, HEX 42
200 / 3 (8-bit)                          -> DEC -18, HEX EE
200 mod 7 (8-bit unsigned)               -> DEC 4, HEX 4
-1 / 2 (64-bit unsigned)                 -> DEC 9223372036854775807, HEX 7FFF FFFF FFFF FFFF
18446744073709551615 (64-bit unsigned)   -> DEC 18446744073709551615, HEX FFFF FFFF FFFF FFFF
9223372036854775808 (64-bit)             -> DEC -9223372036854775808, HEX 8000 0000 0000 0000
9223372036854775809 (64-bit)             -> error: Number too big
18446744073709551616 (64-bit unsigned)   -> error: Number too big
```

Dates (1.2):

```
2024-12-27 + 3 workdays       -> 2025-01-01 (Wednesday)
2024-12-30 - 1 workday        -> 2024-12-27 (Friday)
2024-12-28 + 1 workday        -> 2024-12-30 (Monday)
2024-12-28 + 0 workdays       -> 2024-12-28 (Saturday)
2026-12-07 + 10 workdays      -> 2026-12-21 (Monday)
age 1990-05-15 on 2026-12-05  -> 36 years 6 months 20 days; next birthday 2027-05-15 (in 161 days)
age 2000-02-29 on 2025-03-01  -> 25 years 1 day; next birthday 2026-02-28 (in 364 days)
age 1990-05-15 on 2026-05-15  -> 36 years; birthday today
age 2030-01-01 on 2026-12-05  -> error: The birth date is after that day
```

Graphs (DEG unless noted; "view lo..hi" is the visible x range):

```
x^2 - 2, root near 1, view -5..5                   -> x = 1.414213562
x^2 - 2, root near -3, view -5..5                  -> x = -1.414213562
sin(x), root near 170, view -360..360              -> x = 180
sin(x), root near 3, view -10..10 (RAD)            -> x = 3.141592654
1/x, root near 0, view -5..5                       -> No root here
x^2 & x + 2, crossing near 3, view -5..5           -> x = 2, y = 4
x^2 & x + 2, crossing near -3, view -5..5          -> x = -1, y = 1
2x + 1 & 3 - x, crossing near 0, view -10..10      -> x = 0.6666666667, y = 2.333333333
x^2 + 1 & 0, crossing near 0, view -5..5           -> No crossing here
```

Currency with rates you type (base USD; the lines `EUR 0.92` and `GBP = 0.79`):

```
100 USD in EUR                -> 92.00 EUR
100 EUR in GBP                -> 85.87 GBP
50 GBP in USD                 -> 63.29 USD
```
