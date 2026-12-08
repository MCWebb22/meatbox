package meatbox.land;

import meatbox.build.Gathering;
import meatbox.build.Research;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.illness.CatalogueGbd;
import meatbox.tech.Animals;
import meatbox.tech.Animals.Animal;
import meatbox.tech.Items;

import static meatbox.core.Config.*;
import static meatbox.tech.Materials.*;

/**
 * =============================================================================
 *  GAME  -  the wild animals of each place, and hunting them
 * =============================================================================
 *  w.game[place * NS + s] = head of wild species s in that place, in hundredths.
 *
 *  Once a month (month()):
 *    every count moves toward what the place can carry (logistic growth at the
 *    species' r), some animals wander to the next place (more when crowded),
 *    a lone newcomer drifts in from outside where the place could hold some.
 *    Capacity (capacity()): head per km2 of forest, open land and water from the
 *    catalogue (tech/Animals), times how much wild food stands there (0.5x ..
 *    1.5x), minus what shy species avoid near people. A species only lives here
 *    between its catalogue years, by the tribe's tech year (no mammoths after
 *    12,000 BCE).
 *
 *  A hunter's day (hunt()): one draw for success, which grows with the
 *  tribe's hunting gear and with how much game the place holds; one draw for
 *  the quarry, weighted by head x kg (big game is worth the walk). Small
 *  animals come several to a day. The meat goes into the store, the hide and
 *  bone into the stocks. Dangerous and deadly animals can hurt the hunter
 *  ("Animal attack").
 *
 *  No random numbers in month(); hunt() draws from w.rng (it changes the world).
 *  ui/Wildlife only shows these numbers.
 */
public final class Game {
    private Game() {}

    /** The wild species that live on this map, in catalogue order. */
    public static final Animal[] SPECIES = Animals.ALL.stream()
            .filter(a -> a.wild() && !a.mountain && a.withPeople == 0).toArray(Animal[]::new);
    public static final int NS = SPECIES.length;
    public static final double KM2_PER_TILE = 0.25;
    public static final int H = 100;                       // w.game is in hundredths of a head

    /** Is species s hunted with spears and bows (mammals and birds of HUNT_MIN_KG and up)? */
    public static boolean quarry(int s) {
        Animal a = SPECIES[s];
        return (a.group == Animals.MAMMAL || a.group == Animals.BIRD) && a.kg >= HUNT_MIN_KG && a.diet != Animals.CARNIVORE;
    }

    // =====================================================================================
    //  START AND EACH MONTH
    // =====================================================================================
    /** At the start: 80 % of what each place can carry. */
    public static void start(World w) {
        for (int b = 0; b < Places.N; b++)
            for (int s = 0; s < NS; s++) w.game[b * NS + s] = (int) (capacity(w, b, s, 0) * H * 0.8);
        w.gameMonth = w.day / 30;
    }

    /** What place b can carry of species s (head), given how many people are there. */
    public static double capacity(World w, int b, int s, int people) {
        Animal a = SPECIES[s];
        if (!a.presentIn(Research.calendar(w))) return 0;   // the wild lives by the date, not by know-how
        int[] t = Places.tiles(w, b);
        double forest = t[T_TREE] + 0.5 * t[T_YOUNG] + 0.5 * t[T_ORCHARD];
        double open = t[T_GRASS] + t[T_STUMP] + t[T_SEED] + 0.5 * t[T_SAPLING] + 0.5 * t[T_YOUNG] + 0.5 * t[T_ORCHARD];
        double water = t[T_WATER];
        double k = (a.forest * forest + a.open * open + a.water * water) * KM2_PER_TILE;
        long full = (long) Places.BW * Places.BH * FORAGE_YIELD[T_TREE];
        double food = full == 0 ? 1 : Math.min(1.5, 0.5 + Places.forage(w, b) / (double) full);
        k *= food;
        if (a.shy > 0) k = Math.max(0, k - people * a.shy * 0.2);
        return k;
    }

    /** Once a day: does the month's work on the first day of each 30. */
    public static void day(World w) {
        if (w.day / 30 == w.gameMonth) return;
        w.gameMonth = w.day / 30;
        month(w);
    }

