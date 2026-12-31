package meatbox.knowledge;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.people.Personality;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  INVENT  -  someone hits on something new. No calendar, no timeline.
 * =============================================================================
 *  Every EVERY days, for each tech on the band's edge (Know.frontier: nobody
 *  here can do it, its needs are known here, and its age is open: Ages), every adult who can do ALL
 *  of its needs has a chance to find it. Per adult-year:
 *
 *      INVENT_RATE / difficulty  x  speed  x  curiosity  x  wits  x  age  x  at work on it  x  need  x  learning
 *
 *    difficulty  Know.DIFF: sqrt of the years humanity took to find it after
 *                its needs were known (pottery after fired clay ~105, farming
 *                after sickles ~55, a small step ~10). Hard leaps stay rare.
 *                Know.HARD sets it against the other finds of its age.
 *    speed       Scholars.speed: how fast research goes in the age people live
 *                in, growing by the same factor every age: slowest in the
 *                Stone Age, fastest today
 *    curiosity   the Mind scale (Intuitive people tinker more) and boredom
 *                (Needs M_NOVEL): 0.5 .. 2
 *    wits        today's cognition (FN_COGNITION)
 *    age         youngest adults most, the old least [guess]
 *    at work     x2 when today's goal is what the tech is for (a forager
 *                finds sickles, a water carrier finds vessels): observation
 *    need        1 + NEED_GAIN x the band's pressure on that need (hunger,
 *                thirst, cold, homelessness): necessity, up to x4
 *    study       a scholar at work on an essential tech of the age counts as
 *                Scholars.FULL_TIME ordinary adults on each study day
 *    learning    writing, schools, scholars (FX_PACE, W_PACE) and INVENT_PCT
 *
 *  So a well-fed band of 40 may go centuries without anything new, a starving
 *  one may find storage pits in a decade, and a town of thousands with writing
 *  finds things every year. The finder starts clumsy (skill 20..45) and must
 *  teach it before they die, or it is lost (Teach, Know.sweep).
 *
 *  Neighbouring bands (head counts only) invent the same way, at an average
 *  person's rate and without need (bandsInvent), and pass things on (Teach).
 */
public final class Invent {
    private Invent() {}

    public static final int EVERY = 10;           // days between rolls (the rate is scaled to match)

    /** Once a day; does its work every EVERY days. */
    public static void day(World w) {
        if (w.day % EVERY != 3) return;
        Rng r = w.knowRng;
        java.util.List<Techs.Tech> edge = Know.frontier(w);
        if (edge.isEmpty()) { Scholars.spent(w); return; }
        Tinkerers tk = new Tinkerers(w);
        for (Techs.Tech t : edge) {
            double perYear = tk.perYear(t);
            if (perYear <= 0) continue;
            double chance = 1 - Math.exp(-perYear * EVERY / 365.0);
            if (r.below(1_000_000) >= chance * 1_000_000) continue;
            int p = tk.finder(t, r);
            Know.set(w, p, t.id, 20 + r.below(26));
            w.invented++;
            int cat = Know.CAT[t.id];
            w.log(w.personName(p) + " finds " + t.name + (Scholars.weight(w, p, t.id) > 0 ? " after long study" : "") + (tk.press[cat] >= 30 ? " (driven by " + Know.C_NAME[cat] + ")" : ""));
        }
        Scholars.spent(w);
    }

    /** Expected finds of t a year by the band as it is today (for tests and the browser). */
    public static double perYear(World w, Techs.Tech t) { return new Tinkerers(w).perYear(t); }

    /** Today's adults, each with their knack, and the band's pressures. */
    static final class Tinkerers {
        final World w;
        final int[] press, who;
        final double[] base, wt;
        final double learning, speed;
        final int n;
        double sum;

