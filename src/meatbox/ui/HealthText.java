package meatbox.ui;

import meatbox.build.Settlement;

import meatbox.body.Body;
import meatbox.body.Bones;
import meatbox.core.Config;
import meatbox.core.World;
import meatbox.illness.Afflictions;

import java.util.ArrayList;
import java.util.List;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  HEALTH TEXT  -  one living person's health, as plain text.
 * =============================================================================
 *  The Health tab of the browser, and the HEALTH part of --text. Sections, in
 *  the order they print:
 *      who      name, sex, age, family
 *      doing    goal, tiredness, urges, and flags (bedridden, pregnant...)
 *      vitals   blood volume, oxygen, temperature, glucose, pressure...
 *      body     the 9 function scores (walk, hands, sight...)
 *      mind     the 8 dimensions of mind
 *      organs   all 52 parts
 *      bones    density, and any bone that is not whole
 *      conditions  every condition held: site, severity or days left, source
 *  Reads the world only.
 */
public final class HealthText {
    private HealthText() {}

    /** The whole report for person p. j may be null (then no family line). */
    public static String of(World w, Journal j, int p) {
        StringBuilder sb = new StringBuilder();
        who(sb, w, j, p);
        genes(sb, w, p);
        care(sb, w, p);
        doing(sb, w, p);
        vitals(sb, w, p);
        body(sb, w, p);
        mind(sb, w, p);
        organs(sb, w, p);
        bones(sb, w, p);
        conditions(sb, w, p);
        return sb.toString();
    }

    /** Name, age, family, looks, ancestry, carer. */
    static void who(StringBuilder sb, World w, Journal j, int p) {
        int yrs = Config.years(w.age[p]);
        Journal.Life l = j == null ? null : j.life[p];
        sb.append(meatbox.people.Names.full(w, p)).append(w.sex[p] == SEX_M ? ", male, " : ", female, ").append(yrs).append(" years");
        if (w.origin[p] != 0) sb.append(", ").append(meatbox.society.Neighbours.from(w, p));
        sb.append('\n');
        sb.append("Name: ").append(meatbox.people.Names.origin(w, p)).append('\n');
        if (!w.langs.isEmpty()) sb.append("Speaks: ").append(meatbox.lang.Talk.describe(w, p)).append('\n');
        if (!meatbox.people.Personality.OFF) sb.append("Personality: ").append(meatbox.people.Personality.code(w, p)).append(' ')
                .append(meatbox.people.Personality.type(w, p).nick()).append(" (see the Mind tab)\n");
        sb.append(meatbox.society.Report.person(w, p));
        if (l == null) return;
        sb.append("Mother: ").append(l.motherName.isEmpty() ? "-" : l.motherName + (j.isParent(w.mother[p], l.motherUid) ? "" : " (dead or moved away)"));
        sb.append("   Father: ").append(l.fatherName.isEmpty() ? "unknown" : l.fatherName + (j.isParent(w.father[p], l.fatherUid) ? "" : " (dead or moved away)"));
        List<Integer> kids = j.children(p);
        sb.append("   Children living: ").append(kids.size());
        if (!kids.isEmpty()) {
            sb.append(" (");
            for (int i = 0; i < kids.size(); i++) sb.append(i > 0 ? ", " : "").append(w.personName(kids.get(i)));
            sb.append(')');
        }
        sb.append('\n');
    }

    /** What p is doing, for how long, tiredness and urges. */
    static void doing(StringBuilder sb, World w, int p) {
        int mb = p * MIND_N, bb = p * BLOOD_N;
        sb.append(String.format("Doing: %s (%d days)   tired %d%%   urges: food %d work %d rest %d%n", GOAL_NAME[w.mind[mb + M_GOAL] & 0xFF],
                w.mind[mb + M_GDAYS] & 0xFF, (w.mind[mb + M_TIRED] & 0xFF) * 100 / 255,
                w.mind[mb + M_U_FOOD] & 0xFF, w.mind[mb + M_U_WORK] & 0xFF, w.mind[mb + M_U_REST] & 0xFF));
        List<String> st = new ArrayList<>();
        if (w.bed[p]) st.add("BEDRIDDEN");
        if (w.preg[p] > 0) st.add("pregnant, " + w.preg[p] + " days to go");
        if (w.fat[p] < FAT_IMMUNE) st.add(w.fat[p] < FAT_WASTING ? "STARVING" : "hungry");
        if (w.blood[bb + B_TEMP] < HYPO_T) st.add("HYPOTHERMIC");
        if (w.cordLvl[p] > 0) st.add("spinal cord injury");
        if (w.hydr[p] < HYD_THIRST) st.add(w.hydr[p] < HYD_BED ? "DYING OF THIRST" : "thirsty");
        if (!st.isEmpty()) sb.append("State: ").append(String.join(", ", st)).append('\n');
        int h = w.home[p], j = w.job[p];
        sb.append("Home: ").append(h == NOBODY || !Settlement.standing(w, h) ? "none (sleeps by the fire)"
                : Settlement.type(w, h).label() + ", " + w.bOcc[h] + " living there, repair " + w.bCond[h] / 100 + "%");
        sb.append(String.format("   warmth before the fire +%.1f C   body water %d%%%n", Settlement.warmth(w, p) / 100.0, w.hydr[p] / 100));
        if (Settlement.hasTrade(w, p))
            sb.append("Trade: ").append(Settlement.type(w, j).prof).append(" at the ").append(Settlement.type(w, j).label()).append('\n');
    }

