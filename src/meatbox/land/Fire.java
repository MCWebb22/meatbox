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
 *  Wood is counted in loads (w.wood); w.burnAcc keeps the hundredths of a load
 *  left over, so small daily amounts are not lost to rounding.
 */
public final class Fire {
    private Fire() {}

    public static void burnToday(World w) {
        long defSum = 0;                                                          // hundredths C, summed over people
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p]) defSum += Math.max(0, COLD_COMFORT - (w.outT + Settlement.warmth(w, p)));
        long burn = ((long) w.popCount * BURN_COOK * 100 + BURN_HEAT * defSum) / 100;
        long have = (long) w.wood * 100 + w.burnAcc;
        if (have >= burn) { have -= burn; w.fireQ = 65536; }
        else { w.fireQ = burn == 0 ? 65536 : (int) (have * 65536 / burn); have = 0; }
        w.wood = (int) (have / 100);
        w.burnAcc = (int) (have % 100);
    }
}
