# Calibration: the sim next to real forager and early-farmer data

`./calibrate.sh` (or `calibrate.bat`) runs 8 seeds for 300 years each, counting from year 50. It compares the sim's births, deaths and growth with published figures for real hunter-gatherers and early farmers. It rewrites [calibration-results.md](calibration-results.md) and takes about 8 minutes on 4 cores. With `--strict` it exits 1 when any number is outside its range. `CalibrationTest` (part of `./test.sh` and `--quick`) checks that the measuring is right and changes nothing. It does not check that the sim is realistic.

The code is `src/meatbox/report/Calibration.java`. Every benchmark is one `new Bench(...)` line there, with its source key.

## How it measures

- **Watch only.** It sets `w.onDeath` and `w.onLeave` and reads arrays between days. It draws no random numbers, so the baseline and fingerprints do not move. `CalibrationTest` checks this.
- **Two kinds of days.** A day counts as *forager* while the map has no fields (`w.fields == 0`) and as *farming* once it has some. Each kind is compared with its own benchmarks. In the current sim farming starts around year 115 to 122.
- **Period life table.** Deaths and person-days are counted by single year of age. Then m(x) = deaths / person-years and q(x) = m / (1 + (1 - a) m), with a = 0.3 for infants and 0.5 after. This gives life expectancy at birth (e0) and at 15 (e15), the share who reach 15 (l15), and infant deaths per 100 births (q0). The most common adult age at death is the peak of d(x) above 15, smoothed over 5 years. People who move away are counted until they leave, and are not counted as deaths.
- **Fertility.** Live births are counted by the mother's age, divided by woman-years at that age, and summed (TFR). Net reproduction is the sum of fertility at each age x 0.5 (the share of girls) x the women's L(x).
- **Causes.** Every cause of death is sorted by name into illness, old age, accident, violence, or cold/hunger (`Calibration.kind`). Violence words are stab wound, gunshot, homicide, murder, killed, war, warfare, battle, raid, assault, infanticide and execution. The conflict work will therefore be counted as soon as it names its causes that way.
- **Growth.** The growth rate is the mean daily change in ln(population) over each kind of day, given per year. It is split into births minus deaths and moves in and out.
- **Pooled and per seed.** The main figure pools all seeds. The "seeds" column shows the lowest and highest single seed.

## The benchmarks and where they come from

| Measure | Foragers | Early farmers | Source |
|---|---|---|---|
| Life expectancy at birth | 21 to 37, mean of 5 groups 31 | not benchmarked | GK07 Table 2 (Hadza 34, Ache 37, Hiwi 27, !Kung 36, Agta 21) |
| Reach 15 | 45 to 66 %, mean 57 % | 43 to 82 % (100 minus child mortality 37.6 % +- 2 SD) | GK07 Table 2; VA13 Table 3 |
| Further years at 15 | 28.6 to 42.5, mean 37.7 | - | GK07 Table 2 |
| Most common adult age at death | 68 to 78, mean 72 | - | GK07 Table 4 |
| Infant deaths per 100 births | 14 to 40.5, mean 26.8 | 11 to 30 (20.6 +- 2 SD of 4.8) | VA13 Table 1, Table 3 |
| Births per woman (TFR) | 4.2 to 7.0 (5.6 +- 1 SD) | 4.9 to 8.3 (6.6 +- 1 SD) | BJG93 Table 1 (SD = SE x sqrt n) |
| Share of deaths that are violent | 2 to 15 %, usual 11 % | same | Go16 (2 %), B09 (14 %), G12 (11 %) |
| Deaths from illness / old age / accidents | 72.4 / 9.5 / 5.2 % (reference only) | - | G12 Table 13.2 |
| Population growth | 0 to 0.1 %/yr, usual 0.04 | same | Z16 |
| Wealth Gini between households | 0.10 to 0.40, mean 0.25 | 0.27 to 0.60, agriculturalists 0.48 | M09 |

Choices that are mine, not the sources': the band of plus or minus 1 SD for TFR, plus or minus 2 SD where Volk & Atkinson give only a mean and SD, the 0 to 0.1 %/yr growth band around Zahid's 0.04, and the 2 to 15 % violence band from the lowest to the highest estimate. The cause-of-death shares come from one pooled sample with no spread, so they are shown but not judged.

### Sources

