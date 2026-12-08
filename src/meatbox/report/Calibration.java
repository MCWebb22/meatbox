package meatbox.report;

import meatbox.Main;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Afflictions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * =============================================================================
 *  CALIBRATION  -  the sim's demography next to real forager and farmer data
 * =============================================================================
 *  Runs several seeds, watches every death, birth and person-day, and builds a
 *  period life table and fertility schedule. Then it puts each number next to a
 *  published range (sources in BENCH below, and in docs/calibration.md) and says
 *  ok, LOW or HIGH.
 *
 *  Watch only: it sets w.onDeath and reads arrays between days. It draws no
 *  random numbers and changes nothing, so the regression baseline and the
 *  fingerprints cannot move.
 *
 *  Days are split into two kinds: "forager" (no fields on the map) and
 *  "farming" (w.fields > 0). Each kind is compared with its own benchmarks.
 *
 *    java -cp out meatbox.report.Calibration [--seeds 8] [--years 300] [--warmup 50] [--strict]
 *    ./calibrate.sh            (builds, runs, rewrites docs/calibration-results.md)
 *
 *  --strict exits 1 when any benchmarked number is outside its range.
 */
public final class Calibration {
    private Calibration() {}

    static final int MAXAGE = 110;                  // single-year ages 0..109, the last is open
    static final int FORAGER = 0, FARMING = 1, NPHASE = 2;
    static final String[] PHASE = {"forager", "farming"};

    // --- causes of death, by kind (names, so later causes join by naming alone) ------------
    static final int K_ILLNESS = 0, K_SENESCENCE = 1, K_ACCIDENT = 2, K_VIOLENCE = 3, K_COLD_HUNGER = 4, NKIND = 5;
    static final String[] KIND = {"illness", "old age", "accident", "violence", "cold/hunger"};

    static final java.util.regex.Pattern VIOLENT = java.util.regex.Pattern.compile(
            "\\b(stab wound|gunshot|homicide|murder|killed|war|warfare|battle|raid|assault|infanticide|execution|arrow wound|spear wound)\\b");

    /** The kind's name, for the test. */
    public static String kindName(String cause) { return KIND[kind(cause)]; }

    /** Which kind a cause of death is. Violence words cover causes the conflict work may add later. */
    static int kind(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        if (n.equals("old age")) return K_SENESCENCE;
        if (n.equals("starvation") || n.equals("hypothermia") || n.equals("frostbite") || n.equals("dehydration")) return K_COLD_HUNGER;
        if (VIOLENT.matcher(n).find()) return K_VIOLENCE;
        if (n.equals("fall") || n.startsWith("crushed") || n.startsWith("struck by") || n.equals("burn")
                || n.equals("drowning") || n.equals("snakebite") || n.equals("animal attack") || n.startsWith("splinter")
                || n.equals("lightning strike") || n.equals("road injury") || n.contains("gored") || n.contains("hunting"))
            return K_ACCIDENT;
        return K_ILLNESS;
    }

    /** A death from pregnancy or giving birth. */
    static boolean maternal(Afflictions.Aff a) {
        if (a.trigger == Afflictions.BIRTH) return true;
        String n = a.name.toLowerCase(Locale.ROOT);
        return n.contains("ectopic") || n.contains("miscarriage") || n.contains("eclampsia") || n.contains("labour")
                || n.contains("childbed") || n.contains("abortion");
    }

    // =====================================================================================
    //  BENCHMARKS  (lo..hi = the range a real population falls in; mid = the usual value)
    // =====================================================================================
    record Bench(String key, int phase, String label, double lo, double mid, double hi, String unit, String src) {}

