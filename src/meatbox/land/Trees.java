package meatbox.land;

import meatbox.core.Rng;
import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  TREES  -  the forest grows back by itself.
 * =============================================================================
 *  Each day TREE_TICKS random tiles get a chance to change (a "random tick",
 *  so a tile changes about 7.6 times a year on average):
 *
 *    grass   -> seed     wind-blown seed (RAIN_P32), or seed from a tree next door
 *    seed -> sapling -> young -> tree    one stage at a time (GROW_P32)
 *    stump   -> sapling (coppicing, COPPICE_PCT) or grass (rots)
 *
 *  Felling (tree -> stump) happens in Mind.chop. Whenever a tile becomes or
 *  stops being a mature tree, w.treesMoved is set so Mind rebuilds its tree map.
 */
public final class Trees {
    private Trees() {}

    public static void tick(World w) {
        final Rng rng = w.rng;
        final byte[] map = w.map;
        for (int t = 0; t < TREE_TICKS; t++) {
            int i = rng.below(MAP_SIZE);
            int tile = map[i];
            if (tile == T_GRASS) {
                if (rng.next32() < RAIN_P32) { map[i] = T_SEED; continue; }   // wind-blown seed
                int d = rng.below(8);
                int nx = (i & (MAP_W - 1)) + DIR_DX[d];
                int ny = (i >>> 6) + DIR_DY[d];
                if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
                if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
                if (map[ny * MAP_W + nx] != T_TREE) continue;
                if (rng.next32() < SEED_P32) map[i] = T_SEED;                // seed from neighbour
            } else if (tile == T_TREE || tile == T_WATER || tile == T_FIELD || tile == T_ORCHARD) {
                // mature tree, river, or a field kept clear: nothing to do
            } else if (tile == T_STUMP) {
                long r = rng.next32();
                if (r >= ROT_P32) continue;
                map[i] = (r & 0xFFFF) % 100 < COPPICE_PCT ? T_SAPLING : T_GRASS;  // resprout or rot
            } else {                                                          // seed/sapling/young
                if (rng.next32() < GROW_P32 && ++map[i] == T_TREE) w.treesMoved = true;
            }
        }
    }
}