    /** Vital signs: blood volume, pressure, temperature, sugar, oxygen and the rest. */
    static void vitals(StringBuilder sb, World w, int p) {
        int bb = p * BLOOD_N, b2 = p * BLOOD2_N;
        int t = w.blood[bb + B_TEMP], g = w.blood2[b2 + B2_GLU];
        sb.append("\nVITAL SIGNS\n");
        sb.append(String.format("  blood volume %3d%%   oxygen sat %3d%%   tissue oxygen %3d%%   heart rate %d%n",
                w.blood[bb + B_VOL] / 100, w.blood[bb + B_O2] / 100, w.blood[bb + B_PERF] / 100, (int) w.blood[bb + B_HR]));
        sb.append(String.format("  temperature %d.%d C   infection %d%%   toxins %d%%   pain %d%%%n",
                t / 100, (t % 100) / 10, w.blood[bb + B_PATH] / 100, w.blood[bb + B_WASTE] / 100, w.blood[bb + B_PAIN] / 100));
        sb.append(String.format("  haemoglobin %d%%   glucose %d.%d mmol/L   blood pressure %d   metabolism %d%%%n",
                w.blood2[b2 + B2_HB] / 100, g / 100, (g % 100) / 10, (int) w.blood2[b2 + B2_BP], w.blood2[b2 + B2_META] / 100));
        sb.append(String.format("  nourishment %d%%   warmth %d%%   immunity %d%%   stress %d%%%n",
                w.fat[p] / 100, w.warmth[p] / 100, w.immun[p] / 100, w.stress[p] / 100));
    }

    /** What the body can do (the FN_ scores). */
    static void body(StringBuilder sb, World w, int p) {
        sb.append("\nWHAT THE BODY CAN DO (100 = full)");
        for (int i = 0; i < NFN; i++) sb.append(i % 5 == 0 ? "\n  " : "").append(String.format("%-8s %3d   ", FN_NAME[i], w.func[p * NFN + i] / 100));
    }

    /** State of mind (the PSY_ scores). */
    static void mind(StringBuilder sb, World w, int p) {
        sb.append("\n\nMIND");
        for (int i = 0; i < NPSY; i++) sb.append(i % 4 == 0 ? "\n  " : "").append(String.format("%-10s %4d   ", PSY_NAME[i], w.psy[p * NPSY + i] / 100));
        sb.append("\n  (mood and social run -100..100, the rest 0..100)\n");
    }

    /** Health of each organ, muscle and joint (sex-specific parts left out). */
    static void organs(StringBuilder sb, World w, int p) {
        sb.append("\nORGANS, MUSCLES AND JOINTS (health %)\n");
        long absent = w.sex[p] == SEX_M ? Body.femaleOnly : Body.maleOnly;
        int col = 0;
        for (int i = 0; i < Body.NPARTS; i++) {
            if (((absent >>> i) & 1) != 0) continue;
            int h = w.hp[p * Body.NPARTS + i];
            boolean lame = ((w.lame[p] >>> i) & 1) != 0;
            String v = h == 0 ? "LOST" : String.valueOf(h / 100) + (lame ? "!" : "") + (h < 3334 ? "<" : "");
            sb.append(String.format("  %-16s %5s", Body.PARTS[i].name(), v));
            if (++col % 3 == 0) sb.append('\n');
        }
        if (col % 3 != 0) sb.append('\n');
        sb.append("  (! = can't be used for good, < = badly damaged)\n");
    }

    /** Bone density and strength, and the damaged bones. */
    static void bones(StringBuilder sb, World w, int p) {
        sb.append("\nBONES\n");
        sb.append(String.format("  density %d%%   bone strength %d%%%n", w.bmd[p] / 100, w.boneStr[p]));
        int base = p * Bones.NBONES, nb = 0;
        for (int bn = 0; bn < Bones.NBONES; bn++) {
            int v = w.bone[base + bn];
            if (v >= HP_MAX) continue;
            sb.append(nb++ == 0 ? "  damaged: " : ", ").append(Bones.name(bn)).append(' ').append(v / 100).append('%');
        }
        sb.append(nb == 0 ? "  all 206 bones whole\n" : "\n");
    }

