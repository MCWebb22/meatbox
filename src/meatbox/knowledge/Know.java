package meatbox.knowledge;

import meatbox.build.Settlement;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.tech.Items;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  KNOW  -  who can do what: know-how held by people, not by "the tribe".
 * =============================================================================
 *  Every person has a skill 0..100 for every tech (w.skill[p * Techs.N + t]).
 *  At KNOW_MIN or more they can do it; below that they have only watched.
 *  The band "knows" a tech (w.known[t]) while at least one living person here
 *  can do it (w.holders[t] > 0). So knowledge is lost exactly when its last
 *  holder dies or moves away, and can be found again later by someone else.
 *
 *  Where skill comes from:
 *    - founders arrive with what their forebears knew (start): old skills are
 *      shared by nearly everyone, recent ones by fewer people;
 *    - incomers from another band bring that band's know-how (sweep);
 *    - Teach: children and adults copy parents and skilled people, imperfectly;
 *    - Invent: someone who already has all the needed skills finds a new one,
 *      more often under pressure, at work on the problem, and when curious.
 *
 *  Nothing here moves w.rng: know-how has its own generator (w.knowRng).
 *  The rest of the sim reads only w.known[], w.fx[] and Research.year (the
 *  first-known date of the newest thing the band can do), as before.
 */
public final class Know {
    private Know() {}

    public static final int N = Techs.N;

    // ---- what each tech is for: the need that drives people to look for it --------------
    public static final int C_NONE = 0, C_FOOD = 1, C_WATER = 2, C_WARM = 3, C_BUILD = 4, NC = 5;
    public static final String[] C_NAME = {"curiosity", "food", "water", "warmth", "building"};
    /** Need each tech answers (C_*), from what it unlocks: kit, buildings, direct effects. */
    public static final byte[] CAT = new byte[N];
    /**
     * How hard it is to hit on, once its needs are known: the square root of the person-years
     * humanity spent before anyone found it (years from its needs to it, times the world's
     * people then, WORLD_POP), in millions. Pottery after fired clay ~130, farming after
     * sickles ~120, the spinning jenny after the spinning wheel ~500.
     */
    public static final int[] DIFF = new int[N];
    /**
     * The same, set against the other techs of its age: 1 = usual for the age, times STONE. History's own
     * figure grows with the world's people, so left alone it made a radio harder to find than a needle for
     * a village of fifty. How much easier each age is comes from Scholars.speed instead.
     */
    public static final double[] HARD = new double[N];
    /** How hard the usual tech of the Upper Palaeolithic is, on DIFF's scale. */
    static final double STONE;
    /** Techs with an earlier first-known date (for breadth()). */
    static final int[] EARLIER = new int[N];

    /** [src~ HYDE 3.2, McEvedy and Jones 1978] world population, millions, at these years; log-linear between. */
    static final int[] POP_YEAR = {-50_000, -20_000, -10_000, -5_000, -3_000, -1_000, 1, 1_000, 1_500, 1_750, 1_900, 1_950, 2_000, 2_100};
    static final double[] POP_M  = {0.5, 1.5, 4, 5, 14, 50, 200, 300, 450, 750, 1600, 2500, 6000, 8000};

    /**
     * World population (millions) in year y, interpolated on a log scale between the table's dates.
     * Scales how fast ideas arrive from outside.
     */
    static double worldPop(double y) {
        if (y <= POP_YEAR[0]) return POP_M[0];
        for (int i = 1; i < POP_YEAR.length; i++)
            if (y <= POP_YEAR[i]) {
                double f = (y - POP_YEAR[i - 1]) / (POP_YEAR[i] - POP_YEAR[i - 1]);
                return Math.exp(Math.log(POP_M[i - 1]) + f * (Math.log(POP_M[i]) - Math.log(POP_M[i - 1])));
            }
        return POP_M[POP_M.length - 1];
    }

    /** Millions of person-years lived on Earth from year a to year b. */
    static double effort(int a, int b) {
        double sum = 0;
        int step = Math.max(1, (b - a) / 200);
        for (int y = a; y < b; y += step) sum += worldPop(y + step / 2.0) * Math.min(step, b - y);
        return sum;
    }

