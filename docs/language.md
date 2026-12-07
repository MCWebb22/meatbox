# Languages

All of it lives in `src/meatbox/lang/`. Each group (our band and every neighbouring band) speaks a made-up language. The languages do not need to make sense, but they are not random letters: each one is a set of conventions drawn at random, and every word, name and sentence follows them. Related groups speak related languages, because a band that splits off takes its speech with it and then drifts.

## What a language is made of

| Part | What is drawn | Following |
|---|---|---|
| Sounds | 10-25 consonants and 3-8 vowels, each picked by how common it is in the world's languages (m, k, j, p, n in nearly all; q, θ in few); some sounds frequent, some rare; long vowels in ~30 % | PHOIBLE (Moran & McCloy 2019), Maddieson 1984 |
| Syllables | may a syllable start with a vowel; may it end in a consonant, and which ones (none, nasals only, a few, any); two-consonant starts (pl, tr, sk); root length; vowel harmony | WALS ch. 12 |
| Word order | SOV 45 %, SVO 42 %, VSO 9 %, VOS 3 %, OVS / OSV ~1 % | Dryer, WALS ch. 81 |
| Orders that go with it | verb-final languages mostly use postpositions and put the owner first; verb-early ones prepositions and the owner after | Greenberg 1963; Dryer 1992 |
| Word building | isolating (particles), agglutinating (stacked affixes) or fusional (endings merge into the stem); suffixes about 3 to 1 over prefixes; plural, "the", object marking and past tense each present or not | WALS ch. 20-26 |
| Names | two words joined ("bright wolf"), one word ("Bear") or name-only roots; girls' names with or without a feminine ending; second name = father's name with an ending, "son of" + father, or none | Alford 1988 |
| Peoples' names | a founder's name with the language's "folk" ending | |
| Spelling | sh / sch / sj / x; ch / tsh / c / tj; y / j / i; long vowels doubled or with h; ASCII only, and no two sounds spelled alike | |

`Lexicon` lists the ~90 meanings every language has a word for: the basic, slow-changing vocabulary used to compare languages (Swadesh list), plus the words names and sentences are built from. Every language also makes affixes (plural, "the", object, possessive, past, feminine, "son of", "daughter of", "folk") and a word for "at".

## How languages descend

At the start every family of naming traditions (`Names.pickTribe`) gets a root language nobody speaks any more, and each group speaks a descendant a few changes down. The first neighbouring band shares our family, so it speaks a cousin of our language; the others speak unrelated ones.

Each year, each group's speech changes with a chance of 1 in 60 (`Speech.CHANGE_YEARS`, `[tune]`). A change makes a new language (`Language.fork`) that differs from its mother in one way:

- **a sound law** (half of changes), applied to every word where it fits, so words stay recognisably related: p, t, k between vowels become b, d, g; k before e and i becomes ch; final short vowels drop; a becomes o; p, t, k become f, th, x; h falls silent and lengthens the vowel; and 12 more. These are the regular, exceptionless changes of historical linguistics (Campbell 2013).
- **a few new words** (3 in 10): coinages, borrowings, taboo replacements.
- **a shift of grammar, naming or spelling** (2 in 10): SOV to SVO, losing or gaining "the" or object marking, a new ending, a new second-name custom, a new way of writing a sound.

Neighbours on the same speech usually pick up the change too (75 % within 25 km, 25 % within 60 km): that is the wave model of change, and it keeps nearby villages talking alike while far ones drift into dialects and then into separate languages. Real basic vocabulary is replaced at ~10-20 % per 1,000 years (Swadesh 1955; Pagel et al. 2007); the clock here runs a few times faster because runs are centuries long.

The report says how far two languages have drifted: the share of basic words that are **cognate** (come down from the same word), and the share that **still sound alike** (cognate and at most half the sounds changed): 80 % or more is a dialect, 55 % or more close kin, less a foreign tongue.

## Names

People are named in their mother tongue: their band's if they came from one, now and then their mother's or father's if that is a different language, otherwise ours as it is today. `w.speaks[p]` keeps the language they were named in, so a name never changes during a life. A child named after a grandparent (3 in 10) gets the grandparent's name as today's speech says it, so old names drift with the sound laws. Bands, prophets, realms and peoples are named in their group's language. The person view shows what a name means ("Schonhe name, meaning 'moon'").

`-Dmeatbox.names=real` brings back the real-world names of the 301 traditions (`people/Names`). Nothing in `lang/` draws from the world's random numbers, and who speaks what (`w.tongue`, below) is set the same way in both modes, so the world runs identically either way: only what things are called changes (checked: the 300-year fixed-seed table is the same in both modes).

