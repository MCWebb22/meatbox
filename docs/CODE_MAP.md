# Code map: where everything is

Short sections. Read only the one you need.

## The 30-second version

- **All state** is in one object, `World` (`src/meatbox/core/World.java`). Every person is a number `p`, and each field is an array indexed by `p`.
- **One day** is `Sim.day()` (`core/Sim.java`). It does the land, then runs `PersonDay.run(p)` for every living person.
- **One person's day** is 9 short steps in `core/PersonDay.java`, in order.
- **Every tuning number** is in `core/Config.java`.
- **What can exist** (eras, techs, buildings, trades, items, materials, animals, crops) is data in `tech/`. **What does happen** with it (water, kit, houses) is in `build/`; who knows what is in `knowledge/`.
- **The windows only look.** Nothing in `ui/` changes what happens.

## Folders

| Folder | What lives there | Files |
|---|---|---|
| `meatbox/` | how a run starts | `Main` |
| `core/` | state, the daily loop, tuning, randomness | `Config`, `World`, `Sim`, `PersonDay`, `Rng` |
| `land/` | hills, rivers and lakes, rain, soil, woods, the camp and moving it, the 320 km region around it (bands live there; the farming frontier), seasons, wild food, store, fire, places, wild animals and hunting, fields, gardens, orchards and herds (docs/land.md) | `Terrain`, `Soil`, `Trees`, `Camp`, `Region`, `Climate` (seasons and the Ice Age), `Hazards` (accidents where the work is), `Dirt` (fouled water, rodents), `Food`, `Fire`, `Places`, `Game`, `Farming`, `Wildlife` (words for the window) |
| `diet/` | what food is made of (protein, vitamin C, iron, vitamin D, sugar) by source; each person's nutrient status; the risk of scurvy, anaemia, kwashiorkor, caries; stunting (docs/diet.md) | `Diet` |
| `society/` | couples, kin, ties, leaders, customs and peoples, faiths, the neighbouring bands, feuds, war and realms | `Society`, `Bonds`, `Culture`, `Faith`, `Bands`, `War` |
| `household/` | households: who eats at which hearth, larders, meat and plant sharing, asking for food, feasts, land and herd ownership, inheritance, bride price, theft, wealth inequality | `Hearths`, `Estate`, `Theft` |
| `lang/` | made-up languages: sounds, syllable rules, grammar, naming, spelling; descent by sound laws; who speaks what (docs/language.md) | `Speech`, `Language`, `Phon`, `Lexicon` |
| `tech/` | the encyclopedia, data only: eras, techs, buildings, trades, items, materials, animals, crops | `Units`, `Eras`, `Techs`, `Structures`, `Professions`, `Items`, `Materials`, `Animals`, `Crops`, `Effects` (what each tech does), `TechCatalogue` |
| `build/` | what people make of it: water, materials, kit, houses and workplaces, and the daily know-how step | `Water`, `Gathering`, `Crafting`, `Settlement`, `Research` |
| `knowledge/` | know-how held by people: who can do what, invention, teaching, loss; the essential techs of each age and the scientists working on them | `Know`, `Invent`, `Teach`, `Ages`, `Scholars` |
| `education/` | family incomes, savings, how well people handle money; school, college: places, cost, grants, loans, degrees | `Money`, `University` |
| `industry/` | mines, works and power stations: what they make, what they burn, what stops without it | `Goods`, `Plants`, `Industry` |
| `weather/` | each day's rain, snow, wind and storms, the soil's water and the river; floods, gales, hail, drought, wildfire, house fires, earthquakes (docs/weather-arts-law.md) | `Weather`, `Disasters` |
| `arts/` | songs, tales, dances, carvings and more: made by people, learned at the evening fire, forgotten or written down; feasts and games | `Forms`, `Works`, `Arts` |
| `law/` | how the band decides, the nine laws, how well they are kept, trials, the common granary | `Laws` |
| `market/` | market day: the price of food, households buying and selling food and 20 wares, merchants from outside; treasures passed from band to band before coin (docs/market.md) | `Wares`, `Market`, `Exotics` |
| `boats/` | boats, fishing from them, fish stocks, shipwreck, voyages (docs/boats.md) | `Boats` |
| `play/` | children's games and what they teach, playmates; matches against other bands, brawls, leagues (docs/play.md) | `Play`, `Sport` |
| `wild/` | what wild animals do: learn to fear hunters, migrate, eat each other, starve in hard winters, raid herds and fields, turn on people (docs/animals.md) | `Beasts` |
| `hardship/` | what a bad harvest does: how much grain to keep and sow, loans of grain, land lost to lenders, service, riots, flight, famine (docs/hardship.md) | `Debt`, `Hardship` |
| `body/` | organs, bones, blood, abilities, genes, a person's illnesses | `Body`, `Bones`, `Skeleton`, `Health`, `BodyChemistry`, `Abilities`, `Genes` (disease genes and the read API for looks and ancestry), `Genome` (128 loci: skin, eyes, hair, height, lactase, immunity genes, HLA, neutral markers, lineages, band gene pools) |
| `pathogen/` | catching diseases: who meets whom, strains that mutate, immune memory, new diseases from animals | `Profiles` (route, r0, mutation, immunity per disease), `Strains`, `Contagion`, `Spillover` |
| `medicine/` | nursing the sick, remedies, what people believe works and how they learn it | `Herbs` (32 remedies, true effects), `Healers` (beliefs, teaching, the healer), `Care` (carers, doses, effects), `Treatments` (medical techs and vaccines) |
| `illness/` | the condition engine and the 550 conditions | `Afflictions`, `Catalogue`, `CatalogueGbd`, `CatalogueDsm`, `Risk`, `Coverage` |
| `mind/` | decisions and state of mind (camp work on days with nothing pressing) | `Mind`, `Psych`, `Needs`, `BaselineBehaviour` |
| `people/` | names and personalities: naming traditions, families, Myers-Briggs types and variants; rearing: birth spacing, children's work, grandmothers, orphans (docs/diet.md) | `NameLists`, `Cultures`, `Names`, `Types`, `Personality`, `PeopleCatalogue`, `Rearing` |
| `report/` | the `--headless` statistics, and the check against real forager and farmer data | `Headless`, `HealthReport`, `BiologyReport` (genes, germs, medicine), `Calibration` |
| `ui/` | the windows and the journals | `Browser`, `HealthText`, `TextMode`, `Journal`, `Thoughts`, `MindLog`, `Screen`, `RegionView` (the regional map, `--region`) |
| `ui/ascii/` | the Dwarf Fortress style camp map (`--camp`): one tile at 1 m per cell, a glyph and colour for every kind of thing | `Glyphs`, `Cp437`, `CampMap`, `CampGround`, `CampLayers`, `CampView` |

