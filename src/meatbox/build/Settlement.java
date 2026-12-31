package meatbox.build;

import meatbox.core.World;
import meatbox.tech.Items;
import meatbox.tech.Structures;
import meatbox.tech.Structures.Structure;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;
import static meatbox.tech.Structures.*;

/**
 * =============================================================================
 *  SETTLEMENT  -  houses and workplaces: planning, building, decay, who lives where.
 * =============================================================================
 *  Buildings are slots 0..w.bHi-1 in World (bType, bX, bY, bWork, bCond...).
 *  Once a month (day % 30 == 0):
 *    1 decay()     every building loses repair; at 0 it falls down
 *    2 plan()      homeless people -> plan the newest dwelling the tribe knows;
 *                  a workplace whose tech and population have come -> plan it
 *                  (oldest first; one of each, then more of the newest
 *                  workshop of each kind of work, one per WORKPLACE_SERVES
 *                  people: wanted()); a plan waits until the
 *                  materials are in the stocks, then they are taken and the
 *                  building is staked out on the camp tile
 *    3 house()     homeless people move in: a child goes to its mother's home
 *    4 staff()     an empty workplace takes on a free adult
 *  Every day:
 *    bonus()       w.wBonus[] = what staffed workplaces add (Structures.W_*):
 *                  the leading workshop's full bonus needs all the shops
 *                  wanted() to be staffed; fewer give a share of it
 *  Builders (goal G_BUILD) call work(): the house first, then the workplace,
 *  then the worst repair.
 *
 *  Warmth of a home (warmth(p)) replaces the old fixed SHELTER_BONUS: the
 *  house's warmth (falling with disrepair) plus the tribe's clothes.
 */
public final class Settlement {
    private Settlement() {}

    /** The structure type of building b. */
    public static Structure type(World w, int b) { return Structures.ALL.get(w.bType[b]); }
    /** Is building b built and still up? */
    public static boolean standing(World w, int b) { return w.bType[b] >= 0 && w.bBuilt[b] > 0; }

    /** Degrees x100 above outdoors that p sits at before the fire: home + clothes. */
    public static int warmth(World w, int p) {
        int h = w.home[p], house = HOMELESS_WARMTH;
        if (h != NOBODY && standing(w, h)) house = type(w, h).warmth * (5000 + w.bCond[h] / 2) / HP_MAX;
        int clothes = w.kitEff[Items.K_CLOTHES] * (100 + w.wBonus[W_WARM]) / 100;
        return house + clothes;
    }

    // =====================================================================================
    //  START: the tribe arrives with enough of its best dwelling for everyone
    // =====================================================================================
    public static void startCamp(World w) {
        Structure s = bestHome(w);
        if (s == null) return;
        int n = (w.popCount + s.people - 1) / s.people;
        for (int i = 0; i < n; i++) {
            int b = newSlot(w, s);
            if (b < 0) break;
            w.bWork[b] = s.labour * 10;
            w.bBuilt[b] = 1;
            w.bCond[b] = (char) (HP_MAX - i * 1000 % 6000);        // staggered, so they don't all fall at once
        }
        house(w);
        spread(w);
        bonus(w);
    }

    // =====================================================================================
    //  DAILY AND MONTHLY
    // =====================================================================================
    public static void day(World w) {
        if (w.day % 30 == 0) {
            decay(w);
            house(w);
            spread(w);
            plan(w);
            staff(w);
        }
        bonus(w);
        if (w.housePlan >= 0) Crafting.addNeed(w, Structures.ALL.get(w.housePlan).recipe);
        if (w.workPlan >= 0) Crafting.addNeed(w, Structures.ALL.get(w.workPlan).recipe);
    }

    /** A month of weather and wear: 30 days of a 1/life-years loss. */
    static void decay(World w) {
        for (int b = 0; b < w.bHi; b++) {
            if (!standing(w, b)) continue;
            int loss = (int) (30L * HP_MAX / (type(w, b).life * 365L));
            int c = w.bCond[b] - Math.max(1, loss);
            if (c > 0) { w.bCond[b] = (char) c; continue; }
            w.log(type(w, b).name + " fell down");
            w.collapsed++;
            remove(w, b);
        }
    }

