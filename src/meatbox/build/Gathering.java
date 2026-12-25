package meatbox.build;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.tech.Materials.*;

/**
 * =============================================================================
 *  GATHERING  -  stone, fibre, clay and ore; hides and bones from foraging.
 * =============================================================================
 *  Wood comes from chopping (the woodpile, w.wood). Hide and bone come with
 *  game: every HIDE_KCAL of wild food brought in brings a hide with it, every
 *  BONE_KCAL a load of bone (until there is real hunting). The other four are
 *  gathered on purpose (goal G_GATHER) when a project or a craft is short:
 *    stone, clay, ore  at the river (gravel, clay banks, bog iron)
 *    fibre             on any open tile (grass, reeds, bast from saplings)
 */
public final class Gathering {
    private Gathering() {}

    /** Foraged kcal bring hides and bones along (what nobody can use rots: at most stockCap). */
    public static void byProduct(World w, int kcal) {
        w.hideAcc += kcal;
        w.boneAcc += kcal;
        int cap = stockCap(w);
        while (w.hideAcc >= HIDE_KCAL) { w.hideAcc -= HIDE_KCAL; if (w.mat[S_HIDE] < cap) w.mat[S_HIDE]++; }
        while (w.boneAcc >= BONE_KCAL) { w.boneAcc -= BONE_KCAL; if (w.mat[S_BONE] < cap) w.mat[S_BONE]++; }
    }

    /** Most of one material the camp keeps: STOCK_PER_PERSON each, and at least a big building's worth. */
    public static int stockCap(World w) { return Math.max(200, w.popCount * STOCK_PER_PERSON); }
    public static final int STOCK_PER_PERSON = 10;   // [guess]

    /** Materials people gather by hand, in the order mostNeeded() breaks ties. */
    private static final int[] GATHERED = {S_STONE, S_FIBRE, S_CLAY, S_ORE};

    /** The gatherable material most short today (stone, fibre, clay, ore), or -1. */
    public static int mostNeeded(World w) {
        int best = -1, most = 0;
        for (int m : GATHERED) {
            int short_ = w.needMat[m] - Crafting.stock(w, m);
            if (short_ > most) { most = short_; best = m; }
        }
        return best;
    }

    /** Is material m gathered beside water (true) or anywhere open (false)? */
    public static boolean atRiver(int m) { return m != S_FIBRE; }

    /** One day's gathering of m by someone at work capacity `work` (0..10000). Returns loads. */
    public static int gather(World w, int m, int work) {
        int n = Math.max(1, GATHER_MAT[m] * work / HP_MAX);
        w.mat[m] = Math.min(Math.max(stockCap(w), w.needMat[m]), w.mat[m] + n);
        return n;
    }
}
