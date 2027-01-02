package meatbox;

import meatbox.core.World;
import meatbox.hardship.Debt;
import meatbox.hardship.Hardship;
import meatbox.household.Estate;
import meatbox.household.Hearths;
import meatbox.law.Laws;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  HARDSHIP TEST  -  a bad harvest reaches stores, debts, land, law and family
 * =============================================================================
 *  1. Foragers have none of it.
 *  2. Farmers keep a season's reserve, not years of grain; they sow more when
 *     stores are low.
 *  3. Hard times: fewer weddings; a man in debt is a worse match.
 *  4. A hungry household borrows; unpaid, it loses land, then works the debt
 *     off; land and food only change hands.
 *  5. The debt law wipes debts out.
 *  6. What someone owes or is owed passes to the heir.
 *  7. Children of poor homes go into service; a hungry crowd shares out a barn.
 *  8. Long runs: nobody owes themselves, and the larders add up; the same seed
 *     gives the same hard times.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class HardshipTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        World w = LawTest.grown(-20_000, 3);
        check(!Hardship.on(w) && Hardship.hardness(w) == 0 && Hardship.courting(w) == 100 && Hardship.report(w).isEmpty(), "foragers have no debts or harvests to fear");

        // ---- 2. reserves --------------------------------------------------------------
        w = LawTest.grown(-4_000, 35);
        long days = 0;
        int n = 0;
        for (int y = 0; y < 5; y++) { for (int d = 0; d < 365; d++) w.sim.day(); days += w.food / RATION / w.popCount; n++; }
        check(days / n > 60 && days / n < 430, "at the turn of the year farmers have " + days / n + " days of food in store");
        long food = w.food;
        w.food = food / 4;
        int lowHa = Hardship.sow(w, w.popCount / 2), hard = Hardship.hardness(w);
        w.food = food * 3;
        int highHa = Hardship.sow(w, w.popCount / 2), easy = Hardship.hardness(w);
        check(lowHa > highHa && hard > easy, "low stores: " + lowHa + " ha sown and hardness " + hard + "; full ones: " + highHa + " ha and " + easy);

        // ---- 3, 4. a debt -----------------------------------------------------------------
        w.food = food / 4;
        int slow = Hardship.courting(w);
        w.food = food;
        check(slow < 100, "in hard times " + slow + " % of the usual courting");
        int a = -1, b = -1;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k || w.station[k] != 0) continue;
            int h = Estate.head(w, k);
            Debt.clear(w, h);
            if (w.age[h] < 20 * 365 || w.hhSize[k] < 2) continue;
            if (a < 0) a = h; else if (b < 0 && w.hearth[h] != w.hearth[a]) b = h;
        }
        int ka = w.hearth[a], kb = w.hearth[b];
        Hearths.move(w, ka, kb, w.larder[ka]);                                      // a has nothing, b has plenty
        w.land[a] = 1; w.land[b] += 50;
        w.owes[a] = 200L * RATION; w.owesTo[a] = (char) b; w.owesSer[a] = w.serial[b];
        long sum = w.larderSum, had = w.food;
        int land = w.land[a] + w.land[b];
        check(Debt.owes(w, a) && !Debt.bonded(w, a) && Hardship.badMatch(w, a) > 0, "a family owes 200 days of food, and its head is a worse match");
        for (int i = 0; i < 2; i++) Debt.settle(w);
        check(w.land[a] == 0 && w.land[a] + w.land[b] == land && Debt.bonded(w, a), "after two bad harvests its land is the lender's and it works the debt off");
        check(w.larderSum == sum && w.food == had, "no food was made or lost");
        long owed = w.owes[a];
        check(Debt.worksFor(w, ka) == a && Debt.workOff(w, a, 1000) == 1000 && w.owes[a] == owed - 1000, "work in the lender's fields lowers the debt");

        // ---- 6, 5. heirs and the law --------------------------------------------------------
        int heir = -1;
        for (int p = 0; p < w.popHi && heir < 0; p++) if (w.alive[p] && p != a && p != b) heir = p;
        Debt.pass(w, b, heir);
        check(w.owesTo[a] == heir && Debt.owes(w, a), "the lender's claim passes to the heir");
        Debt.cancel(w);
        check(!Debt.owes(w, a) && w.owes[a] == 0, "the debt law wipes it out");

        // ---- 7. service and riot --------------------------------------------------------------
        w = LawTest.grown(-4_000, 40);
        int rich = -1, sent = 0;
        for (int k = 0; k < w.popHi; k++) if (w.alive[k] && w.hearth[k] == k && (rich < 0 || w.larder[k] > w.larder[rich])) rich = k;
        for (int k = 0; k < w.popHi; k++) if (w.alive[k] && w.hearth[k] == k && k != rich) Hearths.move(w, k, rich, w.larder[k]);
        sum = w.larderSum; food = w.food;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) w.tier[p] = (byte) (w.hearth[p] == rich ? 2 : 0);
        for (int i = 0; i < 20; i++) Hardship.service(w);
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && Hardship.master(w, p) != NOBODY) sent++;
        check(sent > 0 && w.served >= sent, sent + " children of poor homes serve in the rich one");
        for (int i = 0; i < 200 && w.riots == 0; i++) { w.riotDay = -9999; Hardship.riot(w); }
        int fed = 0;
        for (int k = 0; k < w.popHi; k++) if (w.alive[k] && w.hearth[k] == k && k != rich && w.larder[k] > 0) fed++;
        check(w.riots == 1 && fed > 3 && w.larderSum == sum && w.food == food, "a hungry crowd opens the barn: " + fed + " homes get grain, none made or lost");

        // ---- 8. long runs ------------------------------------------------------------------------
        World two = Main.newWorld(112);                                             // here a man with two households once lent to himself
        new meatbox.core.Sim(two);
        meatbox.build.Research.start(two, 1_880);
        int own = 0;
        for (int d = 0; d < 33 * 365; d++) { two.sim.day(); for (int p = 0; p < two.popHi; p++) if (two.owes[p] > 0 && two.owesTo[p] == p) own++; }
        check(own == 0, "a man with two households never owes himself");
        World x = LawTest.grown(-6_000, 60), y = LawTest.grown(-6_000, 60);
        System.out.println("  " + Hardship.report(x).replace("\n", "\n  "));
        long lar = 0;
        boolean self = false;
        for (int p = 0; p < x.popHi; p++) { lar += x.larder[p]; self |= x.owes[p] > 0 && x.owesTo[p] == p || x.owes[p] < 0; }
        check(!self && lar == x.larderSum && lar <= x.food, "nobody owes themselves, and the larders add up");
        check(x.loans > 0 && x.served > 0, x.loans + " loans, " + x.served + " children in service in 60 years");
        check(x.loans == y.loans && x.popCount == y.popCount && x.food == y.food && java.util.Arrays.equals(x.owes, y.owes), "the same seed gives the same hard times");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }
}
