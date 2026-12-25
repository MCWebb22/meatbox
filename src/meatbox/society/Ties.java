package meatbox.society;

import meatbox.core.World;

import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  TIES  -  who likes whom: each person's friends and rivals.
 * =============================================================================
 *  Everyone keeps N slots: who (person number + serial, so a reused number is
 *  never mistaken for the dead), and how they feel, -127 (hatred) .. +127
 *  (love). Ties are one-way: A can like B more than B likes A.
 *
 *  Where they come from (Society.monthly calls Ties.mix):
 *    - time together: people on the same tile, at the same home or work, meet;
 *      how it goes depends on how alike they are (personality, culture, faith),
 *      how agreeable each is, and kinship.
 *    - events: a marriage, help, a fight, a killing, a theft, an affair found
 *      out (Bonds, Conflict, War call add()).
 *  Ties fade a little every month unless renewed, so old friends drift apart.
 *
 *  Real numbers to aim for: foragers know most of their band but have ~3-5
 *  close friends [src~ Apicella et al. 2012, Hadza]; Dunbar's layers 5/15/50/150.
 */
public final class Ties {
    private Ties() {}

    public static final int N = 8;

    /** How a feels about b: -127..127, 0 if no tie. */
    public static int get(World w, int a, int b) {
        int base = a * N, s = w.serial[b];
        for (int k = 0; k < N; k++)
            if (w.tieWho[base + k] == b && w.tieSer[base + k] == s) return w.tieVal[base + k];
        return 0;
    }

    /** Change how a feels about b by d (clamped). Takes the weakest slot if b is new. */
    public static void add(World w, int a, int b, int d) {
        if (a == b || d == 0) return;
        int base = a * N, s = w.serial[b], weakest = -1, weakAbs = Integer.MAX_VALUE;
        for (int k = 0; k < N; k++) {
            int i = base + k;
            if (w.tieWho[i] == b && w.tieSer[i] == s) {
                w.tieVal[i] = (byte) Math.max(-127, Math.min(127, w.tieVal[i] + d));
                return;
            }
            int who = w.tieWho[i];
            boolean dead = who == NOBODY || !w.alive[who] || w.serial[who] != w.tieSer[i];
            int abs = dead ? -1 : Math.abs(w.tieVal[i]);
            if (abs < weakAbs) { weakAbs = abs; weakest = i; }
        }
        if (Math.abs(d) <= weakAbs) return;          // not strong enough to push out an existing tie
        w.tieWho[weakest] = (char) b;
        w.tieSer[weakest] = s;
        w.tieVal[weakest] = (byte) Math.max(-127, Math.min(127, d));
    }

    /** Both ways. */
    public static void both(World w, int a, int b, int d) { add(w, a, b, d); add(w, b, a, d); }

    /** Remove dead links and fade the rest by one step toward 0. */
    public static void fade(World w, int p) {
        int base = p * N;
        for (int k = 0; k < N; k++) {
            int i = base + k, who = w.tieWho[i];
            if (who == NOBODY) continue;
            if (!w.alive[who] || w.serial[who] != w.tieSer[i]) { w.tieWho[i] = (char) NOBODY; w.tieVal[i] = 0; continue; }
            int v = w.tieVal[i];
            if (v > 0 && Bonds.married(w, p, who)) {          // spouses renew it by living together, unless it has soured
                if (v < 60 && w.socRng.below(3) == 0) v++;
                w.tieVal[i] = (byte) v;
                continue;
            }
            if (v > 0) v--; else if (v < 0 && (w.day / 30 + p) % 3 == 0) v++;   // grudges fade a third as fast
            w.tieVal[i] = (byte) v;
        }
    }

    /** The living person p feels most strongly about, by sign (+1 best friend, -1 worst enemy), or NOBODY. */
    public static int strongest(World w, int p, int sign, int minAbs) {
        int base = p * N, best = NOBODY, bestV = minAbs - 1;
        for (int k = 0; k < N; k++) {
            int i = base + k, who = w.tieWho[i];
            if (who == NOBODY || !w.alive[who] || w.serial[who] != w.tieSer[i]) continue;
            int v = w.tieVal[i] * sign;
            if (v > bestV) { bestV = v; best = who; }
        }
        return best;
    }

