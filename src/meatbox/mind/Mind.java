package meatbox.mind;

import meatbox.body.Health;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.land.Food;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  MIND  -  what a person decides to do today, and how they get there.
 * =============================================================================
 *  Replaces the old "chop if a tree happens to be next to you, else take one
 *  random step". Each day, for each person who can act:
 *
 *    1. NEEDS -> URGES   three numbers 0..255, one per goal:
 *         forage  = own hunger (fat) or the tribe store running low
 *         chop    = own cold, or the wood stock under target
 *         rest    = tiredness (mind slot M_TIRED)
 *    2. CHOOSE           the highest urge wins. The goal already in hand gets a
 *                        STICKY bonus so people finish a trip. Nothing over
 *                        URGE_MIN -> idle near camp. Exhausted -> rest, always.
 *    3. ACT              walk toward the target along a distance map, then work.
 *
 *  KEY IDEA: DISTANCE MAPS INSTEAD OF SEARCHING
 *  --------------------------------------------
 *  4096 people each searching the map for the nearest bush would be 6 million
 *  tile reads a day. Instead, once a day, ONE flood fill (breadth-first search)
 *  starts from every food tile at once and writes "steps to the nearest food"
 *  into each tile. A person then just steps to any neighbour with a smaller
 *  number: 8 reads per step, however many people there are. Same for trees.
 *
 *  Health inputs (v0.3): FN_WORK scales the forage and chop urges, FN_MOBILITY
 *  the tiles walked per day, low PSY_ENERGY makes tiredness build faster, and an
 *  exhausted day adds to w.stress through Health.addStress.
 *
 *  Everything a person "thinks" lives in World.mind (16 bytes each, M_xxx).
 */
public final class Mind {
    public final World w;
    public final Rng rng;

    public final short[] distFood = new short[MAP_SIZE];   // steps to a spot worth foraging
    public final int[]   area     = new int[MAP_SIZE];     // kcal within reach (3x3) of each tile
    public int foodWorth;                                  // today's "worth walking to" level
    public final short[] distTree = new short[MAP_SIZE];   // steps to a mature tree
    public static final short FAR = Short.MAX_VALUE;

    /** Counts of how today's choices went, for the statistics. */
    public final long[] goalDays = new long[NGOALS];
    public long stepsWalked;

    public Mind(World w) { this.w = w; this.rng = w.rng; }

    /** -Dmeatbox.mind=off : the no-planning baseline, for comparison runs. */
    public static final boolean OFF = "off".equals(System.getProperty("meatbox.mind"));

    // =====================================================================================
    //  ONCE A DAY: rebuild the distance maps
    // =====================================================================================
    public void dayStart() {
        // a spot is worth walking to if a day's gathering there pays. When the
        // whole map is poor (late winter) the bar halves until somewhere qualifies.
        int top = sum3x3(w.forage, area);
        int worth = GATHER_ADULT;                       // a full day's haul within reach
        while (worth > top && worth > 64) worth >>= 1;
        foodWorth = worth;
        for (int i = 0; i < MAP_SIZE; i++) distFood[i] = area[i] >= worth && area[i] > 0 ? 0 : FAR;
        flood(distFood);
        // Trees only appear (sapling grows up) or vanish (felled) now and then, so the
        // tree map is rebuilt only on days after one did. Same numbers, far less work.
        if (w.treesMoved) {
            for (int i = 0; i < MAP_SIZE; i++) distTree[i] = w.map[i] == T_TREE ? 0 : FAR;
            flood(distTree);
            w.treesMoved = false;
        }
    }

    /**
     * out[i] = the tile plus its 8 neighbours (edges count only what is on the map).
     * Done in two passes (rows of 3, then columns of 3): 6 adds a tile instead of 9
     * bounds-checked reads. Returns the largest sum.
     */
    public final int[] rowSum = new int[MAP_SIZE];
    public int sum3x3(int[] in, int[] out) {
        for (int y = 0; y < MAP_H; y++) {
            int r = y * MAP_W;
            for (int x = 0; x < MAP_W; x++) {
                int s = in[r + x];
                if (x > 0) s += in[r + x - 1];
                if (x < MAP_W - 1) s += in[r + x + 1];
                rowSum[r + x] = s;
            }
        }
        int top = 0;
        for (int i = 0; i < MAP_SIZE; i++) {
            int s = rowSum[i];
            if (i >= MAP_W) s += rowSum[i - MAP_W];
            if (i < MAP_SIZE - MAP_W) s += rowSum[i + MAP_W];
            out[i] = s;
            if (s > top) top = s;
        }
        return top;
    }

