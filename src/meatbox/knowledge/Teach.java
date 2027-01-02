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
 *  BOOKS. Once someone can write, what the band can do is written down
 *  (w.written). A skill whose last holder died can then be found again by a
 *  reader who knows its groundwork, the more surely the better the records
 *  (books, once a year: Techs.FX_RECORDS). Schools, letters and radio speed all
 *  learning (Techs.FX_TEACH), and so does light in the evening.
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
        int pace = pace(w);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int yrs = w.years(w.age[p]);
            if (yrs < 3) continue;
            int chance = yrs < 15 ? LEARN_KID_PCT10 : yrs < 30 ? LEARN_YOUNG_PCT10 : LEARN_OLD_PCT10;
            if (r.below(1000) >= chance * pace / 100) continue;
            int model = model(w, p, adults, na, r);
            if (model >= 0) learnFrom(w, p, model, r);
        }
        if (w.day % 365 == 200) practice(w);
        if (w.day % 365 == 201 && w.fx[Techs.FX_RECORDS] > 0) books(w, r);
        if (w.day % 30 == 17) bands(w, r);
    }

    /** % of the plain speed of learning: schooling and media, and light to learn by. */
    static int pace(World w) { return Math.max(100, w.fx[Techs.FX_TEACH]) * Math.max(100, w.fx[Techs.FX_LIGHT]) / 100; }

    /** Yearly: readers try to bring back what was written down and nobody can do any more. */
    static void books(World w, Rng r) {
        int age = Ages.us(w);
        for (Techs.Tech t : Techs.ALL) {
            if (!w.written[t.id] || w.known[t.id] || !Ages.open(age, t.id) || r.below(100) >= w.fx[Techs.FX_RECORDS]) continue;
            int p = Invent.someoneReady(w, t.id, r);
            if (p < 0) continue;
            Know.set(w, p, t.id, KNOW_MIN + r.below(20));
            w.relearned++;
            w.log(w.personName(p) + " learns " + t.name + " again from old books");
        }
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
        if (meatbox.society.Society.OFF) {                       // no places: every band shares with every other
            for (int a = 0; a < nb; a++)
                for (int b = a + 1; b < nb; b++) {
                    if (w.bandPop[a] <= 0 || w.bandPop[b] <= 0) continue;
                    for (int t = 0; t < Know.N; t++) {
                        boolean ka = w.bandKnow[a * Know.N + t], kb = w.bandKnow[b * Know.N + t];
                        if (ka == kb || r.below(100) >= BAND_SHARE_PCT) continue;
                        if (needsKnown(w, ka ? b : a, t)) w.bandKnow[(ka ? b : a) * Know.N + t] = true;
                    }
                }
        } else shareByPlace(w, r, nb);
        if (w.day % 365 < 30) for (int b = 0; b < nb; b++) bandLoss(w, b, r);
    }

    /**
     * Bands sharing with each other, by where they live (land/Region): two
     * bands within SHARE_NEAR_KM on foot share at BAND_SHARE_PCT a month, less
     * the farther apart they are, nothing beyond the reach of travel
     * (Bands.reachKm). Foragers are slow to take up farming from neighbours
     * (FARM_TAKEUP_PCT): forager and farmer lived side by side for centuries
     * [src~ Zvelebil 1986 "availability phase"; Rowley-Conwy 2011], so most of
     * its spread comes from farming bands growing and splitting onto new land
     * [src~ Ammerman & Cavalli-Sforza 1984 demic diffusion; Haak et al. 2015].
     */
    static void shareByPlace(World w, Rng r, int nb) {
        int[] fx = new int[nb];
        for (int b = 0; b < nb; b++) if (w.bandPop[b] > 0) fx[b] = meatbox.society.Bands.foodFx(w, b);
        int reach = meatbox.society.Bands.reachKm(w);
        for (int a = 0; a < nb; a++)
            for (int b = a + 1; b < nb; b++) {
                if (w.bandPop[a] <= 0 || w.bandPop[b] <= 0) continue;
                int d = meatbox.society.Bands.distKm(w, a, b);
                if (d >= reach) continue;
                int near = d <= SHARE_NEAR_KM ? 10000 : (reach - d) * 10000 / Math.max(1, reach - SHARE_NEAR_KM);
                int chance = BAND_SHARE_PCT * near / 100;                      // per 10,000
                for (int t = 0; t < Know.N; t++) {
                    boolean ka = w.bandKnow[a * Know.N + t], kb = w.bandKnow[b * Know.N + t];
                    if (ka == kb) continue;
                    int learner = ka ? b : a, c = chance;
                    if (fx[learner] < meatbox.land.Region.FARM_FX && Techs.ALL.get(t).fx[Techs.FX_FORAGE] >= meatbox.land.Region.FARM_FX)
                        c = c * FARM_TAKEUP_PCT / 100;
                    if (r.below(10000) >= c) continue;
                    if (needsKnown(w, learner, t)) w.bandKnow[learner * Know.N + t] = true;
                }
            }
    }

    /** A trading visit with band b: each side may pick up what the other can do. */
    static void visit(World w, int b, Rng r) {
        int age = Ages.us(w), chance = Math.min(100, VISIT_PCT * pace(w) / 100);
        for (int t = 0; t < Know.N; t++) {
            boolean them = w.bandKnow[b * Know.N + t];
            if (them == w.known[t] || r.below(100) >= chance) continue;
            if (them) {                                          // one of ours watches them at it
                int p = Ages.open(age, t) ? Invent.someoneReady(w, t, r) : -1;
                if (p < 0) continue;
                Know.set(w, p, t, KNOW_MIN + r.below(20));
                if (!w.known[t]) {
                    w.borrowed++;
                    w.log(w.personName(p) + " learns " + Techs.ALL.get(t).name + " from a neighbouring band");
                }
            } else if (needsKnown(w, b, t)) w.bandKnow[b * Know.N + t] = true;
        }
    }

    /** Can band b take t up: does it know what t builds on, and has it reached t's age (Ages)? */
    static boolean needsKnown(World w, int b, int t) {
        for (int n : Techs.ALL.get(t).needIds) if (!w.bandKnow[b * Know.N + n]) return false;
        return Ages.open(Ages.of(w, b), t);
    }

    /**
     * Yearly: a small band may lose a skill nobody there kept up: [tune] 6.7 % x e^(-people / 10)
     * per tech a year: 0.9 % at 20 people, 0.3 % at 30, 0.05 % at 50. Basic skills that need nothing
     * else are never lost. Their neighbours (and we) can teach it back. (Until 2027 this was 40 %, but ran
     * only one year in six; the pace of the Stone Age was tuned to that, so the rate is the same spread evenly.)
     */
    static void bandLoss(World w, int b, Rng r) {
        int pop = w.bandPop[b];
        if (pop <= 0) return;
        int perMillion = (int) Math.round(66_667 * Math.exp(-pop / 10.0));
        if (perMillion == 0) return;
        for (Techs.Tech t : Techs.ALL)
            if (t.needIds.length > 0 && w.bandKnow[b * Know.N + t.id] && r.below(1_000_000) < perMillion)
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
