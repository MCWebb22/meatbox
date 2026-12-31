package meatbox.build;

import meatbox.core.World;
import meatbox.tech.Items;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.tech.Items.*;
import static meatbox.tech.Materials.NSIM;
import static meatbox.tech.Materials.S_WOOD;

/**
 * =============================================================================
 *  CRAFTING  -  the kit: axes, water vessels, diggers, hunting gear, clothes.
 * =============================================================================
 *  The tribe keeps a stock of every kit item (w.kitN, by Items id). Each day:
 *    1 wear()    every item wears by 1/life; a whole one breaks now and then
 *    2 effect()  how well the tribe is equipped: the best `need` items in use,
 *                averaged, with bare hands (NONE_EFFECT) for anyone short
 *    3 plan()    if nothing is being made, pick the class most short (or most
 *                out of date) and its best known version; take the materials
 *                from the stocks, or say what is missing (w.needMat)
 *  Crafters (goal G_CRAFT) add a day's labour with work(); the item joins the
 *  stock when done.
 *
 *  Effects are read where the work happens: axes in Mind.chop and building,
 *  vessels in Water, diggers and hunting gear in Food.forageAct, clothes in
 *  Settlement.warmth.
 */
public final class Crafting {
    private Crafting() {}

    /** What the tribe can do with no item of a class: felling with a branch and a stone, 2 L, ... [guess] */
    public static final int[] NONE_EFFECT = {50, 2, 90, 95, 0};

