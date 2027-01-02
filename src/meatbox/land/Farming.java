package meatbox.land;

import meatbox.build.Gathering;
import meatbox.build.Research;
import meatbox.core.World;
import meatbox.tech.Animals;
import meatbox.tech.Animals.Animal;
import meatbox.tech.Crops;
import meatbox.tech.Crops.Crop;
import meatbox.tech.Techs;

import java.util.List;

import static meatbox.core.Config.*;
import static meatbox.tech.Materials.*;

/**
 * =============================================================================
 *  FARMING  -  fields of grain near the camp, and herds of kept animals
 * =============================================================================
 *  Nothing happens until the tribe knows "farming" (fields) or an animal's
 *  domestication date (herds). Then:
 *
 *  FIELDS (T_FIELD tiles, 25 ha each)
 *    1 Jan   plan: enough field for FIELD_HA_PER_PERSON each. The best ground
 *            within FIELD_RADIUS (soil, less for walking and for trees to
 *            clear) is opened; woodland is slashed and burnt. Fields worn out
 *            by cropping (land/Soil) are left to fallow when better ground is
 *            near; spare fields and fields a camp move left behind go too.
 *    spring to harvest   farm work (goal G_FARM) builds up w.fieldWork: each
 *            WORK_DAYS_HA person-days crops one hectare.
 *    HARVEST_DAY   every cropped hectare gives the kcal of this year's
 *            rotation (tech/Crops: the three best staples that exist and
 *            ripen here, and the best pulse, averaged) x the tribe's farming
 *            technology (Techs.FX_FORAGE / 150) x this year's harvest luck,
 *            into the store, and straw and dung for the fire (STRAW_LOADS_HA
 *            a hectare). Then the work starts again at 0.
 *
 *  BESIDE THE FIELDS (each needs a crop that exists and ripens here; tech/Crops)
 *    kitchen garden  GARDEN_HA100 a person, by the houses (no tile). Worked
 *            first, at GARDEN_WORK_X times a field's work a hectare. On
 *            HARVEST_DAY it gives the average kcal of Crops.garden() (cabbage,
 *            onions, leeks, beets...), with herbs beside them.
 *    fibre plot  FIBRE_HA100 a person in the fields: flax, later hemp. Gives
 *            kg / FIBRE_KG_LOAD loads to the fibre stock (worked after the grain).
 *    trade plot  GOODS_HA100 a person: the best dye, oil and medicine crop.
 *            Loads go to w.goods, which the neighbours take in trade first.
 *    orchards  ORCHARD_HA100 a person on T_ORCHARD tiles. Trees are planted in
 *            winter (farm work outside the growing season, once the herds are
 *            minded): ORCHARD_PLANT_DAYS person-days a hectare. They bear after
 *            ORCHARD_YEARS; on ORCHARD_DAY each bearing hectare gives the
 *            average kcal of Crops.orchard() x the year's luck.
 *
 *  HERDS (w.herd, by Animals id, in hundredths of a head)
 *    Each month: a species whose date has come starts with HERD_START head.
 *    A herd grows at its catalogue r toward perPerson x people, less when
 *    nobody tends it (farm work outside the growing season goes to herding);
 *    head over the target are slaughtered: meat to the store, hides and bone
 *    to the stocks. After "dairy", milkers give milk.
 *
 *  The grain yield is scaled by the fields' soil (land/Soil.harvest).
 *
 *  No random numbers here.
 */
public final class Farming {
    private Farming() {}

    public static final int FIELD_HA = 25;             // one tile is 0.25 km2

    /** Farming known, and something to sow (a crop that exists and ripens here). */
    public static boolean farms(World w) {
        if (farmingId < 0) farmingId = Techs.get("farming").id;
        return w.known[farmingId] && Crops.kcalHa(Research.year(w)) > 0;
    }
    static int farmingId = -1, dairyId = -1;   // tech ids, resolved on first use (the catalogue is fixed)

    /** What the fields grow this year. */
    public static List<Crop> rotation(World w) { return Crops.rotation(Research.year(w)); }

    /** Field yield multiplier, %: farming = 100; ploughs, rotation, fertiliser raise it. */
    public static int techPct(World w) { return Math.max(100, w.fx[Techs.FX_FORAGE] * 100 / 150); }

    /** Is today in the growing season (fields need work)? */
    public static boolean season(World w) {
        int d = w.day % 365;
        return d >= SOW_DAY && d < HARVEST_DAY;
    }

