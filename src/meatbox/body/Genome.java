package meatbox.body;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.people.Cultures;

/**
 * =============================================================================
 *  GENOME  -  the genes behind looks, height, milk, immunity and ancestry.
 * =============================================================================
 *  Genes.java holds the disease genes (liability families and Mendelian
 *  disorders). This file adds a small diploid genome of 128 two-allele loci per
 *  person, packed in four longs (w.geno):
 *
 *     [0] trait loci from the mother   [1] neutral markers from the mother
 *     [2] trait loci from the father   [3] neutral markers from the father
 *
 *  A bit is 1 when that copy carries the DERIVED allele (the "light", "blue",
 *  "red", "persistent"... one in the table below). Loci are unlinked: each
 *  child copy is a random mix of the parent's two copies (free recombination),
 *  and rare new mutations flip a bit.
 *
 *  TRAIT LOCI (real genes; effect sizes simplified):
 *    skin    10 pigment loci, additive (SLC24A5, SLC45A2, TYR, OCA2, HERC2,
 *            KITLG, ASIP, TYRP1, IRF4, MFSD12) [src~ Crawford 2017; Ju & Mathieson 2021]
 *    eyes    HERC2 rs12913832 (blue when two copies), SLC24A4, OCA2 [src~ Sturm 2008]
 *    hair    MC1R loss of function (red, recessive), KITLG rs12821256 (blond),
 *            EDAR 370A (thick straight), TCHH (wavy), 4 curl loci [guess] stand-ins
 *    height  16 loci of +-0.8 cm stand in for thousands of tiny ones [tune];
 *            hungry childhood months stunt (w.stunt)
 *    milk    LCT -13910T lactase persistence, dominant [src] Itan 2009: arose ~7,500 BP
 *    immune  CCR5-delta32 (HIV can't enter, homozygous) [src], FUT2 non-secretor
 *            (homozygous resist norovirus) [src~ Lindesmith 2003]
 *    face    8 loci [guess] standing for nose, lips, brow and eyelid shape genes
 *
 *  64 NEUTRAL MARKERS do nothing; they drift. Genes.kinDistance compares them:
 *  close kin share more, bands that stop marrying drift apart. That is how
 *  "peoples" form in the sim: nobody assigns them.
 *
 *  HLA: two of 32 class-I types per person (w.hla). A strain whose epitopes the
 *  person's HLA types can present is cleared faster (pathogen/Contagion);
 *  heterozygotes present more, and pathogens evolve away from the common types,
 *  so rare types win - frequency-dependent selection emerges, nothing forces it.
 *
 *  ANCESTRY (w.anc): share of descent from each of NANC founding populations
 *  (0 = our founders, 1..3 = the first three neighbouring bands), averaged
 *  from the parents. LINEAGES: mitochondrial (mother to child) and Y (father
 *  to son) haplogroups with numbered sub-branches from new mutations.
 *
 *  STARTING FREQUENCIES are for about 20,000 BCE (Config.START_YEAR), from
 *  ancient DNA where known [src~]: European hunter-gatherers then had dark
 *  skin and often blue eyes (La Brana 1, Olalde 2014), nobody digested milk
 *  as an adult, and light-skin SLC24A5/SLC45A2 alleles were still rare in
 *  Europe (they spread with farmers, Mathieson 2015). The world's region comes
 *  from the tribe's naming tradition (people/Cultures).
 *
 *  Random numbers come from w.geneRng, so adding the genome did not move w.rng.
 */
public final class Genome {
    private Genome() {}

    public static final int GENO_W = 4;
    public static final int NANC = 4;              // founding populations tracked in ancestry
    public static final int MAX_BANDS = Config.MAX_BANDS;   // per-band arrays, one slot per society band
    public static final int NLOC = 128;            // 64 trait + 64 neutral
    public static final int NHLA = 32;
    public static final int HAP_POOL = 8;          // lineages kept per band

