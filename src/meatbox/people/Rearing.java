package meatbox.people;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  REARING  -  nursing and birth spacing, children's work, grandmothers, orphans.
 * =============================================================================
 *  BIRTH SPACING. A nursing mother does not ovulate while the baby suckles
 *  often (lactational amenorrhoea). Foragers nurse on demand for 2-3 years and
 *  have no soft weaning foods, so births come ~3-4 years apart: !Kung 44
 *  months, Hadza ~40, Ache 37. Farmers wean earlier onto porridge and animal
 *  milk, so births come ~2.5 years apart and farmers have more children
 *  [src Konner & Worthman 1980; Howell 1979; Hill & Hurtado 1996; Blurton Jones
 *  1986; Bocquet-Appel 2011]. Before this file the pause was a fixed 730 days.
 *  Now:
 *    - it starts at LAM_FORAGER or LAM_FARMER days,
 *    - it runs faster for a well-fed mother and slower for a thin one: how
 *      soon ovulation returns follows her energy balance [src Valeggia &
 *      Ellison 2009 "metabolic load"],
 *    - it ends within LAM_AFTER_LOSS days if the baby dies or is stillborn,
 *      which is why high infant mortality shortens birth intervals
 *      [src Knodel 1968; Jones 1989],
 *    - it runs slower while foraging pays badly (LEAN_NURSE_PCT).
 *
 *  CHILDREN'S WORK. Hadza children forage from ~5 but bring in little; skill
 *  and strength take until the twenties, and returns peak around 30-45
 *  [src Blurton Jones et al. 1989; Kaplan et al. 2000; Crittenden et al. 2013].
 *  foragePct() is that curve. A mother carrying a nursing baby gathers less,
 *  unless her own mother is there to help [src Hurtado et al. 1985; Hrdy 2009].
 *
 *  GRANDMOTHERS. Past childbearing, Hadza women forage the longest hours of
 *  anyone, and their daughters' children are better fed for it, most of all in
 *  the hungry season [src Hawkes, O'Connell & Blurton Jones 1989, 1997]. In 9
 *  of 12 populations a living maternal grandmother raised child survival
 *  [src Sear & Mace 2008]. Here: older women lean harder to foraging (Mind),
 *  and when rations run short a child with a living maternal grandmother is
 *  fed ahead of others (rationRank).
 *
 *  ORPHANS. A child whose mother dies (or leaves) is taken in: the maternal
 *  grandmother first, then a mother's sister, the father's wife, the father;
 *  a baby goes to a nursing woman if there is one (wet nursing is found in
 *  most societies [src Hrdy 2009 ch.9]). An orphan with no one goes short
 *  first: mother's death raised child mortality in every population Sear &
 *  Mace reviewed.
 *
 *  No random numbers are drawn here.
 */
public final class Rearing {
    private Rearing() {}

    public static final int LAM_FORAGER = 760;    // [src~] days of nursing pause: forager IBI ~40 mo = pause + ~6 mo waiting + 9 mo pregnancy
    public static final int LAM_FARMER  = 430;    // [src~] farmer IBI ~30 mo (weaning foods)
    public static final int LAM_AFTER_LOSS = 45;  // [src~] ovulation returns ~1-2 months after a baby dies

    /** The nursing pause after a live birth, in days. */
    public static int lamDays(World w, int m) {
        return w.fields > 0 || w.milkPct >= 5 ? LAM_FARMER : LAM_FORAGER;
    }

    /**
     * One day of the nursing pause: a well-fed mother's runs a quarter faster, a thin one's
     * a quarter slower. In lean times (w.leanQ) it also stands still on up to LEAN_NURSE_PCT % of days.
     */
    public static int pauseStep(World w, int fat) {
        if (w.day % 100 < LEAN_NURSE_PCT * (65536 - w.leanQ) / 65536) return 0;
        if ((w.day & 3) != 0) return 1;
        return fat >= 8000 ? 2 : fat < 3000 ? 0 : 1;
    }

    /** Birth: the baby's grandmother, and the mother's pause. */
    public static void born(World w, int c, int m) {
        int g = w.livingMother(m);
        w.gma[c] = (char) (g == NOBODY ? NOBODY : g);
        w.gmaSer[c] = g == NOBODY ? 0 : w.serial[g];
        w.lastBirth[m] = w.day;
        w.preg[m] = (short) -lamDays(w, m);
    }

    /** Stillbirth: no baby to nurse, so the pause is short. */
    public static void stillborn(World w, int m) {
        w.lastBirth[m] = w.day;
        w.preg[m] = (short) -LAM_AFTER_LOSS;
    }

    // =====================================================================================
    //  WORK
    // =====================================================================================
    /**
     * Percent of an adult's foraging haul person p brings in. By age: 5-7 10 %,
     * 8-10 25 %, 11-13 45 %, 14-17 75 % [src~ Blurton Jones 1989; Kaplan 2000 fig.2].
     * A mother nursing a baby: 75 %, or 90 % if her own mother helps [src~ Hurtado 1985].
     */
    public static int foragePct(World w, int p, int years) {
        int pct = years < 8 ? 10 : years < 11 ? 25 : years < 14 ? 45 : years < 18 ? 75 : 100;
        if (w.sex[p] == SEX_F && w.preg[p] < 0) {
            int g = w.livingMother(p);
            pct = pct * (g != NOBODY && !w.bed[g] && years(w.age[g]) < 75 ? 90 : 75) / 100;
        }
        return pct;
    }

    /**
     * Percent of the food urge by who they are: past childbearing (45-69), women
     * lean harder to foraging [src~ Hawkes 1989, 1997]; a mother nursing a baby
     * less (she spends more days minding it at camp) [src~ Hurtado 1985];
     * children under 10 less (short trips near camp, much play) [src~ Blurton Jones 1989].
     */
    public static int grannyPct(World w, int p, int years) {
        if (years < 10) return 50;
        if (w.sex[p] != SEX_F) return 100;
        if (years > FERTILE_MAX && years < 70) return 140;
        return w.preg[p] < 0 ? 75 : 100;
    }

    /**
     * Standing for short rations (low = fed first). A child under 15 with no
     * one to look after them goes short first; one with a living maternal
     * grandmother is fed sooner.
     */
    public static int rationRank(World w, int p, int years) {
        int r = w.rank[p] & 0xFF;
        if (years >= 15) return r;
        if (w.carerOf(p) == NOBODY) r = Math.min(255, r + 80);
        if (w.livingGrandmother(p) != NOBODY) r = r * 2 / 3;
        return r;
    }

    // =====================================================================================
    //  DEATHS AND DEPARTURES
    // =====================================================================================
    /** p is dying (death) or leaving (!death). Called while p is still counted as alive. */
    public static void died(World w, int p, boolean death) {
        if (death && w.age[p] < 730) {                       // a baby died: the mother's pause ends soon
            int m = w.livingMother(p);
            if (m != NOBODY && w.preg[m] < -LAM_AFTER_LOSS && w.lastBirth[m] == w.day - w.age[p])
                w.preg[m] = (short) -LAM_AFTER_LOSS;
        }
        if (w.age[p] < 15 * 365) return;                     // a child raises no one
        for (int c = 0; c < w.popHi; c++) {
            if (!w.alive[c] || c == p || w.age[c] >= 15 * 365) continue;
            boolean mine = (w.mother[c] == p && w.momSerial[c] == w.serial[p])
                        || (w.foster[c] == p && w.fosterSer[c] == w.serial[p] && w.livingMother(c) == NOBODY);
            if (!mine) continue;
            int f = pickFoster(w, c, p);
            w.foster[c] = (char) (f == NOBODY ? NOBODY : f);
            w.fosterSer[c] = f == NOBODY ? 0 : w.serial[f];
            if (f != NOBODY) {
                w.fostered++;
                if (w.age[c] < 365 && w.sex[f] == SEX_F && w.preg[f] < 0) w.wetNursed++;
            }
        }
    }

    /** Who takes child c in when 'gone' (their carer) is gone. Kin first; a baby goes to a nursing woman. */
    static int pickFoster(World w, int c, int gone) {
        boolean baby = w.age[c] < 365;
        int gma = w.livingGrandmother(c), dad = w.livingFather(c);
        int dadWife = dad != NOBODY && w.spouse[dad] != NOBODY && w.alive[w.spouse[dad]]
                && w.serial[w.spouse[dad]] == w.spouseSer[dad] ? w.spouse[dad] : NOBODY;
        int goneMom = w.momSerial[gone];
        int best = NOBODY, bestScore = 0;
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q] || q == gone || q == c || w.bed[q]) continue;
            int yrs = years(w.age[q]);
            int score;
            if (q == gma) score = 6;
            else if (w.sex[q] == SEX_F && goneMom != 0 && w.momSerial[q] == goneMom && yrs >= 16) score = 5;   // the mother's sister
            else if (q == dadWife) score = 4;
            else if (q == dad && !baby) score = 3;
            else if (w.sex[q] == SEX_F && yrs >= 18 && yrs <= 55) score = 1;
            else continue;
            if (baby && w.sex[q] == SEX_F && w.preg[q] < 0) score += 6;                       // she can nurse it
            if (score > bestScore) { bestScore = score; best = q; }
        }
        return best;
    }

    /** Whole years in `days` days. */
    private static int years(int days) { return meatbox.core.Config.years(days); }
}
