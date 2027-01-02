# Weather, art and law

Three packages. Each has its own random numbers and its own off switch (`-Dmeatbox.weather=off`, `-Dmeatbox.arts=off`, `-Dmeatbox.law=off`). With all three off a run is identical to the one before they existed. Numbers marked [guess] or [tune] in the code have no source.

## Weather (`weather/`)

A day is wet or dry depending on yesterday (a two-state Markov chain, the standard form for weather generators), the amount of rain is exponential and the strongest gust follows a Weibull distribution. That gives about 630-790 mm of rain on about 140 days a year in test runs.

| What | Effect |
|---|---|
| rain, snow, gales | less outdoor work done that day; people outdoors get colder |
| soil water | under 30 % wild food grows more slowly |
| flood | wild food and crops on the floodplain; a camp on low ground loses stores and may lose people |
| gale | buildings by how flimsy they are, trees, people caught in the woods |
| hail, drought | the standing crop |
| wildfire | burns woods tile to tile in dry spells; seedlings follow |
| house fire | starts at a hearth; in a town it can jump between roofs |
| earthquake | rare; earth and stone walls kill, tents do not |

## Art (`arts/`)

Everyone is born with a gift, partly from their parents. Now and then someone makes a piece about their own life: a dead husband, a hunt, a flood, a leader. Every fifth evening the best performer at each fire gives a piece. Hearers feel less lonely and less strained, may befriend the performer, may move a little towards its maker's view, and may learn it. Unpractised pieces fade. A piece nobody knows is gone, unless it was written down.

- **Warning tales**: people who know a tale of a flood are hurt 60 % less often by the next one [guess for the size]. On Simeulue the song of the 1907 wave sent people uphill in 2004, and 7 of about 78,000 died.
- **Sources**: Wiessner 2014 (Ju/'hoan night talk is mostly stories; song and dance on 8 of 36 evenings); Smith et al. 2017 (Agta stories mostly teach social behaviour, and camps with good storytellers cooperate more).

## Law (`law/`)

Each February the year's troubles are counted: thefts, assaults, killings, fires, sickness, poor harvests, game running out, slaves held. The most wanted law is put to whoever decides:

| Form | When |
|---|---|
| everyone talks it over | a small band with weak rank; two in three must agree |
| council of elders | over 150 people, or more rank |
| the ruler's word | custom defers strongly to rank |
| a voting assembly | an alphabet, 150 people or more, weak rank |

Eleven laws exist: wiping out debts and a ceiling on the price of food ([hardship.md](hardship.md)), theft, peace in the camp, blood money, the common granary, sparing scarce game, covering fires, clean water, keeping the sick apart, and no slavery. A law's strength drifts to what the group can enforce. A small band sees everything; a town of hundreds needs rulers, writing or constables. A law nobody needs or keeps is dropped.

Under the theft law, thieves who got away are tried. Suspicion falls on people with a bad name, so some of those judged guilty are innocent.