    // ---- trait loci (bit numbers in word 0 / 2) -------------------------------------------
    public static final int L_SLC24A5 = 0, L_SLC45A2 = 1, L_TYR = 2, L_OCA2 = 3, L_HERC2 = 4, L_KITLG = 5,
        L_ASIP = 6, L_TYRP1 = 7, L_IRF4 = 8, L_MFSD12 = 9, L_SLC24A4 = 10, L_MC1R = 11, L_BLOND = 12,
        L_EDAR = 13, L_TCHH = 14, L_CURL = 15 /* ..18 */, L_HEIGHT = 19 /* ..34 */, L_LCT = 35,
        L_CCR5 = 36, L_FUT2 = 37, L_FACE = 38 /* ..45 */, NTRAIT = 46;
    public static final int NCURL = 4, NHEIGHT = 16, NFACE = 8;

    public static final String[] LOCUS = new String[NTRAIT];
    static {
        String[] named = {"SLC24A5 (skin)", "SLC45A2 (skin)", "TYR (skin)", "OCA2 (skin, eyes)", "HERC2 (blue eyes)",
            "KITLG (skin)", "ASIP (skin)", "TYRP1 (skin)", "IRF4 (skin, hair)", "MFSD12 (skin)", "SLC24A4 (eyes, hair)",
            "MC1R (red hair)", "KITLG-blond (hair)", "EDAR 370A (straight hair)", "TCHH (wavy hair)"};
        System.arraycopy(named, 0, LOCUS, 0, named.length);
        for (int i = 0; i < NCURL; i++) LOCUS[L_CURL + i] = "curl " + (i + 1);
        for (int i = 0; i < NHEIGHT; i++) LOCUS[L_HEIGHT + i] = "height " + (i + 1);
        LOCUS[L_LCT] = "LCT -13910T (lactase persistence)";
        LOCUS[L_CCR5] = "CCR5-delta32 (HIV resistance)";
        LOCUS[L_FUT2] = "FUT2 non-secretor (norovirus resistance)";
        for (int i = 0; i < NFACE; i++) LOCUS[L_FACE + i] = "face " + (i + 1);
    }

    /** Skin: melanin = SKIN_DARK - sum(weight x light copies). Weights [tune], ordered by known effect size. */
    static final int SKIN_DARK = 9500;
    static final int[] SKIN_LOCI = {L_SLC24A5, L_SLC45A2, L_TYR, L_OCA2, L_HERC2, L_KITLG, L_ASIP, L_TYRP1, L_IRF4, L_MFSD12};
    static final int[] SKIN_W    = {1000,      800,       300,   400,    250,     250,     250,    250,     250,    500};

