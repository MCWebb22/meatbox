package meatbox.education;

import meatbox.core.World;
import meatbox.household.Hearths;
import meatbox.knowledge.Ages;
import meatbox.people.Personality;
import meatbox.society.Bonds;
import meatbox.society.Society;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import java.util.Arrays;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  MONEY  -  what families earn, how well they handle it, what they put by.
 * =============================================================================
 *  Starts when the band knows coinage. The unit is a labourer's day's pay
 *  (amounts are stored in thousandths of it). Food still moves through the
 *  larders (household/Hearths) as before: money buys schooling, and food and wares on market days (market/Market).
 *
 *  INCOME, once a month (day % 30 == 12):
 *    work      the days each person worked, at the pay of their work: a trade
 *              earns more than labour, a degree more again (pay())
 *    property  PROPERTY_PCT of all income goes to the owners of land and herds,
 *              by what they own (Estate.wealth without the larder)
 *  w.income[p] is a running year of it. A family's income is its hearth's.
 *
 *  SPENDING: living costs are a share of the town's usual income a head
 *  (LIVING_PCT: most of it in poor times, less in rich ones), so a poor family
 *  has little or nothing over. Of what is over, a family that handles money
 *  well puts by up to SAVE_MAX %, one that does not SAVE_MIN %.
 *
 *  HANDLING MONEY (w.moneySkill, 0..100), once a year: a planner's nature
 *  (Judging), a clear head, little impulse, what was learned at home from the
 *  parents, reading, years of practice, a trade in money, a degree. It decides
 *  how much is saved, whether savings grow or melt away, and (University)
 *  whether the family finds the grants and loans it could have.
 *    [src] 29 % of US adults answered three basic money questions right in 2021
 *          (FINRA Foundation NFCS, Stanford IFDM): COMPETENT is set so that
 *          about as many reach it in a modern town.
 *    [src] a third or more of US wealth inequality comes from differences in
 *          money knowledge (Lusardi, Michaud and Mitchell, a model)
 *
 *  Draws no random numbers.
 */
public final class Money {
    private Money() {}

    static final int COIN = Techs.get("coinage").id, WRITING = Techs.get("writing").id;

    static final int UNIT = 1000;
    static final int TRADE_PAY = 150;     // [src~] % of a labourer's day: building craftsmen earned about half as much again for centuries (Phelps Brown and Hopkins)
    static final int DEGREE_PAY = 165;    // [src~] % : US weekly pay, bachelor's against high school, about 1.65 (Bureau of Labor Statistics)
    static final int CHILD_PAY = 50;      // [guess] under 15
    static final int PROPERTY_PCT = 33;   // [src~] owners' share of all income; labour gets about two thirds
    static final int SAVE_MIN = 3, SAVE_MAX = 45;     // [guess] % of what is over
    static final int GROW = 5;            // [guess] % a year savings grow at skill 100, and shrink at skill 0
    /** Living costs, % of the town's mean income a head, by age. [guess] from Engel's law: near all of it before 1800, about half now. */
    static final int[] LIVING_PCT = {90, 90, 90, 90, 90, 90, 90, 85, 85, 85, 80, 80, 75, 70, 65, 55, 50, 50};
    /** From this skill on someone handles money well. */
    public static final int COMPETENT = 60;
    static final int HOME_START = 45;     // what a founder or incomer learned at home

    /** Does money go round here? */
    public static boolean on(World w) { return !Hearths.OFF && w.known[COIN]; }

    /** A new person: no money, no debt. */
    public static void clear(World w, int p) {
        w.income[p] = 0; w.savings[p] = 0; w.loan[p] = 0; w.fee[p] = 0; w.earnDays[p] = 0;
        w.moneySkill[p] = 0; w.moneyHome[p] = HOME_START;
        w.degree[p] = 0; w.eduYear[p] = 0; w.eduFrom[p] = 0;
    }

    public static void day(World w) {
        if (!on(w)) return;
        if (w.day % 30 == 12) month(w);
        if (w.day % 365 == 20 || w.day < 30 && w.day % 30 == 11) skills(w);
    }

    // =====================================================================================
    //  EARNING AND SAVING
    // =====================================================================================
    /** What a day's work of p's earns, in thousandths of a labourer's day. */
    static int pay(World w, int p) {
        int v = UNIT;
        if (w.age[p] < 15 * 365) v = v * CHILD_PAY / 100;
        if (w.job[p] != NOBODY) v = v * TRADE_PAY / 100;
        if (w.degree[p] > 0) v = v * DEGREE_PAY / 100;
        return v;
    }

