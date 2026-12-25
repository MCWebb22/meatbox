package meatbox.body;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.illness.CatalogueGbd;

/**
 * =============================================================================
 *  GENES  -  inherited risk, passed from parents to children.
 * =============================================================================
 *  Two kinds:
 *
 *  1. LIABILITY FAMILIES (polygenic risk). Each person has one byte per family,
 *     128 = population average, spread ~ +-32 (one standard deviation).
 *     A child gets the parents' average plus fresh noise, so risk runs in
 *     families without being destiny. A condition that names a family with
 *     fold f has its rate multiplied by f^((liability-128)/64), clamped to
 *     1/f .. f. So 2 SD above average = x f.  The folds in Catalogue roughly
 *     follow twin-study heritability (schizophrenia ~80%, bipolar ~70%,
 *     depression ~37%) [src~]; the mapping itself is [tune].
 *
 *  2. MENDELIAN GENES: two copies each, one from each parent; X-linked genes
 *     have one copy in males. Starting allele frequencies are from carrier
 *     rates [src~] and can be changed here for other populations.
 */
public final class Genes {
    private Genes() {}

    // ---- liability families ---------------------------------------------------------
    public static final int G_CARDIO = 0, G_METAB = 1, G_CANCER = 2, G_MOOD = 3, G_PSYCHOSIS = 4,
        G_ANXIETY = 5, G_NEURODEV = 6, G_EXTERNAL = 7, G_AUTOIMM = 8, G_DEMENTIA = 9;
    public static final int NFAM = 10;
    public static final String[] FAM_NAME = {"heart", "metabolic", "cancer", "mood", "psychosis", "anxiety",
        "neurodevelopmental", "addiction/externalising", "autoimmune", "dementia"};

    // ---- Mendelian genes --------------------------------------------------------------
    public static final int REC = 0, DOM = 1, XREC = 2;
    /**
     * A single-gene disease: gene, the condition it causes, inheritance (DOM, REC, XREC), starting allele
     * frequency, and new mutations per gamete.
     */
    public record Mendel(String gene, String condition, int mode, double q, double mutation) {}
    public static final Mendel[] MENDEL = {
        //          gene      condition                       mode  allele freq     new mutations/gamete
        new Mendel("HBB-S",  "Sickle cell disease",          REC,  Config.SICKLE_Q_PERMILLE / 1000.0, 0),
        new Mendel("CFTR",   "Cystic fibrosis",              REC,  0.02,     0),        // [src] 1/2500 European births
        new Mendel("PAH",    "Phenylketonuria",              REC,  0.01,     0),        // [src] ~1/10,000
        new Mendel("F8",     "Haemophilia",                  XREC, 0.0002,   0.00007),  // [src] 1/5000 male births; 1/3 new
        new Mendel("DMD",    "Duchenne muscular dystrophy",  XREC, 0.00025,  0.0001),   // [src] 1/3500-5000 boys; 1/3 new
        new Mendel("HTT",    "Huntington's disease",         DOM,  0.00005,  0),        // [src~] 5-10/100k prevalence
        new Mendel("FGFR3",  "Achondroplasia",               DOM,  0.00001,  0.00003),  // [src] 1/25,000; 80% new
        new Mendel("HBB-T",  "Thalassaemia major",           REC,  0.01,     0),        // [src~] regional; 1% generic
        new Mendel("COL1A1", "Brittle bone disease",         DOM,  0.00003,  0.00002),  // [src~] 1/15,000-20,000
        new Mendel("TYR",    "Albinism",                     REC,  0.0077,   0),        // [src~] 1/17,000
        new Mendel("G6PD",   "G6PD deficiency",              XREC, Config.G6PD_Q_PERMILLE / 1000.0, 0),  // [src~] Howes 2012
    };
    public static final int M_SICKLE = 0, M_HD = 5, M_ACHON = 6, M_THAL = 7, M_OI = 8, M_ALBINISM = 9, M_G6PD = 10;
    public static final int NMEND = MENDEL.length;

    /** Copies (0..2) of the disease allele of Mendelian gene g that p carries. */
    public static int copies(World w, int p, int g) { return ((w.alleles[p] >>> (2 * g)) & 1) + ((w.alleles[p] >>> (2 * g + 1)) & 1); }

    /** Is the person affected by Mendelian gene g? */
    public static boolean affected(World w, int p, int g) {
        int c = copies(w, p, g);
        switch (MENDEL[g].mode()) {
            case DOM: return c >= 1;
            case XREC: return w.sex[p] == Config.SEX_M ? c >= 1 : c == 2;
            default: return c == 2;
        }
    }
    /** Carries exactly one copy of gene g (healthy carrier of a recessive condition). */
    public static boolean carrier(World w, int p, int g) { return copies(w, p, g) == 1; }

