package meatbox.land;

import meatbox.build.Settlement;
import meatbox.core.World;
import meatbox.tech.Animals;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  HAZARDS  -  how exposed a person is today to the accidents of their work.
 * =============================================================================
 *  The risk channels in illness/Risk ask these, so an accident happens where
 *  the work is (Gurven & Kaplan 2007; Hill & Hurtado 1996: forager accidents
 *  come from hunting, climbing, rivers, snakes and big cats, and hearths):
 *
 *    outdoors     yesterday's goal: foraging, hunting, chopping, fetching water,
 *                 gathering, farming, exploring (or following a mother who
 *                 does) is a day out; anything else is mostly at camp
 *    deepWater    drowning: at or beside a river or lake, most of all when
 *                 fetching water or cutting reeds there, more on winter ice
 *    snakes       vipers bite in warm weather, out in the grass: none below
 *                 10 C, so a glacial climate has few
 *    predators    wolves, bears, cave lions in the place they stand
 *                 (w.predators, counted monthly by Game)
 *    hearth       cooking always, heating in the cold: more fire, more burns
 *    livestock    big herd animals per person (kicks, gorings, crushing)
 *    steep        hillside and crag: worse falls
 *
 *  All are 0..10000. No random numbers.
 */
public final class Hazards {
    private Hazards() {}

    /** Is this goal a job done out in the land (where the outdoor hazards are)? */
    static boolean out(int goal) {
        return goal == G_FORAGE || goal == G_HUNT || goal == G_CHOP || goal == G_WATER || goal == G_GATHER
            || goal == G_FARM || goal == G_EXPLORE;
    }

    /** p's goal today (Mind's M_GOAL). */
    static int goal(World w, int p) { return w.mind[p * MIND_N + M_GOAL]; }

    /** 0..10000: how much of the day p spends out in the land. */
    public static int outdoors(World w, int p) {
        if (w.bed[p]) return 0;
        int g = goal(w, p);
        if (g == G_FOLLOW) { int m = w.livingMother(p); if (m != NOBODY) g = goal(w, m); }
        return out(g) ? HP_MAX : 2500;
    }

    /** The map tile p stands on. */
    static int tile(World w, int p) { return (w.y[p] & 0xFF) * MAP_W + (w.x[p] & 0xFF); }

    /** At (2) or beside (1) open water, or not (0). */
    static int byWater(World w, int p) {
        int x = w.x[p] & 0xFF, y = w.y[p] & 0xFF;
        if (Terrain.wet(w, y * MAP_W + x)) return 2;
        for (int k = 0; k < 8; k++) {
            int nx = x + DIR_DX[k], ny = y + DIR_DY[k];
            if (Integer.compareUnsigned(nx, MAP_W) >= 0 || Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
            if (Terrain.wet(w, ny * MAP_W + nx)) return 1;
        }
        return 0;
    }

    /**
     * Drowning risk for p today, scaled from E_DEEP_WATER: at or beside open water, more for water carriers.
     */
    public static int deepWater(World w, int p) {
        long base = ENV[E_DEEP_WATER];
        if (base == 0 || w.bed[p]) return 0;
        int near = byWater(w, p), g = goal(w, p);
        long m = near == 0 ? 25 : (g == G_WATER || g == G_GATHER) ? 400 : near == 2 ? 300 : 200;   // % [guess]
        if (near > 0 && w.outT < 0) m = m * 3 / 2;                                                // thin ice
        return (int) Math.min(HP_MAX, base * m / 100);
    }

    /** Snakebite risk for p today: vipers are out above ~10 C, and only for people out in the land. */
    public static int snakes(World w, int p) {
        long base = ENV[E_SNAKES];
        if (base == 0) return 0;
        long warm = Math.max(0, Math.min(1500, w.outT - 1000));                // vipers: active above ~10 C
        return (int) Math.min(HP_MAX, base * 3 * warm / 1500 * outdoors(w, p) / HP_MAX);
    }

    /** Big-predator risk for p: the predators in p's place, by how much of the day p spends outdoors. */
    public static int predators(World w, int p) {
        return (int) ((long) w.predators[Places.ofPerson(w, p)] * Math.max(outdoors(w, p), 1000) / HP_MAX);
    }

    /** Burn risk at the hearth: grows with how cold it is and how hard the fire is burning. */
    public static int hearth(World w, int p) {
        int cold = Math.max(0, COLD_COMFORT - (w.outT + Settlement.warmth(w, p)));
        long heat = Math.min(HP_MAX, cold * 4L) * w.fireQ >>> 16;                // 25 C of cold = the fire roaring
        long fire = Math.min(HP_MAX, 3500 + heat * 65 / 100);
        return (int) (fire * (100 - Math.min(60, w.wBonus[meatbox.tech.Structures.W_SAFE])) / 100);   // a fire brigade
    }

    /** Injury risk from big livestock (100 kg and up): more head per person, more kicks and gorings. */
    public static int livestock(World w, int p) {
        if (ENV[E_LIVESTOCK] == 0 || w.popCount == 0) return 0;
        long big = 0;
        for (int a = 0; a < w.herd.length; a++) if (w.herd[a] > 0 && Animals.ALL.get(a).kg >= 100) big += w.herd[a];
        long v = big * 5000 / w.popCount;                                         // one cow, horse or pig a head = 5000
        if (goal(w, p) == G_FARM) v *= 2;
        return (int) Math.min(HP_MAX, v);
    }

    /** Fall risk from the ground p stands on: crags most, then slopes and uplands, flat ground none. */
    public static int steep(World w, int p) {
        int g = w.ground[tile(w, p)];
        return g == Terrain.G_CRAG ? HP_MAX : g == Terrain.G_SLOPE ? 6000 : g == Terrain.G_UPLAND ? 3000 : 0;
    }

    /** Monthly, from Game: each place's danger from big predators, 0..10000. */
    static void countPredators(World w) {
        for (int b = 0; b < Places.N; b++) {
            long v = 0;                                                            // weighted head x 100
            for (int s = 0; s < Game.NS; s++) {
                Animals.Animal a = Game.SPECIES[s];
                if (a.danger < Animals.DANGEROUS || a.group != Animals.MAMMAL) continue;
                if (a.diet != Animals.CARNIVORE && !(a.diet == Animals.OMNIVORE && a.danger == Animals.DEADLY)) continue;
                v += (long) w.game[b * Game.NS + s] * (a.danger == Animals.DEADLY ? 2 : 1);
            }
            double km2 = Places.BW * Places.BH * Game.KM2_PER_TILE;
            w.predators[b] = (int) Math.min(HP_MAX, v / km2 * PREDATOR_PER_KM2 / Game.H);
        }
    }
    /** Danger per weighted predator per km2 (a deadly one counts 2): 0.2 per km2 = 10000. [guess] */
    public static final int PREDATOR_PER_KM2 = 50000;
}
