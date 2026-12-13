package meatbox.report;

import meatbox.body.Genes;
import meatbox.body.Genome;
import meatbox.core.Config;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.medicine.Healers;
import meatbox.medicine.Herbs;
import meatbox.pathogen.Strains;

import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  BIOLOGY REPORT  -  genes, germs and medicine at the end of a headless run.
 * =============================================================================
 *  Three blocks:
 *    genes      looks (skin, eyes, hair, height), key allele frequencies now vs
 *               our founders, HLA types and lineages still alive, ancestry mix,
 *               how related people are (kinDistance within the band)
 *    germs      contacts that passed a disease on, exposures immunity stopped,
 *               mutations and strains, new diseases from animals, the strains
 *               that caused the most cases (virulence and spread vs 1000)
 *    medicine   the healer, nursing days, doses, deaths from remedies, useful
 *               remedies found and lost, and what the healer believes vs truth
 */
public final class BiologyReport {
    private BiologyReport() {}

    /** Appends the genes, germs and medicine sections to the headless report. */
    public static void append(StringBuilder sb, World w) {
        genes(sb, w);
        germs(sb, w);
        medicine(sb, w);
    }

    /**
     * Genes: skin, height, eye and hair colours, trait allele counts, lineages and HLA variety among the living.
     */
    static void genes(StringBuilder sb, World w) {
        int n = 0;
        long skin = 0, height = 0, adults = 0;
        int[] eye = new int[Genome.EYE_NAME.length], hair = new int[Genome.HAIR_NAME.length];
        int[] cnt = new int[Genome.NTRAIT];
        boolean[] hla = new boolean[Genome.NHLA];
        java.util.Set<Integer> mt = new java.util.HashSet<>(), y = new java.util.HashSet<>();
        long[] anc = new long[Genome.NANC];
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            n++;
            skin += Genes.skin(w, p);
            eye[Genes.eye(w, p)]++;
            hair[Genes.hair(w, p)]++;
            if (Config.years(w.age[p]) >= 18) { adults++; height += Genes.heightCm(w, p); }
            for (int l = 0; l < Genome.NTRAIT; l++) cnt[l] += Genome.copies(w, p, l);
            hla[w.hla[p] & 0x1F] = true; hla[(w.hla[p] >>> 8) & 0x1F] = true;
            mt.add((int) w.mtHap[p]);
            if (w.yHap[p] != 0) y.add((int) w.yHap[p]);
            for (int k = 0; k < Genome.NANC; k++) anc[k] += w.anc[p * Genome.NANC + k] & 0xFF;
        }
        sb.append(String.format("%ngenes (region: %s):%n", meatbox.people.Cultures.REGION[Genome.region(w)]));
        if (n == 0) { sb.append("  nobody left\n"); return; }
        sb.append(String.format("  mean skin %d (%s); mean adult height %d cm; eyes:", skin / n, Genome.skinName((int) (skin / n)),
                adults == 0 ? 0 : height / adults));
        for (int i = 0; i < eye.length; i++) if (eye[i] > 0) sb.append(String.format(" %s %d%%", Genome.EYE_NAME[i], eye[i] * 100 / n));
        sb.append("; hair:");
        for (int i = 0; i < hair.length; i++) if (hair[i] > 0) sb.append(String.format(" %s %d%%", Genome.HAIR_NAME[i], hair[i] * 100 / n));
        sb.append("\n  allele frequency now (founders):");
        int[] show = {Genome.L_SLC24A5, Genome.L_SLC45A2, Genome.L_HERC2, Genome.L_MC1R, Genome.L_EDAR, Genome.L_LCT, Genome.L_CCR5, Genome.L_FUT2};
        for (int l : show)
            sb.append(String.format(" %s %.2f (%.2f)", Genome.LOCUS[l].split(" ")[0], cnt[l] / (2.0 * n), w.homeQ[l] / 65535.0));
        int nh = 0; for (boolean b : hla) if (b) nh++;
        sb.append(String.format("%n  HLA types alive %d of %d; lineages alive: %d mitochondrial, %d Y; ancestry:", nh, Genome.NHLA, mt.size(), y.size()));
        for (int k = 0; k < Genome.NANC; k++) sb.append(String.format(" %s %d%%", k == 0 ? "founders" : "band " + k, anc[k] * 100 / (255L * n)));
        // relatedness: mean kinDistance over up to 400 pairs, deterministic
        long d = 0; int pairs = 0;
        int[] alive = new int[n]; int a = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) alive[a++] = p;
        for (int i = 0; i < n && pairs < 400; i++) for (int j = i + 1; j < n && pairs < 400; j += 7) { d += Genes.kinDistance(w, alive[i], alive[j]); pairs++; }
        sb.append(String.format("%n  mean genetic distance between band members %d (founders' generation ~%d)%n", pairs == 0 ? 0 : d / pairs, 3750));
    }

    /** Germs: contacts, mutations, strains and spillovers, and the strains in circulation. */
    static void germs(StringBuilder sb, World w) {
        sb.append(String.format("%ngerms: %,d contacts passed a disease on, %,d exposures stopped by immunity, %,d mutations, %,d strains, %d new diseases from animals%n",
                w.transmissions, w.blocked, w.mutations, w.strainsMade, w.spillovers));
        Integer[] ids = new Integer[Strains.MAX];
        for (int i = 0; i < ids.length; i++) ids[i] = i;
        java.util.Arrays.sort(ids, (x, z) -> Integer.compare(w.stCases[z], w.stCases[x]));
        // virulence each disease has evolved to: case-weighted mean over the strains in the table
        long[] vs = new long[meatbox.pathogen.Profiles.N], cs = new long[meatbox.pathogen.Profiles.N];
        for (int s = 1; s < Strains.MAX; s++) {
            if (w.stCases[s] == 0) continue;
            meatbox.pathogen.Profiles.Prof f = meatbox.pathogen.Profiles.of(w.stCond[s]);
            if (f == null) continue;
            vs[f.idx] += (long) w.stVir[s] * w.stCases[s]; cs[f.idx] += w.stCases[s];
        }
        sb.append("  evolved virulence (1000 = as catalogued), by disease:");
        for (int i = 0; i < vs.length; i++) if (cs[i] >= 50) sb.append(String.format(" %s %d,", meatbox.pathogen.Profiles.TABLE[i].cond, vs[i] / cs[i]));
        sb.append('\n');
        sb.append("  strains with most cases (cases, deaths, virulence, spread, still going):\n");
        for (int k = 0; k < 10; k++) {
            int s = ids[k];
            if (s == 0 || w.stCases[s] == 0) break;
            sb.append(String.format("    %-38s %6d %5d  %5d %5d  %d%n", Strains.name(w, s), w.stCases[s], w.stDeaths[s], w.stVir[s], w.stTrans[s], w.stLive[s]));
        }
    }

    /** How much the band trusts a remedy: belief, discounted when few have tried it. */
    static int trust(World w, int i) { int n = w.herbTries[i] & 0x7F; return w.herbBelief[i] * n / (n + 2); }

    /**
     * Medicine: the healer, nursing days and doses, remedy deaths, and which remedies people believe work.
     */
    static void medicine(StringBuilder sb, World w) {
        int h = Healers.healer(w);
        sb.append(String.format("%nmedicine: healer %s (%d healers in the run); %,d nursing days, %,d doses, %d deaths from remedies; useful remedies found %d, lost %d%n",
                h == NOBODY ? "none" : w.personName(h) + " (" + Config.years(w.age[h]) + ")", w.healersSeen, w.nurseDays, w.herbDoses,
                w.herbHarm, w.remediesFound, w.remediesLost));
        if (h == NOBODY) return;
        sb.append("  the healer's strongest beliefs (belief / tries / true effect):\n");
        Integer[] k = new Integer[Herbs.NKNOW];
        for (int i = 0; i < k.length; i++) k[i] = i;
        int base = h * Herbs.NKNOW;
        java.util.Arrays.sort(k, (x, z) -> Integer.compare(trust(w, base + z), trust(w, base + x)));
        for (int i = 0; i < 8; i++) {
            int e = k[i];
            if (w.herbBelief[base + e] <= 0) break;
            Herbs.Herb x = Herbs.get(e / Herbs.NUSE);
            sb.append(String.format("    %-18s for %-20s %4d %4d %4d%s%n", x.name, Herbs.USE_NAME[e % Herbs.NUSE], w.herbBelief[base + e],
                    w.herbTries[base + e] & 0x7F, x.effect[e % Herbs.NUSE], x.tox >= 30 ? "  (poisonous)" : ""));
        }
    }
}
