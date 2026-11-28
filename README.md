# Meatbox (Java)

Started as a straight port of `meatbox.asm` to Java 17+. No libraries: the window is Swing, which ships with every JDK.

v0.2 adds seasons, wild food, a shared food store, firewood heating, and what hunger and cold do to the body. See "Food, seasons and cold" below.

## Run it

| What | Command |
|---|---|
| Places and people (text window) | `run.bat` or `java -jar meatbox.jar` |
| Same, printed as text (no window) | `java -jar meatbox.jar --text 30` (30 years, fixed seed) |
| The character map window | `java -jar meatbox.jar --map` |
| 300-year statistics | `bench.bat` or `java -jar meatbox.jar --headless` |
| Any number of years | `java -jar meatbox.jar --headless 1000` |
| Rebuild after editing | `build.bat` (needs a JDK: `javac` and `jar` on PATH) |
| Regression, shortage, coverage and journal tests | `test.bat` (or `./test.sh`) |

**Map window keys:** Space = pause · `+`/`-` = speed (1, 7, 30, 365 days per frame) · N/P, arrows or Tab = next/previous person · Q/Esc = quit.

## Where things live

| File | What it holds | The asm section it replaces |
|---|---|---|
| `Config.java` | every tuning number | section 1 (`equ`s) |
| `Body.java` | v0.3: 52 body parts (organs, sense organs, glands, muscles, joints): regen, vital, ageing, O2 need, pain | `part_table` |
| `Bones.java` | v0.3: all 206 named bones in 22 regions: strength, healing speed, spinal level | (new) |
| `Skeleton.java` | v0.3: impacts, fractures and their complications, healing, bone density | (new) |
| `Afflictions.java` | v0.3: the illness engine: the condition DSL, the registry and the fast rate tables | `aff_table` and its macros |
| `Catalogue.java` | v0.3: the first 270 conditions, physical and mental, each with its sources and effects | `aff_table` |
| `CatalogueGbd.java` | v0.4: the GBD 2021 causes the first catalogue lacked (infections, tropical, cancers, heart, injuries...) | (new) |
| `CatalogueDsm.java` | v0.4: the DSM-5-TR disorders the first catalogue lacked | (new) |
| `Coverage.java` | v0.4: the inclusion lists, every GBD cause and DSM disorder mapped to its conditions; writes `docs/coverage.md` | (new) |
| `Health.java` | v0.3: running conditions each day, blood chemistry, blood pressure, immunity, the 9 body functions | (new) |
| `Genes.java` | v0.3: inherited risk (10 polygenic families) and 11 single-gene conditions | (new) |
| `Psych.java` | v0.3: the 8 dimensions of mind, stress, grief, suicide hazard | (new) |
| `HealthReport.java` | v0.3: the health part of the headless report | (new) |
| `World.java` | all state: map, people (one array per field), counters, log | `.bss`, `new_person`, `kill_person` |
| `Sim.java` | the rules: one day, one person's day, damage, disease rolls, acting, birth | sections 7 and up |
| `Rng.java` | the xorshift random generator | `rand32`, `rand_below` |
| `Screen.java` | the map window (`--map`): the same 120x30 layout as the console | `render`, `poll_input` |
| `Browser.java` | the default window: lists of places and people, a person's health and journal; also `--text` | (new) |
| `Places.java` | the map cut into 24 named places of 8x8 tiles | (new) |
| `Journal.java` | each person's journal: what they did and thought, illnesses, births, deaths | (new) |
| `Wildlife.java` | animals per place (deer, boar, hares, squirrels, foxes, badgers, wolves, bears, grouse) | (new) |
| `Headless.java` | the statistics report | `headless_run` |
| `Climate.java` | v0.2: seasonal temperature curve, growing degree days | (new) |
| `Food.java` | v0.2: wild food on tiles, gathering, daily need, reserve size | (new) |
| `Mind.java` | needs -> goal (forage / chop / rest / idle) -> walk to it and work | (new, was `act`) |

To add an illness, add one `add(new Aff(...))` entry in `Catalogue.java`, in the section for its kind. See the section on health below.

## Proof that the port is faithful

Both versions use the same seed, the same random generator and the same order of random draws. So the 300-year headless output of Java matches the assembly line for line: same births, same deaths, the same count for every cause. `asm_reference.txt` is the assembly output; compare it with `bench.bat`. The only line that differs is `elapsed ms`.

