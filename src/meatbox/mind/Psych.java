package meatbox.mind;

import meatbox.body.Genes;
import meatbox.body.Health;
import meatbox.core.Config;
import meatbox.core.World;
import meatbox.illness.Afflictions;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  PSYCH  -  the state of mind, rebuilt every day from body and circumstances.
 * =============================================================================
 *  psy[p*NPSY + PSY_xxx] is an OUTPUT for the behaviour code: it does not decide
 *  anything here. Each dimension = temperament (from genes) + stress + pain +
 *  disability + sickness + blood chemistry + every active condition's effect.
 *
 *  Grounding [src~ unless marked]:
 *   - chronic pain roughly doubles to quadruples depression risk and lowers mood
 *   - "sickness behaviour": fever and inflammation cut energy and social drive
 *   - anaemia, low O2 delivery, low glucose and uraemia cloud thinking
 *   - hypothyroid: low mood, low energy; hyperthyroid: anxiety, restlessness
 *   - hunger makes people irritable and low ("hangry") [src~ Keys 1950 Minnesota study]
 *   - aggression peaks in young men (age-crime curve) [src~]
 *
 *  Suicide is the one death decided here, as a daily hazard that rises with
 *  very low mood, impulsivity and psychosis. SUICIDE_BASE is [tune]d so a
 *  population lands near real rates (~10/100k/yr worldwide, WHO 2019).
 */
public final class Psych {
    private Psych() {}

    /** The 8 dimensions while they are being added up (stored with clamping at the end). */
    private static final class State { int mood, anx, energy, cog, imp, agg, social, reality; }

    /** Rebuild p's state of mind for today, then update their stress load. In order of the sum. */
    public static void compute(World w, Health h, int p, int years) {
        State m = temperament(w, p, years);
        stressAndPain(w, m, p, years);
        bodyAndBlood(w, m, p);
        hungerAndCold(w, m, p);
        conditions(h, m);
        store(w, m, p);
        stressLoad(w, h, p, years);
    }

    /** The starting point: genes (mood, anxiety, impulsiveness), age and sex. */
    private static State temperament(World w, int p, int years) {
        final int lb = p * Genes.NFAM;
        int gMood = (w.liab[lb + Genes.G_MOOD] & 0xFF) - 128;
        int gAnx = (w.liab[lb + Genes.G_ANXIETY] & 0xFF) - 128;
        int gExt = (w.liab[lb + Genes.G_EXTERNAL] & 0xFF) - 128;
        State m = new State();
        m.mood = 1000 - gMood * 15;
        m.anx = 1500 + gAnx * 15;
        m.energy = 8000;
        m.cog = w.func[p * NFN + FN_COGNITION];
        m.imp = 2000 + gExt * 15 + (years < 25 ? (25 - years) * 120 : 0);   // impulse control matures ~25
        m.agg = 1000 + gExt * 10;
        if (w.sex[p] == SEX_M && years >= 15 && years <= 30) m.agg += 1500;
        m.social = 2000;
        m.reality = 0;
        return m;
    }

    /** Stress, pain, and (from age 5) not being able to walk. */
    private static void stressAndPain(World w, State m, int p, int years) {
        int st = w.stress[p];
        m.mood -= st * 6 / 10; m.anx += st / 2; m.energy -= st / 4; m.agg += st / 8; m.social -= st / 4;
        int pain = w.blood[p * BLOOD_N + B_PAIN];
        m.mood -= pain / 3; m.energy -= pain / 2; m.agg += pain / 10; m.social -= pain / 5;
        if (years >= 5) m.mood -= (HP_MAX - w.func[p * NFN + FN_MOBILITY]) / 6;
    }

    /** Fever, low oxygen, blood sugar, thyroid. */
    private static void bodyAndBlood(World w, State m, int p) {
        final int bb = p * BLOOD_N, b2 = p * BLOOD2_N;
        int temp = w.blood[bb + B_TEMP];
        if (temp > 3750) { m.energy -= (temp - 3750) * 10; m.social -= (temp - 3750) * 10; }
        int perf = w.blood[bb + B_PERF];
        m.energy -= (HP_MAX - perf) / 2;
        int glu = w.blood2[b2 + B2_GLU];
        if (glu < 350) { m.cog -= (350 - glu) * 20; m.agg += (350 - glu) * 10; }
        else if (glu > 1500) { m.energy -= (glu - 1500) / 2; m.cog -= (glu - 1500) / 3; }
        int meta = w.blood2[b2 + B2_META] - HP_MAX;
        m.energy += meta / 2;
        if (meta > 0) m.anx += meta / 2; else { m.mood += meta / 3; m.cog += meta / 4; }
    }

