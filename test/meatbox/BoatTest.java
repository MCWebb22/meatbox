package meatbox;

import meatbox.boats.Boats;
import meatbox.core.Sim;
import meatbox.core.World;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  BOAT TEST  -  fishing, fish stocks, shipwreck and voyages
 * =============================================================================
 *  1. Before canoes, people far from the sea have no boats.
 *  2. Later they build dugouts and bring fish home; food is neither lost nor made.
 *  3. Fewer fish promise less; stocks fall when fished and grow back.
 *  4. A wreck takes a boat and some of its crew.
 *  5. A world with the sea near builds sea boats too.
 *  6. The same seed gives the same fleet.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class BoatTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    /** World `seed` from `year`, `years` on. */
    static World run(long seed, int year, int years) {
        World w = Main.newWorld(seed);
        new Sim(w);
        meatbox.build.Research.start(w, year);
        for (int d = 0; d < years * 365; d++) w.sim.day();
        return w;
    }

    public static void main(String[] args) {
        World w = run(202, -20_000, 3);
        check(w.boatsBuilt == 0 && w.seaKm > 45 && Boats.report(w).isEmpty(), "no boats in the Ice Age far from the sea");

        // ---- 2, 3. lakes and rivers ---------------------------------------------------------
        w = run(202, -5_000, 10);
        long lar = 0;
        for (int p = 0; p < w.popHi; p++) lar += w.larder[p];
        check(w.boats[1] > 0 && w.fishKcal > 0 && w.boatDays > 100, w.boats[1] + " dugouts, " + w.boatDays + " days out");
        check(lar == w.larderSum && lar <= w.food, "the larders add up");
        int full = Boats.FULL;
        w.fishPct[Boats.INLAND] = full;
        int many = Boats.promise(w, Boats.INLAND);
        w.fishPct[Boats.INLAND] = full / 4;
        int few = Boats.promise(w, Boats.INLAND);
        check(few > 0 && few <= many / 4 + 1, "a day promises " + many + " kcal on full water and " + few + " on a quarter");
        int boats = w.boats[1];
        w.boats[1] = 0;
        for (int d = 0; d < 365; d++) { w.sim.day(); w.boats[1] = 0; }
        check(w.fishPct[Boats.INLAND] > full / 4, "left alone for a year, the fish grow back to " + w.fishPct[Boats.INLAND] / 100 + " %");

        // ---- 4. a wreck ------------------------------------------------------------------------
        w.boats[1] = boats;
        int aboard = 0;
        for (int p = 0; p < w.popHi && aboard < 30; p++) if (w.alive[p] && w.age[p] > 20 * 365) { w.boatDay[p] = w.day; w.boatSea[p] = false; aboard++; }
        int lost = Boats.wreck(w, 1, 30, w.day);
        check(w.boats[1] == boats - 1 && lost > 0 && lost < aboard && w.drowned >= lost, "a wreck: " + lost + " of " + aboard + " went under");

        // ---- 5, 6. the sea -----------------------------------------------------------------------
        World x = run(5, -3_000, 20), y = run(5, -3_000, 20);
        System.out.println("  " + Boats.report(x).replace("\n", "\n  "));
        int sea = 0;
        for (int k = 0; k < Boats.N; k++) if (Boats.KINDS[k].sea()) sea += x.boats[k];
        check(x.seaKm <= 45 && sea > 0, "the sea is " + x.seaKm + " km away: " + sea + " sea boats");
        int before = x.voyages;
        for (int i = 0; i < 40; i++) { Boats.voyage(x); if (x.voyages > before) break; x.day++; java.util.Arrays.fill(x.bandAtt, (short) 500); java.util.Arrays.fill(x.bandWarSince, 0); }
        check(x.voyages > before, "a crew sails to friends " + x.voyageFar + " km away");
        x = run(5, -3_000, 20);
        check(x.boatDays == y.boatDays && x.fishKcal == y.fishKcal && java.util.Arrays.equals(x.boats, y.boats) && x.popCount == y.popCount, "the same seed gives the same fleet");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }
}
