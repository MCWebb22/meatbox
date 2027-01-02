package meatbox.hardship;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.household.Estate;
import meatbox.household.Hearths;
import meatbox.law.Laws;
import meatbox.society.Culture;
import meatbox.society.Society;
import meatbox.society.Ties;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  DEBT  -  a hungry family borrows grain, and may pay for it with its land.
 * =============================================================================
 *  Farmers only. Once a week a household that is still short after asking its kin
 *  (Hearths.ask) and after the market borrows grain from one that has plenty.
 *    interest   a third at the next harvest [src: 33 1/3 % on grain loans in
 *               Mesopotamia, the rate in Hammurabi's laws]
 *    harvest    (SETTLE_DAY) the family pays what it can beyond KEEP_DAYS of its
 *               own food; the rest is carried over, with interest again next year
 *    land       from the second bad harvest the lender takes land for it, at a
 *               low price (LAND_YEARS crops) [src~ distress sales]
 *    service    a family with no land left works it off: half of what its people
 *               earn in the fields goes to the lender (worksFor)
 *  Lenders gain standing; those who owe are strained, and come to hate a lender
 *  who takes their land (Ties; society/Conflict does the rest).
 *  The DEBT law (law/Laws) wipes debts out, then protects land, and makes lenders
 *  careful: fewer loans are given while it stands [src~ the royal debt
 *  cancellations of Mesopotamia; Solon in Athens, 594 BCE].
 *
 *  Amounts are kcal. A debtor is the head of a household (Estate.head); each has
 *  one lender at a time. Random numbers: w.hardRng.
 */
public final class Debt {
    private Debt() {}

    static final int INTEREST = 33;           // [src] % at each harvest
    static final int SHORT_DAYS = 10;         // [tune] a household with less food than this borrows...
    static final int LEND_DAYS = 30;          // [tune] ...this much
    static final int KEEP_DAYS = 60;          // [guess] of its own need a debtor keeps at harvest
    static final int MOST_DAYS = 240;         // [guess] of its own need: more than this nobody lends
    static final int LAND_YEARS = 3;          // [guess] years' crops a lender reckons land at, in a distress sale
    static final int SETTLE_DAY = HARVEST_DAY + 4;
    static final int FREE_YEARS = 3;          // [src] Hammurabi, law 117: a family member given for a debt goes free in the fourth year

    /** p owes someone who is still here. */
    public static boolean owes(World w, int p) {
        int c = w.owesTo[p];
        return w.owes[p] > 0 && c != NOBODY && w.alive[c] && w.serial[c] == w.owesSer[p];
    }

    /** p's family has lost its land and works the debt off. */
    public static boolean bonded(World w, int p) { return owes(w, p) && w.owesYears[p] >= 2 && w.land[p] == 0; }

    /** A new person owes nothing. */
    public static void clear(World w, int p) { w.owes[p] = 0; w.owesTo[p] = (char) NOBODY; w.owesSer[p] = 0; w.owesYears[p] = 0; }

    /** Weekly: the hungry borrow. */
    public static void lend(World w) {
        if (Culture.us(w, Culture.C_SHARE) > 190) return;                       // where everything is shared nobody lends
        Rng r = w.hardRng;
        int spareDays = Hardship.toHarvest(w) + Hardship.reserveDays(w);
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k || w.station[k] != Society.ST_FREE) continue;
            long need = Hearths.need(w, k);
            if (w.larder[k] >= need * SHORT_DAYS) continue;
            int p = Estate.head(w, k);
            if (w.age[p] < 16 * 365) continue;
            long ask = Math.min(need * LEND_DAYS, need * MOST_DAYS - w.owes[p]);
            if (ask < RATION) continue;
            int from = NOBODY;
            long most = 0;
            if (owes(w, p)) { from = w.owesTo[p]; most = spare(w, from, spareDays); }   // the old lender again
            else for (int i = 0; i < 24; i++) {
                int q = r.below(w.popHi);
                if (!w.alive[q] || w.hearth[q] == k || w.age[q] < 18 * 365 || w.station[q] != Society.ST_FREE || Ties.get(w, q, p) < -30) continue;
                int c = Estate.head(w, w.hearth[q]);
                if (c == p) continue;                                            // a man with two households does not owe himself
                long s = spare(w, c, spareDays);
                if (s > most) { most = s; from = c; }
            }
            if (from == NOBODY || most < RATION) { w.noLoan++; continue; }
            if (r.below(100) < Laws.effect(w, Laws.DEBT) / 2) { w.noLoan++; continue; }   // why lend what the law may wipe out?
            long give = Math.min(ask, most / 2);
            if (give < RATION) continue;
            Hearths.move(w, w.hearth[from], k, give);
            if (!owes(w, p)) { w.owes[p] = 0; w.owesYears[p] = 0; w.loans++; }
            w.owes[p] += give;
            w.owesTo[p] = (char) from; w.owesSer[p] = w.serial[from];
            w.lentKcal += give;
            w.prestige[from] = (char) Math.min(HP_MAX, w.prestige[from] + 10);
        }
    }

    /** Food lender c could part with. */
    static long spare(World w, int c, int days) {
        int k = w.hearth[c];
        return w.larder[k] - (long) Hearths.need(w, k) * days;
    }

    /** After the harvest: interest, paying back, land taken, service. */
    public static void settle(World w) {
        long landV = Math.max(1, Estate.landValue(w)) * LAND_YEARS;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.owes[p] == 0) continue;
            if (!owes(w, p)) { clear(w, p); continue; }                          // the lender is gone without heirs
            int c = w.owesTo[p], k = w.hearth[p], ck = w.hearth[c];
            if (k == ck) { clear(w, p); continue; }                              // one household now
            w.owes[p] += w.owes[p] * INTEREST / 100;
            long pay = Math.min(w.owes[p], Math.max(0, w.larder[k] - (long) Hearths.need(w, k) * KEEP_DAYS));
            Hearths.move(w, k, ck, pay);
            w.owes[p] -= pay;
            w.repaidKcal += pay;
            if (w.owes[p] < RATION) { clear(w, p); w.loansPaid++; continue; }
            if (w.owesYears[p] < 100) w.owesYears[p]++;
            Ties.add(w, p, c, -8);
            boolean safe = w.hardRng.below(100) < Laws.effect(w, Laws.DEBT);      // the law keeps hands off the land
            if (w.owesYears[p] >= 2 && w.land[p] > 0 && !safe) {
                int take = (int) Math.min(w.land[p], w.owes[p] / landV + 1);
                w.land[p] -= take; w.land[c] += take;
                w.owes[p] = Math.max(0, w.owes[p] - take * landV);
                w.landLost += take; w.landTaken++;
                Ties.add(w, p, c, -40);
                Society.note(w, p, "lost " + (take >= 100 ? take / 100 + " ha of" : "a strip of") + " land to " + Society.who(w, c) + " for a debt");
                if (w.land[p] == 0 && take >= 100) Society.history(w, Society.H_FAMILY, NOBODY, Society.who(w, p) + "'s family lost its last land to " + Society.who(w, c));
                if (w.owes[p] < RATION) { clear(w, p); continue; }
            }
            if (bonded(w, p)) {
                if (w.owesYears[p] == 2) { w.bondedEver++; Society.note(w, p, "now works off a debt in the fields of " + Society.who(w, c)); }
                if (Laws.made(w, Laws.DEBT) && w.owesYears[p] > 2 + FREE_YEARS) { clear(w, p); w.loansVoid++; }
            }
        }
    }

    /** Who gets half of what p earns in the fields: the lender p's household works for, or NOBODY. */
    public static int worksFor(World w, int p) {
        if (Hardship.OFF) return NOBODY;
        int k = w.hearth[p];
        if (!w.alive[k]) return NOBODY;
        int h = Estate.head(w, k);
        return bonded(w, h) && w.hearth[w.owesTo[h]] != k ? h : NOBODY;
    }

    /** The lender takes `kcal` of the household's field wages: it counts against the debt of head h. Returns what was taken. */
    public static long workOff(World w, int h, long kcal) {
        long t = Math.min(kcal, w.owes[h]);
        w.owes[h] -= t;
        w.workedOff += t;
        return t;
    }

    /** The DEBT law is passed: every debt is wiped out. */
    public static void cancel(World w) {
        int n = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.owes[p] > 0) { clear(w, p); n++; }
        w.loansVoid += n;
        if (n > 0) Society.history(w, Society.H_LAW, NOBODY, n + (n == 1 ? " family's debt was" : " families' debts were") + " wiped out");
    }

    /** p died or left: what they owe falls on `heir`; what they are owed is now owed to the heir. */
    public static void pass(World w, int p, int heir) {
        if (Hardship.OFF) return;
        if (owes(w, p) && heir != NOBODY && heir != w.owesTo[p] && !owes(w, heir)) {
            w.owes[heir] = w.owes[p]; w.owesTo[heir] = w.owesTo[p]; w.owesSer[heir] = w.owesSer[p]; w.owesYears[heir] = w.owesYears[p];
        }
        clear(w, p);
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q] || w.owes[q] == 0 || w.owesTo[q] != p || w.owesSer[q] != w.serial[p]) continue;
            if (heir == NOBODY || heir == q) clear(w, q);
            else { w.owesTo[q] = (char) heir; w.owesSer[q] = w.serial[heir]; }
        }
    }

    /** Households owing now, and how many of them work it off. */
    static int[] count(World w) {
        int n = 0, b = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && owes(w, p)) { n++; if (bonded(w, p)) b++; }
        return new int[] {n, b};
    }
}
