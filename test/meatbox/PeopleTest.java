package meatbox;

import meatbox.core.Config;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.people.Names;
import meatbox.people.PeopleCatalogue;
import meatbox.people.Personality;
import meatbox.ui.Browser;
import meatbox.ui.MindLog;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static meatbox.core.World.*;
import static meatbox.people.Personality.*;

/**
 * =============================================================================
 *  PEOPLE TEST  -  names, personalities, needs and the thought log
 * =============================================================================
 *  1. The name and personality tables pass PeopleCatalogue.check(), and
 *     docs/names-catalogue.md and docs/personality-catalogue.md are current.
 *  2. Founders' types come out near the MBTI Manual's US frequencies.
 *  3. Children resemble their parents (heritability), and everyone alive has a
 *     name, and no two living brothers or sisters share one.
 *  4. Personality shows in behaviour: Extraverts socialise more than
 *     Introverts, Intuitive Prospectors explore more than Observant Judgers.
 *  5. The thought log has today's line for everyone, and the Mind text builds.
 *
 *  Run with  test.sh  /  test.bat. Exit 0 = pass.
 */
public final class PeopleTest {
    public static void main(String[] args) throws Exception {
        int fails = 0;

        // ---- 1. tables and docs ------------------------------------------------
        List<String> bad = PeopleCatalogue.check();
        for (String b : bad) System.out.println("  catalogue: " + b);
        System.out.println("name traditions " + Names.KEY.length + ", names " + Names.count() + ", table problems " + bad.size());
        if (!bad.isEmpty()) { System.out.println("  FAIL: fix the tables in src/meatbox/people/"); fails++; }
        for (String which : new String[] {"names", "personality"}) {
            Path doc = Path.of("docs/" + which + "-catalogue.md");
            if (!Files.exists(doc)) { System.out.println(doc + " not found (run from the repo folder to check it)"); continue; }
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            PeopleCatalogue.write(new PrintStream(buf, true, StandardCharsets.UTF_8), which);
            String want = buf.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
            String have = Files.readString(doc, StandardCharsets.UTF_8).replace("\r\n", "\n");
            boolean same = want.equals(have);
            System.out.println(doc + " up to date: " + same);
            if (!same) { System.out.println("  FAIL: run  java -cp out meatbox.people.PeopleCatalogue " + which + " > " + doc); fails++; }
        }

        // ---- 2. founders' type frequencies -----------------------------------
        World f = Main.newWorld(Main.FIXED_SEED);
        int n = 4000, e = 0, s = 0, j = 0, tm = 0, tf = 0, men = 0;
        for (int i = 0; i < n; i++) {
            f.sex[0] = (byte) (i % 2 == 0 ? Config.SEX_M : Config.SEX_F);
            Personality.founder(f, 0);
            if ((f.pers[AX_E] & 0xFF) >= 128) e++;
            if ((f.pers[AX_N] & 0xFF) < 128) s++;
            if ((f.pers[AX_J] & 0xFF) >= 128) j++;
            if ((f.pers[AX_T] & 0xFF) >= 128) { if (i % 2 == 0) tm++; else tf++; }
            if (i % 2 == 0) men++;
        }
        int pe = e * 100 / n, ps = s * 100 / n, pj = j * 100 / n, ptm = tm * 100 / men, ptf = tf * 100 / (n - men);
        System.out.printf("founders: E %d%% (US 49), S %d%% (73), J %d%% (54), T men %d%% (56), T women %d%% (25)%n", pe, ps, pj, ptm, ptf);
        if (pe < 42 || pe > 56 || ps < 64 || ps > 82 || pj < 47 || pj > 61 || ptm < 48 || ptm > 64 || ptf < 17 || ptf > 33) {
            System.out.println("  FAIL: founders' types are far from the frequencies they are drawn to give"); fails++;
        }

        // ---- 3. a living tribe: heritability and names ------------------------
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        Browser br = new Browser(w, sim);
        long[] gDays = new long[4], pDays = new long[4];          // social days: I, E; explore days: SJ, NP
        long[] gp = new long[4];
        for (int d = 0; d < 60 * 365; d++) {
            br.step();
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p] || Config.years(w.age[p]) < 15) continue;
                int goal = w.mind[p * MIND_N + M_GOAL] & 0xFF;
                int ei = high(w, p, AX_E) ? 1 : 0;
                pDays[ei]++; if (goal == G_SOCIAL) gDays[ei]++;
                boolean nP = high(w, p, AX_N) && !high(w, p, AX_J), sJ = !high(w, p, AX_N) && high(w, p, AX_J);
                if (nP || sJ) { gp[nP ? 3 : 2]++; if (goal == G_EXPLORE) gp[nP ? 1 : 0]++; }
            }
        }
        double sxy = 0, sxx = 0, syy = 0, mx = 0, my = 0; int pairs = 0;
        // one camp has only ~25 families, too few for a steady slope: pool three worlds
        double[][] pts = new double[3 * Config.MAX_POP * NAX][];
        World[] worlds = {w, null, null};
        long[] extra = {1, 0x3039};
        for (int k = 1; k < 3; k++) {
            worlds[k] = Main.newWorld(extra[k - 1]);
            Sim s2 = new Sim(worlds[k]);
            for (int d = 0; d < 60 * 365; d++) s2.day();
        }
        for (World v : worlds)
            for (int c = 0; c < v.popHi; c++) {
                int m = v.mother[c], fa = v.father[c];
                if (!v.alive[c] || m == NOBODY || fa == NOBODY || !v.alive[m] || !v.alive[fa] || v.age[m] <= v.age[c] || v.age[fa] <= v.age[c]) continue;
                for (int ax = 0; ax < NAX - 1; ax++) {        // the four letter scales (Identity also has genes and age in it)
                    double x = ((v.pers[m * NAX + ax] & 0xFF) + (v.pers[fa * NAX + ax] & 0xFF)) / 2.0, y = v.pers[c * NAX + ax] & 0xFF;
                    pts[pairs++] = new double[] {x, y};
                }
            }
        for (int i = 0; i < pairs; i++) { mx += pts[i][0]; my += pts[i][1]; }
        mx /= Math.max(1, pairs); my /= Math.max(1, pairs);
        for (int i = 0; i < pairs; i++) { double dx = pts[i][0] - mx, dy = pts[i][1] - my; sxy += dx * dy; sxx += dx * dx; syy += dy * dy; }
        double slope = sxx == 0 ? 0 : sxy / sxx;
        System.out.printf("heritability: child on mid-parent slope %.2f over %d scale pairs in 3 worlds (drawn at 0.45)%n", slope, pairs);
        if (pairs < 120 || slope < 0.15 || slope > 0.8) { System.out.println("  FAIL: children should resemble their parents, not copy them"); fails++; }

        int unnamed = 0, clash = 0, sibs = 0;
        Set<String> seen = new HashSet<>();
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            if (w.given[p] == Names.NONE || Names.given(w, p).isEmpty()) { unnamed++; continue; }
            if (!seen.add(w.fam[p] + ":" + Names.given(w, p))) clash++;
            for (int q = p + 1; q < w.popHi; q++)
                if (w.alive[q] && w.given[q] == w.given[p] && w.mother[q] == w.mother[p] && w.mother[p] != NOBODY
                        && w.momSerial[q] == w.momSerial[p]) sibs++;
        }
        System.out.printf("names: %d alive, %d without a name, %d living brothers or sisters with the same name; %d share a name "
                + "within their family (old lists are short, and some are named after a grandparent) e.g. %s%n",
                w.popCount, unnamed, sibs, clash, Names.origin(w, firstAlive(w)));
        if (unnamed > 0) { System.out.println("  FAIL: everyone needs a name"); fails++; }
        if (sibs > 0) { System.out.println("  FAIL: brothers and sisters should not share a name"); fails++; }

        // ---- 4. personality shows in what they do -----------------------------
        double socI = gDays[0] * 1000.0 / Math.max(1, pDays[0]), socE = gDays[1] * 1000.0 / Math.max(1, pDays[1]);
        double expSJ = gp[0] * 1000.0 / Math.max(1, gp[2]), expNP = gp[1] * 1000.0 / Math.max(1, gp[3]);
        System.out.printf("socialising per 1000 adult days: Introverts %.1f, Extraverts %.1f; exploring: SJ %.1f, NP %.1f%n", socI, socE, expSJ, expNP);
        if (socE <= socI) { System.out.println("  FAIL: Extraverts should socialise more than Introverts"); fails++; }
        if (expNP <= expSJ) { System.out.println("  FAIL: Intuitive Prospectors should explore more than Observant Judgers"); fails++; }

        // ---- 5. the thought log ------------------------------------------------
        int noLog = 0, textFail = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || br.journal.life[p] == null) continue;
            var l = br.journal.life[p];
            if (w.age[p] >= 2 && l.logN > 0 && l.logDay != w.day) noLog++;
            try { if (!MindLog.format(w, p, l, 60).contains("THE LAST")) textFail++; } catch (RuntimeException ex) { textFail++; }
        }
        System.out.printf("thought log: %d people missing days, %d Mind texts failed%n", noLog, textFail);
        if (noLog > 0 || textFail > 0) { System.out.println("  FAIL: the thought log should hold every day for everyone"); fails++; }

        System.out.println(fails == 0 ? "PEOPLE TEST PASSED" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    static int firstAlive(World w) { for (int p = 0; p < w.popHi; p++) if (w.alive[p]) return p; return 0; }
}