    /**
     * Steps to the nearest 0 tile, moving in 8 directions (= max(|dx|, |dy|), the
     * "chessboard" distance, because no tile blocks walking). Tiles that start at
     * FAR and have no 0 tile anywhere stay FAR.
     *
     * Two sweeps over the map instead of a breadth-first search: top-left to
     * bottom-right taking the best of the 4 neighbours already visited, then back
     * the other way. On an open grid this gives exactly the BFS numbers
     * (Rosenfeld & Pfaltz 1966) with no queue and no random memory access.
     */
    public static void flood(short[] d) {
        for (int y = 0; y < MAP_H; y++) {                  // forward: W, NW, N, NE
            int r = y * MAP_W;
            for (int x = 0; x < MAP_W; x++) {
                int i = r + x, v = d[i];
                if (v == 0) continue;
                if (x > 0) v = Math.min(v, d[i - 1] + 1);
                if (y > 0) {
                    int up = i - MAP_W;
                    v = Math.min(v, d[up] + 1);
                    if (x > 0) v = Math.min(v, d[up - 1] + 1);
                    if (x < MAP_W - 1) v = Math.min(v, d[up + 1] + 1);
                }
                d[i] = (short) Math.min(v, FAR);
            }
        }
        for (int y = MAP_H - 1; y >= 0; y--) {             // backward: E, SE, S, SW
            int r = y * MAP_W;
            for (int x = MAP_W - 1; x >= 0; x--) {
                int i = r + x, v = d[i];
                if (v <= 1) continue;
                if (x < MAP_W - 1) v = Math.min(v, d[i + 1] + 1);
                if (y < MAP_H - 1) {
                    int dn = i + MAP_W;
                    v = Math.min(v, d[dn] + 1);
                    if (x > 0) v = Math.min(v, d[dn - 1] + 1);
                    if (x < MAP_W - 1) v = Math.min(v, d[dn + 1] + 1);
                }
                d[i] = (short) Math.min(v, FAR);
            }
        }
    }

    // =====================================================================================
    //  ONE PERSON
    // =====================================================================================

    /**
     * Person p's day: in bed or following mother, or else
     *   1 urges()    needs -> three urges (food, wood, rest)
     *   2 choose()   urges -> today's goal
     *   3 carryOut() walk toward it and do it; tiredness builds or clears
     */
    public void act(int p, int years) {
        if (OFF) { BaselineBehaviour.act(w, p, years); return; }
        final int mb = p * MIND_N;
        int tired = w.mind[mb + M_TIRED] & 0xFF;
        int goal = w.mind[mb + M_GOAL] & 0xFF;

        // ---- in bed: nothing to decide, it counts as rest ------------------------------
        if (w.bed[p]) {
            setGoal(p, G_BED, goal);
            w.mind[mb + M_TIRED] = (byte) Math.max(0, tired - REST_RECOVER);
            return;
        }

        // ---- small children go where their mother goes -----------------------------------
        int m = w.livingMother(p);
        if (years < FOLLOW_AGE && m != NOBODY) {
            w.x[p] = w.x[m];
            w.y[p] = w.y[m];
            setGoal(p, G_FOLLOW, goal);
            return;
        }

        int c = w.cap[p];
        urges(p, years, c, tired);
        int pick = choose(p, goal, tired);
        w.mind[mb + M_U_FOOD] = (byte) clamp(uFood);
        w.mind[mb + M_U_WORK] = (byte) clamp(uWork);
        w.mind[mb + M_U_REST] = (byte) clamp(uRest);
        setGoal(p, pick, goal);
        carryOut(p, years, c, pick, tired);
    }

    /** Today's urges for the person being decided (0..255, before the STICKY bonus is clamped). */
    int uFood, uWork, uRest;

