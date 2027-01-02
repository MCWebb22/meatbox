package meatbox.land;

import meatbox.body.Body;
import meatbox.build.Gathering;
import meatbox.core.World;
import meatbox.tech.Items;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  FOOD  -  wild food on the map, gathering, and the shared store.
 * =============================================================================
 *  Every tile holds some standing food (w.forage, kcal). Each day it:
 *    - grows: 15 % of the tile's yearly yield is spread evenly over the year
 *      (game can be hunted in winter), 85 % follows growing degree days, so
 *      almost nothing grows in winter and most grows in high summer,
 *    - rots a little (1/256 per day), and
 *    - is capped at FORAGE_CAP_PCT of a year's yield (berries don't pile up).
 *  The year's harvest luck (w.harvestPct) scales the growth.
 *
 *  Gatherers carry what they find to one shared tribe store (w.food).
 *  Everyone eats from that store in PersonDay.eat(). When it runs short,
 *  rations shrink (w.foodQ, set each morning by openStore), and not equally:
 *  people with a low standing (w.rank) go short first.
 *
 *  The store is one pile for the whole tribe. Food found far from camp costs
 *  the walk home: a forager beyond 2 km brings back less (Camp.carryPct).
 */
public final class Food {
    private Food() {}

    public static final int[] CAP = new int[FORAGE_YIELD.length];
    static {
        for (int t = 0; t < CAP.length; t++) CAP[t] = FORAGE_YIELD[t] * FORAGE_CAP_PCT / 100;
    }

    /**
     * Grow and rot every tile for one day at outdoor temperature outT.
     * Wild land only: farming techs raise the fields' yield instead (Farming).
     */
    public static void growDay(World w) {
        long gdd = Math.max(0, w.outT - GDD_BASE);
        int land = meatbox.weather.Weather.growPct(w);         // parched soil grows less
        int[] grow = new int[FORAGE_YIELD.length], cap = new int[FORAGE_YIELD.length];
        for (int t = 0; t < grow.length; t++) {
            cap[t] = CAP[t];
            long y = (long) FORAGE_YIELD[t] * land / 100;
            long g = y * FORAGE_FLOOR_PCT / (100 * 365)
                   + y * (100 - FORAGE_FLOOR_PCT) * gdd / (100 * Climate.GDD_YEAR);
            grow[t] = (int) (g * w.harvestPct / 100);
        }
        int[] f = w.forage;
        byte[] map = w.map;
        short[] q = w.growQ;                                   // this tile's warmth, soil and water (Soil)
        for (int i = 0; i < MAP_SIZE; i++) {
            int t = map[i];
            int v = f[i] - (f[i] >>> FORAGE_DECAY_SH) + grow[t] * q[i] / 100;
            f[i] = Math.min(cap[t] * q[i] / 100, v);
        }
    }