Each folder has a `package-info.java` with a one-line description of every file in it. Each file starts with a summary box (`=====`) saying what it does and who calls it. Every method has a doc comment (`/** ... */`) saying what it does in the simulation; keep it that way when adding one.

## "I want to..."

| I want to... | Go to |
|---|---|
| change a number (birth rate, food yield, cold...) | `core/Config.java`. Labels: `[src]` sourced, `[src~]` loosely sourced, `[tune]` chosen to make it behave, `[guess]` no source |
| add an illness | one `add(new Aff(...))` line in `illness/Catalogue.java` (or `CatalogueGbd` / `CatalogueDsm`), in the section for its kind. The chain methods are listed at the top of `illness/Afflictions.java` |
| change what happens when someone catches an illness | `Health.giveAff()`: `freeSlot`, `pickSite`, `firstHit`, `lastingDamage`, `duringPregnancy` |
| add a risk factor for illnesses | `illness/Risk.java`: a new `CH_` number and its case in `channel()` |
| change how a disease spreads, mutates or is remembered | one `p(...)` line in `pathogen/Profiles.java` (every catalogue condition with `.spreads()` needs one) |
| add a gene or change starting allele frequencies | `body/Genome.java`: the `L_` numbers and the `q(...)` table by region |
| add a remedy | one `h(...)` line in `medicine/Herbs.java` (and raise `Herbs.N`) |
| see how a person looks, their ancestry, who nurses them | `Genes.describe`, `Genes.ancestry`; the Health tab (`ui/HealthText.genes` and `care`) |
| change what people decide to do | `mind/Mind.java`, method `act()`: `urges()` (needs), `choose()` (goal), `carryOut()` (walk and work) |
| change which need comes first (water, food, shelter) | `Mind.choose()`: the tiers (`TIER_WATER`, `TIER_FOOD` in Config) and when shelter jobs open (`WATER_MET_DAYS`, `FOOD_MET_DAYS`) |
| change drinking, thirst | `build/Water.java` (`need`, `drink`, `fetch`) and the `DRINK_`, `HYD_` numbers in Config |
| change the hills, rivers, lakes or ground kinds | `land/Terrain.java` (`generate`); numbers under LAND in Config |
| change soil, rain or shifting fields | `land/Soil.java` (`year`, `growth`, `harvest`) and `Farming.planFields` |
| change how woods grow, are cut or coppiced | `land/Trees.java` (`grow`, `fell`, `manage`) |
| change the Ice Age, sea level, CO2 or volcanic years | `land/Climate.java` (`ANOM`, `CO2`, `SEA`, `ERUPTIONS`; `-Dmeatbox.iceage=off`, `-Dmeatbox.icePct=65`) |
| change where accidents happen (rivers, snakes, predators, hearths, herds, slopes) | `land/Hazards.java`, read by `illness/Risk.channel`; the conditions are in `CatalogueGbd` (injuries) |
| change how dirty the water gets with crowding, herds and wells | `land/Dirt.java` |
| change rain, wind, snow or how weather slows work | `weather/Weather.java` (`WET_AFTER_DRY`, `MEAN_MM10`, `outdoor`, `chill`) |
| change how often disasters strike or what they do | `weather/Disasters.java`: one method per kind |
| add a game or sport | one line in `Sport.GAMES` |
| add a kind of boat | one line in `Boats.KINDS` |
| change wariness, wolves, migration, raids, man-eaters | `wild/Beasts.java` (constants at the top) |
| change reserves, famine, service, riots | `hardship/Hardship.java` (constants at the top) |
| change what loans cost and when land is lost | `hardship/Debt.java` |
| add a thing people buy | one line in `market/Wares.java` (and raise `Wares.N`) |
| change food prices, merchants or who buys what | `market/Market.java` (`scarcity`, `food`, `shop`) |
| add a kind of art | one line in `arts/Forms.java` |
| change what songs and tales are about, or their titles | `arts/Works.java` (`subject`) |
| change how art is learned, lost, or helps people | `arts/Arts.java` (`perform`, `month`, `year`, `warned`) |
| add a law, or change when it is wanted | `law/Laws.java` (`measure` = the need, `favours` = who votes for it); the file that obeys it reads `Laws.effect` |
| change how game can be hunted out | `land/Game.java` (`region`, `REGION_FULL`, `ALLEE`, `GONE`) |
| change carrying costs or when the band moves camp | `land/Camp.java` (`carryPct`, `score`, `gainPct`, `day`) |
| change the regional map, where bands live, walking distances or the farming frontier | `land/Region.java` (`generate`, `carry`, `travelKm`, `yearly`); bands' use of it in `society/Bands.java` (`site`, `score`, `move`) |
| draw the land at any scale (camp map) | `Terrain.cell`, `Terrain.elevAt`, `Terrain.riverWidth` (docs/land.md, *For maps*) |
| add a technology | one `t(...)` line in `tech/Techs.java`, in date order. `.fx(FX_..., n)` gives it an effect in the sim |
| change which techs an age must have before the next | `tech/Eras.java` (`ESSENTIAL`, one array per age); the gate is `knowledge/Ages.java` |
| change how much faster research gets with each age | `knowledge/Scholars.java` (`GROWTH`, `speed`) |
| change how many scientists a nation has, or how much a degree counts | `knowledge/Scholars.java` (`PER_MILLION`, `DEGREE_X`) |
| change how many go to college, what it costs, grants and loans | the tables at the top of `education/University.java` |
| change what people earn, save, or how well they handle money | `education/Money.java` (`pay`, `month`, `skills`) |
| change what a mine, works or power station makes and burns | `industry/Plants.java` (one line per plant), `industry/Goods.java` (use per person); what a tech runs on is `.runsOn(...)` in `tech/Techs.java` |
| change what a medicine or vaccine does | one `r(...)` line in `medicine/Treatments.java` |
| add a building or a trade's workplace | one `s(...)` line in `tech/Structures.java` (`.home(people, warmth)` or `.work(trade, W_..., pct, minPop)`), and the trade in `tech/Professions.java` |
| add a tool, weapon, garment or vessel | one `i(...)` line in `tech/Items.java`. `.kit(class, effect, ...)` makes the sim craft it |
| add an animal | one `a(...)` line in `tech/Animals.java` (`.dom(year, perPerson)` for livestock) |
| add a crop, or change what fields yield | one `c(...)` line in `tech/Crops.java`; the field rotation is `Crops.rotation`, used by `land/Farming.harvest`; gardens, orchards, fibre and trade plots use `Crops.garden`/`orchard`/`fibre`/`goods` |
| change how houses are planned, built, decay or filled | `build/Settlement.java`: `plan`, `work`, `decay`, `house`, `spread`, `bestHome` |
| change hunting (success, quarry, danger) | `land/Game.java` (`hunt`, `month`) and `Mind.huntUrge`; numbers under HUNTING in Config |
| change fields, harvests or herds | `land/Farming.java` (`planFields`, `work`, `harvest`, `plant`, `pickOrchards`, `herds`); numbers under FARMING in Config |
| change marriages, families joining, trade with other bands | `society/Neighbours.java`; numbers under NEIGHBOURS in Config |
| change courtship, divorce, polygyny, paternity | `society/Bonds.java` |
| change how customs pass on and what pushes them | `society/Culture.java` (`pressures`, `targets`) |
| change prophets, conversion, sacrifice | `society/Faith.java` |
| change what is shared, who asks whom for food, rations by household | `household/Hearths.java` |
| change land claims, inheritance, bride price, herd luck | `household/Estate.java` |
| change gossip, shirkers, would-be bosses, sanctions, gift partners | `society/Repute.java` |
| change feuds, homicide and what the band does to killers | `society/Conflict.java` |
| change raids, war, massacres, conquest | `society/War.java`, realms in `society/Polity.java` |
| change when the tribe forgets a skill | `Research.maybeForget` (`FORGET_POP`, `FORGET_PCT`) |
| change tool wear and crafting | `build/Crafting.java`: `day` (wear, then plan), `need`, `work` |
| change how fast history moves | `build/Research.java` (`day`), era pace in `tech/Eras.java`, `-Dmeatbox.start=` and `-Dmeatbox.invent=` (% of the usual rate of invention) |
| regenerate the catalogue doc | `java -cp out meatbox.tech.TechCatalogue > docs/tech-catalogue.md` (the making test fails if you forget) |
| change how food grows or is shared | `land/Food.java` (growing, gathering, the store) and `PersonDay.eat()` (who eats what) |
| change how cold hurts | `PersonDay.eatAndWarm()` (how cold a person gets), `land/Fire.java` (firewood) |
| change healing, ageing, organ damage | `PersonDay.bodyHeals()` and the `Body.java` table (regen, age, o2, pain per part) |
| change broken bones | `body/Skeleton.java` (physics; `fracture()` = `malunion`, `openFracture`, `nearbyDamage`) and `body/Bones.java` (the table) |
| change blood values | `body/BodyChemistry.java` and `PersonDay.bloodstream()` (`oxygen`, `infection`, `toxins`, `heartRate`) |
| change walking, hands, sight... scores | `body/Abilities.java`: one method per score (`leg`, `mobility`, `hand`, `vision`...) |
| add names, or a naming tradition | the lists in `tools/names/` then `python3 tools/names/gen.py`; group traditions into families with dates in `people/Cultures.java` |
| change a personality type or variant | `people/Types.java`: one `t(...)` line per type (goal %, stress, rest, sticky...), one `v(...)` line per type's Assertive and Turbulent variants |
| change personal needs, the grip | `mind/Needs.java` (`afterDay` builds and meets them, `weight` bends job choice) |
| change the thought log or the Mind tab | `ui/MindLog.java` |
| regenerate the names and personality docs | `java -cp out meatbox.people.PeopleCatalogue names > docs/names-catalogue.md` and `... personality > docs/personality-catalogue.md` (the people test fails if you forget) |
| change mood, anxiety, suicide | `mind/Psych.java`: `compute()` is the sum, one method per part of it |
| change what causes a death to be blamed on | `PersonDay.blame()` |
| change births | `Sim.giveBirth()` and `PersonDay.pregnancy()` |
| check the sim against real demography, or add a benchmark | `./calibrate.sh` writes `docs/calibration-results.md`; one `new Bench(...)` line in `report/Calibration.java`; sources in `docs/calibration.md` |
| add a column to the statistics | `report/Headless.java` (`yearRow`, `deaths`, `timeUse`) or `report/HealthReport.java` (one method per section) |
| change the window | `ui/Browser.java` (default), `ui/HealthText.java` (its Health tab), `ui/Screen.java` (`--map`, side panel = `panelWho`, `panelBlood`...) |
| give a new kind of thing a character and colour on the camp map | one `add(...)` (or `auto(...)`) line in `ui/ascii/Glyphs.java`; it refuses a clash. Then `java -cp out meatbox.ui.ascii.Glyphs > docs/glyphs.md` (the glyph test fails if you forget) |
| draw something new on the camp map (soldiers, walls, hills...) | `CampMap.addLayer(order, "name", m -> ...)`; the standard layers and their order numbers are in `ui/ascii/CampLayers.java` |
| change journal entries | `ui/Thoughts.java` (what people think and notice), `ui/Journal.java` (births, deaths, grief) |

