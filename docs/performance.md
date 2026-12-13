# Performance (2026-12-08)

Measured on a 4-core cloud machine (OpenJDK 21), best of 3, `--headless 300` from the fixed seed.
Every change below gives **exactly the same world**: the 300-year baseline, the 6-seed fingerprints
and the calibration report are byte-identical before and after.

| | before | after |
|---|---|---|
| 300-year headless run | 17.3 s (1,715 ns a person-day) | 13.1 s (1,314 ns a person-day) |
| its peak memory (RSS) | 254 MB | 188 MB (139 MB with `-Xmx64m`) |
| `calibrate.sh` (8 seeds x 300 years) | 39 s | 29 s |
| full `./test.sh` (17 test classes) | 276 s | 126 s |

## What changed

- **Choosing a camp site** (`land/Camp.best`, monthly) scored all 4,096 tiles by walking the 21 x 21 tiles around each: 10 % of all run time. It now builds summed-area tables, one per carry percentage, so a site is ~30 box lookups. Each tile is still rounded on its own, so the scores are the same numbers (checked against the old `score()` on every site).
- **Game** (`land/Game.month`): each place's tile counts and standing food were recounted for every one of the species; now once per place.
- **Herds** (`Farming.herdNeed`) were summed over every animal kind for every person every day; now cached until the herds change (monthly). The cache field is `transient`, and `FingerprintTest` skips transient fields.
- **Crops by year** (`tech/Crops.at`) kept one shared slot: worlds running side by side (calibration, tests) in different years kept throwing each other's out and rebuilding sorted crop lists. Now one entry per year.
- **Lookups by name in hot loops**: `Techs.get("farming")` in `Farming.farms`, `Techs.get(i.tech)` in `Crafting.best` and `Settlement.available` now resolve once. `Farming.urge` returns early for bands that do not farm. `Needs.weight` only looks up the personality variant for the two goals that use it.
- **Tests run side by side**: `test.sh` runs the 17 test classes on every core (longest first) and prints each one's output whole, in a fixed order; `MEATBOX_JOBS=1` runs them one at a time. `SocietyTest` runs its three 400-year worlds in parallel.
- **JVM settings**: a world's live data is ~16-20 MB, but the default collector sized the heap at ~250 MB. The run, bench and calibrate scripts now use `-XX:+UseSerialGC` with a heap cap (256 MB-1 GB): less memory and ~5 % faster for this single-threaded loop.
- `build.bat`/`test.bat` now list the `household` and `diet` folders too.

## What was not done, and why

- **Threads inside one world**: every person's day draws from one random-number stream in a fixed order, which is what makes a seed reproducible. Splitting people across threads would change the order of draws and so the world. A day is ~130 microseconds of work for ~70 people, so handing parts of it to other threads would cost about as much as it saves. Parallelism pays across worlds instead (calibration, the tests, `ShortageTest`, `RegionTest`), which is where it is used.
- **GPU**: the work is branchy integer logic per person (illness, decisions, kin), not large uniform arithmetic, and there are tens to hundreds of people, not millions. Copying state to a GPU each day would cost more than the day itself. There is no GPU on the build machine either.
- What is left is spread thin: no single method is above ~6 % of the time (illness, decisions, abilities, diet, the mind). Cost per person-day stays flat as bands grow (checked up to ~160 people), so nothing scales badly.

## How to measure

    ./build.sh && java -XX:+UseSerialGC -Xmx256m -jar meatbox.jar --headless 300 | tail -2   # prints ns per person-day
    java -XX:StartFlightRecording=filename=rec.jfr,settings=profile -jar meatbox.jar --headless 300
    jfr print --events jdk.ExecutionSample rec.jfr                                          # where the time goes