    /** 1. Needs -> urges. Sets uFood, uWork, uRest. */
    void urges(int p, int years, int c, int tired) {
        boolean canChop = years >= CHOP_AGE
                && w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK
                && (c & (1 << EYES)) != 0 && (c & ARMS) != 0;
        boolean canForage = years >= GATHER_AGE
                && w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK && (c & ARMS) != 0;
        int uFood = canForage && distFood[tile(p)] != FAR ? foodUrge(p) : 0;
        int uWork = canChop && distTree[tile(p)] != FAR ? woodUrge(p) : 0;
        int uRest = tired >= SEEK_REST ? tired : 0;

        // health inputs (Health/Psych, v0.3): work capacity scales both jobs (body,
        // energy and pain in one number). Low energy has no hard cut-off: it makes
        // tiredness build faster (carryOut), so low-energy people rest more often.
        int work = w.func[p * NFN + FN_WORK];
        uFood = (int) ((long) uFood * work / HP_MAX);
        uWork = (int) ((long) uWork * work / HP_MAX);

        // temperament: some people lean toward felling, some toward gathering (+-32)
        int lean = ((w.mind[p * MIND_N + M_LEAN] & 0xFF) - 128) >> 2;
        if (uWork > 0) uWork = clamp(uWork + lean);
        if (uFood > 0) uFood = clamp(uFood - lean);
        this.uFood = uFood; this.uWork = uWork; this.uRest = uRest;
    }

    /**
     * Everyone eats from the shared store, so gathering only helps while the
     * store is under its target (STORE_DAYS). The emptier it is, the stronger
     * the urge; a person's own hunger sharpens it. 0..255.
     */
    int foodUrge(int p) {
        long perDay = Math.max(1, (long) w.popCount * RATION);
        long storeDays = w.food / perDay;
        if (storeDays >= STORE_DAYS) return 0;
        int tribe = 40 + (int) ((STORE_DAYS - storeDays) * 200 / STORE_DAYS);
        int own = FAT_OK - w.fat[p];
        return clamp(tribe + (own > 0 ? own / 32 : 0));
    }

    /** The woodpile under its target makes felling urgent, more so for someone cold. 0..255. */
    int woodUrge(int p) {
        int target = w.popCount * WOOD_TARGET;
        int shortBy = target - w.wood;
        int stock = shortBy > 0 ? shortBy * 160 / Math.max(1, target) : 0;
        int cold = WARM_OK - w.warmth[p];                          // cold makes fuel urgent
        return clamp(Math.max(stock, shortBy > 0 && cold > 0 ? cold / 16 + 80 : 0));
    }

    /** 2. Urges -> goal: rest if exhausted or resting, else a lottery between the jobs, else idle. */
    int choose(int p, int goal, int tired) {
        if (tired >= EXHAUSTED) {
            Health.addStress(w, p, EXHAUST_STRESS);                 // worn out: it tells
            return G_REST;
        }
        if (goal == G_REST && tired > REST_DONE) return G_REST;      // finish the rest
        if (goal == G_FORAGE && uFood > 0) uFood += STICKY;
        if (goal == G_CHOP && uWork > 0) uWork += STICKY;
        // Forage or chop: a weighted lottery, chance ~ urge squared. If everyone
        // simply took the biggest urge, the whole tribe would gather on one day
        // and chop on the next. The lottery splits the work in proportion to
        // how pressing each job is; STICKY then keeps each person on their job.
        int pick = G_IDLE;
        int a = uFood >= URGE_MIN ? uFood : 0, b = uWork >= URGE_MIN ? uWork : 0;
        if (a > 0 && b > 0) {
            long wa = (long) a * a, wb = (long) b * b;
            pick = (rng.next32() * (wa + wb) >>> 32) < wa ? G_FORAGE : G_CHOP;
        } else if (a > 0) pick = G_FORAGE;
        else if (b > 0) pick = G_CHOP;
        if (uRest > Math.max(a, b)) pick = G_REST;
        return pick;
    }

    /** 3. Walk toward the goal and do it, then update tiredness. */
    void carryOut(int p, int years, int c, int pick, int tired) {
        final int mb = p * MIND_N;
        int maxSteps = stepsToday(c, p);           // before the rest check: it may draw a random number
        if (pick == G_REST) {
            w.mind[mb + M_TIRED] = (byte) Math.max(0, tired - REST_RECOVER);
            return;
        }
        int steps;
        boolean worked = false;
        if (pick == G_FORAGE) {
            steps = walkDown(p, distFood, 0, maxSteps);
            if (steps <= WALK_STEPS / 2) {                             // a short walk leaves time to gather
                Food.forageAct(w, p, years, c);
                worked = true;
            }
        } else if (pick == G_CHOP) {
            steps = walkDown(p, distTree, 1, maxSteps);
            if (distTree[tile(p)] <= 1) {
                worked = true;
                if (rng.next32() < CHOP_P32
                        && ((c & ARMS) == ARMS || (rng.next32() & 1) == 0)) chop(p, years);
                if (w.wood >= w.popCount * WOOD_TARGET) {               // done: idle from tomorrow
                    w.mind[mb + M_GOAL] = (byte) G_IDLE;                // (today already counted as chopping)
                    w.mind[mb + M_GDAYS] = 0;
                }
            }
        } else steps = idleStep(p, c);
        if (steps > 0) rollWalk(p, years);

        int energy = w.psy[p * NPSY + PSY_ENERGY];
        tired += TIRED_DAY - SLEEP_RECOVER + steps * TIRED_STEP + (worked ? TIRED_WORK : 0);
        if (energy < LOW_ENERGY) tired += (LOW_ENERGY - energy) / LOW_ENERGY_DIV;   // sliding, 0..LOW/DIV
        w.mind[mb + M_TIRED] = (byte) Math.max(0, Math.min(255, tired));
        stepsWalked += steps;
    }

