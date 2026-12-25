package meatbox.medicine;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  HEALERS  -  what people believe about remedies, and how it is learned.
 * =============================================================================
 *  Knowledge lives in people, not in the band: w.herbBelief[p, herb, use] is
 *  what p thinks the herb does for that complaint (-127 harmful .. +127
 *  wonderful, 0 = no idea), w.herbTries how often p has seen it tried.
 *
 *  LEARNING BY TRYING. Each time a remedy is given, the giver (and a patient
 *  old enough to judge) sees what follows (Care.observe):
 *     seen = true effect x how plainly it shows + luck + a hopeful bias,
 *  minus the visible harm of a toxic dose; a patient dying on it counts
 *  heavily against it. Beliefs are running averages, so one lucky cure sways
 *  a newcomer more than an old hand. Because most illnesses pass anyway,
 *  useless remedies earn credit too - folk medicine keeps placebos for
 *  centuries - but real drugs win out over many tries, poisons get dropped.
 *
 *  TEACHING (monthly). Children of 5-17 learn three things a month from a
 *  parent; the healer teaches an apprentice eight; adults pick up one from a
 *  housemate now and then. Every copy is imperfect (x 0.7..1.05, +-6), so
 *  knowledge blurs as it passes, and dies with the last person who held it.
 *
 *  THE HEALER. Once a month the adult with the most tested knowledge and
 *  nursing practice is the band's healer: they make rounds, dose patients
 *  others are nursing, and take an apprentice (their own child if one is
 *  12-30, else the most practised young adult).
 *
 *  THE FIRST PEOPLE arrive knowing their people's folk remedies (folk()):
 *  a tradition drawn once per world - some true, some wrong, many blurred -
 *  and older people know more of it.
 */
public final class Healers {
    private Healers() {}

    static final int TEACH_CHILD = 3, TEACH_APPRENTICE = 8;
    static final int GOSSIP_PCT = 15;

    // =====================================================================================
    //  FOLK TRADITION: what the founders (and newcomers) arrive knowing
    // =====================================================================================
    /** Person p (founder or newcomer, age already set) learns their people's folk remedies. */
    public static void folk(World w, int p, int people) {
        java.util.SplittableRandom tr = new java.util.SplittableRandom(w.seed ^ (0x464F4C4BL + people * 7919L));
        java.util.SplittableRandom pr = new java.util.SplittableRandom(w.seed ^ ((long) w.serial[p] << 20) ^ 0x50524F4CL);
        int yrs = Config.years(w.age[p]);
        double knowP = yrs < 5 ? 0 : Math.min(0.85, 0.15 + yrs / 60.0);
        for (int h = 0; h < Herbs.N; h++) {
            Herbs.Herb x = Herbs.get(h);
            // the tradition: does this people use the herb, and for what?
            boolean used = tr.nextDouble() < (x.habitat == Herbs.CAMP ? 0.15 : 0.6);
            int use = tr.nextDouble() < 0.6 ? x.best() : tr.nextInt(Herbs.NUSE);
            double belief = x.effect[use] * Herbs.CLARITY[use] + 25 * gauss(tr) + 12 - x.tox / 3.0;
            int use2 = tr.nextInt(Herbs.NUSE);
            double belief2 = x.effect[use2] * Herbs.CLARITY[use2] + 25 * gauss(tr) + 5;
            if (!used || x.fromYear > meatbox.build.Research.year(w)) continue;
            if (pr.nextDouble() >= knowP) continue;
            set(w, p, h, use, belief + 8 * gauss(pr), 1 + pr.nextInt(4));
            if (pr.nextDouble() < 0.3) set(w, p, h, use2, belief2 + 8 * gauss(pr), 1);
        }
    }

    /** Stores p's belief (-127..127, never 0 once known) and number of trials for herb h used for `use`. */
    static void set(World w, int p, int h, int use, double belief, int tries) {
        int i = p * Herbs.NKNOW + Herbs.know(h, use);
        int b = (int) Math.round(Math.max(-127, Math.min(127, belief)));
        w.herbBelief[i] = (byte) (b == 0 ? 1 : b);
        w.herbTries[i] = (byte) Math.min(127, tries);
    }

