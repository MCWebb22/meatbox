package meatbox.land;

import meatbox.core.Rng;
import meatbox.core.World;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  WILDLIFE  -  wild animals per place, for the text browser.  [guess] numbers
 * =============================================================================
 *  Each place holds a head count for each species. Once a month every count
 *  moves toward what the place can carry (logistic growth), with a little luck
 *  either way, and some animals wander to a neighbouring place: more of them
 *  when the place is over its capacity.
 *
 *  Capacity comes from the land: forest species need mature trees, open-country
 *  species need grass, and everyone likes standing wild food. Shy species
 *  (wolf, bear, deer, boar) stay away from places where many people are.
 *
 *  THIS DOES NOT FEED BACK INTO THE SIMULATION YET: nobody hunts, nobody is
 *  bitten by these animals (rabies bites still come from Config.ANIMALS). It
 *  shows what lives around each place and how it changes as the forest is cut.
 *  It has its own random numbers, so the world plays out the same without it.
 */
public final class Wildlife {
    /**
     * name, plural, head count per place (64 tiles) if all forest, if all open land,
     * growth per year (r), shy of people (head count per person in the place that scares one off)
     */
    public record Species(String one, String many, double forest, double open, double r, double shy) {}

    public static final Species[] SPECIES = {
        // A place (8 x 8 tiles) is taken as roughly 4 km2 of temperate land. [guess]
        new Species("red deer",     "red deer",      12,  4,  0.25, 0.5),   // [src~] 2-5 / km2 in mixed wood
        new Species("roe deer",     "roe deer",      18,  8,  0.35, 0.5),   // [src~] 3-10 / km2
        new Species("wild boar",    "wild boar",     10,  1,  0.60, 0.5),   // [src~] 1-5 / km2
        new Species("hare",         "hares",          3, 25,  1.00, 0.0),   // [src~] up to ~10 / km2 on open land
        new Species("red squirrel", "red squirrels", 50,  0,  0.80, 0.0),   // [src~] ~0.5-1.5 / ha in conifer wood
        new Species("fox",          "foxes",          4,  4,  0.50, 0.1),
        new Species("badger",       "badgers",        5,  2,  0.30, 0.1),
        new Species("wolf",         "wolves",       0.8, 0.3, 0.30, 1.0),   // [src~] ~1-3 / 100 km2: packs range far
        new Species("brown bear",   "brown bears",  0.3,  0,  0.15, 1.0),
        new Species("wood grouse",  "wood grouse",   10,  1,  0.60, 0.2),
    };
    public static final int NS = SPECIES.length;

    public final World w;
    public final double[] n = new double[Places.N * NS];    // head count (fractions allowed internally)
    public final Rng rng;
    public int lastMonth = -1;

    public Wildlife(World w) {
        this.w = w;
        this.rng = new Rng(0xA11A1L ^ w.day);
        for (int b = 0; b < Places.N; b++)
            for (int s = 0; s < NS; s++) n[b * NS + s] = capacity(b, s, 0) * (0.6 + 0.4 * u());
    }

    public double u() { return (rng.next32() & 0xFFFFFF) / (double) 0x1000000; }

    /** What place b can carry of species s, given how many people are there. */
    public double capacity(int b, int s, int people) {
        int[] t = Places.tiles(w, b);
        Species sp = SPECIES[s];
        double forest = t[T_TREE] + 0.5 * t[T_YOUNG];
        double open = t[T_GRASS] + t[T_STUMP] + t[T_SEED] + 0.5 * t[T_SAPLING] + 0.5 * t[T_YOUNG];
        double k = (sp.forest() * forest + sp.open() * open) / (Places.BW * Places.BH);
        long full = (long) Places.BW * Places.BH * FORAGE_YIELD[T_TREE];
        double food = full == 0 ? 1 : Math.min(1.5, 0.5 + Places.forage(w, b) / (double) full);
        k *= food;
        if (sp.shy() > 0) k = Math.max(0, k - people * sp.shy() * 0.2);
        return k;
    }

    /** Call once a day; it only does work on the first day of each month. */
    public void tick() {
        int month = w.day * 12 / 365;
        if (month == lastMonth) return;
        lastMonth = month;
        int[] people = new int[Places.N];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) people[Places.ofPerson(w, p)]++;
        double[] move = new double[n.length];
        for (int b = 0; b < Places.N; b++) {
            int[] nb = Places.neighbours(b);
            for (int s = 0; s < NS; s++) {
                int i = b * NS + s;
                double k = capacity(b, s, people[b]);
                double v = n[i], r = SPECIES[s].r() / 12;
                v += k <= 0 ? -v * 0.3 : r * v * (1 - v / k);
                v *= 0.95 + 0.1 * u();                              // a good or bad month
                if (k >= 1 && v < 0.3 && u() < 0.5) v = 0;          // the last one dies or leaves (not rare roamers)
                double out = v * (k > 0 && v > k ? 0.15 : 0.03);    // wander off, more when crowded
                v -= out;
                for (int j : nb) move[j * NS + s] += out / nb.length;
                n[i] = Math.max(0, v);
            }
        }
        for (int i = 0; i < n.length; i++) n[i] += move[i];
    }

    public int count(int b, int s) { return (int) Math.round(n[b * NS + s]); }
    /** For sightings: a rare roamer counts as 1 when its signs are about. */
    public int seen(int b, int s) { int c = count(b, s); return c > 0 ? c : n[b * NS + s] >= 0.1 ? 1 : 0; }

    /** "4 roe deer, 2 foxes, 1 wolf" or "no large animals". */
    public String describe(int b) {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s < NS; s++) {
            int c = count(b, s);
            double v = n[b * NS + s];
            if (c <= 0 && v < 0.1) continue;
            if (sb.length() > 0) sb.append(", ");
            if (c <= 0) sb.append("signs of ").append(SPECIES[s].many());     // a roamer passes through now and then
            else sb.append(c).append(' ').append(c == 1 ? SPECIES[s].one() : SPECIES[s].many());
        }
        return sb.length() == 0 ? "no animals to speak of" : sb.toString();
    }

    /** A species that lives in place b, picked at random weighted by numbers, or -1. */
    public int pick(int b, Rng r) {
        int tot = 0;
        for (int s = 0; s < NS; s++) tot += seen(b, s);
        if (tot == 0) return -1;
        int k = r.below(tot);
        for (int s = 0; s < NS; s++) { k -= seen(b, s); if (k < 0) return s; }
        return -1;
    }
}
