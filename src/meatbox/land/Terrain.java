package meatbox.land;

import meatbox.core.Rng;
import meatbox.core.World;

import java.util.PriorityQueue;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  TERRAIN  -  hills, valleys, rivers, lakes and marsh, made once per world.
 * =============================================================================
 *  generate(), with the land's own random numbers (w.landRng), so the people's
 *  draws do not depend on how the land was made:
 *
 *    1 height   four layers of smooth random bumps (8, 4, 2 and 1 km across)
 *               plus a gentle tilt, scaled to BASE_M .. BASE_M + RELIEF_M.
 *    2 water    rain runs downhill. Hollows are filled first ("priority flood",
 *               Barnes et al. 2014), which also gives every tile a way down to
 *               the map's edge. A hollow deeper than LAKE_M holds a lake. Each
 *               tile counts the tiles that drain through it (w.flow); the
 *               RIVER_PCT with the most become river.
 *    3 ground   what the land is (G_xxx): floodplain beside a big river, marsh
 *               where flat land is wet, hillside where it is steep, upland on
 *               the high ground, crag where it is both, lowland elsewhere.
 *    4 soil     how fertile each ground kind is (SOIL_PCT), +-15 % per tile.
 *    5 forest   which tiles start wooded (FOREST_PCT by ground kind, then the
 *               old 4-pass clumping), and how much wood each can carry.
 *
 *  climate() then sets each tile's temperature from its height (LAPSE: 0.65 C
 *  colder per 100 m up), counted from the first camp, so the camp's weather
 *  is still Config's CLIM_ numbers and a camp moved up a hill is colder.
 *
 *  FOR MAPS: the read-only helpers at the bottom (kind, elevAt, cell...) let a
 *  view draw this land at any scale, down to a metre, without changing it.
 *  cell() says what is at one spot (a tree, reeds, rock, open water...) and
 *  gives the same answer every time it is asked, so a camp map can be drawn
 *  at 1-2 m a character and still match the 500 m tiles.
 */
public final class Terrain {
    private Terrain() {}

    // ground kinds (w.ground). Water first, so  ground < G_MARSH  means water.
    public static final byte G_RIVER = 0, G_LAKE = 1, G_MARSH = 2, G_FLOOD = 3, G_LOW = 4,
                             G_SLOPE = 5, G_UPLAND = 6, G_CRAG = 7;
    public static final int NG = 8;
    public static final String[] G_NAME = {"river", "lake", "marsh", "floodplain", "lowland", "hillside", "upland", "crag"};

    /** Is tile i open water (river or lake)? */
    public static boolean wet(World w, int i) { return w.ground[i] <= G_LAKE; }