    /** A roughly normal draw, mean 0 and sd 1 (sum of four uniforms), from a SplittableRandom. */
    static double gauss(java.util.SplittableRandom r) {
        double s = 0; for (int i = 0; i < 4; i++) s += r.nextDouble();
        return (s - 2) * 1.732;
    }
    /** A roughly normal draw, mean 0 and sd 1 (sum of four uniforms), from the world's RNG. */
    static double gauss(Rng r) {
        double s = 0; for (int i = 0; i < 4; i++) s += r.next32() / 4294967296.0;
        return (s - 2) * 1.732;
    }

    // =====================================================================================
    //  LEARNING FROM ONE TRIAL
    // =====================================================================================
    /** Observer o saw herb h tried for use u, and judged the result 'seen' (-127..127). */
    public static void learn(World w, int o, int h, int u, double seen) {
        if (o == NOBODY || !w.alive[o]) return;
        int i = o * Herbs.NKNOW + Herbs.know(h, u);
        int n = w.herbTries[i] & 0x7F;
        double b = w.herbBelief[i];
        if (n == 0 && b == 0) b = seen;
        else b += (seen - b) / Math.min(n + 1, 20);
        int v = (int) Math.round(Math.max(-127, Math.min(127, b)));
        w.herbBelief[i] = (byte) (v == 0 ? (seen >= 0 ? 1 : -1) : v);
        w.herbTries[i] = (byte) Math.min(127, n + 1);
    }

    /** What p believes h does for u (0 = no idea). */
    public static int belief(World w, int p, int h, int u) { return w.herbBelief[p * Herbs.NKNOW + Herbs.know(h, u)]; }
    /** Belief weighed by experience: one lucky cure counts for less than ten (belief x tries / (tries + 2)). */
    public static int trust(World w, int p, int h, int u) {
        int i = p * Herbs.NKNOW + Herbs.know(h, u), n = w.herbTries[i] & 0x7F;
        return w.herbBelief[i] * n / (n + 2);
    }
    /** How many times p has seen herb h tried for use u. */
    public static int tries(World w, int p, int h, int u) { return w.herbTries[p * Herbs.NKNOW + Herbs.know(h, u)] & 0x7F; }

