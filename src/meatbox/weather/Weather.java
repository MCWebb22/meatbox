package meatbox.weather;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.land.Hazards;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  WEATHER  -  today's sky: rain, snow, wind, thunder; the soil's water, the river.
 * =============================================================================
 *  land/Climate sets the temperature and land/Soil the year's total rain. This
 *  file breaks that year into days:
 *
 *    wet or dry   a two-state chain (Richardson 1981; the ClimGen and WGEN
 *                 generators): a wet day follows a wet day more often than a dry
 *                 one, so rain comes in spells. WET_AFTER_DRY 25 %, WET_AFTER_WET
 *                 60 % makes ~140 wet days a year.
 *    how much     exponential around MEAN_MM10 (5.7 mm), times the year's rain
 *                 (w.rain, w.climRain), so a normal year sums to ~800 mm.
 *    snow         falls below SNOW_T; the pack melts MELT mm per degree a day.
 *    wind         the day's strongest gust, Weibull with shape 2, stronger in
 *                 winter: a gale most winters, a ruinous storm once in decades.
 *    thunder      on some warm wet days, sometimes with hail.
 *    soil water   a bucket of SOIL_CAP: rain and melt fill it, warmth dries it,
 *                 what does not fit runs off into the river.
 *    river        yesterday's level draining away plus today's run-off.
 *
 *  WHAT IT DOES
 *    outdoorPct   how much of a day's foraging, farming or hunting can be done
 *                 (rain, gales, deep snow); averages ~100, so good and bad days
 *                 matter but the year's food is what it was tuned to be
 *    chill        extra cold for people who work out in the wet and wind
 *    growPct      wild food grows slower when the soil is dry
 *    Disasters    reads the river, the wind, the soil and the thunder
 *
 *  Random numbers come from w.skyRng only.
 *  -Dmeatbox.weather=off : no daily weather and no disasters.
 */
public final class Weather {
    private Weather() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.weather"));

    static final int WET_AFTER_DRY = 25, WET_AFTER_WET = 60;   // [tune] % a day: 38 % of days wet = ~140 a year
    static final int MEAN_MM10 = 57;         // [tune] tenths of a mm on a wet day in a normal year: ~800 mm a year
    static final int MAX_MM10 = 1200;        // a cloudburst: 120 mm
    static final int SNOW_T = 100;           // hundredths C: at or below +1 C it falls as snow [src~]
    static final int MELT = 30;              // tenths of mm per degree above 0 a day [src~ degree-day factors 2-6 mm]
    public static final int SOIL_CAP = 1500; // tenths of mm the root zone holds [src~ loam ~150 mm]
    static final int DRY_OUT = 25;           // tenths of mm per 10 degrees a day, from wet soil [tune]
    static final int GUST_WINTER = 36, GUST_SUMMER = 26;   // [tune] Weibull scale of the day's strongest gust, km/h
    static final int THUNDER_PCT = 35, HAIL_PCT = 1;       // [src~] of warm wet days / of thunder days: 10-20 thunder days a year; hail on the fields once in ~10 years
    public static final int GALE = 75;                     // km/h: nobody works in the open
    static final int DEEP_SNOW = 600;                      // tenths of mm of water: ~30 cm lying [src~]

    /** What today's sky is called (Weather.name). */
    public static final int DRY = 0, RAIN = 1, HEAVY = 2, SNOW = 3, THUNDER = 4, HAIL = 5, STORM = 6;
    static final String[] NAME = {"dry", "rain", "heavy rain", "snow", "a thunderstorm", "a hailstorm", "a gale"};

