package meatbox.land;

import meatbox.build.Research;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.tech.Animals;
import meatbox.tech.Animals.Animal;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  WILDLIFE  -  words about the animals of each place, for the text browser.
 * =============================================================================
 *  The numbers live in the sim (land/Game, w.game: they breed, wander and are
 *  hunted). This class only turns them into text: the big-animal count for
 *  the places list, "4 red deer, 2 wild boar..." for a place, the kept animals
 *  of the camp, and a species to "see" for the journals. It has its own random
 *  numbers, so the world plays out the same without it.
 *
 *  Kept animals (dogs, sheep, cattle... from their domestication date) and the
 *  ones that live off people (mice, rats, sparrows) are counted in the camp,
 *  per person.
 */
public final class Wildlife {
    /** The wild species shown, in catalogue order (the same list as Game). */
    public static final Animal[] SPECIES = Game.SPECIES;
    public static final int NS = Game.NS;

    public final World w;
    public final Rng rng;

    /** Words about the wild animals of world w; its own RNG, so looking never moves the sim's. */
    public Wildlife(World w) {
        this.w = w;
        this.rng = new Rng(0xA11A1L ^ w.day);
    }

    /** Kept for the journal's daily call; the sim moves the animals now (Game.month). */
    public void tick() { }

    /** Animals of species s in place b (game is stored in 1/H of a head). */
    double v(int b, int s) { return w.game[b * NS + s] / (double) Game.H; }

    /** Whole animals of species s in place b. */
    public int count(int b, int s) { return (int) Math.round(v(b, s)); }
    /** For sightings: a rare roamer counts as 1 when its signs are about. */
    public int seen(int b, int s) { int c = count(b, s); return c > 0 ? c : v(b, s) >= 0.1 ? 1 : 0; }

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

    /**
     * Appends one line of the place's species that pass `in`, most numerous first, at most `show` of them.
     */
    void group(StringBuilder sb, int b, String title, java.util.function.IntPredicate in, int show) {
        java.util.List<Integer> ss = new java.util.ArrayList<>();
        for (int s = 0; s < NS; s++) if (in.test(s) && (count(b, s) > 0 || v(b, s) >= 0.1)) ss.add(s);
        if (ss.isEmpty()) return;
        ss.sort((x, y) -> Double.compare(v(b, y), v(b, x)));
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
            int c;
            if (w.herd[a.id] >= 100) c = w.herd[a.id] / 100;                        // herds (Farming)
            else {                                                                   // dogs, cats, mice: per person
                double per = a.keptIn(year) && a.diet == Animals.CARNIVORE ? a.perPerson
                        : a.withPeople > 0 && year >= a.from && year < a.until ? a.withPeople : 0;
                c = (int) Math.round(per * w.popCount);
            }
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
