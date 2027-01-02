package meatbox.land;

import meatbox.core.Rng;
import meatbox.core.World;

import java.util.PriorityQueue;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  REGION  -  the wider land around the camp: 320 x 320 km in 4 km cells.
 * =============================================================================
 *  The local map (Terrain, 64 x 24 tiles of 500 m = 32 x 12 km) is where our
 *  own people live, body by body. It is far too small for what happens between
 *  groups: a forager band ranges over 200-500 km2 [src~ Kelly 2013, Binford
 *  2001], a people over thousands, and farming spread across Europe at about
 *  1 km a year [src Ammerman & Cavalli-Sforza 1971, 1984; Pinhasi et al. 2005:
 *  0.6-1.3 km/yr]. So the neighbouring bands (society/Bands) live on this
 *  coarse map, with the local map sitting at its centre for detail.
 *
 *  Coordinates are km from our first camp (x east, y south), the same as
 *  w.bandX / w.bandY. Cell (W/2, H/2) holds the first camp.
 *
 *  generate(), with its own random numbers (from the world seed), so nothing
 *  else in the world draws differently because the region exists:
 *
 *    1 height   five layers of smooth random bumps (160 to 8 km across), a
 *               mountain range in some worlds (ridged noise), and a tilt.
 *    2 sea      in about half the worlds one side of the map is sea
 *               (10-35 % of it). The sea is what lies below sea level and is
 *               joined to the map's edge.
 *    3 the local map   the cells under the 32 x 12 km local map take its
 *               heights and ground kinds, and the land around blends into
 *               them over ~50 km, so the two maps agree.
 *    4 water    priority flood (as Terrain): lakes in deep hollows, every
 *               cell's way down (down), how much land drains through it
 *               (flow); the biggest flows are rivers.
 *    5 ground   sea, lake, marsh, floodplain, lowland, hills, upland, mountains.
 *    6 living   what each cell feeds: foragers per 100 km2 by ground, more by
 *               rivers and coasts (fish, shellfish, waterfowl) [src~ Binford
 *               2001: terrestrial foragers ~1-30 per 100 km2, aquatic ones far
 *               more; Kelly 2013], less where it is colder; and how well it
 *               takes crops (floodplain best, uplands poor, mountains none).
 *
 *  USE:  carry(w, x, y, fx)   people a band's range around (x, y) feeds
 *        landAt(w, x, y)      can a band live there (not sea or lake)
 *        travelKm(w, ...)     how far it is to walk: hills, marsh, mountains
 *                             and water make a route longer than the crow flies
 *        monthly(w)           notes when each band takes up farming
 *        yearly(w)            the farming frontier across the whole region
 *
 *  THE FARMING FRONTIER. Only the bands near us (up to MAX_BANDS) are followed
 *  as groups; the rest of the region's people are a share per cell: what part
 *  of them farm (farmShare). Farmers grow where crops grow and spread to the
 *  next cells: the wave of advance of Fisher (1937) and Skellam, as Ammerman &
 *  Cavalli-Sforza (1971, 1984) used it for the Neolithic: speed = 2 x sqrt(r D),
 *  with growth r ~3 %/yr and D chosen so open lowland gives ~1 km/yr
 *  [src Pinhasi et al. 2005: 0.6-1.3 km/yr]. Poor ground grows farmers more
 *  slowly, mountains and water not at all, so the frontier slows on hills
 *  and goes round mountains. It starts where the first band (or we) took up
 *  farming; when it reaches a foraging band, that band farms too (Bands).
 *
 *  Ice Age sea levels (the climate thread's Climate.seaLevelM) are not wired
 *  yet: the sea here is today's sea for this made-up coast.
 */
public final class Region {
    // ---- the grid --------------------------------------------------------------------
    public static final int CELL_KM = 4, W = 80, H = 80, N = W * H;
    public static final int HALF_KM = W * CELL_KM / 2;                 // 160: the map spans -160 .. +160 km

    // ---- ground kinds. Water first, so  ground <= R_LAKE  means water. -----------------
    public static final byte R_SEA = 0, R_LAKE = 1, R_MARSH = 2, R_FLOOD = 3, R_LOW = 4, R_HILL = 5,
                             R_UPLAND = 6, R_MOUNT = 7;
    public static final int NR = 8;
    public static final String[] R_NAME = {"sea", "lake", "marsh", "floodplain", "lowland", "hills", "upland", "mountains"};

    /** [src~ Binford 2001; Kelly 2013] foragers per 100 km2 a cell of this ground feeds, before rivers and coasts. */
    static final int[] DENS = {0, 0, 18, 18, 10, 6, 3, 1};
    static final int RIVER_DENS = 10;           // [src~] a river's fish and banks add this
    static final int COAST_DENS = 12;           // [src~] shellfish, fish, sea mammals, waterfowl (Yesner 1980)
    /** % of a good field's crop this ground gives (floodplain silt best; uplands cold and thin). [guess] */
    static final int[] FARM = {0, 0, 40, 130, 100, 60, 25, 0};
    /** % of the straight distance a km of this ground costs to cross on foot. [guess] */
    static final int[] COST = {400, 250, 160, 110, 100, 130, 170, 350};
    static final int RIVER_COST = 20;           // a river to ford or raft across
    public static final int RANGE_KM = 10;      // [src~ Kelly 2013] a band's range: ~300 km2 (the cells within 10 km)
    static final int LAT_COOL = 6;              // [src~] tenths of a C cooler per 100 km north (~0.6-0.7 C a degree of latitude)

    // ---- the land ---------------------------------------------------------------------
    public final short[] elev = new short[N];    // metres above sea level (sea cells below 0)
    public final byte[]  ground = new byte[N];   // R_*
    public final boolean[] river = new boolean[N], coast = new boolean[N], local = new boolean[N];
    public final int[]   flow = new int[N];      // cells draining through this one
    public final byte[]  down = new byte[N];     // direction water runs (DIR_DX/DY index), -1 = off the map or into the sea
    public final short[] dens = new short[N];    // foragers per 1,000 km2 (tenths of the per-100 km2 figure)
    public final short[] farm = new short[N];    // % farming suitability
    public final short[] warm = new short[N];    // tenths of a C warmer than the first camp
    public int homeElev, seaPct, mountPct, rivers, firstX, firstY;   // firstX/Y: the first camp's local tile

    // ---- the spread of farming (monthly) ----------------------------------------------
    public final int[] farmDay = new int[MAX_BANDS];          // day each band first farmed (0 = not yet)
    public final short[] farmX = new short[MAX_BANDS], farmY = new short[MAX_BANDS];   // where it was then
    public int usFarmDay, firstFarmDay, firstFarmX, firstFarmY;
    public int firstFarmer = Integer.MIN_VALUE;               // band, -1 = us, MIN_VALUE = nobody yet
    public final float[] farmShare = new float[N];            // share of a cell's people who farm, 0..1
    public final short[] arrive = new short[N];               // year farmers became half a cell's people (0 = not yet)
    static final double GROW = 0.03;                          // [src Ammerman & Cavalli-Sforza 1984] farmers' growth a year where crops do well
    static final double SPREAD_D = 4.0;                       // [tune] km2 a year: with GROW 2 sqrt(rD) = 0.7 km/yr, and daughter villages leaping ahead make it ~1.1

    // ---- travel distances, cached by end points ----------------------------------------
    private final long[] tKey = new long[8192];
    private final int[]  tVal = new int[8192];

    /** Used by generate(): an empty region with the tile-key cache cleared. */
    private Region() { java.util.Arrays.fill(tKey, -1L); }

    // =====================================================================================
    //  READING IT
    // =====================================================================================
    public static int cx(int xKm) { return Math.max(0, Math.min(W - 1, Math.floorDiv(xKm + HALF_KM, CELL_KM))); }
    /** Region cell row for a km offset south of the centre, clamped to the map. */
    public static int cy(int yKm) { return Math.max(0, Math.min(H - 1, Math.floorDiv(yKm + HALF_KM, CELL_KM))); }
    /** Region cell index for a km offset from the centre. */
    public static int cell(int xKm, int yKm) { return cy(yKm) * W + cx(xKm); }
    /** km of a cell's centre. */
    public static int kmX(int c) { return (c % W) * CELL_KM - HALF_KM + CELL_KM / 2; }
    /** km south of the map centre, of cell c's centre. */
    public static int kmY(int c) { return (c / W) * CELL_KM - HALF_KM + CELL_KM / 2; }

    /** Is (xKm, yKm) land (not lake or sea)? True when there is no region map. */
    public static boolean landAt(World w, int xKm, int yKm) {
        return w.region == null || w.region.ground[cell(xKm, yKm)] > R_LAKE;
    }

    /** Words for the ground at (xKm, yKm), for the windows. */
    public static String groundAt(World w, int xKm, int yKm) {
        if (w.region == null) return "land";
        int c = cell(xKm, yKm);
        Region g = w.region;
        String s = R_NAME[g.ground[c]];
        if (g.river[c] && g.ground[c] > R_LAKE) s += ", river";
        if (g.coast[c]) s += ", shore";
        return s;
    }

    /**
     * People a band's range around (x, y) feeds: every cell within RANGE_KM, its
     * foragers per km2 times its 16 km2. fx is the band's food effect
     * (Techs.FX_FORAGE, 100 = foraging): farming multiplies the yield of the
     * ground that takes crops.
     */
    public static int carry(World w, int xKm, int yKm, int fx) {
        Region g = w.region;
        if (g == null) return 45 * Math.max(100, fx) / 100;
        int ccx = cx(xKm), ccy = cy(yKm), rc = RANGE_KM / CELL_KM + 1;
        long sum = 0;                                              // people x 100,000
        for (int y = ccy - rc; y <= ccy + rc; y++)
            for (int x = ccx - rc; x <= ccx + rc; x++) {
                if (x < 0 || y < 0 || x >= W || y >= H) continue;
                int dx = (x - ccx) * CELL_KM, dy = (y - ccy) * CELL_KM;
                if (dx * dx + dy * dy > RANGE_KM * RANGE_KM) continue;
                int c = y * W + x;
                long food = 100 + (long) (Math.max(100, fx) - 100) * g.farm[c] / 100;
                sum += (long) g.dens[c] * CELL_KM * CELL_KM * food;     // dens is per 1,000 km2
            }
        return (int) (sum / 100_000);
    }

    /**
     * km on foot from (x1, y1) to (x2, y2): the straight line, each stretch
     * counted by what it crosses (COST): hills, marsh, a lake or sea crossing
     * and mountains all make the way longer. Cached by end points.
     */
    public static int travelKm(World w, int x1, int y1, int x2, int y2) {
        double straight = Math.hypot(x2 - x1, y2 - y1);
        Region g = w.region;
        if (g == null || straight < 1) return (int) straight;
        // the same route either way round: order the ends
        if (x1 > x2 || (x1 == x2 && y1 > y2)) { int t = x1; x1 = x2; x2 = t; t = y1; y1 = y2; y2 = t; }
        long key = ((long) (x1 + 512) << 30) | ((long) (y1 + 512) << 20) | ((long) (x2 + 512) << 10) | (y2 + 512);
        int slot = (int) ((key * 0x9E3779B97F4A7C15L) >>> 51);
        if (g.tKey[slot] == key) return g.tVal[slot];
        int steps = Math.max(1, (int) (straight / 2));
        long cost = 0;
        for (int s = 0; s < steps; s++) {
            double t = (s + 0.5) / steps;
            int c = cell((int) Math.round(x1 + (x2 - x1) * t), (int) Math.round(y1 + (y2 - y1) * t));
            cost += COST[g.ground[c]] + (g.river[c] && g.ground[c] > R_LAKE ? RIVER_COST : 0);
        }
        int v = (int) (straight * cost / steps / 100);
        g.tKey[slot] = key; g.tVal[slot] = v;
        return v;
    }

    // =====================================================================================
    //  MAKING IT (once, after the local map and the first camp)
    // =====================================================================================
    public static Region generate(World w) {
        Region g = new Region();
        Rng r = new Rng(w.seed ^ 0x2E610CA1L);
        g.firstX = w.homeX; g.firstY = w.homeY;
        double[] t = new double[N];
        int[] sizes = {40, 20, 10, 5, 2};                              // cells: 160, 80, 40, 20, 8 km
        double[] amp = {1.0, 0.5, 0.25, 0.13, 0.06};
        for (int o = 0; o < sizes.length; o++) {
            double[] n = noise(r, sizes[o]);
            for (int i = 0; i < N; i++) t[i] += amp[o] * n[i];
        }
        // mountains: a ridged layer where a broad mask says this is mountain country
        boolean range = r.below(100) < 60;
        double[] mask = noise(r, 30), ridge = noise(r, 12);
        if (range) for (int i = 0; i < N; i++) {
            double m = Math.max(0, Math.min(1, (mask[i] - 0.45) / 0.25));
            double rr = 1 - Math.abs(2 * ridge[i] - 1);
            t[i] += 0.9 * m * rr * rr;
        }
        // a tilt; in some worlds steep enough that one side is sea
        double ang = r.below(360) * Math.PI / 180;
        boolean sea = r.below(100) < 55;
        double tilt = sea ? 0.9 : 0.4;
        for (int i = 0; i < N; i++) {
            double u = (i % W) / (double) W - 0.5, v = (i / W) / (double) H - 0.5;
            t[i] += tilt * (u * Math.cos(ang) + v * Math.sin(ang));
        }
        // sea level: the seaPct lowest share of the map, if joined to the edge
        double[] sorted = t.clone();
        java.util.Arrays.sort(sorted);
        int seaTarget = sea ? 10 + r.below(26) : 0;
        double sl = seaTarget == 0 ? sorted[0] - 1 : sorted[N * seaTarget / 100];
        double hi = sorted[N - 1];
        // the first camp is on dry land: nothing within 30 km of it is below sea level
        for (int i = 0; i < N; i++) {
            int dx = kmX(i), dy = kmY(i);
            if (dx * dx + dy * dy <= 30 * 30 && t[i] <= sl) t[i] = sl + (hi - sl) * 0.02;
        }
        // land heights by rank, to a usual spread of land [src~ hypsometry of temperate Europe:
        // about half under 200 m, three quarters under 500 m, mountains only in the top few %]
        boolean[] below = new boolean[N];
        Integer[] rank = new Integer[N];
        int nLand = 0;
        for (int i = 0; i < N; i++) if (t[i] > sl) rank[nLand++] = i;
        final double[] tt = t;
        java.util.Arrays.sort(rank, 0, nLand, (a, b) -> Double.compare(tt[a], tt[b]));
        for (int k = 0; k < nLand; k++) g.elev[rank[k]] = (short) Math.round(hypso((k + 0.5) / nLand, range));
        for (int i = 0; i < N; i++) {
            if (t[i] > sl) continue;
            {
                below[i] = true;
                g.elev[i] = (short) Math.round(-10 - 150 * (sl - t[i]) / Math.max(1e-9, sl - sorted[0]));
            }
        }
        // the sea: below sea level and joined to the edge (other low ground is a basin: land)
        java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
        for (int i = 0; i < N; i++) {
            int x = i % W, y = i / W;
            if ((x == 0 || y == 0 || x == W - 1 || y == H - 1) && below[i]) { g.ground[i] = R_SEA; q.add(i); }
            else g.ground[i] = -1;
        }
        while (!q.isEmpty()) {
            int i = q.poll(), x = i % W, y = i / W;
            for (int d = 1; d < 8; d += 2) {
                int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                int j = ny * W + nx;
                if (below[j] && g.ground[j] != R_SEA) { g.ground[j] = R_SEA; q.add(j); }
            }
        }
        for (int i = 0; i < N; i++) if (g.ground[i] != R_SEA && g.elev[i] < 2) g.elev[i] = 2;
        localMap(w, g);
        water(g);
        kinds(w, g);
        living(g);
        return g;
    }

    /** Height (m) of the land at rank q (0 lowest .. 1 highest). A world with a mountain range reaches 2,500 m, without 1,500. */
    static double hypso(double q, boolean range) {
        if (q < 0.5) return 5 + 195 * Math.pow(q / 0.5, 1.3);
        if (q < 0.8) return 200 + 300 * (q - 0.5) / 0.3;
        if (q < 0.95) return 500 + 500 * (q - 0.8) / 0.15;
        return 1000 + (range ? 1500 : 500) * Math.pow((q - 0.95) / 0.05, 1.5);
    }

    /** Smooth random bumps cs cells across, 0..1 (as Terrain.height). */
    static double[] noise(Rng r, int cs) {
        int gw = W / cs + 2, gh = H / cs + 2;
        double[] gr = new double[gw * gh], e = new double[N];
        for (int k = 0; k < gr.length; k++) gr[k] = r.below(10000) / 10000.0;
        for (int y = 0; y < H; y++)
            for (int x = 0; x < W; x++) {
                double fx = (double) x / cs, fy = (double) y / cs;
                int gx = (int) fx, gy = (int) fy;
                double tx = Terrain.smooth(fx - gx), ty = Terrain.smooth(fy - gy);
                double a = gr[gy * gw + gx], b = gr[gy * gw + gx + 1];
                double c = gr[(gy + 1) * gw + gx], d = gr[(gy + 1) * gw + gx + 1];
                e[y * W + x] = (a + (b - a) * tx) * (1 - ty) + (c + (d - c) * tx) * ty;
            }
        return e;
    }

    /** km east / south of the first camp of local tile (x, y)'s centre. */
    public static double localKmX(Region g, int x) { return (x - g.firstX) * TILE_KM; }
    /** km south of the first camp of local tile row y's centre. */
    public static double localKmY(Region g, int y) { return (y - g.firstY) * TILE_KM; }
    static final double TILE_KM = 0.5;

    /**
     * The cells under the local map take its mean heights and ground; land
     * within ~50 km blends toward the local map's mean height, so the camp's
     * valley is not a cliff in the wider map.
     */
    static void localMap(World w, Region g) {
        long[] sumE = new long[N];
        int[][] kinds = new int[N][Terrain.NG];
        int[] tiles = new int[N];
        long all = 0;
        for (int i = 0; i < MAP_SIZE; i++) {
            int c = cell((int) Math.floor(localKmX(g, i % MAP_W) + 0.25), (int) Math.floor(localKmY(g, i / MAP_W) + 0.25));
            sumE[c] += w.elev[i];
            kinds[c][w.ground[i]]++;
            tiles[c]++;
            all += w.elev[i];
        }
        int mean = (int) (all / MAP_SIZE);
        g.homeElev = w.elev[w.homeY * MAP_W + w.homeX];
        for (int i = 0; i < N; i++) {
            if (tiles[i] > 0) {
                g.local[i] = true;
                g.elev[i] = (short) (sumE[i] / tiles[i]);
                continue;
            }
            if (g.ground[i] == R_SEA) continue;
            double d = Math.hypot(kmX(i), kmY(i));
            double k = Math.max(0, Math.min(1, 1 - (d - 16) / 36));
            if (k > 0) g.elev[i] = (short) Math.max(2, Math.round(g.elev[i] * (1 - k) + mean * k));
        }
        g.localKinds = kinds;
        g.localTiles = tiles;
    }
    private int[][] localKinds;
    private int[] localTiles;

    /** Priority flood from the sea and the map's edge: lakes, the way down, flow, rivers. */
    static void water(Region g) {
        int[] order = new int[N];
        int n = 0;
        boolean[] seen = new boolean[N];
        double[] level = new double[N];
        PriorityQueue<long[]> q = new PriorityQueue<>((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        for (int i = 0; i < N; i++) {
            int x = i % W, y = i / W;
            if (g.ground[i] == R_SEA || x == 0 || y == 0 || x == W - 1 || y == H - 1) {
                seen[i] = true;
                level[i] = g.elev[i];
                g.down[i] = -1;
                q.add(new long[] {Math.round(level[i] * 1000), i});
            }
        }
        while (!q.isEmpty()) {
            int i = (int) q.poll()[1];
            order[n++] = i;
            int x = i % W, y = i / W;
            for (int d = 0; d < 8; d++) {
                int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                int j = ny * W + nx;
                if (seen[j]) continue;
                seen[j] = true;
                level[j] = Math.max(g.elev[j], level[i] + 0.001);
                g.down[j] = (byte) (7 - d);
                q.add(new long[] {Math.round(level[j] * 1000), j});
            }
        }
        for (int i = 0; i < N; i++) g.flow[i] = g.ground[i] == R_SEA ? 0 : 1;
        for (int k = N - 1; k >= 0; k--) {
            int i = order[k], d = g.down[i];
            if (d >= 0 && g.ground[i] != R_SEA) g.flow[i + DIR_DY[d] * W + DIR_DX[d]] += g.flow[i];
        }
        // lakes: hollows 20 m deep or more, at most 3 % of the land, deepest first
        int land = 0;
        for (int i = 0; i < N; i++) if (g.ground[i] != R_SEA) land++;
        Integer[] hollow = new Integer[N];
        int nh = 0;
        for (int i = 0; i < N; i++)                         // not in the valley blended into the local map
            if (g.ground[i] != R_SEA && !g.local[i] && level[i] - g.elev[i] >= 20 && Math.hypot(kmX(i), kmY(i)) > 52) hollow[nh++] = i;
        java.util.Arrays.sort(hollow, 0, nh, (a, b) -> Double.compare(level[b] - g.elev[b], level[a] - g.elev[a]));
        for (int k = 0; k < Math.min(nh, land * 3 / 100); k++) g.ground[hollow[k]] = R_LAKE;
        // rivers: the biggest flows (7 % of the land), and at least 12 cells (~200 km2) of catchment
        int[] f = new int[land];
        int m = 0;
        for (int i = 0; i < N; i++) if (g.ground[i] != R_SEA) f[m++] = g.flow[i];
        java.util.Arrays.sort(f);
        int riverMin = Math.max(12, f[Math.max(0, land - 1 - land * 7 / 100)]);
        for (int i = 0; i < N; i++) if (g.ground[i] < 0 || g.ground[i] > R_LAKE) g.river[i] = g.flow[i] >= riverMin && !g.local[i];
    }

    /** Land cells: marsh, floodplain, lowland, hills, upland, mountains; the local map's own. */
    static void kinds(World w, Region g) {
        for (int i = 0; i < N; i++) {
            if (g.ground[i] == R_SEA || g.ground[i] == R_LAKE) continue;
            int x = i % W, y = i / W, slope = 0;
            boolean wetNext = false;
            for (int d = 0; d < 8; d++) {
                int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                int j = ny * W + nx;
                if (d % 2 == 1) slope = Math.max(slope, Math.abs(g.elev[j] - g.elev[i]) / CELL_KM);   // m per km
                if (g.ground[j] == R_SEA || g.ground[j] == R_LAKE) wetNext = true;
            }
            g.coast[i] = wetNext;
            if (g.local[i]) {                                  // what the local map says
                int[] k = g.localKinds[i];
                if (k[Terrain.G_RIVER] > 0) g.river[i] = true;
                int lake = k[Terrain.G_LAKE], best = Terrain.G_LOW;
                for (int t = Terrain.G_MARSH; t < Terrain.NG; t++) if (k[t] > k[best]) best = t;
                boolean home = cell(0, 0) == i;
                if (!home && lake * 2 > g.localTiles[i]) g.ground[i] = R_LAKE;
                else g.ground[i] = best == Terrain.G_MARSH ? R_MARSH : best == Terrain.G_FLOOD ? R_FLOOD
                        : best == Terrain.G_LOW ? R_LOW : R_HILL;
                if (lake > 0 && g.ground[i] != R_LAKE) g.coast[i] = true;
                if (home && !g.river[i] && !g.coast[i]) g.river[i] = true;   // the first camp is always beside water (Camp)
                continue;
            }
            int e = g.elev[i];
            byte k;
            if (e >= 1400 || (e >= 900 && slope >= 60)) k = R_MOUNT;
            else if (e >= 600) k = R_UPLAND;
            else if (e >= 300 || slope >= 30) k = R_HILL;
            else if (g.river[i] && slope < 8) k = R_FLOOD;
            else if ((wetNext || g.river[i]) && slope < 5 && e < 80) k = R_MARSH;
            else k = R_LOW;
            g.ground[i] = k;
        }
        // lakes and sea touching land: the shore
        for (int i = 0; i < N; i++) if (g.ground[i] == R_LAKE && !g.local[i]) g.river[i] = false;
        int seaCells = 0, mount = 0;
        for (int i = 0; i < N; i++) {
            if (g.ground[i] == R_SEA) seaCells++;
            if (g.ground[i] == R_MOUNT) mount++;
            if (g.river[i]) g.rivers++;
        }
        g.seaPct = seaCells * 100 / N;
        g.mountPct = mount * 100 / N;
        g.localKinds = null; g.localTiles = null;
    }

    /** Warmth, what foragers can live on, what fields would give. */
    static void living(Region g) {
        for (int i = 0; i < N; i++) {
            // tenths of a C: 0.65 C colder per 100 m up, and cooler to the north
            int dT = -(g.elev[i] - g.homeElev) * LAPSE / 1000 + kmY(i) * LAT_COOL / 100;
            g.warm[i] = (short) dT;
            if (g.ground[i] <= R_LAKE) continue;
            int d = DENS[g.ground[i]] + (g.river[i] ? RIVER_DENS : 0) + (g.coast[i] ? COAST_DENS : 0);
            int warmPct = Math.max(30, Math.min(115, 100 + dT / 2));            // 5 % a degree [as Camp's site score]
            g.dens[i] = (short) (d * 10 * warmPct / 100);
            int f = FARM[g.ground[i]] + (g.river[i] ? 10 : 0);
            g.farm[i] = (short) Math.max(0, Math.min(150, f * (100 + dT * 8 / 10) / 100));   // 8 % a degree
        }
    }

    // =====================================================================================
    //  EACH MONTH: who farms (for measuring the spread of farming)
    // =====================================================================================
    /** Called by society each month with each band's food effect (fx[b], 100 = foraging). */
    public static void monthly(World w, int[] bandFx, int usFx) {
        Region g = w.region;
        if (g == null) return;
        if (g.usFarmDay == 0 && usFx >= FARM_FX) {
            g.usFarmDay = Math.max(1, w.day);
            first(g, w, -1, 0, 0);
        }
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || g.farmDay[b] != 0 || bandFx[b] < FARM_FX) continue;
            g.farmDay[b] = Math.max(1, w.day);
            g.farmX[b] = w.bandX[b]; g.farmY[b] = w.bandY[b];
            first(g, w, b, w.bandX[b], w.bandY[b]);
        }
    }
    public static final int FARM_FX = 150;                   // Techs farming: FX_FORAGE 150 and up

    /** A farming group's range (RANGE_KM around it) is farmers' land. */
    static void farmland(Region g, int xKm, int yKm) {
        int ccx = cx(xKm), ccy = cy(yKm), rc = RANGE_KM / CELL_KM + 1;
        for (int y = ccy - rc; y <= ccy + rc; y++)
            for (int x = ccx - rc; x <= ccx + rc; x++) {
                if (x < 0 || y < 0 || x >= W || y >= H) continue;
                int dx = (x - ccx) * CELL_KM, dy = (y - ccy) * CELL_KM;
                if (dx * dx + dy * dy > RANGE_KM * RANGE_KM || g.ground[y * W + x] <= R_LAKE || g.farm[y * W + x] == 0) continue;
                g.farmShare[y * W + x] = 1f;
            }
    }

    /** Share of the people around (x, y) who farm, 0..1. */
    public static double farmShareAt(World w, int xKm, int yKm) { return w.region == null ? 0 : w.region.farmShare[cell(xKm, yKm)]; }

    /**
     * Once a year: farming bands (and we, if we farm) make their cells farmers'
     * land; then three steps of the wave of advance: each cell's farmers grow
     * (logistic, by how well crops do there) and spread to their 4 neighbours
     * (diffusion; none into water, none off the map).
     */
    public static void yearly(World w) {
        Region g = w.region;
        if (g == null || g.firstFarmer == Integer.MIN_VALUE) return;
        if (g.usFarmDay != 0 && w.fx[meatbox.tech.Techs.FX_FORAGE] >= FARM_FX) farmland(g, 0, 0);
        for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b] && g.farmDay[b] != 0) farmland(g, w.bandX[b], w.bandY[b]);
        int steps = 3;
        double dt = 1.0 / steps, k = SPREAD_D * dt / (CELL_KM * CELL_KM);
        float[] next = new float[N];
        for (int s = 0; s < steps; s++) {
            for (int i = 0; i < N; i++) {
                if (g.ground[i] <= R_LAKE) continue;
                int x = i % W, y = i / W;
                double here = g.farmShare[i], lap = 0;
                for (int d = 1; d < 8; d += 2) {
                    int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                    if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                    int j = ny * W + nx;
                    if (g.ground[j] <= R_LAKE) continue;               // no flow across water
                    lap += g.farmShare[j] - here;
                }
                double r = GROW * Math.min(100, g.farm[i]) / 100.0;
                next[i] = (float) Math.max(0, Math.min(1, here + k * lap + r * dt * here * (1 - here)));
            }
            System.arraycopy(next, 0, g.farmShare, 0, N);
        }
        int year = Math.max(1, w.day / 365);
        int farmed = 0;
        double far = 0;
        for (int i = 0; i < N; i++) {
            if (g.arrive[i] == 0 && g.farmShare[i] >= 0.5f) g.arrive[i] = (short) year;
            if (g.farmShare[i] < 0.5f) continue;
            farmed++;
            far = Math.max(far, Math.hypot(kmX(i) - g.firstFarmX, kmY(i) - g.firstFarmY));
        }
        g.farmedLog.add(new int[] {year, farmed, (int) far});
    }

    /**
     * Records the first farmer seen in the region (who, when, where): the frontier's speed is measured from here.
     */
    static void first(Region g, World w, int who, int x, int y) {
        if (g.firstFarmer != Integer.MIN_VALUE) return;
        g.firstFarmer = who;
        g.firstFarmDay = Math.max(1, w.day);
        g.firstFarmX = x; g.firstFarmY = y;
    }

    /**
     * How fast the farming frontier has moved, km a year: how far from where
     * farming began the farthest farmers' land lies, year by year, fitted as a
     * straight line while it was 30-140 km out (the map ends at 160). This is
     * the leading edge, which is what dates against distance measure
     * [Ammerman & Cavalli-Sforza 1971; Pinhasi et al. 2005 fit the earliest
     * Neolithic dates at each distance from the Near East]. -1 until it has
     * been in that range 10 years.
     */
    public static double frontierKmYr(World w) {
        Region g = w.region;
        if (g == null) return -1;
        double st = 0, sr = 0, stt = 0, str = 0;
        int n = 0;
        for (int[] e : g.farmedLog) {
            double rad = e[2];
            if (rad < 30 || rad > 140) continue;
            st += e[0]; sr += rad; stt += (double) e[0] * e[0]; str += e[0] * rad; n++;
        }
        if (n < 10) return -1;
        double den = n * stt - st * st;
        return den <= 0 ? -1 : (n * str - st * sr) / den;
    }
    public final java.util.ArrayList<int[]> farmedLog = new java.util.ArrayList<>();   // {year, farmed cells, km to the farthest}

    /** People the whole region feeds (land cells' foragers, more where they farm), and how many of them farm. */
    public static int[] people(World w) {
        Region g = w.region;
        long all = 0, farmers = 0;
        for (int i = 0; i < N; i++) {
            if (g.ground[i] <= R_LAKE) continue;
            double forage = g.dens[i] * CELL_KM * CELL_KM / 1000.0;
            double f = g.farmShare[i], farmed = forage * (1 + (FARM_FX - 100) / 100.0 * g.farm[i] / 100);   // as Region.carry for first farmers
            all += Math.round(forage * (1 - f) + farmed * f);
            farmers += Math.round(farmed * f);
        }
        return new int[] {(int) all, (int) farmers};
    }

    // =====================================================================================
    //  FOR VIEWS
    // =====================================================================================
    public static final char[] R_CH = {'~', 'o', '"', ',', '.', 'n', '^', 'M'};

    /** One character a cell: ground, '/' river, bands as letters, '@' us. */
    public static String ascii(World w) {
        Region g = w.region;
        char[][] m = new char[H][W];
        for (int i = 0; i < N; i++) m[i / W][i % W] = g.river[i] && g.ground[i] > R_LAKE ? '/' : R_CH[g.ground[i]];
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int c = cell(w.bandX[b], w.bandY[b]);
            m[c / W][c % W] = bandChar(b);
        }
        int h = cell(0, 0);
        m[h / W][h % W] = '@';
        StringBuilder sb = new StringBuilder();
        for (char[] row : m) sb.append(row).append('\n');
        return sb.toString();
    }

    /** One character for band b on the regional map: A-Z, then a-z, then digits. */
    public static char bandChar(int b) { return b < 26 ? (char) ('A' + b) : b < 52 ? (char) ('a' + b - 26) : (char) ('0' + (b - 52) % 10); }

    /** The regional map's key line: one character and name for each ground kind. */
    public static String key() {
        StringBuilder sb = new StringBuilder("key: ");
        for (int k = 0; k < NR; k++) sb.append(R_CH[k]).append(' ').append(R_NAME[k]).append("  ");
        return sb.append("/ river  @ our camp  A-Z a-z bands (4 km a character)").toString();
    }

    /** Two lines on the region, for reports. */
    public static String summary(World w) {
        Region g = w.region;
        if (g == null) return "region: none";
        int[] kinds = new int[NR];
        for (int i = 0; i < N; i++) kinds[g.ground[i]]++;
        StringBuilder sb = new StringBuilder(String.format("region: %d x %d km in %d km cells; ", W * CELL_KM, H * CELL_KM, CELL_KM));
        for (int k = 0; k < NR; k++) if (kinds[k] > 0) sb.append(R_NAME[k]).append(' ').append(kinds[k] * 100 / N).append("% ");
        sb.append(String.format("; %d river cells; our camp %d m on %s", g.rivers, g.homeElev, groundAt(w, 0, 0)));
        int[] pp = people(w);
        sb.append(String.format("%nregion's people: about %,d%s", pp[0], pp[1] > 0 ? String.format(", %,d of them farmers", pp[1]) : ""));
        double v = frontierKmYr(w);
        if (g.firstFarmer != Integer.MIN_VALUE)
            sb.append(String.format("%nfarming: first taken up by %s in year %d", g.firstFarmer < 0 ? "us" : "band " + g.firstFarmer,
                    g.firstFarmDay / 365)).append(v < 0 ? "; the frontier has not gone far enough to measure"
                    : String.format("; its frontier moved %.1f km a year (Europe: 0.6-1.3)", v));
        return sb.toString();
    }
}