    static {
        for (Techs.Tech t : Techs.ALL) {
            int c = C_NONE;
            if (t.fx[Techs.FX_BUILD] > 0) c = C_BUILD;
            if (t.fx[Techs.FX_FORAGE] > 0 || t.fx[Techs.FX_SPOIL] > 0) c = C_FOOD;
            for (Structures.Structure s : Structures.ALL) {
                if (!s.tech.equals(t.key) || c != C_NONE) continue;
                if (s.kind == Structures.HOME) c = C_WARM;
                else if (s.kind == Structures.WATER || s.effect == Structures.W_WATER || s.effect == Structures.W_PIPED) c = C_WATER;
                else if (s.kind == Structures.STORE || s.effect == Structures.W_FORAGE || s.effect == Structures.W_SPOIL) c = C_FOOD;
                else if (s.effect == Structures.W_WARM || s.effect == Structures.W_CHOP) c = C_WARM;
                else if (s.effect == Structures.W_BUILD || s.effect == Structures.W_CRAFT) c = C_BUILD;
            }
            for (Items.Item i : Items.ALL) {
                if (!i.tech.equals(t.key) || i.kit < 0 || c != C_NONE) continue;
                c = switch (i.kit) {
                    case Items.K_VESSEL -> C_WATER;
                    case Items.K_DIGGER, Items.K_HUNT -> C_FOOD;
                    default -> C_WARM;                       // axes (firewood) and clothes
                };
            }
            if (c == C_NONE && (t.name.startsWith("Domestic") || t.key.equals("dairy") || t.key.equals("fishing"))) c = C_FOOD;   // herds and milk
            if (c == C_NONE && (t.fx[Techs.FX_FARMWORK] > 0)) c = C_FOOD;
            CAT[t.id] = (byte) c;
            int after = t.year - 1_000_000;
            for (int n : t.needIds) after = Math.max(after, Techs.ALL.get(n).year);
            after = Math.min(after, t.year - 20);                 // [guess] nothing is found in under 20 years
            DIFF[t.id] = (int) Math.max(10, Math.round(Math.sqrt(effort(after, t.year))));
            for (Techs.Tech e : Techs.ALL) if (e.year < t.year) EARLIER[t.id]++;
        }
        double[] log = new double[meatbox.tech.Eras.ALL.length];
        int[] n = new int[log.length];
        for (Techs.Tech t : Techs.ALL) { log[t.era().id()] += Math.log(DIFF[t.id]); n[t.era().id()]++; }
        for (int e = 0; e < log.length; e++) log[e] /= Math.max(1, n[e]);          // the usual difficulty of each age (geometric mean)
        STONE = Math.exp(log[Scholars.BASE_AGE]);
        for (Techs.Tech t : Techs.ALL) HARD[t.id] = STONE * DIFF[t.id] / Math.exp(log[t.era().id()]);
    }

    // =====================================================================================
    //  ONE PERSON
    // =====================================================================================
    public static int skill(World w, int p, int t) { return w.skill[p * N + t]; }
    /** Does p know tech t (skill at least KNOW_MIN)? */
    public static boolean knows(World w, int p, int t) { return w.skill[p * N + t] >= KNOW_MIN; }

    /** Can p do everything t builds on? (Nobody learns to sew before they can make cord.) */
    public static boolean ready(World w, int p, int t) {
        for (int n : Techs.ALL.get(t).needIds) if (w.skill[p * N + n] < KNOW_MIN) return false;
        return true;
    }

    /** Set p's skill in t (0..100), keeping the head counts right. */
    public static void set(World w, int p, int t, int s) {
        s = Math.max(0, Math.min(100, s));
        int i = p * N + t;
        boolean was = w.skill[i] >= KNOW_MIN, now = s >= KNOW_MIN;
        w.skill[i] = (byte) s;
        if (was == now) return;
        w.holders[t] += now ? 1 : -1;
        w.knowN[p] += now ? 1 : -1;
    }

    /** Everything p knew is gone with them (death, moving away, or the number reused). */
    static void forgetAll(World w, int p) {
        for (int t = 0; t < N; t++) if (w.skill[p * N + t] != 0) set(w, p, t, 0);
        w.knowSerial[p] = 0;
    }

