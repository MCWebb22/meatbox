package meatbox;

import meatbox.arts.Arts;
import meatbox.arts.Forms;
import meatbox.arts.Works;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Catalogue;
import meatbox.weather.Disasters;

/**
 * =============================================================================
 *  ARTS TEST  -  songs live in people, die with them, and can save lives
 * =============================================================================
 *  1. In 40 years people make, perform, learn and lose pieces; the counts add up
 *     and nobody carries more than they can hold.
 *  2. A song whose last holder dies is lost; a written one is not.
 *  3. A tale of an earlier fire: those who know it are hurt less often.
 *  4. Living works rarely share a title.
 *  5. The same seed gives the same songs.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class ArtsTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        World w = run(40);
        System.out.println("  " + Arts.report(w).replace("\n", "\n  "));
        check(w.worksMade > 10 && w.artShows > 500 && w.artFeasts > 10, w.worksMade + " works made, " + w.artShows + " performances, " + w.artFeasts + " feasts");
        check(w.worksLost > 0 && w.worksLost < w.worksMade + w.worksBrought, w.worksLost + " lost");
        int[] hold = w.wkHolders.clone();
        Arts.count(w);
        int living = 0, orphan = 0;
        for (int k = 0; k < w.nWorks; k++) if (Works.alive(w, k)) {
            living++;
            if (!Forms.ALL[w.wkForm[k]].made() && !w.wkWritten[k] && w.wkHolders[k] == 0) orphan++;
        }
        check(living > 5 && orphan == 0 && hold.length == w.wkHolders.length, living + " works alive, each unwritten song known by someone");

        // ---- 2. the last singer ------------------------------------------------------
        int p = adult(w, -1), a = song(w, p), b = song(w, p);
        w.wkWritten[b] = true;
        for (int q = 0; q < w.popHi; q++) for (int i = 0; i < Arts.REP; i++) {
            int k = w.artRep[q * Arts.REP + i];
            if (q != p && (k == a || k == b)) w.artRep[q * Arts.REP + i] = Works.NONE;
        }
        Arts.count(w);
        check(Works.alive(w, a) && w.wkHolders[a] == 1, "a song one person knows is still alive");
        for (int i = 0; i < Arts.REP; i++) w.artRep[p * Arts.REP + i] = Works.NONE;
        Arts.count(w);
        check(!Works.alive(w, a) && Works.alive(w, b), "it is lost with its last singer; the written one is not");

        // ---- 3. the warning tale -------------------------------------------------------
        int t = song(w, p), other = adult(w, p);
        w.wkDis[t] = (byte) Disasters.K_FIRE;
        for (int i = 0; i < Arts.REP; i++) w.artRep[other * Arts.REP + i] = Works.NONE;
        check(Arts.warned(w, p, Disasters.K_FIRE) > 0 && Arts.warned(w, p, Disasters.K_FLOOD) == 0 && Arts.warned(w, other, Disasters.K_FIRE) == 0,
                "a tale of a fire warns of fires, not floods, and only those who know it");
        int knew = 0, not = 0;
        for (int i = 0; i < 4000; i++) {
            if (hit(w, p)) knew++;
            if (hit(w, other)) not++;
        }
        check(not > 100 && knew * 10 < not * 6, "in 4,000 fires each: hurt " + knew + " times with the tale, " + not + " without");

        // ---- 4. titles --------------------------------------------------------------------
        World u = run(40);
        java.util.Map<String, Integer> seen = new java.util.HashMap<>();
        int same = 0, n = 0;
        for (int k = 0; k < u.nWorks; k++) if (Works.alive(u, k)) { n++; if (seen.merge(u.wkTitle[k], 1, Integer::sum) > 1) same++; }
        check(same * 10 <= n, same + " of " + n + " living works share a title with another");

        // ---- 5. repeatable -------------------------------------------------------------------
        World v = run(40);
        check(u.worksMade == v.worksMade && u.artShows == v.artShows && u.popCount == v.popCount
                && java.util.Arrays.equals(u.wkTitle, v.wkTitle), "the same seed gives the same songs");

        // songs pull customs toward their makers' views, never to the end of the scale
        World c = Main.newWorld(101);
        new Sim(c);
        meatbox.build.Research.start(c, -6_000);
        int was = meatbox.society.Culture.us(c, meatbox.society.Culture.C_SHARE);
        for (int d = 0; d < 20 * 365; d++) c.sim.day();
        int now = meatbox.society.Culture.us(c, meatbox.society.Culture.C_SHARE);
        check(was < 190 && Math.abs(now - was) < 25, "a farming village's custom of sharing holds steady over 20 years: " + was + ", then " + now);

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** One house fire around p, healed again at once: was p hurt? */
    static boolean hit(World w, int p) {
        int before = w.disHurt[Disasters.K_FIRE];
        Disasters.strike(w, p, Disasters.K_FIRE, 100, Catalogue.BURN.id, 1);
        boolean hurt = w.disHurt[Disasters.K_FIRE] > before;
        if (hurt) for (int s = 0; s < meatbox.core.Config.NSLOTS; s++) if (w.affId[p * meatbox.core.Config.NSLOTS + s] != 0) w.health.clearSlot(p, s);
        return hurt;
    }

    /** A new song or tale (not a thing) made and known by p. */
    static int song(World w, int p) {
        for (;;) {
            int k = Works.make(w, p);
            if (Forms.ALL[w.wkForm[k]].made()) continue;
            Arts.learn(w, p, k, 100);
            return k;
        }
    }

    /** A living adult other than `not`. */
    static int adult(World w, int not) {
        for (int p = 0; p < w.popHi; p++) if (p != not && w.alive[p] && w.age[p] > 20 * 365) return p;
        throw new IllegalStateException("nobody");
    }

    /** The fixed-seed band after `years`. */
    static World run(int years) {
        World w = WeatherTest.start(-20_000);
        for (int d = 0; d < years * 365; d++) w.sim.day();
        return w;
    }
}
