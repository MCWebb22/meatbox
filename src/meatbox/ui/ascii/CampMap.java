package meatbox.ui.ascii;

import meatbox.core.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  CAMP MAP  -  one 500 x 500 m world tile drawn at 1 metre per cell.
 * =============================================================================
 *  The sim keeps people and buildings to the nearest world tile (500 m). This
 *  map lays one tile out in detail so it can be drawn like Dwarf Fortress:
 *  every cell is one KIND from Glyphs (a character and a colour).
 *
 *  It is built in LAYERS, in order, each painting over the one before:
 *     10 Ground      grass, trees, water, fields, orchards (CampGround)
 *     20 Buildings   walls by material, doors, hearths, wells, sign letters
 *     30 Pens        fenced pens with the herds in them
 *     40 Stores      food, firewood, materials, tools and goods round the fire
 *     50 Wildlife    wild animals of this place, mice and dogs in the camp
 *     60 People      by day: everyone on this tile, where their goal puts them;
 *                    in the evening: everyone at home (see CampLayers.evening)
 *  (CampLayers holds all six.) Another part of the program adds its own
 *  layer with CampMap.addLayer(order, layer): a war layer at 55 could draw
 *  soldiers and palisades, a terrain layer at 15 could add hills and rivers.
 *
 *  WATCH ONLY: nothing here changes the World, and it draws no numbers from
 *  w.rng. Where things stand is worked out from hashes of the tile, the
 *  building slot, the person's serial and the day, so the same world always
 *  looks the same, and buildings keep their spot once they are placed.
 */
public final class CampMap {
    public static final int SIZE = 500;             // cells per side: 1 cell = 1 m, one world tile
    public static final int CX = SIZE / 2, CY = SIZE / 2;   // middle of the tile (the camp fire on the home tile)
    public static final int PLAZA = 7;              // open ground round the camp fire, cells

    /** One step of drawing. Layers run in order of their order number. */
    public interface Layer { void draw(CampMap m); }
    /** A drawing layer, with its order (lower first) and name. */
    record Entry(int order, String name, Layer layer) {}

    static final List<Entry> LAYERS = new ArrayList<>();
    /** Add a layer (other threads: war, terrain, genetics...). Same order number = added order. */
    public static void addLayer(int order, String name, Layer layer) {
        LAYERS.add(new Entry(order, name, layer));
        LAYERS.sort((a, b) -> Integer.compare(a.order, b.order));
    }
    /** The layers' names, in drawing order. */
    public static List<String> layerNames() { return LAYERS.stream().map(Entry::name).toList(); }
    public final World w;
    public int tx, ty;                              // the world tile shown (starts at the camp)
    /** true: everyone at home for the night; false: daytime, where the sim has each person. */
    public boolean evening = true;
    public final short[] kind = new short[SIZE * SIZE];
    public final int[] who = new int[SIZE * SIZE];  // person standing here, -1 none
    /** Lots taken: 0 free, building slot + 1, PEN_LOT - animal id for a pen, -1 the plaza. */
    final int[] lot = new int[SIZE * SIZE];
    static final int PEN_LOT = -1000;

    /** Where each building or pen was put: key -> {x, y, width, height, type}. Kept so things don't move. */
    final Map<Integer, int[]> placed = new HashMap<>();
    int placedTile = -1;
    final CampGround ground = new CampGround();

    /** A camp map of world w, starting at the camp's tile. */
    public CampMap(World w) {
        this.w = w;
        tx = w.homeX;
        ty = w.homeY;
        Arrays.fill(who, -1);
    }

    /** Is the camp's own tile shown? */
    public boolean isHome() { return tx == w.homeX && ty == w.homeY; }
    /** Shows world tile (tileX, tileY), kept on the map. */
    public void show(int tileX, int tileY) { tx = Math.max(0, Math.min(MAP_W - 1, tileX)); ty = Math.max(0, Math.min(MAP_H - 1, tileY)); }

    /** Rebuild every cell for today. */
    public void rebuild() {
        int tile = ty * MAP_W + tx;
        if (tile != placedTile) {                       // a new tile: forget the old layout
            placed.clear();
            Arrays.fill(lot, 0);
            placedTile = tile;
        }
        Arrays.fill(who, -1);
        for (Entry e : LAYERS) e.layer.draw(this);
    }

    // =====================================================================================
    //  HELPERS FOR LAYERS
    // =====================================================================================
    public static boolean in(int x, int y) { return x >= 0 && y >= 0 && x < SIZE && y < SIZE; }
    /** The glyph kind at cell (x, y). */
    public int at(int x, int y) { return kind[y * SIZE + x]; }
    /** Sets the glyph kind at cell (x, y) if it is on the map. */
    public void set(int x, int y, int k) { if (in(x, y)) kind[y * SIZE + x] = (short) k; }

