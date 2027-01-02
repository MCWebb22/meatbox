package meatbox;

import meatbox.build.Research;
import meatbox.core.Config;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.education.Money;
import meatbox.education.University;
import meatbox.knowledge.Scholars;

/**
 * =============================================================================
 *  EDUCATION TEST  -  family money decides who can go to college
 * =============================================================================
 *  1. No money, students or degrees before coins and universities.
 *  2. The same young person: a poor family cannot pay, a richer one can, and a
 *     poor one that handles money well is offered more help than one that does not.
 *  3. Nobody studies unless admitted; a graduate is preferred as a scientist.
 *  4. Towns run from 1960: students, graduates, some who fail and some whose
 *     money runs out; the rich go more often than the poor; the share who
 *     handle money well is near the real 29 %; nobody's savings are negative.
 *  5. In a medieval town no woman goes to college.
 *  6. The same seed gives the same town twice.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class EducationTest {
    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        // ---- 1. nothing before money ------------------------------------------------
        World w = run(-8_000, 3, Main.FIXED_SEED);
        long any = 0;
        for (int p = 0; p < w.popHi; p++) any += w.income[p] + w.savings[p] + w.degree[p] + w.eduYear[p];
        check(any == 0 && Money.report(w).isEmpty() && University.report(w).isEmpty(), "no money or college in 8,000 BCE");

        // ---- 2. who can pay ---------------------------------------------------------
        w = run(1960, 3, Main.FIXED_SEED);
        int kid = -1, mom = -1;
        for (int p = 0; p < w.popHi && kid < 0; p++) {
            if (!w.alive[p]) continue;
            mom = w.livingMother(p);
            if (mom != World.NOBODY) kid = p;
        }
        int k = w.hearth[mom];
        long usual = 0, n = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.hearth[p] != k && w.income[p] > 0) { usual += w.income[p]; n++; }
        usual /= n;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.hearth[p] == k) { w.income[p] = 0; w.savings[p] = 0; w.moneySkill[p] = 10; }
        int man = meatbox.society.Bonds.spouseOf(w, k);
        if (man != World.NOBODY) w.moneySkill[man] = 10;
        University.Offer poor = University.offer(w, kid);
        w.moneySkill[k] = 90;
        University.Offer able = University.offer(w, kid);
        w.income[k] = usual * 12;
        University.Offer rich = University.offer(w, kid);
        check(poor.cost() > 0 && !poor.canPay(), "a family with no income, bad with money, cannot pay for college");
        check(able.grant() + able.loan() > poor.grant() + poor.loan(), "the same family, good with money, finds more grants and loans: " + (poor.grant() + poor.loan()) / 1000 + " -> " + (able.grant() + able.loan()) / 1000 + " days' pay");
        check(rich.canPay() && rich.grant() == 0, "with a high income it can pay, and gets no grant");

        // ---- 3. scientists --------------------------------------------------------------
        w = start(1950, Main.FIXED_SEED);
        w.day = 4;
        Scholars.day(w);
        int sci = first(w), t = w.sciTech[sci];
        for (int p = 0; p < w.popHi; p++) if (p != sci) w.degree[p] = 1;
        w.sciTech[sci] = 0;
        w.day = 34;
        Scholars.day(w);
        int now = 0, grads = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.sciTech[p] != 0) { now++; grads += w.degree[p]; }
        check(t != 0 && now > 0 && grads * 2 > now, "graduates are chosen as scientists: " + grads + " of " + now);

        // ---- 4. towns from 1960 ---------------------------------------------------------
        int[] cohort = new int[6], went = new int[6];
        int good = 0, done = 0, failed = 0, broke = 0, seeds = 0;
        boolean sound = true;
        for (long seed : new long[] {5, 7, 9}) {
            World x = run(1960, 40, seed);
            for (int i = 0; i < 6; i++) { cohort[i] += x.eduCohort[i]; went[i] += x.eduWent[i]; }
            good += Money.competentPct(x); done += x.eduGraduates; failed += x.eduFailed; broke += x.eduBroke; seeds++;
            for (int p = 0; p < x.popHi; p++) sound &= x.savings[p] >= 0 && x.loan[p] >= 0 && x.moneySkill[p] >= 0 && x.moneySkill[p] <= 100;
            if (seeds == 1) System.out.print("  " + (Money.report(x) + University.report(x)).trim().replace("\n", "\n  ") + "\n");
        }
        int lo = went[0] + went[1], hi = went[4] + went[5], all = 0, w6 = 0;
        for (int i = 0; i < 6; i++) { all += cohort[i]; w6 += went[i]; }
        int pLo = lo * 100 / Math.max(1, cohort[0] + cohort[1]), pHi = hi * 100 / Math.max(1, cohort[4] + cohort[5]), pAll = w6 * 100 / Math.max(1, all);
        check(done > 0 && failed > 0 && broke > 0, done + " degrees, " + failed + " failed, " + broke + " ran out of money");
        check(pHi > pLo + 10, "went to college: poorest third " + pLo + " %, richest " + pHi + " % (USA: about 45 points between those thirds)");
        check(pAll > 40 && pAll < 80, "of all who grew up " + pAll + " % went (USA, born 1980-82: 62 %)");
        check(good / seeds >= 18 && good / seeds <= 42, good / seeds + " % of adults handle money well (USA 2021: 29 %)");
        check(sound, "no negative savings or debts, skill within 0..100");

        // ---- 5. the Middle Ages, 6. repeatable ----------------------------------------------
        World a = run(1300, 60, 7), b = run(1300, 60, 7);
        boolean women = false;
        for (int p = 0; p < a.popHi; p++) women |= a.alive[p] && a.sex[p] == Config.SEX_F && a.eduFrom[p] >= 2;
        check(!women && a.eduStarted <= 10, "from 1300: " + a.eduStarted + " students in 60 years, no women");
        check(a.popCount == b.popCount && a.feesPaid == b.feesPaid && a.eduStarted == b.eduStarted && java.util.Arrays.equals(a.savings, b.savings), "the same seed gives the same town");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    static int first(World w) { for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.sciTech[p] != 0) return p; return 0; }

    static World start(int year, long seed) {
        World w = Main.newWorld(seed);
        new Sim(w);
        Research.start(w, year);
        return w;
    }

    static World run(int year, int years, long seed) {
        World w = start(year, seed);
        for (int d = 0; d < years * 365; d++) w.sim.day();
        return w;
    }
}
