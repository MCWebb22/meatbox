# Genes, germs and medicine

Three things are simulated and left to run, with nothing scripted:

1. **Heritable traits.** Looks, height, milk digestion, immunity genes and neutral markers pass from parents to children. Ethnic differences appear on their own from drift, separation and gene flow.
2. **Diseases that adapt.** Every catching disease has strains. Strains mutate when they pass between people, evade immunity, and change how deadly they are. Brand-new diseases can jump from kept and hunted animals.
3. **Healers and nursing.** Sick people are nursed by family. Knowledge of remedies lives in people. It is learned by trying remedies on the sick and is taught imperfectly. The band's most knowledgeable person becomes its healer.

Labels follow the rest of the code: `[src]` sourced, `[src~]` recalled from a source and not re-checked, `[tune]` chosen so the sim behaves, `[guess]` no source.

## 1. Genes (`body/Genome.java`, read API in `body/Genes.java`)

Each person has 128 two-allele loci in four longs (`w.geno`): 64 trait loci and 64 neutral markers, one copy from each parent. The loci are unlinked, so each copy passed on is a random mix of the parent's two copies. Rare mutations flip a bit.

| Trait | Genes | How it is computed |
|---|---|---|
| Skin (melanin 0..10000) | SLC24A5, SLC45A2, TYR, OCA2, HERC2, KITLG, ASIP, TYRP1, IRF4, MFSD12 | Additive. Very dark minus the weighted count of lighter alleles `[src~ Crawford 2017, Ju & Mathieson 2021]` |
| Eyes | HERC2 rs12913832 (two copies = blue), SLC24A4, OCA2, IRF4 | Dark brown, brown, hazel, green, blue or grey `[src~ Sturm 2008]` |
| Hair colour | MC1R (red, recessive), KITLG rs12821256 (blond), the pigment loci | Black to blond, red or auburn |
| Hair form | EDAR 370A (thick and straight), TCHH (wavy), 4 curl loci `[guess]` | Straight to coiled |
| Height | 16 loci of about 0.8 cm each, standing in for thousands `[tune]` | Hungry childhood months stunt growth (`w.stunt`). Children follow a growth curve. |
| Milk | LCT -13910T, dominant | Adults without it lose part of the energy in the band's milk `[src~]` |
| Immunity | CCR5-delta32 (HIV), FUT2 non-secretor (norovirus) | Homozygotes resist that infection |
| Face | 8 loci `[guess]` | Used only by `lookDistance` |
| HLA | 2 of 32 class-I types (`w.hla`) | See section 2 |
| Lineages | Mitochondrial (`w.mtHap`) and Y (`w.yHap`) haplogroups | New numbered sub-branches arise by mutation |

**Starting frequencies** are for about 20,000 BCE, set by region, and the region comes from the tribe's naming tradition. Ancient DNA gives these where it is known `[src~]`:

- European hunter-gatherers had dark skin and often blue eyes (La Braña 1, Olalde 2014).
- The light-skin alleles SLC24A5 and SLC45A2 were still rare. They spread later with farmers (Mathieson 2015).
- Nobody could digest milk as an adult. Lactase persistence arose about 7,500 years ago (Itan 2009).
- EDAR 370A was already common in East Asia (Kamberov 2013).

