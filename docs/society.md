# Society: couples, peoples, faiths and war

All of it lives in `src/meatbox/society/`. Each file opens with a comment that explains its rules and their sources; this page is the overview.

## What runs when

`Society.day` runs once a day after `Neighbours`. The work is monthly (day 15 of every 30) and yearly:

| Monthly | Yearly |
|---|---|
| hard times (`crisis`), ties (`Ties`), standing and leader (`Status`), courtship and divorce (`Bonds`), prophets, conversion, sacrifice (`Faith`), assaults (`Conflict`), band growth (`Bands`), feelings, incidents, tribute, raids (`War`) | customs drift and peoples split (`Culture`), devotion and band faiths (`Faith`), epidemics, moves and splits (`Bands`), peace, submission, destruction, rebellion and realms (`War`, `Polity`) |

Births (`Society.born`), deaths (`Society.died`) and departures (`Society.left`) call in. Random numbers come from `w.socRng`, so `-Dmeatbox.society=off` reproduces the old world draw for draw.

## Who is simulated

Our band: every person, with a body. Neighbouring bands (up to `Config.MAX_BANDS` = 64): head counts with a place, culture, faith, people, feelings toward everyone and an overlord. People who split off from us, marry out, are exiled or carried off leave the individual simulation and join a band's head count; captives, spouses and refugees from bands become individuals.

## Where the numbers come from

| What | Target | Source |
|---|---|---|
| homicide | ~10-50 per 100,000 a year in small-scale societies | Knauft 1987; Lee 1979 (!Kung ~29) |
| violent share of deaths | a few % to ~15 % | Bowles 2009; Fry & Söderberg 2013 |
| marriage | most women married by ~18-20; some polygyny | Marlowe 2004, 2010 |
| extra-pair paternity | ~1-2 % | Anderson 2006; Larmuseau et al. 2016 |
| band split size | ~150-300 without leaders, 400-1,000 under chiefs (`Bands.splitSize`) | Dunbar 1993; Bandy 2004; Kosse 1990; Johnson 1982 |
| war exposure hardens in-group bias | | Bauer et al. 2016 |
| rank, polygyny, patrilocality with farming and storage | | Johnson & Earle 2000; Mattison et al. 2016 |
| prophets in crises | | Wallace 1956 |
| big gods in big societies | | Norenzayan 2013; Whitehouse et al. 2019 |
| human sacrifice as social control | | Watts et al. 2016 |
| raids kill a few, overrun camps suffer most | | Keeley 1996; Gat 2006; Glowacki & Wrangham 2015 |

Numbers marked `[tune]` in the code were set by running 800-year runs on several seeds; `[src~]` means the source gives a range and the code sits inside it.

## Hooks for genetics and know-how

`Bridge.java` holds stand-ins for `Genes.lookDistance`, `Genes.immigrant`, `Genes.bandFounded`, `Genes.bandMerged` and `Know.bandFounded`. When those land, each becomes a one-line call. Until then, how different two groups look grows with how long their peoples have been apart.

## Known limits

- Bands are head counts, not people: their wars with each other are counted, not fought body by body.
- One region of 320 km across (land/Region): bands live on its terrain, and distances between groups are walks over it, so mountains and water keep peoples apart.
- Weapons: knives and spears until firearms exist (`Config.ENV[E_FIREARMS]`); no armour or cavalry yet.
- Women rarely lead (prestige counts two thirds for leadership), a historical average rather than a rule.