    /** Sources, cited by key in the table. Full references are in docs/calibration.md. */
    static final String[][] SOURCES = {
        {"GK07", "Gurven M, Kaplan H (2007) Longevity among hunter-gatherers: a cross-cultural examination. Population and Development Review 33(2):321-365. Table 2 (e0, l15, e15 for Hadza, Ache, Hiwi, !Kung, Agta), Table 4 (modal adult age at death)."},
        {"VA13", "Volk AA, Atkinson JA (2013) Infant and child death in the human environment of evolutionary adaptation. Evolution and Human Behavior 34:182-192. Table 1 (hunter-gatherers: IMR 26.8% SD 6.9, CMR 48.8% SD 5.8), Table 3 (agriculturalists: IMR 20.6% SD 4.8, CMR 37.6% SD 9.7)."},
        {"BJG93", "Bentley GR, Jasienska G, Goldberg T (1993) Is the fertility of agriculturalists higher than that of nonagriculturalists? Current Anthropology 34(5):778-785. Table 1: TFR foragers 5.6 (SE 0.4, n=12), horticulturalists 5.4 (n=14), agriculturalists 6.6 (SE 0.3, n=31)."},
        {"G12", "Gurven M (2012) Human survival and life history in evolutionary perspective. In Mitani et al. (eds) The Evolution of Primate Societies, U. Chicago Press, ch. 13. Table 13.2: causes of 3,221 deaths in seven forager and forager-horticulturalist groups: illness 72.4%, senescence 9.5%, accidents 5.2%, violence 11.0%."},
        {"B09", "Bowles S (2009) Did warfare among ancestral hunter-gatherers affect the evolution of human social behaviors? Science 324:1293-1298. Table 1: share of deaths from warfare, archaeological mean 0.14 (15 sources), ethnographic mean 0.14 (8 populations, range 0.04-0.30)."},
        {"Go16", "Gomez JM et al. (2016) The phylogenetic roots of human lethal violence. Nature 538:233-237. Predicted share of deaths from interpersonal violence at the origin of humans: 2.0%; prehistoric bands and tribes did not differ from this."},
        {"M09", "Borgerhoff Mulder M et al. (2009) Intergenerational wealth transmission and the dynamics of inequality in small-scale societies. Science 326:682-688. Mean wealth Gini (all wealth types): hunter-gatherers 0.25, horticulturalists 0.27, pastoralists 0.42, agriculturalists 0.48; material wealth alone is more unequal (agriculturalists ~0.57)."},
        {"Z16", "Zahid HJ, Robinson E, Kelly RL (2016) Agriculture, population growth, and statistical analysis of the radiocarbon record. PNAS 113(4):931-935. Long-term growth 0.04%/yr for foragers and early farmers alike (doubling every ~1,700 years); century-scale swings >10x larger."},
    };

    static final double NaN = Double.NaN;

