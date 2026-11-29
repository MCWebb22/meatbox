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
 *    1 Jan   plan: enough field for FIELD_HA_PER_PERSON each. The open tile
 *            nearest the camp is cleared into a field; spare fields go back
 *            to grass (fallow).
 *    spring to harvest   farm work (goal G_FARM) builds up w.fieldWork: each
 *            WORK_DAYS_HA person-days crops one hectare.
 *    HARVEST_DAY   every cropped hectare gives the kcal of this year's
 *            rotation (tech/Crops: the three best staples that exist and
 *            ripen here, and the best pulse, averaged) x the tribe's farming
 *            technology (Techs.FX_FORAGE / 150) x this year's harvest luck,
 *            into the store, and straw and dung for the fire (STRAW_LOADS_HA
 *            a hectare). Then the work starts again at 0.
 *
 *  HERDS (w.herd, by Animals id, in hundredths of a head)
 *    Each month: a species whose date has come starts with HERD_START head.
 *    A herd grows at its catalogue r toward perPerson x people, less when
 *    nobody tends it (farm work outside the growing season goes to herding);
 *    head over the target are slaughtered: meat to the store, hides and bone
 *    to the stocks. After "dairy", milkers give milk.
 *
 *  No random numbers here.
 */
public final class Farming {
    private Farming() {}

    public static final int FIELD_HA = 25;             // one tile is 0.25 km2