    public void setGoal(int p, int g, int old) {
        int mb = p * MIND_N;
        if (g != old) { w.mind[mb + M_GOAL] = (byte) g; w.mind[mb + M_GDAYS] = 0; }
        else { int d = w.mind[mb + M_GDAYS] & 0xFF; if (d < 255) w.mind[mb + M_GDAYS] = (byte) (d + 1); }
        goalDays[g]++;
    }

    public int tile(int p) { return (w.y[p] & 0xFF) * MAP_W + (w.x[p] & 0xFF); }
    public static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    /** Tiles a day with a purpose: two legs WALK_STEPS, one leg a third, none = crawl. */
    public int stepsToday(int c, int p) {
        int legs = Integer.bitCount(c & LEGS);
        if (legs == 2) return Math.max(1, WALK_STEPS * w.func[p * NFN + FN_MOBILITY] / HP_MAX);
        if (legs == 1) return Math.max(1, WALK_STEPS / 3);
        return (rng.next32() & 3) == 0 ? 1 : 0;
    }

    /** Step downhill on a distance map until at most 'stop' away. Returns tiles walked. */
    public int walkDown(int p, short[] d, int stop, int maxSteps) {
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF, n = 0;
        while (n < maxSteps) {
            int here = d[py * MAP_W + px];
            if (here <= stop || here == FAR) break;
            // first downhill neighbour, starting the look-around at a random
            // direction so people fan out instead of all taking the same path
            int pick = -1, k0 = rng.below(8);
            for (int j = 0; j < 8; j++) {
                int k = (k0 + j) & 7;
                int nx = px + DIR_DX[k], ny = py + DIR_DY[k];
                if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
                if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
                if (d[ny * MAP_W + nx] < here) { pick = k; break; }
            }
            if (pick < 0) break;
            px += DIR_DX[pick]; py += DIR_DY[pick];
            n++;
        }
        w.x[p] = (byte) px; w.y[p] = (byte) py;
        return n;
    }

    /** Fell a mature tree on or next to the person. */
    public void chop(int p, int years) {
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        for (int k = -1; k < 8; k++) {
            int nx = px + (k < 0 ? 0 : DIR_DX[k]), ny = py + (k < 0 ? 0 : DIR_DY[k]);
            if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
            if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
            int i = ny * MAP_W + nx;
            if (w.map[i] == T_TREE) {
                if (rng.next32() < CLEAR_P32) { w.map[i] = T_STUMP; w.treesMoved = true; }   // stand used up
                w.wood += CHOP_YIELD;
                w.health.rollTrigger(p, Afflictions.CHOP, false, years);   // axe accidents
                return;
            }
        }
    }

    /** Nothing pressing: a random step, drifting back toward camp if far from it. */
    public int idleStep(int p, int c) {
        int legs = Integer.bitCount(c & LEGS);
        if (legs < 2 && (rng.next32() & (legs == 1 ? 1 : 3)) != 0) return 0;
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        int dx, dy;
        if (Math.max(Math.abs(px - HOME_X), Math.abs(py - HOME_Y)) > HOME_R) {
            dx = Integer.signum(HOME_X - px);
            dy = Integer.signum(HOME_Y - py);
        } else {
            dx = rng.below(3) - 1;
            dy = rng.below(3) - 1;
        }
        int nx = px + dx, ny = py + dy;
        if (Integer.compareUnsigned(nx, MAP_W) < 0) w.x[p] = (byte) nx;
        if (Integer.compareUnsigned(ny, MAP_H) < 0) w.y[p] = (byte) ny;
        return (dx | dy) != 0 ? 1 : 0;
    }

    /** Trips and falls: rates are per person-YEAR, so one roll per day spent walking. */
    public void rollWalk(int p, int years) { w.health.rollTrigger(p, Afflictions.WALK, false, years); }
}