    static final List<Bench> BENCH = List.of(
        // ---- foragers
        new Bench("e0",    FORAGER, "life expectancy at birth",          21,   31,   37,  "yr", "GK07 T2: range of 5 forager groups, mid = their mean"),
        new Bench("l15",   FORAGER, "born alive who reach 15",           45,   57,   66,  "%",  "GK07 T2"),
        new Bench("e15",   FORAGER, "further years expected at 15",      28.6, 37.7, 42.5,"yr", "GK07 T2"),
        new Bench("mode",  FORAGER, "most common adult age at death",    68,   72,   78,  "yr", "GK07 T4"),
        new Bench("imr",   FORAGER, "infant deaths per 100 births",      14,   26.8, 40.5,"%",  "VA13 T1: lowest..highest group, mid = mean"),
        new Bench("tfr",   FORAGER, "births per woman (TFR)",            4.2,  5.6,  7.0, "",   "BJG93: mean +- 1 SD"),
        new Bench("viol",  FORAGER, "deaths that are violent",           2,    11,   15,  "%",  "Go16 (2%) .. B09 (14%); mid = G12"),
        new Bench("ill",   FORAGER, "deaths from illness",               NaN,  72.4, NaN, "%",  "G12 (one pooled sample: reference only)"),
        new Bench("sen",   FORAGER, "deaths from old age",               NaN,  9.5,  NaN, "%",  "G12 (reference only)"),
        new Bench("acc",   FORAGER, "deaths from accidents",             NaN,  5.2,  NaN, "%",  "G12 (reference only)"),
        new Bench("r",     FORAGER, "population growth per year",        0.0,  0.04, 0.1, "%",  "Z16: long-run 0.04; band 0..0.1 chosen"),
        new Bench("gini",  FORAGER, "wealth Gini between households",    0.10, 0.25, 0.40,"",   "M09: forager mean 0.25; band +-0.15 chosen"),
        // ---- early farmers
        new Bench("imr",   FARMING, "infant deaths per 100 births",      11.0, 20.6, 30.2,"%",  "VA13 T3: mean +- 2 SD"),
        new Bench("l15",   FARMING, "born alive who reach 15",           43.0, 62.4, 81.8,"%",  "VA13 T3: 100 - CMR, +- 2 SD"),
        new Bench("tfr",   FARMING, "births per woman (TFR)",            4.9,  6.6,  8.3, "",   "BJG93: mean +- 1 SD"),
        new Bench("viol",  FARMING, "deaths that are violent",           2,    11,   15,  "%",  "Go16 .. B09 (no separate farmer figure)"),
        new Bench("r",     FARMING, "population growth per year",        0.0,  0.04, 0.1, "%",  "Z16: farmers grew no faster long-run"),
        new Bench("gini",  FARMING, "wealth Gini between households",    0.27, 0.48, 0.60,"",   "M09: horticulturalists 0.27 .. agriculturalists 0.48, material wealth ~0.57")
    );

    // =====================================================================================
    //  ONE RUN: counts by phase
    // =====================================================================================
    public static final class Counts {
        final double[][] expo = new double[NPHASE][MAXAGE];     // person-days by single year of age
        final double[][] dead = new double[NPHASE][MAXAGE];     // deaths by age
        final double[][] wExpo = new double[NPHASE][MAXAGE];    // woman-days by age
        final double[][] wDead = new double[NPHASE][MAXAGE];    // women's deaths by age
        final double[][] birthsBy = new double[NPHASE][MAXAGE]; // live births by mother's age
        final double[][] kinds = new double[NPHASE][NKIND];
        final double[] births = new double[NPHASE];
        final double[] maternal = new double[NPHASE];           // women dying of pregnancy or birth
        final double[][] moved = new double[NPHASE][4];         // women in, women out, men in, men out
        final double[] logGrowth = new double[NPHASE];          // sum of daily ln(pop/pop yesterday)
        final double[] days = new double[NPHASE];
        final double[] gini = new double[NPHASE], giniN = new double[NPHASE];   // monthly samples of w.giniWealth (x1000)
        int pop0, pop1, years, farmDay = -1;

        void add(Counts o) {
            for (int f = 0; f < NPHASE; f++) {
                for (int a = 0; a < MAXAGE; a++) {
                    expo[f][a] += o.expo[f][a]; dead[f][a] += o.dead[f][a];
                    wExpo[f][a] += o.wExpo[f][a]; wDead[f][a] += o.wDead[f][a]; birthsBy[f][a] += o.birthsBy[f][a];
                }
                for (int k = 0; k < NKIND; k++) kinds[f][k] += o.kinds[f][k];
                births[f] += o.births[f]; maternal[f] += o.maternal[f];
                for (int k = 0; k < 4; k++) moved[f][k] += o.moved[f][k]; logGrowth[f] += o.logGrowth[f]; days[f] += o.days[f];
                gini[f] += o.gini[f]; giniN[f] += o.giniN[f];
            }
        }
    }

    static int yr(int days) { return Math.min(MAXAGE - 1, days / 365); }

    /** Runs one seed for {@code years}, counting from {@code warmup} on. */
    static Counts run(long seed, int years, int warmup) {
        World w = Main.newWorld(seed);
        return watch(w, new Sim(w), years, warmup);
    }

