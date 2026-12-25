# Diet, growth, birth spacing and time use

Added December 2026 (`diet/Diet.java`, `people/Rearing.java`, camp work in `mind/Mind.java`, report sections in `report/Calibration.java`, test `RearingTest`).

## What food is made of

Every kcal that reaches the camp store is tagged by source: wild plants and small things gathered, hunted game, grain, garden crops, orchard fruit, herd meat, milk. `Diet.PER` gives each source's usable protein, vitamin C, absorbed iron, vitamin D and stickiness (caries) per 1000 kcal, with sources in the comments (FAO/WHO/UNU 2007, WHO/FAO 2004, Hallberg 1981, Hurrell & Egli 2010, Marlowe 2010, Larsen 1995).

- Anything that takes food out (eating, spoiling, raids, trade) takes the same mix; `Diet.dayStart` rescales each morning.
- Vitamin C is kept as its own pool. It fades 4 % a day in storage, and fresh food is eaten first (shared over at most 20 days of the camp's eating, not the whole granary). A winter on stored grain therefore brings scurvy.
- Each person has a status per nutrient (0..10000) that moves toward the day's intake at the speed of the body's stores: protein ~1 month, vitamin C ~6 weeks, iron ~6 months. Babies on the breast follow their nurse; their iron comes from birth stores for 6 months, then milk is short of iron.

Who reads it: risk channels `CH_PROT_DEF`, `CH_VITC_DEF`, `CH_IRON_DEF`, `CH_SUGAR` and dietary vitamin D inside `CH_VITD_DEF` (`illness/Risk`) drive kwashiorkor, scurvy, iron-deficiency anaemia, tooth decay and rickets. `Genome.monthly` stunts a child short of protein or often sick (first 1000 days count double, Victora 2008), so adult height (`Genome.heightCm`) falls on a grain diet (Mummert 2011).

## Rearing

- Nursing pause after a birth: 760 days for foragers, 430 once there are fields or milk (weaning foods). It runs a quarter faster for a well-fed mother and a quarter slower for a thin one (Valeggia & Ellison 2009), and ends within 45 days if the baby dies or is stillborn.
- Children forage from 5 (was 8), near camp, bringing 10 % of an adult's haul at 5-7, 25 % at 8-10, 45 % at 11-13, 75 % at 14-17 (Blurton Jones 1989, Kaplan 2000). Their poor hauls on picked-over ground near camp do not count toward the land's "return %" (only adults' do), or the fertility brake would bite early.
- A nursing mother forages at 75 % (90 % if her own mother helps) and leans less to foraging; women 45-69 lean 40 % more (Hawkes 1989, 1997).
- Short rations: an orphan with no carer goes short first; a child with a living maternal grandmother is fed sooner (Sear & Mace 2008).
- Orphans are taken in: maternal grandmother, mother's sister, father's wife, father; a baby goes to a nursing woman first (wet nursing). `World.carerOf(p)` is the mother or the foster parent.

## Time use

A day with nothing pressing is now camp work (`G_CAMP`): processing, drying, mending, minding children, picking greens near camp (400 kcal of fresh food). It moves the person like an idle day did. Yesterday's camp work makes the store keep up to 50 % longer. Children under 10 play on half of those days. Idle person-days for ages 5+ fell from ~20 % to under 1 %.

`./calibrate.sh` now reports months between births, adult height, height change with farming, deficiency prevalence, the store's make-up and a time-use table by age and sex. Hours per job-day in that table (`Calibration.HOURS`) are a guess.

## Known gaps

- Lean times, births and child deaths (2026-12-08, retuned 2026-12-25). `Food.openStore` sets `w.leanQ` from the foraging return; lean returns do three things:
  1. They cut the immune strength of children under 10 by up to 60 % (`BodyChemistry.immunity`, `Config.LEAN_CHILD_*`), the malnutrition-infection link [Pelletier 1995], so more small children die of pneumonia, diarrhoea and fevers.
  2. They hold the nursing pause still on up to 25 % of days (`Rearing.pauseStep`, `Config.LEAN_NURSE_PCT`), so births spread out a little. They do not otherwise hold back conception (`w.fertQ` is the store only).
  3. When returns are near their worst and the store is under 60 days a head, one family a month goes to live with another band: a friendly one, or else the biggest one at peace (`Neighbours.disperse`; Lee 1979, Wiessner 1982).

  Before the retune the family left only when returns were at the very bottom, the store was under 45 days, and a *friendly* band was in reach. Bands with cool neighbours were stuck on stripped land and lost their children instead: only 38 % of forager children reached 15 (real 45-66 %). Now 53 % do, infant deaths are 30 % and births are 41 months apart (8 calibration seeds; 8 other seeds gave 62 %, 24 % and 43 months).
- What that costs: a woman now raises about 1.3 daughters who live to bear children, so the band makes about 1.1 % more people a year than it loses, and they leave for the neighbour bands. The neighbours are head counts held down by their own land and epidemics (`Bands.monthly`), so child deaths there are not simulated. Living foragers do grow like this between crashes; the long-run average near zero came from rare disasters [Hill & Hurtado 1996], which the sim does not have for our own band beyond famine years and outbreaks.
- Women conceive with a ~6-month wait once the nursing pause ends (`CONCEIVE_P32` 1/250 a day), less in their teens and late thirties (`PersonDay.fecundPct`, Coale & Trussell 1974), and each becomes sterile at an age drawn from Trussell & Wilson 1985 (`PersonDay.sterileAge`, from her serial; no random draw).
- Farmers in the sim stop foraging once the granary is full, so their diet is ~80 % grain and ~8 % of them have scurvy on a given day (none among foragers). Real early farmers kept gathering wild greens.
- Older women forage on about as many days as everyone else: their 40 % stronger lean is swamped because everyone's food urge is already high. The grandmother effect shows mainly through rationing and help with babies.
- Only 1 of 8 calibration seeds reached farming in this run (main had 3); the seeds are chaotic, so farming numbers rest on one run.
- Game is ~10 % of forager kcal; Hadza and Ache get 30-60 % from meat.