    static void month(World w) {
        int[] people = new int[Places.N];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) people[Places.ofPerson(w, p)]++;
        int[] move = new int[w.game.length];
        for (int b = 0; b < Places.N; b++) {
            int[] nb = Places.neighbours(b);
            for (int s = 0; s < NS; s++) {
                int i = b * NS + s;
                double k = capacity(w, b, s, people[b]) * H;
                double v = w.game[i], r = SPECIES[s].r / 12;
                if (k >= H && v < 20) v += 10;                              // a newcomer drifts in from outside
                v += k <= 0 ? -v * 0.3 : r * v * (1 - v / k);
                int out = (int) (v * (k > 0 && v > k ? 0.15 : 0.03));       // wander off, more when crowded
                v -= out;
                for (int j : nb) move[j * NS + s] += out / nb.length;
                w.game[i] = (int) Math.max(0, v);
            }
        }
        for (int i = 0; i < move.length; i++) w.game[i] += move[i];
    }

    // =====================================================================================
    //  HUNTING
    // =====================================================================================
    /** Kilograms of quarry in place b (for the hunting urge and the success chance). */
    public static long quarryKg(World w, int b) {
        long kg = 0;
        for (int s = 0; s < NS; s++) if (quarry(s)) kg += (long) (w.game[b * NS + s] * SPECIES[s].kg) / H;
        return kg;
    }

    /** One day's hunt by p in the place they stand in. Returns kcal brought in (0 = nothing caught). */
    public static int hunt(World w, int p, int years) {
        int b = Places.ofPerson(w, p);
        long kg = quarryKg(w, b);
        // success: gear (kit effect, 100 = stone-tipped spears) x how thick the game is
        long dense = Math.min(HP_MAX, kg * HP_MAX / HUNT_FULL_KG);
        long chance32 = 4294967296L / 100 * HUNT_PCT * w.kitEff[Items.K_HUNT] / 100 * dense / HP_MAX;
        chance32 = chance32 * w.func[p * meatbox.core.World.NFN + meatbox.core.World.FN_MOBILITY] / HP_MAX;
        w.hunts++;
        if (w.rng.next32() >= chance32 || kg == 0) return 0;
        // the quarry: weighted by head x kg
        long r = w.rng.next32() * kg >>> 32;
        int s = -1;
        for (int i = 0; i < NS; i++) {
            if (!quarry(i)) continue;
            r -= (long) (w.game[b * NS + i] * SPECIES[i].kg) / H;
            if (r < 0) { s = i; break; }
        }
        if (s < 0) return 0;
        Animal a = SPECIES[s];
        int heads = (int) Math.max(1, Math.min(w.game[b * NS + s] / H, Math.round(HUNT_SMALL_KG / a.kg)));
        w.game[b * NS + s] -= heads * H;
        int kcal = (int) (a.kg * heads * MEAT_PCT / 100 * KCAL_PER_KG);
        w.food += kcal;
        meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_GAME, kcal);
        w.gathered += kcal;
        meatbox.household.Hearths.meat(w, p, kcal);           // shared out to the band's hearths
        w.hunted++;
        w.huntedKg += (long) (a.kg * heads);
        if (a.kg >= HIDE_MIN_KG) w.mat[S_HIDE] = Math.min(Gathering.stockCap(w) + w.needMat[S_HIDE], w.mat[S_HIDE] + heads);
        w.mat[S_BONE] = Math.min(Gathering.stockCap(w) + w.needMat[S_BONE], w.mat[S_BONE] + (int) (a.kg * heads / BONE_KG));
        w.lastKill[p] = (short) s;
        w.killDay[p] = w.day;
        // the danger of the kill
        int hurtPct = a.danger == Animals.DEADLY ? HURT_DEADLY_PCT : a.danger == Animals.DANGEROUS ? HURT_DANGEROUS_PCT : 0;
        if (hurtPct > 0 && w.rng.below(1000) < hurtPct * 10) {
            if (w.health.giveAff(p, CatalogueGbd.ANIMAL.id, Afflictions.SAME, -1)) {
                w.huntInjuries++;
                w.log(w.personName(p) + " was hurt by a " + a.one);
            }
        }
        return kcal;
    }

    /** Head of species s in place b (whole animals). */
    public static int count(World w, int b, int s) { return w.game[b * NS + s] / H; }
}