    // ---- starting frequencies of the derived allele, by region (Cultures.REGION order) ----------------
    //                                   Europe NearEast Africa SAsia EAsia Americas Oceania      [src~] ~20,000 BCE
    static final double[][] Q = new double[NTRAIT][];
    /** Sets locus `locus`'s starting allele frequency in each source region (columns as in REGION_NAME). */
    static void q(int locus, double... byRegion) { Q[locus] = byRegion; }
    static {
        q(L_SLC24A5, .10, .30, .00, .20, .00, .00, .00);   // Ju & Mathieson 2021: rare in Upper Palaeolithic Europe
        q(L_SLC45A2, .05, .10, .00, .05, .00, .00, .00);
        q(L_TYR,     .05, .10, .00, .05, .00, .00, .00);
        q(L_OCA2,    .05, .05, .00, .05, .40, .10, .00);   // His615Arg: East Asian lightening
        q(L_HERC2,   .60, .05, .00, .02, .00, .00, .00);   // blue eyes already common in western hunter-gatherers
        q(L_KITLG,   .60, .60, .05, .50, .60, .60, .40);
        q(L_ASIP,    .10, .05, .00, .05, .05, .05, .05);
        q(L_TYRP1,   .30, .20, .05, .20, .20, .20, .10);
        q(L_IRF4,    .10, .02, .00, .00, .00, .00, .00);
        q(L_MFSD12,  1.0, 1.0, .40, .90, 1.0, 1.0, .70);   // the darker allele is common in Africa and Melanesia
        q(L_SLC24A4, .20, .05, .00, .02, .00, .00, .00);
        q(L_MC1R,    .05, .02, .00, .00, .00, .00, .00);
        q(L_BLOND,   .05, .01, .00, .00, .00, .00, .00);
        q(L_EDAR,    .00, .00, .00, .02, .60, .60, .00);   // Kamberov 2013: arose ~30,000 BP in East Asia
        q(L_TCHH,    .30, .30, .10, .10, .05, .05, .10);
        for (int i = 0; i < NCURL; i++) q(L_CURL + i, .10, .15, .80, .20, .02, .02, .70);
        for (int i = 0; i < NHEIGHT; i++) q(L_HEIGHT + i, .55, .50, .55, .40, .40, .40, .45);
        q(L_LCT,     .00, .00, .00, .00, .00, .00, .00);   // Itan 2009: first persistence alleles ~7,500 BP
        q(L_CCR5,    .03, .01, .00, .00, .00, .00, .00);   // [src~] present in Mesolithic Europe at low frequency
        q(L_FUT2,    .45, .45, .45, .40, .45, .20, .40);
        // face loci: [guess] region-specific, drawn once from a fixed generator
        java.util.SplittableRandom r = new java.util.SplittableRandom(0xFACEL);
        for (int i = 0; i < NFACE; i++) {
            double[] v = new double[Cultures.NREGION];
            for (int k = 0; k < v.length; k++) v[k] = 0.05 + 0.9 * r.nextDouble();
            Q[L_FACE + i] = v;
        }
    }
    /** Neutral markers: a shared ancestral frequency, then each region drifts from it (Balding-Nichols, F = 0.12) [tune]. */
    static final double[][] QN = new double[64][Cultures.NREGION];
    static final double[][] QHLA = new double[Cultures.NREGION][NHLA];
    static {
        java.util.SplittableRandom r = new java.util.SplittableRandom(0x6E757472L);
        for (int i = 0; i < 64; i++) {
            double p = 0.1 + 0.8 * r.nextDouble();
            for (int k = 0; k < Cultures.NREGION; k++) QN[i][k] = balding(r, p, 0.12);
        }
        for (int k = 0; k < Cultures.NREGION; k++) {        // HLA: skewed, a few common types per region
            double s = 0;
            for (int a = 0; a < NHLA; a++) { double v = Math.pow(r.nextDouble(), 3); QHLA[k][a] = v; s += v; }
            for (int a = 0; a < NHLA; a++) QHLA[k][a] /= s;
        }
    }

    /** Draw a frequency around p with drift F (beta with mean p, variance F p (1-p)); approximated by a clamped normal. */
    static double balding(java.util.SplittableRandom r, double p, double f) {
        double sd = Math.sqrt(f * p * (1 - p));
        double g = 0; for (int i = 0; i < 12; i++) g += r.nextDouble(); g -= 6;
        return Math.max(0.01, Math.min(0.99, p + sd * g));
    }

    // ---- lineages: haplogroups by region at ~20,000 BCE [src~] (later ones arise as sub-branches) ----
    public static final String[] MT = {"U5", "U2", "N1", "R0", "J", "L0", "L1", "L2", "L3", "M", "R", "U7", "D", "B", "F", "M7",
                                       "A", "C", "X", "P", "Q"};
    public static final String[] Y  = {"I", "C1a", "F", "E1b1b", "J", "G", "T", "A", "B", "E1b1a", "H", "L", "R2", "O", "C2", "N",
                                       "Q", "S", "M"};
    static final int[][] MT_REG = {{0, 1, 2}, {2, 3, 4, 11}, {5, 6, 7, 8}, {9, 10, 11, 1}, {12, 13, 14, 15}, {16, 13, 17, 12, 18}, {19, 20, 9}};
    static final int[][] Y_REG  = {{0, 1, 2}, {3, 4, 5, 6}, {7, 8, 9, 3}, {10, 11, 12, 2}, {13, 14, 15}, {16, 14}, {14, 17, 18}};
    /** Lineage as a char: top 5 bits = haplogroup, low 11 bits = sub-branch number (0 = the root). */
    public static String hapName(int h, boolean y) {
        String[] t = y ? Y : MT;
        int g = h >>> 11, sub = h & 0x7FF;
        String base = g < t.length ? t[g] : "?";
        return sub == 0 ? base : base + "-" + sub;
    }

