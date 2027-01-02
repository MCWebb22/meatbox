# The land: hills, rivers, soil, woods and moving camp

Code: `src/meatbox/land/` — `Terrain`, `Soil`, `Trees`, `Camp`, `Region` (and the
changes they make in `Food`, `Farming`, `Climate`). Numbers: the LAND section
of `core/Config.java`.

The local map is still 64 x 24 tiles of 500 m (32 x 12 km). What changed is that the
tiles are no longer all the same flat forest with one river drawn past the camp.
Around it lies a 320 km regional map where the neighbouring bands live (see
*The region* below).

## Terrain (made once, `Terrain.generate`)

The land has its own random numbers (`w.landRng`, from the world seed), so the
people's draws do not depend on how the land was made.

| Step | What happens |
|---|---|
| height | four layers of smooth random bumps (8, 4, 2 and 1 km across) and a tilt, 60 to 320 m (`BASE_M`, `RELIEF_M`) |
| water | rain runs downhill to the map's edge. Hollows are filled first (priority flood); the deepest (`LAKE_M`, at most `LAKE_PCT` of the map) hold lakes. The `RIVER_PCT` tiles with the most land draining through them (`w.flow`) are river. Every tile knows which way its water runs (`w.downhill`). |
| ground | each land tile is floodplain, marsh, lowland, hillside, upland or crag (`w.ground`, `Terrain.G_`) |
| soil | fertility by ground kind (`SOIL_PCT`: floodplain best, crag worst), +-15 % a tile |
| forest | which tiles start wooded (`FOREST_PCT` by ground, then clumped), and the wood old forest there would carry (`w.woodCap`) |
| warmth | 0.65 C colder per 100 m up (`LAPSE`), counted from the first camp, so the camp's weather is unchanged and a camp moved up a hill is colder |

The first camp is the best site on the map (see Camp below): dry land beside a
river or lake.

## Rain and growth (`Soil.year`, `Soil.growth`)

Each 1 January the year's rain (`w.rain`, % of normal) wobbles around 100, with
dry and wet runs (`RAIN_KEEP`, `RAIN_SD`). Every tile's wild growth that year
(`w.growQ`, % of `FORAGE_YIELD`) is its warmth (growing degree days at its
height) x its soil x its water: dry hilltops suffer in a dry year, marsh in a
very wet one. A year with 125 % rain floods the floodplain. `growNorm` scales
the whole map so the average land grows what `FORAGE_YIELD` says, so the food
balance tuned in v0.2-v0.6 still holds on average.

## Soil (`Soil`)

- **Cropping wears it out.** Each harvest scales the grain by the fields' soil
  and takes `FIELD_DRAIN_PCT` (12 %) of what each field has above a floor of
  35 % of its best. An unmanured field's yield halves in about six years. Dung
  from the herds (a cow-sized animal a hectare holds it level), three-field
  rotation (half the loss) and synthetic fertiliser (a fifth) slow that.
- **Fields shift.** Farming opens the best ground within 3 km (soil, less for
  the walk, less again under trees). Woodland is slashed and burnt: some wood
  comes home, the ash feeds the soil. Each winter a field under 60 % of what
  its ground can hold is left to fallow when better ground is near.
- **Rest brings it back**: every tile not under crop regains 5-10 % of its gap
  a year (grass slowest, old forest fastest), so bush fallow takes 15-20 years.
- **Erosion**: fields on hillside, upland or crag lose 2 % of their best soil a
  year for good (4 % once ploughs turn the soil).
- **Silt**: the floodplain gains 2 % a year, 6 % in a flood year.

## Woods (`Trees`)

Every tile has standing wood in loads (~40 kg, a head-load). Old forest carries
up to 75,000 loads a tile (25 ha x ~120 t/ha). Stands grow every month, fastest
half-stocked (~3-5 t/ha/yr), scaled by warmth and soil: seed to mature (60 %)
takes ~30 years. The tile's state (seedlings, saplings, young wood, trees)
follows its wood.

