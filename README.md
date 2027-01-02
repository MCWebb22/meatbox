# Meatbox (Java)

Started as a straight port of `meatbox.asm` to Java 17+. No libraries: the window is Swing, which ships with every JDK.

v0.2 adds seasons, wild food, a shared food store, firewood heating, and what hunger and cold do to the body. See "Food, seasons and cold" below.

v0.5 adds water, tools, houses, trades and a technology clock that starts in the Stone Age. v0.6 adds neighbouring bands, hunting, fields and herds, and a catalogue of 431 crops. See the last two sections.

## Run it

| What | Command |
|---|---|
| Places and people (text window) | `run.bat` or `java -jar meatbox.jar` |
| Same, printed as text (no window) | `java -jar meatbox.jar --text 30` (30 years, fixed seed) |
| The character map window | `java -jar meatbox.jar --map` |
| The camp map, Dwarf Fortress style (1 m per cell, coloured glyphs, on-screen key) | `run-camp.bat` or `java -jar meatbox.jar --camp` |
| The camp map as a picture, or in a colour terminal | `java -jar meatbox.jar --camp-snapshot 30 camp.png` · `java -jar meatbox.jar --camp-text 30` |
| 300-year statistics | `bench.bat` or `java -jar meatbox.jar --headless` |
| Any number of years | `java -jar meatbox.jar --headless 1000` |
| Rebuild after editing | `build.bat` (needs a JDK: `javac` and `jar` on PATH) |
| Regression, shortage, coverage, journal, making and people tests | `test.bat` (or `./test.sh`) |
| Start in another year, or run history faster | `java -Dmeatbox.start=-5000 -Dmeatbox.invent=200 -jar meatbox.jar --headless` |

**Map window keys:** Space = pause · `+`/`-` = speed (1, 7, 30, 365 days per frame) · N/P, arrows or Tab = next/previous person · Q/Esc = quit.

**Camp map keys:** arrows/WASD = scroll (Shift = faster) · N/P/Tab = next/previous person (the view follows) · click a person to select · T = daytime / evening · M = world view, Enter or click = look at that tile · C = back to the camp · Space, `+`/`-`, Q as above. The key on the right lists everything on screen; the full key is [`docs/glyphs.md`](docs/glyphs.md).

## Where things live

**Start with [`docs/CODE_MAP.md`](docs/CODE_MAP.md)**: the folders, a "where do I go to change X" table, one day in order, and how to read the numbers.

