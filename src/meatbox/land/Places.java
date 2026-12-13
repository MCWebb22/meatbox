package meatbox.land;

import meatbox.core.Rng;
import meatbox.core.World;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  PLACES  -  the map cut into named locations, for the text browser.
 * =============================================================================
 *  The 64 x 24 tile map is cut into 8 x 3 blocks of 8 x 8 tiles. Each block
 *  gets a name when the world starts: a word drawn without repeats from WORDS,
 *  plus a landscape word from how wooded it was compared with the rest ("Hazel Wood", "Fox Meadow").
 *  The camp is wherever the band lives now (camp(w)); it moves. Names stay fixed even if the
 *  wood is later cut down, the way real place names outlive their trees.
 *
 *  Nothing in the simulation reads this: it only labels where people are.
 *  It uses its own random numbers, so the world plays out exactly the same
 *  with or without the browser.
 */
public final class Places {
    public static final int BW = 8, BH = 8;                    // block size in tiles
    public static final int COLS = MAP_W / BW, ROWS = MAP_H / BH, N = COLS * ROWS;

    public static final String[] WORDS = {
        "Hazel", "Birch", "Rowan", "Elder", "Willow", "Alder", "Oak", "Ash", "Holly", "Bramble",
        "Bracken", "Fox", "Raven", "Owl", "Badger", "Hart", "Boar", "Wolf", "Crow", "Moss",
        "Stone", "Long", "Hollow", "Misty", "Sunny", "Cold", "Bright", "Deep", "Old", "Thorn"};
    public static final String[] THICK = {"Wood", "Forest", "Thicket"};
    public static final String[] MIXED = {"Copse", "Grove", "Glade"};
    public static final String[] OPEN  = {"Meadow", "Heath", "Field"};

    public final String[] name = new String[N];

    /** Names the world's places from its map (the map seeds the name generator: new world, new names). */
    public Places(World w) {
        long h = 0x51ACE5L;                              // seed from the map: new world, new names
        for (byte t : w.map) h = h * 31 + t;
        Rng r = new Rng(h | 1);                          // own stream, never the world's
        boolean[] used = new boolean[WORDS.length];
        // the most wooded third of the map are woods, the least wooded third open land
        int[] trees = new int[N];
        for (int b = 0; b < N; b++) trees[b] = tiles(w, b)[T_TREE];
        int[] sorted = trees.clone();
        java.util.Arrays.sort(sorted);
        int lo = sorted[N / 3], hi = sorted[2 * N / 3];
        for (int b = 0; b < N; b++) {
            int k;
            do k = r.below(WORDS.length); while (used[k]);
            used[k] = true;
            String[] kind = trees[b] >= hi ? THICK : trees[b] >= lo ? MIXED : OPEN;
            name[b] = WORDS[k] + " " + kind[r.below(kind.length)];
        }
    }

    /** Which place a tile is in. */
    public static int of(int x, int y) { return (y / BH) * COLS + x / BW; }
    /** The place person p stands in. */
    public static int ofPerson(World w, int p) { return of(w.x[p] & 0xFF, w.y[p] & 0xFF); }

    /** The place the camp is in now (the camp moves: land/Camp). */
    public static int camp(World w) { return of(w.homeX, w.homeY); }

    /** "north", "south-west"... of the camp, or "" for the camp's own place. */
    public static String side(World w, int b) {
        int dx = (b % COLS) * BW + BW / 2 - w.homeX, dy = (b / COLS) * BH + BH / 2 - w.homeY;
        if (b == camp(w)) return "";
        String ns = dy < -BH / 2 ? "north" : dy > BH / 2 ? "south" : "";
        String ew = dx < -BW / 2 ? "west" : dx > BW / 2 ? "east" : "";
        if (Math.abs(dy) > 2 * Math.abs(dx)) ew = "";
        if (Math.abs(dx) > 2 * Math.abs(dy)) ns = "";
        String s = ns.isEmpty() || ew.isEmpty() ? ns + ew : ns + "-" + ew;
        return s.isEmpty() ? (Math.abs(dx) >= Math.abs(dy) ? (dx < 0 ? "west" : "east") : (dy < 0 ? "north" : "south")) : s;
    }

    /** Share of land with standing (mature) trees, %. */
    public static int treePct(World w, int b) {
        int[] n = tiles(w, b);
        return n[T_TREE] * 100 / (BW * BH);
    }

    /** Tiles of each kind (T_GRASS .. T_WATER) in a place. */
    public static int[] tiles(World w, int b) {
        int[] n = new int[NTILE];
        int x0 = (b % COLS) * BW, y0 = (b / COLS) * BH;
        for (int y = y0; y < y0 + BH; y++)
            for (int x = x0; x < x0 + BW; x++) n[w.map[y * MAP_W + x]]++;
        return n;
    }

    /** Standing wild food in a place, kcal. */
    public static long forage(World w, int b) {
        long s = 0;
        int x0 = (b % COLS) * BW, y0 = (b / COLS) * BH;
        for (int y = y0; y < y0 + BH; y++)
            for (int x = x0; x < x0 + BW; x++) s += w.forage[y * MAP_W + x];
        return s;
    }

    /** The up-to-8 places that touch this one. Shared, read-only table: callers must not write to it. */
    public static int[] neighbours(int b) { return NEIGHBOURS[b]; }
    private static final int[][] NEIGHBOURS = new int[N][];
    static { for (int b = 0; b < N; b++) NEIGHBOURS[b] = neighboursOf(b); }

    /** Works out neighbours(b) once, at class load. */
    private static int[] neighboursOf(int b) {
        int cx = b % COLS, cy = b / COLS, n = 0;
        int[] out = new int[8];
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dy == 0) continue;
                int nx = cx + dx, ny = cy + dy;
                if (nx < 0 || ny < 0 || nx >= COLS || ny >= ROWS) continue;
                out[n++] = ny * COLS + nx;
            }
        return java.util.Arrays.copyOf(out, n);
    }
}
