package meatbox.land;

import meatbox.build.Research;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.tech.Animals;
import meatbox.tech.Animals.Animal;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  WILDLIFE  -  the animals of each place, for the text browser.
 * =============================================================================
 *  The species and their numbers come from the catalogue (tech/Animals): head
 *  per km2 of forest, open land and water. One tile is 0.25 km2, so a place
 *  (8 x 8 tiles) is 16 km2. Once a month every count moves toward what the
 *  place can carry (logistic growth at the species' r), with a little luck
 *  either way, and some animals wander to a neighbouring place: more of them
 *  when the place is over its capacity.
 *
 *  Capacity: forest species need mature trees, open-country species grass,
 *  fish water; standing wild food scales it all (0.5x .. 1.5x). Shy species
 *  keep away from places with many people. A species is only here between its
 *  catalogue years (the mammoth is gone by 12,000 BCE, the rabbit comes in
 *  1100 CE): the tribe's tech year decides. Newcomers trickle in from outside.
 *
 *  Kept animals (dogs, sheep, cattle... from their domestication date) and the
 *  ones that live off people (mice, rats, sparrows) are counted in the camp,
 *  per person.
 *
 *  THIS DOES NOT FEED BACK INTO THE SIMULATION YET: nobody hunts or herds, and
 *  bites still come from Config.ANIMALS. It has its own random numbers, so the
 *  world plays out the same without it.
 */
public final class Wildlife {
    /** The wild species shown, in catalogue order. */
    public static final Animal[] SPECIES = Animals.ALL.stream()
            .filter(a -> a.wild() && !a.mountain && a.withPeople == 0).toArray(Animal[]::new);
    public static final int NS = SPECIES.length;
    public static final double KM2_PER_TILE = 0.25;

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
        Animal a = SPECIES[s];
        if (!a.presentIn(Research.year(w))) return 0;
        int[] t = Places.tiles(w, b);
        double forest = t[T_TREE] + 0.5 * t[T_YOUNG];
        double open = t[T_GRASS] + t[T_STUMP] + t[T_SEED] + 0.5 * t[T_SAPLING] + 0.5 * t[T_YOUNG];
        double water = t[T_WATER];
        double k = (a.forest * forest + a.open * open + a.water * water) * KM2_PER_TILE;
        long full = (long) Places.BW * Places.BH * FORAGE_YIELD[T_TREE];
        double food = full == 0 ? 1 : Math.min(1.5, 0.5 + Places.forage(w, b) / (double) full);
        k *= food;
        if (a.shy > 0) k = Math.max(0, k - people * a.shy * 0.2);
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
                double v = n[i], r = SPECIES[s].r / 12;
                if (k >= 1 && v < 0.2 && u() < 0.05) v += 0.5;          // a newcomer arrives from outside
                v += k <= 0 ? -v * 0.3 : r * v * (1 - v / k);
                v *= 0.95 + 0.1 * u();                                  // a good or bad month
                if (k >= 1 && v < 0.3 && u() < 0.5) v = 0;              // the last one dies or leaves (not rare roamers)
                double out = v * (k > 0 && v > k ? 0.15 : 0.03);        // wander off, more when crowded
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

    /** Large animals (5 kg and up) in place b: the number in the places list. */
    public int large(int b) {
        int t = 0;
        for (int s = 0; s < NS; s++) if (SPECIES[s].kg >= 5) t += count(b, s);
        return t;
    }

    /**
     * "Large: 4 red deer, 2 wild boar. Small: ~1,200 wood mice... Birds: ...
     * In the water: ..." (the commonest few of each, then "and N more kinds").
     */
    public String describe(int b) {
        StringBuilder sb = new StringBuilder();
        group(sb, b, "Large animals", s -> SPECIES[s].group == Animals.MAMMAL && SPECIES[s].kg >= 5, 8);
        group(sb, b, "Small mammals", s -> SPECIES[s].group == Animals.MAMMAL && SPECIES[s].kg < 5, 5);
        group(sb, b, "Birds", s -> SPECIES[s].group == Animals.BIRD, 6);
        group(sb, b, "In the water", s -> SPECIES[s].group == Animals.FISH, 5);
        group(sb, b, "Reptiles, frogs, bees", s -> SPECIES[s].group >= Animals.REPTILE, 4);
        return sb.length() == 0 ? "no animals to speak of" : sb.toString().trim();
    }

    void group(StringBuilder sb, int b, String title, java.util.function.IntPredicate in, int show) {
        java.util.List<Integer> ss = new java.util.ArrayList<>();
        for (int s = 0; s < NS; s++) if (in.test(s) && (count(b, s) > 0 || n[b * NS + s] >= 0.1)) ss.add(s);
        if (ss.isEmpty()) return;
        ss.sort((x, y) -> Double.compare(n[b * NS + y], n[b * NS + x]));
        sb.append(title).append(": ");
        for (int i = 0; i < Math.min(show, ss.size()); i++) {
            int s = ss.get(i), c = count(b, s);
            if (i > 0) sb.append(", ");
            if (c <= 0) sb.append("signs of ").append(SPECIES[s].many);
            else sb.append(c >= 100 ? String.format("~%,d", c) : Integer.toString(c)).append(' ').append(c == 1 ? SPECIES[s].one : SPECIES[s].many);
        }
        if (ss.size() > show) sb.append(" and ").append(ss.size() - show).append(" more kinds");
        sb.append(". ");
    }

    /** The kept animals and the hangers-on in the camp, from the tribe's tech year and head count. */
    public String kept() {
        int year = Research.year(w);
        StringBuilder sb = new StringBuilder();
        for (Animal a : Animals.ALL) {
            double per = a.keptIn(year) ? a.perPerson : a.withPeople > 0 && year >= a.from && year < a.until ? a.withPeople : 0;
            int c = (int) Math.round(per * w.popCount);
            if (c <= 0) continue;
            sb.append(sb.length() == 0 ? "" : ", ").append(c >= 100 ? String.format("~%,d", c) : Integer.toString(c)).append(' ')
              .append(c == 1 ? a.one : a.many);
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }

    /** A species that lives in place b, picked at random (big animals far more noticeable), or -1. */
    public int pick(int b, Rng r) {
        int[] wt = new int[NS];
        int tot = 0;
        for (int s = 0; s < NS; s++) {
            int c = Math.min(30, seen(b, s));
            wt[s] = SPECIES[s].kg >= 1 ? c * 10 : c;
            tot += wt[s];
        }
        if (tot == 0) return -1;
        int k = r.below(tot);
        for (int s = 0; s < NS; s++) { k -= wt[s]; if (k < 0) return s; }
        return -1;
    }
}
