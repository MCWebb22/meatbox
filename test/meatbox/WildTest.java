package meatbox;

import meatbox.core.World;
import meatbox.land.Game;
import meatbox.land.Places;
import meatbox.weather.Disasters;
import meatbox.wild.Beasts;

/**
 * =============================================================================
 *  WILD TEST  -  what wild animals do
 * =============================================================================
 *  1. Game that is hunted grows wary, is harder to kill, and moves away.
 *  2. Reindeer leave in summer and come back; none are lost on the way.
 *  3. Predators without prey dwindle and go hungry; with prey they eat it.
 *  4. Raids take kept animals; a man-eater comes, strikes, and is killed.
 *  5. Long runs: no negative counts, some predators, raids and wary game; the same
 *     seed gives the same animals.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class WildTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    /** The species called `one`. */
    static int species(String one) {
        for (int s = 0; s < Game.NS; s++) if (Game.SPECIES[s].one.equals(one)) return s;
        throw new IllegalArgumentException(one);
    }

    /** All head x 100 of species s on the map. */
    static long all(World w, int s) {
        long n = 0;
        for (int b = 0; b < Places.N; b++) n += w.game[b * Game.NS + s];
        return n;
    }

    public static void main(String[] args) {
        int deer = species("red deer"), wolf = species("wolf"), rein = species("reindeer");
        // ---- 1. wariness -------------------------------------------------------------------
        World w = LawTest.grown(-20_000, 1);
        java.util.Arrays.fill(w.wary, (byte) 0);
        int b = 3, easy = Beasts.ease(w, b);
        for (int i = 0; i < 5; i++) Beasts.killed(w, b, deer);
        int hard = Beasts.ease(w, b);
        check(easy > 110 && hard < easy && w.wary[b * Game.NS + deer] > w.wary[b * Game.NS + rein], "game that was never hunted is " + easy + " % easy, after five kills " + hard + " %; the deer learnt most");

        // ---- 2. migration --------------------------------------------------------------------
        long before = all(w, rein);
        w.day = w.day / 365 * 365 + 5 * 30;
        Beasts.migrate(w);
        long here = all(w, rein), gone = w.wildAway[rein];
        check(before > 0 && here < before / 5 && gone >= before - here, "in June the reindeer leave: " + before / 100 + " head, then " + here / 100);
        w.day += 5 * 30;
        Beasts.migrate(w);
        check(w.wildAway[rein] == 0 && all(w, rein) > before / 2, "in November " + all(w, rein) / 100 + " are back");

        // ---- 3. predators and prey -----------------------------------------------------------------
        for (int s = 0; s < Game.NS; s++) for (int p = 0; p < Places.N; p++) if (s != deer) w.game[p * Game.NS + s] = 0;
        for (int p = 0; p < Places.N; p++) { w.game[p * Game.NS + wolf] = 1000; w.game[p * Game.NS + deer] = 50_000; }
        Beasts.eat(w);
        check(w.packHunger == 0 && all(w, deer) < 50_000L * Places.N && all(w, wolf) == 1000L * Places.N, "wolves among plenty of deer eat them and lose nobody");
        for (int p = 0; p < Places.N; p++) w.game[p * Game.NS + deer] = 0;
        Beasts.eat(w);
        check(w.packHunger == 100 && all(w, wolf) < 1000L * Places.N, "without deer they starve");

        // ---- 4. raids and a man-eater ------------------------------------------------------------------
        w = LawTest.grown(-4_000, 10);
        for (int p = 0; p < Places.N; p++) w.game[p * Game.NS + wolf] = 1000;
        long herd = 0, left = 0;
        for (int h : w.herd) herd += h;
        for (int i = 0; i < 200; i++) Beasts.raid(w);
        for (int h : w.herd) left += h;
        check(w.raidHead > 0 && left < herd, "wolves take kept animals: " + (herd - left) / 100 + " head in 200 nights with many packs");
        Beasts.appear(w, wolf);
        for (int i = 0; i < 400 && w.beastHurt == 0; i++) Beasts.strike(w);
        check(w.beastHurt == 1 && w.disHurt[Disasters.K_BEAST] > 0, "a man-eater mauls someone");
        int killed = w.beastsKilled;
        for (int i = 0; i < 1000 && w.beast >= 0; i++) Beasts.track(w);
        check(w.beast < 0 && w.beastsKilled == killed + 1, "the hunters kill it");

        // ---- 5. long runs ----------------------------------------------------------------------------------
        World x = LawTest.grown(-6_000, 40), y = LawTest.grown(-6_000, 40);
        System.out.println("  " + Beasts.report(x).replace("\n", "\n  "));
        boolean neg = false;
        for (int n : x.game) neg |= n < 0;
        for (int h : x.herd) neg |= h < 0;
        check(!neg, "no negative counts");
        long most = x.easeSum / Math.max(1, x.easeN);
        check(all(x, wolf) > 100 && x.herdRaids > 0 && most < 110, all(x, wolf) / 100 + " wolves on the map, " + x.herdRaids + " raids in 40 years, hunting " + most + " % as easy as usual");
        check(java.util.Arrays.equals(x.game, y.game) && x.herdRaids == y.herdRaids && x.popCount == y.popCount, "the same seed gives the same animals");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }
}