    /** Hectares the tribe wants under crop this year. */
    public static int wantHa(World w) {
        if (!farms(w)) return 0;
        int ha = w.popCount * FIELD_HA_PER_PERSON / 10;
        if (!meatbox.hardship.Hardship.OFF) return meatbox.hardship.Hardship.sow(w, ha);
        long days = w.food / Math.max(1, (long) w.popCount * RATION);
        if (days <= 365) return ha;                                     // a year in store: sow less,
        return (int) (ha * Math.max(25, 100 - (days - 365) * 75 / 365) / 100);   // down to a quarter at two years
    }

    /** Hundredths of a hectare of kitchen garden, fibre and trade plots wanted (0 when nothing to grow). */
    public static int gardenHa100(World w) { return farms(w) && !Crops.garden(Research.year(w)).isEmpty() ? w.popCount * GARDEN_HA100 : 0; }
    /**
     * Hundredths of a hectare of fibre crops (flax, hemp) wanted: 0 before farming or when none grows yet.
     */
    public static int fibreHa100(World w) { return farms(w) && !Crops.fibre(Research.year(w)).isEmpty() ? w.popCount * FIBRE_HA100 : 0; }
    /**
     * Hundredths of a hectare of trade crops (dyes, drugs) wanted: 0 before farming or when none grows yet.
     */
    public static int goodsHa100(World w) { return farms(w) && !Crops.goods(Research.year(w)).isEmpty() ? w.popCount * GOODS_HA100 : 0; }

    /** Tenths of person-days the season's ground needs: garden, then grain, fibre and trade plots. */
    public static long workWanted(World w) {
        long grain = (long) Math.min(wantHa(w) * 100L, Math.max(0, w.fields * FIELD_HA * 100L - fibreHa100(w) - goodsHa100(w)));
        long ha100 = (long) gardenHa100(w) * GARDEN_WORK_X + grain + fibreHa100(w) + goodsHa100(w);
        return ha100 * WORK_DAYS_HA * 10 / 100;
    }

    /** What this season's work has covered so far, hundredths of a hectare: {garden, grain, fibre, goods}. */
    public static long[] worked(World w) {
        long left = w.fieldWork * 100 / (WORK_DAYS_HA * 10L);        // hundredths of a field-hectare's work
        long garden = Math.min(gardenHa100(w), left / GARDEN_WORK_X); left -= garden * GARDEN_WORK_X;
        long fibre = fibreHa100(w), goods = goodsHa100(w);
        long grain = Math.min(left, Math.max(0, (long) w.fields * FIELD_HA * 100 - fibre - goods)); left -= grain;
        fibre = Math.min(fibre, left); left -= fibre;
        goods = Math.min(goods, left);
        return new long[] {garden, grain, fibre, goods};
    }

    /** Hectares of grain cropped so far this season. */
    public static int croppedHa(World w) { return (int) (worked(w)[1] / 100); }

    // =====================================================================================
    //  DAILY
    // =====================================================================================
    public static void day(World w) {
        int d = w.day % 365;
        if (d == 0) { planFields(w); ageOrchards(w); }
        if (d == HARVEST_DAY) harvest(w);
        if (d == ORCHARD_DAY) pickOrchards(w);
        if (w.day % 30 == 20) { long h0 = w.herdKcal; herds(w); meatbox.household.Estate.herds(w, w.herdKcal - h0); }
    }

    /** One person-day of farm work (work = work capacity 0..10000). */
    public static void work(World w, int work) {
        int tenths = Math.max(1, (int) ((10L * work * w.outdoorPct / 100 + meatbox.core.Config.HP_MAX / 2) / meatbox.core.Config.HP_MAX));
        long dueSoFar = herdNeed(w) * ((w.day - 20) % 30 + 1) / 30;       // herding keeps pace through the month
        if (w.herdWork < dueSoFar) w.herdWork += tenths;
        else if (season(w)) w.fieldWork += (long) tenths * Math.max(100, w.fx[Techs.FX_FARMWORK]) / 100;   // oxen, horses, machines
        else if (orchardWanted(w) > 0) plant(w, tenths);
        else w.herdWork += tenths;
    }

