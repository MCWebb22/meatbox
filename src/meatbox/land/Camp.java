package meatbox.land;

import meatbox.build.Settlement;
import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.land.Terrain.*;

/**
 * =============================================================================
 *  CAMP  -  where the band lives, what it costs to carry things home, and
 *           moving on when the land around runs out.
 * =============================================================================
 *  CARRYING: food and wood found far from camp have to be walked home. Within
 *  CARRY_FREE tiles (2 km) a day's haul comes home whole; beyond that each
 *  tile costs CARRY_FALL %, down to CARRY_MIN (the day is mostly walking).
 *  Wood is heavier: WOOD_CARRY_FREE/FALL/MIN. So the land near camp is used
 *  first and, as it is stripped, every day's work brings home less.
 *
 *  JUDGING A SITE (score): the food standing within CAMP_R tiles, each tile
 *  weighted by how much of it would get home; times the share of a few
 *  years' firewood within reach; less for a colder site (5 % per degree).
 *  A site must have a river or lake beside it.
 *
 *  MOVING (monthly, day(), no random numbers): if the best site beats this one
 *  by gainPct (MOVE_GAIN_PCT for a band in tents, more for heavy huts,
 *  SETTLED_GAIN_PCT for a village with fields), and the band has been
 *  here MOVE_MIN_DAYS, it moves: tents and huts go with it, bigger buildings
 *  are left to fall down, orchards go wild, fields far from the new camp are
 *  left fallow next winter. People walk to the new camp over the next days.
 */
public final class Camp {
    private Camp() {}

    /** % of a day's food haul that gets home from tile (x, y). */
    public static int carryPct(World w, int x, int y) {
        int d = Math.max(Math.abs(x - w.homeX), Math.abs(y - w.homeY));
        return d <= CARRY_FREE ? 100 : Math.max(CARRY_MIN, 100 - (d - CARRY_FREE) * CARRY_FALL);
    }

    /** % of a day's wood that gets home from tile (x, y). */
    public static int woodCarryPct(World w, int x, int y) {
        int d = Math.max(Math.abs(x - w.homeX), Math.abs(y - w.homeY));
        return d <= WOOD_CARRY_FREE ? 100 : Math.max(WOOD_CARRY_MIN, 100 - (d - WOOD_CARRY_FREE) * WOOD_CARRY_FALL);
    }

    /** Can people camp on this tile: dry land with water beside it, off the map's edge. */
    public static boolean campable(World w, int i) {
        int x = i & (MAP_W - 1), y = i >>> 6;
        if (x < 2 || y < 2 || x >= MAP_W - 2 || y >= MAP_H - 2) return false;
        int g = w.ground[i];
        if (g <= G_MARSH || g == G_CRAG) return false;
        if (w.map[i] == T_FIELD || w.map[i] == T_ORCHARD) return false;
        for (int d = 0; d < 8; d++) {
            int j = (y + World.DIR_DY[d]) * MAP_W + x + World.DIR_DX[d];
            if (w.ground[j] <= G_LAKE) return true;
        }
        return false;
    }

    /**
     * How good a camp site i is. Food: standing wild food plus a share of a
     * year's growth (so a bare winter map still ranks sites), carried home.
     * Wood: firewood within reach, as a share of WOOD_YEARS years' burning.
     */
    public static long score(World w, int i) {
        int cx = i & (MAP_W - 1), cy = i >>> 6;
        long food = 0, wood = 0;
        for (int y = Math.max(0, cy - CAMP_R); y <= Math.min(MAP_H - 1, cy + CAMP_R); y++)
            for (int x = Math.max(0, cx - CAMP_R); x <= Math.min(MAP_W - 1, cx + CAMP_R); x++) {
                int t = y * MAP_W + x, d = Math.max(Math.abs(x - cx), Math.abs(y - cy));
                int carry = d <= CARRY_FREE ? 100 : Math.max(CARRY_MIN, 100 - (d - CARRY_FREE) * CARRY_FALL);
                long grows = (long) FORAGE_YIELD[w.map[t]] * w.growQ[t] / 100;
                food += (w.forage[t] + grows / 4) * carry / 100;
                if (Trees.cuttable(w, t)) {
                    int wc = d <= WOOD_CARRY_FREE ? 100 : Math.max(WOOD_CARRY_MIN, 100 - (d - WOOD_CARRY_FREE) * WOOD_CARRY_FALL);
                    wood += (long) Math.max(0, w.woodStock[t] - w.woodCap[t] * FELL_FLOOR / 100) * wc / 100;
                }
            }
        return combine(w, i, food, wood);
    }

