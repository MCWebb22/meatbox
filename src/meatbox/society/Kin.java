package meatbox.society;

import meatbox.core.World;

/**
 * =============================================================================
 *  KIN  -  how closely two people are related, from their family tree.
 * =============================================================================
 *  Everyone remembers the serials of their parents (World.momSerial/dadSerial)
 *  and four grandparents (World.gpSer), so kinship survives the death of the
 *  people in between. r is the coefficient of relatedness, in 1/10000:
 *
 *      parent-child, full siblings  5000     grandparent, aunt/uncle, half-sib  2500
 *      first cousins                1250     great-grandparent and further       0 (not tracked)
 *
 *  Method: list each person's known ancestors with their depth (self 0, parents
 *  1, grandparents 2); every ancestor they share adds 1/2^(depth a + depth b),
 *  unless the line to it already runs through a shared ancestor (so siblings
 *  count their parents once, not their grandparents too).
 */
public final class Kin {
    private Kin() {}

    public static final int PARENT = 5000, HALF = 2500, COUSIN = 1250;

    /** Ancestor serials of p: [0] self, [1] mother, [2] father, [3..6] grandparents (MM, MF, FM, FF). */
    static void tree(World w, int p, int[] out) {
        out[0] = w.serial[p];
        out[1] = w.momSerial[p];
        out[2] = w.dadSerial[p];
        for (int k = 0; k < 4; k++) out[3 + k] = w.gpSer[p * 4 + k];
    }
    static final int[] DEPTH = {0, 1, 1, 2, 2, 2, 2};
    static final int[] VIA = {-1, 0, 0, 1, 1, 2, 2};      // the node below it on the line
    private static final int[] A = new int[7], B = new int[7];

    /** Relatedness of a and b, 0..10000 (10000 only for a == b). */
    public static int r(World w, int a, int b) {
        if (a == b) return 10000;
        tree(w, a, A);
        tree(w, b, B);
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            int s = A[i];
            if (s == 0) continue;
            for (int j = 0; j < 7; j++) {
                if (B[j] != s) continue;
                // skip when the line below this ancestor is itself shared (already counted there)
                if (VIA[i] >= 0 && shared(A[VIA[i]])) break;
                if (VIA[j] >= 0 && sharedA(B[VIA[j]])) break;
                sum += 10000 >> (DEPTH[i] + DEPTH[j]);
                break;
            }
        }
        return Math.min(10000, sum);
    }
    private static boolean shared(int s) { if (s == 0) return false; for (int x : B) if (x == s) return true; return false; }
    private static boolean sharedA(int s) { if (s == 0) return false; for (int x : A) if (x == s) return true; return false; }

    /** Called at birth: the baby's four grandparents are its parents' parents. */
    public static void born(World w, int c, int m, int f) {
        int g = c * 4;
        w.gpSer[g]     = m >= 0 ? w.momSerial[m] : 0;
        w.gpSer[g + 1] = m >= 0 ? w.dadSerial[m] : 0;
        w.gpSer[g + 2] = f >= 0 ? w.momSerial[f] : 0;
        w.gpSer[g + 3] = f >= 0 ? w.dadSerial[f] : 0;
    }

    /** Is x a child of one of y's grandparents (but not y's parent)? */
    static boolean childOfGrandparent(World w, int x, int y) {
        if (w.serial[x] == w.momSerial[y] || w.serial[x] == w.dadSerial[y]) return false;
        for (int k = 0; k < 4; k++) {
            int g = w.gpSer[y * 4 + k];
            if (g != 0 && (w.momSerial[x] == g || w.dadSerial[x] == g)) return true;
        }
        return false;
    }

    /** The word for b, seen from a ("brother", "cousin", ...), or "" if not close kin. */
    public static String word(World w, int a, int b) {
        boolean male = w.sex[b] == meatbox.core.Config.SEX_M;
        if (w.momSerial[a] == w.serial[b]) return "mother";
        if (w.dadSerial[a] == w.serial[b]) return "father";
        if (w.momSerial[b] == w.serial[a] || w.dadSerial[b] == w.serial[a]) return male ? "son" : "daughter";
        int r = r(w, a, b);
        if (r >= PARENT) return male ? "brother" : "sister";
        for (int k = 0; k < 4; k++) if (w.gpSer[a * 4 + k] == w.serial[b]) return male ? "grandfather" : "grandmother";
        for (int k = 0; k < 4; k++) if (w.gpSer[b * 4 + k] == w.serial[a]) return male ? "grandson" : "granddaughter";
        if (r >= HALF) {
            if (childOfGrandparent(w, b, a)) return male ? "uncle" : "aunt";
            if (childOfGrandparent(w, a, b)) return male ? "nephew" : "niece";
            return male ? "half-brother" : "half-sister";
        }
        if (r >= COUSIN) return "cousin";
        return "";
    }
}
