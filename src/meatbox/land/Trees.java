package meatbox.land;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  TREES  -  woodland that grows, is cut, and grows back.
 * =============================================================================
 *  Every land tile has standing wood (w.woodStock, loads of ~40 kg) and the
 *  most old forest there could carry (w.woodCap, from its soil and ground).
 *
 *  GROWTH, monthly, every tile with trees on it: a stand puts on
 *  WOOD_GROW_MIN..WOOD_GROW_MIN+WOOD_GROW_PEAK per mille of WOOD_CAP a year,
 *  fastest when half-stocked, slowing to nothing as it nears its cap, and
 *  scaled by the tile's warmth and soil (w.growQ). Seed to "mature" (60 %)
 *  takes ~30 years, to old forest ~50. Cut stumps that are still alive
 *  (w.stools) regrow as COPPICE: as fast as a 40 %-stocked stand from the
 *  start, so poles are ready again in ~10 years.
 *
 *  The tile's state follows its wood: under 10 % seedlings, 30 % saplings,
 *  60 % young wood, then mature trees. T_STUMP is a tile felled under
 *  FELL_FLOOR; it waits for its stools to sprout (or rot) on a random tick.
 *
 *  RANDOM TICKS (TREE_TICKS tiles a day, as in v0.1): open grass gets seed
 *  from the wind (RAIN_P32) or a wooded neighbour (SEED_P32); a stump either
 *  resprouts (COPPICE_PCT, always under managed woodland) or rots to grass.
 *
 *  CUTTING (fell): wood comes off the stock of any stand of young wood or
 *  trees (30 %+) nearest the camp, so the woods near home thin out first and
 *  regrow while people cut further out (and carry less home: Camp). Cut
 *  under FELL_FLOOR, a stand is cleared; most stumps resprout. Once the tribe
 *  has stone axes (polished_axe) and the wood near camp runs thin, it
 *  MANAGES its woods (w.woodManaged): cutters stop at MANAGED_FLOOR and every
 *  stool is kept alive, the way coppiced hazel was cut on rotation from the
 *  Neolithic (Somerset Levels trackways, ~3800 BCE).
 */
public final class Trees {
    private Trees() {}

    public static final int DAY_OF_MONTH = 5;           // growth runs on day 5 of each 30
    static int polishedAxe = -1;

    /**
     * Daily: TREE_TICKS random tiles step on. Grass may sprout a tree (wind-blown seed or one from a
     * neighbouring tree), saplings grow up, and mature trees thicken toward the tile's wood capacity.
     */
    public static void tick(World w) {
        final Rng rng = w.rng;
        final byte[] map = w.map;
        for (int t = 0; t < TREE_TICKS; t++) {
            int i = rng.below(MAP_SIZE);
            int tile = map[i];
            if (tile == T_GRASS) {
                if (w.woodCap[i] == 0) continue;
                if (rng.next32() < RAIN_P32) { sprout(w, i); continue; }       // wind-blown seed
                int d = rng.below(8);
                int nx = (i & (MAP_W - 1)) + DIR_DX[d];
                int ny = (i >>> 6) + DIR_DY[d];
                if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
                if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
                if (map[ny * MAP_W + nx] < T_YOUNG || map[ny * MAP_W + nx] > T_TREE) continue;
                if (rng.next32() < SEED_P32) sprout(w, i);                      // seed from a neighbour
            } else if (tile == T_STUMP) {
                long r = rng.next32();
                if (r >= ROT_P32) continue;
                if (w.woodManaged || (r & 0xFFFF) % 100 < COPPICE_PCT) {         // resprout from the stools
                    w.stools[i] = true;
                    map[i] = T_SEED;
                    stage(w, i);
                } else { map[i] = T_GRASS; w.woodStock[i] = 0; w.stools[i] = false; }   // rots
            }
        }
        if (w.day % 30 == DAY_OF_MONTH) grow(w);
    }

    /** A seedling on tile i, with a little standing wood. */
    static void sprout(World w, int i) {
        w.map[i] = T_SEED;
        w.woodStock[i] = Math.max(w.woodStock[i], w.woodCap[i] / 100);
    }