People cut firewood from the nearest young or mature stand. The woods near the
camp thin first and regrow while people cut further out. Cut below 15 % a stand
is cleared; most stumps resprout as **coppice**, which regrows from its roots
to poles in about ten years. Once the tribe has polished stone axes and the
wood within 5 km of camp would last under 20 years, it **manages its woods**:
cutters stop at 30 % and every stool is kept, the way hazel was coppiced from
the Neolithic.

## Carrying home and moving camp (`Camp`)

- **Carrying.** A forager's haul comes home whole within 2 km of camp; beyond
  that it loses 5 % a tile, down to 30 % (a day mostly spent walking). Wood is
  heavier: whole within 1 km, then 12 % less a tile, down to 20 %. Hides and
  bone still count in full.
- **Judging a site.** Food standing within 5 km (plus a quarter of a year's
  growth), weighted by how much would get home; times the share of five years'
  firewood within reach; 5 % less for each degree colder. It must have a river
  or lake beside it.
- **Moving.** Monthly, after 90 days in one place: if the best site beats this
  one by 35 % (a band in tents), up to 85 % (a band in heavy huts), or 150 % (a
  village with fields), the band moves. Tents and light huts go with it; bigger
  buildings, wells and workshops are left; orchards go wild; fields too far
  from the new camp are left to fallow. People walk there over the next days.

## For maps (read only)

Nothing here changes the world, so a view can call it freely.

| Call | Gives |
|---|---|
| `w.ground[i]`, `Terrain.G_NAME` | river, lake, marsh, floodplain, lowland, hillside, upland, crag |
| `w.elev[i]`, `Terrain.elevAt(w, mx, my)` | height in metres; smooth between tile centres at any metre |
| `w.downhill[i]`, `w.flow[i]`, `Terrain.riverWidth(w, i)` | which way water runs (`DIR_DX`/`DIR_DY` index), how much land drains through, river width in metres |
| `Terrain.woodPct`, `Terrain.soilPct`, `Terrain.describe` | wood vs old forest, soil vs good lowland, a one-line description |
| `Terrain.cell(w, mx, my)` | what is on one spot, at metre `(mx, my)` from the north-west corner: `C_GRASS`, `C_TREE`, `C_POLE`, `C_SAPLING`, `C_STUMP`, `C_SHRUB`, `C_WATER`, `C_REED`, `C_MUD`, `C_ROCK`, `C_CROP`, `C_FRUIT_TREE`, `C_BARE` (`C_NAME`) |
| `w.homeX`, `w.homeY`, `Places.camp(w)` | where the camp is now |

`cell` is fixed for a world: the tile sets the mix (how wooded, wet, rocky), a
hash of the seed and the spot picks which, with clumping at ~8 m so trees and
reeds come in groups. A river runs through its tile as a band of its width from
where the water comes in to where it leaves, with reeds and mud on its banks.
So a camp map at 1-2 m a character can be drawn around `(homeX * 500 + 250,
homeY * 500 + 250)` and match the 500 m tiles.

## The region: 320 x 320 km around the camp (`Region`)

The local map is 32 x 12 km: enough for one band's camp, fields and woods, far
too small for peoples, migration or farming spreading at ~1 km a year. So the
world also has a coarse **regional map**, 80 x 80 cells of 4 km, with the local
map at its centre (`w.region`). Coordinates are km from the first camp (x east,
y south), the same as the bands' `w.bandX` / `w.bandY`.