    /** Take up to maxKcal from one tile into the store. Returns kcal taken. */
    public static int gather(World w, int tile, int maxKcal) {
        int take = Math.min(maxKcal, w.forage[tile]);
        w.forage[tile] -= take;
        w.food += take;
        meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_WILD, take);
        w.gathered += take;
        return take;
    }

    /**
     * One day of foraging by person p: own tile first, then the 8 around it.
     * Children bring less the younger they are, and a mother carrying a baby
     * less again (people/Rearing); one usable arm or one usable leg halves it.
     * Returns kcal brought in.
     */
    public static int forageAct(World w, int p, int years, int cap) {
        int fish = meatbox.boats.Boats.fish(w, p, years, cap);
        if (fish > 0) return fish;                             // out in a boat instead (boats/Boats)
        int base = GATHER_ADULT * meatbox.people.Rearing.foragePct(w, p, years) / 100 * meatbox.play.Play.gatherPct(w, p, years) / 100;
        if ((cap & Body.ARMS) != Body.ARMS) base >>= 1;
        if ((cap & Body.LEGS) != Body.LEGS) base >>= 1;
        int amount = (int) ((long) base * w.kitEff[Items.K_DIGGER] * w.kitEff[Items.K_HUNT] / 10000);   // tools and weapons
        amount = amount * (100 + w.wBonus[Structures.W_FORAGE]) / 100;
        boolean adult = years >= 14;                           // the land's return % is judged by adults' hauls: children forage the picked-over ground by camp
        if (adult) w.gatherTry += base;
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        int carry = Camp.carryPct(w, px, py);
        amount = amount * w.outdoorPct / 100;                  // rain, gales, deep snow (weather/Weather)
        amount = amount * carry / 100;                         // far from camp, much of the day is the walk home
        int got = gather(w, py * MAP_W + px, amount);
        for (int d = 0; d < 8 && got < amount; d++) {
            int nx = px + DIR_DX[d], ny = py + DIR_DY[d];
            if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
            if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
            got += gather(w, ny * MAP_W + nx, amount - got);
        }
        meatbox.household.Hearths.plants(w, p, got);            // into the family's larder, mostly
        if (adult) w.gatherGot += Math.min(got, base);   // return %: did they find what a bare-handed forager would? (tools are not scarcity)
        Gathering.byProduct(w, got * 100 / carry);              // game brings hides and bones (light to carry)
        return got;
    }

    /**
     * Step to the neighbouring tile with the most food, if it beats this one.
     * Returns false (and does not move) if no neighbour is better.
     */
    public static boolean stepToFood(World w, int p) {
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        int best = w.forage[py * MAP_W + px], bx = -1, by = -1;
        for (int d = 0; d < 8; d++) {
            int nx = px + DIR_DX[d], ny = py + DIR_DY[d];
            if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
            if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
            int v = w.forage[ny * MAP_W + nx];
            if (v > best) { best = v; bx = nx; by = ny; }
        }
        if (bx < 0) return false;
        w.x[p] = (byte) bx;
        w.y[p] = (byte) by;
        return true;
    }

    /** Camp work: greens, roots and small things picked on the way, near the camp (fresh food, vitamin C). Returns kcal. */
    public static int campGather(World w, int p) {
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        return gather(w, py * MAP_W + px, CAMP_GATHER);
    }

    /** Daily need in kcal before cold and refeeding. */
    public static int baseNeed(World w, int p, int years) {
        int n;
        if (years < 1) n = NEED_INFANT;
        else if (years < 4) n = NEED_1_3;
        else if (years < 9) n = NEED_4_8;
        else if (years < 14) n = NEED_9_13;
        else if (years < 18) n = NEED_TEEN;
        else n = w.sex[p] == SEX_M ? NEED_M : NEED_F;
        if (years >= 60) n = n * 85 / 100;
        int pr = w.preg[p];
        if (pr > 0) n += NEED_PREG;
        else if (pr < 0) n += NEED_NURSE;          // breastfeeding (postpartum pause)
        if (w.bed[p]) n = n * 85 / 100;            // lying still burns less
        return n;
    }

    /** Days of full need a person's full reserve lasts. */
    public static int reserveDays(int years) {
        return years < 1 ? RES_INFANT : years < 5 ? RES_TODDLER : years < 15 ? RES_CHILD : RES_ADULT;
    }

    /** Yesterday's foraging return (found / sought), folded into a ~6-month running average. */
    public static void foldReturn(World w) {
        if (w.gatherTry > 0) {
            int r = (int) (w.gatherGot * 65536 / w.gatherTry);
            w.returnQ += (r - w.returnQ) / 180;
        }
        w.gatherTry = w.gatherGot = 0;
    }

    /**
     * Start of the day for the store: some spoils, then today's ration share
     * (w.foodQ) and the conception multiplier from food security (w.fertQ).
     */
    public static void openStore(World w) {
        int keep = Math.max(STORE_SPOIL, w.fx[Techs.FX_SPOIL]) * (100 + w.wBonus[Structures.W_SPOIL]) / 100;
        w.campWorkPrev = w.campWork;                           // yesterday's camp work: drying, smoking, pounding,
        w.campWork = 0;                                        // cooking make food keep longer [guess: up to +50 %]
        keep += keep * Math.min(CAMP_KEEP_MAX_PCT, w.campWorkPrev * 200 / Math.max(1, w.popCount)) / 100;
        w.food -= w.food / keep;                               // pits, granaries, cans, fridges keep it longer
        meatbox.diet.Diet.dayStart(w);                         // what today's food is made of
        // Under RATION_DAYS left, everyone tightens their belt to stretch it.
        w.foodQ = w.demandPrev == 0 ? 65536
                : (int) Math.min(65536, w.food * 65536 / (w.demandPrev * RATION_DAYS));
        long secure = (long) w.popCount * RATION * STORE_DAYS * STORE_FERTILE_PCT / 100;
        int fq = secure == 0 ? 65536 : (int) Math.min(65536, w.food * 65536 / secure);
        int rpct = w.returnQ * 100 / 65536;
        if (w.food >= (long) w.popCount * RATION * STORE_DAYS) rpct = 100;   // a full store (a harvest): the land's return doesn't matter
        int rq = rpct >= RETURN_LEAN_HI ? 65536 : rpct <= RETURN_LEAN_LO ? 0
               : (rpct - RETURN_LEAN_LO) * 65536 / (RETURN_LEAN_HI - RETURN_LEAN_LO);
        w.fertQ = fq;                                          // conception: the store only (and her own fat, PersonDay)
        w.leanQ = rq;                                          // lean times weaken small children instead (BodyChemistry.immunity)
        w.demandPrev = w.demand;
        w.demand = 0;
    }
}