    /** The month's income, living costs, saving and repaying. */
    static void month(World w) {
        int hi = w.popHi;
        long[] got = new long[hi];
        long work = 0, owned = 0, landV = meatbox.household.Estate.landValue(w);
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            if (w.station[p] == Society.ST_FREE) got[p] = (long) w.earnDays[p] * pay(w, p);
            w.earnDays[p] = 0;
            work += got[p];
            owned += meatbox.household.Estate.property(w, p, landV);
        }
        long rents = owned == 0 ? 0 : work * PROPERTY_PCT / (100 - PROPERTY_PCT);
        long all = 0;
        double heads = 0;
        long[] hearth = new long[hi];
        double[] eaters = new double[hi];
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            if (rents > 0) got[p] += (long) ((double) rents * meatbox.household.Estate.property(w, p, landV) / owned);
            w.income[p] += got[p] - w.income[p] / 12;            // a running year
            int k = w.hearth[p];
            double e = w.age[p] < 15 * 365 ? 0.5 : 1;
            hearth[k] += got[p]; eaters[k] += e;
            all += got[p]; heads += e;
        }
        if (heads == 0) return;
        double living = all / heads * LIVING_PCT[Ages.us(w)] / 100;
        long[] over = new long[hi];
        for (int k = 0; k < hi; k++) if (eaters[k] > 0) over[k] = hearth[k] - (long) (living * eaters[k]);
        for (int p = 0; p < hi; p++) if (w.alive[p] && w.fee[p] > 0) over[University.familyOf(w, p)] -= w.fee[p] / 12;   // college bills come first
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            if (w.savings[p] > 0) w.savings[p] += (long) (w.savings[p] * (w.moneySkill[p] - 50) / 50.0 * GROW / 1200);
            if (w.loan[p] > 0 && w.eduYear[p] == 0) {            // a tenth of what a former student earns
                long r = Math.min(w.loan[p], got[p] / 10);
                w.loan[p] -= r; w.collegeRepaid += r;
                over[w.hearth[p]] -= r;
            }
        }
        for (int k = 0; k < hi; k++) {
            if (eaters[k] == 0) continue;
            if (over[k] >= 0) w.savings[k] += over[k] * (SAVE_MIN + (SAVE_MAX - SAVE_MIN) * familySkill(w, k) / 100) / 100;
            else take(w, k, -over[k]);
        }
    }

    /** Takes up to `sum` from the savings of the family at hearth k. Returns what they had. */
    public static long take(World w, int k, long sum) {
        long left = sum;
        for (int q = k, i = -1; left > 0 && i < w.popHi; q = ++i) {     // the keeper's own first
            if (q >= w.popHi || !w.alive[q] || w.hearth[q] != k) continue;
            long t = Math.min(left, w.savings[q]);
            w.savings[q] -= t; left -= t;
        }
        return sum - left;
    }

    // =====================================================================================
    //  HANDLING MONEY
    // =====================================================================================
    /** Once a year everyone's skill moves a third of the way to what their nature, home, schooling and years give. */
    static void skills(World w) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int y = years(w.age[p]);
            if (y < 6) continue;
            if (y <= 18) {                                       // what the parents show and tell
                int s = 0, n = 0;
                for (int q : new int[] {w.livingMother(p), w.livingFather(p)})
                    if (q != NOBODY && w.moneySkill[q] > 0) { s += w.moneySkill[q]; n++; }
                if (n > 0) w.moneyHome[p] = (byte) (s / n);
            }
            double t = 29.0 * Personality.eff(w, p, Personality.AX_J) / 255
                    + 22.0 * w.func[p * NFN + FN_COGNITION] / HP_MAX
                    - 12.0 * w.psy[p * NPSY + PSY_IMPULSE] / HP_MAX
                    + 0.25 * w.moneyHome[p]
                    + trait(w, p, 1) * 24 - 15;                  // [guess] the rest: chance and interest
            if (w.skill[p * Techs.N + WRITING] >= KNOW_MIN) t += 4;
            t += 10.0 * Math.max(0, Math.min(30, y - 18)) / 30;
            if (w.degree[p] > 0) t += 10;
            if (w.job[p] != NOBODY && w.bType[w.job[p]] >= 0 && Structures.ALL.get(w.bType[w.job[p]]).effect == Structures.W_TRADE) t += 10;
            t = Math.max(1, Math.min(100, t * Math.min(18, y) / 18));
            int s = w.moneySkill[p];
            w.moneySkill[p] = (byte) Math.round(s == 0 ? t : s + (t - s) / 3);
        }
    }

    /** 0..1, fixed for life: a person's own leaning number `k`. */
    static double trait(World w, int p, int k) {
        long h = (w.serial[p] * 0x9E3779B97F4A7C15L) ^ (w.seed + k * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ (h >>> 31)) * 0xBF58476D1CE4E5B9L;
        return ((h ^ (h >>> 29)) >>> 40) / (double) (1 << 24);
    }

    /** How well the family at hearth k handles money: whoever of the keeper and the spouse is better at it. */
    public static int familySkill(World w, int k) {
        int s = Bonds.spouseOf(w, k);
        return Math.max(w.moneySkill[k], s == NOBODY ? 0 : w.moneySkill[s]);
    }

    // =====================================================================================
    //  FAMILIES
    // =====================================================================================
    /** A year's income of each hearth, by its keeper's number (0 for everyone else). */
    static long[] familyIncome(World w) {
        long[] v = new long[w.popHi];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) v[w.hearth[p]] += w.income[p];
        return v;
    }

    /** The savings of each hearth. */
    static long[] familySavings(World w) {
        long[] v = new long[w.popHi];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) v[w.hearth[p]] += w.savings[p];
        return v;
    }

    /** The hearths of the living, poorest first by income. */
    static int[] byIncome(World w, long[] inc) {
        return java.util.stream.IntStream.range(0, w.popHi).filter(k -> w.alive[k] && w.hearth[k] == k).boxed()
                .sorted((a, b) -> inc[a] != inc[b] ? Long.compare(inc[a], inc[b]) : Integer.compare(a, b)).mapToInt(k -> k).toArray();
    }

    /** p died or moved away: savings to the heirs in equal parts; what they owed dies with them. */
    public static void pass(World w, int p, int[] heirs) {
        if (w.savings[p] > 0) {
            int n = 0;
            while (n < heirs.length && heirs[n] != NOBODY) n++;
            for (int i = 0; i < n; i++) w.savings[heirs[i]] += w.savings[p] / n;
        }
        w.savings[p] = 0; w.loan[p] = 0; w.fee[p] = 0;
    }

    /** % of adults who handle money well. */
    public static int competentPct(World w) {
        int n = 0, good = 0;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && years(w.age[p]) >= 18) { n++; if (w.moneySkill[p] >= COMPETENT) good++; }
        return n == 0 ? 0 : good * 100 / n;
    }

    /** For the headless report and the browser: "" before there is money. */
    public static String report(World w) {
        if (!on(w)) return "";
        long[] inc = familyIncome(w), sav = familySavings(w);
        int[] ks = byIncome(w, inc);
        if (ks.length == 0) return "";
        long[] a = new long[ks.length], s = new long[ks.length];
        for (int i = 0; i < ks.length; i++) { a[i] = inc[ks[i]]; s[i] = sav[ks[i]]; }
        int n = ks.length;
        Arrays.sort(s);
        return String.format("money (in days of a labourer's pay): family income a year: poor %d, middling %d, rich %d (Gini %.2f); savings: middling %d, rich %d; %d %% of adults handle money well%n",
                a[n / 6] / UNIT, a[n / 2] / UNIT, a[n * 5 / 6] / UNIT, meatbox.household.Estate.gini(a, n) / 1000.0, s[n / 2] / UNIT, s[n * 5 / 6] / UNIT, competentPct(w));
    }

    /** One person's money, for the browser: "" before there is money. */
    public static String person(World w, int p) {
        if (!on(w) || !w.alive[p]) return "";
        int k = w.hearth[p];
        long inc = 0, sav = 0;
        for (int q = 0; q < w.popHi; q++) if (w.alive[q] && w.hearth[q] == k) { inc += w.income[q]; sav += w.savings[q]; }
        int s = w.moneySkill[p];
        return String.format("Money: family earns %d days' pay a year (own part %d), savings %d%s; handles money %s (%d/100)%n", inc / UNIT, w.income[p] / UNIT, sav / UNIT,
                w.loan[p] > 0 ? ", owes " + w.loan[p] / UNIT + " for college" : "", s >= COMPETENT ? "well" : s >= 40 ? "fairly" : "badly", s);
    }
}