| Step | What happens |
|---|---|
| height | smooth bumps 160 to 8 km across, a mountain range in ~60 % of worlds, a tilt. Heights by rank to a usual spread of land: half under 200 m, three quarters under 500 m, mountains (1,400 m+) in the top few % |
| sea | in ~55 % of worlds the low side of the map is sea (10-35 % of it), joined to the map's edge. Nothing within 30 km of the first camp is sea |
| the local map | cells under it take its mean heights and its ground kinds (and its river); land within ~50 km blends toward its height, so the two maps agree |
| water | priority flood from the sea and the edge, as `Terrain`: lakes in hollows 20 m+ deep (at most 3 % of the land), flow, the biggest 7 % of flows are rivers |
| ground | sea, lake, marsh, floodplain, lowland, hills, upland, mountains (`R_NAME`) |
| living | foragers per 100 km2 by ground (marsh and floodplain 18, lowland 10, hills 6, upland 3, mountains 1), +10 by a river, +12 on a shore; 5 % less a degree colder [Binford 2001; Kelly 2013]. Farming suitability: floodplain 130 %, lowland 100 %, hills 60 %, upland 25 %, mountains 0, 8 % less a degree colder. Warmth: 0.65 C colder per 100 m up, 0.6 C cooler per 100 km north |

What it changes:

- **Where bands live.** Founding bands start at the best of 8 spots 15-45 km
  away; daughter bands at the best of 6 spots 12-32 km off (5-15 km for
  farmers). Never on sea or a lake.
- **What a band's land feeds** (`Region.carry`): every cell within 10 km (~300
  km2, a forager band's range), its foragers per km2, times the band's own food
  know-how: a band that farms gets 1.5x from ground that takes crops. Less where
  other groups' ranges overlap (as before).
- **Moving.** Hungry bands move 10 or 20 km to the land that would feed them
  best; foraging bands also drift to land at least 25 % richer.
- **Walking distance.** `Bands.distKm` is now the walk over the land
  (`Region.travelKm`): a km of hills counts 1.3, marsh 1.6, upland 1.7,
  mountains 3.5, lake 2.5, sea 4, a river crossing +0.2. Marriage, trade,
  raids, war, culture and know-how all use it, so mountains and water now
  separate peoples.
- **Know-how between bands** falls off with that distance: full rate within 30
  km, nothing past the reach of travel. Foragers take up farming from
  neighbours at a tenth of the usual rate (Zvelebil's "availability phase").

### The farming frontier

Only the bands near us (up to 64) are followed as groups; the rest of the
region's people are a share per cell: what part of them farm
(`region.farmShare`). Once anyone farms, each year farmers grow where crops grow
(3 % a year on good land, logistic) and spread to the next cells (diffusion,
D = 4.0 km2 a year, none across water): the wave of advance of Fisher and
Skellam, as Ammerman & Cavalli-Sforza (1971, 1984) used it for the Neolithic.
On open lowland that gives 2 x sqrt(rD) = 0.7 km a year, and about 1.1 with the
daughter villages that settle ahead of it; it slows on hills and
stops at mountains. When the frontier reaches a foraging band (farmers are half
the people of its cell), the band takes up farming.

`Region.frontierKmYr` measures it the way dates against distance do: how far
the farthest farmers' land lies from where farming began, fitted against the
year while it is 30-140 km out. `RegionTest` gives one band farming on six
seeds and checks 0.4-2 km a year on each and 0.6-1.4 on average (Pinhasi et al.
2005: 0.6-1.3). It measured 0.83-1.39, mean 1.12.

### Seeing it

    java -cp out meatbox.Main --region 300                 the map as text after 300 years, with the bands
    java -cp out meatbox.Main --region-snapshot 300 r.png   the same as a picture (ui/RegionView)

The headless report ends its land section with the region's make-up, about how
many people it feeds and how many farm, and how fast farming spread.

### Not in the region yet

Ice Age sea levels and ice sheets (the climate thread's `Climate.seaLevelM` can
flood cells later), bands' own people walking the regional map body by body,
roads, boats making water a highway rather than a barrier, and more than 64
followed bands.

## Not in yet

Seasonal rounds (moving between a summer and a winter camp on purpose), soil
types beyond fertility (sand, clay, peat), irrigation and drainage changing the
water, terraces, and timber as a separate product from firewood.
