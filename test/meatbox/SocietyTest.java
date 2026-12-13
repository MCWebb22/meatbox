package meatbox;

import meatbox.core.Config;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.society.*;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  SOCIETY TEST  -  couples, kin, ties, bands, faith and war hold together
 * =============================================================================
 *  1. Kin.r on a hand-built family: parent 1/2, full sibling 1/2, half sibling
 *     1/4, grandparent 1/4, aunt 1/4, first cousin 1/8, strangers 0.
 *  2. A 200-year run, fixed seed:
 *     - most women of 20-40 are married (foragers: nearly all [src~ Marlowe 2010])
 *     - nobody is married to a parent, child or sibling; every wife's husband is a living man
 *     - homicide stays within what small-scale societies show (under 300 per 100,000 a year)
 *     - band head counts are never negative; dead bands stay dead
 *     - every living person's faith exists; history was written
 *     - the report and every person's society text build
 *  3. Over 3 seeds x 400 years something happens: raids, a split, a prophet or a new faith.
 *
 *  Run with  test.sh  /  test.bat. Exit 0 = pass.
 */
public final class SocietyTest {
    static int fails;

    public static void main(String[] args) {
        if (Society.OFF) { System.out.println("society is off: nothing to test"); return; }
        kin();
        run200();
        variety();
        System.out.println(fails == 0 ? "PASS: society" : "FAIL: " + fails + " society checks");
        if (fails > 0) System.exit(1);
    }

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    // ---- 1 -----------------------------------------------------------------------------
    static void kin() {
        World w = Main.newWorld(7);
        int[] ids = new int[10];
        for (int i = 0; i < 10; i++) ids[i] = i;      // the first ten founders, re-wired as a family
        int gm = 0, gf = 1, mum = 2, dad = 3, kid = 4, sib = 5, half = 6, aunt = 7, cousin = 8, stranger = 9;
        for (int p : ids) { w.momSerial[p] = 0; w.dadSerial[p] = 0; for (int k = 0; k < 4; k++) w.gpSer[p * 4 + k] = 0; }
        link(w, mum, gm, gf);
        link(w, aunt, gm, gf);
        link(w, kid, mum, dad);
        link(w, sib, mum, dad);
        link(w, half, mum, stranger);
        link(w, cousin, aunt, stranger);
        check(Kin.r(w, kid, mum) == 5000, "parent 1/2: " + Kin.r(w, kid, mum));
        check(Kin.r(w, kid, sib) == 5000, "full sibling 1/2: " + Kin.r(w, kid, sib));
        check(Kin.r(w, kid, half) == 2500, "half sibling 1/4: " + Kin.r(w, kid, half));
        check(Kin.r(w, kid, gm) == 2500, "grandmother 1/4: " + Kin.r(w, kid, gm));
        check(Kin.r(w, kid, aunt) == 2500, "aunt 1/4: " + Kin.r(w, kid, aunt));
        check(Kin.r(w, kid, cousin) == 1250, "first cousin 1/8: " + Kin.r(w, kid, cousin));
        check(Kin.r(w, kid, stranger) == 0, "stranger 0: " + Kin.r(w, kid, stranger));
        check(Kin.word(w, kid, aunt).equals(w.sex[aunt] == SEX_M ? "uncle" : "aunt"), "word for aunt: " + Kin.word(w, kid, aunt));
    }

    static void link(World w, int c, int m, int f) {
        w.momSerial[c] = w.serial[m];
        w.dadSerial[c] = w.serial[f];
        Kin.born(w, c, m, f);
    }

    // ---- 2 -----------------------------------------------------------------------------
    static void run200() {
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        for (int d = 0; d < 200 * 365; d++) sim.day();
        int women = 0, wed = 0, badKin = 0, badHusband = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int s = Bonds.spouseOf(w, p);
            if (s != NOBODY && Kin.r(w, p, s) >= Kin.HALF) badKin++;
            if (w.sex[p] == SEX_F && s != NOBODY && w.sex[s] != SEX_M) badHusband++;
            int y = Config.years(w.age[p]);
            if (w.sex[p] == SEX_F && y >= 20 && y <= 40) { women++; if (s != NOBODY) wed++; }
        }
        check(women > 0 && wed * 100 / women >= 60, "women 20-40 married: " + wed + " of " + women);
        check(badKin == 0, "no one married to close kin (" + badKin + ")");
        check(badHusband == 0, "every wife's husband is a man (" + badHusband + ")");
        double py = w.personDays / 365.0;
        double hom = w.homicides * 100000.0 / py;
        check(hom < 300, String.format("homicide %.0f per 100,000 a year", hom));
        boolean pops = true, ends = true;
        for (int b = 0; b < w.nBands; b++) {
            if (w.bandPop[b] < 0) pops = false;
            if (!w.bandAlive[b] && w.bandPop[b] != 0) ends = false;
        }
        check(pops, "band head counts never negative");
        check(ends, "dead bands hold nobody");
        boolean faiths = true;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.faith[p] >= w.nFaith) faiths = false;
        check(faiths, "everyone's faith exists (" + w.nFaith + " faiths)");
        check(!w.history.isEmpty(), "history written: " + w.history.size() + " events");
        String rep = Report.text(w, 20);
        check(rep.contains("SOCIETY") && rep.contains("bands:"), "report builds (" + rep.length() + " chars)");
        int n = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) { Report.person(w, p); n++; }
        check(n == w.popCount, "society text for all " + n + " living people");
    }

    // ---- 3 -----------------------------------------------------------------------------
    static void variety() {
        int raids = 0, splits = 0, faiths = 0, leaders = 0;
        // the three worlds share nothing, so they run side by side; sums are taken in seed order
        int[][] r = java.util.stream.LongStream.rangeClosed(1, 3).parallel().mapToObj(seed -> {
            World w = Main.newWorld(seed);
            Sim sim = new Sim(w);
            for (int d = 0; d < 400 * 365 && w.popCount > 0; d++) sim.day();
            int sp = 0;
            for (int b = 0; b < w.nBands; b++) if (w.bandBorn[b] > 0) sp++;
            return new int[] {(int) w.raids, (int) w.leaders, w.nFaith, sp};
        }).toArray(int[][]::new);
        for (int[] x : r) { raids += x[0]; leaders += x[1]; faiths += x[2]; splits += x[3]; }
        check(leaders >= 3, "leaders chosen: " + leaders);
        check(raids + splits > 0, "raids " + raids + ", bands split off " + splits);
        check(faiths >= 3 * 3, "faiths: " + faiths);
    }
}
