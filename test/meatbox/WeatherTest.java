package meatbox;

import meatbox.build.Research;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.CatalogueGbd;
import meatbox.weather.Disasters;
import meatbox.weather.Weather;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  WEATHER TEST  -  rain, wind and snow in real ranges; disasters do what they say
 * =============================================================================
 *  1. 60 years of sky: wet days, rain, snow and gales a year are in a temperate
 *     range, snow falls only in the cold, and wet days come in spells.
 *  2. Disasters happen, but not every year of every kind.
 *  3. Flood: takes wild food on the floodplain and never makes the store go wrong.
 *  4. Fire: burns woods, stops at water and the camp, leaves seedlings.
 *  5. Earthquake: the strongest shock fells more houses than the weakest.
 *  6. The same seed gives the same sky.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class WeatherTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    public static void main(String[] args) {
        // ---- 1. the sky -----------------------------------------------------------
        World w = start(-3_000);
        int years = 60, wetAfterWet = 0, wet = 0, warmSnow = 0, badStore = 0;
        boolean yesterday = false;
        for (int d = 0; d < years * 365; d++) {
            w.sim.day();
            if (yesterday) { wet++; if (w.skyWet) wetAfterWet++; }
            yesterday = w.skyWet;
            if (w.sky == Weather.SNOW && w.outT > 100) warmSnow++;
            if (w.larderSum > w.food || w.reserve < 0 || w.soilWater < 0 || w.snowPack < 0) badStore++;
        }
        double mm = w.rainTotal / 10.0 / years, days = w.wetDays / (double) years, gales = w.galeDays / (double) years;
        check(mm > 450 && mm < 1100, String.format("%.0f mm of rain a year", mm));
        check(days > 110 && days < 180, String.format("%.0f wet days a year", days));
        check(gales > 0.3 && gales < 6, String.format("%.1f gales a year", gales));
        check(w.snowDays > 0 && warmSnow == 0, w.snowDays / years + " days of snow a year, none of them warm");
        check(wetAfterWet * 100 / wet > 50 && days < 182, "rain comes in spells: " + wetAfterWet * 100 / wet + " % of wet days are followed by another");
        check(badStore == 0, "food, granary, soil and snow never go below nothing");

        // ---- 2. how often -----------------------------------------------------------
        int all = 0, worst = 0;
        for (int k = 0; k < Disasters.NK; k++) { all += w.disCount[k]; worst = Math.max(worst, w.disCount[k]); }
        check(all >= 5 && worst <= years, all + " disasters in " + years + " years, the commonest kind " + worst + " times");

        // ---- 3. a flood ---------------------------------------------------------------
        w = start(-20_000);
        w.day = 200;
        long before = floodplain(w), others = total(w) - before;
        w.river = 3 * Disasters.FLOOD;
        Disasters.flood(w);
        check(w.disCount[Disasters.K_FLOOD] == 1 && before > 0 && floodplain(w) < before / 2, "a great flood strips the floodplain: wild food " + before + " to " + floodplain(w));
        check(total(w) - floodplain(w) == others, "and leaves the hills alone");
        long lar = 0, had = w.food;
        long lost = Disasters.loseFood(w, 50);
        for (int p = 0; p < w.popHi; p++) lar += w.larder[p];
        check(lost > 0 && had - lost == w.food && lar == w.larderSum && lar <= w.food, "losing half the store adds up");

        // ---- 4. a fire -----------------------------------------------------------------
        w = start(-20_000);
        int from = -1;
        for (int i = 0; i < MAP_SIZE && from < 0; i++)
            if (w.map[i] == T_TREE && Math.max(Math.abs(i % MAP_W - w.homeX), Math.abs(i / MAP_W - w.homeY)) > 3) from = i;
        byte[] was = w.map.clone();
        int[] done = Disasters.burn(w, from, 300);
        int burned = 0, wrong = 0;
        for (int i = 0; i < MAP_SIZE; i++) {
            if (w.map[i] == was[i]) continue;
            burned++;
            if (was[i] == T_WATER || w.map[i] != T_SEED || Math.max(Math.abs(i % MAP_W - w.homeX), Math.abs(i / MAP_W - w.homeY)) <= 1) wrong++;
        }
        check(done[0] > 10 && burned > 0 && burned <= done[0] && wrong == 0, done[0] + " tiles burned; water and camp did not");

        // ---- 5. earthquakes ---------------------------------------------------------------
        int weak = quake(0), strong = quake(3);
        check(strong > weak, "the weakest shock felled " + weak + " buildings, the strongest " + strong);
        check(CatalogueGbd.BURIED.id > 0, "people can be buried by a falling house");

        // ---- 6. repeatable ------------------------------------------------------------------
        World a = start(-3_000), b = start(-3_000);
        for (int d = 0; d < 5 * 365; d++) { a.sim.day(); b.sim.day(); }
        check(a.rainTotal == b.rainTotal && a.river == b.river && a.popCount == b.popCount && a.food == b.food, "the same seed gives the same sky");

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Buildings felled by a shock of intensity VI + k in a farming village 25 years old. */
    static int quake(int k) {
        World w = start(-3_000);
        for (int d = 0; d < 25 * 365; d++) w.sim.day();
        int was = w.disWrecked;
        Disasters.shake(w, k);
        return w.disWrecked - was;
    }

    /** Wild food on the floodplain. */
    static long floodplain(World w) {
        long s = 0;
        for (int i = 0; i < MAP_SIZE; i++) if (w.ground[i] == meatbox.land.Terrain.G_FLOOD) s += w.forage[i];
        return s;
    }

    /** Wild food everywhere. */
    static long total(World w) {
        long s = 0;
        for (int i = 0; i < MAP_SIZE; i++) s += w.forage[i];
        return s;
    }

    /** The fixed-seed world, with its people knowing what was known by `year`. */
    static World start(int year) {
        World w = Main.newWorld(Main.FIXED_SEED);
        new Sim(w);
        Research.start(w, year);
        return w;
    }
}