    /** A site's score from its carried-home food and wood (score() and best() share it). */
    static long combine(World w, int i, long food, long wood) {
        long need = Math.max(1, (long) Math.max(20, w.popCount) * Climate.woodTarget(w) * 2 * WOOD_YEARS);
        long woodPct = Math.min(100, 30 + wood * 70 / need);                  // no wood near: 30 % (dung, bones, brush)
        long cold = 100 + w.tempOff[i] / 20;                                  // 5 % less a degree colder
        return food * woodPct / 100 * Math.max(50, cold) / 100;
    }

    static final int WOOD_YEARS = 5;

    /** The best site on the map, or -1. */
    static int best(World w) {
        // Same numbers as score() for every site, without re-walking 21 x 21 tiles per site:
        // carry% depends only on the ring (distance) a tile is in, so for each carry% the
        // per-tile carried amounts go into a summed-area table and each ring band is
        // two box lookups. Each tile is still rounded down on its own, as in score().
        final int W1 = MAP_W + 1;
        final int[][] bands = BANDS;
        final int nb = bands.length;
        long[][] scratch = SCRATCH.get();
        long[] f = scratch[nb], wv = scratch[nb + 1];
        java.util.Arrays.fill(wv, 0);
        for (int t = 0; t < MAP_SIZE; t++) {
            long grows = (long) FORAGE_YIELD[w.map[t]] * w.growQ[t] / 100;
            f[t] = w.forage[t] + grows / 4;
            if (Trees.cuttable(w, t)) wv[t] = Math.max(0, w.woodStock[t] - w.woodCap[t] * FELL_FLOOR / 100);
        }
        long[][] sat = scratch;
        for (int k = 0; k < nb; k++) {
            long[] v = bands[k][0] == 0 ? f : wv;
            int c = bands[k][3];
            long[] a = sat[k];              // row 0 and column 0 stay 0; every other cell is rewritten below
            for (int y = 0; y < MAP_H; y++) {
                long row = 0;
                for (int x = 0; x < MAP_W; x++) {
                    row += v[y * MAP_W + x] * c / 100;
                    a[(y + 1) * W1 + x + 1] = a[y * W1 + x + 1] + row;
                }
            }
        }
        int best = -1; long bs = -1;
        for (int i = 0; i < MAP_SIZE; i++) {
            if (!campable(w, i)) continue;
            int cx = i & (MAP_W - 1), cy = i >>> 6;
            long food = 0, wood = 0;
            for (int k = 0; k < nb; k++) {
                int lo = bands[k][1], hi = bands[k][2];
                long sum = box(sat[k], cx, cy, hi) - (lo == 0 ? 0 : box(sat[k], cx, cy, lo - 1));
                if (bands[k][0] == 0) food += sum; else wood += sum;
            }
            long s = combine(w, i, food, wood);
            if (s > bs) { bs = s; best = i; }
        }
        return best;
    }

