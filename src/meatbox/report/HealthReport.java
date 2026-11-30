package meatbox.report;

import meatbox.body.Bones;
import meatbox.core.Config;
import meatbox.core.World;
import meatbox.illness.Afflictions;

import static meatbox.core.World.*;

/**
 * =============================================================================
 *  HEALTH REPORT  -  the end-of-run health statistics (part of --headless).
 * =============================================================================
 *  Prevalence = share of the living who have it now. Cases = new cases started
 *  during the whole run. Suicide rate is per 100,000 person-years.
 */
public final class HealthReport {
    private HealthReport() {}

    /** The whole health section, in the order it prints. */
    public static void append(World w, StringBuilder sb) {
        Living l = new Living(w);
        headline(sb, w, l);
        brokenBones(sb, w);
        means(sb, w, l);
        byGroup(sb, w, l);
        commonest(sb, w, l);
        mental(sb, w);
    }

    /** One pass over the living: counts and sums the sections below need. */
    static final class Living {
        final int pop;                                 // at least 1, for dividing
        final int[] prev = new int[Afflictions.COUNT]; // how many living have each condition now
        int adults, kids, osteo, women50;
        final long[] psySum = new long[NPSY], fnSum = new long[NFN];

        Living(World w) {
            pop = Math.max(1, w.popCount);
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p]) continue;
                int y = Config.years(w.age[p]);
                if (y >= 15) adults++; else kids++;
                for (int s = 0; s < Config.NSLOTS; s++) {
                    int id = w.affId[p * Config.NSLOTS + s];
                    if (id != 0) prev[id]++;
                }
                for (int i = 0; i < NPSY; i++) psySum[i] += w.psy[p * NPSY + i];
                for (int i = 0; i < NFN; i++) fnSum[i] += w.func[p * NFN + i];
                if (w.sex[p] == Config.SEX_F && y >= 50) { women50++; if (w.bmd[p] < Config.OSTEO_BMD) osteo++; }
            }
        }
    }

    /** Who is alive; suicides, stillbirths, miscarriages; fractures and osteoporosis. */
    static void headline(StringBuilder sb, World w, Living l) {
        double py = w.personDays / 365.0;
        sb.append(String.format("%nhealth (living: %d adults, %d children)%n", l.adults, l.kids));
        sb.append(String.format("  suicides %d = %.1f per 100k person-years   stillbirths %d   miscarriages %d%n",
                w.suicides, py == 0 ? 0 : w.suicides * 100000.0 / py, w.stillbirths, w.miscarriages));
        sb.append(String.format("  fractures %d = %.2f per 100 person-years   osteoporosis in women 50+: %d of %d%n",
                w.fractures, py == 0 ? 0 : w.fractures * 100.0 / py, l.osteo, l.women50));
    }

    /** The 6 bones broken most often in the run. */
    static void brokenBones(StringBuilder sb, World w) {
        sb.append("  most broken bones:");
        boolean[] used = new boolean[Bones.NBONES];
        for (int k = 0; k < 6; k++) {
            int best = -1;
            for (int b = 0; b < Bones.NBONES; b++) if (!used[b] && w.fracCount[b] > 0 && (best < 0 || w.fracCount[b] > w.fracCount[best])) best = b;
            if (best < 0) break;
            used[best] = true;
            sb.append(' ').append(Bones.name(best)).append(' ').append(w.fracCount[best]).append(k < 5 ? "," : "");
        }
        sb.append('\n');
    }

    /** Mean mind and body scores of the living, and conditions lost to full slots. */
    static void means(StringBuilder sb, World w, Living l) {
        sb.append("  mind (mean of the living):");
        for (int i = 0; i < NPSY; i++) sb.append(' ').append(PSY_NAME[i]).append(' ').append(l.psySum[i] / l.pop / 100);
        sb.append("\n  body (mean of the living):");
        for (int i = 0; i < NFN; i++) sb.append(' ').append(FN_NAME[i]).append(' ').append(l.fnSum[i] / l.pop / 100);
        sb.append('\n');
        if (w.slotFull > 0) sb.append("  conditions dropped because all ").append(Config.NSLOTS).append(" slots were full: ").append(w.slotFull).append('\n');
    }

    /** Cases in the run and cases now, per group (infection, injury, cancer...). */
    static void byGroup(StringBuilder sb, World w, Living l) {
        sb.append("  by group:                    cases   now  prevalence%\n");
        for (int c = 1; c < Afflictions.CAT_NAME.length; c++) {
            long cases = 0; int now = 0;
            for (Afflictions.Aff a : Afflictions.TABLE) if (a.cat == c) { cases += w.caseCount[a.id]; now += l.prev[a.id]; }
            if (cases == 0 && now == 0) continue;
            sb.append(String.format("    %-26s%8d%6d%13.1f%n", Afflictions.CAT_NAME[c], cases, now, now * 100.0 / l.pop));
        }
    }

    /** The 25 commonest conditions among the living. */
    static void commonest(StringBuilder sb, World w, Living l) {
        int[] prev = l.prev;
        sb.append("  commonest now (prevalence among the living):\n");
        boolean[] used = new boolean[Afflictions.COUNT];
        for (int k = 0; k < 25; k++) {
            int best = -1;
            for (int id = 1; id < Afflictions.COUNT; id++)
                if (!used[id] && prev[id] > 0 && (best < 0 || prev[id] > prev[best])) best = id;
            if (best < 0) break;
            used[best] = true;
            sb.append(String.format("    %-40s%5d  %5.1f%%   (%d cases in run)%n", Afflictions.TABLE[best].name, prev[best],
                    prev[best] * 100.0 / l.pop, w.caseCount[best]));
        }
    }

    /** Every mental and behavioural condition that had a case, 4 to a line. */
    static void mental(StringBuilder sb, World w) {
        sb.append("  mental & behavioural, cases in run:");
        int n = 0;
        for (Afflictions.Aff a : Afflictions.TABLE)
            if (a.cat == Afflictions.C_MENTAL && w.caseCount[a.id] > 0) {
                sb.append(n++ % 4 == 0 ? "\n    " : "   ").append(a.name).append(' ').append(w.caseCount[a.id]);
            }
        sb.append('\n');
    }
}