    // =====================================================================================
    //  MONTHLY: teaching, the healer, stores, what the band knows
    // =====================================================================================
    /**
     * Monthly: choose the healer, the healer teaches the apprentice, children learn from a parent, adults trade
     * remedy lore with a housemate now and then; dried herbs lose strength, and the band's knowledge is counted.
     */
    public static void monthly(World w) {
        Rng r = w.rng;
        pickHealer(w);
        int ap = w.apprentice;
        if (w.healer != NOBODY && ap != NOBODY && w.alive[ap]) teach(w, r, w.healer, ap, TEACH_APPRENTICE);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int y = Config.years(w.age[p]);
            if (y >= 5 && y < 18) {
                int t = r.below(2) == 0 ? w.livingMother(p) : w.livingFather(p);
                if (t == NOBODY) t = w.livingMother(p);
                if (t != NOBODY) teach(w, r, t, p, TEACH_CHILD);
            } else if (y >= 18 && w.home[p] != NOBODY && r.below(100) < GOSSIP_PCT) {
                int q = housemate(w, r, p);
                if (q != NOBODY) teach(w, r, q, p, 1);
            }
        }
        for (int h = 0; h < Herbs.N; h++) w.herbStock[h] = w.herbStock[h] * (h == HONEY ? 98 : 85) / 100;   // dried herbs lose strength
        census(w);
    }
    static final int HONEY = 4;

    /** A random housemate of p (not p), or NOBODY. */
    static int housemate(World w, Rng r, int p) {
        meatbox.pathogen.Contagion.Index x = w.ctIndex;
        if (x == null) return NOBODY;
        int home = w.home[p];
        int a = x.homeStart[home], n = x.homeStart[home + 1] - a;
        if (n <= 1) return NOBODY;
        int q = x.homeList[a + r.below(n)];
        return q != p && w.alive[q] ? q : NOBODY;
    }

    /** Teacher t passes n things they believe (those they have seen tried first) to learner l, imperfectly. */
    static void teach(World w, Rng r, int t, int l, int n) {
        int tb = t * Herbs.NKNOW, lb = l * Herbs.NKNOW;
        for (int k = 0; k < n; k++) {
            int start = r.below(Herbs.NKNOW), pick = -1;
            for (int j = 0; j < Herbs.NKNOW; j++) {                   // the next thing the teacher holds
                int i = (start + j) % Herbs.NKNOW;
                if (w.herbBelief[tb + i] != 0) { pick = i; break; }
            }
            if (pick < 0) return;
            double copy = w.herbBelief[tb + pick] * (0.7 + 0.35 * r.next32() / 4294967296.0) + 6 * gauss(r);
            int tr = w.herbTries[tb + pick] & 0x7F, lt = w.herbTries[lb + pick] & 0x7F;
            double b = w.herbBelief[lb + pick];
            if (lt == 0 && b == 0) b = copy; else b = (b * lt + copy * Math.max(1, tr / 2)) / (lt + Math.max(1, tr / 2));
            int v = (int) Math.round(Math.max(-127, Math.min(127, b)));
            w.herbBelief[lb + pick] = (byte) (v == 0 ? 1 : v);
            if (lt == 0) w.herbTries[lb + pick] = (byte) Math.min(5, Math.max(1, tr / 2));    // trusted, not yet seen
        }
    }

    /** Tested knowledge plus practice: who the band turns to. */
    public static int score(World w, int p) {
        int b = p * Herbs.NKNOW;
        long s = 0;
        for (int i = 0; i < Herbs.NKNOW; i++) {
            int v = w.herbBelief[b + i];
            if (v > 10) s += (long) v * Math.min(10, w.herbTries[b + i] & 0x7F);
        }
        return (int) Math.min(Integer.MAX_VALUE, s / 10 + w.healSkill[p] / 5);
    }

    /**
     * Picks the healer: the adult with the best healing score; the incumbent keeps the role unless clearly outdone.
     */
    static void pickHealer(World w) {
        int best = NOBODY, bestS = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.bed[p] || Config.years(w.age[p]) < 18) continue;
            int s = score(w, p) * (p == w.healer ? 5 : 4);               // the incumbent keeps the role unless clearly outdone
            if (s > bestS) { bestS = s; best = p; }
        }
        if (best != w.healer && best != NOBODY) {
            w.healer = best;
            w.healerSerial = w.serial[best];
            w.healersSeen++;
            w.log(w.personName(best) + " is now the band's healer");
        }
        // apprentice: the healer's child of 12-30, else the most practised person of 12-30
        int ap = NOBODY, apS = -1;
        if (w.healer != NOBODY) {
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p] || p == w.healer) continue;
                int y = Config.years(w.age[p]);
                if (y < 12 || y > 30) continue;
                int s = w.healSkill[p] + score(w, p) + (w.isChildOf(p, w.healer) ? 100000 : 0);
                if (s > apS) { apS = s; ap = p; }
            }
        }
        w.apprentice = ap;
    }

    /** Which really useful remedies (true effect 25+) someone alive believes in (belief 20+); counts finds and losses. */
    static void census(World w) {
        long[] now = new long[(Herbs.NKNOW + 63) / 64];
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int b = p * Herbs.NKNOW;
            for (int i = 0; i < Herbs.NKNOW; i++)
                if (w.herbBelief[b + i] >= 20 && Herbs.get(i / Herbs.NUSE).effect[i % Herbs.NUSE] >= 25) now[i >> 6] |= 1L << (i & 63);
        }
        for (int k = 0; k < now.length; k++) {
            w.remediesFound += Long.bitCount(now[k] & ~w.knownMask[k]);
            w.remediesLost += Long.bitCount(w.knownMask[k] & ~now[k]);
            w.knownMask[k] = now[k];
        }
    }

    /** Someone dies or leaves: if it was the healer, the band has none until next month. */
    public static void died(World w, int p) {
        if (w.healer == p) w.healer = NOBODY;
        if (w.apprentice == p) w.apprentice = NOBODY;
    }

    /** Is the band's healer still the same person (numbers are reused)? */
    public static int healer(World w) {
        int h = w.healer;
        return h != NOBODY && w.alive[h] && w.serial[h] == w.healerSerial ? h : NOBODY;
    }
}
