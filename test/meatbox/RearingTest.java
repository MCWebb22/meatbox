package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.diet.Diet;
import meatbox.people.Rearing;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  REARING TEST  -  diet quality, growth, birth spacing, orphans, camp work
 * =============================================================================
 *  1. The store's make-up follows what came in, and scales with eating.
 *  2. A grain-only store: protein and iron status fall, vitamin C runs out
 *     within ~3 months; game meat keeps them up.
 *  3. A child short of protein is stunted more than a well-fed one.
 *  4. A baby's death ends the mother's nursing pause within LAM_AFTER_LOSS days;
 *     farmers' pause is shorter than foragers', and lean times lengthen it.
 *     A hungry band sends a family away even when no neighbour is friendly.
 *  5. A mother dies: her small child is taken in, by her own mother first.
 *  6. Fixed seed, 40 years: hardly anyone aged 5+ spends a day with nothing to
 *     do; camp work happens; nobody's status is out of 0..10000.
 *
 *  Run with  test.sh  /  test.bat . Exit 0 = pass.
 */
public final class RearingTest {
    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        World w = Main.newWorld(Main.FIXED_SEED);
        new Sim(w);

        System.out.println("the store:");
        java.util.Arrays.fill(w.storeSrc, 0);
        w.food = 0; w.storeVitC = 0;
        w.food += 300_000; Diet.add(w, Diet.SRC_GRAIN, 300_000);
        w.food += 100_000; Diet.add(w, Diet.SRC_GAME, 100_000);
        Diet.dayStart(w);
        check(Diet.pct(w, Diet.SRC_GRAIN) == 75 && Diet.pct(w, Diet.SRC_GAME) == 25, "grain 75 %, game 25 %: " + Diet.mix(w));
        check(w.dens[Diet.N_PROT] == (16 * 3 + 170) / 4, "protein density is the mix's: " + w.dens[Diet.N_PROT]);
        w.food /= 2;
        Diet.dayStart(w);
        check(Diet.pct(w, Diet.SRC_GRAIN) == 75 && w.storeSrc[Diet.SRC_GRAIN] + w.storeSrc[Diet.SRC_GAME] == w.food, "half eaten: the same mix, sources add up to the store");

        System.out.println("grain only vs game:");
        int p = firstAdult(w, SEX_M);
        java.util.Arrays.fill(w.storeSrc, 0);
        w.storeVitC = 0;
        w.storeSrc[Diet.SRC_GRAIN] = w.food;
        for (int d = 0; d < 90; d++) { Diet.dayStart(w); Diet.daily(w, p, 30, NEED_M, NEED_M, NOBODY); }
        check(Diet.vitcDef(w, p) > 5000, "90 days on stored grain: vitamin C gone (deficiency " + Diet.vitcDef(w, p) + ")");
        check(Diet.status(w, p, Diet.N_PROT) < 9000, "protein below full: " + Diet.status(w, p, Diet.N_PROT));
        check(Diet.sugar(w, p) > 3000, "a starchy diet: sugar exposure " + Diet.sugar(w, p));
        java.util.Arrays.fill(w.storeSrc, 0);
        w.storeSrc[Diet.SRC_GAME] = w.food / 3; w.storeSrc[Diet.SRC_WILD] = w.food - w.food / 3;
        w.storeVitC = w.food * 60 / 1000;
        for (int d = 0; d < 120; d++) { Diet.add(w, Diet.SRC_WILD, (long) w.popCount * 1500); Diet.dayStart(w); Diet.daily(w, p, 30, NEED_M, NEED_M, NOBODY); }
        check(Diet.vitcDef(w, p) == 0 && Diet.protDef(w, p) == 0, "120 days of fresh wild food and game: no deficiency");

        System.out.println("growth:");
        int c = firstChild(w);
        if (c < 0) check(false, "a child to test");
        else {
            Diet.clear(w, c);
            int fed = Diet.stuntMm(w, c, 2);
            w.nutr[c * Diet.NNUT + Diet.N_PROT] = 2000;
            int hungry = Diet.stuntMm(w, c, 2);
            check(hungry > fed + 3, "a toddler short of protein loses " + hungry + " mm a month, a fed one " + fed);
        }

        System.out.println("birth spacing:");
        check(Rearing.LAM_FARMER < Rearing.LAM_FORAGER, "farmers' nursing pause " + Rearing.LAM_FARMER + " < foragers' " + Rearing.LAM_FORAGER);
        World lean = Main.newWorld(Main.FIXED_SEED);
        int fedDays = 0, leanDays = 0;
        for (int d = 0; d < 400; d++) {
            lean.day = d;
            lean.leanQ = 65536; fedDays += Rearing.pauseStep(lean, 5000);
            lean.leanQ = 0; leanDays += Rearing.pauseStep(lean, 5000);
        }
        check(leanDays == fedDays * (100 - LEAN_NURSE_PCT) / 100, "400 days of nursing pause run " + fedDays + " in good times, " + leanDays + " in lean ones");

