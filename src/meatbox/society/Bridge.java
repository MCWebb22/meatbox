package meatbox.society;

import meatbox.core.World;

/**
 * =============================================================================
 *  BRIDGE  -  calls into the genetics and know-how code that other parts of the
 *             project are building at the same time.
 * =============================================================================
 *  These now call the real code (body/Genes, knowledge/Know); groupLookDistance is
 *  still estimated from culture and time apart. The agreed names and meanings:
 *    Genes.lookDistance(w, a, b)          0..10000 how different two people look
 *    Genes.immigrant(w, p, b)             a newcomer from band b gets b's genes
 *    Genes.bandFounded(w, newB, parentB)  a new band's gene pool (parentB -1 = split from us)
 *    Genes.bandMerged(w, into, from, x)   a band absorbed (into -1 = into us)
 *    Know.bandFounded(w, newB, parentB)   a new band's know-how
 */
public final class Bridge {
    private Bridge() {}

    /** How different two of our people look, 0..10000 (their genes). */
    public static int lookDistance(World w, int a, int b) { return meatbox.body.Genes.lookDistance(w, a, b); }

    /** How different two groups look on average (g = -1 us), 0..10000. Stand-in: grows with
     *  how long their peoples have been apart, the way neutral genes drift. */
    public static int groupLookDistance(World w, int g, int h) {
        int eg = g < 0 ? w.usEth : w.bandEth[g], eh = h < 0 ? w.usEth : w.bandEth[h];
        if (eg == eh) return 300;
        int d = Culture.distance(w, g, h);
        return Math.min(10000, 800 + d * 20);
    }

    /** Neighbours.newcomer already gives a newcomer their band's genes; nothing more to do. */
    public static void immigrant(World w, int p, int b) {}
    /** A new band split off parentB: its gene pool and know-how start as the parent's. */
    public static void bandFounded(World w, int newB, int parentB) {
        meatbox.body.Genes.bandFounded(w, newB, parentB);
        meatbox.knowledge.Know.bandFounded(w, newB, parentB);
    }
    /** Band `from` merged into `into` (share10000 of the result is from `from`): the gene pools mix. */
    public static void bandMerged(World w, int into, int from, int share10000) {
        meatbox.body.Genes.bandMerged(w, into, from, share10000);
    }
}
