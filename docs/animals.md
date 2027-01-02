# Wild animals

`land/Game` counts 100-odd species in each place. Package `wild/` decides what they do. `-Dmeatbox.wild=off` turns it off; runs are then identical to those before it existed.

| What | Rule |
|---|---|
| wariness | each kind in each place learns from hunts and kills, and forgets a tenth a month; hunting succeeds 120 % as often as usual where nobody hunts, 75 % where all are wary; wary animals move next door |
| migration | seven in ten leave: reindeer are away from June to September, storks and cranes in winter, greylag geese in December and January |
| predators | a wolf eats about 110 kg of prey a month; on [Yellowstone wolves](https://pmc.ncbi.nlm.nih.gov/articles/PMC3046980) the figure is 4 to 8 kg a day in early summer. They catch at most 6 % of the prey in a place a month and dwindle when that is too little |
| hard winters | when 1.7 times the usual snow lies, grazers starve: up to 20 % of wild ones, 15 % of kept ones [guess] |
| raids on herds | more with more wolves and bears, in winter, and when they are hungry. Each dog cuts raids by a quarter ([villages in Iran](https://pubs.usgs.gov/publication/70237590)) |
| raids on fields | deer and boar usually take a few % of the grain, at most 25 %. Fields near forest in [Ethiopia](https://www.cambridge.org/core/product/6C4214077A95EDC6B2B995C4F405F7E2/core-reader) lost 34 % and others 11 %, mostly to baboons and bush pigs |
| man-eaters | rarely a wolf, bear or lion begins to hunt people, children first. Hunters track it every week; whoever kills it is admired. People who know a tale of one are safer |

## A rounding bug this fixed

Counts were rounded down every month, so a kind with a few head on the whole map, such as wolves, could only shrink. Hardly any predators lived on the map. Counts are now rounded to the nearest, and packs wander in from the region. Fast breeders such as voles could also overshoot below zero; they no longer do.

## Limits

Chances are mostly guesses, marked in the code. Birds of prey and small predators do not feed on counted prey. The neighbouring bands have no raids.