## One day, in order

`Sim.day()`:

1. `Climate.today` : harvest luck (early March), today's temperature; then `Weather.day` : rain, snow, wind, soil water, the river, and any disaster
2. `Food.foldReturn` : yesterday's foraging success into a running average
3. `Trees.tick` : seeding and stumps (32 random tiles); monthly: every stand's wood grows
4. `Soil.day` : 1 January: the year's rain; soil rests, erodes, gets silt; this year's growth per tile
5. `Food.growDay` : wild food grows and rots on every tile
6. `Game.day` : monthly: wild animals breed and wander
7. `Beasts.day` : weekly: raids on the herds, man-eaters (its monthly part runs inside `Game.day`); `Boats.day` : yesterday's wrecks, monthly boat building, the June voyage; then `Farming.day` : 1 January: plan the fields, age the orchards; harvest day (fields, garden, flax, trade plot); orchard day; monthly: the herds
8. `Research.day` : the dead take their know-how with them, incomers bring theirs (`Know.sweep`); people learn from each other and from neighbours (`Teach.day`); someone may find something new (`Invent.day`); `w.known`/`w.fx` updated
9. `Crafting.day` : tools and clothes wear; what to make next
10. `Settlement.day` : monthly: decay, homes, plans, who works where; daily: workplace bonuses
11. `Money.day`, `University.day`, `Market.day` : incomes; college; market day once a week; then `Neighbours.day` : monthly: marriages across band lines, families joining, trade; then `Hardship.day` : weekly loans and riots, yearly debts, service and flight
12. `Arts.day` : evenings by the fire, new works, feasts; `Play.day` : monthly what children learn in play, the July match or league rounds; `Laws.day` : each February's laws, the granary; `Camp.day` : monthly: move camp if a much better site is in reach
13. `Mind.dayStart` : distance maps (steps to food, a tree, water)
14. `Fire.burnToday` : firewood burnt; `w.fireQ` = share of heat needed that was met
15. `Food.openStore` : spoilage; today's ration share `w.foodQ`; fertility from food `w.fertQ`
16. `Water.openStore` : how much the camp's vessels hold
17. `Sim.menOfYesterday` : yesterday's count of fertile men
18. for each living person: `PersonDay.run(p)`

