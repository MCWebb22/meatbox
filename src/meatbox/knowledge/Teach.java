package meatbox.knowledge;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  TEACH  -  how know-how passes between people and between bands.
 * =============================================================================
 *  INSIDE THE BAND (every day). Each person may pick something up today:
 *  children 3-14 most often, young adults less, older adults seldom
 *  (LEARN_*_PCT10). They learn from a parent half the time, otherwise from the
 *  most skilled of three people they happen to watch: people copy the
 *  successful [src~ Henrich and Gil-White 2001]. They learn something the
 *  model can do better than they can, and only once they can do what it
 *  builds on. The copy is imperfect: the learner reaches COPY_MIN..COPY_MAX %
 *  of the model's skill, so a skill held by a few people, copied badly, can
 *  slide below KNOW_MIN and vanish [src~ Henrich 2004, the Tasmanian case].
 *  Doing it every year (PRACTICE) is what keeps a skill sharp.
 *
 *  BETWEEN BANDS. A spouse or family who comes in brings their band's
 *  know-how (incomer). Each trading visit both sides may pick up what the
 *  other does (VISIT_PCT per tech). Neighbouring bands share with each other
 *  every month (BAND_SHARE_PCT), and a small band loses skills (bandLoss).
 */
public final class Teach {
    private Teach() {}