    // =====================================================================================
    //  WORLD START: our region, each band's frequencies
    // =====================================================================================
    public static int region(World w) { return Cultures.ALL.get(w.tribeFam).region(); }
    /** The source region (REGION_NAME index) of band b's people, from its naming culture. */
    static int bandRegion(World w, int b) { return Cultures.ALL.get(w.bandFam[Math.min(b, w.bandFam.length - 1)] & 0xFF).region(); }

    /** Our founders' frequencies (region + a little local drift), then each neighbouring band's. Called before the founders are made. */
    public static void start(World w) {
        java.util.SplittableRandom r = new java.util.SplittableRandom(w.seed ^ 0x47454E45L);
        int reg = region(w);
        for (int l = 0; l < NLOC; l++) w.homeQ[l] = (char) (65535 * balding(r, baseQ(l, reg), 0.02));
        for (int a = 0; a < NHLA; a++) w.homeHla[a] = (char) (65535 * QHLA[reg][a]);
        for (int b = 0; b < Config.NEIGHBOURS && b < MAX_BANDS; b++) {
            int br = bandRegion(w, b);
            for (int l = 0; l < NLOC; l++) w.bandQ[b * NLOC + l] = (char) (65535 * balding(r, baseQ(l, br), 0.03));
            for (int a = 0; a < NHLA; a++) w.bandHla[b * NHLA + a] = (char) (65535 * QHLA[br][a]);
            if (b + 1 < NANC) w.bandAnc[b * NANC + b + 1] = (byte) 255;
            for (int k = 0; k < HAP_POOL; k++) {
                w.bandMt[b * HAP_POOL + k] = (char) (MT_REG[br][r.nextInt(MT_REG[br].length)] << 11);
                w.bandYHap[b * HAP_POOL + k]  = (char) (Y_REG[br][r.nextInt(Y_REG[br].length)] << 11);
            }
        }
    }
    /** Starting frequency of locus l in region reg: trait loci from Q, neutral markers from QN, else 0.5. */
    static double baseQ(int l, int reg) {
        if (l < 64) return l < NTRAIT ? Q[l][reg] : 0.5;
        return QN[l - 64][reg];
    }
    /** Start frequencies with tiny regional drift can't create an allele that is absent: keep zeros at zero. */

    // =====================================================================================
    //  PEOPLE: founders, immigrants, children
    // =====================================================================================
    /** A founder of our band: genome from our founding frequencies, ancestry all ours. */
    public static void founder(World w, int p) {
        Rng r = w.geneRng;
        int g = p * GENO_W;
        for (int c = 0; c < 2; c++) {
            w.geno[g + 2 * c]     = drawWord(r, w.homeQ, 0);
            w.geno[g + 2 * c + 1] = drawWord(r, w.homeQ, 64);
        }
        w.hla[p] = (char) (drawHla(r, w.homeHla, 0) | drawHla(r, w.homeHla, 0) << 8);
        for (int k = 0; k < NANC; k++) w.anc[p * NANC + k] = (byte) (k == 0 ? 255 : 0);
        int reg = region(w);
        w.mtHap[p] = (char) (MT_REG[reg][r.below(MT_REG[reg].length)] << 11);
        w.yHap[p] = w.sex[p] == Config.SEX_M ? (char) (Y_REG[reg][r.below(Y_REG[reg].length)] << 11) : 0;
        w.stunt[p] = 0;
    }

    /** A newcomer from band b: genome from that band's frequencies, ancestry the band's mix. */
    public static void immigrant(World w, int p, int b) {
        if (b < 0 || b >= MAX_BANDS) { founder(w, p); return; }
        Rng r = w.geneRng;
        int g = p * GENO_W;
        for (int c = 0; c < 2; c++) {
            w.geno[g + 2 * c]     = drawWord(r, w.bandQ, b * NLOC);
            w.geno[g + 2 * c + 1] = drawWord(r, w.bandQ, b * NLOC + 64);
        }
        w.hla[p] = (char) (drawHla(r, w.bandHla, b * NHLA) | drawHla(r, w.bandHla, b * NHLA) << 8);
        boolean any = false;
        for (int k = 0; k < NANC; k++) { w.anc[p * NANC + k] = w.bandAnc[b * NANC + k]; any |= w.bandAnc[b * NANC + k] != 0; }
        if (!any) w.anc[p * NANC] = (byte) 255;
        w.mtHap[p] = w.bandMt[b * HAP_POOL + r.below(HAP_POOL)];
        w.yHap[p] = w.sex[p] == Config.SEX_M ? w.bandYHap[b * HAP_POOL + r.below(HAP_POOL)] : 0;
    }

