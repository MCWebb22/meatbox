package meatbox;

import meatbox.build.Research;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.industry.Goods;
import meatbox.industry.Industry;
import meatbox.knowledge.Ages;
import meatbox.knowledge.Know;
import meatbox.knowledge.Scholars;
import meatbox.tech.Effects;
import meatbox.tech.Eras;
import meatbox.tech.Techs;

/**
 * =============================================================================
 *  INDUSTRY TEST  -  later techs do something, ages have gates, scientists work
 * =============================================================================
 *  1. Every tech from 5,000 BCE on has an effect (tech/Effects).
 *  2. A tech that runs on a good does nothing until the town is supplied.
 *  3. Ages: with one essential missing, nothing of a later age can be found,
 *     by us or by a neighbouring band; with it back, it can.
 *  4. Scientists: their time is the real share of the nation, each works on an
 *     open essential of our age whose groundwork they know, there are none
 *     before writing, and study makes a find likelier.
 *  5. A town started in 1950 runs for 40 years: it digs coal, has electric
 *     light, vaccinates, and far fewer of its babies die than in 3,000 BCE.
 *  6. The same seed gives the same town twice.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class IndustryTest {
    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        // ---- 1. nothing is only a name ------------------------------------------
        StringBuilder idle = new StringBuilder();
        new Sim(Main.newWorld(1));                                              // loads the tables
        for (Techs.Tech t : Techs.ALL) if (t.year >= Effects.FROM && Effects.of(t).isEmpty()) idle.append(' ').append(t.key);
        check(idle.length() == 0, "every tech from " + -Effects.FROM + " BCE on does something" + idle);

        // ---- 2. no fuel, no tractor ---------------------------------------------
        World w = start(1950);
        int tractor = Techs.get("tractor").id;
        w.supply[Goods.FUEL] = false;
        Know.effects(w);
        int without = w.fx[Techs.FX_FARMWORK];
        w.supply[Goods.FUEL] = true;
        Know.effects(w);
        check(Industry.works(w, tractor) && w.fx[Techs.FX_FARMWORK] == 500 && without == 300, "a tractor needs fuel: farm work " + without + " % without, " + w.fx[Techs.FX_FARMWORK] + " % with");

        // ---- 3. the gate between ages ---------------------------------------------
        w = start(1500);
        int printing = Techs.get("printing").id, telescope = Techs.get("telescope").id;
        check(Ages.us(w) == Techs.get("telescope").era().id(), "in 1500 we are in the " + Eras.ALL[Ages.us(w)].name() + " age");
        check(Know.frontier(w).contains(Techs.get("telescope")), "the telescope can be found");
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) Know.set(w, p, printing, 0);
        Know.refresh(w, true);
        check(!Know.frontier(w).contains(Techs.get("telescope")) && Ages.missing(w).length == 1, "without printing it cannot: " + Ages.describe(w));
        java.util.Arrays.fill(w.bandKnow, 0, Know.N, true);
        check(Ages.of(w, 0) == Ages.LAST, "a band that knows everything is in the last age");
        w.bandKnow[printing] = w.bandKnow[telescope] = false;
        check(!Ages.open(Ages.of(w, 0), telescope) && Ages.open(Ages.of(w, 0), printing), "a band without printing cannot take up the telescope");

        // ---- 4. scientists ----------------------------------------------------------
        w = start(1950);
        w.day = 4;
        Scholars.day(w);
        int n = 0;
        double time = 0;
        boolean fit = true;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.sciTech[p] == 0) continue;
            n++;
            time += w.sciPpm[p] / 1e6;
            int t = w.sciTech[p] - 1;
            fit &= Ages.AGE_OF[t] == Ages.us(w) && !w.known[t] && Know.ready(w, p, t);
        }
        double want = Scholars.nation(w) * Scholars.PER_MILLION[Ages.us(w)] / 1e6;
        check(n > 0 && Math.abs(time - want) < 0.0001, String.format("%d people share %.4f full-time posts (%d per million of %d)", n, want, Scholars.PER_MILLION[Ages.us(w)], Scholars.nation(w)));
        check(fit, "each works on an open essential they know the groundwork for");
        Techs.Tech job = null;
        for (int p = 0; p < w.popHi && job == null; p++) if (w.alive[p] && w.sciTech[p] != 0) job = Techs.ALL.get(w.sciTech[p] - 1);
        double before = meatbox.knowledge.Invent.perYear(w, job);
        for (int p = 0; p < w.popHi; p++) if (w.sciTech[p] != 0) w.studied[p] = 10;
        double after = meatbox.knowledge.Invent.perYear(w, job);
        check(before > 0 && after > before * 1.5, String.format("full-time study raises the chance of finding %s from %.4f to %.4f a year", job.name, before, after));
        w = start(-20_000);
        w.day = 4;
        Scholars.day(w);
        check(Scholars.posts(w) == 0 && Scholars.describe(w).isEmpty(), "no scientists before writing");

        // ---- research speeds up by the same factor every age ----
        boolean steady = true;
        for (int e = 1; e <= Ages.LAST; e++) steady &= Math.abs(Scholars.speed(e) / Scholars.speed(e - 1) - Scholars.GROWTH) < 1e-9;
        check(steady && Scholars.GROWTH > 1, String.format("each age researches %.1f times as fast as the last; today %.0f times the Upper Palaeolithic", Scholars.GROWTH, Scholars.speed(Ages.LAST)));
        double[] mean = new double[Eras.ALL.length];
        int[] cnt = new int[mean.length];
        for (Techs.Tech x : Techs.ALL) { mean[Ages.AGE_OF[x.id]] += Math.log(Know.HARD[x.id]); cnt[Ages.AGE_OF[x.id]]++; }
        boolean level = true;
        for (int e = 1; e < mean.length; e++) level &= Math.abs(mean[e] / cnt[e] - mean[0] / cnt[0]) < 1e-6;
        check(level, "apart from that no age's techs are harder than another's");

        // ---- 5. a town of 1950 -------------------------------------------------------
        World t = run(1950, 40), old = run(-3_000, 40);
        System.out.println("  " + Industry.report(t).replace("\n", "\n  "));
        check(t.indTotal[Goods.COAL] > 0, "coal was dug");
        check(t.supply[Goods.POWER], "the town has electricity");
        check(t.vaccinated > 0, t.vaccinated + " vaccinations");
        int imNew = t.ageBucket[0] * 1000 / Math.max(1, t.births), imOld = old.ageBucket[0] * 1000 / Math.max(1, old.births);
        check(imNew * 2 < imOld, "deaths under one per 1,000 births: " + imNew + " from 1950, " + imOld + " from 3,000 BCE");

        // ---- 6. repeatable -----------------------------------------------------------
        World u = run(1950, 40);
        check(u.popCount == t.popCount && u.deaths == t.deaths && u.studyDays == t.studyDays && java.util.Arrays.equals(u.indTotal, t.indTotal), "the same seed gives the same town");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** The fixed-seed world, with its people knowing what was known by `year`. */
    static World start(int year) {
        World w = Main.newWorld(Main.FIXED_SEED);
        new Sim(w);
        Research.start(w, year);
        return w;
    }

    static World run(int year, int years) {
        World w = start(year);
        for (int d = 0; d < years * 365; d++) w.sim.day();
        return w;
    }
}
