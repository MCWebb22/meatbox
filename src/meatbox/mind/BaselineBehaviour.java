package meatbox.mind;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.land.Food;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;
import static meatbox.illness.Afflictions.*;

/**
 * =============================================================================
 *  BASELINE BEHAVIOUR  -  the old v0.2 "no mind" rules, kept for comparison.
 * =============================================================================
 *  Only used with  -Dmeatbox.mind=off . Then each day a person:
 *    1. chops a tree next to them (if wood is short and they can), or
 *    2. gathers food where they stand (if the store is short), then
 *    3. takes one step: toddlers follow mother, foragers step toward food half
 *       the time, everyone else wanders at random.
 *  Compare a run with this against a normal run to see what the mind adds.
 */
public final class BaselineBehaviour {
    private BaselineBehaviour() {}

    /** The v0.2 behaviour without a mind, kept as a baseline (-Dmeatbox.mind=off). */
    public static void act(World w, int p, int years) {
        if (w.bed[p]) return;                                  // bedridden: stays put
        int c = w.cap[p];
        if (chop(w, p, years, c)) return;                      // a chopping day: no walk
        boolean foraging = forage(w, p, years, c);
        walk(w, p, years, c, foraging);
    }

    /** 1. Chop a tree next to them, if wood is needed and they can. Returns true if they chopped. */
    static boolean chop(World w, int p, int years, int c) {
        final Rng rng = w.rng;
        if (years < CHOP_AGE
                || w.wood >= w.popCount * WOOD_TARGET          // wood actually needed
                || w.blood[p * BLOOD_N + B_PAIN] >= PAIN_WORK  // not in too much pain
                || (c & (1 << EYES)) == 0                      // can see the tree
                || (c & ARMS) == 0) return false;              // has a usable arm
        if (rng.next32() >= CHOP_P32) return false;
        if ((c & ARMS) != ARMS && (rng.next32() & 1) == 0) return false;   // one arm: half as often
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        for (int d = 0; d < 8; d++) {
            int nx = px + DIR_DX[d], ny = py + DIR_DY[d];
            if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
            if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
            int i = ny * MAP_W + nx;
            if (w.map[i] == T_TREE) {
                if (rng.next32() < CLEAR_P32) { w.map[i] = T_STUMP; w.treesMoved = true; }   // stand used up
                w.wood += CHOP_YIELD;
                w.health.rollTrigger(p, CHOP, false, years);   // axe accidents
                return true;
            }
        }
        return false;
    }

    /** 2. Gather food where they stand, only while the store is below target. Returns true if they did. */
    static boolean forage(World w, int p, int years, int c) {
        if (years < GATHER_AGE
                || w.food >= (long) w.popCount * RATION * STORE_DAYS
                || w.blood[p * BLOOD_N + B_PAIN] >= PAIN_WORK
                || (c & ARMS) == 0) return false;
        Food.forageAct(w, p, years, c);
        return true;
    }

    /** 3. One step: toddlers follow mother, foragers head for food half the time, the rest wander. */
    static void walk(World w, int p, int years, int c, boolean foraging) {
        final Rng rng = w.rng;
        int m = w.mother[p];
        if (years < FOLLOW_AGE && m != NOBODY && w.alive[m]) { // toddlers stay with mother
            w.x[p] = w.x[m];
            w.y[p] = w.y[m];
            return;
        }
        int legs = Integer.bitCount(c & LEGS);
        if (legs < 2) {                                        // 1 leg: 1/2 days. 0: crawl 1/4
            long r = rng.next32();
            if ((r & (legs == 1 ? 1 : 3)) != 0) return;
        }
        // foragers head for food half the time; otherwise (or if nothing is better) wander
        if (!(foraging && (rng.next32() & 1) == 0 && Food.stepToFood(w, p))) {
            int dx = rng.below(3) - 1;
            int dy = rng.below(3) - 1;
            int nx = (w.x[p] & 0xFF) + dx, ny = (w.y[p] & 0xFF) + dy;
            if (Integer.compareUnsigned(nx, MAP_W) < 0) w.x[p] = (byte) nx;
            if (Integer.compareUnsigned(ny, MAP_H) < 0) w.y[p] = (byte) ny;
        }
        w.health.rollTrigger(p, WALK, false, years);           // trips and falls
    }
}
