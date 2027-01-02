package meatbox.land;

import meatbox.build.Research;
import meatbox.build.Settlement;
import meatbox.build.Water;
import meatbox.core.World;
import meatbox.tech.Animals;
import meatbox.tech.Structures;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  DIRT  -  how fouled the camp's water and ground are, and its rats.
 * =============================================================================
 *  A band that moves on leaves its middens behind; a village sits on them.
 *  The Neolithic rise in births came with a rise in deaths from crowd and
 *  faecal disease (Bocquet-Appel 2011, Science 333: 560). Once a month:
 *
 *    w.contam (0..10000, the CH_WATER risk channel and the faecal route of
 *    Contagion) = WATER_CONTAM (a small camp by a stream) x
 *      crowding   people in the camp: 25 = x1, 175 = x2, 500 = x4 (at most)
 *      settled    years at this camp site: +50 % after 20 years
 *      herds      big animals per person: +15 % per head, at most +30 %
 *                 (dung in the water, animals' germs)
 *      rodents    +20 % at full rodents
 *    and less with clean water and drains:
 *      a dug well (standing)  x 0.6   groundwater instead of the stream
 *      drains and sewers (known, Indus 2,600 BCE) x 0.6
 *      piped, filtered water  x 0.25
 *
 *    w.rodents (0..10000, CH_RODENTS: plague, leptospirosis) = house mice
 *    once grain is stored (from 10,000 BCE in the catalogue), black rats,
 *    which carry plague fleas, once they reach this land (Roman times):
 *    times how settled the camp is, times crowding.
 *
 *  No random numbers.
 */
public final class Dirt {
    private Dirt() {}

    static int mouse = -1, rat = -1, wellId = -1, sewers = -1, soap, toilet, germs, chlorine, pesticides;
    /** Resolves the mouse, rat, well and sewer ids from the catalogues, once. */
    static synchronized void ids() {
        if (mouse >= 0) return;
        for (Animals.Animal a : Animals.ALL) {
            if (a.latin.equals("Mus musculus")) mouse = a.id;
            if (a.latin.equals("Rattus rattus")) rat = a.id;
        }
        wellId = Structures.get("well").id;
        soap = meatbox.tech.Techs.get("soap").id;
        toilet = meatbox.tech.Techs.get("flush_toilet").id;
        germs = meatbox.tech.Techs.get("germ_theory").id;
        chlorine = meatbox.tech.Techs.get("chlorination").id;
        pesticides = meatbox.tech.Techs.get("pesticides").id;
        sewers = meatbox.tech.Techs.get("sewers").id;
    }

    /** Daily hook: does the monthly update on day 10 of each 30. */
    public static void day(World w) {
        if (w.day % 30 != 10) return;
        month(w);
    }

    /** Years the camp has stood where it is. */
    public static int settledYears(World w) { return (w.day - w.campSince) / 365; }

    /**
     * Monthly: how many rodents live about the camp (mice need stored grain, rats need their arrival date; both
     * need a camp that stays put) and how fouled the water is (crowding, years settled, big herds and rodents
     * raise it; a well, sewers and piped water cut it). Sets w.rodents and w.contam, 0..10000.
     */
    public static void month(World w) {
        ids();
        int pop = Math.max(1, w.popCount);
        long crowd = Math.min(400, 100 + Math.max(0, pop - 25) * 100 / 150);     // %
        int yrs = settledYears(w);
        long settled = 100 + Math.min(50, yrs * 50 / 20);                        // %
        long big = 0;
        for (int a = 0; a < w.herd.length; a++) if (w.herd[a] > 0 && Animals.ALL.get(a).kg >= 100) big += w.herd[a];
        long herds = 100 + Math.min(30, big * 15 / pop);                          // %
        // rodents: mice with stored grain, rats once they have come; both need a camp that stays put
        int year = Research.calendar(w);
        boolean grain = Farming.farms(w);
        long sedentary = Math.min(100, yrs * 100 / 10);                          // % after 10 years in one place
        long r = 0;
        if (grain && year >= Animals.ALL.get(mouse).from) r += 4000;
        if (year >= Animals.ALL.get(rat).from) r += grain ? 6000 : 2000;
        w.rodents = (int) Math.min(HP_MAX, r * sedentary / 100 * crowd / 200);
        if (meatbox.industry.Industry.works(w, pesticides)) w.rodents /= 2;
        long rod = 100 + 20L * w.rodents / HP_MAX;                               // %
        long clean = 100;
        if (wellStanding(w)) clean = clean * 60 / 100;
        if (w.known[sewers] && pop >= 200) clean = clean * 60 / 100;
        if (Water.piped(w)) clean = clean * 25 / 100;
        clean = clean * (100 - Math.min(50, w.wBonus[Structures.W_CLEAN])) / 100;          // bathhouses, small beer instead of water
        clean = clean * (100 - meatbox.law.Laws.effect(w, meatbox.law.Laws.CLEAN) / 4) / 100;   // middens and latrines away from the water
        if (w.known[soap]) clean = clean * 90 / 100;                                       // [guess] each of these
        if (w.known[toilet]) clean = clean * 70 / 100;
        if (w.known[germs]) clean = clean * 70 / 100;                                      // boiling, washing hands
        if (meatbox.industry.Industry.works(w, chlorine)) clean = clean * 30 / 100;
        long c = WATER_CONTAM * crowd / 100 * settled / 100 * herds / 100 * rod / 100 * clean / 100;
        w.contam = (int) Math.max(0, Math.min(HP_MAX, c));
    }

    /** Is there a standing well? */
    static boolean wellStanding(World w) {
        for (int b = 0; b < w.bHi; b++) if (w.bType[b] == wellId && Settlement.standing(w, b)) return true;
        return false;
    }
}
