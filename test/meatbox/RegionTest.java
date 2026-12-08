package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.knowledge.Know;
import meatbox.land.Region;
import meatbox.society.Bands;
import meatbox.tech.Techs;

/**
 * =============================================================================
 *  REGION TEST  -  the 320 km regional map and the bands on it
 * =============================================================================
 *  1. Eight seeds: the first camp is dry land with a river or shore; there is
 *     lowland, hills and rivers; sea, if any, is joined to the map's edge; the
 *     cells under the local map are its own; walking is never shorter than the
 *     crow flies; the founding bands start on land.
 *  2. Fixed seed, 100 years: every living band is on land, inside the map.
 *  3. Six seeds: give one band farming at the start and run 160 years. The
 *     farming frontier moves 0.4-2 km a year on every seed where it got going,
 *     and 0.6-1.4 on average [Pinhasi et al. 2005: 0.6-1.3].
 *
 *  Run with  test.sh  /  test.bat . Exit 0 = pass.
 */
public final class RegionTest {
    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        System.out.println("region, 8 seeds:");
        for (int k = 1; k <= 8; k++) {
            World w = Main.newWorld(Main.FIXED_SEED * (2L * k + 1));
            Region g = w.region;
            int home = Region.cell(0, 0);
            int[] kinds = new int[Region.NR];
            int seaNotEdge = 0, localOk = 0, local = 0;
            for (int i = 0; i < Region.N; i++) {
                kinds[g.ground[i]]++;
                if (g.local[i]) { local++; if (g.ground[i] > Region.R_SEA) localOk++; }
            }
            // every sea cell reaches the edge through sea
            boolean[] reach = new boolean[Region.N];
            java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
            for (int i = 0; i < Region.N; i++) {
                int x = i % Region.W, y = i / Region.W;
                if (g.ground[i] == Region.R_SEA && (x == 0 || y == 0 || x == Region.W - 1 || y == Region.H - 1)) { reach[i] = true; q.add(i); }
            }
            while (!q.isEmpty()) {
                int i = q.poll(), x = i % Region.W, y = i / Region.W;
                int[][] nb = {{x - 1, y}, {x + 1, y}, {x, y - 1}, {x, y + 1}};
                for (int[] c : nb) {
                    if (c[0] < 0 || c[1] < 0 || c[0] >= Region.W || c[1] >= Region.H) continue;
                    int j = c[1] * Region.W + c[0];
                    if (g.ground[j] == Region.R_SEA && !reach[j]) { reach[j] = true; q.add(j); }
                }
            }
            for (int i = 0; i < Region.N; i++) if (g.ground[i] == Region.R_SEA && !reach[i]) seaNotEdge++;
            boolean bandsOnLand = true, walkOk = true;
            for (int b = 0; b < w.nBands; b++) {
                if (!Region.landAt(w, w.bandX[b], w.bandY[b])) bandsOnLand = false;
                if (Bands.distKm(w, b, -1) + 1 < Math.hypot(w.bandX[b], w.bandY[b])) walkOk = false;
            }
            System.out.println("  seed " + k + ": " + Region.summary(w).replace('\n', ' '));
            check(g.ground[home] > Region.R_LAKE && (g.river[home] || g.coast[home]), "the first camp is dry land by a river or shore");
            check(kinds[Region.R_LOW] > Region.N / 10 && kinds[Region.R_HILL] > 0 && g.rivers > 100, "lowland, hills and rivers");
            check(seaNotEdge == 0, "the sea is joined to the map's edge");
            check(local >= 24 && local <= 36, "the local map covers " + local + " cells");
            check(localOk == local, "no sea under the local map");
            check(bandsOnLand && walkOk, "bands start on land; walking is never shorter than the crow flies");
        }

        System.out.println("fixed seed, 100 years:");
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        for (int d = 0; d < 100 * 365 && w.popCount > 0; d++) sim.day();
        boolean ok = true;
        int alive = 0;
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            alive++;
            if (!Region.landAt(w, w.bandX[b], w.bandY[b]) || Math.abs(w.bandX[b]) > Region.HALF_KM || Math.abs(w.bandY[b]) > Region.HALF_KM) ok = false;
        }
        check(alive > 0 && ok, alive + " living bands, all on land inside the map");

        System.out.println("the farming frontier, 6 seeds x 160 years:");
        long[] seeds = {Main.FIXED_SEED, 1, 0x3039, 0x309, 0x7a69, 0x5eed};
        double[] v = new double[seeds.length];
        java.util.stream.IntStream.range(0, seeds.length).parallel().forEach(k -> {
            World x = Main.newWorld(seeds[k]);
            give(x, 0, Techs.BY_KEY.get("farming").id);
            Sim s = new Sim(x);
            for (int d = 0; d < 160 * 365 && x.popCount > 0; d++) s.day();
            v[k] = Region.frontierKmYr(x);
        });
        double sum = 0;
        int n = 0;
        for (int k = 0; k < seeds.length; k++) {
            System.out.printf("  seed %x: %s%n", seeds[k], v[k] < 0 ? "farming did not get going (poor ground)" : String.format("%.2f km a year", v[k]));
            if (v[k] < 0) continue;
            check(v[k] >= 0.4 && v[k] <= 2.0, "frontier speed in 0.4-2 km a year");
            sum += v[k]; n++;
        }
        check(n >= 4, n + " of " + seeds.length + " seeds had a moving frontier");
        if (n > 0) check(sum / n >= 0.6 && sum / n <= 1.4, String.format("mean frontier speed %.2f km a year (Europe 0.6-1.3)", sum / n));

        System.out.println(fails == 0 ? "PASS: region" : "FAIL: region (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    static void give(World w, int b, int t) {
        if (w.bandKnow[b * Know.N + t]) return;
        for (int need : Techs.ALL.get(t).needIds) give(w, b, need);
        w.bandKnow[b * Know.N + t] = true;
    }
}
