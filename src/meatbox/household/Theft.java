package meatbox.household;

import meatbox.core.World;
import meatbox.illness.CatalogueDsm;
import meatbox.society.Repute;
import meatbox.society.Society;
import meatbox.society.Ties;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  THEFT  -  taking food from another household's larder.
 * =============================================================================
 *  Once food is kept by households, there is something to steal. Each adult is
 *  checked once a week (on their own weekday):
 *    - hunger drives most of it: their hearth has under 2 days of food and they
 *      are thin [src~ Lee 1979, Wiessner 2005: theft in small bands is mostly of
 *      food, mostly in hungry times];
 *    - impulse (PSY_IMPULSE) and a carefree Prospecting temperament add to it;
 *      someone already called a cheat has less to lose;
 *    - kleptomania (CatalogueDsm.KLEPTOMANIA) steals whether hungry or not.
 *  They take from the fullest of a few larders they could reach that is not close
 *  kin's: up to a fifth of it, at most 10 days of their own hearth's need.
 *
 *  CAUGHT: more likely in a small band, where everyone sees everything. The food
 *  goes back, the victims hate the thief a little, and the band hears of it
 *  (Repute.deed: a hungry thief is judged more mildly). Where a chief rules
 *  (C_HIER high) he fines the thief's household as much again (Repute.punishThief).
 *  Not caught: the food is the thief's.
 */
public final class Theft {
    private Theft() {}

    static final int BASE_PER_MIL = 30;      // [tune] weekly chance per 1000 for a hungry, average person
    static final int KLEPTO_PER_MIL = 120;   // [tune] weekly, whatever their hunger
    static final int CAUGHT_PCT = 40;        // [tune] +25 in a band under 60 people

    /**
     * Daily, a seventh of the band each day: hungry free adults (and kleptomaniacs) may steal from another
     * larder; the chance rises with hunger, impulsiveness and a bad name, and falls for Judging types.
     */
    static void daily(World w) {
        var r = w.hhRng;
        int wd = w.day % 7;
        for (int p = wd; p < w.popHi; p += 7) {
            if (!w.alive[p] || w.age[p] < 14 * 365 || w.station[p] != meatbox.society.Society.ST_FREE) continue;
            int k = w.hearth[p];
            boolean klepto = w.health.hasAff(p, CatalogueDsm.KLEPTOMANIA.id);
            long need = Hearths.need(w, k);
            boolean hungry = w.larder[k] < need * 2 && w.fat[p] < FAT_OK;
            if (!hungry && !klepto) continue;
            int chance = hungry ? BASE_PER_MIL * (FAT_OK - w.fat[p]) / FAT_OK * 2 : 0;
            chance = chance * (100 - meatbox.law.Laws.effect(w, meatbox.law.Laws.THEFT) / 2) / 100;   // the law and its trials
            chance = chance * (50 + w.psy[p * NPSY + PSY_IMPULSE] / 100) / 100;
            if (!meatbox.people.Personality.OFF) chance = chance * (160 - meatbox.people.Personality.eff(w, p, meatbox.people.Personality.AX_J) / 2) / 100;
            if (w.repute[p] < -3000) chance = chance * 3 / 2;
            if (klepto) chance += KLEPTO_PER_MIL;
            if (r.below(1000) >= chance) continue;
            steal(w, p, k, need, hungry && !klepto);
        }
    }

    /**
     * One theft: picks the fullest of a few larders not close to p's own, takes a fifth (at most 10 days' need);
     * found out, it goes back.
     */
    static void steal(World w, int p, int k, long need, boolean hungry) {
        var r = w.hhRng;
        int victim = NOBODY;
        for (int i = 0; i < 6; i++) {                          // a few larders they could get at
            int q = r.below(Math.max(1, w.popHi));
            if (!w.alive[q]) continue;
            int v = w.hearth[q];
            if (v == k || !w.alive[v] || Hearths.closeness(w, p, v) >= 250) continue;
            if (victim == NOBODY || w.larder[v] > w.larder[victim]) victim = v;
        }
        if (victim == NOBODY || w.larder[victim] < RATION * 5) return;
        long take = Math.min(w.larder[victim] / 5, need * 10);
        Hearths.move(w, victim, k, take);
        w.thefts++;
        int pct = CAUGHT_PCT + (w.popCount < 60 ? 25 : 0);
        if (r.below(100) >= pct) {
            w.stolenKcal += take;
            meatbox.law.Laws.inquiry(w, p, victim, take);
            return;
        }
        Hearths.move(w, k, victim, take);                     // found out: it goes back
        w.theftsCaught++;
        if (w.caught[p] < 100) w.caught[p]++;
        Ties.add(w, victim, p, -50);
        int vs = meatbox.society.Bonds.spouseOf(w, victim);
        if (vs != NOBODY) Ties.add(w, vs, p, -40);
        Repute.deed(w, p, hungry ? -1200 : -2500, false);
        Repute.blame(w, p, Repute.K_THEFT);
        Society.note(w, p, "was caught taking food from " + Society.who(w, victim) + "'s larder");
        Repute.punishThief(w, p, victim, take);
    }
}