`PersonDay.run(p)`:

1. `age()` : one day older
2. `conditions()` : every illness they have does its work (`Health.afflictions`)
3. `eatAndWarm()` : drink (`Water.drink`), eat (`eat()`), how cold they get (home, clothes, fire)
4. `bloodstream()` : oxygen, infection, temperature, toxins, heart rate, then `systemicStress()`
5. `bodyHeals()` : parts heal, age, wear and take the stress; starvation and cold damage; bones knit
6. `abilities()` : pain, function scores, bed or not, state of mind (`Psych.compute`)
7. `pregnancy()` : carry, give birth, breastfeed, or maybe conceive
8. `Health.rollTrigger` (a new illness?) and `Mind.act` (what they do)
9. `diesToday()` : if so, `World.kill(p)` records it

## Reading the numbers

| You see | It means |
|---|---|
| `HP_MAX` = 10000 | 100.00 %. Most health values are 0..10000 |
| `3700` for a temperature | 37.00 C (hundredths of a degree) |
| `..._P32` | a chance out of 2^32, compared with one `rng.next32()` draw. `4294967296L / 40` = 1 in 40 |
| `65536` in `foodQ`, `fireQ`, `fertQ`, `returnQ` | a share out of 65536 (65536 = all of it) |
| `>>> 16` after multiplying by such a share | "times the share" without a division |
| `char[]` for numbers | an unsigned 16-bit number (0..65535). Never a letter |
| `& 0xFF` after reading a `byte[]` | read it as 0..255 |
| `NOBODY` | no such person (no mother, unknown father), or no building (`w.home[p]`, `w.job[p]`) |
| `w.skill[p * Techs.N + t]` | person p's skill in tech t, 0..100; `KNOW_MIN` or more = can do it (`Know.knows`) |
| `w.known[t]`, `w.holders[t]` | someone alive here can do t / how many can |
| `Research.year(w)`, `Research.calendar(w)` | first-known date of the newest thing the band can do / the world's real date |
| `kitWear`, `WHOLE` = 1,000,000 | an item's wear in millionths |
| `w.livingMother(p)`, `w.isChildOf(i, parent)`, `w.sameMother(i, j)` | family links. Numbers are reused after a death, so don't read `mother[]` / `father[]` alone: these check `serial[]` too |
| `w.day` | days since the start; `w.day % 365` = day of year (0 = 1 January) |

