package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.land.Camp;
import meatbox.land.Soil;
import meatbox.land.Terrain;
import meatbox.land.Trees;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  LAND TEST  -  terrain, soil, woods and moving camp behave sensibly
 * =============================================================================
 *  1. Six seeds: every world has rivers, lakes within LAKE_PCT, every ground
 *     kind of land, hills of the intended height, and a first camp on dry land
 *     beside water. Water always runs off the map.
 *  2. cell() gives the same answer twice and draws water on a river's line.
 *  3. A cleared tile regrows; a coppiced one regrows faster.
 *  4. Cropping a field every year runs its soil down; rest brings it back.
 *  5. Strip the wild food around the camp: the band moves.
 *  6. Fixed seed: 60 years with people, and nobody stays out of reach of water.
 *
 *  Run with  test.sh  /  test.bat . Exit 0 = pass.
 */
public final class LandTest {
    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        System.out.println("terrain, 6 seeds:");
        for (int k = 1; k <= 6; k++) {
            World w = Main.newWorld(Main.FIXED_SEED * (2L * k + 1));
            int[] n = new int[Terrain.NG];
            int lo = 9999, hi = 0;
            for (int i = 0; i < MAP_SIZE; i++) { n[w.ground[i]]++; lo = Math.min(lo, w.elev[i]); hi = Math.max(hi, w.elev[i]); }
            int home = w.homeY * MAP_W + w.homeX;
            check(n[Terrain.G_RIVER] >= MAP_SIZE * RIVER_PCT / 200, "seed " + k + ": rivers " + n[Terrain.G_RIVER]);
            check(n[Terrain.G_LAKE] <= MAP_SIZE * LAKE_PCT / 100 + 1, "seed " + k + ": lakes " + n[Terrain.G_LAKE] + " within " + LAKE_PCT + " %");
            check(lo >= BASE_M - 1 && hi <= BASE_M + RELIEF_M + 1 && hi - lo > RELIEF_M / 2, "seed " + k + ": heights " + lo + "-" + hi + " m");
            check(n[Terrain.G_LOW] > 0 && n[Terrain.G_SLOPE] > 0 && n[Terrain.G_UPLAND] > 0, "seed " + k + ": lowland, hillside and upland all present");
            check(Camp.campable(w, home), "seed " + k + ": camp " + w.homeX + "," + w.homeY + " is dry land beside water (" + Terrain.describe(w, home) + ")");
            check(w.tempOff[home] == 0, "seed " + k + ": the first camp has Config's climate");
            check(runsOff(w), "seed " + k + ": every tile's water reaches the map's edge");
        }

        System.out.println("camp map cells:");
        World w = Main.newWorld(Main.FIXED_SEED);
        boolean same = true;
        for (int k = 0; k < 2000; k++) {
            int mx = (k * 7919) % (MAP_W * 500), my = (k * 104729) % (MAP_H * 500);
            if (Terrain.cell(w, mx, my) != Terrain.cell(w, mx, my)) same = false;
        }
        check(same, "cell() gives the same answer twice");
        int river = -1;
        for (int i = 0; i < MAP_SIZE && river < 0; i++) if (w.ground[i] == Terrain.G_RIVER && w.downhill[i] >= 0) river = i;
        int water = 0;
        for (int dy = -250; dy < 250; dy += 5)
            for (int dx = -250; dx < 250; dx += 5)
                if (Terrain.cell(w, (river & (MAP_W - 1)) * 500 + 250 + dx, (river >>> 6) * 500 + 250 + dy) == Terrain.C_WATER) water++;
        check(water > 0 && water < 100 * 100 / 2, "a river tile is mostly bank with water on its line (" + water + " of 10000 spots)");

        System.out.println("woods:");
        int t = -1;
        for (int i = 0; i < MAP_SIZE && t < 0; i++) if (w.map[i] == T_TREE && w.woodCap[i] > WOOD_CAP / 2) t = i;
        w.woodStock[t] = 0; w.map[t] = T_SEED; w.stools[t] = false;
        int t2 = -1;
        for (int i = t + 1; i < MAP_SIZE && t2 < 0; i++) if (w.map[i] == T_TREE && w.woodCap[i] > WOOD_CAP / 2) t2 = i;
        w.woodStock[t2] = 0; w.map[t2] = T_SEED; w.stools[t2] = true;
        for (int d = 0; d < 10 * 365; d++) { w.day++; if (w.day % 30 == Trees.DAY_OF_MONTH) Trees.grow(w); }
        int seedPct = Terrain.woodPct(w, t), copPct = Terrain.woodPct(w, t2);
        check(seedPct > 0 && copPct > seedPct, "10 years after clearing: from seed " + seedPct + " %, from coppice stools " + copPct + " %");
        check(copPct >= 25, "coppice is pole wood again within ~10 years (" + copPct + " %)");

        System.out.println("soil:");
        int f = -1;
        for (int i = 0; i < MAP_SIZE && f < 0; i++) if (w.ground[i] == Terrain.G_LOW && w.map[i] != T_WATER) f = i;
        w.map[f] = T_FIELD; w.fields = 1;
        int s0 = w.soil[f];
        for (int y = 0; y < 6; y++) Soil.harvest(w);
        int s6 = w.soil[f];
        check(s6 < s0 * 70 / 100 && s6 > w.soilMax[f] * SOIL_FLOOR_PCT / 100, "6 harvests: soil " + s0 + " -> " + s6 + " (floor " + w.soilMax[f] * SOIL_FLOOR_PCT / 100 + ")");
        w.map[f] = T_GRASS; w.fields = 0;
        for (int y = 0; y < 15; y++) { w.day = (y + 1) * 365; Soil.day(w); }
        check(w.soil[f] > s6 + (s0 - s6) / 2, "15 years of fallow: soil back to " + (int) w.soil[f]);

        System.out.println("moving camp:");
        w = Main.newWorld(Main.FIXED_SEED);
        int hx = w.homeX, hy = w.homeY;
        for (int i = 0; i < MAP_SIZE; i++)
            if (Math.max(Math.abs((i & (MAP_W - 1)) - hx), Math.abs((i >>> 6) - hy)) <= CAMP_R + 2) { w.forage[i] = 0; w.growQ[i] = 0; }
        w.day = 30 * 20 + 25;                                                // a month-end check, long after arriving
        Camp.day(w);
        check(w.campMoves == 1 && (w.homeX != hx || w.homeY != hy), "stripped land: the band moved from " + hx + "," + hy + " to " + w.homeX + "," + w.homeY);
        check(Camp.campable(w, w.homeY * MAP_W + w.homeX), "the new camp is beside water");

        System.out.println("60 years with people:");
        w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        for (int d = 0; d < 60 * 365; d++) sim.day();
        check(w.popCount > 0, "the tribe lives (" + w.popCount + ")");
        check(sim.mind.homeToWater() <= 1, "the camp is beside water");
        check(Trees.woodlandPct(w) > 20, "woods still stand: " + Trees.woodlandPct(w) + " % of old forest");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Follow w.downhill from every tile: it must leave the map without looping. */
    static boolean runsOff(World w) {
        for (int i = 0; i < MAP_SIZE; i++) {
            int j = i, steps = 0;
            while (w.downhill[j] >= 0) {
                j += World.DIR_DY[w.downhill[j]] * MAP_W + World.DIR_DX[w.downhill[j]];
                if (++steps > MAP_SIZE) return false;
            }
        }
        return true;
    }

}
