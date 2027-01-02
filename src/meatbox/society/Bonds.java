package meatbox.society;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.people.Personality;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  BONDS  -  courtship, marriage, divorce, widowhood, and who fathers a child.
 * =============================================================================
 *  MONTHLY COURTSHIP. Each single woman of 15..45 looks over a handful of men
 *  (unmarried men of 17+, and married men where custom allows several wives and
 *  the man has the standing to keep them). What draws her, and what draws him:
 *    - an existing liking (Ties), and how alike they are (personality, faith)
 *    - age: he a few years older; she young enough to bear children
 *    - his standing (prestige) and health; her health
 *    - never close kin; first cousins only where custom approves (C_COUSIN)
 *    - strangers' looks and ways count against them where custom distrusts
 *      strangers (C_XENO), by how different they look (Bridge) and behave
 * Both must find the match good enough; she grows less choosy with age.
 *  [src~ Marlowe 2004: Hadza women marry ~17-18, men ~20-21; ~4 % polygyny;
 *   Blurton Jones 2016: divorce common, ~1/3 of Hadza marriages end]
 *
 *  WHERE THEY LIVE: the wife moves into the husband's home where custom says so
 *  (C_PATRI), else the husband moves to hers, if there is room.
 *
 *  DIVORCE (monthly): more likely when the spouses dislike each other, no child
 *  came after some years, or one is violent; less with young children at home.
 *
 *  PATERNITY: a married woman's child is her husband's, except for a small
 *  extra-pair share [src~ Anderson 2006; Larmuseau 2016: ~1-2 % in historical
 *  populations] fathered by a man she likes. An unmarried woman's child: a man
 *  she likes, else any man. A husband may find out, which breeds hatred (Conflict).
 */
public final class Bonds {
    private Bonds() {}

    static final int W_MIN = 15, W_MAX = 45, M_MIN = 17, M_MAX = 65;
    static final int LOOK = 6;                      // men a woman considers each month
    static final int COURT_PCT = 40;                // [tune] chance a month that a single woman courts at all
    static final int EPP_PERMILLE = 15;             // [src~] extra-pair paternity
    static final int SINGLE_CONCEIVE_PCT = 12;      // [tune] unmarried women conceive this share as often
    static final int DIVORCE_BASE = 18;             // [tune] per 10,000 couples a month (~2 % a year)
    static final int MOURN_DAYS = 300;              // [src~] widows rarely remarry within the year

    /** p's living spouse (for a man with several wives: the first), else NOBODY. */
    public static int spouseOf(World w, int p) {
        int s = w.spouse[p];
        return s != NOBODY && w.alive[s] && w.serial[s] == w.spouseSer[p] ? s : NOBODY;
    }

    /** Are a and b married (either one's spouse link names the other, checked by serial)? */
    public static boolean married(World w, int a, int b) {
        return (w.spouse[a] == b && w.spouseSer[a] == w.serial[b]) || (w.spouse[b] == a && w.spouseSer[b] == w.serial[a]);
    }

    /** At the start: the founders pair up as they would have done before. */
    static void start(World w) {
        for (int round = 0; round < 6; round++) court(w, 100);
    }

    /** Monthly: recount wives, courtship and marriages, divorces. */
    static void monthly(World w) {
        recount(w);
        court(w, COURT_PCT);
        divorces(w);
    }

