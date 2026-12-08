package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.household.Estate;
import meatbox.household.Hearths;

import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  HOUSEHOLD TEST  -  larders, sharing, property, theft and repute hold together
 * =============================================================================
 *  1. Estate.gini on known numbers: all equal 0, one holds everything ~1.
 *  2. A 200-year forager run (the regression seed), checked every month:
 *     - the larders add up to w.larderSum, none is negative, and they never hold
 *       more than the band's total food (beyond a day's rounding)
 *     - everyone eats at a living keeper's hearth
 *     - most meat is shared beyond the hunter's hearth; hungry hearths ask and get food
 *     - the wealth Gini is forager-like (under 0.45)
 *     - the household report builds
 *  3. The same world started in 8,000 BCE (farming known), 200 years: land is
 *     claimed and inherited, some households end up with none, the wealth Gini is
 *     in the range real farmers show, and bride price is paid where wives join
 *     their husbands' people.
 *
 *  Run with  test.sh  /  test.bat. Exit 0 = pass.
 */
public final class HouseholdTest {
    static int fails;

    public static void main(String[] args) {
        if (Hearths.OFF) { System.out.println("households are off: nothing to test"); return; }
        gini();
        int foragerGini = foragers();
        farmers(foragerGini);
        System.out.println(fails == 0 ? "PASS: households" : "FAIL: " + fails + " household checks");
        if (fails > 0) System.exit(1);
    }

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static void gini() {
        check(Estate.gini(new long[] {5, 5, 5, 5}, 4) == 0, "Gini of equal holdings is 0");
        int g = Estate.gini(new long[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 100}, 10);
        check(g == 900, "Gini when one of 10 holds all: " + g + " (0.9)");
    }

    static int foragers() {
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        int bad = 0, badHearth = 0, months = 0;
        long giniSum = 0;
        for (int d = 0; d < 200 * 365; d++) {
            sim.day();
            if (w.day % 30 != 5) continue;
            months++;
            long sum = 0;
            boolean neg = false;
            for (int p = 0; p < w.popHi; p++) { sum += w.larder[p]; if (w.larder[p] < 0) neg = true; }
            if (sum != w.larderSum || neg || w.larderSum > w.food + (long) w.popCount * 2400) bad++;
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p]) continue;
                int k = w.hearth[p];
                if (k == NOBODY || !w.alive[k] || w.hearth[k] != k) { badHearth++; break; }
            }
            giniSum += w.giniWealth;
        }
        check(bad == 0, "larders add up and stay within the band's food (" + bad + " bad months of " + months + ")");
        check(badHearth == 0, "everyone eats at a living keeper's hearth (" + badHearth + " bad months)");
        long meat = w.sharedMeat + w.keptMeat;
        check(meat > 0 && w.sharedMeat * 100 / meat >= 50, "most meat is shared beyond the hunter's hearth: " + (meat == 0 ? 0 : w.sharedMeat * 100 / meat) + " %");
        check(w.asks > 0 && w.gifts > 0, "hungry hearths ask (" + w.asks + ") and are given food (" + w.gifts + ")");
        int g = (int) (giniSum / Math.max(1, months));
        check(g > 50 && g < 450, "forager wealth Gini " + g / 1000.0 + " (real ~0.25)");
        String r = Estate.report(w);
        check(r.contains("HOUSEHOLDS") && r.contains("repute:"), "household report builds");
        check(w.thefts >= 0 && w.theftsCaught <= w.thefts, "thefts " + w.thefts + ", caught " + w.theftsCaught);
        return g;
    }

    static void farmers(int foragerGini) {
        World w = Main.newWorld(Main.FIXED_SEED);                // the regression world, but starting in 8,000 BCE: farming known
        meatbox.build.Research.start(w, -8_000);
        Sim sim = new Sim(w);
        long giniSum = 0;
        int months = 0, landlessMax = 0;
        for (int d = 0; d < 200 * 365; d++) {
            sim.day();
            if (w.fields == 0 || w.day % 30 != 5) continue;
            months++;
            giniSum += w.giniWealth;
            landlessMax = Math.max(landlessMax, w.landlessPct);
        }
        if (months < 12 * 20) { check(false, "the 8,000 BCE world farmed only " + months / 12 + " years"); return; }
        check(w.landClaims > 0, "land was claimed: " + w.landClaims);
        check(w.inheritances > 0, "property was inherited: " + w.inheritances);
        check(landlessMax > 0, "some households had no land (at most " + landlessMax + " %)");
        int g = (int) (giniSum / months);
        check(g > 100 && g < 700, "farmers' wealth Gini " + g / 1000.0 + " (foragers' " + foragerGini / 1000.0 + "; real farmers ~0.3-0.6)");
        check(w.bridePrices > 0 || meatbox.society.Culture.us(w, meatbox.society.Culture.C_PATRI) < 128, "bride price paid where wives join husbands: " + w.bridePrices);
    }
}