    /** A month of growth on every wooded tile. */
    public static void grow(World w) {
        for (int i = 0; i < MAP_SIZE; i++) {
            int t = w.map[i];
            if (t < T_SEED || t > T_TREE) continue;
            int cap = w.woodCap[i];
            if (cap == 0) continue;
            long s = w.woodStock[i];
            int pm = (int) (s * 1000 / cap);                                     // per mille stocked
            int eff = w.stools[i] ? Math.max(pm, COPPICE_START * 10) : pm;      // roots already there
            long rate = WOOD_GROW_MIN + (long) WOOD_GROW_PEAK * 4 * eff * (1000 - eff) / 1_000_000;   // per mille of WOOD_CAP a year
            long add = (long) WOOD_CAP * rate / 1000 * Math.max(0, 1000 - pm) / 1000 * w.growQ[i] / 100 / 12;
            w.woodStock[i] = (int) Math.min(cap, s + add);
            stage(w, i);
        }
        manage(w);
    }

    /** Set the tile's state from its wood. */
    static void stage(World w, int i) {
        int t = w.map[i];
        if (t < T_SEED || t > T_TREE) return;
        int pct = Terrain.woodPct(w, i);
        int nt = pct < 10 ? T_SEED : pct < 30 ? T_SAPLING : pct < 60 ? T_YOUNG : T_TREE;
        if (nt == t) return;
        if (cuttable(w, i) != (nt == T_TREE || nt == T_YOUNG) || t == T_TREE || nt == T_TREE) w.treesMoved = true;
        w.map[i] = (byte) nt;
    }

    /** May this tile be cut for firewood now? Young wood (poles, 30 %+) or mature trees. */
    public static boolean cuttable(World w, int i) {
        int t = w.map[i];
        return t == T_TREE || t == T_YOUNG;
    }

    /**
     * Take up to 'loads' of wood from tile i. Under FELL_FLOOR (MANAGED_FLOOR
     * when managed) the stand is gone: a stump field, its stools alive under
     * management. Returns loads taken.
     */
    public static int fell(World w, int i, int loads) {
        int floor = (int) ((long) w.woodCap[i] * (w.woodManaged ? MANAGED_FLOOR : FELL_FLOOR) / 100);
        int take = Math.max(0, Math.min(loads, w.woodStock[i] - floor / 2));
        w.woodStock[i] -= take;
        w.woodCut += take;
        if (w.woodStock[i] < floor) {
            w.map[i] = T_STUMP;
            w.stools[i] = w.woodManaged;
            w.treesMoved = true;
        } else stage(w, i);
        return take;
    }

    /**
     * Monthly: start managing the woods once stone axes are known and the
     * mature wood within reach of camp would last under 20 years of cutting.
     * Once started it is kept (the know-how and the coppice stools stay).
     */
    static void manage(World w) {
        if (w.woodManaged) return;
        if (polishedAxe < 0) polishedAxe = Techs.get("polished_axe").id;
        if (!w.known[polishedAxe]) return;
        long near = 0;
        for (int i = 0; i < MAP_SIZE; i++) {
            if (!cuttable(w, i)) continue;
            int d = Math.max(Math.abs((i & (MAP_W - 1)) - w.homeX), Math.abs((i >>> 6) - w.homeY));
            if (d <= CAMP_R) near += w.woodStock[i] - (long) w.woodCap[i] * FELL_FLOOR / 100;
        }
        long yearUse = (long) w.popCount * Climate.woodTarget(w) * 2;                      // ~a year of fuel
        if (near < yearUse * 20) {
            w.woodManaged = true;
            w.treesMoved = true;
            w.log("the woods near camp are thinning: from now on they are coppiced on rotation");
        }
    }

    /** Standing wood on the whole map, % of what old forest everywhere would carry. */
    public static int woodlandPct(World w) {
        long s = 0, c = 0;
        for (int i = 0; i < MAP_SIZE; i++) { s += w.woodStock[i]; c += w.woodCap[i]; }
        return c == 0 ? 0 : (int) (s * 100 / c);
    }
}