    /** p's current conditions: name, where, how bad, how long. */
    static void conditions(StringBuilder sb, World w, int p) {
        sb.append("\nCONDITIONS (").append(w.affN[p]).append(")\n");
        int lines = 0;
        for (int s = 0; s < NSLOTS; s++) {
            int i = p * NSLOTS + s, id = w.affId[i];
            if (id == 0) continue;
            Afflictions.Aff a = Afflictions.TABLE[id];
            int part = w.affPart[i], sv = w.affSev[i];
            String site = a.has(Afflictions.ON_BONE) ? Bones.name(part) : part < Body.NPARTS ? Body.PARTS[part].name() : "";
            String state = (sv & 0x8000) != 0 ? "dormant"
                    : a.has(Afflictions.CHRONIC) || a.episodic() ? "severity " + (sv & 0x7FFF) / 100 + "%, for " + since(w.affDays[i])
                    : (int) w.affDays[i] + " days left";
            sb.append(String.format("  %-36s %-15s %s%n", a.name.length() > 36 ? a.name.substring(0, 35) + "." : a.name, site, state));
            int st = w.affStrain[i];
            if (st != 0) sb.append(String.format("      strain %s: virulence %d%%, spread %d%%, %d cases so far%n",
                    meatbox.pathogen.Strains.name(w, st), w.stVir[st] / 10, w.stTrans[st] / 10, w.stCases[st]));
            sb.append(String.format("      %s%s%s%n", Afflictions.CAT_NAME[a.cat], a.has(Afflictions.CHRONIC) ? ", chronic" : "",
                    a.src == null || a.src.isEmpty() ? "" : "   source: " + a.src));
            lines++;
        }
        if (lines == 0) sb.append("  none\n");
    }

    /** Looks, ancestry, lineages, HLA, and the genes that matter for food and immunity. */
    static void genes(StringBuilder sb, World w, int p) {
        sb.append("Looks: ").append(meatbox.body.Genes.describe(w, p)).append('\n');
        sb.append("Ancestry:");
        for (int k = 0; k < meatbox.body.Genes.NANC; k++) {
            int a = meatbox.body.Genes.ancestry(w, p, k);
            if (a > 0) sb.append(String.format(" %s %d%%", k == 0 ? "our founders" : meatbox.society.Neighbours.bandName(w, k - 1), (a + 50) / 100));
        }
        sb.append(String.format("   lineages: mother's line %s, father's line %s   HLA types %d/%d%n", meatbox.body.Genes.mtName(w, p),
                meatbox.body.Genes.yName(w, p), w.hla[p] & 0x1F, (w.hla[p] >>> 8) & 0x1F));
        List<String> g = new ArrayList<>();
        if (meatbox.body.Genome.lactase(w, p)) g.add("digests milk as an adult");
        if (meatbox.body.Genome.copies(w, p, meatbox.body.Genome.L_CCR5) == 2) g.add("CCR5-delta32 x2 (resists HIV)");
        if (meatbox.body.Genome.copies(w, p, meatbox.body.Genome.L_FUT2) == 2) g.add("non-secretor (resists norovirus)");
        if ((w.stunt[p] & 0xFF) >= 20) g.add("stunted by " + (w.stunt[p] & 0xFF) / 10 + " cm");
        int m = 0;
        for (int k = 0; k < meatbox.pathogen.Contagion.MEM; k++) if (w.memCond[p * meatbox.pathogen.Contagion.MEM + k] != 0) m++;
        g.add("remembers " + m + " strains");
        sb.append("Genes and immunity: ").append(String.join(", ", g)).append('\n');
    }

    /** Who nurses them, whom they nurse, today's remedy, and what they believe works. */
    static void care(StringBuilder sb, World w, int p) {
        List<String> c = new ArrayList<>();
        if (w.carer[p] != NOBODY) c.add("nursed by " + w.personName(w.carer[p]));
        if (w.nursing[p] != NOBODY) c.add("nursing " + w.personName(w.nursing[p]) + (w.nurseAllDay[p] ? " all day" : ""));
        if (w.dose[p] >= 0) c.add("given " + meatbox.medicine.Herbs.get(w.dose[p]).name + " for " + meatbox.medicine.Herbs.USE_NAME[w.doseUse[p]]);
        if (meatbox.medicine.Healers.healer(w) == p) c.add("THE BAND'S HEALER");
        if (w.apprentice == p) c.add("the healer's apprentice");
        if (w.healSkill[p] > 0) c.add("nursing skill " + w.healSkill[p] / 100 + "%");
        int base = p * meatbox.medicine.Herbs.NKNOW, known = 0;
        int best = -1, bestT = 0;
        for (int i = 0; i < meatbox.medicine.Herbs.NKNOW; i++) {
            if (w.herbBelief[base + i] == 0) continue;
            known++;
            int t = meatbox.medicine.Healers.trust(w, p, i / meatbox.medicine.Herbs.NUSE, i % meatbox.medicine.Herbs.NUSE);
            if (t > bestT) { bestT = t; best = i; }
        }
        if (known > 0) c.add("knows " + known + " remedy ideas" + (best >= 0 ? ", trusts most " + meatbox.medicine.Herbs.get(best / meatbox.medicine.Herbs.NUSE).name
                + " for " + meatbox.medicine.Herbs.USE_NAME[best % meatbox.medicine.Herbs.NUSE] : ""));
        if (!c.isEmpty()) sb.append("Care: ").append(String.join("; ", c)).append('\n');
    }

    /** "3 years", "4 months" or "12 days". */
    public static String since(int days) { return days >= 730 ? days / 365 + " years" : days >= 60 ? days / 30 + " months" : days + " days"; }
}
