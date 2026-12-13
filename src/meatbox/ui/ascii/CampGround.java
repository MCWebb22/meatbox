package meatbox.ui.ascii;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.ui.ascii.CampMap.SIZE;
import static meatbox.ui.ascii.Glyphs.*;

/**
 * =============================================================================
 *  CAMP GROUND  -  the land of one world tile, 1 m per cell.
 * =============================================================================
 *  Each cell takes the ground type of the world tile it lies in (grass,
 *  saplings, woodland, stumps, water, field, orchard). Near the tile's edge
 *  the cell's position is wobbled by smooth noise first, so a wood next door
 *  spills over the border in a ragged line instead of a straight one.
 *
 *  Inside a type, smooth noise makes patches (tall grass, leaf litter, bare
 *  earth) and per-cell noise scatters trees, saplings, stumps and boulders at
 *  the right density. Water is deep in the middle and shallow within a few
 *  metres of land, with reeds on the bank. Fields are drawn in rows: tilled
 *  soil, then growing crop after sowing, ripe crop in the last month.
 *
 *  Rebuilt only when the tile, its neighbours or the farming season change.
 */
final class CampGround {
    final short[] base = new short[SIZE * SIZE];
    final byte[] type = new byte[SIZE * SIZE];
    long key = Long.MIN_VALUE;

    static final int WOBBLE = 70;                     // how far (m) a neighbour's land can spill in
    static final int CROP_RIPE_DAYS = 30;             // crops look ripe this many days before harvest

    /**
     * Lays out the ground of world tile (tx, ty): grass, trees, water, fields in season, paths to the camp.
     */
    void build(World w, int tx, int ty) {
        int d = w.day % 365;
        int crop = d < SOW_DAY || d >= HARVEST_DAY ? 0 : d >= HARVEST_DAY - CROP_RIPE_DAYS ? 2 : 1;
        boolean home = tx == w.homeX && ty == w.homeY;   // the camp moves (land/Camp)
        long k = (crop * 2L + (home ? 1 : 0)) * 31L + ty * MAP_W + tx;
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++) k = k * 17 + tileType(w, tx + dx, ty + dy);
        if (k == key) return;
        key = k;

        long seed = CampMap.hash(w.seed, ty * MAP_W + tx);
        // 1. which world tile's land each cell is
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++) {
                double ox = (noise(seed + 1, x, y, 40) - 0.5) * 2 * WOBBLE;
                double oy = (noise(seed + 2, x, y, 40) - 0.5) * 2 * WOBBLE;
                int dx = Math.floorDiv((int) (x + ox), SIZE), dy = Math.floorDiv((int) (y + oy), SIZE);
                type[y * SIZE + x] = tileType(w, tx + Math.max(-1, Math.min(1, dx)), ty + Math.max(-1, Math.min(1, dy)));
            }
        // 2. what grows or lies there
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++) {
                int i = y * SIZE + x;
                double v = noise(seed + 3, x, y, 14);                 // patches
                double r = CampMap.unit(CampMap.hash(seed, i));       // this cell
                base[i] = (short) cell(type[i], v, r, x, y, crop);
            }
        // 3. shallows and reeds along every shore
        for (int y = 0; y < SIZE; y++)
            for (int x = 0; x < SIZE; x++) {
                int i = y * SIZE + x;
                boolean wet = type[i] == T_WATER;
                int near = shoreDistance(x, y, wet, 4);
                if (wet && near <= 4) base[i] = (short) K_SHALLOW;
                else if (!wet && near <= 2 && CampMap.unit(CampMap.hash(seed + 9, i)) < 0.35) base[i] = (short) K_REEDS;
            }
        // 4. trodden earth round the camp fire
        if (home)
            for (int y = 0; y < SIZE; y++)
                for (int x = 0; x < SIZE; x++) {
                    int i = y * SIZE + x;
                    if (type[i] == T_WATER) continue;
                    double dist = Math.hypot(x - CampMap.CX, (y - CampMap.CY) * 1.25);
                    double edge = 45 + 25 * noise(seed + 5, x, y, 20);
                    if (dist < edge && (dist < 15 || CampMap.unit(CampMap.hash(seed + 6, i)) < (edge - dist) / edge))
                        base[i] = (short) (dist < 25 ? K_EARTH : K_GRASS);
                }
    }

    /** The world tile type at (x, y), clamped to the map. */
    static byte tileType(World w, int x, int y) {
        x = Math.max(0, Math.min(MAP_W - 1, x));
        y = Math.max(0, Math.min(MAP_H - 1, y));
        return w.map[y * MAP_W + x];
    }

    /** Nearest cell of the other kind (water/land) along the 8 directions, up to max; max + 1 if none. */
    int shoreDistance(int x, int y, boolean wet, int max) {
        for (int d = 1; d <= max; d++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx * d, ny = y + dy * d;
                    if (!CampMap.in(nx, ny)) continue;
                    if ((type[ny * SIZE + nx] == T_WATER) != wet) return d;
                }
        return max + 1;
    }

    /** The kind of one cell of ground type t, from patch noise v and cell noise r (both 0..1). */
    static int cell(int t, double v, double r, int x, int y, int crop) {
        if (r < 0.0015 && t != T_WATER && t != T_FIELD) return K_ROCK;
        switch (t) {
            case T_WATER:   return K_DEEP;
            case T_SEED:    if (r < 0.06) return K_SEEDLING; break;
            case T_SAPLING: if (r < 0.22) return K_SAPLING; if (r < 0.26) return K_SEEDLING; break;
            case T_YOUNG:   if (r < 0.20) return K_YOUNG; if (r < 0.28) return K_SAPLING;
                            return v > 0.45 ? K_LITTER : K_TALL;
            case T_TREE:    if (r < 0.16) return K_TREE; if (r < 0.21) return K_YOUNG; if (r < 0.23) return K_SAPLING;
                            return v > 0.3 ? K_LITTER : K_GRASS;
            case T_STUMP:   if (r < 0.08) return K_STUMP; if (r < 0.10) return K_SAPLING; return v > 0.4 ? K_TALL : K_GRASS;
            case T_FIELD:   if (Math.floorMod(y, 2) == 1 || crop == 0) return K_TILLED;
                            return crop == 2 ? K_RIPE : K_CROP;
            case T_ORCHARD: if (Math.floorMod(x, 6) == 0 && Math.floorMod(y, 5) == 0) return K_FRUIT; break;
            default: break;
        }
        return v > 0.66 ? K_TALL : v < 0.12 && r < 0.5 ? K_EARTH : K_GRASS;
    }

    // ---- smooth value noise: random corners every `cell` metres, blended between ----------
    static double noise(long seed, int x, int y, int cell) {
        int gx = Math.floorDiv(x, cell), gy = Math.floorDiv(y, cell);
        double fx = (x - gx * (double) cell) / cell, fy = (y - gy * (double) cell) / cell;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = corner(seed, gx, gy), b = corner(seed, gx + 1, gy);
        double c = corner(seed, gx, gy + 1), d = corner(seed, gx + 1, gy + 1);
        return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy;
    }
    /** Value noise at grid corner (gx, gy), 0..1. */
    static double corner(long seed, int gx, int gy) { return CampMap.unit(CampMap.hash(seed, gx, gy)); }
}