    /** Once a day. */
    public static void day(World w) {
        Rng r = w.knowRng;
        int[] adults = new int[w.popCount + 1];
        int na = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.years(w.age[p]) >= 15) adults[na++] = p;
        if (na == 0) return;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int yrs = w.years(w.age[p]);
            if (yrs < 3) continue;
            int chance = yrs < 15 ? LEARN_KID_PCT10 : yrs < 30 ? LEARN_YOUNG_PCT10 : LEARN_OLD_PCT10;
            if (r.below(1000) >= chance) continue;
            int model = model(w, p, adults, na, r);
            if (model >= 0) learnFrom(w, p, model, r);
        }
        if (w.day % 365 == 200) practice(w);
        if (w.day % 30 == 17) bands(w, r);
    }

    /** Whom p watches: a parent half the time, else the most skilled of three adults. */
    static int model(World w, int p, int[] adults, int na, Rng r) {
        if (r.below(2) == 0) {
            int m = w.livingMother(p), f = w.livingFather(p);
            int par = m != World.NOBODY && f != World.NOBODY ? (r.below(2) == 0 ? m : f) : m != World.NOBODY ? m : f;
            if (par != World.NOBODY && par != p && w.years(w.age[par]) >= 15) return par;
        }
        int best = -1;
        for (int k = 0; k < 3; k++) {
            int c = adults[r.below(na)];
            if (c != p && (best < 0 || w.knowN[c] > w.knowN[best])) best = c;
        }
        return best;
    }

    /**
     * p watches `model` at one thing the model does better and p is ready for, and copies it,
     * imperfectly. Returns the tech, or -1 if there was nothing to learn. Other code (healers,
     * crafts) can call this to teach apprentices.
     */
    public static int learnFrom(World w, int p, int model, Rng r) {
        int n = 0, pick = -1;
        int pb = p * Know.N, mb = model * Know.N;
        for (int t = 0; t < Know.N; t++) {                     // reservoir-pick one of them
            int ms = w.skill[mb + t];
            if (ms < KNOW_MIN || ms <= w.skill[pb + t] + 5 || !Know.ready(w, p, t)) continue;
            if (r.below(++n) == 0) pick = t;
        }
        if (pick < 0) return -1;
        int copy = w.skill[mb + pick] * (COPY_MIN_PCT + r.below(COPY_MAX_PCT - COPY_MIN_PCT + 1)) / 100;
        if (copy > w.skill[pb + pick]) Know.set(w, p, pick, copy);
        return pick;
    }

    /** Once a year: those who can do a thing get better at it; the very old slip a little. */
    static void practice(World w) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int yrs = w.years(w.age[p]);
            int d = yrs >= 12 && yrs < 60 ? PRACTICE : yrs >= 70 ? -1 : 0;
            if (d == 0) continue;
            for (int t = 0, b = p * Know.N; t < Know.N; t++) {
                int s = w.skill[b + t];
                if (s >= KNOW_MIN) Know.set(w, p, t, s + d);
            }
        }
    }

    /** Someone who just came from band b: what that band can do, as one of its own would. */
    static void incomer(World w, int p, int b) {
        Rng r = w.knowRng;
        for (Techs.Tech t : Techs.ALL) {                        // table order: needs first
            if (!w.bandKnow[b * Know.N + t.id] || !Know.ready(w, p, t.id)) continue;
            int s = Know.seasoned(w, p, r);
            if (s > 0 && r.below(100) < Know.sharePct(meatbox.build.Research.calendar(w) - t.year)) Know.set(w, p, t.id, s);
        }
    }

    // =====================================================================================
    //  BANDS
    // =====================================================================================
    /** Monthly: trading visits since last month, bands sharing with each other, small bands forgetting. */
    static void bands(World w, Rng r) {
        int nb = w.bandPop.length;
        int visits = w.tradeVisits - w.knowVisits;
        w.knowVisits = w.tradeVisits;
        int total = 0;
        for (int b = 0; b < nb; b++) total += Math.max(0, w.bandPop[b]);
        for (int v = 0; v < visits && total > 0; v++) {
            int pickPop = r.below(total), b = 0;
            while (b < nb - 1 && (pickPop -= Math.max(0, w.bandPop[b])) >= 0) b++;
            visit(w, b, r);
        }
        for (int a = 0; a < nb; a++)
            for (int b = a + 1; b < nb; b++) {
                if (w.bandPop[a] <= 0 || w.bandPop[b] <= 0) continue;
                for (int t = 0; t < Know.N; t++) {
                    boolean ka = w.bandKnow[a * Know.N + t], kb = w.bandKnow[b * Know.N + t];
                    if (ka == kb || r.below(100) >= BAND_SHARE_PCT) continue;
                    if (needsKnown(w, ka ? b : a, t)) w.bandKnow[(ka ? b : a) * Know.N + t] = true;
                }
            }
        if (w.day % 365 == 17) for (int b = 0; b < nb; b++) bandLoss(w, b, r);
    }

    /** A trading visit with band b: each side may pick up what the other can do. */
    static void visit(World w, int b, Rng r) {
        for (int t = 0; t < Know.N; t++) {
            boolean them = w.bandKnow[b * Know.N + t];
            if (them == w.known[t] || r.below(100) >= VISIT_PCT) continue;
            if (them) {                                          // one of ours watches them at it
                int p = Invent.someoneReady(w, t, r);
                if (p < 0) continue;
                Know.set(w, p, t, KNOW_MIN + r.below(20));
                if (!w.known[t]) {
                    w.borrowed++;
                    w.log(w.personName(p) + " learns " + Techs.ALL.get(t).name + " from a neighbouring band");
                }
            } else if (needsKnown(w, b, t)) w.bandKnow[b * Know.N + t] = true;
        }
    }

    static boolean needsKnown(World w, int b, int t) {
        for (int n : Techs.ALL.get(t).needIds) if (!w.bandKnow[b * Know.N + n]) return false;
        return true;
    }

    /**
     * Yearly: a small band may lose a skill nobody there kept up: [guess] 40 % x e^(-people / 10)
     * per tech a year: 5 % at 20 people, 2 % at 30, 0.3 % at 50. Basic skills that need nothing
     * else are never lost. Their neighbours (and we) can teach it back.
     */
    static void bandLoss(World w, int b, Rng r) {
        int pop = w.bandPop[b];
        if (pop <= 0) return;
        int pct1000 = (int) Math.round(400 * Math.exp(-pop / 10.0));
        if (pct1000 == 0) return;
        for (Techs.Tech t : Techs.ALL)
            if (t.needIds.length > 0 && w.bandKnow[b * Know.N + t.id] && r.below(1000) < pct1000)
                w.bandKnow[b * Know.N + t.id] = false;
    }

    /**
     * A new band splits off: from band `parent`, or from us when parent is -1. It takes the
     * know-how of where it came from. (For society code that founds bands.)
     */
    public static void bandFounded(World w, int newB, int parent) {
        for (int t = 0; t < Know.N; t++)
            w.bandKnow[newB * Know.N + t] = parent < 0 ? w.known[t] : w.bandKnow[parent * Know.N + t];
    }
}