## Short names you will see everywhere

| Name | Meaning |
|---|---|
| `w` | the `World` |
| `p` | a person's number (0 .. `w.popHi`-1). Check `w.alive[p]` |
| `h` | the `Health` object |
| `years` | the person's age in whole years (`Config.years(days)`) |
| `hb` | `p * NPARTS`: where this person's 52 parts start in `w.hp` |
| `bb` | `p * BLOOD_N`: their slots in `w.blood` (`B_VOL`, `B_O2`, `B_PAIN`...) |
| `b2` | `p * BLOOD2_N`: their slots in `w.blood2` (`B2_HB`, `B2_GLU`, `B2_BP`, `B2_META`) |
| `mb` | `p * MIND_N`: their slots in `w.mind` (`M_GOAL`, `M_TIRED`...) |
| `fb` | `p * NFN`: their slots in `w.func` (`FN_MOBILITY`, `FN_WORK`...) |
| `pb` | `p * NPSY`: their slots in `w.psy` (`PSY_MOOD`, `PSY_ENERGY`...) |
| `sb` | `p * NSLOTS`: their condition slots (`w.affId`, `affSev`, `affDays`, `affPart`) |
| `Aff`, `a` | one condition from the catalogue |

Name prefixes: `T_` tile (`T_WATER` = river, `T_FIELD` = field, `T_ORCHARD` = orchard), `S_` material stock, `K_` kit class, `W_` workplace effect, `FX_` tech effect, `b...` building slot arrays (`bType`, `bCond`...), `G_` goal, `M_` mind slot, `B_` / `B2_` blood slot, `FN_` ability, `PSY_` mind dimension, `CH_` risk channel, `E_` world switch, `C_` condition group, `SEX_F` / `SEX_M`.