        System.out.println("hungry times:");
        for (int b = 0; b < lean.nBands; b++) { lean.bandAtt[b] = -5000; lean.usAtt[b] = -5000; }   // cool, but not at war
        lean.day = meatbox.society.Neighbours.MONTH_DAY;
        lean.leanQ = 65536; lean.food = 0;
        meatbox.society.Neighbours.day(lean);
        check(lean.dispersed == 0, "nobody leaves while foraging pays");
        lean.leanQ = 0;
        meatbox.society.Neighbours.day(lean);
        check(lean.dispersed > 0, "stripped land and an empty store: " + lean.dispersed + " left, though no neighbour is friendly");

        World w2 = Main.newWorld(Main.FIXED_SEED * 3);
        Sim s2 = new Sim(w2);
        int baby = -1;
        for (int d = 0; d < 20 * 365 && baby < 0; d++) {
            s2.day();
            for (int i = 0; i < w2.popHi; i++)
                if (w2.alive[i] && w2.age[i] == 10 && w2.livingMother(i) != NOBODY && w2.preg[w2.livingMother(i)] < -LAM_AFTER) { baby = i; break; }
        }
        if (baby < 0) check(false, "a newborn to test");
        else {
            int m = w2.livingMother(baby);
            int before = w2.preg[m];
            w2.cause[baby] = (char) meatbox.illness.Catalogue.ORGANFAIL.id;
            w2.kill(baby);
            check(before < -Rearing.LAM_AFTER_LOSS && w2.preg[m] == -Rearing.LAM_AFTER_LOSS,
                    "the baby died: the pause went from " + -before + " to " + -w2.preg[m] + " days");
        }

        System.out.println("orphans:");
        for (int d = 0; d < 5 * 365; d++) s2.day();
        int kid = -1;
        for (int i = 0; i < w2.popHi && kid < 0; i++)
            if (w2.alive[i] && w2.age[i] < 4 * 365 && w2.livingMother(i) != NOBODY) kid = i;
        if (kid < 0) check(false, "a small child with a mother");
        else {
            int m = w2.livingMother(kid), g = w2.livingGrandmother(kid);
            w2.cause[m] = (char) meatbox.illness.Catalogue.ORGANFAIL.id;
            w2.kill(m);
            int carer = w2.carerOf(kid);
            check(carer != NOBODY, "the mother died: someone took the child in (" + (carer == NOBODY ? "-" : w2.personName(carer)) + ")");
            if (g != NOBODY && !w2.bed[g]) check(carer == g, "her own mother first");
        }

        System.out.println("40 years, fixed seed:");
        World w3 = Main.newWorld(Main.FIXED_SEED);
        Sim s3 = new Sim(w3);
        long idle = 0, all = 0, camp = 0;
        boolean inRange = true;
        for (int d = 0; d < 40 * 365; d++) {
            s3.day();
            if (d % 7 != 0) continue;
            for (int i = 0; i < w3.popHi; i++) {
                if (!w3.alive[i] || w3.age[i] < 5 * 365) continue;
                int g = w3.mind[i * MIND_N + M_GOAL] & 0xFF;
                all++;
                if (g == G_IDLE) idle++;
                if (g == G_CAMP) camp++;
                for (int n = 0; n < Diet.NNUT; n++) if (w3.nutr[i * Diet.NNUT + n] > HP_MAX) inRange = false;
            }
        }
        check(idle * 100 < all * 3, "idle days aged 5+: " + (idle * 1000 / Math.max(1, all)) / 10.0 + " % (was ~20 %)");
        check(camp > 0, "camp work days: " + (camp * 1000 / Math.max(1, all)) / 10.0 + " %");
        check(inRange, "every nutrient status within 0..10000");
        check(w3.popCount > 0, "the band lives: " + w3.popCount);

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    static final int LAM_AFTER = Rearing.LAM_AFTER_LOSS + 30;

    static int firstAdult(World w, int sex) {
        for (int i = 0; i < w.popHi; i++) if (w.alive[i] && w.sex[i] == sex && w.age[i] >= 20 * 365) return i;
        return 0;
    }

    static int firstChild(World w) {
        for (int i = 0; i < w.popHi; i++) if (w.alive[i] && w.age[i] < 5 * 365) return i;
        return -1;
    }
}