    /** Free a slot: residents become homeless, the worker loses the job. */
    public static void remove(World w, int b) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            if (w.home[p] == b) w.home[p] = NOBODY;
            if (w.job[p] == b) w.job[p] = NOBODY;
        }
        if (w.houseProject == b) w.houseProject = -1;
        if (w.workProject == b) w.workProject = -1;
        w.bType[b] = -1; w.bOcc[b] = 0; w.bWorker[b] = NOBODY; w.bBuilt[b] = 0; w.bWork[b] = 0; w.bCond[b] = 0;
    }

    /**
     * The band has moved its camp (land/Camp): homes and shelters light enough
     * to carry (PORTABLE_LABOUR) are put up again at the new camp; everything
     * else is left behind. Returns the number left.
     */
    public static int moveCamp(World w) {
        int left = 0;
        for (int b = 0; b < w.bHi; b++) {
            if (w.bType[b] < 0) continue;
            if (standing(w, b) && meatbox.land.Camp.portable(w, b)) {
                w.bX[b] = w.bY[b] = (byte) 0xFF;                            // packed up: on no tile while the new site fills
                continue;
            }
            if (standing(w, b)) left++;
            remove(w, b);
        }
        for (int b = 0; b < w.bHi; b++) {
            if (w.bType[b] < 0) continue;
            int t = siteTile(w);
            w.bX[b] = (byte) (t % MAP_W);
            w.bY[b] = (byte) (t / MAP_W);
        }
        w.waterMoved = true;
        return left;
    }

    /** A dead person leaves their home and workplace. */
    public static void leave(World w, int p) {
        int h = w.home[p];
        if (h != NOBODY && w.bOcc[h] > 0) w.bOcc[h]--;
        int j = w.job[p];
        if (j != NOBODY && w.bWorker[j] == p) w.bWorker[j] = NOBODY;
        w.home[p] = NOBODY;
        w.job[p] = NOBODY;
    }

    /** A newly married person (society/Bonds) moves into their spouse's home, if it has room. Returns true if moved. */
    public static boolean moveIn(World w, int p, int to) {
        if (to == NOBODY || !room(w, to, 2)) return false;
        int h = w.home[p];
        if (h != NOBODY && w.bOcc[h] > 0) w.bOcc[h]--;
        w.home[p] = (char) to;
        w.bOcc[to]++;
        return true;
    }

    /** People without a home of their own: the homeless plus the overflow of crowded homes. */
    public static int unhoused(World w) {
        int n = homeless(w);
        for (int b = 0; b < w.bHi; b++)
            if (standing(w, b) && type(w, b).kind == HOME) n += Math.max(0, w.bOcc[b] - type(w, b).people);
        return n;
    }

    /** How many living people have no home. */
    public static int homeless(World w) {
        int n = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.home[p] == NOBODY) n++;
        return n;
    }

    // =====================================================================================
    //  PLANNING
    // =====================================================================================
    static boolean available(World w, Structure s) {
        return w.known[s.techId()] && Research.year(w) < s.until;
    }

    /** A building for more people than this is a block of flats: separate households, and only for a town that can half fill it. */
    public static final int BLOCK = 30;

    /** The warmest dwelling the tribe knows and still builds (newest on a tie). */
    public static Structure bestHome(World w) {
        Structure best = null;
        for (Structure s : Structures.ALL) {
            if (s.kind != HOME || !available(w, s) || (s.people > BLOCK && w.popCount < s.people / 2)) continue;
            if (best == null || s.warmth > best.warmth || (s.warmth == best.warmth && s.year() > best.year())) best = s;
        }
        return best;
    }

    /** The home whose type is coldest, if a dwelling at least UPGRADE_WARMTH warmer is known; else -1. */
    static int toReplace(World w) {
        Structure best = bestHome(w);
        if (best == null) return -1;
        int worst = -1, low = best.warmth - UPGRADE_WARMTH + 1;
        for (int b = 0; b < w.bHi; b++)
            if (standing(w, b) && type(w, b).kind == HOME && type(w, b).warmth < low) { low = type(w, b).warmth; worst = b; }
        return worst;
    }
    public static final int UPGRADE_WARMTH = 100;   // [guess] a dwelling 1 C warmer is worth moving for

    /** The oldest workplace (or store, well, public building) that is due and not standing yet;
     *  once every kind is up, the oldest trade that has fewer shops than the town needs. */
    static Structure nextWorkplace(World w) {
        Structure pick = null, more = null;
        Structure plant = meatbox.industry.Industry.wants(w);                          // first what the town's machines stand still without
        if (plant != null) return plant;
        int[] n = new int[Structures.N];
        for (int b = 0; b < w.bHi; b++) if (w.bType[b] >= 0) n[w.bType[b]]++;
        for (Structure s : Structures.ALL) {
            if (s.kind == HOME || !due(w, s)) continue;
            if (onDemand(s)) continue;                                                // Industry.wants asks for these
            if (s.kind == WATER && s.effect == W_NONE && Water.piped(w)) continue;   // no wells once water is piped
            if (n[s.id] == 0) { if (pick == null || s.year() < pick.year()) pick = s; }
            else if (n[s.id] < wanted(w, s) && (more == null || s.year() < more.year())) more = s;
        }
        if (pick != null) return pick;
        Structure own = meatbox.industry.Industry.ownWorks(w);                         // then make at home what is bought in
        return own != null ? own : more;
    }

    /** Shops of one trade the town needs: one per WORKPLACE_SERVES people. */
    public static int shopsWanted(World w) { return Math.max(1, (w.popCount + WORKPLACE_SERVES - 1) / WORKPLACE_SERVES); }

    /** How many of s the town wants: shopsWanted for the newest workshop of each kind of work
     *  (the blacksmith's forge, not the knapping floor it replaced), one of anything else. */
    public static int wanted(World w, Structure s) {
        if (s.kind != WORK || s.prof.isEmpty() || s.effect == W_NONE || s.effect == W_PLANT) return 1;
        for (Structure o : Structures.ALL)
            if (o != s && o.kind == WORK && o.effect == s.effect && !o.prof.isEmpty() && available(w, o)
                    && minPop(w, o) <= w.popCount && o.year() > s.year()) return 1;
        return shopsWanted(w);
    }

    /** Known, still built, and the town is big enough for it. */
    public static boolean due(World w, Structure s) { return available(w, s) && minPop(w, s) <= w.popCount; }

    /**
     * People a town needs before it can spare someone for this building. Structures.minPop is for
     * farmers with hand tools; where machines and better crops let one farmer feed many, a smaller
     * town has the hands [src~ farmers were ~80 % of people in 1500, ~2 % in rich countries now].
     */
    static int minPop(World w, Structure s) {
        long freed = (long) Math.max(100, w.fx[Techs.FX_FARMWORK]) * meatbox.land.Farming.techPct(w) / 100;
        return (int) (s.minPop * 100L / Math.max(100, freed));
    }

    /** Works that only serve machines (steel, fuel, chemicals, chips, power): built when something needs them, not for their own sake. */
    private static boolean onDemand(Structure s) {
        meatbox.industry.Plants.Plant x = meatbox.industry.Plants.of(s.id);
        return s.effect == W_PLANT && x != null && x.good() >= meatbox.industry.Goods.STEEL && x.good() != meatbox.industry.Goods.CEMENT;
    }

    /** Is there a building of this type, standing or not? */
    public static boolean has(World w, int type) {
        for (int b = 0; b < w.bHi; b++) if (w.bType[b] == type) return true;
        return false;
    }

    /**
     * Daily: chooses the next home to build (when people are unhoused or a home is worn out) and the next
     * workplace, then starts each project once its materials are ready.
     */
    static void plan(World w) {
        if (w.houseProject < 0 && w.housePlan < 0 && (unhoused(w) > 0 || toReplace(w) >= 0)) {
            Structure s = bestHome(w);
            if (s != null) w.housePlan = s.id;
        }
        if (w.workProject < 0 && w.workPlan < 0) {
            Structure s = nextWorkplace(w);
            if (s != null) w.workPlan = s.id;
        }
        w.houseProject = startIfReady(w, w.houseProject, w.housePlan);
        if (w.houseProject >= 0) w.housePlan = -1;
        w.workProject = startIfReady(w, w.workProject, w.workPlan);
        if (w.workProject >= 0) w.workPlan = -1;
    }

    /** If a plan's materials are all in stock, take them and stake out the building. */
    static int startIfReady(World w, int project, int plan) {
        if (project >= 0 || plan < 0) return project;
        Structure s = Structures.ALL.get(plan);
        if (!Crafting.hasAll(w, s.recipe)) return -1;
        int b = newSlot(w, s);
        if (b < 0) return -1;
        Crafting.take(w, s.recipe);
        w.bCond[b] = HP_MAX;
        return b;
    }

    /** A free slot on the camp tile, or the next tile out if the camp is full. -1 if none. */
    static int newSlot(World w, Structure s) {
        int b = -1;
        for (int i = 0; i < w.bHi; i++) if (w.bType[i] < 0) { b = i; break; }
        if (b < 0) { if (w.bHi >= MAX_BUILD) return -1; b = w.bHi++; }
        int tile = siteTile(w);
        w.bType[b] = (short) s.id;
        w.bX[b] = (byte) (tile % MAP_W);
        w.bY[b] = (byte) (tile / MAP_W);
        w.bWork[b] = 0; w.bBuilt[b] = 0; w.bOcc[b] = 0; w.bWorker[b] = NOBODY;
        return b;
    }

    /** The camp tile, then its 8 neighbours, then the ring beyond... skipping water. */
    static int siteTile(World w) {
        for (int r = 0; r < 6; r++)
            for (int dy = -r; dy <= r; dy++)
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) != r) continue;
                    int x = w.homeX + dx, y = w.homeY + dy;
                    if (x < 0 || y < 0 || x >= MAP_W || y >= MAP_H) continue;
                    int t = y * MAP_W + x;
                    if (w.map[t] == T_WATER) continue;
                    int n = 0;
                    for (int b = 0; b < w.bHi; b++) if (w.bType[b] >= 0 && (w.bY[b] & 0xFF) * MAP_W + (w.bX[b] & 0xFF) == t) n++;
                    if (n < SITE_MAX) return t;
                }
        return w.homeY * MAP_W + w.homeX;
    }

    // =====================================================================================
    //  BUILDING WORK
    // =====================================================================================
    /** 0..255: how pressing building is today. */
    public static int urge(World w) {
        if (w.houseProject >= 0) return Math.min(255, 80 + unhoused(w) * 175 / Math.max(1, w.popCount));
        if (w.workProject >= 0) return 70;
        return worstRepair(w) >= 0 ? 50 : 0;
    }

    /** The standing building in the worst repair, if below half condition; else -1. */
    static int worstRepair(World w) {
        int worst = -1, low = HP_MAX / 2;
        for (int b = 0; b < w.bHi; b++) if (standing(w, b) && w.bCond[b] < low) { low = w.bCond[b]; worst = b; }
        return worst;
    }

    /** One builder's day at work capacity `work` (0..10000). Returns true if something was finished. */
    public static boolean work(World w, int work) {
        int axe = w.kitEff[Items.K_AXE];
        long day = 10L * work / HP_MAX;                                     // tenths of a person-day
        day = day * Math.max(100, w.fx[Techs.FX_BUILD]) / 100;
        day = day * (100 + (axe - 100) / 2) / 100;                          // good tools help, half as much as for felling
        day = day * (100 + w.wBonus[W_BUILD]) / 100;
        int b = w.houseProject >= 0 ? w.houseProject : w.workProject;
        if (b < 0) {
            int r = worstRepair(w);
            if (r >= 0) w.bCond[r] = (char) Math.min(HP_MAX, w.bCond[r] + day * HP_MAX / Math.max(10, type(w, r).labour * 3L));
            return false;
        }
        w.bWork[b] += (int) Math.max(1, day);
        Structure s = type(w, b);
        if (w.bWork[b] < s.labour * 10) return false;
        w.bBuilt[b] = w.day;
        w.bCond[b] = HP_MAX;
        if (b == w.houseProject) { w.houseProject = -1; w.housesBuilt++; moveUp(w, b); house(w); spread(w); }
        else { w.workProject = -1; w.workplacesBuilt++; staff(w); }
        w.log("built: " + s.label());
        return true;
    }

    // =====================================================================================
    //  WHO LIVES AND WORKS WHERE
    // =====================================================================================
    /** Homeless people move in: to their mother's home if there is room, else the emptiest. */
    static void house(World w) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.home[p] != NOBODY) continue;
            int m = w.livingMother(p), b = -1;
            if (m != NOBODY && w.home[m] != NOBODY && room(w, w.home[m], 5)) b = w.home[m];
            if (b < 0) {
                int most = 0;
                for (int i = 0; i < w.bHi; i++) {
                    if (!standing(w, i) || type(w, i).kind != HOME) continue;
                    int free = type(w, i).people - w.bOcc[i];
                    if (free > most) { most = free; b = i; }
                }
            }
            if (b < 0) continue;
            w.home[p] = (char) b;
            w.bOcc[b]++;
        }
    }

    /**
     * Crowded homes thin out: people in a home over its size move to a home with
     * room, young adults first (14+, youngest first: grown children leave home),
     * then anyone. Stops when no home has room.
     */
    static void spread(World w) {
        for (int h = 0; h < w.bHi; h++) {
            if (!standing(w, h) || type(w, h).kind != HOME) continue;
            while (w.bOcc[h] > type(w, h).people) {
                int to = -1;
                for (int b = 0; b < w.bHi; b++)
                    if (b != h && standing(w, b) && type(w, b).kind == HOME && w.bOcc[b] < type(w, b).people) { to = b; break; }
                if (to < 0) return;
                int mover = -1;
                for (int p = 0; p < w.popHi; p++) {
                    if (!w.alive[p] || w.home[p] != h) continue;
                    int y = years(w.age[p]);
                    if (mover < 0) mover = p;
                    int my = years(w.age[mover]);
                    boolean adult = y >= 14, madult = my >= 14;
                    if (adult && (!madult || w.age[p] < w.age[mover])) mover = p;
                }
                if (mover < 0) break;
                w.home[mover] = (char) to; w.bOcc[h]--; w.bOcc[to]++;
            }
        }
    }

    /**
     * A new home is finished. If nobody is homeless, the household in the coldest
     * old home moves in, and the old one is taken down for its materials (half back).
     */
    static void moveUp(World w, int nb) {
        if (unhoused(w) > 0) return;
        int old = toReplace(w);
        if (old < 0 || old == nb) return;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && w.home[p] == old) { w.home[p] = (char) nb; w.bOcc[nb]++; }
        Structure s = type(w, old);
        w.wood += s.recipe[0] / 2;
        for (int m = 1; m < s.recipe.length; m++) w.mat[m] += s.recipe[m] / 2;
        remove(w, old);
    }

    /** Is there room in b for `extra` more than it is built for? */
    static boolean room(World w, int b, int extra) {
        return standing(w, b) && w.bOcc[b] < type(w, b).people + extra;
    }

    /** The trades that want a university education (education/University). */
    static final java.util.Set<String> LEARNED = java.util.Set.of("scholar", "physician", "surgeon", "teacher", "librarian", "banker", "engineer", "priest");

    /** Is there a graduate of working age without a workplace? */
    static boolean graduateFree(World w) {
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && w.degree[p] > 0 && w.job[p] == NOBODY && !w.bed[p] && years(w.age[p]) >= 16 && years(w.age[p]) <= 60) return true;
        return false;
    }

    /** Each standing workplace with a trade but nobody at it takes on a free adult. */
    static void staff(World w) {
        int start = w.popHi == 0 ? 0 : (w.day * 7) % w.popHi;
        for (int b = 0; b < w.bHi; b++) {
            if (!standing(w, b) || type(w, b).prof.isEmpty()) continue;
            int cur = w.bWorker[b];
            if (cur != NOBODY && w.alive[cur] && w.serial[cur] == w.bWorkerSerial[b]) continue;
            w.bWorker[b] = NOBODY;
            boolean learned = LEARNED.contains(type(w, b).prof) && graduateFree(w);   // a graduate first, if one is free
            for (int k = 0; k < w.popHi; k++) {
                int p = (start + k) % w.popHi;
                if (learned && w.degree[p] == 0) continue;
                int yrs = years(w.age[p]);
                if (!w.alive[p] || w.job[p] != NOBODY || w.eduYear[p] > 0 || yrs < 16 || yrs > 60 || w.bed[p]) continue;
                w.bWorker[b] = (char) p;
                w.bWorkerSerial[b] = w.serial[p];
                w.job[p] = (char) b;
                break;
            }
        }
    }

    /** w.wBonus[]: the sum of what staffed (or unstaffed, if they need no one) workplaces add. */
    static void bonus(World w) {
        java.util.Arrays.fill(w.wBonus, 0);
        int[] staffed = new int[Structures.N];
        for (int b = 0; b < w.bHi; b++) {
            if (!standing(w, b)) continue;
            Structure s = type(w, b);
            if (s.kind == HOME || s.effect == W_NONE) continue;
            if (!s.prof.isEmpty()) {
                int p = w.bWorker[b];
                if (p == NOBODY || !w.alive[p] || w.serial[p] != w.bWorkerSerial[b]) continue;
            }
            staffed[s.id]++;
        }
        for (Structure s : Structures.ALL) {
            if (staffed[s.id] == 0) continue;
            int want = wanted(w, s);                                                   // 1 for wells, temples, old trades
            w.wBonus[s.effect] += s.pct * Math.min(staffed[s.id], want) / want;        // one smith cannot shoe a city
        }
    }

    /** Is p's workplace standing and theirs? */
    public static boolean hasTrade(World w, int p) {
        int j = w.job[p];
        return j != NOBODY && standing(w, j) && w.bWorker[j] == p;
    }

    /** Whole years in `days` days. */
    static int years(int days) { return meatbox.core.Config.years(days); }
}
