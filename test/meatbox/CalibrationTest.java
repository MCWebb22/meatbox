package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.report.Calibration;

/**
 * =============================================================================
 *  CALIBRATION TEST  -  the demography report measures right and changes nothing
 * =============================================================================
 *  1. Watching changes nothing: 15 years with Calibration's watchers give the
 *     same world fingerprint as 15 years without them.
 *  2. The life table is right on a case with a known answer: a constant death
 *     rate m gives life expectancy 1/m (here m = 0.05, so 20 years).
 *  3. Causes are sorted into the right kinds (violence, accidents, old age).
 *
 *  It does not check that the sim matches real data. That is ./calibrate.sh,
 *  which writes docs/calibration-results.md. Exit 0 = pass.
 */
public final class CalibrationTest {
    public static void main(String[] args) throws Exception {
        int fails = 0;

        World a = Main.newWorld(Main.FIXED_SEED);
        Sim sa = new Sim(a);
        for (int d = 0; d < 15 * 365; d++) sa.day();
        World b = Main.newWorld(Main.FIXED_SEED);
        Calibration.Counts c = Calibration.watch(b, new Sim(b), 15, 5);
        b.onDeath = null; b.onLeave = null;
        long ha = FingerprintTest.hash(a), hb = FingerprintTest.hash(b);
        System.out.printf("watched vs plain, 15 years: %016x %016x%n", ha, hb);
        if (ha != hb) { System.out.println("  FAIL: watching changed the world"); fails++; }

        double[] expo = new double[110], dead = new double[110];
        for (int x = 0; x < 110; x++) { expo[x] = 1000 * 365.0; dead[x] = 50; }    // m = 0.05 at every age
        double e0 = 0;
        for (double L : Calibration.lifeTable(expo, dead)[1]) e0 += L;
        System.out.printf("constant m = 0.05: life expectancy %.2f (expect about 20)%n", e0);
        if (Math.abs(e0 - 20) > 0.3) { System.out.println("  FAIL: life table"); fails++; }

        String[][] kinds = {{"Stab wound", "violence"}, {"Killed in a raid", "violence"}, {"Warts", "illness"},
                {"Dwarfism", "illness"}, {"Bone marrow failure", "illness"}, {"Drowning", "accident"},
                {"Old age", "old age"}, {"Hypothermia", "cold/hunger"}, {"Pneumonia", "illness"}};
        for (String[] k : kinds) {
            String got = Calibration.kindName(k[0]);
            if (!got.equals(k[1])) { System.out.println("  FAIL: " + k[0] + " counted as " + got + ", not " + k[1]); fails++; }
        }

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }
}