Once you change any rule, the numbers will stop matching. That is expected: the reference only proves the port. From then on, the Java is the master copy.

## Regression test

`test.bat` (or `./test.sh` on Linux/macOS) runs the 300-year fixed-seed headless simulation and compares it line by line with `test/baseline.txt`, ignoring the timing lines. It takes about 25 seconds and exits with 1 on any difference, printing the lines that moved. GitHub runs it on every push.

The first baseline was a copy of `asm_reference.txt`. v0.2 changed the rules, so the baseline now holds the v0.2 output.

After the regression test, `CoverageTest` checks that every GBD cause and DSM disorder in `Coverage.java` names real conditions and that every condition belongs to a row. `ShortageTest` runs 10 other seeds for 300 years each (the tribe must never die out, and someone must starve at some point), then takes away all firewood for 5 winters (people must die of hypothermia).

When you change a rule on purpose, the test will fail. Check that the new numbers make sense, then accept them with `test.bat --update` and commit `test/baseline.txt` together with the rule change. `asm_reference.txt` stays as the record of the original port.

## Food, seasons and cold (v0.2)

Every number below lives in `Config.java`. `[src]` means it comes from a real-world figure, `[src~]` loosely so, and `[tune]` is a guess chosen to make the world behave plausibly.

**Seasons.** Day 0 is 1 January. The outdoor temperature follows a cosine (mean 8 C, about -5 C in late January and 21 C in late July) plus weather that drifts day to day, so cold snaps last about a week. Each March the year's harvest luck is drawn: 75-125 %, with 1 year in 12 a bad one at 55 %.

**Wild food.** Each tile holds standing food (kcal) that grows with growing degree days (degrees above 5 C), so almost nothing grows in winter. 15 % of a tile's yield is spread evenly across the year to stand in for hunting. Forest edge and young growth are richest, mature forest is poorest. Standing food rots slowly and is capped, so the land can't hoard a surplus. One tile is about 0.25 km2, and the yields are tuned so the map feeds roughly 150-250 people.

**Gathering and the store.** People aged 8 and up with a usable arm forage the 3x3 tiles around them while the shared store holds under 120 days of food. Children, the one-armed and the one-legged bring in half. Foragers step toward the richest neighbouring tile half the time. The store loses 1/800 a day to spoilage.

**Eating.** Everyone eats from the store every day. Need depends on age and sex (roughly FAO/WHO figures), plus pregnancy, breastfeeding and shivering in the cold. Babies under one live on their mother's milk, which dries up when she starves. When the store holds under 30 days, rations shrink to stretch it, and short rations are not shared equally: each person has a random standing, and the low-standing go hungry first. Equal sharing made everyone starve at once and wiped the tribe out. Unequal sharing lets a core survive a famine.

**Energy reserve ("fat", 0-100 %)** is what a person has stored. Eating less than need drains it. An adult's full reserve lasts about 35 days (children less). Eating enough rebuilds it slowly. It feeds the body model like this:
- under 50 %: immune clearing falls (to 40 % at zero), fertility falls (to zero at 20 %), and metabolism slows by up to 20 %
- under 30 %: healing slows (to 25 % at zero), and hunger adds pain
- under 10 %: the body wastes its own organs (heart, torso, gut, liver). If that kills, the cause is "Starvation".
- under 5 %: too weak to get up (bedridden)

Fertility also falls when foraging returns drop (gatherers finding under 95 % of what they look for). This is the early warning that the land is overused, and it softens the boom-and-bust.

**Fire and cold.** A hut plus clothing adds 8 C over the outdoor temperature. Below 12 C inside, the body cools. The tribe's fire burns firewood for cooking all year and for heating in proportion to the cold, and if the stock runs out the fire only covers part of the gap. Core temperature drops 0.25 C per degree of uncovered cold for an adult, 3x for babies, 2x for toddlers, 1.5x for over-70s, and up to 2x more for people with a low reserve. Under 35 C this adds systemic stress to the organs, under 32 C the person is bedridden, and under 30 C the heart is damaged directly. Deaths that are mostly from cold are blamed on "Hypothermia".

**Firewood and forests.** One day of chopping gives 12 loads, and there is a 1 in 12 chance it uses up the tree tile (about 150 loads per tile). People chop while the stock is under 8 loads per person. Forests regrow: 75 % of stumps resprout as saplings (coppicing), open ground gets wind-blown seed about 2.5 % a year, and seed to mature tree takes about 16 years.