    /** Farming known, and something to sow (a crop that exists and ripens here). */
    public static boolean farms(World w) { return w.known[Techs.get("farming").id] && Crops.kcalHa(Research.year(w)) > 0; }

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
        long days = w.food / Math.max(1, (long) w.popCount * RATION);
        if (days <= 365) return ha;                                     // a year in store: sow less,
        return (int) (ha * Math.max(25, 100 - (days - 365) * 75 / 365) / 100);   // down to a quarter at two years
    }

    /** Hectares cropped so far this season. */
    public static int croppedHa(World w) {
        return (int) Math.min((long) w.fields * FIELD_HA, w.fieldWork / (WORK_DAYS_HA * 10L));
    }

    // =====================================================================================
    //  DAILY
    // =====================================================================================
    public static void day(World w) {
        int d = w.day % 365;
        if (d == 0) planFields(w);
        if (d == HARVEST_DAY) harvest(w);
        if (w.day % 30 == 20) herds(w);
    }

    /** One person-day of farm work (work = work capacity 0..10000). */
    public static void work(World w, int work) {
        int tenths = Math.max(1, 10 * work / meatbox.core.Config.HP_MAX);
        long dueSoFar = herdNeed(w) * ((w.day - 20) % 30 + 1) / 30;       // herding keeps pace through the month
        if (w.herdWork < dueSoFar || !season(w)) w.herdWork += tenths;
        else w.fieldWork += tenths;
    }

    /** The farm urge (0..255): field work in season while there is ground to crop; herding otherwise. */
    public static int urge(World w) {
        int herd = w.herdWork < herdNeed(w) * ((w.day - 20) % 30 + 1) / 30 ? 90 : 0;
        if (!season(w)) return herd;
        long want = (long) Math.min(wantHa(w), w.fields * FIELD_HA) * WORK_DAYS_HA * 10;
        if (want == 0 || w.fieldWork >= want) return herd;
        return Math.max(herd, (int) (60 + 140 * (want - w.fieldWork) / want));
    }

    // =====================================================================================
    //  FIELDS
    // =====================================================================================
    static void planFields(World w) {
        int want = (wantHa(w) + FIELD_HA - 1) / FIELD_HA;
        while (w.fields < want) {
            int t = nearestTile(w, true);
            if (t < 0) break;
            w.map[t] = T_FIELD;
            w.forage[t] = 0;
            w.fields++;
            w.treesMoved = true;                                      // maps: one less place to forage
        }
        while (w.fields > want + 1) {                                 // fallow the farthest
            int t = nearestTile(w, false);
            if (t < 0) break;
            w.map[t] = T_GRASS;
            w.fields--;
            w.treesMoved = true;
        }
    }

    /** open = true: the open tile nearest the camp (to clear). false: the field farthest from it. */
    static int nearestTile(World w, boolean open) {
        int best = -1, bestD = open ? Integer.MAX_VALUE : -1;
        for (int i = 0; i < MAP_SIZE; i++) {
            int t = w.map[i];
            boolean fits = open ? (t == T_GRASS || t == T_STUMP || t == T_SEED) : t == T_FIELD;
            if (!fits) continue;
            int dx = (i & (MAP_W - 1)) - HOME_X, dy = (i >>> 6) - HOME_Y;
            if (open && Math.max(Math.abs(dx), Math.abs(dy)) > FIELD_RADIUS) continue;   // a walk to the fields
            int d = dx * dx + dy * dy;
            if (open ? d < bestD : d > bestD) { bestD = d; best = i; }
        }
        return best;
    }

    static void harvest(World w) {
        int ha = croppedHa(w);
        long kcal = (long) ha * Crops.kcalHa(Research.year(w)) * techPct(w) / 100 * w.harvestPct / 100;
        w.food += kcal;
        w.gathered += kcal;
        w.harvested += kcal;
        w.wood += ha * STRAW_LOADS_HA;                              // straw, chaff and dung cakes burn too
        w.lastHarvestHa = ha;
        w.lastHarvest = kcal;
        if (kcal > 0) w.log("harvest: " + ha + " ha of " + Crops.names(rotation(w)) + ", " + kcal / 1_000_000 + "M kcal");
        w.fieldWork = 0;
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
        double sheep = 0;
        for (Animal a : Animals.ALL) if (w.herd[a.id] > 0) sheep += w.herd[a.id] / 100.0 * a.kg / 50;
        return (long) (sheep * 10 * 30 / HEAD_PER_HERDER);
    }

    static void herds(World w) {
        int year = Research.year(w);
        long need = herdNeed(w);
        int care = need == 0 ? 100 : (int) Math.min(100, w.herdWork * 100 / need);   // % tended this month
        w.herdWork = 0;
        boolean dairy = w.known[Techs.get("dairy").id];
        for (Animal a : Animals.ALL) {
            if (!a.keptIn(year) || a.perPerson <= 0 || a.diet == Animals.CARNIVORE) continue;   // dogs and cats are not eaten
            int i = a.id, n = w.herd[i];                                // hundredths of a head
            if (n == 0) { w.herd[i] = HERD_START * 100; continue; }    // the first few, caught or traded
            int target = (int) (a.perPerson * w.popCount) * 100;
            double born = n * a.r / 12 * care / 100;
            double lost = n * (100 - care) / 100.0 * HERD_LOSS_PCT / 100;
            n = (int) (n + born - lost);
            int slaughter = Math.max(0, n - Math.max(HERD_START * 100, target)) / 100;   // whole animals
            n -= slaughter * 100;
            w.herd[i] = Math.max(0, n);
            if (slaughter > 0) {
                long kcal = (long) (a.kg * slaughter * MEAT_PCT / 100 * KCAL_PER_KG);
                w.food += kcal; w.gathered += kcal; w.herdKcal += kcal;
                if (a.kg >= HIDE_MIN_KG) w.mat[S_HIDE] = Math.min(Gathering.stockCap(w) + w.needMat[S_HIDE], w.mat[S_HIDE] + slaughter);
                w.mat[S_BONE] = Math.min(Gathering.stockCap(w) + w.needMat[S_BONE], w.mat[S_BONE] + (int) (a.kg * slaughter / BONE_KG));
            }
            if (dairy && a.milk > 0) {                                   // half are milking females
                long milk = (long) (w.herd[i] / 200 * a.milk * 30 * care / 100);
                w.food += milk; w.gathered += milk; w.herdKcal += milk;
            }
        }
    }
}