| Folder | What lives there |
|---|---|
| `src/meatbox/Main.java` | how a run starts (window, `--map`, `--camp`, `--text`, `--headless`) |
| `core/` | `Config` (every tuning number), `World` (all state), `Sim` (one day), `PersonDay` (one person's day, 9 steps), `Rng` |
| `land/` | `Terrain` (hills, rivers, lakes), `Soil` (rain, fertility), `Trees` (woods), `Camp` (carrying home, moving camp), `Climate`, `Food`, `Fire`, `Places`, `Game` (wild animals, hunting), `Farming` (fields, herds), `Wildlife` (words for the window) |
| `society/` | `Society` (start here), `Ties`, `Kin`, `Bonds` (couples), `Status` (leaders), `Repute` (good and bad names, gossip, sanctions, gift partners), `Culture` (customs, peoples), `Faith`, `Bands`, `Neighbours`, `Conflict` (feuds, law), `War`, `Polity` (realms), `Report` |
| `household/` | `Hearths` (start here: who eats where, larders, sharing meat and plants, asking for food, feasts, rations), `Estate` (land, herds, yields, inheritance, bride price, wealth thirds, Gini), `Theft` |
| `lang/` | `Speech` (start here: who speaks what, drift), `Talk` (who understands whom and what it changes), `Language` (one made-up language), `Phon` (sounds), `Lexicon` (meanings) |
| `tech/` | the encyclopedia, data only: `Eras`, `Techs`, `Structures` (buildings), `Professions`, `Items`, `Materials`, `Animals`, `TechCatalogue` (writes `docs/tech-catalogue.md`) |
| `education/` | `Money` (incomes, savings, handling money), `University` (who goes to college and who pays) |
| `industry/` | `Industry` (start here), `Plants` (mines, works, power stations), `Goods` (coal to electricity) |
| `build/` | what people make of it: `Water`, `Gathering`, `Crafting`, `Settlement` (houses and workplaces), `Research` (drives `knowledge/`: who knows what) |
| `body/` | `Body` (52 parts), `Bones` (206 bones), `Skeleton`, `Health` (a person's conditions), `BodyChemistry`, `Abilities`, `Genes` |
| `illness/` | `Afflictions` (the condition engine), `Catalogue`, `CatalogueGbd`, `CatalogueDsm` (550 conditions), `Risk` (risk channels), `Coverage` |
| `mind/` | `Mind` (decisions), `Psych` (state of mind), `Needs` (personal needs, the grip), `BaselineBehaviour` (the old v0.2 rules) |
| `people/` | `NameLists`, `Cultures`, `Names` (naming), `Types`, `Personality` (Myers-Briggs types and variants), `PeopleCatalogue` (writes `docs/names-catalogue.md` and `docs/personality-catalogue.md`) |
| `report/` | `Headless`, `HealthReport` (the statistics), `BiologyReport`, `Calibration` (against real data) |
| `ui/` | `Browser` (default window), `HealthText`, `TextMode` (`--text`), `Journal`, `Thoughts`, `MindLog` (the thought log), `Screen` (`--map`); `ui/ascii/`: the camp map (`--camp`): `Glyphs` (the key), `CampMap` and its layers, `CampView` |

To add an illness, add one `add(new Aff(...))` entry in `illness/Catalogue.java`, in the section for its kind. See the section on health below.

The asm port: `World` replaces `.bss`, `new_person`, `kill_person`; `Sim` + `PersonDay` replace sections 7 and up; `Rng` is `rand32` / `rand_below`; `Config` is section 1; `Body` is `part_table`; `Afflictions` + `Catalogue` are `aff_table`; `Screen` is `render` / `poll_input`; `Headless` is `headless_run`.

## Proof that the port is faithful

Both versions use the same seed, the same random generator and the same order of random draws. So the 300-year headless output of Java matches the assembly line for line: same births, same deaths, the same count for every cause. `asm_reference.txt` is the assembly output; compare it with `bench.bat`. The only line that differs is `elapsed ms`.

Once you change any rule, the numbers will stop matching. That is expected: the reference only proves the port. From then on, the Java is the master copy.

## Speed

A 300-year headless run takes ~13 s on one core; `./test.sh` runs its test classes side by side on all cores (~2 minutes on 4). See [docs/performance.md](docs/performance.md) for measurements, what was sped up and why there is no GPU or per-person threading.

## Regression test

`test.bat` (or `./test.sh` on Linux/macOS) runs the 300-year fixed-seed headless simulation and compares it line by line with `test/baseline.txt`, ignoring the timing lines. The whole `test.sh` takes about 3 minutes (the shortage test uses every core; farming villages grow past 1,000 people) and exits with 1 on any difference, printing the lines that moved. GitHub runs it on every push. While tidying, `./test.sh --quick` (about 10 seconds) runs only the fingerprint, coverage, journal, making and people tests.

The first baseline was a copy of `asm_reference.txt`. v0.2 changed the rules, so the baseline now holds the v0.2 output.

`FingerprintTest` then runs 6 seeds for 40 years and hashes everything in the world (every organ, bone, condition and thought of every person) against `test/fingerprints.txt`. It catches a moved random draw much sooner than the one-seed statistics do, so run it whenever you tidy code: it should never change unless you meant to change a rule. `--update` re-pins it together with the baseline.

After that, `CoverageTest` checks that every GBD cause and DSM disorder in `Coverage.java` names real conditions and that every condition belongs to a row. `ShortageTest` runs 10 other seeds for 300 years each (the tribe must never die out, and someone must starve at some point), then takes away all firewood for 5 winters (people must die of hypothermia). `MakingTest` checks the technology catalogue, that `docs/tech-catalogue.md` is up to date, that nobody builds or crafts while the camp has no water or food, and that in an ordinary 20 years people do build and craft and nobody dies of thirst. `FaultsTest` keeps the faults found by stress testing fixed: it opens every window on an ordinary, a full (4,096 people) and an empty world and presses every key, refuses bad command lines, and steps worlds from five ages through the text window while checking that the sums and links hold.

When you change a rule on purpose, the test will fail. Check that the new numbers make sense, then accept them with `test.bat --update` and commit `test/baseline.txt` together with the rule change. `asm_reference.txt` stays as the record of the original port.

## Food, seasons and cold (v0.2)

Every number below lives in `core/Config.java`. `[src]` means it comes from a real-world figure, `[src~]` loosely so, and `[tune]` is a guess chosen to make the world behave plausibly.

**Seasons.** Day 0 is 1 January. The outdoor temperature follows a cosine (mean 8 C, about -5 C in late January and 21 C in late July) plus weather that drifts day to day, so cold snaps last about a week. Each March the year's harvest luck is drawn: 75-125 %, with 1 year in 12 a bad one at 55 %.

**Wild food.** Each tile holds standing food (kcal) that grows with growing degree days (degrees above 5 C), so almost nothing grows in winter. 15 % of a tile's yield is spread evenly across the year to stand in for hunting. Forest edge and young growth are richest, mature forest is poorest. Standing food rots slowly and is capped, so the land can't hoard a surplus. One tile is about 0.25 km2, and the yields are tuned so the map feeds roughly 150-250 people.

**Gathering and the store.** People aged 8 and up with a usable arm forage the 3x3 tiles around them while the shared store holds under 120 days of food. Children, the one-armed and the one-legged bring in half. Foragers step toward the richest neighbouring tile half the time. The store loses 1/800 a day to spoilage.

**Eating.** Everyone eats from the store every day. Need depends on age and sex (roughly FAO/WHO figures), plus pregnancy, breastfeeding and shivering in the cold. Babies under one live on their mother's milk, which dries up when she starves. When the store holds under 30 days, rations shrink to stretch it, and short rations are not shared equally: each person has a random standing, and the low-standing go hungry first. Equal sharing made everyone starve at once and wiped the tribe out. Unequal sharing lets a core survive a famine.

**Energy reserve ("fat", 0-100 %)** is what a person has stored. Eating less than need drains it. An adult's full reserve lasts about 35 days (children less). Eating enough rebuilds it slowly. It feeds the body model like this:
- under 50 %: immune clearing falls (to 40 % at zero), fertility falls (to zero at 20 %), and metabolism slows by up to 20 %
- under 30 %: healing slows (to 25 % at zero), and hunger adds pain
- under 10 %: the body wastes its own organs (heart, torso, gut, liver). If that kills, the cause is "Starvation".
- under 5 %: too weak to get up (bedridden)

Fertility also falls when foraging returns drop (gatherers finding under 90 % of what they look for; 95 % before v0.5, when tools made each trip take more). This is the early warning that the land is overused, and it softens the boom-and-bust.

**Fire and cold.** Home plus clothing add warmth over the outdoor temperature (v0.2 used a flat 8 C; since v0.5 it is the home's warmth times its repair, plus the clothes: a hide tent and hide wraps give about 6.5 C, a passive house far more). Below 12 C inside, the body cools. The tribe's fire burns firewood for cooking all year and for heating in proportion to the cold, and if the stock runs out the fire only covers part of the gap. Core temperature drops 0.25 C per degree of uncovered cold for an adult, 3x for babies, 2x for toddlers, 1.5x for over-70s, and up to 2x more for people with a low reserve. Under 35 C this adds systemic stress to the organs, under 32 C the person is bedridden, and under 30 C the heart is damaged directly. Deaths that are mostly from cold are blamed on "Hypothermia".

**Firewood and forests.** One day of chopping gives 12 loads, and there is a 1 in 12 chance it uses up the tree tile (about 150 loads per tile). People chop while the stock is under 8 loads per person. Forests regrow: 75 % of stumps resprout as saplings (coppicing), open ground gets wind-blown seed about 2.5 % a year, and seed to mature tree takes about 16 years.

**Reading the headless report.** See the comment at the top of `report/Headless.java` for the columns. `-Devery=1` prints every year.

## Health, anatomy and illness (v0.3)

Labels as above, plus `[guess]` for a number with no source behind it. A full list of the guesses and open questions is in `docs/health-model.md`.

**Body.** 52 parts, each 0-100 %: brain, pituitary, spinal cord, nerves, both eyes and ears, mouth, airway, heart, vessels, both lungs, liver, stomach, small and large intestine, pancreas, spleen, both kidneys, bladder, thyroid, adrenals, gonads, uterus or prostate, breasts, skin, marrow, four limb muscles, the core (which includes the diaphragm), 12 limb joints and the spinal joints. A vital part at zero kills; a paired part (lungs, kidneys) kills only when both are gone. Each part has its own healing speed, ageing weight, oxygen need and pain weight.

**Bones.** All 206 bones are named, each with a strength, a healing speed and (for vertebrae) a spinal level. A fall, blow, crush, twist or cut picks a body region and a bone. The force has a long tail, so most falls are harmless. It is compared with strength x bone density squared, and anything above that breaks the bone, with severity by how far above. Thigh and pelvis fractures bleed heavily, rib fractures can collapse a lung, skull fractures injure the brain, and a broken vertebra can injure the spinal cord below that level (paraplegia, or tetraplegia from the neck). There is no bone-setting, so bad fractures can heal crooked and the limb never fully recovers. Bone density peaks around 30, falls slowly with age, faster for women after 50, and faster with bed rest, hunger and some illnesses. Children's bones bend (they break less and heal twice as fast).

**Blood.** Besides the v0.1 values, each person has haemoglobin, blood glucose, blood pressure and metabolic rate. These come from their conditions and body: anaemia cuts oxygen delivery, diabetes raises glucose, high glucose and blood pressure slowly damage vessels, kidneys, eyes and nerves, and the thyroid sets the metabolic rate.

**Functions.** Each day the parts and bones are combined into 9 functions: walking, left hand, right hand, sight, hearing, stamina, thinking, speech and work capacity. The behaviour code reads these (`w.func`). The old capability bits are still set from them, so v0.1 behaviour code works unchanged.

**Illnesses.** Each condition in `illness/Catalogue.java` is one chain: how often it starts (per 100,000 people per year, by age and sex), what raises or lowers the risk (risk channels such as smoking, crowding, dirty water, hunger, cold, immobility, other conditions, genes), what it does to which part, how long it lasts, whether it is chronic, episodic or progressive, whether it spreads, what it leads to, and what it does to the mind and to the functions. Illnesses can be triggered by events instead of time: chopping, walking, giving birth, being born, losing someone, and severe injury. Rolling 270 conditions for every person every day would be slow, so the engine pre-adds the worst-case rates by age band and sex, draws once to see whether anything starts, and only then works out which condition and whether the real risk accepts it. Each person carries up to 20 conditions at once.

**Mind.** 8 dimensions, rebuilt every day: mood, anxiety, energy, clarity, impulsivity, aggression, social drive and psychosis. Each comes from temperament (genes), stress, pain, disability, fever, blood chemistry, hunger, cold and every active condition. These are outputs for the behaviour code; nothing in the health code acts on them except the suicide hazard and stress. When someone dies their parents, children and siblings grieve, which can become prolonged grief or depression; children who lose a parent carry it as an adverse childhood experience.

**Genes.** Ten polygenic risk families (heart, metabolic, cancer, mood, psychosis, anxiety, neurodevelopmental, addiction, autoimmune, dementia): a child gets the parents' average plus fresh noise, so risk runs in families. Eleven single-gene conditions (sickle cell, cystic fibrosis, PKU, haemophilia, Duchenne, Huntington's, achondroplasia, thalassaemia, brittle bone disease, albinism, G6PD deficiency) are inherited properly, including X-linked ones.

**Environment hooks.** `core/Config.java` has switches for things the world does not model yet: alcohol, opiates, tobacco, indoor smoke, salt, obesity, dirty water, mosquitoes, rodents, animals, sunlight, UV and iodine. Set them to try another kind of society; later code can drive them per person.

## How people decide what to do (mind/Mind.java)

Each day every person who can act turns needs into three urges (0..255):

| Urge | Comes from |
|---|---|
| forage | the shared store under `STORE_DAYS`; emptier = stronger, own low reserve sharpens it |
| chop | wood stock under `WOOD_TARGET` per person; being cold sharpens it |
| rest | tiredness: walking, gathering and felling build it, nights and days off clear it |

Exhausted people always rest. Otherwise forage vs. chop is a weighted lottery (chance ~ urge squared), so the work splits across the tribe instead of everyone doing the same job on the same day. A fixed temperament (`M_LEAN`) makes some people prefer felling and others gathering, and the job in hand gets a bonus so people finish a trip. With nothing pressing, people idle near camp.

To get there, once a day two **distance maps** are flood-filled: steps to the nearest spot with a full day's haul within reach, and steps to the nearest mature tree. People walk downhill on them, up to 6 tiles a day; a short walk still leaves time to gather (`Food.forageAct`) or chop.

Everything a person thinks lives in `World.mind` (16 bytes each, slots `M_xxx`; 7..15 are free). Numbers marked `[guess]` in `Config.java` are first-pass tuning.

Compare with the v0.2 behaviour (gather where you stand, step to the richest neighbour) using `java -Dmeatbox.mind=off -jar meatbox.jar --headless`.

## Every disease and mental disorder (v0.4)

What goes in is decided by two published lists, not by taste. The **GBD 2021 cause list** (IHME) has 305 leaf causes of illness, injury and death that together cover every ICD-10 code. The **DSM-5-TR** names every recognised mental disorder. `illness/Coverage.java` maps each entry to the conditions that stand for it, or gives the reason there are none, and `docs/coverage.md` is generated from it. Today 292 of 305 GBD causes and 114 of 119 DSM-5-TR disorders have conditions, 550 in all. The rest are folded into other rows (for example "other leukaemia") or need a system that is not there yet: drug-resistant TB needs TB drugs, transport injuries need transport, executions need a state.

"Every disease known to man" taken literally is the ICD-11 list, about 17,000 codes, most of them sub-types (which bone, which side, which organism strain). The sim models at the level where the body and the mind behave differently, and the GBD list is built at that level.

**Switches for other worlds.** Many causes need a vector, a pathogen, a job or a drug the stock temperate village does not have. `Config.ENV` has 36 of them (Aedes mosquitoes, tsetse flies, freshwater snails, HIV, asbestos, cocaine, road vehicles, firearms, medicine...), all listed with their effect in `docs/coverage.md`. Turn one on and its diseases start appearing.

**Organs.** Each condition names the organ it sits on and the others it damages. Bilateral diseases (COPD, cataract, glaucoma, rheumatoid arthritis, polycystic kidneys and others) hit both sides equally. Four new parts carry diseases that used to sit on a neighbour: oesophagus, gallbladder, lymph nodes and pituitary. The pituitary drives the thyroid and adrenals, so pituitary failure lowers both. The lymph nodes feed immunity.

**Deaths at onset.** A heart attack, pulmonary embolism, stroke bleed, drowning or anaphylaxis can kill at onset with a published case fatality, instead of only through organ damage.

**Male fertility.** Conception now uses the average fertility of the men as well, so male infertility, mumps orchitis and the like lower the birth rate.

**Speed.** 550 conditions run at about 600 ns per person-day, about the same as v0.3's 270 (580 ns). Healing now visits only damaged parts, the condition loop stops after the last condition a person has, and the rare daily chances of each condition share one random draw.

**Speed, later.** With only 100-250 people alive, the map work each morning cost more than the people did: two breadth-first searches over all 1536 tiles to build the distance maps took about 60 % of run time. They are now two straight sweeps over the map (the same numbers), and the tree map is only rebuilt after a tree grows or is felled. A 300-year run takes about half as long as before.

**Calibration against real people.** `./calibrate.sh` compares life expectancy, births per woman, infant deaths, violent deaths and growth with published forager and early-farmer figures and writes `docs/calibration-results.md`; sources and what is off are in `docs/calibration.md`.

**Calibration.** Over 12 seeds x 300 years the suicide rate sits around 7-13 per 100,000 (WHO: about 9). Single runs swing a lot because suicides are rare in a village of 150. Prevalences were checked against published figures; the largest corrections were specific phobia (now about 5 %), agoraphobia, ARFID, Raynaud's and the worms.

## Places, people and journals (the text window)

`java -jar meatbox.jar` opens a window with no map and no pictures, only lists and text:

1. **Places** (left). The map is cut into 24 places of 8x8 tiles, each with a name made when the world starts (`Hazel Wood`, `Fox Meadow`... and `the Camp` in the middle). Each row shows how many people, mature trees and animals are there now. The last row, **Recently died**, keeps the last 150 people to die with their journals.
2. **The place** (middle). Its land (mature and young trees, saplings, seedlings, grass, stumps), its resources (standing wild food, timber; the Camp also shows the shared store and the woodpile), the animals around it, and the list of people there right now with their age, what they are doing, how many conditions they have and flags such as hungry or pregnant.
3. **The person** (right). **Health**: family, what they are doing and why (urges), vital signs, what the body can do, the 8 dimensions of mind, all 52 organs, muscles and joints, bones, and every condition with its site, severity and source. **Journal**: their life in date order, mixing what they did, what they thought (in quotes) and what happened to them (marked `*`). **Mind**: the thought log (see below).

The sim keeps running while you browse; use Pause, `+1 day`, `+1 year` and the speed box. A selected person stays selected when they walk to another place.

**Where thoughts come from.** `ui/Journal.java` compares everyone with yesterday after each day; `ui/Thoughts.java` writes the lines. A new goal becomes a line ("Went to fell trees in Hazel Wood"); the reason comes from the real urges and stocks ("The woodpile is nearly gone"). Hunger, cold, tiredness, mood, anxiety, pain and psychosis crossing a threshold become thoughts; so do new illnesses, recoveries, pregnancies, births and deaths in the family, the seasons, rationing, a failing fire, and animals seen nearby. Routine (the same job in the same place within a month) is summed up once a month instead of every day. Thoughts are a window on the state; they do not change what people do (`Mind.java` decides that).

**It changes nothing.** The browser only reads the world and uses its own random numbers, so a seed plays out exactly the same with or without it. `JournalTest` checks this, and that every death lands in "Recently died" with its cause.

## Names, personalities, needs and the thought log

**Names.** Every person gets a real name from a real tradition, in the tradition's own era. The lists come from studying all 296 cultural "usages" on Behind the Name (up to 20 masculine, 20 feminine and 6 unisex names each), plus hand-added ancient lists (Sumerian, Akkadian, Egyptian, Hittite, Mycenaean, Etruscan, Gaulish...): 301 traditions and 7,220 names in [`docs/names-catalogue.md`](docs/names-catalogue.md). Traditions are grouped into 46 families with dates (the Norse go Germanic, Old Norse, medieval Scandinavian, then Danish, Swedish...). The tribe draws one European or Near Eastern family by seed (`-Dmeatbox.culture=Norse`, or `any` for the whole world); neighbouring bands have related families, so incomers bring their own names. Before a family's oldest record its oldest attested names stand in. Children are sometimes named after a grandparent, never share a name with a living brother or sister, and get a second name in their family's style once the era used one (`Helgi Ketilsson`, `Ali ibn Musa`, `Aled ap Rhys`).

**Personalities** follow 16Personalities' version of Myers-Briggs, studied in full: the 16 type profiles and all 16 "Assertive vs Turbulent" articles, so 32 variants ([`docs/personality-catalogue.md`](docs/personality-catalogue.md)). Each person has five scales (Introverted/Extraverted, Observant/Intuitive, Feeling/Thinking, Prospecting/Judging, Turbulent/Assertive), drawn to give the MBTI Manual's US frequencies, about 45 % inherited, pulled toward Turbulent by anxiety and mood genes and by childhood bereavement, and growing more Assertive and Judging with age. The type sets how much they lean to each job, how long they push on before resting, how firmly they stick to a job, how much they work for the store rather than themselves, how hard grief hits and how quick their temper is; the variant adds its own leans (a Turbulent Executive angers faster, an Assertive Adventurer explores more). Under heavy stress a person can fall "in the grip" of their inferior function and act out of character (Quenk).

**Needs-driven behaviour.** Above water, food and warmth each person carries four needs: company, time alone, something new, and to get something done. Extraverts need company faster; introverts need quiet after days at the busy camp; Intuitive and Prospecting types get bored; Judging and Turbulent types need to achieve. Unmet needs lower mood and pull choices: a free day goes to socialising or exploring, the need for quiet favours jobs away from camp, the need to achieve favours work over idling. Pastimes only ever fill free days, so the tribe's survival comes first.

**The thought log** (the Mind tab): who they are (type, variant, scales, functions, strengths and weaknesses), their needs now, their mood month by month over their whole life (with the months they spent in the grip marked), and the last 120 days line by line: what they did, why (water needed, lonely, kept at it, likes it, in the grip...), mood, stress and their most pressing need. The journal gains thoughts in their own voice: why they chose a job, a need coming to a head, falling into and out of the grip, Turbulent rumination or Assertive calm, and musings in the voice of their dominant function.

`-Dmeatbox.personality=off` makes everyone a neutral type, for comparison runs. `PeopleTest` checks the tables, the docs, the type frequencies, heritability, names, that Extraverts socialise more and Intuitive Prospectors explore more, and the thought log.

**Animals** come from the 113-species catalogue in `tech/Animals.java` (`land/Game.java` keeps their numbers, see v0.6): each place carries what its trees, grass and wild food can feed, shy species avoid busy places, and animals wander between places. Since v0.6 they are hunted (rabies bites still come from `Config.ANIMALS`).

## Water, tools, houses and history (v0.5)

taiga's order of needs: **water first, food second, shelter third.** Once a camp has water and food, people build houses, and the houses get better over thousands of years of technology, starting in the Stone Age. Everything here is text: a house is described like `Hide tent, 5 x 5 x 3 m (16 x 16 x 10 ft)`.

**The catalogue** (`src/meatbox/tech/`, written out as [`docs/tech-catalogue.md`](docs/tech-catalogue.md) in the same style as `coverage.md`): 18 eras, 197 technologies with first known dates, 121 buildings (dwellings, and workplaces from the flint knapper's floor and the blacksmith's forge to the apothecary, the drugstore and the supermarket), 138 historical professions, 248 items (tools, weapons, armour, clothing, containers, devices, medical, transport), 156 materials (stone, wood, fibre, animal, mineral, metal, reagents, medicines...) and 113 animal species. Dates are recalled from the archaeology and history literature (`[src~]`), not checked paper by paper; the notes say where they are debated.

**Water.** Rivers and lakes (`~` on the map) come from the land's shape (v0.7); the camp is always beside one. Everyone drinks every day by age, sex, pregnancy and breastfeeding (IOM figures). People within a tile of the river drink there; everyone else drinks from the camp's store, which holds what the tribe's vessels can carry (skins and gourds at first, jars, buckets and cisterns later). Fetching water is a job like foraging. Too little water makes people thirsty, then bedridden, then damages kidneys, brain and heart; deaths are blamed on "Dehydration". Wells and piped water come with technology.

**Needs in order.** Every job is offered in a weighted lottery (`Mind.choose`). Water weighs 4x, food 2x. House building, crafting, gathering materials and working a trade only open once the camp has a day of water and a month of food. Chopping opens early when the fire is short.

**Tools and clothes ("kit").** Five kinds: axes, water vessels, digging sticks, hunting gear, clothes. Each wears out, and people make the best one the tribe knows from its materials (wood, stone, fibre, hide, bone, clay, ore). Better axes chop more, better diggers and hunting gear bring in more food, better vessels carry more water, better clothes keep people warmer.

**Houses and workplaces.** The tribe starts with enough of the best dwelling it knows. Homes decay and need rebuilding; when a warmer kind of home is known, a household moves up and the old one is taken down. Crowded homes split. Workplaces (a knapper's floor, a tannery, a granary, later a forge...) are built when the tribe is big enough, and one person works each; they add to chopping, foraging, building, crafting, keeping food, warmth or learning.

**Know-how lives in people** (`knowledge/`). There is no tech clock and no timeline. Every person has a skill (0-100) in every technology; the band can do a thing while at least one living person here can.
- *Found*: an adult who can already do everything a tech builds on may hit on it. It is likelier for curious and clear-headed people, for someone at work on that problem (a forager finds the sickle, a water carrier the pot), under pressure (hunger, thirst, cold or homelessness up to 4x), with more people, and with writing, schools and scholars. How hard each step is, next to others of its age, comes from history: the square root of the person-years humanity spent before anyone found it. Each age then goes faster than the last (*Ages, scientists and industry*). A tech also needs breadth: a band that knows little of what came before it rarely finds it.
- *Taught*: children copy parents and the most skilled people they watch, imperfectly, and practice sharpens them.
- *Shared*: spouses and families who come from other bands bring that band's know-how; trading visits pass things both ways; the neighbouring bands invent and share among themselves.
- *Lost*: when the last person who could do something dies or moves away, the band can no longer do it, until someone finds it again or learns it from outside (the "Tasmanian effect").

So pottery may come in year 3 or never. From 20,000 BCE, 12 seeds run 300 years found 0-7 things each (see the PR for the table). `-Dmeatbox.invent=` (percent) makes everyone more or less inventive; `-Dmeatbox.start=` picks another start year. The window shows the date and the "lives like" year (the date of the newest thing the band can do), and what nobody here can do yet.

## Neighbours, hunting, fields and herds (v0.6)

**Neighbouring bands** (`society/Neighbours.java`). Three other bands live within a few days' walk. They are head counts, not simulated bodies. Once a month:
- About 1 in 100 of our people a year marries across band lines, one out and one in, so the head count holds. If we are short of young women, a man marries out and a woman marries in (and the other way round). Before this, a band of 40 died out the first time it ran short of young women.
- A band under 30 people may be joined by a family from the biggest neighbour.
- A trading party brings the stone, fibre, clay or ore our projects are short of, paid in hides, bone or spare food.
- Spouses and families who come in bring their band's know-how, and trading visits pass skills both ways. A small band loses skills when the few who had them die.

People who marry out are listed under "Moved away" in the window, with their journals; incomers' journals say where they came from.

**Hunting** (`land/Game.java`). The wild animals now live in the sim: head counts per place that breed toward what the land can carry, wander, and get hunted. A hunter's day (goal "hunt") succeeds more with better hunting gear and thicker game. Big game is worth the walk. The meat goes into the store, the hide and bone into the stocks, and boar, aurochs, bison, bears and the like can hurt the hunter. Men hunt more than women, but women hunt too. Game thins out near a growing camp.

**Fields and herds** (`land/Farming.java`, goal "farm"). From the "farming" tech the tribe clears grain fields (`#` on the map) within 3 km of the camp, about half a hectare per person. The work (40 person-days a hectare) is done between mid-March and the harvest in early August, and each worked hectare gives the year's rotation (below), more with ploughs, rotation and later techs, times the year's luck. Straw and dung add to the fire. Each animal is kept from its domestication date: herds grow toward the catalogue's head per person when tended (one herder per ~100 sheep-sized animals), the surplus is slaughtered, and after "dairy" goats, sheep and cattle give milk. Wild land no longer improves with farming techs; the fields do.

**Crops** (`tech/Crops.java`, in the catalogue doc under *Crops*, *Crops by period* and *What the fields grow*): 431 domesticated plants from every centre of domestication: cereals, pseudocereals, pulses, roots and tubers, vegetables, fruit, nuts, oil, sugar, herbs and spices, stimulants and medicines, fibres, dyes and fodder. Each has its first date, where it came from, when it first grew in a land like this one (or never, if it will not ripen here), a traditional yield and its kcal. The fields grow the three best staples within reach plus the best pulse: barley, emmer and einkorn first, then peas and faba beans, bread wheat, rye, oats and millets, and potatoes and maize from 1600 CE. Beside the fields each household keeps a **kitchen garden** (about 200 m2 a person of the six best vegetables and roots, with herbs, worked first at three times a field's labour). People plant **orchards** in winter (`Y` on the map), which bear after five years: grapes, then quince, apples, pears, walnuts, chestnuts and hazels. A **flax plot** (hemp from 500 BCE) fills the fibre stock. A **trade plot** grows a cloth dye, an oil seed and a drug or brewing herb (madder, gold-of-pleasure or rapeseed, opium poppy, cannabis or hops), and the neighbours take those loads in trade before hides, bone or food. Crops that will not ripen here, such as rice, cotton, coffee and citrus, stay in the catalogue.

**What farming does.** Farming populations grow far past forager numbers, but a band now has to find farming itself first (know-how lives in people, see below). Up to v0.6 the tribe reached 800-1,300 people by year 300 and then cut the whole map bare for firewood; since v0.7 the woods regrow and are cut nearest first, and since villages split at 150-300 people (more under chiefs) the home village stays the size of a real farming village.

**Growing towns.** Each kind of workplace is built once when its tech and population come. After that, the newest workshop for each kind of work (the blacksmith's forge, not the knapping floor it replaced) is built again for every 200 people (`WORKPLACE_SERVES`). Its full bonus needs all of those shops staffed; with fewer, the town gets a share. Wells, granaries, temples and markets stay one of each.

**What is not in yet.** More than one worker inside a shop.

## Couples, peoples, faiths and war (society/)

Nothing here is scripted: every marriage, feud, faith, people, war and realm comes from the state of the world. See [`docs/society.md`](docs/society.md).

- **Couples and kin**: women choose among men by liking, age, standing, kinship (never close kin; cousins only where custom allows) and how foreign they seem; several wives where custom and standing allow; divorce; widowhood. A child's father is usually the husband. Kinship is computed from parents and grandparents.
- **Ties and leaders**: friendships and hatreds grow from time together and from events; standing comes from age, hunting, children, friends, killing (honour or shame by custom), faith. The leader is the one with most standing and goodwill; where custom defers to rank, rule is inherited.
- **Customs and peoples**: 9 values (sharing, rank, revenge, mercy, suspicion of strangers, polygyny, cousin marriage, residence, ritual) and 3 markers (dress, speech, art) pass from parents, friends and leaders; ways of life push them (farming and storage bring rank and polygyny; war hardens). Groups that drift apart become separate peoples.
- **Faith**: folk religions at the start; prophets in hard times (more often among those who hear voices); conversion along friendships; bands adopt faiths from neighbours or overlords; sacrifice where a faith demands blood.
- **Bands**: neighbouring bands grow, starve, catch epidemics, move, split and die out; our band splits along its quarrels when it grows past what its customs hold together.
- **Violence**: hatred plus temper (aggression, impulsiveness from the psychiatric model) and custom lead to beatings and stabbings through the body model; killings start feuds; the band pays a blood price, leaves it to the family, drives the killer out, or puts them to death.
- **War**: groups' feelings drift with kinship, foreignness, faith, crowding and remembered wrongs; raids, war, open battle, captives, massacres, tribute, rebellion, and the destruction of whole peoples, all written into the history as plain fact.

`-Dmeatbox.society=off` turns it all off and reproduces the previous world exactly. In the window, the **Peoples, speech** row shows it all.

## Households, property and good names (household/, society/Repute)

The single camp store is gone: each household keeps its own larder, and what is shared follows real rules. See the class comments in [`household/Hearths.java`](src/meatbox/household/Hearths.java), [`Estate.java`](src/meatbox/household/Estate.java) and [`society/Repute.java`](src/meatbox/society/Repute.java).

- **Hearths**: every married woman keeps a hearth (co-wives each their own); husbands, children and the unmarried eat at theirs; orphans with their closest kin; captives at the chief's. `w.food` stays the band's total, so trade, plunder and tribute still work: they land in or come out of a common pot that is shared out each morning by household size (the chief's hearth takes more where rank is custom).
- **Foragers share by kind** [Gurven 2004]: a hunter's hearth keeps 10-60 % of the meat (less where sharing is custom), the rest goes to every hearth, weighted to his kin, in-laws, friends and gift partner and away from people with a bad name. Plant food mostly stays in the gatherer's family.
- **Asking** [Peterson 1993; Wiessner 2002]: a hearth under 10 days of food asks kin, friends, its gift partner, then the best-stocked others; givers hand over spare food as freely as closeness, custom, temperament and the asker's name allow. Refusing with plenty is talked about. In a band-wide famine, a gift partner in another band can be visited for food. A household with over a year's food gives a feast once a year (standing and a good name); beyond two years' food it rots.
- **Farmers own things** [Borgerhoff Mulder 2009; Kohler 2017]: each year household heads claim field until none is free (the neediest first where everyone is equal, the high-standing first and the chief extra where rank is custom), so later households can be landless. Grain goes to landowners, with 40 % to whoever worked the fields; herd meat and milk to herd owners, whose herds each have their own luck. Inheritance follows custom: sons (or all children), the eldest son taking the land where rank is custom; otherwise spouse, then siblings. Where wives join husbands, the groom's family pays a bride price in stock or grain, more for a young bride; a son marrying gets a share of his father's land.
- **Rations by household**: each household eats by its own stock and conceives by its own food security, so famines hit the poor first. The report gives death rates and hunger deaths by wealth third, and the wealth Gini (forager runs come out ~0.25-0.35, matching Mulder's 0.25; calibrate.sh now checks it).
- **Theft**: hungry, impulsive people (and anyone with kleptomania) steal from the fullest larder they can reach; caught thieves give it back, lose their name, and where a chief rules are fined or, for repeat thieves, driven out.
- **Good names and sanctions** [Boehm 1999; Wiessner 2005]: sharing raises a person's name, stinginess, theft, shirking (fit adults who worked under 6 days in a month while food is not plentiful) and bossing others (where everyone is equal) lower it. Private deeds spread by gossip, fast in a small band. Sanctions escalate: criticism and mockery (they then work harder), shunning (little meat or help reaches them), and driving out; a would-be tyrant who has killed is put to death by common consent, and a bossy leader loses the band. Every adult keeps a gift partner in the band and one in a neighbouring band [hxaro].

`-Dmeatbox.households=off` restores the single store and reproduces the previous world exactly. A person's page in the window shows their household, larder, land, stock, wealth third, name and gift partners.

## Births, child deaths and hungry times

Births come about 3 years apart among foragers (real 34-48 months) and a little closer among farmers. Hunger no longer stops women conceiving unless the store itself runs low or she is thin; instead, when foraging stops paying (the land near camp is stripped), children under 10 fight off infections less well and more of them die, as malnourished children do [Pelletier 1995]. If it gets worse, families leave one by one to live with friendly bands. Fertility falls with age and women become sterile at ages drawn from natural-fertility data. Details and the calibration numbers are in [docs/diet.md](docs/diet.md).

## Languages (lang/)

Every band speaks a made-up language: not meaningful, but built from randomly drawn conventions (sounds picked by world frequency, syllable rules, word order and the orders that go with it, affixes, spelling, naming customs), so words and names in one language sound like each other. A band that splits off keeps its mother's speech, then drifts: about once in 60 years a regular sound law (k before i becomes ch, final vowels drop...), a few new words or a grammar shift, which nearby groups on the same speech usually pick up too. So daughter villages speak dialects of ours, and far-off ones drift into languages of their own. People, bands, peoples, prophets and realms are named in their own language; `-Dmeatbox.names=real` brings back the real-world names. The world runs identically either way. Villages now split at ~150-300 people (more under chiefs) before any of this.

Language matters (`lang/Talk`): how well two groups understand each other follows how many basic words they still share. Everyone has a mother tongue, incomers learn ours (children fully, adults never quite), children of incomer mothers grow up bilingual, and our bilinguals act as go-betweens. Bands we cannot talk to are picked less for marriage and trade, trade by signs brings home less, a foreign tongue makes a group seem more foreign (feeding raids and wars), people who share no tongue rarely become friends or spouses, and faith spreads less across a language line. Contact brings loanwords both ways, and small tributary bands give up their tongue for their overlord's. `-Dmeatbox.lang=off` turns these effects off. See [docs/language.md](docs/language.md); the headless report ends with a LANGUAGES block and the window's **Peoples, speech** row shows it.

## Hills, rivers, soil and woods (v0.7)

The land is no longer one flat forest with a river drawn past the camp. Full detail, and the read-only calls a camp map can use to draw it at any scale, are in [docs/land.md](docs/land.md).

**Terrain** (`land/Terrain.java`, own random numbers). Each world has hills and valleys 60 to 320 m high. Rain runs downhill: the tiles most land drains through are rivers, the deepest hollows hold lakes, and every tile is floodplain, marsh, lowland, hillside, upland or crag. Each has its own soil and its own share of forest, and it is 0.65 C colder per 100 m up. The band first camps at the best site beside water.

**Rain and soil** (`land/Soil.java`). Each year's rain wobbles around normal, with dry and wet runs; dry hilltops suffer in a drought, and a wet year floods the floodplain and leaves silt. Each harvest wears the fields: an unmanured field's yield halves in about six years. Dung from the herds, three-field rotation and fertiliser slow that. Farmers open the best ground within 3 km, slashing and burning woodland when they must, and leave worn fields to fallow, so the fields move around the village. Fallow and forest bring the soil back over 15-20 years. Fields on slopes erode for good.

**Woods** (`land/Trees.java`). Every tile has standing wood (old forest ~3,000 t a tile) that grows every month, and people cut the nearest stands, so the woods near camp thin and regrow. Cut stumps mostly resprout as coppice. Once there are polished stone axes and the near woods run thin, the tribe coppices on rotation and keeps every stool. Before v0.7 a tile of forest gave ~150 loads and the map was clear-cut by year 300; now firewood runs short near a big camp before it runs out on the map.

**Carrying and moving camp** (`land/Camp.java`). Food and wood found far from camp lose part of the day to the walk home (food beyond 2 km, wood beyond 1 km). Each month the band compares its site with every other site beside water and moves when another is clearly better: 35 % for a band in tents, more for heavy huts, 150 % for a village with fields. Tents go with it, other buildings are left, orchards go wild.

Columns added to the headless table: `wood%` (standing wood vs old forest everywhere), `soil%` (the fields' soil vs good lowland), `rain%` and `moves`; a `land:` block at the end gives the ground, the camp, its moves, the woods and the fields.

## Ice Age, accidents, dirt and overhunting (v0.8)

**Climate over millennia** (`land/Climate.java`). The world starts in 20,000 BCE, at the Last Glacial Maximum, and the climate now follows the calendar: the region's mean temperature against today (shape from the deglacial stack of Shakun et al. 2012, about twice the global swing for mid-latitude Europe), with Heinrich Stadial 1, the Bolling warming (~12,700 BCE), the Younger Dryas (10,950-9,750 BCE), the 8.2 ka event, the Holocene warm spell, the Little Ice Age and modern warming. Glacial cold is mostly winter cold (winters take 1.5x, summers 0.5x). Glacial years are drier (about -3.5 % rain per degree) and CO2 is low (190 ppm at the LGM, EPICA), which slows plant growth by about a fifth. Sea level follows Lambeck et al. 2014 (-134 m at the LGM); the map has no coast, so it is reported and kept in `w.seaLevelM` for the regional map. Volcanoes: the dated big eruptions (Laacher See, Okmok, 536, Samalas, Tambora...) and, before 500 BCE, random ones, dim the next summers by up to 2 C and cut crops (Sigl et al. 2015). The woodpile target grows with the winters (`Climate.woodTarget`), people lay in wood harder from mid-July to November, and a camp whose pile runs out burns brush, bone and dung at hand (`Fire.SCRAP_FUEL`) instead of all freezing in one night, which wiped out some glacial runs.

Central Europe's full glacial cold (-8 C) is more than the band's kit survives (it was nearly empty of people then), so the map is taken to be a southern refuge with 65 % of it (about -5 C at the LGM): `-Dmeatbox.icePct=100` for the full cold, `-Dmeatbox.iceage=off` for today's climate in every year.

**Accidents where the work is** (`land/Hazards.java`, read by `illness/Risk`). Drowning happens at rivers and lakes (most when fetching water, more on winter ice), snakebite in warm weather out in the grass, burns by the hearth (more in the cold), kicks and gorings from herd animals per person, worse falls on slopes. New: "Gored while hunting" (when the quarry fights back), "Fall while hunting" and "Hunting accident" (per hunting day), "Fall from a tree" (per foraging day: honey and fruit), "Mauled by a predator" (wolves, bears, cave lions where they live). After Gurven & Kaplan 2007 and Hill & Hurtado 1996; rates are guesses. The calibration report counts all of them as accidents.

**Dirt** (`land/Dirt.java`). How fouled the camp's water is now rises with the camp's size, the years it has stood in one place, herd animals and rodents, and falls with a standing well, drains (sewers) and piped water. It drives the water-borne conditions and the faecal route of contagion (Bocquet-Appel 2011). House mice come with stored grain, black rats (plague fleas) from Roman times, both only in a camp that stays put.

**Overhunting** (`land/Game.java`, `region`). Each big species also has a regional stock. The neighbours are taken to hunt as hard as this band, so the region loses each month the share of its herds that this map's hunters took, and regrows at the species' r. Slow breeders (mammoth, woolly rhino) can be hunted out: below 3 % they shrink (Allee effect), below 0.5 % they are gone for good (Sandom et al. 2014). The headless report lists what is left.

## Weather, art and law

Full detail in [docs/weather-arts-law.md](docs/weather-arts-law.md).

- **Weather** (`weather/`): every day has its own rain, snow, wind or storm. It slows outdoor work, chills people who are out in it, wets or dries the soil and fills the river. Floods, gales, hail, drought, wildfire, house fires and earthquakes follow from that weather, the land and what people have built.
- **Art** (`arts/`): people make songs, tales, dances, carvings and more about their own lives. A piece lives only in those who know it, spreads at the evening fire, and is lost with its last singer unless someone writes it down. A tale of an old flood or fire helps those who know it get out in time.
- **Law** (`law/`): a band makes a law only when something has gone wrong often enough, by talk, council, ruler or vote. How well it is kept depends on size, leaders, writing and constables. Thieves are tried, sometimes wrongly.

`-Dmeatbox.weather=off`, `-Dmeatbox.arts=off` and `-Dmeatbox.law=off` turn each off; with all three off the previous world comes back exactly.

## Markets and things

Once a band has coin, every seventh day is market day (`market/`, [docs/market.md](docs/market.md)). The price of food follows how short the stores are, by the table Davenant printed in 1699. Households with plenty sell, hungry ones buy if they can pay, and merchants carry food in when it is dear and out when it is cheap. Families buy 20 kinds of things, from salt and pots to cars, made by the town's own workshops or brought from outside. Before coin, obsidian, shells and amber travel from band to band. `-Dmeatbox.market=off` turns it off and brings the previous world back exactly.

## Wild animals

Animals learn from being hunted, move with the seasons and live off each other (`wild/`, [docs/animals.md](docs/animals.md)). Game grows wary where it is hunted. Reindeer leave for the summer and storks for the winter. Wolves need deer, and take sheep and calves at night unless dogs keep them off. Deer and boar eat part of the standing grain, hard winters starve the herds, and once in a lifetime a wolf or a bear begins to hunt people until someone kills it. `-Dmeatbox.wild=off` turns it off and brings the previous world back exactly.

## Boats and fishing

People build dugouts for lakes and rivers and, where the sea is within reach, skin boats, sailing boats and later ships (`boats/`, [docs/boats.md](docs/boats.md)). They go fishing when the land gives less, so fish matter most in winter and bad years. Fish stocks fall when they are overfished and grow back. Boats rot, and some are lost with their crews. Each June a sailing crew may visit a friendly people far along the coast. `-Dmeatbox.boats=off` turns it off and brings the previous world back exactly.

## Play and sport

Children play when they are not needed for work, and learn from it (`play/`, [docs/play.md](docs/play.md)). Chases, target games and playing house make better runners, hunters and gatherers, and playmates stay friends. Each summer the band plays a neighbour at wrestling, stickball or whatever games the age knows, for a stake of hides. A match can ease a quarrel or end in a brawl. Football leagues come with the telegraph. `-Dmeatbox.play=off` turns it off and brings the previous world back exactly.

## Hard times

Farmers keep a small reserve, not years of grain, so a bad harvest is felt (`hardship/`, [docs/hardship.md](docs/hardship.md)). Food gets dear, families borrow grain at a third more, and after two bad years lose land to the lender and work the debt off in the lender's fields. Weddings are put off, poor children go into service, and hungry crowds may break open a barn. The band can wipe out debts or cap the price of food by law. `-Dmeatbox.hardship=off` turns it off and brings the previous world back exactly.

## Ages, scientists and industry (v0.9)

**Essential technologies.** Each age has an array of technologies (`Eras.ESSENTIAL`) that must all be known before anything of the next age can be found, by us or by a neighbouring band. The Industrial Revolution needs the Watt engine, puddled iron, vaccination, the railway, the telegraph, Bessemer steel and germ theory. The gate only says what must be known. When it is found is still chance, so an age can last a year or a thousand.

**Scientists** (`knowledge/Scholars.java`). Each essential tech still to be found gets people working on it. Their number is the real share of scientists in a population: 40 per million in the Industrial Revolution, 980 around 1950, 2,640 in 1970, 4,937 today (sources in the file; before 1870 the figures are guesses, and there are none before writing). A village of 300 has only a sliver of one scientist, so its discoveries still come mostly from ordinary people. **Research speeds up** by the same factor every age (`Scholars.GROWTH`, 1.4): slowest in the Stone Age, about 15 times as fast by the High Middle Ages and 156 times as fast today. A village of 50 waits some 1,800 years for an Upper Palaeolithic find and a few years for a modern one.

Graduates are preferred for this work, more so in later ages, and from 1870 on study without a degree counts half (see the next section).

**Industry** (`industry/`). Mines, works, refineries and power stations make coal, iron, steel, cement, oil fuel, chemicals, chips and electricity, and burn each other's goods. A tractor without fuel, or a refrigerator without power, does nothing. Towns buy what they lack from neighbours.

**What the later technologies do.** Every technology from 5000 BCE on now has an effect: on farming, building, travel, trade, arms, learning, or health. `medicine/Treatments.java` lists which diseases each drug, vaccine or operation prevents or treats, and how many people doctors reach.

`IndustryTest` checks all of this.

## Family money and college (v1.0)

**Money** (`education/Money.java`) starts with coinage and is counted in days of a labourer's pay. People earn by the days they work and what the work pays (a trade 1.5 times labour, a degree 1.65 times more), and owners of land and herds share a third of all income. Living costs come off first. How much of the rest a family saves, and whether savings grow or melt, depends on how well it **handles money** (0 to 100): a planner's nature, a clear head, what the parents showed, practice and schooling. The formula is tuned so that about as many adults handle money well as answer three basic money questions right in the USA (29 %). Savings are inherited. Food still moves through the larders; money buys schooling only.

**College** (`education/University.java`) opens with the university. Each 1 September new places open, as many as real enrolment gives for the age: about 5 in 1,000 young people in the Middle Ages, 24 around 1900, 223 around 1960, 400 today. The ablest applicants whose families can pay get them. A year costs 60 % of a middling family's income in the Middle Ages and 20 to 31 % in modern times, more if the town has no college of its own. It is paid from income and savings, less grants for the poor, plus loans from 1945 on. Families that are good with money find more of the grants and loans. Every year some students fail and some run out of money. Graduates earn more, repay their loans, and come first for learned trades and for science. Women are kept out until the 19th century, as they were. From 1870 on all children go to school and learn to read.

In towns started in 1960 and 1980, over nine runs, about 4 in 10 young people from the poorest third of families went to college and 8 in 10 from the richest; the real American gap is about as wide (Chetty et al. 2014). Sources and guesses are marked in the files. Simplifications: a student at a far-off college stays on the map at home, and neighbouring bands have no students. The headless report has a money and a college line, a person's page shows their family's money and schooling, and `EducationTest` checks it.

## Genes, germs and medicine (v0.7)

Full design and sources: [docs/biology.md](docs/biology.md).

- **Genes** (`body/Genome.java`). Each person carries 128 two-allele loci from both parents: skin, eyes, hair, height, milk digestion, CCR5 and FUT2 resistance, face shape, 64 neutral markers, two HLA types and mitochondrial and Y lineages. Starting frequencies follow ancient DNA for about 20,000 BCE by region. Each neighbouring band has its own drifting gene pool, so looks and ancestry diverge between peoples and mix again through marriage. Sunlight, rickets, skin cancer and milk make natural selection happen on its own.
- **Germs** (`pathogen/`). Each case meets its household, its carer and a few people at the same place every day. Every catching disease has strains that mutate on passing, escape immunity and change their virulence. People remember up to 8 strains. Crowd diseases only arrive once they exist in the wider world (measles about 600 BCE). New diseases can jump from herds and kills.
- **Medicine** (`medicine/`). 32 real remedies with true effects (willow bark, foxglove, honey, ergot, rosehips, salted gruel, and poisons too). Nobody knows the truth: beliefs are learned by trying, taught imperfectly and lost when people die. The most knowledgeable adult becomes the band's healer and trains an apprentice. Family members nurse the sick and catch what they have.
- Switches: `-Dmeatbox.care=off`, `-Dmeatbox.hla=off`. Test: `test/meatbox/BiologyTest`.