- **GK07**: Gurven M, Kaplan H (2007). Longevity among hunter-gatherers: a cross-cultural examination. *Population and Development Review* 33(2):321-365. "Among traditional hunter-gatherers, the average life expectancy at birth (e0) varies from 21 to 37 years". On average 57 % of children survive to 15. The average modal adult life span is about 72 years, with a range of 68 to 78 (Table 4).
- **VA13**: Volk AA, Atkinson JA (2013). Infant and child death in the human environment of evolutionary adaptation. *Evolution and Human Behavior* 34:182-192. Hunter-gatherers (Table 1): infant mortality 26.8 % (SD 6.9), child mortality before 15 48.8 % (SD 5.8), and the groups range from 14 % (Efe) to 40.5 % (Semang) infant mortality. Agriculturalists (Table 3): 20.6 % (SD 4.8) and 37.6 % (SD 9.7).
- **BJG93**: Bentley GR, Jasienska G, Goldberg T (1993). Is the fertility of agriculturalists higher than that of nonagriculturalists? *Current Anthropology* 34(5):778-785. Also Bentley, Goldberg, Jasienska (1993), *Population Studies* 47:269-281. Mean TFR: foragers 5.6 (SE 0.4, n = 12), horticulturalists 5.4 (SE 0.2, n = 14), agriculturalists 6.6 (SE 0.3, n = 31).
- **G12**: Gurven M (2012). Human survival and life history in evolutionary perspective. In Mitani JC et al. (eds), *The Evolution of Primate Societies*, University of Chicago Press, ch. 13. Table 13.2 covers 3,221 deaths in seven forager and forager-horticulturalist groups: illness 72.4 %, senescence 9.5 %, accidents 5.2 %, violence 11.0 % (homicide, warfare, predation).
- **B09**: Bowles S (2009). Did warfare among ancestral hunter-gatherers affect the evolution of human social behaviors? *Science* 324:1293-1298. Deaths from warfare had a mean of 0.14 in 15 archaeological sources and 0.14 in 8 ethnographic populations (range 0.04 to 0.30).
- **Go16**: Gomez JM, Verdu M, Gonzalez-Megias A, Mendez M (2016). The phylogenetic roots of human lethal violence. *Nature* 538:233-237. About 2.0 % of deaths were predicted to come from interpersonal violence at the origin of humans, and prehistoric bands and tribes did not differ from that.
- **M09**: Borgerhoff Mulder M, Bowles S, Hertz T et al. (2009). Intergenerational wealth transmission and the dynamics of inequality in small-scale societies. *Science* 326:682-688. Mean Gini over material, embodied and relational wealth: hunter-gatherers 0.25, horticulturalists 0.27, pastoralists 0.42, agriculturalists 0.48. The sim measures household wealth (larder, land at a year's crop, herd) once a month.
- **Z16**: Zahid HJ, Robinson E, Kelly RL (2016). Agriculture, population growth, and statistical analysis of the radiocarbon record. *PNAS* 113(4):931-935. Long-term growth was 0.04 % a year through most of the Holocene, the same for farmers and foragers. That is a doubling about every 1,700 years. Swings over a century were more than 10 times larger.

## Where the sim is off (8 seeds x 300 years, 2026-12-04)

This list describes the sim of that date; several points have changed since (births and child survival: [diet.md](diet.md), Known gaps). See [calibration-results.md](calibration-results.md) for the numbers. Six of the 13 judged numbers are outside their range.

1. **The population grows 15 to 25 times too fast.** Foragers grow about 0.6 %/yr and farmers about 1.1 %/yr, against a real long-run 0.04 %/yr. Every seed goes from about 100 people to over 1,000 in 250 years. A real band would take about 1,700 years to double.
2. **The growth is driven by the neighbour bands' marriage swap, not by the band's own births.** In the farming years of an average run, about 5 women marry in each year and 1 leaves, while about 5 men leave and 1 arrives (`society/Neighbours.marry`: when young women are short, a man leaves and a woman arrives). The head count stays level, but the band keeps trading men for young mothers. Its own women do not replace themselves: net reproduction is 0.7 to 0.8 daughters per woman. By year 300, 61 % of the band are women.
3. **Women die far younger than men.** Women's life expectancy is 31 years against men's 42 among foragers, and 22 against 31 among farmers. One reason is that about 2.1 % of births kill the mother, counting birth haemorrhage, ectopic pregnancy and childbed fever. In seed 1 (years 200 to 300), girls aged 5 to 15 also died at about twice the boys' rate. No sourced range has been added for the gap between the sexes, but in real forager life tables women do not die ten years younger than men.
4. **Forager fertility is too low.** TFR is 3.2, below the real 4.2 to 7.0 (mean 5.6). This hides point 2: with real fertility the band would grow on its own.
5. **Farming-era infant deaths are too high.** 30 % of babies die in their first year, at the top of the farmer range (11 to 30 %).
6. **No violent deaths.** Real foragers lost about 2 to 15 % of their dead to violence. The sim has stab and gunshot wounds in its catalogue, but nothing gives them out. The conflict work in progress is expected to fill this. The report already counts any cause named as violence (see "Causes" above).
7. **Too many deaths from old age, too few from accidents** (reference only): 20 % against 9.5 %, and 3 % against 5 %. Cold and hunger cause 4 % of forager deaths and 9 % of farmer deaths. G12 has no category for these.

These numbers are fine: forager life expectancy at birth (35, in 21 to 37), the share reaching 15 (63 %), life expectancy at 15 (39), the most common adult age at death (70), and forager infant deaths (21 %). Farming TFR (5.2) is inside its range but low.

The report changes no rules. Fixing these belongs to the threads that own the systems: births and couples, the neighbour bands, the conflict work, and the illness tables.


## Diet, growth, birth spacing and time use (added 2026-12)

The report also gives months between live births (HH96, BP83), adult height and the change with farming (WJ04, Mu11), deficiency prevalence, the store's make-up and a time-use table (HOB97). See [diet.md](diet.md) for the model and its known gaps.
