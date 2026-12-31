package meatbox.pathogen;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;

/**
 * =============================================================================
 *  STRAINS  -  every lineage of every catching disease, and how they change.
 * =============================================================================
 *  A strain is a row in the World's strain table (w.st*):
 *
 *    stCond    the catalogue condition it causes
 *    stAnti    32 "coat" bits. Bit k set = the strain shows an epitope that
 *              HLA type k can present to the immune system (Genome.hla).
 *              Old immunity recognises a strain whose coat is close enough
 *              to one it has seen (Profiles.cross).
 *    stVir     virulence, 1000 = as the catalogue says. Scales the damage,
 *              bleeding and blood infection a case does each day.
 *    stTrans   transmissibility, 1000 = the profile's r0.
 *    stParent, stBorn, stCases, stLive, stSerial, stOrigin (Spillover animal, -1)
 *
 *  Mutation happens when a strain passes to someone new (Profiles.mu): one
 *  coat bit flips - more often one the last host's HLA could present (the
 *  immune system selects escape mutants, as in HIV and influenza) - and
 *  virulence takes a random step. Transmissibility rides on virulence with a
 *  square-root trade-off (more germs in the body: more spread, more harm;
 *  Anderson and May 1982). Nothing says which way virulence should go: a
 *  strain that puts people to bed or kills them quickly meets fewer people,
 *  and one that is too mild spreads too little. Selection finds the balance.
 *
 *  The "reservoir" strain of each profile is what circulates in the wider
 *  world; cases brought in from outside carry it. Its coat drifts monthly.
 *
 *  Dead strains (no live cases, not a reservoir) are recycled.
 */
public final class Strains {
    private Strains() {}

    public static final int MAX = 2048;           // strain slots; 0 is never used
    public static final int VIR_MIN = 150, VIR_MAX = 6000;

    /** A new strain row. Returns its id, or 0 if the table is full. */
    public static int create(World w, int cond, int parent, int anti, int vir, int trans, int origin) {
        int s = 0;
        for (int k = 0; k < MAX - 1; k++) {
            int i = 1 + (w.stNext + k) % (MAX - 1);
            if (w.stCond[i] == 0 && w.stSerial[i] == 0 || free(w, i)) { s = i; break; }
        }
        if (s == 0) return 0;
        w.stNext = s;
        w.stCond[s] = (char) cond;
        w.stParent[s] = (char) parent;
        w.stAnti[s] = anti;
        w.stVir[s] = (short) Math.max(VIR_MIN, Math.min(VIR_MAX, vir));
        w.stTrans[s] = (short) Math.max(100, Math.min(8000, trans));
        w.stBorn[s] = w.day;
        w.stCases[s] = 0;
        w.stLive[s] = 0;
        w.stSerial[s] = ++w.strainSerial;
        w.stOrigin[s] = (short) origin;
        w.strainsMade++;
        return s;
    }

    /** Is slot i free to reuse: no live cases and nobody's reservoir? */
    static boolean free(World w, int i) {
        if (w.stLive[i] > 0) return false;
        for (int r = 0; r < w.resStrain.length; r++) if (w.resStrain[r] == i) return false;
        return w.day - w.stBorn[i] > 30;              // keep a month for the reports
    }

    /** Mutate on passing from a host (whose HLA types are hla): a child strain, or s itself. */
    public static int maybeMutate(World w, Rng r, int s, Profiles.Prof f, int hla) {
        if (r.next32() >= f.mu32) return s;
        int anti = w.stAnti[s];
        int bit;
        int a1 = hla & 0x1F, a2 = (hla >>> 8) & 0x1F;
        long pick = r.next32();
        if (pick < 0x80000000L && ((anti >>> a1) & 1) != 0) bit = a1;               // escape the host's first HLA type
        else if (pick < 0xC0000000L && ((anti >>> a2) & 1) != 0) bit = a2;          // or its second
        else bit = r.below(32);                                                    // or a random change
        anti ^= 1 << bit;
        // virulence: a log-normal step (sd ~ 0.18), transmissibility follows its square root, plus a little noise
        double step = Math.exp(0.18 * gauss(r));
        int vir = (int) Math.round(w.stVir[s] * step * settle(w.stVir[s]));
        int trans = (int) Math.round(w.stTrans[s] * Math.sqrt(step) * Math.exp(0.05 * gauss(r)) * settle(w.stTrans[s]));
        int c = create(w, w.stCond[s], s, anti, vir, trans, w.stOrigin[s]);
        if (c == 0) return s;
        w.mutations++;
        return c;
    }

    /**
     * The trade-off that keeps a germ near its usual self [src~ Anderson and May 1982]: a strain far
     * worse (or more catching) than its kind lays its hosts low or runs out of them, so its offspring
     * lean back toward 1,000 = normal. Without it a common cold in a town of 300 climbed to six times its
     * virulence and killed most of the town. SETTLE = how much of the way back each mutation goes. [tune]
     * At 0.15 the cold still reached five times in towns of 1,000 after 75 years and took half the babies.
     */
    static double settle(int v) { return Math.pow(1000.0 / Math.max(1, v), SETTLE); }
    static final double SETTLE = 0.45;

    /** Monthly drift of the wider world's strain of a profile (antigenic drift outside the band). */
    public static void driftReservoirs(World w) {
        Rng r = w.rng;
        for (int i = 0; i < Profiles.N; i++) {
            Profiles.Prof f = Profiles.TABLE[i];
            int s = w.resStrain[i];
            if (s == 0 || f.drift32 == 0 || r.next32() >= f.drift32) continue;
            int c = create(w, w.stCond[s], s, w.stAnti[s] ^ (1 << r.below(32)), w.stVir[s], w.stTrans[s], -1);
            if (c != 0) w.resStrain[i] = (char) c;
        }
    }

    /** The first reservoir strain of each profile: a random coat with about half the epitopes. */
    public static void start(World w) {
        Profiles.link();
        java.util.SplittableRandom r = new java.util.SplittableRandom(w.seed ^ 0x5354524EL);
        for (int i = 0; i < Profiles.N; i++) {
            Profiles.Prof f = Profiles.TABLE[i];
            if (f.imp == 0) continue;                         // spillover templates have no outside reservoir
            w.resStrain[i] = (char) create(w, f.condId, 0, r.nextInt(), 1000, 1000, -1);
        }
    }

    /** A roughly normal draw, mean 0 and sd 1 (sum of four uniforms, rescaled). */
    static double gauss(Rng r) {
        double s = 0;
        for (int i = 0; i < 4; i++) s += r.next32() / 4294967296.0;
        return (s - 2) * 1.732;                               // ~N(0, 1)
    }

    /** "Influenza 87.3": the condition, the year the strain arose, its serial. */
    public static String name(World w, int s) {
        if (s == 0) return "-";
        String base = w.stOrigin[s] >= 0 ? Spillover.name(w, s) : Afflictions.TABLE[w.stCond[s]].name;
        return base + " (y" + (w.stBorn[s] / 365) + " #" + w.stSerial[s] + ")";
    }
}