    /** Can a person or animal stand here? (not in a wall, water, a tree or on someone else) */
    public boolean open(int x, int y) {
        if (!in(x, y)) return false;
        int i = y * SIZE + x;
        if (who[i] >= 0) return false;
        int k = kind[i];
        return !BLOCK[k];
    }
    static boolean[] BLOCK = new boolean[0];
    /** Kinds nobody stands on. Grown by layers that add solid kinds (call before drawing). */
    public static void block(int... kinds) {
        int max = Glyphs.count();
        if (BLOCK.length < max) BLOCK = Arrays.copyOf(BLOCK, max);
        for (int k : kinds) BLOCK[k] = true;
    }
    static {
        block(Glyphs.K_TREE, Glyphs.K_YOUNG, Glyphs.K_FRUIT, Glyphs.K_DEEP, Glyphs.K_WELL, Glyphs.K_CISTERN,
              Glyphs.K_HEARTH, Glyphs.K_COLD, Glyphs.K_ROCK, Glyphs.K_FENCE, Glyphs.K_FENCE_V, Glyphs.K_SITE, Glyphs.K_RUIN);
        for (int k : Glyphs.WALL) block(k);
    }

    /** The open cell nearest (x, y), searching outwards in rings up to r cells; {-1,-1} if none. */
    public int[] nearestOpen(int x, int y, int r) {
        for (int d = 0; d <= r; d++)
            for (int dy = -d; dy <= d; dy++)
                for (int dx = -d; dx <= d; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != d) continue;
                    if (open(x + dx, y + dy)) return new int[]{x + dx, y + dy};
                }
        return new int[]{-1, -1};
    }

    /** Put a creature or person of kind k at (x, y) or the nearest open cell; person p (or -1). */
    public boolean place(int x, int y, int k, int p) {
        int[] c = nearestOpen(x, y, 12);
        if (c[0] < 0) return false;
        int i = c[1] * SIZE + c[0];
        kind[i] = (short) k;
        if (p >= 0) who[i] = p;
        return true;
    }

    /** Find a free lot of w x h cells (plus a margin), spiralling out from (cx, cy) from radius r0. */
    int[] findLot(int key, int bw, int bh, int margin, int r0, long seed) {
        double a0 = (hash(seed, 1) & 0xFFFF) / 65536.0 * Math.PI * 2;
        for (int r = r0; r < SIZE / 2; r++) {
            int steps = Math.max(8, r * 6);
            for (int k = 0; k < steps; k++) {
                double a = a0 + Math.PI * 2 * k / steps;
                int x = CX + (int) Math.round(r * Math.cos(a)) - bw / 2;
                int y = CY + (int) Math.round(r * Math.sin(a) * 0.8) - bh / 2;
                if (lotFree(x - margin, y - margin, bw + 2 * margin, bh + 2 * margin)) {
                    claim(x, y, bw, bh, key);
                    return new int[]{x, y, bw, bh};
                }
            }
        }
        return null;
    }
    /** Is the bw x bh lot at (x, y) inside the map, away from its edge, and not taken? */
    boolean lotFree(int x, int y, int bw, int bh) {
        if (x < 1 || y < 1 || x + bw >= SIZE - 1 || y + bh >= SIZE - 1) return false;
        for (int j = y; j < y + bh; j++)
            for (int i = x; i < x + bw; i++) {
                int c = j * SIZE + i;
                if (lot[c] != 0) return false;
                int k = ground.base[c];
                if (k == Glyphs.K_DEEP || k == Glyphs.K_SHALLOW) return false;
            }
        return true;
    }
    /** Marks a lot as taken by key. */
    void claim(int x, int y, int bw, int bh, int key) {
        for (int j = y; j < y + bh; j++) for (int i = x; i < x + bw; i++) lot[j * SIZE + i] = key;
    }
    /** Frees the cells of lot r {x, y, w, h} that key holds. */
    void release(int key, int[] r) {
        for (int j = r[1]; j < r[1] + r[3]; j++)
            for (int i = r[0]; i < r[0] + r[2]; i++) if (lot[j * SIZE + i] == key) lot[j * SIZE + i] = 0;
    }

    // =====================================================================================
    //  HASHING (stands in for random numbers, so the map never touches w.rng)
    // =====================================================================================
    public static long hash(long a, long b) {
        long z = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + 0x165667B19E3779F9L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
    /** Hash of three numbers. */
    public static long hash(long a, long b, long c) { return hash(hash(a, b), c); }
    /** 0 <= v < n from a hash. */
    public static int below(long h, int n) { return (int) Math.floorMod(h, (long) n); }
    /** 0..1 from a hash. */
    public static double unit(long h) { return (h >>> 11) * 0x1.0p-53; }

    static { CampLayers.registerAll(); }     // last, so BLOCK and LAYERS exist first
}