## Rules that keep a seed giving the same world

1. **One random generator** (`w.rng`) drives everything. Same seed and same order of draws = same world.
2. **Don't reorder steps** in `Sim.day()` or `PersonDay.run()`, and don't add or remove a draw by accident. If you mean to change the rules, that's fine: see below.
3. **The windows never draw from `w.rng`.** `Journal` and `Wildlife` have their own generators. `JournalTest` checks that a run with the browser gives the same world as one without.
4. **`build/` draws nothing day to day.** Only `Research.maybeForget` draws, when a band is tiny. The land (`land/Terrain` when the world is made, the yearly rain in `land/Soil`) draws from its own `w.landRng`. `Game.month` and `Farming` draw nothing; `Game.hunt` and `Neighbours` (once a month) do. Keep new draws deliberate and re-pin the baseline.

## Checking a change

- `./test.sh` (or `test.bat`): about 3 minutes (farming populations grow to 1,000+ in the shortage test). It runs the 300-year fixed-seed run against `test/baseline.txt`, the 6-seed world fingerprint against `test/fingerprints.txt`, then the shortage, coverage, journal and making tests (making = catalogue checks, the doc is current, water before food before shelter).
- `./test.sh --quick`: about 10 seconds. Only the fingerprint, coverage, journal and making tests. Use it after each small step while tidying; run the full one before you commit.
- **Tidying code without changing rules?** The fingerprint must not move. It catches a moved random draw that the one-seed statistics can miss for decades.
- Work that is yearly but hangs on a monthly day: ask `w.day % 365 < 30` inside the monthly branch. `w.day % 365 == 17` inside `w.day % 30 == 17` is true only one year in six (`FaultsTest` checks the ones we have).
- A new goal (`G_*`) needs its words in `World.GOAL_NAME`, `ui/Thoughts.monthSummary` and `ui/MindLog.SHORT`; `FaultsTest` fails if one is missing.
- If you changed a rule on purpose, the regression test fails and shows the lines that moved. If the new numbers look right, accept them with `./test.sh --update` and commit `test/baseline.txt` and `test/fingerprints.txt` with your change.
- `java -jar meatbox.jar --headless` prints the 300-year statistics; `-Devery=1` prints every year.