    /** Founders (and anyone without known parents): draw from population frequencies. */
    public static void founder(World w, int p) {
        Rng r = w.rng;
        int base = p * NFAM;
        for (int f = 0; f < NFAM; f++) w.liab[base + f] = (byte) clamp(128 + noise(r, 3));
        int a = 0;
        for (int g = 0; g < NMEND; g++) {
            double q = MENDEL[g].q();
            if (q <= 0) continue;
            long t = (long) (q * 4294967296.0);
            if (r.next32() < t) a |= 1 << (2 * g);
            boolean xMale = MENDEL[g].mode() == XREC && w.sex[p] == Config.SEX_M;
            if (!xMale && r.next32() < t) a |= 1 << (2 * g + 1);
        }
        w.alleles[p] = a;
        Genome.founder(w, p);                                  // looks, HLA, lineages, ancestry (own random numbers)
    }

    /** Child c of mother m and father f (f may be -1 = unknown: drawn from the population). */
    public static void inherit(World w, int c, int m, int f) {
        Rng r = w.rng;
        int cb = c * NFAM, mb = m * NFAM;
        for (int k = 0; k < NFAM; k++) {
            int lm = w.liab[mb + k] & 0xFF;
            int lf = f >= 0 ? w.liab[f * NFAM + k] & 0xFF : 128 + noise(r, 3);
            // midparent + half the population variance as new segregation noise
            w.liab[cb + k] = (byte) clamp((lm + lf) / 2 + noise(r, 2));
        }
        int a = 0;
        for (int g = 0; g < NMEND; g++) {
            Mendel mg = MENDEL[g];
            int fromM = pick(r, w.alleles[m], g);
            int fromF;
            if (f >= 0) fromF = mg.mode() == XREC ? ((w.alleles[f] >>> (2 * g)) & 1) : pick(r, w.alleles[f], g);
            else fromF = r.next32() < (long) (mg.q() * 4294967296.0) ? 1 : 0;
            long mu = (long) (mg.mutation() * 4294967296.0);
            if (mu > 0 && r.next32() < mu) fromM = 1;
            if (mu > 0 && r.next32() < mu) fromF = 1;
            boolean male = w.sex[c] == Config.SEX_M;
            if (mg.mode() == XREC && male) fromF = 0;           // sons get their only X from the mother
            a |= fromM << (2 * g);
            a |= fromF << (2 * g + 1);
        }
        w.alleles[c] = a;
        Genome.inherit(w, c, m, f);
    }

    /** At birth: give the conditions this genotype causes (late-onset HD comes via its rate). */
    public static void express(World w, Health h, int p) {
        for (int g = 0; g < NMEND; g++) {
            if (g == M_HD || !affected(w, p, g)) continue;
            h.giveAff(p, Afflictions.get(MENDEL[g].condition()).id, Afflictions.SAME, -1);
            if (g == M_OI) w.boneStr[p] = 40;
        }
        // carriers: mostly harmless, but they show up in the GBD list and some have effects
        if (carrier(w, p, M_SICKLE)) h.giveAff(p, CatalogueGbd.SICKLE_TRAIT.id, Afflictions.SAME, -1);
        if (carrier(w, p, M_THAL)) h.giveAff(p, CatalogueGbd.THAL_TRAIT.id, Afflictions.SAME, -1);
        if (w.sex[p] != Config.SEX_M && carrier(w, p, M_G6PD)) h.giveAff(p, CatalogueGbd.G6PD_TRAIT.id, Afflictions.SAME, -1);
    }

    /** Risk multiplier for a liability byte: fold^((liab-128)/64), clamped. */
    public static double mult(int liab, double fold) {
        double m = Math.pow(fold, (liab - 128) / 64.0);
        return Math.max(1 / fold, Math.min(fold, m));
    }


    // =====================================================================================
    //  LOOKS, ANCESTRY AND LINEAGES (the genome is in Genome.java)
    // =====================================================================================
    public static final int NANC = Genome.NANC;
    public static final String[] EYE_NAME = Genome.EYE_NAME, HAIR_NAME = Genome.HAIR_NAME;
    /** Melanin 0 (very fair) .. 10000 (very dark). */
    public static int skin(World w, int p) { return Genome.skin(w, p); }
    /** Eye colour code, see EYE_NAME. */
    public static int eye(World w, int p) { return Genome.eye(w, p); }
    /** Hair colour code, see HAIR_NAME. */
    public static int hair(World w, int p) { return Genome.hair(w, p); }
    /** Hair form 0 (straight) .. 10000 (coiled). */
    public static int curl(World w, int p) { return Genome.curl(w, p); }
    /** Adult height in cm the genes allow (Genome.heightCm). */
    public static int heightCm(World w, int p) { return Genome.heightCm(w, p); }
    /** Share of p's descent from founding population k (0 = our founders, 1..3 = the first bands), 0..10000. */
    public static int ancestry(World w, int p, int k) { return (w.anc[p * NANC + k] & 0xFF) * 10000 / 255; }
    /** Display name of lineage (haplogroup) number h. */
    public static String hapName(int h) { return Genome.hapName(h, false); }
    /** p's maternal (mitochondrial) lineage name. */
    public static String mtName(World w, int p) { return Genome.hapName(w.mtHap[p], false); }
    /** p's paternal (Y) lineage name, "-" for women. */
    public static String yName(World w, int p) { return w.yHap[p] == 0 ? "-" : Genome.hapName(w.yHap[p], true); }

