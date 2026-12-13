package meatbox.body;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  BODY CHEMISTRY  -  organs -> blood values, once per person per day.
 * =============================================================================
 *  PersonDay.bloodstream calls, in this order:
 *    update(p)      haemoglobin, glucose, metabolism (thyroid)
 *    pressure(p)    blood pressure, once blood volume is known
 *    immunity(p)    immune strength today (also kept in w.immun)
 *  and PersonDay.bodyHeals calls
 *    wear(p)        slow damage healing does not undo: high glucose and high
 *                   blood pressure scar vessels, kidneys, eyes, nerves, heart
 *
 *  Conditions shift these through Health's accumulators (blOff, immunoPct),
 *  which Health.afflictions fills earlier the same day.
 */
public final class BodyChemistry {
    final World w;
    final Health h;
    /** The blood-chemistry engine for h's world (one per world). */
    public BodyChemistry(Health h) { this.h = h; this.w = h.w; }

    /** Immune clearing per day: babies 50%, toddlers 75%, adults 100%, -2%/yr after 60. */
    public static int immuneStrength(int years) {
        if (years < 1) return IMMUNE_CLEAR >>> 1;
        if (years < 5) return IMMUNE_CLEAR * 3 / 4;
        if (years <= 60) return IMMUNE_CLEAR;
        int pct = Math.max(30, 100 - 2 * (years - 60));
        return pct * IMMUNE_CLEAR / 100;
    }

    /** Haemoglobin, glucose, blood pressure, metabolism. Call before perfusion. */
    public void update(int p, int years, int fat) {
        final int hb = p * NPARTS, b2 = p * BLOOD2_N;
        final char[] hp = w.hp;
        // haemoglobin: marrow makes red cells (needs kidney EPO and food); ~1/60 per day toward target
        int target = (w.sex[p] == SEX_F && years >= 13 ? 9300 : HP_MAX) + h.blOff[B2_HB];
        int kid = Math.min(HP_MAX, hp[hb + L_KIDNEY] + hp[hb + R_KIDNEY]);
        long prod = (long) target * hp[hb + MARROW] / HP_MAX * (5000 + kid / 2) / HP_MAX;
        if (fat < 3000) prod = prod * (6000 + fat * 4 / 3) / HP_MAX;
        prod = Math.max(1500, prod);
        int hgb = w.blood2[b2 + B2_HB];
        hgb += (int) ((prod - hgb) / 60);
        w.blood2[b2 + B2_HB] = (char) Math.max(500, Math.min(12000, hgb));

        // glucose: pancreas under ~40% can't make enough insulin; starvation, liver and
        // adrenal failure drop it [src~ physiology]
        int panc = hp[hb + PANCREAS];
        int glu = 500 + h.blOff[B2_GLU] + (panc < 4000 ? (4000 - panc) / 3 : 0);
        if (fat < 1000) glu -= (1000 - fat) / 5;
        // the pituitary drives the thyroid and the adrenals' cortisol: losing it fails both [src~]
        final int pit = hp[hb + PITUITARY];
        int liver = hp[hb + LIVER], adr = Math.min(hp[hb + ADRENALS], pit);
        if (liver < 2500) glu -= (2500 - liver) / 15;
        if (adr < 2500) glu -= (2500 - adr) / 20;
        w.blood2[b2 + B2_GLU] = (char) Math.max(150, Math.min(6000, glu));

        // metabolic rate: thyroid output
        int thy = Math.min(hp[hb + THYROID], pit);
        int meta = HP_MAX + h.blOff[B2_META] - (thy < 5000 ? (5000 - thy) / 2 : 0);
        w.blood2[b2 + B2_META] = (char) Math.max(3000, Math.min(20000, meta));
    }

    /** Blood pressure from heart, volume, adrenals and conditions. Call after volume is known. */
    public void pressure(int p, int vol) {
        final int hb = p * NPARTS;
        int bp = 120 + h.blOff[B2_BP];
        if (vol < 9000) bp -= (9000 - vol) / 50;
        int heart = w.hp[hb + HEART], adr = w.hp[hb + ADRENALS];
        if (heart < 5000) bp -= (5000 - heart) / 100;
        if (adr < 3000) bp -= (3000 - adr) / 60;
        int kid = w.hp[hb + L_KIDNEY] + w.hp[hb + R_KIDNEY];
        if (kid < 8000) bp += (8000 - kid) / 250;                     // failing kidneys raise pressure
        w.blood2[p * BLOOD2_N + B2_BP] = (char) Math.max(30, Math.min(280, bp));
    }

    /** Immune strength today, 0..10000 relative to a healthy adult. */
    public int immunity(int p, int years) {
        final int hb = p * NPARTS;
        long im = (long) immuneStrength(years) * HP_MAX / IMMUNE_CLEAR;
        im = im * (7000 + w.hp[hb + SPLEEN] * 3 / 10) / HP_MAX;       // no spleen: ~70%
        im = im * (3000 + w.hp[hb + MARROW] * 7 / 10) / HP_MAX;
        im = im * (8000 + w.hp[hb + LYMPH] / 5) / HP_MAX;              // lymph nodes: ~80% without them [guess]
        im = im * (100 - h.immunoPct) / 100;
        int glu = w.blood2[p * BLOOD2_N + B2_GLU];
        if (glu > 1000) im = im * 8 / 10;                              // [src~] hyperglycaemia impairs neutrophils
        im = im * (HP_MAX - w.stress[p] / 5) / HP_MAX;                // chronic stress (cortisol)
        if (years < LEAN_CHILD_YEARS && w.leanQ < 65536)               // lean times: small children are the first to go short
            im = im * (65536L * 100 - (65536L - w.leanQ) * LEAN_CHILD_IMMUNE_PCT) / (65536L * 100);   // [src~ Pelletier 1995]
        w.immun[p] = (char) Math.max(0, Math.min(HP_MAX, im));
        return (int) im;
    }

    // =====================================================================================
    //  SLOW DAMAGE THAT HEALING DOES NOT UNDO
    // =====================================================================================
    /** Per-part chronic wear for today, written into wear[]. Returns true if any. */
    public final int[] wear = new int[NPARTS];
    /**
     * Long-term wear from high blood sugar and high blood pressure on vessels, kidneys, eyes, heart and nerves.
     * Fills wear[] for today; false when there is none (the usual case).
     */
    public boolean wear(int p) {
        int glu = w.blood2[p * BLOOD2_N + B2_GLU], bp = w.blood2[p * BLOOD2_N + B2_BP];
        boolean any = false;
        int g = glu > GLU_DAMAGE ? (glu - GLU_DAMAGE) >> 7 : 0;        // [tune] ~1/day at 9 mmol/L
        int b = bp > BP_DAMAGE ? (bp - BP_DAMAGE) >> 4 : 0;            // [tune] ~1/day at 156 mmHg
        if (g == 0 && b == 0) return false;
        for (int k = 0; k < NPARTS; k++) wear[k] = 0;
        if (g > 0) {
            wear[VESSELS] += g; wear[L_KIDNEY] += g; wear[R_KIDNEY] += g;
            wear[L_EYE] += g; wear[R_EYE] += g; wear[NERVES] += g;    // diabetic micro/macrovascular damage [src]
            any = true;
        }
        if (b > 0) {
            wear[VESSELS] += b; wear[L_KIDNEY] += b; wear[R_KIDNEY] += b; wear[HEART] += (b + 1) >> 1;
            if (bp > 180) { wear[BRAIN] += 1; wear[L_EYE] += 1; wear[R_EYE] += 1; }
            any = true;
        }
        return any;
    }
}