    /** How many living friends (>= minV) p has. */
    public static int friends(World w, int p, int minV) {
        int base = p * N, n = 0;
        for (int k = 0; k < N; k++) {
            int i = base + k, who = w.tieWho[i];
            if (who != NOBODY && w.alive[who] && w.serial[who] == w.tieSer[i] && w.tieVal[i] >= minV) n++;
        }
        return n;
    }

    static final int MEET = 3;                  // people each person spends real time with in a month (sampled)

    /** Monthly: fade, then everyone meets a few people from the same tile or home. */
    static void monthly(World w) {
        meatbox.core.Rng r = w.socRng;
        int hi = w.popHi;
        int[] head = new int[meatbox.core.Config.MAP_SIZE], next = new int[hi], count = new int[meatbox.core.Config.MAP_SIZE];
        java.util.Arrays.fill(head, -1);
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            fade(w, p);
            int t = (w.y[p] & 0xFF) * meatbox.core.Config.MAP_W + (w.x[p] & 0xFF);
            next[p] = head[t]; head[t] = p; count[t]++;
        }
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p] || w.age[p] < 3 * 365) continue;
            int t = (w.y[p] & 0xFF) * meatbox.core.Config.MAP_W + (w.x[p] & 0xFF);
            if (count[t] < 2) continue;
            for (int k = 0; k < MEET; k++) {
                int pick = r.below(count[t]), q = head[t];
                while (pick-- > 0 && q >= 0) q = next[q];
                if (q < 0 || q == p || w.age[q] < 3 * 365) continue;
                meet(w, p, q, r);
            }
        }
    }

    /** a and b spend time together: how it goes. */
    static void meet(World w, int a, int b, meatbox.core.Rng r) {
        int d = 6 + r.below(13) - 6;
        if (!meatbox.people.Personality.OFF) {
            int diff = 0;
            for (int x = 0; x < meatbox.people.Personality.NAX - 1; x++)
                diff += Math.abs(meatbox.people.Personality.eff(w, a, x) - meatbox.people.Personality.eff(w, b, x));
            d -= diff / 40;                                                    // alike get on [src~ homophily]
            d += (128 - meatbox.people.Personality.eff(w, a, meatbox.people.Personality.AX_T)) / 40;   // Feeling types warm faster
        }
        int ya = meatbox.core.Config.years(w.age[a]), yb = meatbox.core.Config.years(w.age[b]);
        if (Math.abs(ya - yb) > 15) d -= 2;                                    // friends are mostly age-mates
        if (w.sex[a] != w.sex[b] && ya >= 12 && yb >= 12) d += 1;
        int kin = Kin.r(w, a, b);
        d += kin / 1000;
        if (w.faith[a] != w.faith[b]) d -= Faith.otherness(w, a, b) / 400;
        d -= Bonds.strangeness(w, a, b) / 80;
        d -= meatbox.lang.Talk.barrier(w, a, b);                                // hard to be friends without a shared tongue
        if (w.station[b] != Society.ST_FREE && w.station[a] == Society.ST_FREE) d -= Culture.of(w, a, Culture.C_HIER) / 60;
        int angry = w.psy[a * meatbox.core.World.NPSY + meatbox.core.World.PSY_AGGRESSION];
        if (angry > 3000 && r.below(10000) < angry) d -= 8;                    // a quarrel
        add(w, a, b, d);
    }

    /** Forgets all of p's ties (their slot is about to be reused). */
    public static void clear(World w, int p) {
        int base = p * N;
        for (int k = 0; k < N; k++) { w.tieWho[base + k] = (char) NOBODY; w.tieSer[base + k] = 0; w.tieVal[base + k] = 0; }
    }
}
