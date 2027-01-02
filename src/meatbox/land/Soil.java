package meatbox.land;

import meatbox.core.World;
import meatbox.tech.Animals;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.land.Terrain.*;

/**
 * =============================================================================
 *  SOIL  -  fertility that cropping wears out and rest brings back; rain.
 * =============================================================================
 *  Every tile has its soil now (w.soil) and what rest brings it back to
 *  (w.soilMax, from its ground kind). SOIL_REF is the good lowland the crop
 *  yields in tech/Crops were measured on.
 *
 *  HARVEST (Farming calls harvest()): the grain yield is scaled by the fields'
 *  soil, then each field loses FIELD_DRAIN_PCT of what it has above the
 *  floor (SOIL_FLOOR_PCT of soilMax), so an unmanured field's yield halves
 *  in ~6 years. Less is lost with dung from the herds (a cow-sized animal on
 *  every hectare holds it steady), with three-field rotation (half) and
 *  with bought fertiliser (Haber-Bosch: a fifth). Farming then leaves
 *  worn fields to rest and opens better ground: shifting fields.
 *
 *  1 JANUARY (year()):
 *    rain     this year's rain (w.rain, % of normal) wobbles around 100, with
 *             dry or wet runs (RAIN_KEEP) and RAIN_SD spread.
 *    rest     every tile not under crop gets SOIL_BACK[state] % of its gap to
 *             soilMax back (grass slowest, old forest fastest).
 *    erosion  tilled fields on hillside, upland or crag lose ERODE_PCT of their
 *             soilMax for good (twice that once ploughs turn the soil).
 *    silt     floodplain gains SILT_PCT, three times that in a flood year.
 *    growth() then sets w.growQ: how well wild food and wood grow on each
 *             tile this year.
 *
 *  No random numbers except the rain (w.landRng).
 */
public final class Soil {
    private Soil() {}

    static int threeField = -1, haber = -1, plough = -1;
    /** Resolves the three-field, Haber and plough tech ids, once. */
    static synchronized void ids() {
        if (threeField >= 0) return;
        threeField = Techs.get("three_field").id;
        haber = Techs.get("haber").id;
        plough = Techs.get("plough").id;
    }

    /** Daily hook: does the yearly update on the first day of each year. */
    public static void day(World w) {
        if (w.day % 365 == 0) year(w);
    }

    /**
     * Yearly: draws this year's rain (wet and dry years run on), then for every tile erodes, floods and
     * rebuilds soil; ploughing doubles erosion, rotation and fertiliser slow the wear on fields.
     */
    static void year(World w) {
        ids();
        int kick = 0;
        for (int k = 0; k < 3; k++) kick += w.landRng.below(2001) - 1000;          // sum of 3: roughly bell-shaped, sd ~1000
        w.rain = Math.max(40, Math.min(170, 100 + (w.rain - 100) * RAIN_KEEP / 100 + kick * RAIN_SD / 1000));
        boolean flood = w.rain >= FLOOD_RAIN;
        int erode = ERODE_PCT * (w.known[plough] ? 2 : 1);
        for (int i = 0; i < MAP_SIZE; i++) {
            int g = w.ground[i];
            if (g <= G_LAKE) continue;
            int st = w.map[i], s = w.soil[i], max = w.soilMax[i];
            if (st == T_FIELD && (g == G_SLOPE || g == G_UPLAND || g == G_CRAG)) {
                max -= max * erode / 100;
                s = Math.min(s, max);
            }
            if (g == G_FLOOD) {
                int silt = SOIL_FULL * SILT_PCT / 100 * (flood ? 3 : 1);
                max = Math.min(SOIL_FULL * SOIL_PCT[G_FLOOD] / 100, max + silt);
                s += silt;
            }
            s += (max - s) * SOIL_BACK[st] / 100;
            w.soilMax[i] = (char) Math.max(0, max);
            w.soil[i] = (char) Math.max(0, Math.min(max, s));
        }
        growth(w);
        if (w.rain <= 70) w.log("a dry year: " + w.rain + " % of the usual rain");
        else if (flood) w.log("a wet year: " + w.rain + " % of the usual rain, the river floods its plain");
    }