**Bands and ancestry.** Each neighbouring band has its own gene pool (`w.bandQ`). It drifts every year (Wright-Fisher, with an effective size of about a third of the band's head count). Our people who marry out add their genes to it. Newcomers are drawn from their band's pool. `w.anc` holds each person's share of descent from the four founding populations: our founders and the first three bands.

**Selection that emerges** (nothing forces it):

- Dark skin raises the risk of vitamin D deficiency (rickets, osteomalacia) where sunlight is weak. Rickets narrows the pelvis, and that leads to obstructed labour.
- Light skin raises the risk of skin cancer where the sun is strong (`illness/Risk`, `CH_VITD_DEF` and `CH_SUN`).
- Lactase persistence pays once herds give milk.
- HLA types that pathogens have not yet escaped do better (section 2).

**Read API for other code (society, culture):**

- `Genes.lookDistance(w, a, b)` (0..10000): how different two people look.
- `Genes.kinDistance(w, a, b)` (0..10000): distance on the neutral markers. Parent and child score about 1500, unrelated band members 2500-4000, and separated peoples more.
- `Genes.skin`, `eye`, `hair`, `curl`, `heightCm` and `describe`.
- `Genes.ancestry(w, p, k)`, `Genes.mtName` and `Genes.yName`.
- Band hooks: `Genes.immigrant(w, p, b)`, `Genes.bandFounded(w, newB, parentB)` and `Genes.bandMerged(w, into, from, share)`.

## 2. Germs (`pathogen/`)

**Contacts** (`Contagion`). Before this change, a sick person checked one random person in the world each day. Now each catching case meets its contacts every day:

- everyone in their home
- a few random people in the same place: 6 for airborne diseases, 3 for food and water, 2 for touch. People in bed meet none of these.
- their carer, or their patient if they are a carer, counted twice
- a sexual partner for sexually transmitted infections (`w.partnerOf` can plug in spouses)

The chance per contact is the profile's r0 divided by (typical contacts x days infectious). It is scaled by the strain's spread, and for food-and-water diseases by how dirty the water is.

**Profiles** (`Profiles`). One row per catching disease sets:

- its route
- r0: textbook values, lowered to effective values for small self-limiting skin and eye infections `[tune]`
- the mutation chance on each passing-on
- antigenic drift in the wider world
- how many coat bits immunity tolerates
- protection and waning
- the share of the catalogue's onset rate that is still brought in from outside
- the year the disease first existed in the wider world

The crowd diseases are young and need the wider world to reach that date before anyone can bring them in:

| Disease | First exists |
|---|---|
| Measles | 600 BCE `[src Düx 2020]` |
| Smallpox | 1500 BCE |
| Tuberculosis | 4000 BCE `[src Bos 2014]` |
| Plague | 3000 BCE `[src Rasmussen 2015]` |

A small band catches a crowd disease from outsiders, burns through the people who are not immune, and is then clear again.

**Strains** (`Strains`). A strain has a 32-bit coat, a virulence (1000 = as catalogued) and a spread. When it passes on, a mutation:

- flips one coat bit. It is more often a bit the last host's HLA could see, which is immune escape.
- takes a random step in virulence. Spread follows the square root of virulence (the Anderson-May trade-off).
- leans back toward 1000 for both (`Strains.SETTLE`). Without that a common cold in a big town climbed to five or six times its strength and killed half the babies.

Virulence scales each day's damage, bleeding and blood infection. Hosts in bed meet fewer people and dead hosts meet nobody, so selection settles where it settles. The headless report prints the evolved virulence of each disease.

**Immunity:**

- Lifelong immunity for catalogue `IMMUNE` conditions.
- Memory of up to 8 recovered strains per person. Protection falls as the coat bits drift apart and fades over the profile's waning time.
- Babies under 6 months are protected by their mother's antibodies.
- Protective genes (CCR5, FUT2).
- HLA: zero, one or two of the person's types see the strain. Zero makes the case 30 % worse and longer, two make it milder and shorter `[tune; Carrington 1999 heterozygote advantage]`.

**New diseases** (`Spillover`). Each month every kept animal and every kill is a small chance that a germ jumps to someone who handled it `[tune]`. It takes the shape of a "New respiratory fever", "New bowel fever" or "New pox". Its virulence and spread are drawn from a wide log-normal, so most jumps are mild dead ends, and it is named for its animal ("aurochs pox").

## 3. Medicine (`medicine/`)

**Remedies** (`Herbs`). There are 32 remedies, each with its TRUE effect for each of 12 complaints, from pharmacology and trials where they exist. Some examples:

- Willow bark for pain and fever (salicin).
- Foxglove for dropsy (Withering 1785). Its helpful dose is close to its fatal dose.
- Opium from about 5500 BCE.
- Honey for wounds (Cochrane).
- St John's wort for melancholy (Cochrane).
- Ergot for bleeding after birth.
- Rosehips and pine-needle tea for scurvy (Cartier 1536).
- Salted gruel for the flux: the principle of oral rehydration.
- Placebos: chamomile, mistletoe.
- Poisons: hemlock, monkshood, deadly nightshade, pennyroyal.

Each remedy has a habitat, the months it can be gathered, and a toxicity (organ damage, a small chance of a fatal overdose, miscarriage for some).

**Beliefs** (`Healers`). Nobody can read the true table. `w.herbBelief[p, herb, complaint]` is what p thinks the remedy does, and `w.herbTries` is how often p has seen it tried.

- **Learning by trying.** After each dose the giver, and a patient old enough to judge, update a running average of what they saw: true effect x how plainly it shows, plus luck, plus a hopeful bias, minus visible poisoning. A death on the remedy counts heavily against it. Most illnesses pass anyway, so placebos earn credit too. Real drugs win over many tries, and poisons get dropped.
- **Teaching.** Each month, children learn 3 beliefs from a parent, the healer's apprentice learns 8, and adults sometimes learn 1 from a housemate. Each copy is off by a factor of 0.7..1.05 and up to ±6. Knowledge blurs and dies with the last person who held it. The report counts useful remedies found and lost.
- **The healer.** Each month the adult with the most tested knowledge and nursing practice becomes the healer. They dose up to 8 patients a day and take an apprentice (their own child where possible).
- **Founders** arrive with their people's folk tradition, drawn once per world. Part of it is true and part is wrong. Older people know more of it.

**Care** (`Care`). Every sick person gets a carer: a child's mother, else a housemate (kin first, women first `[src~]`), else the healer. A carer:

- brings water and broth (blood volume back after diarrhoea)
- keeps the patient warm
- turns them (fewer pressure sores)
- cuts the harm of each condition by 10-25 % depending on skill `[guess]`

Carers sit close to the sick, so they catch what the patient has (Ebola, smallpox). A full day at the sickbed (Mind goal "nurse the sick") is only for the gravely ill and small children, at most a tenth of the band, and only while water, fire and food are safe. Without that limit, nursing pulled people off water-carrying and whole bands died of thirst.

**Remedies take effect** through the condition's complaint (`Care.USE_OF`):

- harm cut by the true effect
- pain relief
- anxiety and mood
- worms, scurvy and itch cleared outright now and then

## Switches and checks

- `-Dmeatbox.care=off`: nobody nurses or doses (for comparison runs).
- `-Dmeatbox.hla=off`: HLA does not change how bad a case is.
- `test/meatbox/BiologyTest` (in `test.sh`) checks four things:
  - every child's genes come from its parents
  - kin are closer than strangers
  - memory protects against the same strain but not a far-drifted one
  - contagion and mutation happen, and remedies that work are trusted more than useless ones

## Calibration (8 seeds, 150 years)

| | Before | Now |
|---|---|---|
| Births per 1000 per year | 37.1 | 34.9 |
| Deaths per 1000 per year | 27.6 | 28.0 |
| Extinctions | 0 | 0 |
| Common colds per person per year | | 3.5 |
| Gastroenteritis per person per year | | 1.3 |
| Influenza per person per year | | 0.11 |

- Pneumonia deaths fell by half, because measles and whooping cough do not exist yet at 20,000 BCE.
- Gastroenteritis now kills more per case. Babies catch it from their whole household.
- The population grows more slowly than before and swings more, through epidemics. That is closer to real foragers, whose long-run growth was near zero.