    /** "olive skin, brown eyes, dark brown wavy hair, 168 cm" */
    public static String describe(World w, int p) {
        return Genome.skinName(skin(w, p)) + " skin, " + EYE_NAME[eye(w, p)] + " eyes, " + HAIR_NAME[hair(w, p)] + " "
             + Genome.curlName(curl(w, p)) + " hair, " + heightCm(w, p) + " cm";
    }

    /**
     * How different two people LOOK, 0 (alike) .. 10000: skin 40 %, hair colour 15 %,
     * hair form 15 %, eyes 10 %, face loci 15 %, adult height 5 %. What strangers would
     * notice first; it says nothing about how related they are (see kinDistance).
     */
    public static int lookDistance(World w, int a, int b) {
        long d = 0;
        d += 40L * Math.abs(skin(w, a) - skin(w, b));
        d += 15L * Math.min(10000, Math.abs(hair(w, a) - hair(w, b)) * 2500);
        d += 15L * Math.abs(curl(w, a) - curl(w, b));
        d += 10L * Math.min(10000, Math.abs(eye(w, a) - eye(w, b)) * 2500);
        int face = 0;
        for (int i = 0; i < Genome.NFACE; i++) face += Math.abs(Genome.copies(w, a, Genome.L_FACE + i) - Genome.copies(w, b, Genome.L_FACE + i));
        d += 15L * face * 10000 / (2 * Genome.NFACE);
        int ha = Genome.heightGeneMm(w, a) + (w.sex[a] == Config.SEX_M ? 0 : 130), hb = Genome.heightGeneMm(w, b) + (w.sex[b] == Config.SEX_M ? 0 : 130);
        d += 5L * Math.min(10000, Math.abs(ha - hb) * 100);
        return (int) Math.min(10000, d / 100);
    }

    /**
     * Genetic distance on the 64 neutral markers, 0 (identical twins) .. 10000:
     * mean allele-count difference per locus. Unrelated people of one band score
     * ~3500-4000, parent and child ~2000, people from long-separated peoples more.
     */
    public static int kinDistance(World w, int a, int b) {
        int ga = a * Genome.GENO_W, gb = b * Genome.GENO_W;
        long a1 = w.geno[ga + 1], a2 = w.geno[ga + 3], b1 = w.geno[gb + 1], b2 = w.geno[gb + 3];
        // per locus |(a1+a2) - (b1+b2)|: both copies differ the same way = 2, one copy = 1
        long hom = (a1 & a2 & ~b1 & ~b2) | (~a1 & ~a2 & b1 & b2);
        long het = (a1 ^ a2) ^ (b1 ^ b2);                              // one of them heterozygous: one copy apart
        int diff = 2 * Long.bitCount(hom) + Long.bitCount(het);
        return diff * 10000 / 128;
    }

    /** A newcomer from neighbouring band b (society code calls this after making them). */
    public static void immigrant(World w, int p, int b) { Genome.immigrant(w, p, b); }
    /** A band split off: parent < 0 means from us. */
    public static void bandFounded(World w, int nb, int parent) { Genome.bandFounded(w, nb, parent); }
    /** Band 'from' merged into 'into' (into < 0: into us); share10000 = its part of the result. */
    public static void bandMerged(World w, int into, int from, int share10000) { Genome.bandMerged(w, into, from, share10000); }

    /** One allele of gene g passed on from a parent with these alleles: either copy, 50:50. */
    private static int pick(Rng r, int alleles, int g) { return (alleles >>> (2 * g + (int) (r.next32() & 1))) & 1; }
    /** Sum of n uniforms, centred: sd ~ 32 for n = 3, ~ 26 for n = 2. */
    private static int noise(Rng r, int n) {
        int s = 0;
        for (int i = 0; i < n; i++) s += r.below(n == 3 ? 65 : 91);
        return s - (n == 3 ? 96 : 90);
    }
    /** Clamps v to a byte's 0..255. */
    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
}