**Reading the headless report.** See the comment at the top of `Headless.java` for the columns. `-Devery=1` prints every year.

## Health, anatomy and illness (v0.3)

Labels as above, plus `[guess]` for a number with no source behind it. A full list of the guesses and open questions is in `docs/health-model.md`.

**Body.** 52 parts, each 0-100 %: brain, pituitary, spinal cord, nerves, both eyes and ears, mouth, airway, heart, vessels, both lungs, liver, stomach, small and large intestine, pancreas, spleen, both kidneys, bladder, thyroid, adrenals, gonads, uterus or prostate, breasts, skin, marrow, four limb muscles, the core (which includes the diaphragm), 12 limb joints and the spinal joints. A vital part at zero kills; a paired part (lungs, kidneys) kills only when both are gone. Each part has its own healing speed, ageing weight, oxygen need and pain weight.

**Bones.** All 206 bones are named, each with a strength, a healing speed and (for vertebrae) a spinal level. A fall, blow, crush, twist or cut picks a body region and a bone. The force has a long tail, so most falls are harmless. It is compared with strength x bone density squared, and anything above that breaks the bone, with severity by how far above. Thigh and pelvis fractures bleed heavily, rib fractures can collapse a lung, skull fractures injure the brain, and a broken vertebra can injure the spinal cord below that level (paraplegia, or tetraplegia from the neck). There is no bone-setting, so bad fractures can heal crooked and the limb never fully recovers. Bone density peaks around 30, falls slowly with age, faster for women after 50, and faster with bed rest, hunger and some illnesses. Children's bones bend (they break less and heal twice as fast).

**Blood.** Besides the v0.1 values, each person has haemoglobin, blood glucose, blood pressure and metabolic rate. These come from their conditions and body: anaemia cuts oxygen delivery, diabetes raises glucose, high glucose and blood pressure slowly damage vessels, kidneys, eyes and nerves, and the thyroid sets the metabolic rate.

**Functions.** Each day the parts and bones are combined into 9 functions: walking, left hand, right hand, sight, hearing, stamina, thinking, speech and work capacity. The behaviour code reads these (`w.func`). The old capability bits are still set from them, so v0.1 behaviour code works unchanged.

**Illnesses.** Each condition in `Catalogue.java` is one chain: how often it starts (per 100,000 people per year, by age and sex), what raises or lowers the risk (risk channels such as smoking, crowding, dirty water, hunger, cold, immobility, other conditions, genes), what it does to which part, how long it lasts, whether it is chronic, episodic or progressive, whether it spreads, what it leads to, and what it does to the mind and to the functions. Illnesses can be triggered by events instead of time: chopping, walking, giving birth, being born, losing someone, and severe injury. Rolling 270 conditions for every person every day would be slow, so the engine pre-adds the worst-case rates by age band and sex, draws once to see whether anything starts, and only then works out which condition and whether the real risk accepts it. Each person carries up to 20 conditions at once.

**Mind.** 8 dimensions, rebuilt every day: mood, anxiety, energy, clarity, impulsivity, aggression, social drive and psychosis. Each comes from temperament (genes), stress, pain, disability, fever, blood chemistry, hunger, cold and every active condition. These are outputs for the behaviour code; nothing in the health code acts on them except the suicide hazard and stress. When someone dies their parents, children and siblings grieve, which can become prolonged grief or depression; children who lose a parent carry it as an adverse childhood experience.

**Genes.** Ten polygenic risk families (heart, metabolic, cancer, mood, psychosis, anxiety, neurodevelopmental, addiction, autoimmune, dementia): a child gets the parents' average plus fresh noise, so risk runs in families. Eleven single-gene conditions (sickle cell, cystic fibrosis, PKU, haemophilia, Duchenne, Huntington's, achondroplasia, thalassaemia, brittle bone disease, albinism, G6PD deficiency) are inherited properly, including X-linked ones.

**Environment hooks.** `Config.java` has switches for things the world does not model yet: alcohol, opiates, tobacco, indoor smoke, salt, obesity, dirty water, mosquitoes, rodents, animals, sunlight, UV and iodine. Set them to try another kind of society; later code can drive them per person.

## How people decide what to do (Mind.java)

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

