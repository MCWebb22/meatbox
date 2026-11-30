package meatbox.build;

import meatbox.core.World;
import meatbox.tech.Items;
import meatbox.tech.Structures;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  WATER  -  the river, the camp's water store, drinking and thirst.
 * =============================================================================
 *  The first need. Every day each person wants DRINK_x mL (more in heat, at
 *  work, pregnant or nursing). They drink:
 *    - free, if they are at the river or a well today (within 1 tile), or if
 *      water is piped to the houses (a staffed waterworks), else
 *    - from the camp store (w.water), which fetchers fill.
 *  Short of water, body water (w.hydr) falls; with none at all an adult lasts
 *  about DRY_DAYS_ADULT days. Thirst hurts, then puts people in bed, then
 *  damages the kidneys and brain (PersonDay.bodyHeals), and the death is blamed
 *  on Dehydration.
 *
 *  The store can only hold what the tribe's vessels hold (Crafting: skin bags,
 *  then jars, buckets...) plus cisterns. A fetcher's haul is their vessels'
 *  litres times the trips the walk allows (WATER_TRIPS_TILES / round trip).
 *
 *  Simplification (as for food): what is fetched lands in the store at once,
 *  however far away the fetcher stands.
 */
public final class Water {
    private Water() {}

    /** A river running north to south, RIVER_OFFSET tiles east of the camp, wandering a tile now and then. */
    public static void carveRiver(World w) {
        int x = HOME_X + RIVER_OFFSET + w.rng.below(3) - 1;
        for (int y = 0; y < MAP_H; y++) {
            w.map[y * MAP_W + x] = T_WATER;
            int step = w.rng.below(4);                       // 0 west, 3 east, 1-2 straight on
            int nx = step == 0 ? x - 1 : step == 3 ? x + 1 : x;
            nx = Math.max(HOME_X + 2, Math.min(MAP_W - 2, nx));
            if (nx != x && y + 1 < MAP_H) w.map[y * MAP_W + nx] = T_WATER;   // a bend: no gap
            x = nx;
        }
        w.waterMoved = true;
    }

    public static boolean piped(World w) { return w.wBonus[Structures.W_PIPED] > 0; }

    /** Morning: what the vessels can hold, and today's drinking share from the store. */
    public static void openStore(World w) {
        long cap = (long) w.kitEff[Items.K_VESSEL] * w.kitHave[Items.K_VESSEL] * 1000L;
        cap += (long) w.popCount * 1000L;                     // cupped in hands, gourds, shells: a litre each
        cap += (long) countStanding(w, "cistern") * 30_000_000L;   // a 4 x 4 x 3 m cistern holds ~30 m3 when full [guess]
        w.waterCap = cap;
        if (w.water > cap) w.water = cap;                     // spilled: nothing to keep it in
        w.waterQ = w.waterDemandPrev == 0 ? 65536 : (int) Math.min(65536, w.water * 65536 / w.waterDemandPrev);
        w.waterDemandPrev = w.waterDemand;
        w.waterDemand = 0;
    }

    public static int countStanding(World w, String key) {
        int id = Structures.get(key).id, n = 0;
        for (int b = 0; b < w.bHi; b++) if (w.bType[b] == id && w.bBuilt[b] > 0) n++;
        return n;
    }

    /** mL person p wants today. */
    public static int need(World w, int p, int years) {
        int n;
        if (years < 1) n = 700;                                // an orphan baby: water and gruel [src~ IOM 0.7 L]
        else if (years < 4) n = DRINK_1_3;
        else if (years < 9) n = DRINK_4_8;
        else if (years < 14) n = DRINK_9_13;
        else if (years < 18) n = DRINK_TEEN;
        else n = w.sex[p] == SEX_M ? DRINK_M : DRINK_F;
        int pr = w.preg[p];
        if (pr > 0) n += DRINK_PREG;
        else if (pr < 0) n += DRINK_NURSE;
        int hot = w.outT - 2500;
        if (hot > 0) n += n * DRINK_HOT_PCT * hot / 10000;
        if (w.labour[p] > 2000) n += n * DRINK_WORK_PCT / 100;  // worked hard lately
        return n;
    }

    /**
     * Today's drink for p, and the new body water. distToWater = tiles to the
     * nearest river or well tile (Mind's map). Returns w.hydr[p].
     */
    public static int drink(World w, int p, int years, int distToWater) {
        int h = w.hydr[p];
        int m = years < 1 ? w.livingMother(p) : NOBODY;
        if (m != NOBODY) {                                     // breastfed: as watered as the mother
            h = Math.max(0, Math.min(HP_MAX, Math.max(w.hydr[m], h - HP_MAX / DRY_DAYS_CHILD)));
            w.hydr[p] = (char) h;
            return h;
        }
        int want = need(w, p, years);
        int got;
        if (distToWater <= 1 || piped(w)) got = want;          // at the river, the well, the tap
        else {
            w.waterDemand += want;
            got = (int) Math.min(w.water, ((long) want * w.waterQ) >>> 16);
            w.water -= got;
        }
        w.drunk += got;
        int dry = years < 14 ? DRY_DAYS_CHILD : DRY_DAYS_ADULT;
        if (got >= want) h = Math.min(HP_MAX, h + HP_MAX / 2);             // rehydrate within a couple of days
        else h -= (int) ((long) (want - got) * HP_MAX / ((long) want * dry));
        h = Math.max(0, Math.min(HP_MAX, h));
        w.hydr[p] = (char) h;
        if (h < HYD_THIRST) w.dehydrated++;
        return h;
    }

    /** Days of drinking left in the camp store for everyone. */
    public static int storeDays(World w) {
        long perDay = Math.max(1, (long) w.popCount * 2400);
        return (int) Math.min(999, w.water / perDay);
    }

    /** 0..255: how pressing fetching water is (0 if piped or the store is full enough). */
    public static int urge(World w, int p) {
        if (piped(w)) return 0;
        long perDay = Math.max(1, (long) w.popCount * 2400);
        long target = Math.min(w.waterCap, perDay * WATER_STORE_DAYS);
        if (w.water >= target || target <= 0) return 0;
        // In proportion to the shortfall, with no floor: as fetchers fill the store
        // during the day the urge falls, so only as many go as are needed.
        int u = (int) ((target - w.water) * 255 / target);
        if (w.hydr[p] < HYD_THIRST) u += (HYD_THIRST - w.hydr[p]) / 40;
        return Math.min(255, u);
    }

    /**
     * One fetching day: the person is at the water (or got there today). The
     * haul is their vessel share times the trips the camp distance allows.
     * homeDist = tiles from camp to the nearest water. Returns mL brought.
     */
    public static long fetch(World w, int p, int homeDist, int stepsLeft) {
        int litres = Math.max(2, w.kitEff[Items.K_VESSEL]);      // no vessel: carry ~2 L in hands and gourds
        int trips = Math.max(1, Math.min(8, (WATER_TRIPS_TILES + stepsLeft) / (2 * homeDist + 1)));
        long mL = (long) litres * 1000L * trips * (100 + w.wBonus[Structures.W_WATER]) / 100;
        mL = Math.min(mL, Math.max(0, w.waterCap - w.water));
        w.water += mL;
        w.fetched += mL;
        return mL;
    }
}
