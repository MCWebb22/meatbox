package meatbox.industry;

import meatbox.core.World;
import meatbox.knowledge.Know;
import meatbox.tech.Materials;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;
import static meatbox.industry.Goods.*;

/**
 * =============================================================================
 *  INDUSTRY  -  mines, works and power stations run; the town uses what they make.
 * =============================================================================
 *  A technology that runs on something (Techs.runsOn: coal, fuel, electricity,
 *  chemicals, chips, steel) works only while the town is supplied with it. A
 *  village that knows how to build a tractor but has no fuel ploughs with oxen.
 *
 *  Each day (after Settlement.day, so the jobs are filled):
 *    1 run()      every staffed plant turns its inputs into its output
 *    2 use()      the town uses its daily amount of each good its techs run on
 *    3 smoke()    hearths, chimneys, coal and electric light: how smoky homes are
 *  Once a month:
 *    4 buy()      short goods are bought from friendly bands that can make them
 *    5 supply     a good counts as supplied while half the month's need was met;
 *                 when that changes, Know.effects works out again what the
 *                 techs do
 *
 *  Settlement asks wants() which plant to build first. Iron, steel and cement
 *  also stand in for ore and stone in every recipe (Crafting.stock).
 *
 *  Draws no random numbers, and does nothing in a world with no plants: the
 *  first is the quarry, in the Bronze Age.
 */
public final class Industry {
    private Industry() {}

    /** Loads of ore or stone that a load of iron, steel or cement saves. [guess] */
    static final int ORE_PER_IRON = 3, ORE_PER_STEEL = 4, STONE_PER_CEMENT = 4;

    /** For each good, the techs that run on it. */
    static final int[][] USERS = new int[N][];
    static {
        for (int g = 0; g < N; g++) {
            final int gg = g;
            USERS[g] = Techs.ALL.stream().filter(t -> t.runsOn == gg).mapToInt(t -> t.id).toArray();
        }
    }
    static final int CHIMNEY = Techs.get("chimney").id, CAR = Techs.get("car").id, EV = Techs.get("ev").id, LI_ION = Techs.get("li_ion").id;

    // =====================================================================================
    //  READING
    // =====================================================================================
    /** Does tech t work here today: someone can do it, and what it runs on is supplied? */
    public static boolean works(World w, int t) {
        int g = Techs.ALL.get(t).runsOn;
        return w.known[t] && (g < 0 || w.supply[g]);
    }

    /** Does anything the town can do run on good g? */
    public static boolean wanted(World w, int g) {
        for (int t : USERS[g]) if (w.known[t]) return true;
        return false;
    }

    /** kg of good g (or people to serve, for electricity) the town would use today. */
    static long need(World w, int g) {
        if (!wanted(w, g)) return 0;
        if (g == POWER) return w.popCount;
        long kg = Math.max(1, (long) w.popCount * DAILY_G[g] / 1000);
        return g == FUEL && works(w, EV) ? Math.max(1, kg * 2 / 5) : kg;       // electric cars use none
    }

    /** Loads of gathered material m that goods in store stand in for. */
    public static int standIn(World w, int m) {
        if (m == Materials.S_ORE) return w.ind[IRON] / LOAD_KG * ORE_PER_IRON + w.ind[STEEL] / LOAD_KG * ORE_PER_STEEL;
        if (m == Materials.S_STONE) return w.ind[CEMENT] / LOAD_KG * STONE_PER_CEMENT;
        return 0;
    }

    /** Take n loads of m from the goods that stand in for it. Returns the loads still to come from the gathered stock. */
    public static int takeStandIn(World w, int m, int n) {
        if (m == Materials.S_ORE) return takeFrom(w, IRON, ORE_PER_IRON, takeFrom(w, STEEL, ORE_PER_STEEL, n));
        if (m == Materials.S_STONE) return takeFrom(w, CEMENT, STONE_PER_CEMENT, n);
        return n;
    }

    private static int takeFrom(World w, int g, int per, int n) {
        if (n <= 0) return 0;
        int loads = Math.min((n + per - 1) / per, w.ind[g] / LOAD_KG);
        w.ind[g] -= loads * LOAD_KG;
        return Math.max(0, n - loads * per);
    }

    // =====================================================================================
    //  EVERY DAY
    // =====================================================================================
    /** One day of work, use and smoke; once a month, buying and supply. */
    public static void day(World w) {
        java.util.Arrays.fill(w.indMade, 0);
        run(w);
        use(w);
        smoke(w);
        if (w.day % 30 == 25) month(w);
    }

