# The land: hills, rivers, soil, woods and moving camp

Code: `src/meatbox/land/` — `Terrain`, `Soil`, `Trees`, `Camp` (and the
changes they make in `Food`, `Farming`, `Climate`). Numbers: the LAND section
of `core/Config.java`.

The map is still 64 x 24 tiles of 500 m (32 x 12 km). What changed is that the
tiles are no longer all the same flat forest with one river drawn past the camp.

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

## Not in yet

Seasonal rounds (moving between a summer and a winter camp on purpose), soil
types beyond fertility (sand, clay, peat), irrigation and drainage changing the
water, terraces, timber as a separate product from firewood, and a map edge
that is not the end of the world.