    /** Hungry people are low and irritable; cold people are low. */
    private static void hungerAndCold(World w, State m, int p) {
        int fat = Health.nutrition(w, p);
        if (fat < 5000) { m.mood -= (5000 - fat) / 3; m.agg += (5000 - fat) / 5; m.energy -= (5000 - fat) / 3; }
        int warm = Health.exposure(w, p);
        if (warm < 7000) m.mood -= (7000 - warm) / 4;
    }

    /** Every active condition's psy(...) effect, added up earlier today by Health.afflictions. */
    private static void conditions(Health h, State m) {
        int[] acc = h.psyAcc;
        m.mood += acc[PSY_MOOD]; m.anx += acc[PSY_ANXIETY]; m.energy += acc[PSY_ENERGY]; m.cog += acc[PSY_COGNITION];
        m.imp += acc[PSY_IMPULSE]; m.agg += acc[PSY_AGGRESSION]; m.social += acc[PSY_SOCIAL]; m.reality += acc[PSY_REALITY];
    }

    /** Clamp each dimension to its range and write it to w.psy. */
    private static void store(World w, State m, int p) {
        final int pb = p * NPSY;
        w.psy[pb + PSY_MOOD] = (short) clamp(m.mood, -HP_MAX, HP_MAX);
        w.psy[pb + PSY_ANXIETY] = (short) clamp(m.anx, 0, HP_MAX);
        w.psy[pb + PSY_ENERGY] = (short) clamp(m.energy, 0, HP_MAX);
        w.psy[pb + PSY_COGNITION] = (short) clamp(m.cog, 0, HP_MAX);
        w.psy[pb + PSY_IMPULSE] = (short) clamp(m.imp, 0, HP_MAX);
        w.psy[pb + PSY_AGGRESSION] = (short) clamp(m.agg, 0, HP_MAX);
        w.psy[pb + PSY_SOCIAL] = (short) clamp(m.social, -HP_MAX, HP_MAX);
        w.psy[pb + PSY_REALITY] = (short) clamp(m.reality, 0, HP_MAX);
    }

    /** The stress load (w.stress) decays, and rises with pain, conditions and not walking. */
    private static void stressLoad(World w, Health h, int p, int years) {
        int s = w.stress[p];
        s -= s >> STRESS_DECAY_SH;
        s += w.blood[p * BLOOD_N + B_PAIN] / 400 + h.stressAdd;
        if (years >= 5 && w.func[p * NFN + FN_MOBILITY] < 3000) s += 3;
        w.stress[p] = (char) clamp(s, 0, HP_MAX);
    }

    /** Daily suicide hazard. Returns true if the person dies today. */
    public static boolean suicide(World w, int p, int years) {
        if (years < 10) return false;
        int pb = p * NPSY;
        int mood = w.psy[pb + PSY_MOOD];
        if (mood > SUICIDE_MOOD) return false;
        double x = (SUICIDE_MOOD - mood) / (double) (HP_MAX + SUICIDE_MOOD);       // 0..1
        double rate = SUICIDE_BASE * x * x
                    * (1 + w.psy[pb + PSY_IMPULSE] / 10000.0)
                    * (1 + w.psy[pb + PSY_REALITY] / 10000.0);
        long p32 = (long) (rate * 4294967296.0 / 36500000.0);
        return w.rng.next32() < p32;
    }

    /**
     * Someone died: their close family grieve. Mother/father of the dead, the dead's
     * children, and siblings (same mother). Losing a child is weighted heaviest,
     * then a parent in childhood [src~ bereavement literature]; children who lose
     * a parent carry it as an adverse childhood experience.
     */
    public static void bereave(World w, int dead) {
        Health h = w.health;
        if (h == null) return;
        int deadYears = Config.years(w.age[dead]);
        int m = w.livingMother(dead), f = w.livingFather(dead);
        if (m != NOBODY) grieve(w, h, m, deadYears < 1 ? 7000 : 10000);
        if (f != NOBODY) grieve(w, h, f, deadYears < 1 ? 5000 : 8000);
        for (int i = 0; i < w.popHi; i++) {
            if (!w.alive[i] || i == dead) continue;
            if (w.isChildOf(i, dead)) {
                int y = Config.years(w.age[i]);
                if (y < 15 && w.ace[i] < 100) w.ace[i]++;
                grieve(w, h, i, y < 2 ? 3000 : y < 15 ? 9000 : 6000);
            } else if (w.sameMother(i, dead)) {             // brothers and sisters, even if mother is dead
                grieve(w, h, i, 4000);
            }
        }
    }

    public static void grieve(World w, Health h, int p, int sev) {
        Health.addStress(w, p, sev / 2);
        h.rollEvent(p, Afflictions.BEREAVE, sev);
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