    /** Every staffed plant works: power stations first, since others need the current. */
    static void run(World w) {
        w.powerServed = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int b = 0; b < w.bHi; b++) {
                if (w.bType[b] < 0 || w.bBuilt[b] <= 0) continue;
                Plants.Plant x = Plants.of(w.bType[b]);
                if (x == null || (x.good() == POWER) != (pass == 0) || !staffed(w, b)) continue;
                work(w, x);
            }
    }

    /** Is someone at work in building b today? */
    static boolean staffed(World w, int b) {
        int p = w.bWorker[b];
        return p != NOBODY && w.alive[p] && w.serial[p] == w.bWorkerSerial[b] && !w.bed[p];
    }

    /** One plant's day: nothing if its yard is full or an input is missing. */
    static void work(World w, Plants.Plant x) {
        if (x.needsPower() && w.powerServed < w.popCount) return;
        int amount = x.amount();
        if (x.mine()) amount = (int) ((long) amount * Math.max(100, w.fx[Techs.FX_MINE]) / 100);
        if (x.good() < 0) {
            int room = Math.max(meatbox.build.Gathering.stockCap(w), w.needMat[x.mat()]) - w.mat[x.mat()];
            if (room > 0) w.mat[x.mat()] += Math.min(room, amount);
            return;
        }
        if (x.good() != POWER) {
            amount = Math.min(amount, storeCap(w, x.good()) - w.ind[x.good()]);
            if (amount <= 0) return;
        } else if (w.powerServed >= w.popCount) return;                       // the grid is served: no coal burnt for nothing
        for (int g = 0; g < N; g++) if (w.ind[g] < x.goodsIn()[g]) return;
        for (int m = 0; m < Materials.NSIM; m++) if (w.mat[m] < x.matsIn()[m]) return;
        for (int g = 0; g < N; g++) w.ind[g] -= x.goodsIn()[g];
        for (int m = 0; m < Materials.NSIM; m++) w.mat[m] -= x.matsIn()[m];
        w.coalBurnt += x.goodsIn()[COAL];
        if (x.good() == POWER) { w.powerServed += amount * weather(w, x) / 100; return; }
        w.ind[x.good()] += amount;
        w.indMade[x.good()] += amount;
        w.indTotal[x.good()] += amount;
    }

    /** % of its usual power a plant gives today: solar follows the season, batteries carry it through the night. */
    static int weather(World w, Plants.Plant x) {
        if (!x.key().equals("solar_farm")) return 100;
        double sun = Math.cos((w.day % 365 - 172) * 2 * Math.PI / 365);       // midsummer day 172
        return (int) ((100 + 60 * sun) * (w.known[LI_ION] ? 1.5 : 1.0));
    }

    /** The most of good g kept: STORE_KG a person, and at least a few loads for building. */
    static int storeCap(World w, int g) { return Math.max(g == CHIPS ? 50 : 3000, w.popCount * STORE_KG[g]); }

    /** The town uses its daily goods. indGot / indNeed add up over the month. */
    static void use(World w) {
        for (int g = 0; g < N; g++) {
            long need = need(w, g);
            if (need == 0) continue;
            long got;
            if (g == POWER) got = Math.min(need, w.powerServed);
            else {
                got = Math.min(need, w.ind[g]);
                w.ind[g] -= (int) got;
                if (g == COAL) w.coalBurnt += got;
            }
            w.indNeed[g] += need;
            w.indGot[g] += got;
        }
    }

    /** Coal the hearths may burn today (kg): what is above a month's need of the works and engines. */
    public static int hearthCoal(World w) {
        if (w.ind[COAL] == 0) return 0;
        return (int) Math.max(0, w.ind[COAL] - Math.max(1500, need(w, COAL) * 30));
    }

    /** How smoky it is indoors today (Risk.CH_SMOKE): open hearths, less with chimneys and electric heat, more in coal smog. */
    static void smoke(World w) {
        int s = INDOOR_SMOKE;
        if (w.known[CHIMNEY]) s = s * 60 / 100;                               // [guess] a flue draws most of it
        if (w.supply[POWER]) s = s * 40 / 100;
        s += Math.min(4000, w.coalBurnt * 200 / Math.max(1, w.popCount));     // [tune] 5 kg a head a day adds 1,000: a coal town
        w.coalBurnt = 0;
        w.smokeNow = Math.min(HP_MAX, s);
    }

    // =====================================================================================
    //  ONCE A MONTH
    // =====================================================================================
    /** Buy what is short, then settle which goods the town is supplied with. */
    static void month(World w) {
        boolean changed = false;
        for (int g = 0; g < N; g++) {
            long need = need(w, g);
            if (need > 0 && g != POWER && w.ind[g] < need * 30) buy(w, g, need * 45 - w.ind[g]);
            boolean s = w.indNeed[g] > 0 && w.indGot[g] * 2 >= w.indNeed[g];
            if (s != w.supply[g]) { w.supply[g] = s; changed = true; w.log((s ? "the town now has " : "the town has run out of ") + NAME[g]); }
            w.indNeed[g] = w.indGot[g] = 0;
        }
        if (changed) Know.effects(w);
    }

    /**
     * Buy up to `kg` of good g from a friendly band whose people can make it, paid in trade goods,
     * then in food the camp can spare. A visit's loads limit it (Neighbours.visitLoads).
     */
    static void buy(World w, int g, long kg) {
        int seller = seller(w, g);
        if (seller < 0) return;
        long spare = w.food - (long) w.popCount * RATION * FOOD_MET_DAYS * 2;
        int loads = (int) Math.min(meatbox.society.Neighbours.visitLoads(w) * 2L, (kg + LOAD_KG - 1) / LOAD_KG);
        for (int k = 0; k < loads; k++) {
            if (w.goods > 0) w.goods--;
            else if (spare >= TRADE_KCAL) { spare -= TRADE_KCAL; w.food -= TRADE_KCAL; }
            else return;
            w.ind[g] += LOAD_KG;
            w.indBought[g] += LOAD_KG;
        }
    }

    /** A band on good terms that knows a tech whose plant makes g, or -1. */
    static int seller(World w, int g) {
        for (int b = 0; b < w.bandPop.length; b++) {
            if (w.bandPop[b] < 40 || (!meatbox.society.Society.OFF && (!w.bandAlive[b] || w.usAtt[b] < 0))) continue;
            for (Plants.Plant x : Plants.ALL)
                if (x.good() == g && w.bandKnow[b * Know.N + Structures.ALL.get(x.building()).techId()]) return b;
        }
        return -1;
    }

    // =====================================================================================
    //  WHAT TO BUILD NEXT (Settlement.nextWorkplace)
    // =====================================================================================
    /** The plant the town most needs and can build now, or null: the first short good, traced back to what its makers lack. */
    public static Structures.Structure wants(World w) {
        for (int g = N - 1; g >= 0; g--) {                                    // electricity first: other works need it
            if (!wanted(w, g) || w.supply[g]) continue;
            Structures.Structure s = maker(w, g, 0);
            if (s != null) return s;
        }
        return null;
    }

    /** A plant for something the town runs on but only buys, or null: making it at home is safer. */
    public static Structures.Structure ownWorks(World w) {
        for (int g = 0; g < N; g++) {
            if (!wanted(w, g)) continue;
            boolean made = false;
            Structures.Structure due = null;
            for (Plants.Plant x : Plants.ALL) {
                if (x.good() != g) continue;
                Structures.Structure s = Structures.ALL.get(x.building());
                if (meatbox.build.Settlement.has(w, s.id)) made = true;
                else if (due == null && meatbox.build.Settlement.due(w, s)) due = s;
            }
            if (!made && due != null) return due;
        }
        return null;
    }

    /** A plant that makes g and is not standing, or, if one stands, the plant its missing input needs. */
    private static Structures.Structure maker(World w, int g, int depth) {
        Structures.Structure pick = null;
        Plants.Plant stands = null;
        for (Plants.Plant x : Plants.ALL) {
            if (x.good() != g) continue;
            Structures.Structure s = Structures.ALL.get(x.building());
            if (meatbox.build.Settlement.has(w, s.id)) stands = x;
            else if (meatbox.build.Settlement.due(w, s) && pick == null) pick = s;
        }
        if (stands == null || g == POWER && w.powerServed > 0) return pick;
        if (depth >= 4) return null;
        for (int in = 0; in < N; in++)
            if (stands.goodsIn()[in] > w.ind[in]) { Structures.Structure s = maker(w, in, depth + 1); if (s != null) return s; }
        if (stands.needsPower() && w.powerServed < w.popCount) return maker(w, POWER, depth + 1);
        return null;
    }

    /** For the browser and the headless report: "" while there is no industry. */
    public static String report(World w) {
        StringBuilder sb = new StringBuilder();
        for (int g = 0; g < N; g++) {
            if (g == POWER ? !wanted(w, g) : w.indTotal[g] + w.indBought[g] + w.ind[g] == 0 && !wanted(w, g)) continue;
            sb.append(sb.length() == 0 ? "" : "\n").append("  ").append(NAME[g]).append(": ");
            if (g == POWER) sb.append(String.format("serves %d of %d people", Math.min(w.powerServed, w.popCount), w.popCount));
            else sb.append(String.format("%,d kg in store; made %,d t, bought %,d t", w.ind[g], w.indTotal[g] / 1000, w.indBought[g] / 1000));
            if (wanted(w, g)) sb.append(w.supply[g] ? "; supplied" : "; NOT supplied, what runs on it stands still");
        }
        return sb.toString();
    }
}