    /** Child c of m and f (f < 0: an unknown father, drawn from our founding frequencies). */
    public static void inherit(World w, int c, int m, int f) {
        Rng r = w.geneRng;
        int gc = c * GENO_W, gm = m * GENO_W;
        for (int k = 0; k < 2; k++) w.geno[gc + k] = gamete(r, w.geno[gm + k], w.geno[gm + k + 2], k == 1);
        if (f >= 0) {
            int gf = f * GENO_W;
            for (int k = 0; k < 2; k++) w.geno[gc + 2 + k] = gamete(r, w.geno[gf + k], w.geno[gf + k + 2], k == 1);
        } else {
            w.geno[gc + 2] = drawWord(r, w.homeQ, 0);
            w.geno[gc + 3] = drawWord(r, w.homeQ, 64);
        }
        int hm = (w.hla[m] >>> (8 * (int) (r.next32() & 1))) & 0xFF;
        int hf = f >= 0 ? (w.hla[f] >>> (8 * (int) (r.next32() & 1))) & 0xFF : drawHla(r, w.homeHla, 0);
        w.hla[c] = (char) (hm | hf << 8);
        for (int k = 0; k < NANC; k++) {
            int a = w.anc[m * NANC + k] & 0xFF, b = f >= 0 ? w.anc[f * NANC + k] & 0xFF : (k == 0 ? 255 : 0);
            w.anc[c * NANC + k] = (byte) ((a + b + 1) / 2);
        }
        w.mtHap[c] = branch(r, w.mtHap[m]);
        w.yHap[c] = w.sex[c] == Config.SEX_M ? (f >= 0 && w.yHap[f] != 0 ? branch(r, w.yHap[f]) : w.yHap[c]) : 0;
        w.stunt[c] = 0;
    }

    static final long MUT_NEUTRAL32 = (long) (0.02 * 4294967296.0);    // [tune] one marker flips in 2% of gametes (microsatellite-like)
    static final long MUT_TRAIT32 = (long) (0.0002 * 4294967296.0);    // [tune] a trait locus flips in 0.02% (keeps new alleles possible)
    static final long BRANCH32 = (long) (0.02 * 4294967296.0);         // [tune] a lineage gains a new numbered sub-branch

    /** One copy passed on: a random mix of the parent's two copies, plus a rare mutation. */
    static long gamete(Rng r, long a, long b, boolean neutral) {
        long mask = (r.next32() << 32) | r.next32();
        long g = (a & mask) | (b & ~mask);
        if (r.next32() < (neutral ? MUT_NEUTRAL32 : MUT_TRAIT32)) g ^= 1L << r.below(neutral ? 64 : NTRAIT);
        return g;
    }

    /**
     * Rarely (BRANCH32), a lineage number grows a new sub-branch as it is passed on; maxed-out numbers stay.
     */
    static char branch(Rng r, char h) {
        if (r.next32() >= BRANCH32 || (h & 0x7FF) == 0x7FF) return h;
        return (char) ((h & 0xF800) | (((h & 0x7FF) * 3 + 1 + r.below(3)) & 0x7FF));   // a new branch number from the old
    }

    /** 64 loci drawn at once: bit i is set with probability q[off + i] / 65536. */
    static long drawWord(Rng r, char[] q, int off) {
        long v = 0;
        for (int i = 0; i < 64; i++) if ((r.next32() >>> 16) < q[off + i]) v |= 1L << i;
        return v;
    }

    /** One HLA allele drawn from the frequencies q[off..off+NHLA); 0 if they are all zero. */
    static int drawHla(Rng r, char[] q, int off) {
        long x = r.next32() >>> 16, acc = 0, tot = 0;
        for (int a = 0; a < NHLA; a++) tot += q[off + a];
        if (tot == 0) return 0;
        x = x * tot >>> 16;
        for (int a = 0; a < NHLA; a++) { acc += q[off + a]; if (x < acc) return a; }
        return NHLA - 1;
    }

