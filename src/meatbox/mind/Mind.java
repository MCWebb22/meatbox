package meatbox.mind;

import meatbox.body.Health;
import meatbox.build.Crafting;
import meatbox.build.Gathering;
import meatbox.build.Settlement;
import meatbox.build.Water;
import meatbox.tech.Items;
import meatbox.tech.Materials;
import meatbox.tech.Structures;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.land.Food;
import meatbox.land.Farming;
import meatbox.land.Game;
import meatbox.land.Places;
import meatbox.people.Personality;
import meatbox.people.Types;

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
 *    1. NEEDS -> URGES   numbers 0..255, one per goal:
 *         water   = the camp's water store under WATER_STORE_DAYS, own thirst
 *         forage  = own hunger (fat) or the tribe store running low
 *         chop    = own cold, the wood stock under target, timber for projects
 *         build   = homeless people, a workplace going up, repairs (Settlement)
 *         craft   = kit short or out of date, materials in hand (Crafting)
 *         gather  = a project or craft short of stone, fibre, clay or ore
 *         trade   = they hold a job at a workplace
 *         rest    = tiredness (mind slot M_TIRED)
 *    2. CHOOSE           NEEDS IN ORDER: water, then food, then shelter. Shelter
 *                        jobs (chop, build, craft, gather, trade) only come up
 *                        once the camp has a day of water and a month of food;
 *                        a fire running short lets chopping in early. Among the
 *                        jobs that are open, a lottery weighted by urge squared
 *                        (x4 for water, x2 for food). The goal already in hand
 *                        gets a STICKY bonus. Nothing over URGE_MIN -> idle near
 *                        camp. Exhausted -> rest, always.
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
 *  Personality (v0.5, people/Personality + Needs): each type leans toward some
 *  jobs (Types goal %), pushes on longer or shorter before resting, sticks to a
 *  job more or less, and weighs the tribe's store against its own hunger
 *  differently. Personal needs (company, quiet, novelty, achievement) add two
 *  pastimes, socialise and explore. They only fill a free day (nothing to do,
 *  no need to rest, water and food met), so they never take a day from work:
 *  an early version that let them compete with jobs halved population growth.
 *  Socialising happens about the camp, not all on one tile, because crowding
 *  everyone onto the hearth spread disease and killed children.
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
    public final short[] distWater = new short[MAP_SIZE];  // steps to the river or a well
    public static final short FAR = Short.MAX_VALUE;
    private static final int WELL = Structures.get("well").id;   // looked up once, not by name each time

    /** Counts of how today's choices went, for the statistics. */
    public final long[] goalDays = new long[NGOALS];
    public long stepsWalked;

    /** The decision maker for world w (one per world; shares its RNG). */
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
        int worth = (int) ((long) GATHER_ADULT * w.kitEff[Items.K_DIGGER] * w.kitEff[Items.K_HUNT] / 10000);   // a full day's haul (with tools) within reach
        while (worth > top && worth > 64) worth >>= 1;
        foodWorth = worth;
        for (int i = 0; i < MAP_SIZE; i++) distFood[i] = area[i] >= worth && area[i] > 0 ? 0 : FAR;
        flood(distFood);
        // Trees only appear (sapling grows up) or vanish (felled) now and then, so the
        // tree map is rebuilt only on days after one did. Same numbers, far less work.
        if (w.treesMoved) {
            for (int i = 0; i < MAP_SIZE; i++) distTree[i] = meatbox.land.Trees.cuttable(w, i) ? 0 : FAR;
            flood(distTree);
            w.treesMoved = false;
        }
        if (w.waterMoved || w.day % 30 == 1) {           // the river, plus any well (checked monthly)
            for (int i = 0; i < MAP_SIZE; i++) distWater[i] = w.map[i] == T_WATER ? 0 : FAR;
            int well = WELL;
            for (int b = 0; b < w.bHi; b++)
                if (w.bType[b] == well && w.bBuilt[b] > 0) distWater[(w.bY[b] & 0xFF) * MAP_W + (w.bX[b] & 0xFF)] = 0;
            flood(distWater);
            w.waterMoved = false;
        }
    }

    /** Tiles from the camp to the nearest water. */
    public int homeToWater() { return distWater[w.homeY * MAP_W + w.homeX]; }

    public final int[] rowSum = new int[MAP_SIZE];   // sum3x3's first pass (rows of 3), reused

    /**
     * out[i] = the tile plus its 8 neighbours (edges count only what is on the map).
     * Done in two passes (rows of 3, then columns of 3): 6 adds a tile instead of 9
     * bounds-checked reads. Returns the largest sum.
     */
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

        // ---- small children go where their mother (or whoever took them in) goes ----------
        int m = w.carerOf(p);
        if (years < FOLLOW_AGE && m != NOBODY) {
            w.x[p] = w.x[m];
            w.y[p] = w.y[m];
            setGoal(p, G_FOLLOW, goal);
            return;
        }

        // ---- nursing someone in bed (medicine/Care chose the carer this morning) -------
        int pt = w.nursing[p];
        if (pt != NOBODY && w.alive[pt] && w.nurseAllDay[p]) {
            w.x[p] = w.x[pt];
            w.y[p] = w.y[pt];
            setGoal(p, G_NURSE, goal);
            w.mind[mb + M_TIRED] = (byte) Math.min(255, tired + meatbox.medicine.Care.NURSE_TIRE);
            return;
        }

        // ---- a scholar's study day (knowledge/Scholars) --------------------------------
        boolean student = meatbox.education.University.studies(w, p);   // or a student's (education/University)
        if (student || meatbox.knowledge.Scholars.studies(w, p)) {
            walkHome(p, stepsToday(w.cap[p], p));
            if (!student) { meatbox.knowledge.Scholars.study(w, p); if (w.earnDays[p] < 999) w.earnDays[p]++; }
            setGoal(p, G_STUDY, goal);
            w.mind[mb + M_TIRED] = (byte) Math.max(0, tired - REST_RECOVER / 4);          // hard on the head, easy on the legs
            Needs.afterDay(w, p, G_STUDY, true, true, false);
            return;
        }

        int c = w.cap[p];
        Types.Type t = Personality.type(w, p);
        altruism = t.altruism() + Personality.variant(w, p).store();
        urges(p, years, c, tired, t);
        shelterUrges(p, years, c);
        personal(p, t);
        int pick = choose(p, goal, tired, t);
        w.mind[mb + M_U_FOOD] = (byte) clamp(uFood);
        w.mind[mb + M_U_WORK] = (byte) clamp(uWork);
        w.mind[mb + M_U_REST] = (byte) clamp(uRest);
        setGoal(p, pick, goal);
        carryOut(p, years, c, pick, tired);
    }

    /** Today's personality lean on every job, and the urges for the two pastimes. */
    void personal(int p, Types.Type t) {
        uWater = lean(p, t, G_WATER, uWater);
        uFood = lean(p, t, G_FORAGE, uFood);
        uHunt = lean(p, t, G_HUNT, uHunt);
        uFarm = lean(p, t, G_FARM, uFarm);
        uWork = lean(p, t, G_CHOP, uWork);
        uBuild = lean(p, t, G_BUILD, uBuild);
        uCraft = lean(p, t, G_CRAFT, uCraft);
        uGather = lean(p, t, G_GATHER, uGather);
        uTrade = lean(p, t, G_TRADE, uTrade);
        int work = w.func[p * NFN + FN_WORK];
        uSocial = (int) ((long) Needs.socialUrge(w, p, t) * Math.max(work, HP_MAX / 2) / HP_MAX);   // even the sick can talk
        uExplore = (int) ((long) Needs.exploreUrge(w, p, t) * work / HP_MAX);
        if (Integer.bitCount(w.cap[p] & LEGS) < 2) uExplore = 0;
    }

    /**
     * The urge u for a job, scaled by p's personality weight for that goal (Needs.weight); 0 and below stay put.
     */
    int lean(int p, Types.Type t, int goal, int u) { return u <= 0 ? u : Math.min(255 + STICKY, u * Needs.weight(w, p, t, goal) / 100); }

    /** Today's urges for the person being decided (0..255, before the STICKY bonus is clamped). */
    int uFood, uWork, uRest, uWater, uBuild, uCraft, uGather, uTrade, uHunt, uFarm, uSocial, uExplore;
    boolean campable;      // today's person can do camp work (age, pain, an arm)
    boolean young;         // a child under 10: forages near the camp
    int altruism = 100;    // today's person: % weight of the tribe's store in the food urge (Types)
    int gatherMat = -1;    // what a gatherer goes for today

    /** 1. Needs -> urges. Sets uFood, uWork, uRest. */
    void urges(int p, int years, int c, int tired, Types.Type t) {
        boolean canChop = years >= CHOP_AGE
                && w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK
                && (c & (1 << EYES)) != 0 && (c & ARMS) != 0;
        boolean canForage = years >= GATHER_AGE
                && w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK && (c & ARMS) != 0;
        campable = years >= CAMP_AGE && w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK && (c & ARMS) != 0;
        young = years < 10;
        int uFood = canForage && distFood[tile(p)] != FAR ? foodUrge(p) * meatbox.people.Rearing.grannyPct(w, p, years) / 100 : 0;
        int uWork = canChop && distTree[tile(p)] != FAR ? woodUrge(p) : 0;
        int restAt = SEEK_REST + t.restAt() + (Personality.turbulence(w, p) - 50) / 5;   // the driven push on
        int uRest = tired >= Math.min(EXHAUSTED - 10, restAt) ? tired : 0;
        boolean canFetch = years >= WATER_AGE && w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK
                && Integer.bitCount(c & LEGS) == 2 && distWater[tile(p)] != FAR;
        uWater = canFetch ? Water.urge(w, p) : 0;
        uWater = (int) ((long) uWater * w.func[p * NFN + FN_WORK] / HP_MAX);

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
        uHunt = huntUrge(p, years, c, uFood);
        boolean canFarm = years >= FARM_AGE && w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK && (c & ARMS) != 0;
        uFarm = canFarm ? (int) ((long) Farming.urge(w) * work / HP_MAX) : 0;
    }

    /**
     * Hunting is the other half of getting food. Its urge is a share of the food
     * urge (HUNT_SHARE_M / _F), more when hides are short, and it fades where
     * there is little game (Game.quarryKg). Needs two legs, an arm and eyes.
     */
    int huntUrge(int p, int years, int c, int food) {
        if (years < HUNT_AGE || Integer.bitCount(c & LEGS) < 2 || (c & ARMS) == 0 || (c & (1 << EYES)) == 0) return 0;
        if (distFood[tile(p)] == FAR) return 0;
        int share = w.sex[p] == SEX_M ? HUNT_SHARE_M : HUNT_SHARE_F;
        int u = food * share / 100;
        long kg = Game.quarryKg(w, Places.ofPerson(w, p));
        u = (int) (u * Math.min(HP_MAX, kg * HP_MAX / HUNT_FULL_KG) / HP_MAX);
        if (w.mat[Materials.S_HIDE] < w.needMat[Materials.S_HIDE])                // hides wanted for clothes, bags, tents
            u += (int) (100 * Math.min(HP_MAX, kg * HP_MAX / HUNT_FULL_KG) / HP_MAX);
        return clamp((int) ((long) u * w.func[p * NFN + FN_WORK] / HP_MAX));
    }

    /**
     * Everyone eats from the shared store, so gathering only helps while the
     * store is under its target (STORE_DAYS). The emptier it is, the stronger
     * the urge; a person's own hunger sharpens it. 0..255.
     */
    int foodUrge(int p) {
        long perDay = Math.max(1, (long) w.popCount * RATION);
        long storeDays = w.food / perDay;
        int tribe = storeDays >= STORE_DAYS ? 0 : (40 + (int) ((STORE_DAYS - storeDays) * 200 / STORE_DAYS)) * altruism / 100;
        int home = 0;
        if (!meatbox.household.Hearths.OFF) {                          // their own hearth's larder (household/Hearths)
            long hd = meatbox.household.Hearths.days(w, p);
            if (hd < STORE_DAYS) home = 40 + (int) ((STORE_DAYS - hd) * 200 / STORE_DAYS);
            if (home > 0 && w.sanction[p] != 0) home += 40;            // criticised for idling: they try harder
        }
        if (tribe == 0 && home == 0) return 0;
        int own = FAT_OK - w.fat[p];
        return clamp(Math.max(tribe, home) + (own > 0 ? own / 32 : 0));
    }

    /** 3rd tier: building, crafting, gathering, a trade. Sets uBuild, uCraft, uGather, uTrade. */
    void shelterUrges(int p, int years, int c) {
        int work = w.func[p * NFN + FN_WORK];
        boolean able = w.blood[p * BLOOD_N + B_PAIN] < PAIN_WORK && (c & ARMS) != 0;
        boolean adult = able && years >= BUILD_AGE;
        uBuild = adult ? (int) ((long) Settlement.urge(w) * work / HP_MAX) : 0;
        uCraft = able && years >= CRAFT_AGE && (c & (1 << EYES)) != 0 ? (int) ((long) Crafting.urge(w) * work / HP_MAX) : 0;
        gatherMat = adult ? Gathering.mostNeeded(w) : -1;
        uGather = gatherMat >= 0 && (!Gathering.atRiver(gatherMat) || distWater[tile(p)] != FAR)
                ? (int) (90L * work / HP_MAX) : 0;
        uTrade = Settlement.hasTrade(w, p) && able ? (int) (110L * work / HP_MAX) : 0;
    }

    /** The woodpile under its target makes felling urgent, more so for someone cold. 0..255. */
    static final int AUTUMN_FROM = 200, AUTUMN_TO = 330;          // [guess] mid-July .. late November

    /**
     * The urge to fetch wood: how far the woodpile is short of fuel for everyone plus timber for projects, doubled
     * in late summer and autumn, and urgent when p is cold while the pile is short.
     */
    int woodUrge(int p) {
        int target = w.popCount * meatbox.land.Climate.woodTarget(w) + w.needMat[Materials.S_WOOD];   // fuel plus timber for projects
        int shortBy = target - w.wood;
        int stock = shortBy > 0 ? shortBy * 160 / Math.max(1, target) : 0;
        int doy = w.day % 365;
        if (doy >= AUTUMN_FROM && doy < AUTUMN_TO) stock *= 2;          // late summer and autumn: lay in wood before winter
        int cold = WARM_OK - w.warmth[p];                          // cold makes fuel urgent
        return clamp(Math.max(stock, shortBy > 0 && cold > 0 ? cold / 16 + 80 : 0));
    }

    /**
     * 2. Urges -> goal: rest if exhausted or resting; else the needs in order
     * (water, food, then shelter jobs once the first two are met), shared out by
     * a lottery; else idle.
     */
    int choose(int p, int goal, int tired, Types.Type t) {
        final int mb = p * MIND_N;
        int grip = (w.mind[mb + M_GRIP] & 0xFF) > 0 ? Needs.WHY_GRIP : 0;
        if (tired >= EXHAUSTED) {
            Health.addStress(w, p, EXHAUST_STRESS);                 // worn out: it tells
            w.mind[mb + M_WHY] = (byte) (Needs.WHY_EXHAUSTED | grip);
            return G_REST;
        }
        if (goal == G_REST && tired > REST_DONE) { w.mind[mb + M_WHY] = (byte) (Needs.WHY_TIRED | grip); return G_REST; }   // finish the rest
        // the job in hand gets a bonus, so people finish what they started: more for
        // Judging types (ISTJ 160 %), less for Prospecting ones, less again if Turbulent
        int STICKY = meatbox.core.Config.STICKY * t.sticky() / 100 * (100 - (Personality.turbulence(w, p) - 50) * 3 / 10) / 100;
        switch (goal) {
            case G_WATER -> { if (uWater > 0) uWater += STICKY; }
            case G_FORAGE -> { if (uFood > 0) uFood += STICKY; }
            case G_HUNT -> { if (uHunt > 0) uHunt += STICKY; }
            case G_FARM -> { if (uFarm > 0) uFarm += STICKY; }
            case G_CHOP -> { if (uWork > 0) uWork += STICKY; }
            case G_BUILD -> { if (uBuild > 0) uBuild += STICKY; }
            case G_CRAFT -> { if (uCraft > 0) uCraft += STICKY; }
            case G_GATHER -> { if (uGather > 0) uGather += STICKY; }
            case G_TRADE -> { if (uTrade > 0) uTrade += STICKY; }
            case G_SOCIAL -> { if (uSocial > 0) uSocial += STICKY / 2; }
            case G_EXPLORE -> { if (uExplore > 0) uExplore += STICKY / 2; }
            default -> { }
        }
        // NEEDS IN ORDER. Water and food are always open; shelter jobs wait until
        // the camp has WATER_MET_DAYS of water and FOOD_MET_DAYS of food. If the
        // fire ran short, fuel counts as a survival need and chopping opens early.
        // "Met" also counts a store that is as full as the vessels allow, and if the
        // vessels themselves are too few for a day's water, making them is a water job.
        long perDay = Math.max(1, (long) w.popCount * RATION);
        boolean waterMet = Water.piped(w) || Water.storeDays(w) >= WATER_MET_DAYS || w.water * 10 >= w.waterCap * 9;
        boolean foodMet = w.food / perDay >= FOOD_MET_DAYS;
        boolean shelter = waterMet && foodMet;
        boolean freezing = w.fireQ < 65536;
        boolean vessels = w.craftItem >= 0 && Items.ALL.get(w.craftItem).kit == Items.K_VESSEL
                && w.waterCap < (long) w.popCount * 2400 * WATER_STORE_DAYS;
        n = 0;
        offer(G_WATER, uWater, TIER_WATER);
        offer(G_FORAGE, uFood, TIER_FOOD);
        offer(G_HUNT, uHunt, TIER_FOOD);
        offer(G_FARM, uFarm, TIER_FOOD);
        if (shelter || freezing) offer(G_CHOP, uWork, 1);
        if (!shelter && vessels) offer(G_CRAFT, uCraft, TIER_FOOD);
        if (shelter) {
            offer(G_BUILD, uBuild, 1);
            offer(G_CRAFT, uCraft, 1);
            offer(G_GATHER, uGather, 1);
            offer(G_TRADE, uTrade, 1);
        }
        int pick = G_IDLE, top = 0;
        if (n == 1) pick = cand[0];
        else if (n > 1) {
            long total = 0;
            for (int i = 0; i < n; i++) total += weight[i];
            long r = rng.next32() * total >>> 32;
            for (int i = 0; i < n; i++) { r -= weight[i]; if (r < 0) { pick = cand[i]; break; } }
        }
        for (int i = 0; i < n; i++) top = Math.max(top, urgeOf[i]);
        if (uRest > top) pick = G_REST;
        // PASTIMES fill free days only: when nothing needs doing (no job urge, no
        // rest), a person who misses company spends the day with the others, one
        // who wants something new goes exploring. They never take a day from work.
        if (pick == G_IDLE && shelter) {
            if (uSocial >= PASTIME_MIN && uSocial >= uExplore) pick = G_SOCIAL;
            else if (uExplore >= PASTIME_MIN) pick = G_EXPLORE;
        }
        // CAMP WORK: a day with nothing pressing is not a day of nothing. Foragers
        // spend hours a day cracking nuts, pounding and cooking, drying meat,
        // mending, minding children [src~ Hawkes 1997; Kramer 2005; Marlowe 2010].
        // Children under 10 play on half of those days [src~ Hadza and !Kung children play most of the day: Konner 2005].
        if (pick == G_IDLE && campable) pick = young && ((p + w.day) & 1) == 0 ? G_SOCIAL : G_CAMP;
        w.mind[mb + M_WHY] = (byte) (why(p, t, pick, goal, shelter, freezing) | grip);
        return pick;
    }

    /** The main reason for today's pick, for the thought log (Needs.WHY_*). */
    int why(int p, Types.Type t, int pick, int old, boolean shelter, boolean freezing) {
        int leanFlag = Needs.col(pick) >= 0 && t.goal()[Needs.col(pick)] >= 115 ? Needs.WHY_LEAN : 0;
        int mb = p * MIND_N;
        int r;
        if (pick == old && pick != G_IDLE && pick != G_REST && pick != G_SOCIAL && pick != G_EXPLORE) r = Needs.WHY_STICK;
        else r = switch (pick) {
            case G_WATER -> Needs.WHY_WATER;
            case G_FORAGE, G_HUNT, G_FARM -> Needs.WHY_FOOD;
            case G_CHOP -> freezing || w.warmth[p] < WARM_OK ? Needs.WHY_COLD : Needs.WHY_WOOD;
            case G_CRAFT -> !shelter ? Needs.WHY_WATER : (w.mind[mb + M_ACHIEVE] & 0xFF) > 120 ? Needs.WHY_ACHIEVE : Needs.WHY_PROJECT;   // vessels for water
            case G_BUILD, G_GATHER, G_TRADE -> (w.mind[mb + M_ACHIEVE] & 0xFF) > 120 ? Needs.WHY_ACHIEVE : Needs.WHY_PROJECT;
            case G_SOCIAL -> Needs.WHY_LONELY;
            case G_EXPLORE -> Needs.WHY_RESTLESS;
            case G_REST -> Needs.WHY_TIRED;
            case G_CAMP -> Needs.WHY_IDLE;
            default -> (w.mind[mb + M_QUIET] & 0xFF) > 150 ? Needs.WHY_QUIET : Needs.WHY_IDLE;
        };
        return r | leanFlag;
    }

    /** The jobs open today: goal, urge, lottery weight. */
    final int[] cand = new int[NGOALS], urgeOf = new int[NGOALS];
    final long[] weight = new long[NGOALS];
    int n;
    /**
     * Adds a goal to today's lottery: weight urge squared x tier (water and food tiers outweigh the rest).
     * Urges below URGE_MIN are not offered.
     */
    void offer(int goal, int urge, int tier) {
        if (urge < URGE_MIN) return;
        cand[n] = goal; urgeOf[n] = urge; weight[n] = (long) urge * urge * tier;
        n++;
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
            steps = walkDown(p, distFood, 0, young ? Math.min(maxSteps, WALK_STEPS / 4) : maxSteps);   // children stay near camp [src~ Hawkes 1995]
            if (steps <= WALK_STEPS / 2) {                             // a short walk leaves time to gather
                Food.forageAct(w, p, years, c);
                w.health.rollTrigger(p, Afflictions.FORAGE, false, years);   // climbing for honey and fruit
                worked = true;
            }
        } else if (pick == G_FARM) {
            steps = walkHome(p, maxSteps);                              // the fields and pens are by the camp
            if (atHome(p)) { Farming.work(w, w.func[p * NFN + FN_WORK]); worked = true; }
        } else if (pick == G_HUNT) {
            steps = walkDown(p, distFood, 0, maxSteps);                // game feeds where wild food grows
            if (steps <= WALK_STEPS / 2) {
                Game.hunt(w, p, years);
                w.health.rollTrigger(p, Afflictions.HUNT, false, years);     // falls and wounds of the chase
                worked = true;
            }
        } else if (pick == G_CHOP) {
            steps = walkDown(p, distTree, 1, maxSteps);
            if (distTree[tile(p)] <= 1) {
                worked = true;
                if (rng.next32() < CHOP_P32
                        && ((c & ARMS) == ARMS || (rng.next32() & 1) == 0)) chop(p, years);
                if (w.wood >= w.popCount * meatbox.land.Climate.woodTarget(w)) {               // done: idle from tomorrow
                    w.mind[mb + M_GOAL] = (byte) G_IDLE;                // (today already counted as chopping)
                    w.mind[mb + M_GDAYS] = 0;
                }
            }
        } else if (pick == G_WATER) {
            steps = walkDown(p, distWater, 1, maxSteps);
            if (distWater[tile(p)] <= 1) {
                Water.fetch(w, p, Math.max(1, homeToWater()), maxSteps - steps);
                worked = true;
            }
        } else if (pick == G_BUILD || pick == G_CRAFT || pick == G_TRADE) {
            steps = walkHome(p, maxSteps);
            if (atHome(p)) {
                int work = w.func[p * NFN + FN_WORK];
                if (pick == G_BUILD) Settlement.work(w, work);
                else if (pick == G_CRAFT) Crafting.work(w, work);
                worked = true;                                       // a trade's day: the workplace counts it (Settlement.bonus)
            }
        } else if (pick == G_GATHER) {
            if (gatherMat >= 0 && Gathering.atRiver(gatherMat)) steps = walkDown(p, distWater, 1, maxSteps);
            else steps = 0;
            boolean there = gatherMat >= 0 && (Gathering.atRiver(gatherMat) ? distWater[tile(p)] <= 1
                          : w.map[tile(p)] != T_WATER);            // fibre: nettle, grass, lime and willow bast, in wood or open
            if (there) {
                Gathering.gather(w, gatherMat, w.func[p * NFN + FN_WORK]);
                w.health.rollTrigger(p, Afflictions.FORAGE, false, years);
                worked = true;
            }
            else if (gatherMat >= 0 && !Gathering.atRiver(gatherMat)) steps = idleStep(p, c);
        } else if (pick == G_CAMP) {
            steps = idleStep(p, c);                                     // about the camp, drifting back if far (as an idle day moves)
            w.campWork++;                                               // processing and mending (Food.openStore: the store keeps longer)
            Food.campGather(w, p);                                      // greens and roots picked on the way
        } else if (pick == G_SOCIAL) {
            steps = idleStep(p, c);                                     // visiting about the camp (not all on one tile: crowds spread disease)
        } else if (pick == G_EXPLORE) {
            steps = explore(p, c, maxSteps);
        } else steps = idleStep(p, c);
        if (steps > 0) rollWalk(p, years);

        if (worked) {                                                  // for shirkers (society/Repute) and the labourer's share (household/Estate)
            if (w.workDays[p] < 999) w.workDays[p]++;
            if (w.earnDays[p] < 999) w.earnDays[p]++;
            if (pick == G_FARM && w.farmDays[p] < 30000) w.farmDays[p]++;
        }
        int energy = w.psy[p * NPSY + PSY_ENERGY];
        tired += TIRED_DAY - SLEEP_RECOVER + steps * TIRED_STEP + (worked ? TIRED_WORK : 0);
        if (pick == G_SOCIAL && !Personality.OFF) tired += (128 - Personality.eff(w, p, Personality.AX_E)) / 12;   // company tires introverts, lifts extraverts
        Needs.afterDay(w, p, pick, worked, atHome(p), (w.mind[mb + M_GDAYS] & 0xFF) == 0);   // GDAYS 0: a new goal today
        if (energy < LOW_ENERGY) tired += (LOW_ENERGY - energy) / LOW_ENERGY_DIV;   // sliding, 0..LOW/DIV
        w.mind[mb + M_TIRED] = (byte) Math.max(0, Math.min(255, tired));
        stepsWalked += steps;
    }

    /**
     * Sets p's goal and counts days on the same goal (for stickiness and boredom); tallies the day for the stats.
     */
    public void setGoal(int p, int g, int old) {
        int mb = p * MIND_N;
        if (g != old) { w.mind[mb + M_GOAL] = (byte) g; w.mind[mb + M_GDAYS] = 0; }
        else { int d = w.mind[mb + M_GDAYS] & 0xFF; if (d < 255) w.mind[mb + M_GDAYS] = (byte) (d + 1); }
        goalDays[g]++;
        meatbox.play.Play.today(w, p, g);
    }

    /** The map tile p stands on. */
    public int tile(int p) { return (w.y[p] & 0xFF) * MAP_W + (w.x[p] & 0xFF); }
    /** Clamps v to an urge's 0..255. */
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
            if (meatbox.land.Trees.cuttable(w, i)) {
                int haul = CHOP_YIELD * w.kitEff[Items.K_AXE] / 100 * (100 + w.wBonus[Structures.W_CHOP]) / 100;   // better axes, more wood
                haul = Math.max(1, haul * meatbox.land.Camp.woodCarryPct(w, nx, ny) / 100);   // ...but it has to be carried home
                w.wood += meatbox.land.Trees.fell(w, i, haul);
                w.health.rollTrigger(p, Afflictions.CHOP, false, years);   // axe accidents
                return;
            }
        }
    }

    /** Walk straight toward the camp. Returns tiles walked. */
    public int walkHome(int p, int maxSteps) {
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF, k = 0;
        while (k < maxSteps && Math.max(Math.abs(px - w.homeX), Math.abs(py - w.homeY)) > 1) {
            px += Integer.signum(w.homeX - px);
            py += Integer.signum(w.homeY - py);
            k++;
        }
        w.x[p] = (byte) px; w.y[p] = (byte) py;
        return k;
    }

    /** Is p at the camp (within one tile of it)? */
    public boolean atHome(int p) {
        return Math.max(Math.abs((w.x[p] & 0xFF) - w.homeX), Math.abs((w.y[p] & 0xFF) - w.homeY)) <= 1;
    }

    /** Nothing pressing: a random step, drifting back toward camp if far from it. */
    public int idleStep(int p, int c) {
        int legs = Integer.bitCount(c & LEGS);
        if (legs < 2 && (rng.next32() & (legs == 1 ? 1 : 3)) != 0) return 0;
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        int dx, dy;
        if (Math.max(Math.abs(px - w.homeX), Math.abs(py - w.homeY)) > HOME_R) {
            dx = Integer.signum(w.homeX - px);
            dy = Integer.signum(w.homeY - py);
        } else {
            dx = rng.below(3) - 1;
            dy = rng.below(3) - 1;
        }
        int nx = px + dx, ny = py + dy;
        if (Integer.compareUnsigned(nx, MAP_W) < 0) w.x[p] = (byte) nx;
        if (Integer.compareUnsigned(ny, MAP_H) < 0) w.y[p] = (byte) ny;
        return (dx | dy) != 0 ? 1 : 0;
    }

    /**
     * Wander out to see what is there: away from camp in a direction kept for the
     * day (from the tile and the date, no random draw), half a day out.
     */
    public int explore(int p, int c, int maxSteps) {
        if (Integer.bitCount(c & LEGS) < 2) return idleStep(p, c);
        int k = (p * 7 + w.day * 3) & 7, n = 0;
        int px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        while (n < maxSteps / 2) {
            int nx = px + DIR_DX[k], ny = py + DIR_DY[k];
            if (Integer.compareUnsigned(nx, MAP_W) >= 0 || Integer.compareUnsigned(ny, MAP_H) >= 0) { k = (k + 3) & 7; n++; continue; }   // the map's edge: turn
            px = nx; py = ny; n++;
        }
        w.x[p] = (byte) px; w.y[p] = (byte) py;
        return n;
    }

    /** Trips and falls: rates are per person-YEAR, so one roll per day spent walking. */
    public void rollWalk(int p, int years) { w.health.rollTrigger(p, Afflictions.WALK, false, years); }
}