    /** Runs {@code years} on a fresh world, counting from year {@code warmup} on. Sets w.onDeath and w.onLeave. */
    public static Counts watch(World w, Sim sim, int years, int warmup) {
        Counts c = new Counts();
        int[] phase = {FORAGER};
        boolean[] counting = {false};
        int[] serialAtDawn = {0};
        java.util.HashSet<Integer> bornToday = new java.util.HashSet<>();

        w.onDeath = p -> {
            if (!counting[0]) return;
            int f = phase[0];
            // a baby born and dead the same day never reaches the end-of-day birth scan
            if (w.serial[p] > serialAtDawn[0] && w.momSerial[p] != 0 && w.origin[p] == 0 && w.age[p] < 2
                    && bornToday.add(w.serial[p])) countBirth(w, c, f, p);
            c.dead[f][yr(w.age[p])]++;
            if (w.sex[p] == meatbox.core.Config.SEX_F) c.wDead[f][yr(w.age[p])]++;
            Afflictions.Aff cause = Afflictions.TABLE[w.cause[p]];
            c.kinds[f][kind(cause.name)]++;
            if (maternal(cause)) c.maternal[f]++;
        };
        w.onLeave = p -> { if (counting[0]) c.moved[phase[0]][w.sex[p] == meatbox.core.Config.SEX_F ? 1 : 3]++; };

        int prevPop = 0;
        for (int d = 0; d < years * 365; d++) {
            counting[0] = d >= warmup * 365;
            if (d == warmup * 365) { c.pop0 = w.popCount; prevPop = w.popCount; }
            phase[0] = w.fields > 0 ? FARMING : FORAGER;
            if (phase[0] == FARMING && c.farmDay < 0) c.farmDay = d;
            serialAtDawn[0] = w.lastSerial;
            bornToday.clear();
            sim.day();
            if (!counting[0]) continue;
            int f = phase[0];
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p]) continue;
                if (w.serial[p] > serialAtDawn[0] && w.origin[p] != 0)          // moved in today
                    c.moved[f][w.sex[p] == meatbox.core.Config.SEX_F ? 0 : 2]++;
                if (w.serial[p] > serialAtDawn[0] && w.momSerial[p] != 0 && w.origin[p] == 0 && w.age[p] < 2) {
                    if (bornToday.add(w.serial[p])) countBirth(w, c, f, p);
                    continue;                                    // born today: no exposure yet
                }
                int a = yr(w.age[p]);
                c.expo[f][a]++;
                if (w.sex[p] == meatbox.core.Config.SEX_F) c.wExpo[f][a]++;
            }
            c.days[f]++;
            if (w.day % 30 == 3 && !meatbox.household.Hearths.OFF) { c.gini[f] += w.giniWealth; c.giniN[f]++; }
            if (prevPop > 0 && w.popCount > 0) c.logGrowth[f] += Math.log((double) w.popCount / prevPop);
            prevPop = w.popCount;
        }
        c.pop1 = w.popCount;
        c.years = years - warmup;
        return c;
    }

    /** A live birth: the mother's age, if we can still find her (she may have died giving birth). */
    static void countBirth(World w, Counts c, int f, int child) {
        c.births[f]++;
        int m = w.mother[child];
        if (m != World.NOBODY && w.serial[m] == w.momSerial[child]) c.birthsBy[f][yr(w.age[m])]++;
        else c.birthsBy[f][25]++;                       // mother unknown: count the birth at a typical age
    }

    // =====================================================================================
    //  LIFE TABLE AND FERTILITY
    // =====================================================================================
    /** Everything measured for one phase. NaN = not enough exposure. */
    static final class Result {
        double e0, l15, e15, mode, imr, tfr, viol, ill, sen, acc, coldHunger, r, personYears, deaths, births, gini = NaN;
        double e0Women, e0Men, nrr, cbr, cdr, migration, meanAgeBirth, mmr;
        double[] moved = new double[4];
        double get(String key) {
            return switch (key) {
                case "e0" -> e0; case "l15" -> l15; case "e15" -> e15; case "mode" -> mode; case "imr" -> imr;
                case "tfr" -> tfr; case "viol" -> viol; case "ill" -> ill; case "sen" -> sen; case "acc" -> acc;
                case "r" -> r; case "gini" -> gini; default -> NaN;
            };
        }
    }

    static Result measure(Counts c, int f) {
        Result r = new Result();
        double pyears = 0, deaths = 0;
        for (int a = 0; a < MAXAGE; a++) { pyears += c.expo[f][a] / 365.0; deaths += c.dead[f][a]; }
        r.personYears = pyears; r.deaths = deaths; r.births = c.births[f];
        if (c.giniN[f] > 0) r.gini = c.gini[f] / c.giniN[f] / 1000;
        if (pyears < 500 || deaths < 50) {
            r.e0 = r.l15 = r.e15 = r.mode = r.imr = r.tfr = r.viol = r.ill = r.sen = r.acc = r.coldHunger = r.r = NaN;
            return r;
        }
        double[][] t = lifeTable(c.expo[f], c.dead[f]);
        double[] l = t[0], L = t[1], dx = t[2];
        double T = 0;
        for (int a = 0; a < MAXAGE; a++) T += L[a];
        r.e0 = T;
        r.imr = (1 - l[1]) * 100;
        r.l15 = l[15] * 100;
        double T15 = 0;
        for (int a = 15; a < MAXAGE; a++) T15 += L[a];
        r.e15 = l[15] > 0 ? T15 / l[15] : NaN;
        // modal adult age at death: the peak of d(x) past 15, smoothed over 5 years
        double best = -1; r.mode = NaN;
        for (int a = 17; a < MAXAGE - 2; a++) {
            double s = dx[a - 2] + dx[a - 1] + dx[a] + dx[a + 1] + dx[a + 2];
            if (s > best) { best = s; r.mode = a; }
        }
        // total fertility: sum of age-specific rates
        double tfr = 0;
        for (int a = 10; a < 60; a++) if (c.wExpo[f][a] > 0) tfr += c.birthsBy[f][a] / (c.wExpo[f][a] / 365.0);
        r.tfr = tfr;
        r.ill = c.kinds[f][K_ILLNESS] * 100 / deaths;
        r.sen = c.kinds[f][K_SENESCENCE] * 100 / deaths;
        r.acc = c.kinds[f][K_ACCIDENT] * 100 / deaths;
        r.viol = c.kinds[f][K_VIOLENCE] * 100 / deaths;
        r.coldHunger = c.kinds[f][K_COLD_HUNGER] * 100 / deaths;
        // by sex, net reproduction (daughters per woman who survive to bear them), crude rates
        double[] mExpo = new double[MAXAGE], mDead = new double[MAXAGE];
        for (int a = 0; a < MAXAGE; a++) { mExpo[a] = c.expo[f][a] - c.wExpo[f][a]; mDead[a] = c.dead[f][a] - c.wDead[f][a]; }
        double[][] tw = lifeTable(c.wExpo[f], c.wDead[f]), tm = lifeTable(mExpo, mDead);
        r.e0Women = sum(tw[1]); r.e0Men = sum(tm[1]);
        double nrr = 0, bsum = 0, bage = 0;
        for (int a = 10; a < 60; a++) if (c.wExpo[f][a] > 0) {
            double asfr = c.birthsBy[f][a] / (c.wExpo[f][a] / 365.0);
            nrr += asfr * 0.5 * tw[1][a];                       // half the babies are girls (World.identity)
            bsum += c.birthsBy[f][a]; bage += c.birthsBy[f][a] * (a + 0.5);
        }
        r.nrr = nrr;
        r.meanAgeBirth = bsum > 0 ? bage / bsum : NaN;
        r.cbr = c.births[f] * 1000 / pyears;
        r.mmr = c.births[f] > 0 ? c.maternal[f] * 100000 / c.births[f] : NaN;
        for (int k = 0; k < 4; k++) r.moved[k] = c.moved[f][k] / (c.days[f] / 365.0);
        r.cdr = deaths * 1000 / pyears;
        r.r = c.days[f] > 365 ? (Math.exp(c.logGrowth[f] / (c.days[f] / 365.0)) - 1) * 100 : NaN;
        r.migration = r.r - (r.cbr - r.cdr) / 10;               // what births minus deaths don't explain
        return r;
    }

    static double sum(double[] v) { double s = 0; for (double x : v) s += x; return s; }

    /** Period life table by single years: {l(x), L(x), d(x)}. a(x) = 0.3 for infants, 0.5 after; the last age is open. */
    public static double[][] lifeTable(double[] expoDays, double[] dead) {
        double[] l = new double[MAXAGE + 1], L = new double[MAXAGE], dx = new double[MAXAGE];
        l[0] = 1;
        for (int a = 0; a < MAXAGE; a++) {
            double E = expoDays[a] / 365.0, D = dead[a];
            double m = E > 0 ? D / E : 1.0;                     // nobody this old: close the table
            boolean last = a == MAXAGE - 1 || (E <= 0 && a > 0);
            double ax = a == 0 ? 0.3 : 0.5;
            double q = last ? 1 : Math.min(1, m / (1 + (1 - ax) * m));
            dx[a] = l[a] * q;
            l[a + 1] = l[a] - dx[a];
            L[a] = last ? (m > 0 ? l[a] / m : l[a] * 0.5) : l[a + 1] + ax * dx[a];
            if (last) break;
        }
        return new double[][] {l, L, dx};
    }

    static String verdict(Bench b, double v) {
        if (Double.isNaN(v)) return "no data";
        if (Double.isNaN(b.lo)) return "ref";
        if (v < b.lo) return "LOW";
        if (v > b.hi) return "HIGH";
        return "ok";
    }

    static String fmt(double v, String unit) {
        if (Double.isNaN(v)) return "-";
        if (unit.equals("") ) return String.format(Locale.ROOT, "%.2f", v);
        if (Math.abs(v) < 1 && v != 0) return String.format(Locale.ROOT, "%.3f", v);
        return String.format(Locale.ROOT, "%.1f", v);
    }

    // =====================================================================================
    //  MAIN
    // =====================================================================================
    public static void main(String[] args) throws Exception {
        int seeds = 8, years = 300, warmup = 50;
        boolean strict = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--seeds" -> seeds = Integer.parseInt(args[++i]);
                case "--years" -> years = Integer.parseInt(args[++i]);
                case "--warmup" -> warmup = Integer.parseInt(args[++i]);
                case "--strict" -> strict = true;
                default -> { System.err.println("unknown option " + args[i]); System.exit(2); }
            }
        }
        long t0 = System.nanoTime();
        ExecutorService pool = Executors.newFixedThreadPool(Math.max(1, Runtime.getRuntime().availableProcessors()));
        List<Future<Counts>> jobs = new ArrayList<>();
        final int Y = years, W = warmup;
        for (int k = 0; k < seeds; k++) {
            final long seed = Main.FIXED_SEED * (2L * k + 1);
            jobs.add(pool.submit(() -> run(seed, Y, W)));
        }
        List<Counts> runs = new ArrayList<>();
        for (Future<Counts> j : jobs) runs.add(j.get());
        pool.shutdown();

        Counts all = new Counts();
        for (Counts c : runs) all.add(c);
        Result[] pooled = new Result[NPHASE];
        Result[][] each = new Result[NPHASE][runs.size()];
        for (int f = 0; f < NPHASE; f++) {
            pooled[f] = measure(all, f);
            for (int s = 0; s < runs.size(); s++) each[f][s] = measure(runs.get(s), f);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("# Calibration results\n\n");
        sb.append(String.format(Locale.ROOT, "Generated by `./calibrate.sh` (`meatbox.report.Calibration`): %d seeds x %d years, counting from year %d. "
                + "Sources and method: [calibration.md](calibration.md).%n%n", seeds, years, warmup));
        sb.append("\"sim\" pools every seed; \"seeds\" is the lowest..highest single seed. A verdict compares the pooled value with the range.\n\n");
        int off = 0;
        for (int f = 0; f < NPHASE; f++) {
            Result p = pooled[f];
            sb.append(String.format(Locale.ROOT, "## %s days%n%n%,.0f person-years, %,.0f births, %,.0f deaths.%n%n",
                    f == FORAGER ? "Forager" : "Farming", p.personYears, p.births, p.deaths));
            if (Double.isNaN(p.e0)) { sb.append("Not enough of these days to measure.\n\n"); continue; }
            sb.append("| measure | sim | seeds | real range | real usual | verdict | source |\n|---|---|---|---|---|---|---|\n");
            for (Bench b : BENCH) {
                if (b.phase != f) continue;
                double v = p.get(b.key);
                double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
                for (Result e : each[f]) { double x = e.get(b.key); if (!Double.isNaN(x)) { lo = Math.min(lo, x); hi = Math.max(hi, x); } }
                String v8 = verdict(b, v);
                if (v8.equals("LOW") || v8.equals("HIGH")) off++;
                String unit = b.unit.equals("%") ? " %" : b.unit.equals("yr") ? " yr" : "";
                sb.append(String.format(Locale.ROOT, "| %s | %s%s | %s | %s | %s | **%s** | %s |%n", b.label, fmt(v, b.unit), unit,
                        lo > hi ? "-" : fmt(lo, b.unit) + ".." + fmt(hi, b.unit),
                        Double.isNaN(b.lo) ? "-" : fmt(b.lo, b.unit) + ".." + fmt(b.hi, b.unit),
                        fmt(b.mid, b.unit), v8, b.src));
            }
            sb.append(String.format(Locale.ROOT, "| deaths from cold or hunger | %.1f %% | | | | (no benchmark) | in G12 these would fall under illness or other |%n%n", p.coldHunger));
            sb.append(String.format(Locale.ROOT, "Why the numbers come out this way: life expectancy women %.1f, men %.1f. Mother's mean age at a birth %.1f. "
                    + "Net reproduction %.2f daughters per woman (1.00 = replacement). Births %.1f and deaths %.1f per 1,000 a year, "
                    + "so births minus deaths give %.2f %%/yr; people moving in and out add %.2f %%/yr. "
                    + "In an average run, each year %.1f women moved in and %.1f out, and %.1f men moved in and %.1f out. "
                    + "Women dying of pregnancy or birth: %.0f per 100,000 births.%n%n",
                    p.e0Women, p.e0Men, p.meanAgeBirth, p.nrr, p.cbr, p.cdr, (p.cbr - p.cdr) / 10, p.migration,
                    p.moved[0], p.moved[1], p.moved[2], p.moved[3], p.mmr));
        }
        sb.append("## Population\n\n| seed | pop at warm-up end | pop at end | growth %/yr | first farming year |\n|---|---|---|---|---|\n");
        for (int s = 0; s < runs.size(); s++) {
            Counts c = runs.get(s);
            double g = c.pop0 > 0 && c.pop1 > 0 ? (Math.pow((double) c.pop1 / c.pop0, 1.0 / c.years) - 1) * 100 : NaN;
            sb.append(String.format(Locale.ROOT, "| %d | %d | %d | %s | %s |%n", s + 1, c.pop0, c.pop1, fmt(g, "%"),
                    c.farmDay < 0 ? "never" : String.valueOf(c.farmDay / 365 + 1)));
        }
        sb.append(String.format(Locale.ROOT, "%nOutside the real range: **%d**.%n", off));
        System.err.printf(Locale.ROOT, "calibration took %.0f s%n", (System.nanoTime() - t0) / 1e9);
        System.out.print(sb);
        System.exit(strict && off > 0 ? 1 : 0);
    }
}