What goes in is decided by two published lists, not by taste. The **GBD 2021 cause list** (IHME) has 305 leaf causes of illness, injury and death that together cover every ICD-10 code. The **DSM-5-TR** names every recognised mental disorder. `Coverage.java` maps each entry to the conditions that stand for it, or gives the reason there are none, and `docs/coverage.md` is generated from it. Today 292 of 305 GBD causes and 114 of 119 DSM-5-TR disorders have conditions, 550 in all. The rest are folded into other rows (for example "other leukaemia") or need a system that is not there yet: drug-resistant TB needs TB drugs, transport injuries need transport, executions need a state.

"Every disease known to man" taken literally is the ICD-11 list, about 17,000 codes, most of them sub-types (which bone, which side, which organism strain). The sim models at the level where the body and the mind behave differently, and the GBD list is built at that level.

**Switches for other worlds.** Many causes need a vector, a pathogen, a job or a drug the stock temperate village does not have. `Config.ENV` has 36 of them (Aedes mosquitoes, tsetse flies, freshwater snails, HIV, asbestos, cocaine, road vehicles, firearms, medicine...), all listed with their effect in `docs/coverage.md`. Turn one on and its diseases start appearing.

**Organs.** Each condition names the organ it sits on and the others it damages. Bilateral diseases (COPD, cataract, glaucoma, rheumatoid arthritis, polycystic kidneys and others) hit both sides equally. Four new parts carry diseases that used to sit on a neighbour: oesophagus, gallbladder, lymph nodes and pituitary. The pituitary drives the thyroid and adrenals, so pituitary failure lowers both. The lymph nodes feed immunity.

**Deaths at onset.** A heart attack, pulmonary embolism, stroke bleed, drowning or anaphylaxis can kill at onset with a published case fatality, instead of only through organ damage.

**Male fertility.** Conception now uses the average fertility of the men as well, so male infertility, mumps orchitis and the like lower the birth rate.

**Speed.** 550 conditions run at about 600 ns per person-day, about the same as v0.3's 270 (580 ns). Healing now visits only damaged parts, the condition loop stops after the last condition a person has, and the rare daily chances of each condition share one random draw.

**Calibration.** Over 12 seeds x 300 years the suicide rate sits around 7-13 per 100,000 (WHO: about 9). Single runs swing a lot because suicides are rare in a village of 150. Prevalences were checked against published figures; the largest corrections were specific phobia (now about 5 %), agoraphobia, ARFID, Raynaud's and the worms.

## Places, people and journals (the text window)

`java -jar meatbox.jar` opens a window with no map and no pictures, only lists and text:

1. **Places** (left). The map is cut into 24 places of 8x8 tiles, each with a name made when the world starts (`Hazel Wood`, `Fox Meadow`... and `the Camp` in the middle). Each row shows how many people, mature trees and animals are there now. The last row, **Recently died**, keeps the last 150 people to die with their journals.
2. **The place** (middle). Its land (mature and young trees, saplings, seedlings, grass, stumps), its resources (standing wild food, timber; the Camp also shows the shared store and the woodpile), the animals around it, and the list of people there right now with their age, what they are doing, how many conditions they have and flags such as hungry or pregnant.
3. **The person** (right). **Health**: family, what they are doing and why (urges), vital signs, what the body can do, the 8 dimensions of mind, all 52 organs, muscles and joints, bones, and every condition with its site, severity and source. **Journal**: their life in date order, mixing what they did, what they thought (in quotes) and what happened to them (marked `*`).

The sim keeps running while you browse; use Pause, `+1 day`, `+1 year` and the speed box. A selected person stays selected when they walk to another place.

**Where thoughts come from.** `Journal.java` compares everyone with yesterday after each day. A new goal becomes a line ("Went to fell trees in Hazel Wood"); the reason comes from the real urges and stocks ("The woodpile is nearly gone"). Hunger, cold, tiredness, mood, anxiety, pain and psychosis crossing a threshold become thoughts; so do new illnesses, recoveries, pregnancies, births and deaths in the family, the seasons, rationing, a failing fire, and animals seen nearby. Routine (the same job in the same place within a month) is summed up once a month instead of every day. Thoughts are a window on the state; they do not change what people do (`Mind.java` decides that).

**It changes nothing.** The browser only reads the world and uses its own random numbers, so a seed plays out exactly the same with or without it. `JournalTest` checks this, and that every death lands in "Recently died" with its cause.

**Animals are a first pass** (`Wildlife.java`, numbers marked `[guess]`/`[src~]`): each place carries what its trees, grass and wild food can feed, shy species avoid busy places, and animals wander between places. Nobody hunts them yet and they bite nobody (rabies bites still come from `Config.ANIMALS`).