    /** The farm urge (0..255): field work in season while there is ground to crop; herding otherwise. */
    public static int urge(World w) {
        int herd = w.herdWork < herdNeed(w) * ((w.day - 20) % 30 + 1) / 30 ? 90 : 0;
        if (!farms(w)) return herd;                                     // no fields or orchards wanted: the rest is 0
        if (!season(w)) return orchardWanted(w) > 0 ? Math.max(herd, 60) : herd;   // winter: plant trees
        long want = workWanted(w);
        if (want == 0 || w.fieldWork >= want) return herd;
        return Math.max(herd, (int) (60 + 140 * (want - w.fieldWork) / want));
    }

    // =====================================================================================
    //  FIELDS
    // =====================================================================================
    static void planFields(World w) {
        int want = (wantHa(w) + (fibreHa100(w) + goodsHa100(w)) / 100 + FIELD_HA - 1) / FIELD_HA;
        // worn fields (Soil) and fields left far behind by a camp move go back to grass,
        // when there is better ground to open instead
        for (int i = 0; i < MAP_SIZE; i++) {
            if (w.map[i] != T_FIELD) continue;
            boolean far = dist(w, i) > FIELD_RADIUS;
            boolean worn = w.soil[i] * 100 < w.soilMax[i] * SOIL_REST_PCT;
            if (!far && !(worn && fieldScore(w, bestNew(w)) > fieldScore(w, i) * 3 / 2)) continue;
            w.map[i] = T_GRASS;
            w.fields--;
            w.fieldsRested++;
            w.treesMoved = true;
        }
        while (w.fields < want) {
            int t = bestNew(w);
            if (t < 0) break;
            open(w, t, T_FIELD);
            w.fields++;
        }
        while (w.fields > want + 1) {                                 // fallow the worst
            int t = worstField(w);
            if (t < 0) break;
            w.map[t] = T_GRASS;
            w.fields--;
            w.treesMoved = true;
        }
    }

    /** Tiles from the camp to tile i (chessboard distance: diagonal steps count as one). */
    static int dist(World w, int i) {
        return Math.max(Math.abs((i & (MAP_W - 1)) - w.homeX), Math.abs((i >>> 6) - w.homeY));
    }

    /** How good tile i is to crop: its soil, less for every tile of walking, less again under trees to clear. */
    static int fieldScore(World w, int i) {
        if (i < 0) return 0;
        int s = w.soil[i] * (100 - 6 * dist(w, i)) / 100;
        int t = w.map[i];
        if (t >= T_SAPLING && t <= T_TREE) s -= SOIL_FULL / 6;               // a winter's felling and burning first
        return s;
    }

    /**
     * The best tile within FIELD_RADIUS of camp to open: open ground or
     * woodland on dry land that is not a crag. Woodland is slashed and burnt:
     * some of the wood comes home as fuel, the ash feeds the soil.
     */
    static int bestNew(World w) {
        int best = -1, bs = 0;
        for (int i = 0; i < MAP_SIZE; i++) {
            int t = w.map[i], g = w.ground[i];
            if (t == T_WATER || t == T_FIELD || t == T_ORCHARD) continue;
            if (g <= Terrain.G_MARSH || g == Terrain.G_CRAG) continue;
            if (i == w.homeY * MAP_W + w.homeX) continue;                    // not on the camp itself
            if (dist(w, i) > FIELD_RADIUS) continue;
            int s = fieldScore(w, i);
            if (s > bs) { bs = s; best = i; }
        }
        return best;
    }

    /** The field tile with the worst soil, or -1 if there are no fields (the first to go back to grass). */
    static int worstField(World w) {
        int worst = -1, ws = Integer.MAX_VALUE;
        for (int i = 0; i < MAP_SIZE; i++) {
            if (w.map[i] != T_FIELD) continue;
            int s = fieldScore(w, i);
            if (s < ws) { ws = s; worst = i; }
        }
        return worst;
    }

    /** Clear tile t for a field or orchard. */
    static void open(World w, int t, byte as) {
        if (w.woodStock[t] > 0) {
            int fuel = Math.min(w.woodStock[t] / 10, 500);                   // what is worth carrying; the rest is burnt where it fell
            w.wood += fuel;
            w.soil[t] = (char) Math.min(w.soilMax[t], w.soil[t] + SOIL_FULL * ASH_PCT / 100);
            if (w.map[t] >= T_SAPLING && w.map[t] <= T_TREE) w.fieldsCleared++;
        }
        w.woodStock[t] = 0;
        w.stools[t] = false;
        w.map[t] = as;
        w.forage[t] = 0;
        w.treesMoved = true;                                          // maps: one less place to forage
    }