    // =====================================================================================
    //  THE START
    // =====================================================================================
    /** Founders and neighbours know what was known by `startYear`; old skills by nearly all, recent ones by some. */
    public static void start(World w, int startYear) {
        w.knowRng = new Rng(w.seed ^ 0x6B6E6F77L);
        w.startYear = startYear;
        java.util.Arrays.fill(w.skill, (byte) 0);
        java.util.Arrays.fill(w.knowSerial, 0);
        java.util.Arrays.fill(w.knowN, (short) 0);
        java.util.Arrays.fill(w.holders, 0);
        java.util.Arrays.fill(w.known, false);
        java.util.Arrays.fill(w.bandKnow, false);
        for (int b = 0; b < w.bandPop.length; b++)
            for (Techs.Tech t : Techs.ALL) if (t.year <= startYear) w.bandKnow[b * N + t.id] = true;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            w.knowSerial[p] = w.serial[p];
            for (Techs.Tech t : Techs.ALL) {                    // table order: needs come first
                if (t.year > startYear || !ready(w, p, t.id)) continue;
                int share = sharePct(startYear - t.year);
                int s = seasoned(w, p, w.knowRng);
                if (w.knowRng.below(100) < share && s > 0) set(w, p, t.id, s);
            }
        }
        fillGaps(w, startYear);
        java.util.Arrays.fill(w.written, false);
        refresh(w, false);
    }

    /**
     * A few dozen founders cannot by chance hold every one of the hundreds of skills of a late
     * age, but the people they come from could. Whatever fewer than MIN_HOLDERS adults can do is
     * given, with all it builds on, to adults in turn, so the specialities are spread about.
     */
    static void fillGaps(World w, int startYear) {
        int[] adults = new int[w.popHi];
        int n = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.years(w.age[p]) >= 15) adults[n++] = p;
        if (n == 0) return;
        for (Techs.Tech t : Techs.ALL)
            for (int k = 0; t.year <= startYear && k < n && w.holders[t.id] < Math.min(n, MIN_HOLDERS); k++)
                grant(w, adults[(t.id * 7 + k) % n], t.id);
    }
    static final int MIN_HOLDERS = 3;             // [guess]

    /** School: p learns t, with whatever it builds on that they cannot do yet. (education/University) */
    public static void teach(World w, int p, int t, int skill) {
        if (w.skill[p * N + t] >= KNOW_MIN) return;
        for (int need : Techs.ALL.get(t).needIds) teach(w, p, need, KNOW_MIN + 5);
        set(w, p, t, skill);
    }

    /** p can do t, and everything it needs, at least fairly well. */
    private static void grant(World w, int p, int t) {
        if (w.skill[p * N + t] >= KNOW_MIN) return;
        for (int need : Techs.ALL.get(t).needIds) grant(w, p, need);
        set(w, p, t, 50);
    }

    /** % of adults who can do a tech known for `age` years: [guess] 40 % if new, everyone after 20,000 years. */
    static int sharePct(int age) { return 40 + 60 * Math.max(0, Math.min(age, 20_000)) / 20_000; }

    /** A starting skill for someone of p's age: children have half-learned it, adults 30..95. */
    static int seasoned(World w, int p, Rng r) {
        int yrs = w.years(w.age[p]);
        if (yrs < 3) return 0;
        int s = 30 + r.below(66);
        return yrs >= 15 ? s : s * yrs / 15;
    }

    // =====================================================================================
    //  EVERY DAY
    // =====================================================================================
    /** Clear the know-how of the dead and departed; give incomers their band's. */
    public static void sweep(World w) {
        for (int p = 0; p < w.popHi; p++) {
            int ks = w.knowSerial[p];
            if (ks != 0 && (!w.alive[p] || w.serial[p] != ks)) forgetAll(w, p);
            if (w.alive[p] && w.knowSerial[p] == 0) {
                w.knowSerial[p] = w.serial[p];
                int b = w.origin[p] - 1;
                if (b >= 0 && b < w.bandPop.length) Teach.incomer(w, p, b);
            }
        }
    }

    /** w.known, w.fx and the tech year from the head counts; tells the log what was found and lost. */
    public static void refresh(World w, boolean tell) {
        boolean changed = false;
        for (int t = 0; t < N; t++) {
            boolean k = w.holders[t] > 0;
            if (k == w.known[t]) continue;
            w.known[t] = k;
            changed = true;
            if (!tell) continue;
            if (k) w.learned++;
            else { w.forgotten++; w.log("lost with the last who knew it: " + Techs.ALL.get(t).name); }
        }
        if (!changed && tell) return;
        effects(w);
    }

    /** w.fx and the tech year from w.known. A tech that runs on something counts only while supplied (Industry). */
    public static void effects(World w) {
        for (int f = 0; f < Techs.NFX; f++) w.fx[f] = 0;
        int newest = w.startYear;
        boolean any = false;
        for (Techs.Tech t : Techs.ALL) {
            if (!w.known[t.id]) continue;
            if (meatbox.industry.Industry.works(w, t.id))
                for (int f = 0; f < Techs.NFX; f++) w.fx[f] = Math.max(w.fx[f], t.fx[f]);
            newest = any ? Math.max(newest, t.year) : t.year;
            any = true;
        }
        w.techYear = newest;
        if (w.fx[Techs.FX_RECORDS] > 0)                                       // those who can write set it down (Teach.books)
            for (int t = 0; t < N; t++) if (w.known[t]) w.written[t] = true;
    }

    // =====================================================================================
    //  READING
    // =====================================================================================
    /** How hard the band presses on each need today, 0..100 (index C_*). */
    public static int[] pressure(World w) {
        int[] p = new int[NC];
        p[C_FOOD] = Math.max(100 - (int) (w.foodQ * 100L / 65536), (100 - (int) (w.returnQ * 100L / 65536)) / 2);
        p[C_WATER] = 100 - (int) (w.waterQ * 100L / 65536);
        p[C_WARM] = Math.max(100 - (int) (w.fireQ * 100L / 65536), w.outT < 0 ? Math.min(100, -w.outT / 20) : 0);
        p[C_BUILD] = w.popCount == 0 ? 0 : Settlement.homeless(w) * 100 / w.popCount;
        for (int c = 0; c < NC; c++) p[c] = Math.max(0, Math.min(100, p[c]));
        return p;
    }

    /**
     * An invention stands on everything found before it, not only its listed needs: the share
     * of techs with earlier first-known dates that the band can do, to the 4th power [tune].
     * Knowing 90 % of them gives 0.66, 60 % gives 0.13: a farming village does not find the
     * spinning jenny just because it can spin.
     */
    public static double breadth(World w, int t) { return breadth(w, t, -1); }

    /** The same for neighbouring band b (-1 = us). */
    public static double breadth(World w, int t, int b) {
        int need = EARLIER[t];
        if (need == 0) return 1;
        int have = 0;
        int y = Techs.ALL.get(t).year;
        for (Techs.Tech e : Techs.ALL) if (e.year < y && (b < 0 ? w.known[e.id] : w.bandKnow[b * N + e.id])) have++;
        double f = Math.min(1.0, have / (double) need);
        return f * f * f * f;
    }

    /** Techs of our age or before that nobody here can do yet, whose needs someone here can do: the edge of what the band knows. */
    public static java.util.List<Techs.Tech> frontier(World w) {
        java.util.List<Techs.Tech> l = new java.util.ArrayList<>();
        int age = Ages.us(w);
        for (Techs.Tech t : Techs.ALL) {
            if (w.known[t.id] || t.needIds.length == 0 || !Ages.open(age, t.id)) continue;
            boolean ok = true;
            for (int n : t.needIds) ok &= w.known[n];
            if (ok) l.add(t);
        }
        return l;
    }

    /** A band splits off (parent -1 = from us): it takes its parent's know-how. See Teach.bandFounded. */
    public static void bandFounded(World w, int newB, int parent) { Teach.bandFounded(w, newB, parent); }

    /** The most skilled person here in t, or -1. */
    public static int master(World w, int t) {
        int best = -1, bs = KNOW_MIN - 1;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.skill[p * N + t] > bs) { bs = w.skill[p * N + t]; best = p; }
        return best;
    }
}