    // =====================================================================================
    //  BANDS: drift, gene flow, splits and mergers
    // =====================================================================================
    /** Once a year: each band's frequencies drift (Wright-Fisher, Ne ~ a third of its head count). */
    public static void yearly(World w, int nBands) {
        Rng r = w.geneRng;
        for (int b = 0; b < nBands && b < MAX_BANDS; b++) {
            if (w.bandPop[b] <= 0) continue;                   // died out or absorbed: the pool is history
            int ne = Math.max(4, w.bandPop[b] / 3);
            for (int l = 0; l < NLOC; l++) {
                int i = b * NLOC + l;
                double p = w.bandQ[i] / 65535.0;
                double sd = Math.sqrt(p * (1 - p) / (2.0 * ne));
                double g = (r.next32() + r.next32() + r.next32() - 3 * 2147483648.0) / 2147483648.0;   // ~N(0, 1)
                w.bandQ[i] = (char) Math.max(0, Math.min(65535, Math.round(65535 * (p + sd * g))));
            }
        }
    }

    /** Someone of ours moves to band b: their genes join its pool (gene flow). */
    public static void emigrant(World w, int p, int b) {
        if (b < 0 || b >= MAX_BANDS) return;
        int n = Math.max(2, 2 * w.bandPop[b]);
        int g = p * GENO_W;
        for (int l = 0; l < NLOC; l++) {
            int word = l < 64 ? 0 : 1, bit = l & 63;
            int copies = (int) ((w.geno[g + word] >>> bit) & 1) + (int) ((w.geno[g + word + 2] >>> bit) & 1);
            int i = b * NLOC + l;
            w.bandQ[i] = (char) Math.max(0, Math.min(65535, w.bandQ[i] + (copies * 32767 - w.bandQ[i]) / n));
        }
        for (int k = 0; k < NANC; k++) {
            int i = b * NANC + k;
            w.bandAnc[i] = (byte) Math.max(0, Math.min(255, (w.bandAnc[i] & 0xFF) + ((w.anc[p * NANC + k] & 0xFF) - (w.bandAnc[i] & 0xFF)) / Math.max(1, w.bandPop[b])));
        }
        if (w.sex[p] == Config.SEX_F) w.bandMt[b * HAP_POOL + w.geneRng.below(HAP_POOL)] = w.mtHap[p];
        else w.bandYHap[b * HAP_POOL + w.geneRng.below(HAP_POOL)] = w.yHap[p];
    }

    /** A new band split off from parent band (or from us when parent < 0): it starts with the parent's pool. */
    public static void bandFounded(World w, int nb, int parent) {
        if (nb < 0 || nb >= MAX_BANDS) return;
        if (parent >= 0 && parent < MAX_BANDS) {
            System.arraycopy(w.bandQ, parent * NLOC, w.bandQ, nb * NLOC, NLOC);
            System.arraycopy(w.bandHla, parent * NHLA, w.bandHla, nb * NHLA, NHLA);
            System.arraycopy(w.bandAnc, parent * NANC, w.bandAnc, nb * NANC, NANC);
            System.arraycopy(w.bandMt, parent * HAP_POOL, w.bandMt, nb * HAP_POOL, HAP_POOL);
            System.arraycopy(w.bandY, parent * HAP_POOL, w.bandY, nb * HAP_POOL, HAP_POOL);
            return;
        }
        ourPool(w, nb);
    }

    /** Band 'from' merges into band 'into' (into < 0: its people joined us), share10000 = their part of the result. */
    public static void bandMerged(World w, int into, int from, int share10000) {
        if (from < 0 || from >= MAX_BANDS || into >= MAX_BANDS || into < 0) return;   // into us: the newcomers carry their own genomes
        for (int l = 0; l < NLOC; l++) {
            int i = into * NLOC + l;
            w.bandQ[i] = (char) ((w.bandQ[i] * (long) (10000 - share10000) + w.bandQ[from * NLOC + l] * (long) share10000) / 10000);
        }
        for (int a = 0; a < NHLA; a++) {
            int i = into * NHLA + a;
            w.bandHla[i] = (char) ((w.bandHla[i] * (long) (10000 - share10000) + w.bandHla[from * NHLA + a] * (long) share10000) / 10000);
        }
        for (int k = 0; k < NANC; k++) {
            int i = into * NANC + k;
            w.bandAnc[i] = (byte) (((w.bandAnc[i] & 0xFF) * (10000 - share10000) + (w.bandAnc[from * NANC + k] & 0xFF) * share10000) / 10000);
        }
        for (int k = 0; k < HAP_POOL * share10000 / 10000; k++) {
            w.bandMt[into * HAP_POOL + k] = w.bandMt[from * HAP_POOL + k];
            w.bandYHap[into * HAP_POOL + k] = w.bandYHap[from * HAP_POOL + k];
        }
    }