    /**
     * End of the growing season: turns the season's work (worked()) into food, garden first, then grain, fibre and
     * trade crops, scaled by harvest luck and the climate; adds it to the store, the diet sources and each hearth.
     */
    static void harvest(World w) {
        long[] done = worked(w);
        int year = Research.year(w);
        // the kitchen garden
        long gk = done[0] * Crops.avgKcalHa(Crops.garden(year)) / 100 * w.harvestPct / 100 * w.cropClim / 100;
        w.food += gk; meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_GARDEN, gk); w.gathered += gk; w.gardenKcal += gk; w.lastGardenKcal = gk;
        meatbox.household.Estate.garden(w, gk);                     // each hearth's own garden
        // fibre and trade crops
        int fibre = (int) (done[2] * Crops.avgKgHa(Crops.fibre(year)) / 100 * w.harvestPct / 100 * w.cropClim / 100 / FIBRE_KG_LOAD);
        w.mat[S_FIBRE] = Math.min(Gathering.stockCap(w) + w.needMat[S_FIBRE], w.mat[S_FIBRE] + fibre);
        w.fibreGrown += fibre;
        int goods = (int) (done[3] * Crops.avgKgHa(Crops.goods(year)) / 100 * w.harvestPct / 100 * w.cropClim / 100 / GOODS_KG_LOAD);
        w.goods = Math.min(Gathering.stockCap(w), w.goods + goods);
        w.goodsGrown += goods;
        // the grain
        int ha = (int) (done[1] / 100);
        int soilPct = Soil.harvest(w);                                // worn fields give less, and wear further
        long kcal = (long) ha * Crops.kcalHa(Research.year(w)) * techPct(w) / 100 * w.harvestPct / 100 * w.cropClim / 100 * soilPct / 100;
        kcal = kcal * (100 - meatbox.wild.Beasts.crops(w)) / 100;     // deer and boar in the corn
        kcal = Math.max(0, kcal - meatbox.hardship.Hardship.seed(w, ha));   // next year's seed is kept back
        meatbox.hardship.Hardship.harvested(w, ha, kcal, w.harvestPct);
        kcal -= meatbox.law.Laws.levy(w, kcal);                       // the common granary's tenth, where that is the law
        w.food += kcal;
        meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_GRAIN, kcal);
        w.gathered += kcal;
        w.harvested += kcal;
        meatbox.household.Estate.harvest(w, kcal);                  // to the landowners, and the workers' share
        w.wood += ha * STRAW_LOADS_HA;                              // straw, chaff and dung cakes burn too
        w.lastHarvestHa = ha;
        w.lastHarvest = kcal;
        if (kcal > 0) w.log("harvest: " + ha + " ha of " + Crops.names(rotation(w)) + ", " + kcal / 1_000_000 + "M kcal"
                + (gk > 0 ? "; garden " + gk / 1_000_000 + "M kcal" : "") + (fibre > 0 ? "; " + fibre + " loads of " + Crops.fibre(year).get(0).name() : "")
                + (goods > 0 ? "; " + goods + " loads to trade" : ""));
        w.fieldWork = 0;
    }

    // =====================================================================================
    //  ORCHARDS
    // =====================================================================================
    /** Hectares of orchard planted (bearing and young). */
    public static int orchardTotal(World w) {
        int n = w.orchardHa;
        for (int h : w.orchardYoung) n += h;
        return n;
    }

    /** Hectares of orchard still to plant (0 before farming or with no fruit tree that grows here). */
    public static int orchardWanted(World w) {
        if (!farms(w) || Crops.orchard(Research.year(w)).isEmpty()) return 0;
        return Math.max(0, w.popCount * ORCHARD_HA100 / 100 - orchardTotal(w));
    }

    /** A winter day's planting. Each ORCHARD_PLANT_DAYS person-days sets a hectare of trees. */
    static void plant(World w, int tenths) {
        w.orchardWork += tenths;
        if (w.orchardWork < ORCHARD_PLANT_DAYS * 10L) return;
        w.orchardWork = 0;
        if (orchardTotal(w) >= w.orchardTiles * FIELD_HA) {            // a new tile for the trees
            int t = bestNew(w);
            if (t < 0) return;
            open(w, t, T_ORCHARD);
            w.orchardTiles++;
        }
        w.orchardYoung[0]++;
    }

    /** 1 Jan: every planting is a year older; the oldest start to bear. */
    static void ageOrchards(World w) {
        int n = w.orchardYoung.length;
        w.orchardHa += w.orchardYoung[n - 1];
        System.arraycopy(w.orchardYoung, 0, w.orchardYoung, 1, n - 1);
        w.orchardYoung[0] = 0;
    }

    /** Autumn: picks the grown orchards (young trees bear nothing yet) into the store and the hearths. */
    static void pickOrchards(World w) {
        if (w.orchardHa == 0) return;
        List<Crop> trees = Crops.orchard(Research.year(w));
        long kcal = (long) w.orchardHa * Crops.avgKcalHa(trees) * w.harvestPct / 100 * w.cropClim / 100;
        w.food += kcal; meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_FRUIT, kcal); w.gathered += kcal; w.orchardKcal += kcal; w.lastOrchardKcal = kcal;
        meatbox.household.Estate.harvest(w, kcal);
        if (kcal > 0) w.log("orchards: " + w.orchardHa + " ha of " + Crops.names(trees) + ", " + kcal / 1_000_000 + "M kcal");
    }

    // =====================================================================================
    //  HERDS
    // =====================================================================================
    public static int herdHead(World w) {
        int n = 0;
        for (int h : w.herd) n += h;
        return n / 100;
    }

    /** Tenths of person-days of herding a month: one herder per HEAD_PER_HERDER sheep-sized (50 kg) animals. */
    public static long herdNeed(World w) {
        if (w.herdNeedCache >= 0) return w.herdNeedCache;     // herds change only in herds(), monthly
        return w.herdNeedCache = herdNeedNow(w);
    }

    /** Herding work a month needs, tenths of person-days: every kept animal counted in sheep of 50 kg. */
    static long herdNeedNow(World w) {
        double sheep = 0;
        for (Animal a : Animals.ALL) if (w.herd[a.id] > 0) sheep += w.herd[a.id] / 100.0 * a.kg / 50;
        return (long) (sheep * 10 * 30 / HEAD_PER_HERDER);
    }

    /**
     * Monthly: herds grow by how well they were tended (herdWork against herdNeed) and lose head when neglected;
     * animals above the target per person are slaughtered for meat, hides and bone, and milk comes in once
     * dairying is known. The first few head of a newly kept kind arrive by capture or trade.
     */
    static void herds(World w) {
        int year = Research.year(w);
        long need = herdNeed(w);
        int care = need == 0 ? 100 : (int) Math.min(100, w.herdWork * 100 / need);   // % tended this month
        w.herdWork = 0;
        if (dairyId < 0) dairyId = Techs.get("dairy").id;
        boolean dairy = w.known[dairyId];
        for (Animal a : Animals.ALL) {
            if (!a.keptIn(year) || a.perPerson <= 0 || a.diet == Animals.CARNIVORE) continue;   // dogs and cats are not eaten
            int i = a.id, n = w.herd[i];                                // hundredths of a head
            if (n == 0) { w.herd[i] = HERD_START * 100; w.herdNeedCache = -1; continue; }    // the first few, caught or traded
            int target = (int) (a.perPerson * w.popCount) * 100;
            double born = n * a.r / 12 * care / 100;
            double lost = n * (100 - care) / 100.0 * HERD_LOSS_PCT / 100;
            n = (int) (n + born - lost);
            int slaughter = Math.max(0, n - Math.max(HERD_START * 100, target)) / 100;   // whole animals
            n -= slaughter * 100;
            w.herd[i] = Math.max(0, n);
            w.herdNeedCache = -1;
            if (slaughter > 0) {
                long kcal = (long) (a.kg * slaughter * MEAT_PCT / 100 * KCAL_PER_KG);
                w.food += kcal; meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_HERD, kcal); w.gathered += kcal; w.herdKcal += kcal;
                if (a.kg >= HIDE_MIN_KG) w.mat[S_HIDE] = Math.min(Gathering.stockCap(w) + w.needMat[S_HIDE], w.mat[S_HIDE] + slaughter);
                w.mat[S_BONE] = Math.min(Gathering.stockCap(w) + w.needMat[S_BONE], w.mat[S_BONE] + (int) (a.kg * slaughter / BONE_KG));
            }
            if (dairy && a.milk > 0) {                                   // half are milking females
                long milk = (long) (w.herd[i] / 200 * a.milk * 30 * care / 100) * meatbox.hardship.Hardship.milk(w) / 100;
                w.food += milk; meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_MILK, milk); w.gathered += milk; w.herdKcal += milk;
            }
        }
    }
}
