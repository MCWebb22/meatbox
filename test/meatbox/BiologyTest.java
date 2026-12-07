package meatbox;

import meatbox.body.Genes;
import meatbox.body.Genome;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.medicine.Herbs;
import meatbox.pathogen.Contagion;
import meatbox.pathogen.Profiles;
import meatbox.pathogen.Strains;

/**
 * =============================================================================
 *  BIOLOGY TEST  -  genes are inherited, immunity remembers, healers learn
 * =============================================================================
 *  One 120-year run (fixed seed), then:
 *    1 every child's genome copies come from its parents (mutations aside)
 *    2 parents and children are closer on the neutral markers than strangers
 *    3 a remembered strain protects against itself, not against a far-drifted one
 *    4 diseases really passed between people, and strains mutated
 *    5 remedies that truly work are believed in more than ones that do nothing,
 *      among remedies people have seen tried at least 5 times
 *    6 the looks text and the distances stay in range
 *  Exit 0 = pass.
 */
public final class BiologyTest {
    static int fails;

    public static void main(String[] args) {
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        for (int d = 0; d < 120 * 365; d++) sim.day();
        check(w.popCount > 0, "the band survives 120 years (pop " + w.popCount + ")");

        // 1 + 2: inheritance and relatedness
        int kids = 0, bad = 0;
        long kin = 0, strangers = 0; int nk = 0, ns = 0;
        int other = -1;
        for (int c = 0; c < w.popHi; c++) {
            if (!w.alive[c]) continue;
            int m = w.livingMother(c);
            if (m == World.NOBODY) { other = c; continue; }
            kids++;
            long fromMum = w.geno[c * Genome.GENO_W];
            long a = w.geno[m * Genome.GENO_W], b = w.geno[m * Genome.GENO_W + 2];
            long impossible = fromMum & ~(a | b) | ~fromMum & (a & b);   // a bit neither of her copies could give
            if (Long.bitCount(impossible) > 1) bad++;
            kin += Genes.kinDistance(w, c, m); nk++;
            if (other >= 0 && other != m) { strangers += Genes.kinDistance(w, c, other); ns++; }
        }
        check(kids > 10, "enough mother-child pairs to test (" + kids + ")");
        check(bad * 100 <= kids, "children's genes come from their mothers (" + bad + " of " + kids + " impossible)");
        check(nk > 0 && ns > 0 && kin / nk < strangers / ns,
                "mother and child are closer (" + (nk == 0 ? 0 : kin / nk) + ") than unrelated people (" + (ns == 0 ? 0 : strangers / ns) + ")");

        // 3: immune memory
        Profiles.Prof flu = Profiles.of(Afflictions.BY_NAME.get("Influenza").id);
        int p = 0;
        while (!w.alive[p]) p++;
        int s = Strains.create(w, flu.condId, 0, 0x0F0F0F0F, 1000, 1000, -1);
        int far = Strains.create(w, flu.condId, s, 0x0F0F0F0F ^ 0xFF, 1000, 1000, -1);
        java.util.Arrays.fill(w.memCond, p * Contagion.MEM, (p + 1) * Contagion.MEM, (char) 0);
        Contagion.remember(w, p, flu.condId, s);
        double same = Contagion.protection(w, p, flu, s), drifted = Contagion.protection(w, p, flu, far);
        check(same > 0.8, "recovering from a strain protects against it (" + same + ")");
        check(drifted == 0, "a strain 8 coat bits away escapes that memory (" + drifted + ")");

        // 4: contagion and evolution happened
        check(w.transmissions > 1000, "diseases passed between people (" + w.transmissions + ")");
        check(w.mutations > 10, "strains mutated (" + w.mutations + ")");

        // 5: learning remedies
        double good = 0, none = 0; int ng = 0, nn = 0;
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q]) continue;
            for (int i = 0; i < Herbs.NKNOW; i++) {
                int idx = q * Herbs.NKNOW + i;
                if ((w.herbTries[idx] & 0x7F) < 5) continue;
                int eff = Herbs.get(i / Herbs.NUSE).effect[i % Herbs.NUSE];
                if (eff >= 40) { good += w.herbBelief[idx]; ng++; }
                else if (eff == 0) { none += w.herbBelief[idx]; nn++; }
            }
        }
        check(ng > 0 && nn > 0, "people have tested both working and useless remedies (" + ng + ", " + nn + ")");
        if (ng > 0 && nn > 0)
            check(good / ng > none / nn + 10, String.format("working remedies are trusted more (%.0f) than useless ones (%.0f)", good / ng, none / nn));

        // 6: ranges
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q]) continue;
            int sk = Genes.skin(w, q), h = Genes.heightCm(w, q);
            if (sk < 0 || sk > 10000 || h < 30 || h > 230) { check(false, "skin/height out of range for " + q + ": " + sk + " " + h); break; }
            if (other >= 0) {
                int ld = Genes.lookDistance(w, q, other), kd = Genes.kinDistance(w, q, other);
                if (ld < 0 || ld > 10000 || kd < 0 || kd > 10000) { check(false, "distance out of range"); break; }
            }
        }
        check(Genes.describe(w, p).contains(" cm"), "looks text: " + Genes.describe(w, p));

        System.out.println(fails == 0 ? "biology: OK" : "biology: " + fails + " problem(s)");
        if (fails > 0) System.exit(1);
    }

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }
}
