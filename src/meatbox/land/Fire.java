package meatbox.land;

import meatbox.core.World;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  FIRE  -  the tribe's one fire burns firewood for cooking and heating.
 * =============================================================================
 *  Each day it needs BURN_COOK per person, plus BURN_HEAT per person for each
 *  degree the hut (outdoor + SHELTER_BONUS) is below COLD_COMFORT.
 *  w.fireQ = the share of that it got today (65536 = all of it). PersonDay
 *  uses fireQ to work out how cold each person gets.
 *
 *  Wood is counted in loads (w.wood); w.burnAcc keeps the hundredths of a load
 *  left over, so small daily amounts are not lost to rounding.
 */
public final class Fire {
    private Fire() {}

    public static void burnToday(World w) {
        int heatDef = Math.max(0, COLD_COMFORT - (w.outT + SHELTER_BONUS));      // hundredths C
        long burn = (long) w.popCount * (BURN_COOK * 100 + BURN_HEAT * heatDef) / 100;
        long have = (long) w.wood * 100 + w.burnAcc;
        if (have >= burn) { have -= burn; w.fireQ = 65536; }
        else { w.fireQ = burn == 0 ? 65536 : (int) (have * 65536 / burn); have = 0; }
        w.wood = (int) (have / 100);
        w.burnAcc = (int) (have % 100);
    }
}
