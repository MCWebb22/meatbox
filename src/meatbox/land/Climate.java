package meatbox.land;

import meatbox.core.Rng;
import meatbox.core.World;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  CLIMATE  -  the seasons, and the Ice Age ending over the millennia.
 *  EDIT Config (climate section) to change the seasons.
 * =============================================================================
 *  MEAN[day of year] = the long-run average outdoor temperature of the present
 *  day (1961-1990): a cosine with its coldest point on CLIM_COLD_DAY. Each day
 *  the world adds a "weather anomaly" that drifts (keeps 7/8 of itself, plus a
 *  random kick), so cold snaps and warm spells last about a week instead of
 *  flipping daily.
 *
 *  THE LONG CLIMATE (year(), each 1 January, from the calendar year):
 *    anomaly    the region's mean temperature against today: about -8 C at
 *               the Last Glacial Maximum (~19,000 BCE), slow warming, the cold
 *               of Heinrich Stadial 1, the Bolling jump (~12,700 BCE), the
 *               Younger Dryas (10,950-9,750 BCE), the Holocene, the 8.2 ka
 *               event, the Little Ice Age, modern warming. ANOM below.
 *               Glacial cold was mostly winter cold: winters take 1.5 x the
 *               anomaly and summers 0.5 x (Denton et al. 2005).
 *    rain       glacial Europe was dry: -3.5 % of the year's rain per degree
 *               of cold (Bartlein et al. 2011: ~-30 % at the LGM).
 *    CO2        ~190 ppm at the LGM (EPICA, Monnin et al. 2001): plants grow
 *               less (sqrt(CO2/280), so ~82 %).
 *    sea level  metres against today (Lambeck et al. 2014): ~-134 m at the
 *               LGM, the 14,500 BCE meltwater pulse, near today by 4,000 BCE.
 *               This map has no coast; seaLevelM() is for the regional map.
 *    volcanoes  a big eruption cools the next summers by up to ~2 C
 *               (Sigl et al. 2015: 15 of the 16 coldest summers since 500 BCE
 *               followed one). The dated ones are in ERUPTIONS; between them
 *               the climate's own random numbers (w.climRng) add unnamed ones.
 *               Cold summers cut the harvest of crops (w.cropClim).
 *
 *  Plants grow in proportion to "growing degree days": degrees above 5 C.
 *  GDD_YEAR is the present day's average year, so a glacial year, being
 *  colder, grows less (Food.growDay reads today's outT).
 *
 *  -Dmeatbox.iceage=off keeps the present-day climate in every year.
 */
public final class Climate {
    private Climate() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.iceage"));

    public static final int[] MEAN = new int[365];
    public static final long GDD_YEAR;

    static {
        long g = 0;
        for (int d = 0; d < 365; d++) {
            double a = 2 * Math.PI * (d - CLIM_COLD_DAY) / 365.0;
            MEAN[d] = (int) Math.round(CLIM_MEAN - CLIM_AMP * Math.cos(a));
            g += Math.max(0, MEAN[d] - GDD_BASE);
        }
        GDD_YEAR = g;
    }

    public static final String[] SEASON = {"Winter", "Spring", "Summer", "Autumn"};

    /** 0 winter (Dec-Feb), 1 spring, 2 summer, 3 autumn. Day 0 = 1 January. */
    public static int season(int doy) {
        int m = doy * 12 / 365;              // month 0..11
        return ((m + 1) % 12) / 3;
    }

    // =====================================================================================
    //  THE LONG RECORD  (calendar year CE, negative = BCE; straight lines between rows)
    // =====================================================================================
    /**
     * Regional mean temperature against 1961-1990, hundredths C. The shape is the
     * global deglacial stack (Shakun et al. 2012, Nature 484: 49) with the North
     * Atlantic events, scaled about 2x for mid-latitude Europe (polar amplification;
     * Bartlein et al. 2011 pollen MAT anomalies). [src~]
     */
    static final int[][] ANOM = {
        {-30_000, -800},
        {-17_050, -800},     // Last Glacial Maximum, 21-19 ka BP
        {-15_550, -650},     // early deglacial warming
        {-14_500, -750},     // Heinrich Stadial 1: icebergs in the North Atlantic
        {-12_800, -700},
        {-12_700, -250},     // Bolling: warmer within decades (14.7 ka BP)
        {-11_100, -350},     // Allerod, slowly cooler
        {-10_950, -400},
        {-10_850, -750},     // Younger Dryas: back to near-glacial in a century (12.9 ka BP)
        { -9_800, -650},
        { -9_700, -150},     // the Holocene begins (11.7 ka BP), again within decades
        { -8_000,  -50},
        { -6_300,    0},
        { -6_250, -150},     // the 8.2 ka event: Lake Agassiz drains
        { -6_100,    0},
        { -5_000,   80},     // Holocene thermal maximum
        { -3_000,   50},
        { -1_000,    0},
        {  1_000,   20},     // medieval warm period
        {  1_300,    0},
        {  1_650,  -70},     // Little Ice Age, Maunder minimum
        {  1_850,  -30},
        {  1_975,    0},     // the reference years
        {  2_025,  180},     // Europe has warmed twice as fast as the globe
    };

    /** Atmospheric CO2, ppm (EPICA Dome C, Monnin et al. 2001; Law Dome; Mauna Loa). [src~] */
    static final int[][] CO2 = {
        {-30_000, 195}, {-16_000, 190}, {-14_800, 205}, {-12_700, 235}, {-10_950, 240}, {-9_700, 255},
        {-9_000, 265}, {-6_000, 260}, {-3_000, 270}, {0, 278}, {1_750, 278}, {1_850, 285}, {1_950, 311},
        {2_000, 369}, {2_025, 425},
    };

    /** Global sea level against today, metres (Lambeck et al. 2014, PNAS 111: 15296). [src~] */
    static final int[][] SEA = {
        {-30_000, -125}, {-19_050, -134}, {-17_000, -128}, {-14_700, -110}, {-12_700, -100},
        {-12_350, -82},      // meltwater pulse 1A: ~18 m in 350 years
        {-10_950, -65}, {-9_750, -58}, {-9_000, -45}, {-8_000, -30}, {-7_000, -17}, {-6_200, -12},
        {-5_000, -5}, {-4_000, -2}, {-2_000, -1}, {0, 0},
    };

    /** Dated eruptions: calendar year, summer cooling here in hundredths C (Sigl et al. 2015; Toohey & Sigl 2017). [src~] */
    static final int[][] ERUPTIONS = {
        {-10_950, 150},      // Laacher See, in the Eifel: the region's own volcano, 6 km3 of ash
        { -1_560,  50},      // Thera (Santorini)
        {    -43, 120},      // Okmok, Alaska: the cold years after Caesar's murder
        {    536, 200},      // the dust veil of 536
        {    540, 150},      // Ilopango
        {    626,  80},
        {    939,  60},      // Eldgja
        {  1_257, 120},      // Samalas (Rinjani)
        {  1_458,  80},      // Kuwae
        {  1_600, 120},      // Huaynaputina
        {  1_783, 100},      // Laki
        {  1_815, 150},      // Tambora: 1816, the year without a summer
        {  1_883,  50},      // Krakatoa
        {  1_991,  40},      // Pinatubo
    };
    /** Since this year the record above is thought complete for the big ones; before it, random ones fill in. */
    public static final int DATED_FROM = -500;
    public static final int VOLC_SMALL_IN = 40, VOLC_BIG_IN = 400;       // [src~] one a year in N, before DATED_FROM
    /**
     * How much of central Europe's glacial cold this valley gets, %. 100 = the table (~-8 C at the LGM),
     * which the tribe's kit cannot survive: central Europe was nearly empty of people then (Maier et al.
     * 2016). The default puts the map in a southern refuge like south-west France (~-5 C). [src~ Wu et al. 2007]
     */
    public static final int ICE_PCT = Integer.getInteger("meatbox.icePct", 65);
    public static final int WINTER_GAIN = 150, SUMMER_GAIN = 50;         // % of the anomaly in Jan and in Jul [src~ Denton 2005]
    public static final int RAIN_PER_C = 35;                             // tenths of % of rain per degree of cold [src~]
    public static final int CROP_PER_C = 10;                             // % of crop per degree of summer cold [src~]

    /** Hundredths C a present-day January home (hide tent, wraps) is below comfort: what WOOD_TARGET was tuned for. */
    public static final int FUEL_REF_DEF = 1050;   // [tune] 12 C comfort - (-5 C January + 6.5 C shelter)

    /** Loads of firewood per person to keep: WOOD_TARGET, more in a glacial winter (people know their winters). */
    public static int woodTarget(World w) { return WOOD_TARGET * w.fuelPct / 100; }

    /**
     * Straight-line interpolation in a table of {year, value} rows sorted by year, held flat beyond either end.
     */
    static int interp(int[][] t, int year) {
        if (year <= t[0][0]) return t[0][1];
        for (int i = 1; i < t.length; i++)
            if (year <= t[i][0]) {
                int y0 = t[i - 1][0], y1 = t[i][0], v0 = t[i - 1][1], v1 = t[i][1];
                return v0 + (int) ((long) (v1 - v0) * (year - y0) / (y1 - y0));
            }
        return t[t.length - 1][1];
    }

    /** The region's mean temperature against today, hundredths C. */
    public static int anomaly(int year) {
        if (OFF) return 0;
        int a = interp(ANOM, year);
        return a < 0 ? a * ICE_PCT / 100 : a;
    }
    /** CO2, ppm. */
    public static int co2(int year) { return OFF ? 280 : interp(CO2, year); }
    /** Sea level against today, metres. */
    public static int seaLevelM(int year) { return OFF ? 0 : interp(SEA, year); }

    /** Plant growth from CO2, %: sqrt(CO2 / 280), at most 110. */
    public static int co2GrowPct(int ppm) { return (int) Math.min(110, Math.round(100 * Math.sqrt(ppm / 280.0))); }

    // =====================================================================================
    //  EACH 1 JANUARY, AND EACH DAY
    // =====================================================================================
    /** The year's long climate: anomaly, rain, CO2, sea level, and whether a volcano went off. */
    static void year(World w, int yr) {
        w.climYear = yr;
        w.climAnom = anomaly(yr);
        w.co2 = co2(yr);
        w.seaLevelM = seaLevelM(yr);
        w.climRain = Math.max(40, 100 + Math.min(0, w.climAnom) * RAIN_PER_C / 1000);
        w.climGrow = co2GrowPct(w.co2);
        w.fuelPct = 100 + Math.max(0, -w.climAnom) * WINTER_GAIN / 100 * 100 / FUEL_REF_DEF;
        // volcanoes: this year's eruption cools this summer a little, next summer most, the one after a little
        int erupt = 0;
        if (!OFF) {
            for (int[] e : ERUPTIONS) if (e[0] == yr) erupt = e[1];
            Rng r = w.climRng;
            int a = r.below(VOLC_BIG_IN), b = r.below(VOLC_SMALL_IN), size = r.below(1000);   // always 3 draws
            if (erupt == 0 && yr < DATED_FROM) {
                if (a == 0) erupt = 100 + size * 150 / 1000;
                else if (b == 0) erupt = 30 + size * 70 / 1000;
            }
        }
        if (erupt > 0) {
            w.volcPrev = w.volcNow;
            w.volcNow = erupt;
            w.eruptions++;
            w.log(erupt >= 100 ? "a great eruption far away: the sun is dim, the summer will be cold"
                                : "a haze in the sky after an eruption far away");
        } else {
            w.volcPrev = w.volcNow;
            w.volcNow = 0;
        }
        w.volcCool = w.volcNow * 60 / 100 + w.volcPrev;          // this summer: a bit of this year's, all of last year's
        int summer = w.climAnom * SUMMER_GAIN / 100 - w.volcCool;
        w.cropClim = Math.max(40, Math.min(110, 100 + summer * CROP_PER_C / 100));
        if (w.volcCool >= 80) w.coldSummers++;
        Soil.growth(w);                                          // this year's wild growth knows the climate
        if (yr % 1000 == 0 && !OFF)
            w.log(String.format("the climate: %+.1f C against today, CO2 %d ppm, the sea %d m below today's",
                    w.climAnom / 100.0, w.co2, -w.seaLevelM));
    }

    /** Hundredths C to add to MEAN[doy] in the year's climate: winters take more of the cold. */
    public static int seasonal(World w, int doy) {
        int a = w.climAnom;
        double c = Math.cos(2 * Math.PI * (doy - CLIM_COLD_DAY) / 365.0);   // 1 in deep winter, -1 in high summer
        int gain = a < 0 ? (int) Math.round(100 + (WINTER_GAIN - 100) * c) : 100;
        double summerness = Math.max(0, -c);                                  // volcanic haze: summers mostly
        return a * gain / 100 - (int) Math.round(w.volcCool * (0.4 + 0.6 * summerness));
    }

    /** Start of a day: the year's climate, in early March this year's harvest luck; then today's weather. */
    public static void today(World w) {
        Rng rng = w.rng;
        int doy = w.day % 365;
        int yr = w.startYear + w.day / 365;
        if (yr != w.climYear) year(w, yr);
        if (doy == 60) {                                       // early March: this year's luck
            w.harvestPct = rng.below(FAMINE_YEAR_IN) == 0 ? FAMINE_PCT
                         : HARVEST_MIN + rng.below(HARVEST_RNG + 1);
        }
        w.anomaly = w.anomaly * WEATHER_KEEP / 8 + rng.below(2 * WEATHER_KICK + 1) - WEATHER_KICK;
        w.outT = MEAN[doy] + seasonal(w, doy) + w.anomaly + w.tempOff[w.homeY * MAP_W + w.homeX];   // the camp's height (Terrain)
    }
}
