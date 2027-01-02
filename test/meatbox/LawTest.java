package meatbox;

import meatbox.core.World;
import meatbox.household.Hearths;
import meatbox.law.Laws;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  LAW TEST  -  laws answer a problem, are kept or not, and trials can go wrong
 * =============================================================================
 *  1. A quiet band has no law about slaves or granaries it does not need.
 *  2. Many thefts make a theft law wanted, and it is passed.
 *  3. A small band keeps its law better than a town without constables.
 *  4. Trials: most of those judged guilty did it, some did not, and food only
 *     changes hands.
 *  5. The granary: what goes in comes out, less what spoils, and it opens when
 *     food is short.
 *  6. The same seed makes the same laws.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class LawTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        World w = grown(-20_000, 20);
        check(!Laws.made(w, Laws.FREEDOM) && !Laws.made(w, Laws.GRANARY), "foragers with no slaves and no fields make no laws about them");

        // ---- 2. a problem makes a law -------------------------------------------------
        w.lawSince[Laws.THEFT] = 0;                                     // the band may have made one by itself
        for (int y = 0; y < 15 && !Laws.made(w, Laws.THEFT); y++) {
            w.thefts += 20;
            Laws.measure(w);
            w.lawForm = Laws.form(w);
            Laws.propose(w, Laws.THEFT, Laws.enforcement(w));
        }
        check(w.lawNeed[Laws.THEFT] > 50 && Laws.made(w, Laws.THEFT), "20 thefts a year: need " + w.lawNeed[Laws.THEFT] + ", and the law is made");
        check(Laws.effect(w, Laws.PEACE) == 0 || Laws.made(w, Laws.PEACE), "a law nobody made does nothing");

        // ---- 3. who keeps it --------------------------------------------------------------
        int small = Laws.enforcement(w), pop = w.popCount;
        w.popCount = 600;
        int town = Laws.enforcement(w);
        w.popCount = pop;
        check(small > town, "a band of " + pop + " keeps " + small + " % of its laws, a town of 600 with the same means " + town + " %");

        // ---- 4. trials -----------------------------------------------------------------------
        w.lawForce[Laws.THEFT] = 90;
        long food = w.food, sum = w.larderSum;
        int[] two = households(w);
        for (int i = 0; i < 400; i++) Laws.inquiry(w, two[0], two[1], 10);
        check(w.trials > 200 && w.convicted > 20 && w.convicted < w.trials, w.trials + " thefts tried, " + w.convicted + " judged guilty");
        check(w.wrongly > 0 && w.wrongly * 2 < w.convicted, w.wrongly + " of them innocent");
        check(w.food == food && w.larderSum == sum, "fines move food, they do not make it");

        // ---- 5. the granary --------------------------------------------------------------------
        w.lawSince[Laws.GRANARY] = w.day;
        w.lawForce[Laws.GRANARY] = 100;
        long in = Laws.levy(w, 50_000_000L);
        check(in > 0 && in <= 5_000_000L && w.reserve == in, "a tenth of the harvest at most is laid by: " + in);
        w.food = Math.max(w.larderSum, 0);
        long had = w.food;
        w.food = w.larderSum = 0;
        for (int p = 0; p < w.popHi; p++) w.larder[p] = 0;
        Laws.granary(w);
        check(had >= 0 && w.reserveOut > 0 && w.food == w.reserveOut && w.reserve + w.reserveOut <= in && w.reserve + w.reserveOut > in - in / 1000,
                "it opens when the store is empty, and the sums agree");

        // ---- 6. repeatable ------------------------------------------------------------------------
        World a = grown(1500, 30), b = grown(1500, 30);
        System.out.println("  " + Laws.report(a).replace("\n", "\n  "));
        check(a.lawVotes == b.lawVotes && java.util.Arrays.equals(a.lawSince, b.lawSince) && a.reserve == b.reserve && a.popCount == b.popCount, "the same seed makes the same laws");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Two adults of different households. */
    static int[] households(World w) {
        int a = ArtsTest.adult(w, -1);
        for (int q = 0; q < w.popHi; q++) if (w.alive[q] && w.age[q] > 20 * 365 && w.hearth[q] != w.hearth[a]) return new int[] {a, q};
        throw new IllegalStateException("one household");
    }

    /** The fixed-seed band from `year` after `years`. */
    static World grown(int year, int years) {
        World w = WeatherTest.start(year);
        for (int d = 0; d < years * 365; d++) w.sim.day();
        return w;
    }
}