    /** Write our living people's allele frequencies into band slot nb. */
    static void ourPool(World w, int nb) {
        int[] cnt = new int[NLOC];
        int[] hla = new int[NHLA];
        long[] anc = new long[NANC];
        int n = 0, mt = 0, y = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            n++;
            int g = p * GENO_W;
            for (int l = 0; l < NLOC; l++) {
                int word = l < 64 ? 0 : 1, bit = l & 63;
                cnt[l] += (int) ((w.geno[g + word] >>> bit) & 1) + (int) ((w.geno[g + word + 2] >>> bit) & 1);
            }
            hla[w.hla[p] & 0xFF]++; hla[(w.hla[p] >>> 8) & 0xFF]++;
            for (int k = 0; k < NANC; k++) anc[k] += w.anc[p * NANC + k] & 0xFF;
            if (mt < HAP_POOL) w.bandMt[nb * HAP_POOL + mt++] = w.mtHap[p];
            if (y < HAP_POOL && w.sex[p] == Config.SEX_M) w.bandYHap[nb * HAP_POOL + y++] = w.yHap[p];
        }
        if (n == 0) return;
        for (int l = 0; l < NLOC; l++) w.bandQ[nb * NLOC + l] = (char) (65535L * cnt[l] / (2 * n));
        for (int a = 0; a < NHLA; a++) w.bandHla[nb * NHLA + a] = (char) (65535L * hla[a] / (2 * n));
        for (int k = 0; k < NANC; k++) w.bandAnc[nb * NANC + k] = (byte) (anc[k] / n);
    }

    // =====================================================================================
    //  READING A GENOME
    // =====================================================================================
    public static int copies(World w, int p, int locus) {
        int g = p * GENO_W;
        int word = locus < 64 ? 0 : 1, bit = locus & 63;
        return (int) ((w.geno[g + word] >>> bit) & 1) + (int) ((w.geno[g + word + 2] >>> bit) & 1);
    }

    /** Melanin index 0 (very fair) .. 10000 (very dark). */
    public static int skin(World w, int p) {
        int m = SKIN_DARK;
        for (int i = 0; i < SKIN_LOCI.length; i++) m -= SKIN_W[i] * copies(w, p, SKIN_LOCI[i]);
        if (Genes.affected(w, p, Genes.M_ALBINISM)) m = 0;
        return Math.max(0, Math.min(10000, m));
    }

    public static final int EYE_DARK = 0, EYE_BROWN = 1, EYE_HAZEL = 2, EYE_GREEN = 3, EYE_BLUE = 4, EYE_GREY = 5;
    public static final String[] EYE_NAME = {"dark brown", "brown", "hazel", "green", "blue", "grey"};
    /** Eye colour (EYE_ index) from HERC2 and its modifier loci; albinism gives blue. */
    public static int eye(World w, int p) {
        int herc = copies(w, p, L_HERC2), mod = copies(w, p, L_SLC24A4) + copies(w, p, L_OCA2) + copies(w, p, L_IRF4);
        if (Genes.affected(w, p, Genes.M_ALBINISM)) return EYE_BLUE;
        if (herc == 2) return mod >= 2 ? EYE_GREY : EYE_BLUE;
        if (herc == 1 && mod >= 2) return EYE_GREEN;
        if (herc == 1 || mod >= 2) return EYE_HAZEL;
        return skin(w, p) > 7000 ? EYE_DARK : EYE_BROWN;
    }

    public static final int HAIR_BLACK = 0, HAIR_DARK = 1, HAIR_BROWN = 2, HAIR_LIGHT = 3, HAIR_BLOND = 4, HAIR_RED = 5,
        HAIR_AUBURN = 6, HAIR_WHITE = 7;
    public static final String[] HAIR_NAME = {"black", "dark brown", "brown", "light brown", "blond", "red", "auburn", "white-blond"};
    /**
     * Hair colour (HAIR_ index) from MC1R (red), the lightening loci, EDAR and skin; albinism gives white.
     */
    public static int hair(World w, int p) {
        if (Genes.affected(w, p, Genes.M_ALBINISM)) return HAIR_WHITE;
        int sk = skin(w, p);
        int light = 2 * copies(w, p, L_BLOND) + copies(w, p, L_HERC2) + copies(w, p, L_SLC24A4) + copies(w, p, L_IRF4)
                  + copies(w, p, L_TYR) + copies(w, p, L_SLC45A2);
        if (copies(w, p, L_MC1R) == 2) return light >= 3 || sk < 4000 ? HAIR_RED : HAIR_AUBURN;
        if (sk > 7000 || copies(w, p, L_EDAR) > 0 && light < 2) return HAIR_BLACK;
        if (light >= 6 && sk < 4500) return HAIR_BLOND;
        if (light >= 4 && sk < 5500) return HAIR_LIGHT;
        if (light >= 2 || sk < 5000) return HAIR_BROWN;
        return HAIR_DARK;
    }

    /** Hair form 0 (straight, thick) .. 10000 (tightly coiled). */
    public static int curl(World w, int p) {
        int c = 1500;
        for (int i = 0; i < NCURL; i++) c += 1000 * copies(w, p, L_CURL + i);
        c += 800 * copies(w, p, L_TCHH);
        c -= 1500 * copies(w, p, L_EDAR);
        return Math.max(0, Math.min(10000, c));
    }
    /** Words for hair curl 0..10000. */
    public static String curlName(int c) {
        return c < 1000 ? "straight" : c < 3000 ? "wavy" : c < 5500 ? "curly" : c < 8000 ? "tightly curled" : "coiled";
    }

    /** Adult height the genes allow, in mm (before stunting). */
    public static int heightGeneMm(World w, int p) {
        int n = 0;
        for (int i = 0; i < NHEIGHT; i++) n += copies(w, p, L_HEIGHT + i);
        int base = w.sex[p] == Config.SEX_M ? 1720 : 1590;           // [src~] at the global mean frequency
        if (Genes.affected(w, p, Genes.M_ACHON)) base -= 450;
        return base + (n - NHEIGHT) * 8;
    }

    /** Height now in cm: the genetic adult height, less stunting, on a childhood growth curve [src~ WHO charts]. */
    public static int heightCm(World w, int p) {
        int adult = heightGeneMm(w, p) - (w.stunt[p] & 0xFF);       // one stunting point = 1 mm
        double y = w.age[p] / 365.0;
        double f = y >= 18 ? 1 : y >= 14 ? 0.92 + 0.02 * (y - 14) : y >= 10 ? 0.80 + 0.03 * (y - 10)
                 : y >= 5 ? 0.63 + 0.034 * (y - 5) : y >= 2 ? 0.50 + 0.043 * (y - 2) : 0.29 + 0.105 * y;
        return (int) Math.round(adult * f / 10);
    }

    /** Words for skin melanin 0..10000. */
    public static String skinName(int m) {
        return m < 1500 ? "very fair" : m < 3000 ? "fair" : m < 4500 ? "light" : m < 6000 ? "olive"
             : m < 7500 ? "brown" : m < 8800 ? "dark brown" : "very dark";
    }

    /** Monthly in childhood: a hungry or sick month, or one short of protein, takes growth that is never made up [tune]. */
    public static void monthly(World w, int p, int years) {
        if (years >= 18) return;
        int fat = w.fat[p];
        int mm = meatbox.diet.Diet.stuntMm(w, p, years);           // short of protein, often sick (diet/Diet)
        if (fat < 6000) mm += (6000 - fat) / 1200 + 1;
        if (mm > 0) w.stunt[p] = (byte) Math.min(250, (w.stunt[p] & 0xFF) + mm);
    }

    /** Can this adult digest milk? Everyone can as a baby. */
    public static boolean lactase(World w, int p) { return copies(w, p, L_LCT) > 0; }
}
