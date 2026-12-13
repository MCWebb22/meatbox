package meatbox.society;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  STATUS  -  standing in the band, who leads, and who eats first.
 * =============================================================================
 *  PRESTIGE (w.prestige, 0..10000) moves each month a step toward what a person's
 *  life earns them:
 *    - age: respect grows to the forties and fades in old age
 *    - a good hunter (a kill in the last year) [src~ Hawkes 1991; Smith 2004]
 *    - children alive, friends, a spouse
 *    - killing: honoured where custom praises revenge (C_VIOL high), a stain where it doesn't
 *    - a prophet or the keeper of a faith (Faith)
 *    - captives and slaves have none; the sick and disabled lose some
 *
 *  THE LEADER: the adult with the most prestige plus the goodwill of others (the
 *  sum of everyone's ties to them). A challenger must clearly beat the leader.
 *  Where custom defers to rank (C_HIER high) a dead chief's son or nearest kin
 *  takes over instead: rule becomes inherited, a dynasty.
 *  The title follows the scale: headman of a band; chief of a big village or with
 *  custom behind him; paramount chief over other bands; king over a realm (War).
 *
 *  FOOD ORDER: w.rank (low eats first when the store is short) follows prestige as
 *  far as custom allows: in a sharing band everyone is about equal, in a ranked
 *  one the chief's people eat first. Children eat with their mother, a step ahead.
 *  Captives and slaves eat last.
 */
public final class Status {
    private Status() {}

    static final int LEADER_MIN_AGE = 25;
    static final int CHALLENGE_PCT = 160;          // [tune] a challenger needs 60 % more than the leader

    /** The living leader, or NOBODY. */
    public static int leader(World w) {
        int l = w.leader;
        return l != NOBODY && w.alive[l] && w.serial[l] == w.leaderSer ? l : NOBODY;
    }

    /**
     * Monthly: prestige from children, ties and deeds; the leader is chosen (or inherits, by custom); food order.
     */
    public static void monthly(World w) {
        int hi = w.popHi;
        int[] kids = new int[hi], support = new int[hi];
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            int m = w.livingMother(p), f = w.livingFather(p);
            if (m != NOBODY) kids[m]++;
            if (f != NOBODY) kids[f]++;
            int base = p * Ties.N;
            for (int k = 0; k < Ties.N; k++) {
                int who = w.tieWho[base + k];
                if (who == NOBODY || who >= hi || !w.alive[who] || w.serial[who] != w.tieSer[base + k]) continue;
                support[who] += w.tieVal[base + k];
            }
        }
        int viol = Culture.us(w, Culture.C_VIOL), hier = Culture.us(w, Culture.C_HIER);
        int lead = leader(w);
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            int y = years(w.age[p]);
            int t;
            if (w.station[p] != Society.ST_FREE) t = 0;
            else if (y < 15) t = 0;
            else {
                t = y < 45 ? 1000 + (y - 15) * 70 : y < 65 ? 3100 : Math.max(500, 3100 - (y - 65) * 150);
                if (w.killDay[p] >= 0 && w.day - w.killDay[p] < 365) t += 1500;
                t += Math.min(5, kids[p]) * 300;
                t += Math.min(6, Ties.friends(w, p, 40)) * 350;
                if (Bonds.spouseOf(w, p) != NOBODY) t += 400;
                if (w.wives[p] > 1) t += (w.wives[p] - 1) * 500;
                int sl = w.slain[p];
                if (sl > 0) t += sl * (viol - 120) * 8;          // a warrior's honour, or a murderer's shame
                t += Faith.standing(w, p);
                t = t * (5000 + w.func[p * NFN + FN_WORK] / 2) / HP_MAX;
                if (p == lead) t += 1500;
                t += Math.max(0, support[p]) * 6;
            }
            int v = w.prestige[p];
            v += (Math.max(0, Math.min(HP_MAX, t)) - v) / 6;
            w.prestige[p] = (char) Math.max(0, Math.min(HP_MAX, v));
        }
        chooseLeader(w, support, hier);
        foodOrder(w, hier);
    }

    /** A candidate's score: prestige plus support from ties. */
    static int score(World w, int p, int[] support) {
        return w.prestige[p] + Math.max(0, support[p]) * 20;
    }

    /** Can p lead: free, old enough, clear-headed (good cognition, no psychosis)? */
    static boolean candidate(World w, int p) {
        if (!w.alive[p] || w.station[p] != Society.ST_FREE || years(w.age[p]) < LEADER_MIN_AGE) return false;
        if (w.func[p * NFN + FN_COGNITION] < 5000 || w.psy[p * NPSY + PSY_REALITY] > 6000) return false;
        return true;
    }

    /**
     * Picks the leader: by score (women count two thirds); in a hierarchical band the dead ruler's heir first.
     */
    static void chooseLeader(World w, int[] support, int hier) {
        int lead = leader(w);
        int best = NOBODY, bestS = -1;
        for (int p = 0; p < w.popHi; p++) {
            if (!candidate(w, p)) continue;
            int s = score(w, p, support);
            if (w.sex[p] == SEX_F) s = s * 2 / 3;          // [src~] most forager and tribal leaders were men
            if (s > bestS) { bestS = s; best = p; }
        }
        if (best == NOBODY) return;
        if (lead != NOBODY && candidate(w, lead)) {
            int ls = score(w, lead, support);
            if (hier > 170 || best == lead || bestS * 100 < ls * CHALLENGE_PCT) return;   // where rank is custom, rulers are not voted out
            Society.history(w, Society.H_LEADER, best, who(w, best) + " won over the band from " + who(w, lead)
                    + " and is now " + Polity.title(w, -1));
            Ties.add(w, lead, best, -40);
            setLeader(w, best);
            return;
        }
        if (lead == NOBODY) {
            int heir = hier > 170 ? heir(w) : NOBODY;
            if (heir != NOBODY) {
                Society.history(w, Society.H_LEADER, heir, who(w, heir) + " inherited the rule of the band from " + w.leaderName
                        + " and is now " + Polity.title(w, -1));
                setLeader(w, heir);
            } else {
                Society.history(w, Society.H_LEADER, best, who(w, best) + " is now " + Polity.title(w, -1)
                        + (w.leaderName.isEmpty() ? "" : ", after " + w.leaderName));
                setLeader(w, best);
            }
        }
    }

    /** Makes p the leader. */
    static void setLeader(World w, int p) {
        w.leader = p; w.leaderSer = w.serial[p]; w.leaderSince = w.day; w.leaderName = who(w, p);
        w.leaders++;
    }

    /** The dead ruler's eldest living son, else eldest child, else a brother: whoever is of age. */
    static int heir(World w) {
        int dead = w.lastLeaderSer;
        if (dead == 0) return NOBODY;
        int son = NOBODY, child = NOBODY, sib = NOBODY;
        for (int p = 0; p < w.popHi; p++) {
            if (!candidate(w, p)) continue;
            boolean isChild = w.momSerial[p] == dead || w.dadSerial[p] == dead;
            if (isChild) {
                if (w.sex[p] == SEX_M && (son == NOBODY || w.age[p] > w.age[son])) son = p;
                if (child == NOBODY || w.age[p] > w.age[child]) child = p;
            } else if (w.dadSerial[p] != 0 && w.dadSerial[p] == w.lastLeaderDad && w.sex[p] == SEX_M) {
                if (sib == NOBODY || w.age[p] > w.age[sib]) sib = p;
            }
        }
        return son != NOBODY ? son : child != NOBODY ? child : sib;
    }

    /**
     * Sets everyone's food rank: unfree people last, children by their mother, the rest by prestige and custom.
     */
    static void foodOrder(World w, int hier) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int r;
            if (w.station[p] != Society.ST_FREE) r = 250;
            else {
                int by = years(w.age[p]) < 15 ? w.livingMother(p) : p;
                int pr = by == NOBODY ? 3000 : w.prestige[by];
                int ranked = 255 - pr * 255 / HP_MAX;
                r = 128 + (ranked - 128) * hier / 255;
                if (by != p) r -= 30;                          // children are fed ahead of their mother
            }
            w.rank[p] = (byte) Math.max(0, Math.min(255, r));
        }
    }

    /** The leader died or left: remember who for an heir. */
    static void died(World w, int p) {
        if (p == w.leader && w.serial[p] == w.leaderSer) {
            w.lastLeaderSer = w.serial[p];
            w.lastLeaderDad = w.dadSerial[p];
            w.leader = NOBODY;
        }
    }

    /** Society.who: name and short description of p. */
    static String who(World w, int p) { return Society.who(w, p); }
}