    /**
     * w.growQ = this year's wild growth on each tile, % of FORAGE_YIELD:
     * warmth (growing degree days at the tile's height), soil, and water
     * (dry ground suffers in a dry year, waterlogged ground in a wet one).
     */
    public static void growth(World w) {
        for (int i = 0; i < MAP_SIZE; i++) {
            int g = w.ground[i];
            long warm = gddPct(w.tempOff[i]);
            long soil = g <= G_LAKE ? 100 : 50 + 50L * w.soil[i] / SOIL_REF;
            int rain = w.rain * w.climRain / 100;                               // the Ice Age was dry (Climate)
            int wet = w.moist[i] + (rain - 100) * (100 - w.moist[i]) / 100;     // the year's water at this spot
            long water = wet >= 40 ? 100 : 60 + wet;
            if (g == G_MARSH && rain > 115) water = 90;
            w.growQ[i] = (short) Math.max(0, Math.min(400, warm * soil / 100 * water / 100 * w.growNorm / 100 * w.climGrow / 100));
        }
    }

    /** Once, at the start: set growNorm so an average land tile grows 100 % in a normal year. */
    public static void normalise(World w) {
        int rain = w.climRain, co2 = w.climGrow;               // normalise to today's climate, not the year's
        w.climRain = 100; w.climGrow = 100;
        w.growNorm = 100;
        growth(w);
        long s = 0; int n = 0;
        for (int i = 0; i < MAP_SIZE; i++) if (w.ground[i] > G_LAKE) { s += w.growQ[i]; n++; }
        w.growNorm = n == 0 || s == 0 ? 100 : (int) (100L * 100 * n / s);
        w.climRain = rain; w.climGrow = co2;
        growth(w);
    }

    static final long[] GDD_CACHE = new long[801];
    /** Growing degree days at a place offset hundredths C from the camp, % of the camp's. */
    static long gddPct(int off) {
        int k = Math.max(-400, Math.min(400, off / 5)) + 400;
        if (GDD_CACHE[k] != 0) return GDD_CACHE[k] - 1;
        long g = 0;
        for (int d = 0; d < 365; d++) g += Math.max(0, Climate.MEAN[d] + (k - 400) * 5 - GDD_BASE);
        long pct = g * 100 / Climate.GDD_YEAR;
        GDD_CACHE[k] = pct + 1;
        return pct;
    }

    /** Average soil of the fields, % of SOIL_REF (100 if none). */
    public static int fieldSoilPct(World w) {
        long s = 0; int n = 0;
        for (int i = 0; i < MAP_SIZE; i++) if (w.map[i] == T_FIELD) { s += w.soil[i]; n++; }
        return n == 0 ? 100 : (int) (s * 100 / ((long) n * SOIL_REF));
    }

    /** Harvest day: the grain's soil factor (%), then the crop takes its toll of every field. */
    public static int harvest(World w) {
        ids();
        int pct = Math.min(120, fieldSoilPct(w));
        double sheep = 0;
        for (Animals.Animal a : Animals.ALL) if (w.herd[a.id] > 0) sheep += w.herd[a.id] / 100.0 * a.kg / 50;
        double perHa = w.fields == 0 ? 0 : sheep / (w.fields * 25.0);
        int drain = (int) Math.round(FIELD_DRAIN_PCT * Math.max(0.1, 1 - perHa / 10));   // ~10 sheep (one cow) a hectare keeps it level
        if (w.known[threeField]) drain /= 2;
        if (w.known[haber]) drain /= 5;
        for (int i = 0; i < MAP_SIZE; i++) {
            if (w.map[i] != T_FIELD) continue;
            int floor = w.soilMax[i] * SOIL_FLOOR_PCT / 100;
            int s = w.soil[i];
            if (s > floor) w.soil[i] = (char) (s - (s - floor) * drain / 100);
        }
        return pct;
    }
}
