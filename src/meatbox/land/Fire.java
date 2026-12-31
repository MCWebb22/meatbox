package meatbox.land;

import meatbox.build.Settlement;
import meatbox.core.World;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  FIRE  -  the tribe's one fire burns firewood for cooking and heating.
 * =============================================================================
 *  Each day it needs BURN_COOK per person, plus BURN_HEAT per person for each
 *  degree their home (outdoor + Settlement.warmth: house and clothes) is below
 *  COLD_COMFORT. Warmer houses burn less wood.
 *  w.fireQ = the share of that it got today (65536 = all of it). PersonDay
 *  uses fireQ to work out how cold each person gets.
 *
 *  When the woodpile is empty the camp burns what is at hand: deadwood, brush,
 *  bone and dung, SCRAP_FUEL per person a day. It covers cooking and some of
 *  the cold, so a glacial camp whose pile runs out suffers but does not all
 *  freeze in one night (on the steppe, bone was a main fuel: Mezhyrich).
 *
 *  Wood is counted in loads (w.wood); w.burnAcc keeps the hundredths of a load
 *  left over, so small daily amounts are not lost to rounding.
 */
public final class Fire {
    private Fire() {}

    public static final int SCRAP_FUEL = 12;   // [guess] hundredths of a load per person a day

    /**
     * Today's fire: wood burned for cooking (per person) and heat (per degree each person is below comfort,
     * indoors warmth counted). Short of wood, scraps are burned; fireQ (0..65536) is the share of the need met.
     */
    public static void burnToday(World w) {
        long defSum = 0;                                                          // hundredths C, summed over people
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p]) defSum += Math.max(0, COLD_COMFORT - (w.outT + Settlement.warmth(w, p)));
        long burn = ((long) w.popCount * BURN_COOK * 100 + BURN_HEAT * defSum) / 100;
        if (w.supply[meatbox.industry.Goods.POWER]) burn = burn * 60 / 100;     // [guess] electric cookers and heaters do part of it
        long coal = Math.min(burn / 2, meatbox.industry.Industry.hearthCoal(w));  // 1 kg of coal warms like 2 kg of wood [src~]; a load is 100 kg
        if (coal > 0) { w.ind[meatbox.industry.Goods.COAL] -= (int) coal; w.coalBurnt += coal; burn -= coal * 2; }
        long have = (long) w.wood * 100 + w.burnAcc;
        if (have < burn) {                                     // the woodpile is out: burn what is at hand
            long scrap = (long) w.popCount * SCRAP_FUEL;
            have += scrap;
            w.scrapBurned += scrap;
        }
        if (have >= burn) { have -= burn; w.fireQ = 65536; }
        else { w.fireQ = burn == 0 ? 65536 : (int) (have * 65536 / burn); have = 0; }
        w.wood = (int) (have / 100);
        w.burnAcc = (int) (have % 100);
    }
}
