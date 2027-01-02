package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.play.Play;
import meatbox.play.Sport;
import meatbox.society.Ties;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  PLAY TEST  -  children's games, and matches between bands
 * =============================================================================
 *  1. Children play in every age, and grow up with ordinary skills.
 *  2. A child who only works learns less than one who plays.
 *  3. Aim makes a better hunter, hands a better gatherer; the average is unchanged.
 *  4. Matches are played; friends make a better team; a match eases a quarrel.
 *  5. Leagues come with the telegraph, and have champions.
 *  6. The same seed gives the same games.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class PlayTest {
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
        // ---- 1. skills --------------------------------------------------------------------------
        World w = run(701, -20_000, 30);
        int n = 0, sum = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.age[p] >= 15 * 365 && w.age[p] < 30 * 365) { n++; sum += Play.skill(w, p, Play.RUN); }
        check(n > 3 && sum / n >= 30 && sum / n <= 75, n + " people who grew up in the Ice Age run at " + sum / Math.max(1, n) + " of 100");

        // ---- 2. play against work ------------------------------------------------------------------
        int kid = -1, other = -1;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.age[p] > 4 * 365 && w.age[p] < 14 * 365 && !w.bed[p]) { if (kid < 0) kid = p; else if (other < 0) other = p; }
        w.age[other] = w.age[kid];
        w.sex[other] = w.sex[kid];
        for (int k = 0; k < Play.N; k++) { w.playSkill[kid * Play.N + k] = 0; w.playSkill[other * Play.N + k] = 0; }
        int age = w.age[kid];
        for (int m = 0; m < 60; m++) {
            for (int d = 0; d < 30; d++) { Play.today(w, kid, World.G_SOCIAL); Play.today(w, other, d % 6 == 0 ? World.G_FORAGE : World.G_FARM); }
            w.day += 30 - Math.floorMod(w.day - 9, 30);
            Play.day(w);
        }
        int a = 0, b = 0;
        for (int k = 0; k < Play.N; k++) { a += Play.skill(w, kid, k); b += Play.skill(w, other, k); }
        check(w.age[kid] == age && a > b * 2, "five years of play teach " + a + ", five years of work " + b);

        // ---- 3. what the skills do ---------------------------------------------------------------------
        w.playSkill[kid * Play.N + Play.AIM] = 100;
        w.playSkill[other * Play.N + Play.AIM] = 0;
        w.playSkill[kid * Play.N + Play.HANDS] = 100;
        w.playSkill[other * Play.N + Play.HANDS] = 0;
        check(Play.huntPct(w, kid) > 105 && Play.huntPct(w, other) < 95, "a sure aim hunts at " + Play.huntPct(w, kid) + " %, a poor one at " + Play.huntPct(w, other) + " %");
        check(Play.gatherPct(w, kid, 30) > 103 && Play.gatherPct(w, other, 30) < 97 && Play.gatherPct(w, kid, 8) == 100, "practised hands gather more, once grown");

        // ---- 4. matches -----------------------------------------------------------------------------------
        World x = run(703, -5_000, 20), y = run(703, -5_000, 20);
        System.out.println("  " + Play.report(x).replace("\n", "\n  "));
        check(x.matches >= 10 && x.matchesWon + x.matchesDrawn < x.matches && x.matchesWon > 0, x.matches + " summer matches, won and lost");
        int foe = -1;
        for (int i = 0; i < x.nBands && foe < 0; i++) if (x.bandAlive[i]) foe = i;
        int tries = 0, ease = 0;
        for (; tries < 20; tries++) {
            x.usAtt[foe] = -2000; x.bandAtt[foe] = -2000;
            int before = x.brawls;
            if (Sport.match(x, foe, 2, false) == -2) break;
            if (x.brawls == before) { ease++; if (x.usAtt[foe] <= -2000) ease = -99; } else if (x.usAtt[foe] >= -2000) ease = -99;
        }
        check(tries == 20 && ease > 10, "a match eases a quarrel, a brawl makes it worse: " + ease + " of " + tries + " went well");
        check(wins(y, foe, 60) > wins(y, foe, -60) + 10, "friends win more often than people who cannot stand each other");

        // ---- 5. leagues ----------------------------------------------------------------------------------
        World z = run(704, 1900, 12);
        System.out.println("  " + Play.report(z).replace("\n", "\n  "));
        check(z.seasons >= 8 && z.matches > 60 && z.champion != -2, z.seasons + " league seasons, " + z.matches + " matches");

        // ---- 6. same seed ----------------------------------------------------------------------------------
        World u = run(703, -5_000, 20), v = run(703, -5_000, 20);
        check(u.matches == v.matches && u.matchesWon == v.matchesWon && u.popCount == v.popCount && java.util.Arrays.equals(u.playSkill, v.playSkill), "the same seed gives the same games");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Wins in 100 stickball matches when everybody feels `tie` about everybody. */
    static int wins(World w, int foe, int tie) {
        int won = 0;
        for (int i = 0; i < 100; i++) {
            java.util.Arrays.fill(w.tieWho, (char) World.NOBODY);
            for (int p = 0; p < w.popHi; p++) for (int q = 0; q < w.popHi; q++)
                if (w.alive[p] && w.alive[q] && p != q && w.age[p] > 16 * 365 && w.age[q] > 16 * 365 && Sport.score(w, q, 3) > 45) Ties.add(w, p, q, tie);
            w.form[foe] = 0;
            if (Sport.match(w, foe, 3, false) > 0) won++;
        }
        return won;
    }
}