    /** How many of each class the tribe wants. */
    public static int need(World w, int k) {
        int adults = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.age[p] >= 14 * 365) adults++;
        return need(w, k, adults);
    }
    /** How many items of kit class k the band wants for its adults and people. */
    static int need(World w, int k, int adults) {
        return switch (k) {
            case K_AXE -> adults / 3 + 1;            // [guess] an axe for every three adults
            case K_VESSEL -> w.popCount / 2 + 1;     // [guess] one per two people
            case K_DIGGER, K_HUNT -> adults / 2 + 1;
            default -> w.popCount;                    // clothes: everyone
        };
    }

    /** The best version of class k the tribe knows how to make, or null. */
    public static Item best(World w, int k) {
        Item best = null;
        for (Item i : Items.ALL) if (i.kit == k && w.known[i.techId()] && (best == null || i.effect > best.effect)) best = i;
        return best;
    }

    /** Start of the world: the tribe has the kit it needs, of the best kind it knows. */
    public static void startKit(World w) {
        for (int k = 0; k < NKIT; k++) {
            Item b = best(w, k);
            if (b != null) w.kitN[b.id] = need(w, k);
        }
        effect(w);
    }

    /** Once a day, before the people. */
    public static void day(World w) {
        wear(w);
        effect(w);
        plan(w);
    }

    /** Wear is counted in millionths of an item. */
    public static final int WHOLE = 1_000_000;

    /** Daily: kit wears out; each item lasts its life in days on average. */
    static void wear(World w) {
        for (Item i : Items.ALL) {
            if (i.kit < 0 || w.kitN[i.id] == 0) continue;
            w.kitWear[i.id] += (int) ((long) w.kitN[i.id] * WHOLE / i.life);
            while (w.kitWear[i.id] >= WHOLE && w.kitN[i.id] > 0) { w.kitWear[i.id] -= WHOLE; w.kitN[i.id]--; }
        }
    }

    /** Kit items of each class, best first. */
    static final Item[][] BY_CLASS = new Item[NKIT][];
    static {
        for (int k = 0; k < NKIT; k++) {
            final int kk = k;
            BY_CLASS[k] = Items.ALL.stream().filter(i -> i.kit == kk).sorted((a, b) -> b.effect - a.effect).toArray(Item[]::new);
        }
    }

    /** w.kitHave, w.kitNeed and w.kitEff for every class. */
    static void effect(World w) {
        int adults = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.age[p] >= 14 * 365) adults++;
        for (int k = 0; k < NKIT; k++) {
            int need = need(w, k, adults), have = 0, left = need;
            long sum = 0;
            for (Item i : BY_CLASS[k]) {                            // the best items get used first
                int n = w.kitN[i.id];
                have += n;
                int use = Math.min(n, left);
                sum += (long) use * i.effect;
                left -= use;
            }
            sum += (long) left * NONE_EFFECT[k];
            w.kitHave[k] = have;
            w.kitNeed[k] = need;
            w.kitEff[k] = (int) (sum / Math.max(1, need));
        }
    }

    /** Pick the next thing to make, if nothing is being made. */
    static void plan(World w) {
        java.util.Arrays.fill(w.needMat, 0);
        if (w.craftItem >= 0 && w.craftDone >= 0) return;          // under way
        if (w.craftItem < 0) {
            int pickK = -1;
            long worst = 0;
            for (int k = 0; k < NKIT; k++) {
                Item b = best(w, k);
                if (b == null) continue;
                long shortBy = (long) (w.kitNeed[k] - w.kitHave[k]) * 1000 / Math.max(1, w.kitNeed[k]);
                if (shortBy <= 0 && b.effect * 10 >= w.kitEff[k] * 12) shortBy = 150;   // 20 %+ better known: upgrade
                if (shortBy > worst) { worst = shortBy; pickK = k; }
            }
            if (pickK < 0) return;
            w.craftItem = best(w, pickK).id;
            w.craftDone = -1;                                       // waiting for materials
        }
        Item it = Items.ALL.get(w.craftItem);
        if (!hasAll(w, it.recipe)) { addNeed(w, it.recipe); return; }
        take(w, it.recipe);
        w.craftDone = 0;
    }

    /** One crafter's day. */
    public static void work(World w, int work) {
        if (w.craftItem < 0 || w.craftDone < 0) return;
        long day = 10L * work / HP_MAX * Math.max(100, w.fx[Techs.FX_CRAFT]) / 100 * Math.max(100, w.fx[Techs.FX_LIGHT]) / 100;
        w.craftDone += (int) Math.max(1, day) * (100 + w.wBonus[Structures.W_CRAFT]) / 100;
        Item it = Items.ALL.get(w.craftItem);
        if (w.craftDone >= it.labour) {
            w.kitN[it.id]++;
            w.crafted++;
            w.craftItem = -1;
            w.craftDone = 0;
        }
    }

    /** 0..255: is there making to do with the materials in hand? */
    public static int urge(World w) {
        if (w.craftItem < 0 || w.craftDone < 0) return 0;
        int k = Items.ALL.get(w.craftItem).kit;
        int shortPct = (int) ((long) Math.max(0, w.kitNeed[k] - w.kitHave[k]) * 100 / Math.max(1, w.kitNeed[k]));
        return Math.min(255, 60 + shortPct * 2);
    }

    // ---- materials: wood is the woodpile, the rest are w.mat ------------------------
    /** Loads of m on hand, counting the iron, steel and cement that stand in for ore and stone (Industry). */
    public static int stock(World w, int m) { return m == S_WOOD ? w.wood : w.mat[m] + meatbox.industry.Industry.standIn(w, m); }

    /** Are all materials of a recipe in stock? */
    public static boolean hasAll(World w, int[] recipe) {
        for (int m = 0; m < NSIM; m++) if (stock(w, m) < recipe[m]) return false;
        return true;
    }

    /** Takes a recipe's materials from the stock. */
    public static void take(World w, int[] recipe) {
        w.wood -= recipe[S_WOOD];
        for (int m = 1; m < NSIM; m++) w.mat[m] -= meatbox.industry.Industry.takeStandIn(w, m, recipe[m]);
    }

    /** Adds a recipe's materials to what the band is short of (so people go and gather them). */
    public static void addNeed(World w, int[] recipe) {
        for (int m = 0; m < NSIM; m++) w.needMat[m] += recipe[m];
    }
}
