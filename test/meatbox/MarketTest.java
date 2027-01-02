package meatbox;

import meatbox.core.World;
import meatbox.household.Hearths;
import meatbox.market.Exotics;
import meatbox.market.Market;
import meatbox.market.Wares;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  MARKET TEST  -  prices follow scarcity, and nothing is paid or eaten twice
 * =============================================================================
 *  1. No market before coin; treasures from far away come oftener from near.
 *  2. The price of food follows King's table and never falls as stores shrink.
 *  3. A town that lost its stores: the price climbs, merchants bring food and
 *     families with money fill their larders; those without cannot.
 *  4. Every coin spent in town is earned in town; food sums agree.
 *  5. Wares: most homes have needs, fewer have luxuries; the rich have more.
 *  6. Soap and blankets do what they say; things pass to the heir.
 *  7. The same seed gives the same market.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class MarketTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        check(Wares.ALL.length == Wares.N, Wares.N + " wares");
        World w = LawTest.grown(-8_000, 5);
        check(!Market.on(w) && w.marketDays == 0 && w.waresSold == 0, "no market before coin");
        check(Exotics.chance(100) == Exotics.chance(280) && Exotics.chance(340) * 2 == Exotics.chance(280) && Exotics.chance(600) * 30 < Exotics.chance(200), "treasures thin out with distance from their source");

        // ---- 2. the price of food -----------------------------------------------------
        check(Market.scarcity(100) == 100 && Market.scarcity(90) == 130 && Market.scarcity(80) == 180 && Market.scarcity(70) == 260 && Market.scarcity(50) == 550, "10, 20, 30, 50 % short: 30, 80, 160, 450 % dearer");
        boolean falls = true;
        for (int i = 0; i < 400; i++) falls &= Market.scarcity(i) >= Market.scarcity(i + 1);
        check(falls, "more in store never makes food dearer");

        // ---- 4, 5. a town that trades -----------------------------------------------------
        w = LawTest.grown(1300, 15);
        System.out.println("  " + Market.report(w).replace("\n", "\n  "));
        long lar = 0;
        for (int p = 0; p < w.popHi; p++) lar += w.larder[p];
        check(lar == w.larderSum && lar <= w.food, "the larders add up");
        check(w.waresSold > 100 && w.waresIn > 0 && w.waresMade > 0, w.waresSold + " wares sold, " + w.waresIn + " of them from outside");
        int homes = 0, pots = 0, gems = 0;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            homes++;
            if (Market.own(w, k, Wares.POTS) > 0) pots++;
            if (Market.own(w, k, Wares.JEWEL) > 0) gems++;
        }
        check(pots * 10 > homes * 7 && gems < pots, pots + " of " + homes + " homes have pots, " + gems + " have jewellery");

        // ---- 3. the stores are gone ----------------------------------------------------------
        int rich = -1, poor = -1;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            if (rich < 0) rich = k; else if (poor < 0) poor = k;
        }
        for (int p = 0; p < w.popHi; p++) {
            w.larder[p] = 0;
            if (w.hearth[p] == rich) w.savings[p] = 2_000_000;
            if (w.hearth[p] == poor) { w.savings[p] = 0; w.income[p] = 0; }
        }
        w.food = w.larderSum = 0;
        int before = w.foodPrice = Market.usual(w);          // from an ordinary price, whatever this year's harvest was
        long in = w.foodIn, coin = money(w), spent = w.coinOut, came = w.coinIn, food0 = w.food;
        while (w.day % 7 != 3 || w.day % 30 == 21 || w.day % 30 == 22) w.day++;
        Market.day(w);
        check(w.foodPrice > before * 3 / 2, "with the stores empty food goes from " + before + " to " + w.foodPrice + " in one market day");
        check(w.foodIn > in && w.food - food0 == w.foodIn - in, "merchants brought " + (w.foodIn - in) / RATION + " person-days of food");
        check(w.larder[rich] >= (long) Hearths.need(w, rich) * 20 && w.larder[poor] == 0, "a family with money has " + w.larder[rich] / Hearths.need(w, rich) + " days of food, one without has none");
        check(coin - money(w) <= w.coinOut - spent - (w.coinIn - came), "no coin is lost: purses fell by " + (coin - money(w)) + ", merchants took " + (w.coinOut - spent));

        // ---- 6. things ---------------------------------------------------------------------------
        int p = rich, heir = poor;
        for (int g = 0; g < Wares.N; g++) w.wares[p * Wares.N + g] = w.wares[heir * Wares.N + g] = 0;
        int cold = Market.warmth(w, p), dirty = Market.hands(w, p);
        w.wares[p * Wares.N + Wares.BLANKET] = 99;
        w.wares[p * Wares.N + Wares.SOAP] = 1;
        check(Market.warmth(w, p) > cold && Market.hands(w, p) < dirty, "blankets warm, soap keeps some sickness off");
        Market.pass(w, p, heir);
        check(Market.own(w, p, Wares.BLANKET) == 0 && Market.own(w, heir, Wares.BLANKET) == 99, "things go to the heir");

        // ---- 7. repeatable -------------------------------------------------------------------------
        World a = LawTest.grown(1800, 8), b = LawTest.grown(1800, 8);
        check(a.foodPrice == b.foodPrice && a.coinSpent == b.coinSpent && java.util.Arrays.equals(a.wares, b.wares) && a.popCount == b.popCount, "the same seed gives the same market");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** All the savings in town. */
    static long money(World w) {
        long s = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) s += w.savings[p];
        return s;
    }
}