    /** Every morning, after Climate.today: today's sky, then the soil, the snow and the river, then Disasters. */
    public static void day(World w) {
        if (OFF) return;
        Rng r = w.skyRng;
        int year = Math.max(20, w.rain * w.climRain / 100);                    // % of a normal year's rain
        boolean wet = r.below(100) < (w.skyWet ? WET_AFTER_WET : WET_AFTER_DRY);
        double u = (r.next32() + 1) / 4294967297.0, g = (r.next32() + 1) / 4294967297.0;   // always the same number of draws
        int thunder = r.below(100), hail = r.below(100);
        w.skyWet = wet;
        w.skyRain = wet ? (int) Math.min(MAX_MM10, 1 + MEAN_MM10 * -StrictMath.log(u) * year / 100) : 0;
        double winter = 0.5 + 0.5 * StrictMath.cos(2 * Math.PI * (w.day % 365 - CLIM_COLD_DAY) / 365.0);
        w.skyGust = (int) ((GUST_SUMMER + (GUST_WINTER - GUST_SUMMER) * winter) * StrictMath.sqrt(-StrictMath.log(g)));
        boolean snow = wet && w.outT <= SNOW_T;
        int kind = !wet ? DRY : snow ? SNOW : w.skyRain >= 200 ? HEAVY : RAIN;
        if (wet && w.outT > 1500 && thunder < THUNDER_PCT) kind = hail < HAIL_PCT ? HAIL : THUNDER;
        if (w.skyGust >= GALE) kind = STORM;
        w.sky = kind;

        water(w, snow ? 0 : w.skyRain, snow ? w.skyRain : 0);
        w.outdoorPct = outdoor(w);
        if (wet) w.wetDays++;
        if (snow) w.snowDays++;
        if (kind == THUNDER || kind == HAIL) w.thunderDays++;
        if (kind == STORM) w.galeDays++;
        w.rainTotal += w.skyRain;
        Disasters.day(w);
    }

    /** Rain and new snow (tenths of mm) into the pack, the soil and the river. */
    static void water(World w, int rain, int snow) {
        int melt = Math.min(w.snowPack, Math.max(0, w.outT) * MELT / 100);
        w.snowPack += snow - melt;
        int in = rain + melt;
        int sudden = Math.max(0, in - 250) / 3;                                 // a cloudburst runs off before it soaks in
        int soil = w.soilWater + in - sudden;
        soil -= (int) ((long) Math.max(0, w.outT) * DRY_OUT / 1000 * Math.min(SOIL_CAP, 2 * soil) / SOIL_CAP);   // at full rate until half the water is gone
        int over = Math.max(0, soil - SOIL_CAP);
        w.soilWater = Math.max(0, soil - over);
        w.river = w.river * 85 / 100 + over + sudden;                           // drains by 15 % a day
    }

    /** % of a normal day's outdoor work that today's weather allows. */
    static int outdoor(World w) {
        if (w.sky == STORM) return 40;
        int pct = switch (w.sky) { case DRY -> 104; case RAIN -> 98; case SNOW -> 92; case THUNDER -> 85; default -> 72; };   // [guess]
        if (w.snowPack > DEEP_SNOW) pct -= 20;                                  // floundering through drifts
        return pct;
    }

    /** Hundredths C colder it feels to p, who was out in it (0 for those at camp). */
    public static int chill(World w, int p) {
        if (OFF || w.sky == DRY && w.skyGust < 40 || Hazards.outdoors(w, p) < HP_MAX) return 0;
        return Math.min(500, Math.min(200, w.skyRain * 2) + Math.max(0, w.skyGust - 20) * 4);   // [guess] up to 5 C
    }

    /** Wild growth today, %: full until the soil is under 30 % of what it holds, then down to 60 %. */
    public static int growPct(World w) {
        int s = soilPct(w);
        return OFF || s >= 30 ? 100 : 60 + s * 40 / 30;                         // [guess]
    }

    /** How wet the soil is, 0..100 %. */
    public static int soilPct(World w) { return w.soilWater * 100 / SOIL_CAP; }

    /** Today's sky in a word or two. */
    public static String name(World w) { return NAME[w.sky]; }

    /** One line for the window: "rain, 6 mm; gusts 30 km/h; 12 cm of snow". */
    public static String describe(World w) {
        if (OFF) return "";
        StringBuilder sb = new StringBuilder(name(w));
        if (w.skyRain > 0) sb.append(", ").append(Math.max(1, w.skyRain / 10)).append(" mm");
        sb.append("; gusts ").append(w.skyGust).append(" km/h");
        if (w.snowPack >= 20) sb.append("; ").append(w.snowPack / 20).append(" cm of snow lying");
        sb.append("; soil ").append(soilPct(w)).append(" % wet");
        if (w.droughtDays > Disasters.DROUGHT_DAYS) sb.append(" (DROUGHT)");
        if (w.river > Disasters.FLOOD) sb.append("; the river is over its banks");
        return sb.toString();
    }
}