    /** Recount each man's living wives (widowers' links cleared). */
    static void recount(World w) {
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.sex[p] == SEX_M) w.wives[p] = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int s = w.spouse[p];
            if (s == NOBODY) continue;
            if (!w.alive[s] || w.serial[s] != w.spouseSer[p]) {
                if (w.sex[p] == SEX_M) { w.spouse[p] = (char) NOBODY; w.spouseSer[p] = 0; }
                continue;
            }
            if (w.sex[p] == SEX_F && w.wives[s] < 100) w.wives[s]++;
        }
        // a man whose first wife died but who has another: point at her
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.sex[p] != SEX_F) continue;
            int h = spouseOf(w, p);
            if (h != NOBODY && spouseOf(w, h) == NOBODY) { w.spouse[h] = (char) p; w.spouseSer[h] = w.serial[p]; }
        }
    }

    // =====================================================================================
    //  COURTSHIP
    // =====================================================================================
    static void court(World w, int pct) {
        Rng r = w.socRng;
        int hi = w.popHi;
        int men = 0;
        int[] pool = new int[hi];
        for (int p = 0; p < hi; p++) if (w.alive[p] && w.sex[p] == SEX_M && years(w.age[p]) >= M_MIN && years(w.age[p]) <= M_MAX) pool[men++] = p;
        if (men == 0) return;
        int polyg = Culture.us(w, Culture.C_POLYG), courting = meatbox.hardship.Hardship.courting(w);   // fewer weddings in hard times
        for (int q = 0; q < hi; q++) {
            if (!w.alive[q] || w.sex[q] != SEX_F) continue;
            int y = years(w.age[q]);
            if (y < W_MIN || y > W_MAX || spouseOf(w, q) != NOBODY) continue;
            if (w.widowDay[q] > 0 && w.day - w.widowDay[q] < MOURN_DAYS) continue;
            if (r.below(100) >= pct * courting / 100) continue;
            int best = NOBODY, bestS = Integer.MIN_VALUE;
            for (int k = 0; k < LOOK; k++) {
                // half the time she looks among the men she already likes
                int m = k < 2 ? Ties.strongest(w, q, 1, 20) : pool[r.below(men)];
                if (m == NOBODY || w.sex[m] != SEX_M || years(w.age[m]) < M_MIN) continue;
                int s = appeal(w, q, m, polyg);
                if (s > bestS) { bestS = s; best = m; }
            }
            if (best == NOBODY) continue;
            int need = 600 - Math.max(0, y - 20) * 60;                 // [tune] choosier when young
            if (bestS < need || appeal(w, best, q, polyg) < need - 300) continue;
            marry(w, q, best);
        }
    }

    /** How a looks on b as a spouse; very negative = never. */
    static int appeal(World w, int a, int b, int polyg) {
        int r = Kin.r(w, a, b);
        if (r >= Kin.HALF) return -100000;
        if (r >= Kin.COUSIN && Culture.of(w, a, Culture.C_COUSIN) < 140) return -100000;
        if (w.station[a] == Society.ST_FREE && w.station[b] != Society.ST_FREE && Culture.us(w, Culture.C_HIER) > 150) return -100000;
        boolean bMale = w.sex[b] == SEX_M;
        int ya = years(w.age[a]), yb = years(w.age[b]);
        int s = 1000;
        s += Ties.get(w, a, b) * 25;
        int gap = bMale ? (yb - ya) - 3 : (ya - yb) - 3;               // man ~3 years older
        s -= Math.abs(gap) * (Math.abs(gap) > 10 ? 150 : 60);
        if (bMale) {
            s += w.prestige[b] / 4;
            s -= meatbox.hardship.Hardship.badMatch(w, b);               // a man in debt
            int sp = spouseOf(w, b);
            if (sp != NOBODY) {                                          // he already has a wife
                if (polyg < 120 || Culture.of(w, a, Culture.C_POLYG) < 110) return -100000;
                if (w.wives[b] >= 1 + (w.prestige[b] - 4000) / 1500) return -100000;   // only big men keep several
                s -= 700 - (polyg - 120) * 3;
                if (Ties.get(w, sp, a) < -20) return -100000;
            }
        } else {
            if (yb > 35) s -= (yb - 35) * 100;                            // men want young wives
            s += w.prestige[b] / 10;
        }
        s += w.func[b * NFN + FN_WORK] / 10 - 1000;                      // health
        // personality: alike on Mind and Nature makes friends [src~ homophily]
        if (!Personality.OFF) {
            int d = Math.abs(Personality.eff(w, a, Personality.AX_N) - Personality.eff(w, b, Personality.AX_N))
                  + Math.abs(Personality.eff(w, a, Personality.AX_T) - Personality.eff(w, b, Personality.AX_T));
            s -= d * 2;
        }
        if (w.faith[a] != w.faith[b]) s -= Faith.otherness(w, a, b);
        s -= strangeness(w, a, b);
        s -= meatbox.lang.Talk.barrier(w, a, b) * 40;                    // no shared tongue
        return s;
    }

    /** Distrust of someone who looks or behaves foreign: custom (C_XENO) times how foreign. */
    static int strangeness(World w, int a, int b) {
        int xeno = Culture.of(w, a, Culture.C_XENO);
        if (xeno < 100) return 0;
        int d = Bridge.lookDistance(w, a, b) / 20;                     // 0..500
        int c = 0;
        for (int t = Culture.C_MARK0; t <= Culture.C_MARK2; t++) c += Math.abs(Culture.of(w, a, t) - Culture.of(w, b, t));
        return (d + c * 3) * (xeno - 100) / 80;
    }

    /** Marries woman to man (as a second wife if he has one already); notes it and the ties it makes. */
    static void marry(World w, int woman, int man) {
        boolean second = spouseOf(w, man) != NOBODY;
        w.spouse[woman] = (char) man; w.spouseSer[woman] = w.serial[man];
        if (!second) { w.spouse[man] = (char) woman; w.spouseSer[man] = w.serial[woman]; }
        w.marriedDay[woman] = w.day;
        if (!second) w.marriedDay[man] = w.day;
        w.wives[man]++;
        Ties.both(w, woman, man, 50);
        w.marriages++;
        if (second) w.polygynous++;
        // residence
        boolean patri = Culture.us(w, Culture.C_PATRI) >= 128;
        int mover = patri ? woman : man, stay = patri ? man : woman;
        if (w.home[stay] != NOBODY && w.home[mover] != w.home[stay]) meatbox.build.Settlement.moveIn(w, mover, w.home[stay]);
        String text = Society.who(w, man) + " and " + Society.who(w, woman) + " married"
                + (second ? " (his " + ordinal(w.wives[man]) + " wife)" : "");
        Society.note(w, woman, text);
        Society.note(w, man, text);
        meatbox.household.Estate.married(w, woman, man);    // her mother's gift of food; bride price; his share of land
    }

    /** "second", "third", "4th"... for wives. */
    static String ordinal(int n) { return n == 2 ? "second" : n == 3 ? "third" : n + "th"; }

    /** Someone of band b just arrived to marry: they marry the best single of the other sex here. */
    public static void arranged(World w, int incomer) {
        if (Society.OFF) return;
        boolean female = w.sex[incomer] == SEX_F;
        int best = NOBODY, bestS = Integer.MIN_VALUE, polyg = Culture.us(w, Culture.C_POLYG);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || p == incomer || w.sex[p] == w.sex[incomer]) continue;
            int y = years(w.age[p]);
            if (female ? (y < M_MIN || y > M_MAX) : (y < W_MIN || y > W_MAX || spouseOf(w, p) != NOBODY)) continue;
            if (female && spouseOf(w, p) != NOBODY) continue;
            int s = female ? appeal(w, incomer, p, polyg) + appeal(w, p, incomer, polyg) / 2
                           : appeal(w, p, incomer, polyg) + appeal(w, incomer, p, polyg) / 2;
            if (s > bestS) { bestS = s; best = p; }
        }
        if (best == NOBODY || bestS < -5000) return;
        if (female) marry(w, incomer, best); else marry(w, best, incomer);
    }

    // =====================================================================================
    //  DIVORCE, DEATH, LEAVING
    // =====================================================================================
    static void divorces(World w) {
        Rng r = w.socRng;
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q] || w.sex[q] != SEX_F) continue;
            int h = spouseOf(w, q);
            if (h == NOBODY) continue;
            int like = Ties.get(w, q, h) + Ties.get(w, h, q);
            int risk = DIVORCE_BASE;
            if (like < 40) risk += (40 - like) * 3;
            int yrs = (w.day - w.marriedDay[q]) / 365;
            boolean kids = false, young = false;
            for (int c = 0; c < w.popHi && !young; c++) {
                if (!w.alive[c] || w.momSerial[c] != w.serial[q]) continue;
                kids = true;
                if (w.age[c] < 6 * 365) young = true;
            }
            if (!kids && yrs >= 4) risk += 60;
            if (young) risk /= 3;
            if (r.below(10000) >= risk) continue;
            divorce(w, q, h, like < 0 ? "they could not bear each other" : !kids ? "no children came" : "they drifted apart");
        }
    }

    /** Divorce between q and h, for `why`: both links cleared, ties hurt, written into the history. */
    static void divorce(World w, int q, int h, String why) {
        w.spouse[q] = (char) NOBODY; w.spouseSer[q] = 0;
        if (w.spouse[h] == q && w.serial[q] == w.spouseSer[h]) { w.spouse[h] = (char) NOBODY; w.spouseSer[h] = 0; }
        if (w.wives[h] > 0) w.wives[h]--;
        Ties.both(w, q, h, -30);
        w.divorces++;
        String text = Society.who(w, q) + " and " + Society.who(w, h) + " parted: " + why;
        Society.note(w, q, text);
        Society.note(w, h, text);
    }

    /** p died: the spouse (and other wives) are widowed. */
    static void died(World w, int p) {
        int s = spouseOf(w, p);
        if (s != NOBODY) {
            w.widowDay[s] = w.day;
            Society.note(w, s, "widowed: " + Society.who(w, p) + " died");
        }
        if (w.sex[p] == SEX_M) for (int q = 0; q < w.popHi; q++)    // his other wives
            if (w.alive[q] && q != s && w.spouse[q] == p && w.spouseSer[q] == w.serial[p]) w.widowDay[q] = w.day;
    }

    /** p left the band: the spouse is free again. */
    static void left(World w, int p) {
        int s = spouseOf(w, p);
        if (s != NOBODY && w.spouse[s] == p) { w.spouse[s] = (char) NOBODY; w.spouseSer[s] = 0; }
    }

    // =====================================================================================
    //  PATERNITY AND CONCEPTION
    // =====================================================================================
    /** Percent of the usual chance that woman q conceives this day: married 100, single SINGLE_CONCEIVE_PCT. */
    public static int conceivePct(World w, int q) {
        if (Society.OFF) return 100;
        return spouseOf(w, q) != NOBODY ? 100 : SINGLE_CONCEIVE_PCT;
    }

    /** The father of the child m is bearing, or -1. Draws from socRng only. */
    public static int father(World w, int m) {
        Rng r = w.socRng;
        int h = spouseOf(w, m);
        if (h != NOBODY && r.below(1000) >= EPP_PERMILLE) return h;
        int lover = NOBODY, best = 30;
        int base = m * Ties.N;
        for (int k = 0; k < Ties.N; k++) {
            int who = w.tieWho[base + k];
            if (who == NOBODY || who == h || !w.alive[who] || w.serial[who] != w.tieSer[base + k] || w.sex[who] != SEX_M) continue;
            if (years(w.age[who]) < 15 || Kin.r(w, m, who) >= Kin.COUSIN) continue;
            if (w.tieVal[base + k] > best) { best = w.tieVal[base + k]; lover = who; }
        }
        if (lover != NOBODY) {
            if (h != NOBODY && r.below(100) < 30) Conflict.cuckold(w, h, m, lover);
            return lover;
        }
        if (h != NOBODY) return h;
        for (int k = 0; k < 24; k++) {
            int j = r.below(w.popHi);
            if (j != m && w.alive[j] && w.sex[j] == SEX_M && years(w.age[j]) >= FERTILE_MIN && Kin.r(w, m, j) < Kin.HALF) return j;
        }
        return -1;
    }
}
