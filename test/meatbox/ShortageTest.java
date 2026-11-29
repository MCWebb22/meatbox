package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Catalogue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * =============================================================================
 *  SHORTAGE TEST  -  food, seasons and firewood behave sensibly
 * =============================================================================
 *  1. Ten different seeds, 300 years each: the tribe must never die out, and
 *     hunger must actually kill sometimes (or food isn't limiting anything).
 *  2. Take away all firewood for five winters: people must die of hypothermia.
 *
 *  Run with  test.sh  /  test.bat  (after the regression test). Exit 0 = pass.
 */
public final class ShortageTest {
    public static void main(String[] args) throws Exception {
        int fails = 0;

        // The 11 runs don't share anything, so they go on all cores at once.
        // Results are printed in seed order, so the output is the same every time.
        ExecutorService pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        List<Future<int[]>> seeds = new ArrayList<>();
        for (int k = 1; k <= 10; k++) {
            final long seed = Main.FIXED_SEED * (2L * k + 1);
            seeds.add(pool.submit(() -> longRun(seed)));
        }
        Future<Integer> noWood = pool.submit(ShortageTest::winterWithoutWood);

        int starved = 0;
        for (int k = 1; k <= 10; k++) {
            int[] r = seeds.get(k - 1).get();                 // {min, max, starved}
            starved += r[2];
            System.out.printf("seed %2d: population after year 50 ranged %d..%d%n", k, r[0], r[1]);
            if (r[0] == 0) { System.out.println("  FAIL: died out"); fails++; }
        }
        System.out.println("starvation deaths over all seeds: " + starved);
        if (starved == 0) { System.out.println("  FAIL: nobody ever starved"); fails++; }

        int cold = noWood.get();
        pool.shutdown();
        System.out.println("hypothermia deaths in 5 winters without firewood: " + cold);
        if (cold < 10) { System.out.println("  FAIL: cold without fire should kill"); fails++; }

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** 300 years from one seed. Returns {lowest pop after year 50, highest, starvation deaths}. */
    static int[] longRun(long seed) {
        World w = Main.newWorld(seed);
        Sim sim = new Sim(w);
        int min = Integer.MAX_VALUE, max = 0;
        for (int d = 0; d < 300 * 365; d++) {
            sim.day();
            if (d > 50 * 365) { min = Math.min(min, w.popCount); max = Math.max(max, w.popCount); }
        }
        return new int[] {min, max, w.causeCount[Catalogue.STARVATION.id]};
    }

    /** 30 normal years, then 5 with the woodpile emptied every day. Returns hypothermia deaths. */
    static int winterWithoutWood() {
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        for (int d = 0; d < 30 * 365; d++) sim.day();
        int before = w.causeCount[Catalogue.HYPOTHERMIA.id];
        for (int d = 0; d < 5 * 365; d++) { w.wood = 0; w.burnAcc = 0; sim.day(); }
        return w.causeCount[Catalogue.HYPOTHERMIA.id] - before;
    }
}