    /**
     * Ring bands {kind, lo, hi, carry%}: runs of ring distances lo..hi from the camp that share
     * one carry % (kind 0 food, 1 wood). Depends only on Config, so it is worked out once.
     */
    private static final int[][] BANDS = bands();
    /** Builds BANDS: walks ring distances 0..CAMP_R and groups neighbouring rings with the same carry %. */
    private static int[][] bands() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int kind = 0; kind < 2; kind++)
            for (int d = 0; d <= CAMP_R; ) {
                int c = carryAt(kind, d), hi = d;
                while (hi + 1 <= CAMP_R && carryAt(kind, hi + 1) == c) hi++;
                out.add(new int[] {kind, d, hi, c});
                d = hi + 1;
            }
        return out.toArray(new int[0][]);
    }
    /**
     * best()'s working arrays, kept per thread (worlds may run side by side): one summed-area
     * table per band, then the food and wood values per tile. ~1 MB that was allocated monthly.
     */
    private static final ThreadLocal<long[][]> SCRATCH = ThreadLocal.withInitial(() -> {
        long[][] s = new long[BANDS.length + 2][];
        for (int k = 0; k < BANDS.length; k++) s[k] = new long[(MAP_W + 1) * (MAP_H + 1)];
        s[BANDS.length] = new long[MAP_SIZE];
        s[BANDS.length + 1] = new long[MAP_SIZE];
        return s;
    });

    /** Carry % at ring distance d: kind 0 food, 1 wood (as in score()). */
    static int carryAt(int kind, int d) {
        return kind == 0 ? (d <= CARRY_FREE ? 100 : Math.max(CARRY_MIN, 100 - (d - CARRY_FREE) * CARRY_FALL))
                         : (d <= WOOD_CARRY_FREE ? 100 : Math.max(WOOD_CARRY_MIN, 100 - (d - WOOD_CARRY_FREE) * WOOD_CARRY_FALL));
    }

    /** Sum of the square of radius r around (cx, cy), clipped to the map, from a summed-area table. */
    static long box(long[] a, int cx, int cy, int r) {
        final int W1 = MAP_W + 1;
        int x0 = Math.max(0, cx - r), y0 = Math.max(0, cy - r);
        int x1 = Math.min(MAP_W - 1, cx + r) + 1, y1 = Math.min(MAP_H - 1, cy + r) + 1;
        return a[y1 * W1 + x1] - a[y0 * W1 + x1] - a[y1 * W1 + x0] + a[y0 * W1 + x0];
    }

    /** World start: camp at the best site (the centre if none qualifies). */
    public static void chooseFirst(World w) {
        // no wild food yet: judge by a year's growth on today's soil
        Soil.growth(w);
        int b = best(w);
        if (b < 0) { w.homeX = MAP_W / 2; w.homeY = MAP_H / 2; return; }
        w.homeX = b & (MAP_W - 1);
        w.homeY = b >>> 6;
    }

    /**
     * How much better (%) a site must look before the band moves: MOVE_GAIN_PCT
     * for a band in tents, up to HOUSE_GAIN_PCT more as more of it lives in
     * homes too heavy to carry, and SETTLED_GAIN_PCT once it has fields or
     * orchards to leave.
     */
    public static int gainPct(World w) {
        if (w.fields > 0 || w.orchardTiles > 0) return SETTLED_GAIN_PCT;
        int fixed = 0, all = 0;
        for (int b = 0; b < w.bHi; b++) {
            if (!Settlement.standing(w, b) || Settlement.type(w, b).kind != meatbox.tech.Structures.HOME) continue;
            all += w.bOcc[b];
            if (!portable(w, b)) fixed += w.bOcc[b];
        }
        return MOVE_GAIN_PCT + (all == 0 ? 0 : HOUSE_GAIN_PCT * fixed / all);
    }

    /** Can building b be carried along when the camp moves (tents and huts, not houses)? */
    public static boolean portable(World w, int b) { return Settlement.type(w, b).labour <= PORTABLE_LABOUR; }

    /** Monthly: move if a much better site is in reach of the map. */
    public static void day(World w) {
        if (w.day % 30 != 25 || w.popCount == 0) return;
        if (w.day - w.campSince < MOVE_MIN_DAYS) return;
        int here = w.homeY * MAP_W + w.homeX;
        int b = best(w);
        if (b < 0 || b == here) return;
        long now = score(w, here), then = score(w, b);
        if (then * 100 <= now * (100 + gainPct(w))) return;
        moveTo(w, b);
    }

    /**
     * Moves the camp to tile t: counts the move and its distance, carries what can be carried
     * (Settlement.moveCamp), lets orchards go wild, marks the tree and water maps for Mind to rebuild,
     * and logs where the band went.
     */
    static void moveTo(World w, int t) {
        int ox = w.homeX, oy = w.homeY, nx = t & (MAP_W - 1), ny = t >>> 6;
        int km10 = (int) Math.round(Math.hypot(nx - ox, ny - oy) * 5);
        w.homeX = nx; w.homeY = ny;
        w.campMoves++;
        w.campSince = w.day;
        w.campKm10 += km10;
        int left = Settlement.moveCamp(w);
        // orchards cannot be carried: the trees go wild
        if (w.orchardTiles > 0) {
            for (int i = 0; i < MAP_SIZE; i++)
                if (w.map[i] == T_ORCHARD) { w.map[i] = T_YOUNG; w.woodStock[i] = w.woodCap[i] * 40 / 100; }
            w.orchardTiles = 0; w.orchardHa = 0;
            java.util.Arrays.fill(w.orchardYoung, 0);
        }
        w.treesMoved = w.waterMoved = true;
        String dir = dirName(nx - ox, ny - oy);
        w.log("the band moved camp " + km10 / 10 + "." + km10 % 10 + " km " + dir + ", to " + G_NAME[w.ground[t]]
              + " by the " + (nearLake(w, t) ? "lake" : "river") + (left > 0 ? "; " + left + " buildings left behind" : ""));
    }

    /** Is tile t beside a lake (any of its 8 neighbours)? Lakeshore camps score better: water and fish. */
    static boolean nearLake(World w, int t) {
        int x = t & (MAP_W - 1), y = t >>> 6;
        for (int d = 0; d < 8; d++) if (w.ground[(y + World.DIR_DY[d]) * MAP_W + x + World.DIR_DX[d]] == G_LAKE) return true;
        return false;
    }

    /**
     * "north-east" style words for a move of (dx, dy) tiles; a mostly north-south move drops the east-west part.
     */
    static String dirName(int dx, int dy) {
        String ns = dy < 0 ? "north" : dy > 0 ? "south" : "";
        String ew = dx < 0 ? "west" : dx > 0 ? "east" : "";
        if (Math.abs(dy) > 2 * Math.abs(dx)) ew = "";
        if (Math.abs(dx) > 2 * Math.abs(dy)) ns = "";
        return ns.isEmpty() || ew.isEmpty() ? ns + ew : ns + "-" + ew;
    }
}