## What language changes (`lang/Talk`)

Languages now matter. Everything is hashes and counts, never the world's random numbers; the society code draws as before, only with weights that depend on speech. `-Dmeatbox.lang=off` lets everyone understand everyone and stops loanwords and shifts, for comparison.

1. **Intelligibility** between two languages, 0..100, comes from the share of basic words still cognate and alike (`Language.shared`): 90 %+ shared is understood fully, 80 % about three quarters, 55 % a fifth, unrelated tongues not at all; a different word order costs 10 more (Gooskens 2007: word distance best predicts mutual intelligibility).
2. **Mother tongue and second language** for every person (`w.tongue`, `w.tongue2`, `w.fluent2`). Our children speak ours. A child of an incomer mother also speaks hers, better the worse she speaks ours (De Houwer 2007); a third generation keeps half of that, and a heritage tongue with no native speaker left among us fades by 5 points a year (Fishman 1966; Alba et al. 2002). Incomers arrive knowing a little of ours (more after much contact) and learn it each year: young children fast and then it becomes their first tongue, teens slower, adults 7 points a year and never above 88 (Johnson & Newport 1989; Hartshorne et al. 2018).
3. **Go-betweens**: our people who speak both a band's tongue and ours at 65+. How well we can talk with a band (`Talk.bridge`) is the better of the languages' closeness and 62 + 8 per go-between (most 95).
4. **Marriage**: a band's weight as a marriage partner (also for families joining and trade) is 20 % + 80 % x bridge. Within the camp, people who share no tongue rarely choose each other as spouses (`Bonds.appeal`).
5. **Trade**: a party that cannot bargain carries home 40 % + 60 % x bridge of the loads; the go-between who makes the deal gains standing, and the log says who spoke for us or that it was done by signs.
6. **Trust and foreignness**: a tongue we cannot follow adds up to 2,000 to how foreign a group seems (`War.feel`, weighted by suspicion of strangers, and how mercilessly a camp is overrun); people who share no tongue rarely become friends (`Ties.meet`, up to -8 a meeting) (Kinzler et al. 2007).
7. **Faith** crosses between groups at 20 % + 80 % x their intelligibility: preaching needs words.
8. **Loanwords**: marriages, newcomers, trade and the incomers living with us build up contact with a band (halving each year). Each year contact can make our language take 1-3 words from theirs, or theirs from ours (twice as likely toward an overlord), words for chiefs, gods, crops, animals and weapons first, body and kin words seldom (Haspelmath & Tadmor 2009). A loan is said with the borrower's own sounds and syllables and counts as cognate with its source, so contact pulls languages closer.
9. **Language shift**: a band paying tribute to a group twice its size or more gives up its tongue for its overlord's (2.5 % a year), keeping a few old words as a substrate (Thomason & Kaufman 1988).

Speech now spreads between groups by `Bands.distKm`, so it follows the land once bands sit on a real map.

## Where it shows

- `--headless`: a **LANGUAGES** block after the society report: our language's grammar, sounds, syllable shape, ten basic words, a sample sentence with a word-by-word gloss, sample names, every change our speech went through with its year (loanwords with the word they came from), how many of us speak two languages, loanword counts, how well we understand each band and how many go-betweens we have with it; then the same for every other language spoken by a living band, with how related it is to ours.
- The person view: a **Speaks** line ("Schonhe (mother tongue), Kitjsoe (fair)").
- The window: the **Peoples, speech** row.

## Villages split first

Without leaders a village splits at ~150-300 people (Bandy 2004; Kosse 1990); more food per hectare lets it run a little bigger, and each step of rank (headman, chief) lets one leader settle more quarrels, so ranked villages and chiefs' towns hold 400-1,000 (Johnson 1982, scalar stress; Carneiro 1967). `Bands.splitSize` sets this for us and for every band; farming daughters settle 5-15 km away. Over 8 seeds x 400 years our village now peaks at 210-250 people and splits 2-4 times (before: 570-750 and 0-2 splits).

## Known limits

- Bands are head counts, so their own bilinguals are not simulated; only ours are people.
- Each person knows at most two languages, and band-to-band borrowing (with neither of them us) is not modelled.
- We never shift to another group's tongue ourselves, even as a small tributary; only bands do.
- Teaching (knowledge) does not yet need a shared tongue. No writing.
- Sentences come from one template (someone did something to something somewhere); there is no meaning behind them.
