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

- Births still come ~6 years apart among foragers (real 3-4). The nursing pause is now right; the gap is the waiting time to conceive, which `Food.openStore`'s fertility brake (`w.fertQ`, from store size and foraging return) stretches. Fixing it means moving population control from conception to child mortality, which changes the whole demography.
- Farmers in the sim stop foraging once the granary is full, so their diet is ~80 % grain and ~8 % of them have scurvy on a given day (none among foragers). Real early farmers kept gathering wild greens.
- Older women forage on about as many days as everyone else: their 40 % stronger lean is swamped because everyone's food urge is already high. The grandmother effect shows mainly through rationing and help with babies.
- Only 1 of 8 calibration seeds reached farming in this run (main had 3); the seeds are chaotic, so farming numbers rest on one run.
- Game is ~10 % of forager kcal; Hadza and Ache get 30-60 % from meat.