    // =====================================================================================
    //  MAKING THE LAND
    // =====================================================================================
    public static void generate(World w) {
        Rng r = w.landRng;
        double[] e = height(r);
        int[] filled = new int[MAP_SIZE];
        int[] order = drain(w, e, filled);
        // heights in whole metres
        for (int i = 0; i < MAP_SIZE; i++) w.elev[i] = (short) Math.round(e[i]);
        // flow: each tile adds itself and everything above it to the tile it drains to
        for (int i = 0; i < MAP_SIZE; i++) w.flow[i] = 1;
        for (int k = MAP_SIZE - 1; k >= 0; k--) {
            int i = order[k], d = w.downhill[i];
            if (d >= 0) w.flow[i + DIR_DY[d] * MAP_W + DIR_DX[d]] += w.flow[i];
        }
        // the RIVER_PCT biggest flows are river, and never a trickle
        int[] f = w.flow.clone();
        java.util.Arrays.sort(f);
        int riverMin = Math.max(RIVER_MIN_FLOW, f[MAP_SIZE - MAP_SIZE * RIVER_PCT / 100]);
        // lakes: the deepest hollows, at least LAKE_M deep, at most LAKE_PCT of the map.
        // Shallower hollows the river has cut its way out of (they stay land).
        int[] depth = new int[MAP_SIZE];
        for (int i = 0; i < MAP_SIZE; i++) depth[i] = filled[i] - w.elev[i];
        int[] ds = depth.clone();
        java.util.Arrays.sort(ds);
        int lakeMin = Math.max(LAKE_M, ds[MAP_SIZE - 1 - MAP_SIZE * LAKE_PCT / 100] + 1);
        for (int i = 0; i < MAP_SIZE; i++) {
            int x = i & (MAP_W - 1), y = i >>> 6;
            int s = 0;
            for (int d = 1; d < 8; d += 2) {                                // 4 neighbours (N, W, E, S)
                int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                if (Integer.compareUnsigned(nx, MAP_W) >= 0 || Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
                s = Math.max(s, Math.abs(w.elev[ny * MAP_W + nx] - w.elev[i]));
            }
            w.slope[i] = (byte) Math.min(100, s * 100 / 500);              // rise over 500 m
            if (depth[i] >= lakeMin) w.ground[i] = G_LAKE;
            else if (w.flow[i] >= riverMin) w.ground[i] = G_RIVER;
            else w.ground[i] = -1;                                          // land: decided below
        }
        landKinds(w, r, riverMin);
        forest(w, r);
        w.waterMoved = w.treesMoved = true;
    }

    /** Smooth random bumps at 4 sizes, plus a tilt, scaled to BASE_M..BASE_M+RELIEF_M. */
    static double[] height(Rng r) {
        double[] e = new double[MAP_SIZE];
        int[] cell = {16, 8, 4, 2};
        double[] amp = {1.0, 0.5, 0.25, 0.12};
        for (int o = 0; o < cell.length; o++) {
            int c = cell[o], gw = MAP_W / c + 2, gh = MAP_H / c + 2;
            double[] g = new double[gw * gh];
            for (int k = 0; k < g.length; k++) g[k] = r.below(10000) / 10000.0;
            for (int y = 0; y < MAP_H; y++)
                for (int x = 0; x < MAP_W; x++) {
                    double fx = (double) x / c, fy = (double) y / c;
                    int gx = (int) fx, gy = (int) fy;
                    double tx = smooth(fx - gx), ty = smooth(fy - gy);
                    double a = g[gy * gw + gx], b = g[gy * gw + gx + 1];
                    double cc = g[(gy + 1) * gw + gx], d = g[(gy + 1) * gw + gx + 1];
                    e[y * MAP_W + x] += amp[o] * ((a + (b - a) * tx) * (1 - ty) + (cc + (d - cc) * tx) * ty);
                }
        }
        // a tilt: one side of the map is the high country, the other the lowland
        double ang = r.below(360) * Math.PI / 180, tilt = 0.6;
        for (int i = 0; i < MAP_SIZE; i++) {
            double u = ((i & (MAP_W - 1)) - MAP_W / 2.0) / MAP_W, v = ((i >>> 6) - MAP_H / 2.0) / MAP_W;
            e[i] += tilt * (u * Math.cos(ang) + v * Math.sin(ang));
        }
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (double v : e) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
        for (int i = 0; i < MAP_SIZE; i++) {
            double t = (e[i] - lo) / (hi - lo);
            e[i] = BASE_M + RELIEF_M * t * t * (1.4 - 0.4 * t);           // flatter lowland, steeper tops
        }
        return e;
    }

    /** Smoothstep: eases 0..1 so blended noise has no creases. */
    static double smooth(double t) { return t * t * (3 - 2 * t); }

    /**
     * Priority flood from the map's edge: always take the lowest tile reached so
     * far; each new neighbour drains into the tile that reached it. A neighbour
     * lower than that tile is a hollow: it is filled up to the rim (filled[]).
     * Returns the tiles in the order reached (downstream first).
     */
    static int[] drain(World w, double[] e, int[] filled) {
        int[] order = new int[MAP_SIZE];
        int n = 0;
        boolean[] seen = new boolean[MAP_SIZE];
        double[] level = new double[MAP_SIZE];
        PriorityQueue<long[]> q = new PriorityQueue<>((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        for (int i = 0; i < MAP_SIZE; i++) {
            int x = i & (MAP_W - 1), y = i >>> 6;
            if (x == 0 || y == 0 || x == MAP_W - 1 || y == MAP_H - 1) {
                seen[i] = true;
                level[i] = e[i];
                w.downhill[i] = -1;                                         // runs off the map
                q.add(new long[] {Math.round(level[i] * 1000), i});
            }
        }
        while (!q.isEmpty()) {
            int i = (int) q.poll()[1];
            order[n++] = i;
            int x = i & (MAP_W - 1), y = i >>> 6;
            for (int d = 0; d < 8; d++) {
                int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                if (Integer.compareUnsigned(nx, MAP_W) >= 0 || Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
                int j = ny * MAP_W + nx;
                if (seen[j]) continue;
                seen[j] = true;
                level[j] = Math.max(e[j], level[i] + 0.001);                // fill a hollow to just above its outlet
                w.downhill[j] = (byte) (7 - d);                             // the opposite direction: back to i
                q.add(new long[] {Math.round(level[j] * 1000), j});
            }
        }
        for (int i = 0; i < MAP_SIZE; i++) filled[i] = (int) Math.round(level[i]);
        return order;
    }

    /** Land tiles: floodplain, marsh, hillside, upland, crag or lowland; then moisture and soil. */
    static void landKinds(World w, Rng r, int riverMin) {
        int[] hs = new int[MAP_SIZE], ss = new int[MAP_SIZE];
        for (int i = 0; i < MAP_SIZE; i++) { hs[i] = w.elev[i]; ss[i] = w.slope[i]; }
        java.util.Arrays.sort(hs);
        java.util.Arrays.sort(ss);
        int high = hs[MAP_SIZE * 80 / 100], steep = Math.max(3, ss[MAP_SIZE * 78 / 100]), crag = Math.max(6, ss[MAP_SIZE * 95 / 100]);
        int[] dw = waterDistance(w);
        for (int i = 0; i < MAP_SIZE; i++) {
            if (w.ground[i] >= 0) continue;
            boolean bigRiverNext = false, waterNext = dw[i] <= 1;
            int x = i & (MAP_W - 1), y = i >>> 6;
            for (int d = 0; d < 8; d++) {
                int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                if (Integer.compareUnsigned(nx, MAP_W) >= 0 || Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
                int j = ny * MAP_W + nx;
                if (w.ground[j] == G_RIVER && w.flow[j] >= riverMin * 3) bigRiverNext = true;
            }
            int s = w.slope[i];
            byte g;
            if (s >= crag && w.elev[i] >= hs[MAP_SIZE / 2]) g = G_CRAG;
            else if (s >= steep) g = G_SLOPE;
            else if (w.elev[i] >= high) g = G_UPLAND;
            else if (bigRiverNext && s < steep / 2 + 1) g = G_FLOOD;
            else if (waterNext && s <= 1 && w.flow[i] >= riverMin / 3) g = G_MARSH;   // flat, wet, collecting water
            else g = G_LOW;
            w.ground[i] = g;
        }
        for (int i = 0; i < MAP_SIZE; i++) {
            int g = w.ground[i];
            int m = g <= G_LAKE ? 100 : g == G_MARSH ? 90 : Math.max(10, 75 - 12 * dw[i]);
            if (g == G_FLOOD) m = Math.max(m, 75);
            if (g == G_SLOPE || g == G_CRAG) m -= 15;                        // water runs off
            w.moist[i] = (byte) Math.max(5, Math.min(100, m));
            int soil = g <= G_LAKE ? 0 : SOIL_FULL * SOIL_PCT[g] / 100 * (85 + r.below(31)) / 100;
            w.soilMax[i] = w.soil[i] = (char) Math.min(SOIL_FULL, soil);
        }
    }

    /** Chessboard steps to the nearest river or lake tile (0 on water). */
    public static int[] waterDistance(World w) {
        short[] d = new short[MAP_SIZE];
        for (int i = 0; i < MAP_SIZE; i++) d[i] = w.ground[i] >= 0 && w.ground[i] <= G_LAKE ? 0 : meatbox.mind.Mind.FAR;
        meatbox.mind.Mind.flood(d);
        int[] out = new int[MAP_SIZE];
        for (int i = 0; i < MAP_SIZE; i++) out[i] = d[i];
        return out;
    }

    /** Which tiles start as forest, clumped as v0.1 did it; water tiles; the wood on each. */
    static void forest(World w, Rng r) {
        for (int i = 0; i < MAP_SIZE; i++)
            w.map[i] = r.below(100) < FOREST_PCT[w.ground[i]] ? T_TREE : T_GRASS;
        for (int pass = 0; pass < 4; pass++) {
            for (int i = 0; i < MAP_SIZE; i++) {
                int n = w.countTrees(i & (MAP_W - 1), i >>> 6);
                boolean tree = n >= 5 || (n >= 4 && w.map[i] == T_TREE);
                if (FOREST_PCT[w.ground[i]] == 0) tree = false;
                w.map2[i] = tree ? T_TREE : T_GRASS;
            }
            System.arraycopy(w.map2, 0, w.map, 0, MAP_SIZE);
        }
        for (int i = 0; i < MAP_SIZE; i++) {
            int g = w.ground[i];
            if (g <= G_LAKE) { w.map[i] = T_WATER; w.woodCap[i] = 0; w.woodStock[i] = 0; continue; }
            w.woodCap[i] = (int) ((long) WOOD_CAP * WOOD_PCT[g] / 100 * (50 + 50 * w.soilMax[i] / SOIL_REF) / 100);
            w.woodStock[i] = w.map[i] == T_TREE ? w.woodCap[i] * (70 + r.below(31)) / 100 : 0;
        }
    }

    /**
     * Each tile's temperature against the first camp (LAPSE per 100 m), with
     * marsh and floodplain a little colder at night (frost pockets) and crags
     * in the wind.
     */
    public static void climate(World w) {
        int ref = w.elev[w.homeY * MAP_W + w.homeX];
        for (int i = 0; i < MAP_SIZE; i++) {
            int off = -(w.elev[i] - ref) * LAPSE / 100;                     // metres x 0.65 hundredths C
            int g = w.ground[i];
            if (g == G_MARSH || g == G_FLOOD) off -= 50;
            if (g == G_CRAG) off -= 50;
            w.tempOff[i] = (short) off;
        }
        int h = w.homeY * MAP_W + w.homeX, base = w.tempOff[h];
        for (int i = 0; i < MAP_SIZE; i++) w.tempOff[i] -= base;            // the first camp is 0 exactly
    }

    // =====================================================================================
    //  READING THE LAND (for maps and text; nothing here changes the world)
    // =====================================================================================
    /** Ground kind of a tile (G_xxx). */
    public static int kind(World w, int tile) { return w.ground[tile]; }

    /** Height in metres at any point, given in metres from the map's north-west corner (smooth between tile centres). */
    public static int elevAt(World w, int mx, int my) {
        double fx = Math.max(0, Math.min(MAP_W - 1.001, mx / 500.0 - 0.5));
        double fy = Math.max(0, Math.min(MAP_H - 1.001, my / 500.0 - 0.5));
        int x = (int) fx, y = (int) fy;
        double tx = fx - x, ty = fy - y;
        double a = w.elev[y * MAP_W + x], b = w.elev[y * MAP_W + x + 1];
        double c = w.elev[(y + 1) * MAP_W + x], d = w.elev[(y + 1) * MAP_W + x + 1];
        return (int) Math.round((a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty);
    }

    /** Standing wood as % of what old forest here would carry. */
    public static int woodPct(World w, int tile) {
        return w.woodCap[tile] == 0 ? 0 : (int) Math.min(100, (long) w.woodStock[tile] * 100 / w.woodCap[tile]);
    }

    /** Soil fertility, % of SOIL_REF (good lowland = 100). */
    public static int soilPct(World w, int tile) { return w.soil[tile] * 100 / SOIL_REF; }

    /** River width in metres, from the land draining into it (a 3 km2 stream ~3 m, the map's main river ~40 m). */
    public static int riverWidth(World w, int tile) {
        if (w.ground[tile] != G_RIVER) return 0;
        return Math.max(2, (int) Math.round(1.2 * Math.sqrt(w.flow[tile] * 0.25 * 10)));   // ~ sqrt(km2) (Leopold & Maddock 1953 hydraulic geometry)
    }

    /** "lowland, 142 m, soil 83 %, wood 64 %" */
    public static String describe(World w, int tile) {
        StringBuilder sb = new StringBuilder(G_NAME[w.ground[tile]]).append(", ").append(w.elev[tile]).append(" m");
        if (w.ground[tile] == G_RIVER) sb.append(", ").append(riverWidth(w, tile)).append(" m wide");
        if (!wet(w, tile)) sb.append(", soil ").append(soilPct(w, tile)).append(" %, wood ").append(woodPct(w, tile)).append(" %");
        return sb.toString();
    }

    // what is on one spot of ground (cell())
    public static final int C_GRASS = 0, C_TREE = 1, C_POLE = 2, C_SAPLING = 3, C_STUMP = 4, C_SHRUB = 5,
                            C_WATER = 6, C_REED = 7, C_MUD = 8, C_ROCK = 9, C_CROP = 10, C_FRUIT_TREE = 11, C_BARE = 12;
    public static final int NC = 13;
    public static final String[] C_NAME = {"grass", "tree", "pole wood", "sapling", "stump", "shrub",
                                           "water", "reeds", "mud", "rock", "crop", "fruit tree", "bare earth"};

    /**
     * What is at one spot, given in metres from the map's north-west corner
     * (C_xxx). The tile sets the mix (how wooded, how wet, how rocky); a fixed
     * hash of the world's seed and the spot picks which, with a little clumping,
     * so asking twice gives the same answer and neighbouring tiles join up.
     * A river runs through its tile as a band (riverWidth) from where the water
     * comes in to where it leaves; the rest of a river tile is bank.
     */
    public static int cell(World w, int mx, int my) {
        if (mx < 0 || my < 0 || mx >= MAP_W * 500 || my >= MAP_H * 500) return C_GRASS;
        int tx = mx / 500, ty = my / 500, t = ty * MAP_W + tx;
        int g = w.ground[t];
        int n = noise(w.seed, mx, my);                                      // 0..9999, clumped at ~8 m
        int h = hash(w.seed, mx, my) % 10000;                               // 0..9999, every metre its own
        if (g == G_LAKE) return shore(w, mx, my, t) ? (h < 5000 ? C_REED : C_MUD) : C_WATER;
        if (g == G_RIVER) {
            int d = riverDist(w, mx, my, t), half = riverWidth(w, t) / 2 + 1;
            if (d <= half) return C_WATER;
            if (d <= half + 3) return h < 3000 ? C_REED : h < 4500 ? C_MUD : C_GRASS;
        }
        int st = w.map[t];
        if (st == T_FIELD) return (my % 4 == 0) ? C_BARE : C_CROP;          // furrows between rows
        if (st == T_ORCHARD) return (mx % 7 == 0 && my % 7 == 0) ? C_FRUIT_TREE : C_GRASS;
        if (g == G_MARSH) {
            if (n < 1500) return C_WATER;
            if (n < 5500) return C_REED;
        }
        if (g == G_CRAG && n > 6000) return C_ROCK;
        if (g == G_UPLAND && h < 300) return C_ROCK;
        int cover = woodPct(w, t) * 100;                                    // share of ground under trees, x100
        if (st == T_STUMP) return h < 1200 ? C_STUMP : n < cover + 1500 ? C_SAPLING : C_GRASS;
        if (n < cover) {
            if (st == T_TREE) return h < 8500 ? C_TREE : C_POLE;
            if (st == T_YOUNG) return h < 3000 ? C_TREE : C_POLE;
            return C_SAPLING;
        }
        if (n < cover + 800) return C_SHRUB;                                // wood edge
        return C_GRASS;
    }

    /** Metres from the river's line through tile t: from the side the water comes in to the side it leaves. */
    static int riverDist(World w, int mx, int my, int t) {
        int tx = t & (MAP_W - 1), ty = t >>> 6;
        double cx = tx * 500 + 250, cy = ty * 500 + 250;
        double best = Double.MAX_VALUE;
        int d = w.downhill[t];
        double[] out = d >= 0 ? new double[] {cx + DIR_DX[d] * 250, cy + DIR_DY[d] * 250} : new double[] {cx, cy};
        best = Math.min(best, segDist(mx, my, cx, cy, out[0], out[1]));
        boolean in = false;
        for (int k = 0; k < 8; k++) {                                       // every river tile that drains into this one
            int nx = tx + DIR_DX[k], ny = ty + DIR_DY[k];
            if (Integer.compareUnsigned(nx, MAP_W) >= 0 || Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
            int j = ny * MAP_W + nx;
            if (w.ground[j] > G_LAKE || w.downhill[j] != 7 - k) continue;
            best = Math.min(best, segDist(mx, my, cx, cy, cx + DIR_DX[k] * 250, cy + DIR_DY[k] * 250));
            in = true;
        }
        if (!in) best = Math.min(best, Math.hypot(mx - cx, my - cy));     // the spring
        // a gentle wiggle so the line is not ruler-straight
        best += (noise(w.seed ^ 0x77, mx / 3, my / 3) - 5000) / 1000.0;
        return (int) Math.max(0, best);
    }

    /** Distance from point (px, py) to the segment a-b (for carving rivers along their course). */
    static double segDist(double px, double py, double ax, double ay, double bx, double by) {
        double vx = bx - ax, vy = by - ay, len = vx * vx + vy * vy;
        double u = len == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * vx + (py - ay) * vy) / len));
        return Math.hypot(px - (ax + u * vx), py - (ay + u * vy));
    }

    /** Within ~12 m of land, on a lake tile. */
    static boolean shore(World w, int mx, int my, int t) {
        int lx = mx % 500, ly = my % 500, tx = t & (MAP_W - 1), ty = t >>> 6;
        int wob = (noise(w.seed ^ 0x55, mx, my) - 5000) / 500;              // +-10 m ragged edge
        int m = 12 + wob;
        if (lx < m && tx > 0 && w.ground[t - 1] > G_LAKE) return true;
        if (lx >= 500 - m && tx < MAP_W - 1 && w.ground[t + 1] > G_LAKE) return true;
        if (ly < m && ty > 0 && w.ground[t - MAP_W] > G_LAKE) return true;
        return ly >= 500 - m && ty < MAP_H - 1 && w.ground[t + MAP_W] > G_LAKE;
    }

    /** A fixed pseudo-random number for one spot (no state, no draws). */
    public static int hash(long seed, int x, int y) {
        long h = seed * 0x9E3779B97F4A7C15L + x * 0xC2B2AE3D27D4EB4FL + y * 0x165667B19E3779F9L;
        h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
        return (int) (h & 0x7FFFFFFF);
    }

    /** Smooth value noise 0..9999 on an 8 m lattice, so trees and reeds come in clumps. */
    public static int noise(long seed, int x, int y) {
        int gx = Math.floorDiv(x, 8), gy = Math.floorDiv(y, 8);
        double fx = smooth((x - gx * 8) / 8.0), fy = smooth((y - gy * 8) / 8.0);
        int a = hash(seed, gx, gy) % 10000, b = hash(seed, gx + 1, gy) % 10000;
        int c = hash(seed, gx, gy + 1) % 10000, d = hash(seed, gx + 1, gy + 1) % 10000;
        return (int) ((a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy);
    }
}