        Tinkerers(World w) {
            this.w = w;
            press = Know.pressure(w);
            learning = Math.max(100, w.fx[Techs.FX_PACE]) / 100.0 * (100 + w.wBonus[Structures.W_PACE]) / 100.0 * INVENT_PCT / 100.0;
            speed = Scholars.speed(Ages.us(w));
            who = new int[w.popCount + 1];
            base = new double[w.popCount + 1];
            int k = 0;
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p]) continue;
                int yrs = w.years(w.age[p]);
                if (yrs < 15) continue;
                double b = inventiveness(w, p, yrs);
                if (b > 0) { who[k] = p; base[k++] = b; }
            }
            n = k;
            wt = new double[n];
        }

        /** Finds a year: the sum of the able adults' weights x rate / difficulty x speed x need x learning x breadth. */
        double perYear(Techs.Tech t) {
            int cat = Know.CAT[t.id];
            sum = 0;
            for (int k = 0; k < n; k++) {
                int p = who[k];
                wt[k] = Know.ready(w, p, t.id) ? base[k] * ((atWork(w, p, cat) ? 2 : 1) + Scholars.weight(w, p, t.id)) : 0;
                sum += wt[k];
            }
            if (sum <= 0) return 0;
            double need = 1 + NEED_GAIN_PCT / 100.0 * press[cat] / 100.0;
            return sum * INVENT_RATE / Know.HARD[t.id] * speed * need * learning * Know.breadth(w, t.id);
        }

        /** Who found it, by weight (call right after perYear(t)). */
        int finder(Techs.Tech t, Rng r) {
            double x = r.below(1_000_000) / 1_000_000.0 * sum;
            int k = 0;
            while (k < n - 1 && (x -= wt[k]) >= 0) k++;
            if (wt[k] == 0) for (k = n - 1; k > 0 && wt[k] == 0; k--) { }
            return who[k];
        }
    }

    /** One adult's knack for finding things, before need and work: 0 .. ~3. */
    public static double inventiveness(World w, int p, int yrs) {
        double curious = 0.5 + (w.pers[p * Personality.NAX + Personality.AX_N] & 0xFF) / 255.0;   // 0.5 .. 1.5
        curious *= 1 + (w.mind[p * World.MIND_N + World.M_NOVEL] & 0xFF) / 510.0;                   // bored: up to x1.5
        double wits = w.func[p * World.NFN + World.FN_COGNITION] / 10000.0;
        double age = yrs < 25 ? 1.2 : yrs < 50 ? 1.0 : yrs < 65 ? 0.7 : 0.4;   // [guess]
        return curious * wits * age;
    }

    /** Is p busy today with what tech category `cat` is for? */
    static boolean atWork(World w, int p, int cat) {
        int g = w.mind[p * World.MIND_N + World.M_GOAL] & 0xFF;
        return switch (cat) {
            case Know.C_FOOD -> g == World.G_FORAGE || g == World.G_HUNT || g == World.G_FARM || g == World.G_GATHER || g == World.G_CAMP;
            case Know.C_WATER -> g == World.G_WATER;
            case Know.C_WARM -> g == World.G_CHOP || g == World.G_CRAFT || g == World.G_BUILD;
            case Know.C_BUILD -> g == World.G_BUILD || g == World.G_CRAFT || g == World.G_GATHER;
            default -> g == World.G_EXPLORE || g == World.G_IDLE || g == World.G_CAMP || g == World.G_CRAFT;
        };
    }

    /** A random adult here who is ready to learn t (knows its needs, not t), or -1. */
    static int someoneReady(World w, int t, Rng r) {
        int n = 0, pick = -1;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && w.years(w.age[p]) >= 15 && !Know.knows(w, p, t) && Know.ready(w, p, t) && r.below(++n) == 0) pick = p;
        return pick;
    }

    /** Monthly: each neighbouring band invents at an average adult's rate (no need, half are adults). */
    public static void bands(World w) {
        Rng r = w.knowRng;
        double rate = INVENT_RATE * INVENT_PCT / 100.0;
        for (int b = 0; b < w.bandPop.length; b++) {
            int pop = w.bandPop[b];
            if (pop <= 0) continue;
            int age = Ages.of(w, b), open = 0;
            for (int t : Ages.ESSENTIAL[age]) if (!w.bandKnow[b * Know.N + t]) open++;
            double scholars = Scholars.posts(pop, age) * Scholars.FULL_TIME / Math.max(1, open);   // for each essential still to find
            for (Techs.Tech t : Techs.ALL) {
                if (t.needIds.length == 0 || w.bandKnow[b * Know.N + t.id] || !Ages.open(age, t.id) || !Teach.needsKnown(w, b, t.id)) continue;
                double perYear = (pop * 0.5 + (Ages.IS_ESSENTIAL[t.id] && Ages.AGE_OF[t.id] == age ? scholars : 0)) * rate * Scholars.speed(age) / Know.HARD[t.id] * Know.breadth(w, t.id, b);
                if (r.below(1_000_000) < (1 - Math.exp(-perYear * 30 / 365.0)) * 1_000_000)
                    w.bandKnow[b * Know.N + t.id] = true;
            }
        }
    }
}
