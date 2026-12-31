package meatbox.knowledge;

import meatbox.core.Config;
import meatbox.core.World;
import meatbox.society.Society;
import meatbox.tech.Techs;

import java.util.Arrays;

import static meatbox.core.World.*;

/**
 * =============================================================================
 *  SCHOLARS  -  the people whose work is to find the next essential tech.
 * =============================================================================
 *  How many a nation has follows real counts of scientists as a share of the
 *  whole population (PER_MILLION, by age). Our nation is us and the bands that
 *  pay us tribute. A share of a few in a million is far less than one person in
 *  a village, so the time is what is kept true: 0.2 of a scientist is one
 *  person studying one day in five.
 *
 *  Once a month (day % 30 == 4) each essential tech of our age still to be
 *  found gets someone who can do all it builds on, the ablest first; those who
 *  have the work keep it unless someone is much better. The nation's
 *  scientist-days are shared out among them. On a study day the person stays in
 *  and studies (goal G_STUDY), only while water and food are safe. Invent then
 *  counts one study day as FULL_TIME ordinary adults' chance of noticing
 *  something, for that tech alone. It is still chance: no essential is ever
 *  due.
 *
 *  Research itself speeds up by the same factor (GROWTH) with every age, for
 *  scientists and everyone else: better tools, methods and libraries build on
 *  each other. The Stone Age is the slowest and today the fastest.
 *
 *  SCHOOLING. Once there are universities a graduate (education/University) is
 *  preferred, the more so the later the age (DEGREE_X): a gifted amateur could
 *  still lead in 1700, hardly in 1950. From 1870 on study without a degree
 *  counts half. So what a family can pay for, and how well it handles money,
 *  helps decide who does science.
 *
 *  Draws no random numbers.
 */
public final class Scholars {
    private Scholars() {}

    /**
     * Scientists per million people, by age (Eras ids).
     *   [src]  2000: 3,556 and 2022: 4,937 researchers per million in the USA (OWID / World Bank / UNESCO; the world 1,081 in 2000, 1,652 in 2020)
     *   [src]  1970: 535,400 scientists and engineers in US research, of 203 M people = 2,640 (US Bureau of Labor Statistics)
     *   [src]  1950: 148,700 natural scientists in the USA, of 151 M = 980 (same)
     *   [src~] 1900: 8,847 chemists in the US census, of 76 M = 116; chemists were half of all natural scientists in 1950, so 230 (NBER)
     *   [src~] 1870: 774 chemists, of 39 M = 20, so 40
     *   [guess] before that nobody counted: a few court scribes, philosophers, monks and gentlemen. None before writing.
     */
    public static final int[] PER_MILLION = {0, 0, 0, 0, 0, 0, 2, 3, 10, 6, 10, 20, 40, 230, 980, 2640, 3556, 4937};

    /**
     * How many times faster research goes in each age than in the one before. [tune] At 1.4 a village that starts
     * in 1950 knows everything in the catalogue after 20 to 40 years, one from 1800 after about 100, one from 1500
     * after about 150; at 1.5 the 1950 one was done in 25. -Dmeatbox.growth= (percent) changes it.
     */
    public static final double GROWTH = Integer.getInteger("meatbox.growth", 140) / 100.0;
    /** The age whose speed is 1: the Upper Palaeolithic, where worlds start by default. */
    public static final int BASE_AGE = 2;
    /** How fast research goes in an age, times the Upper Palaeolithic: GROWTH to the power of the ages between. */
    public static double speed(int age) { return Math.pow(GROWTH, age - BASE_AGE); }

    /** One day of study is worth this many ordinary adults' days in Invent. [tune] */
    public static final int FULL_TIME = 100;
    static final int MIN_AGE = 18, MAX_AGE = 75;
    /** How much a degree counts in the choice of a scientist, by age. [guess] */
    static final int[] DEGREE_X = {1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2, 2, 4, 6, 10, 10, 10};
    /** From this age on (1870) study without a degree counts half. [guess] */
    static final int DEGREE_AGE = 13;

    /** Our nation: us and the bands that pay us tribute. */
    public static int nation(World w) {
        int n = w.popCount;
        if (!Society.OFF) for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b] && w.bandOver[b] == -2) n += w.bandPop[b];
        return n;
    }

    /** Scientists our nation keeps, in full-time people. */
    public static double posts(World w) { return nation(w) / 1e6 * PER_MILLION[Ages.us(w)]; }

    /** The same for a neighbouring band of `pop` people in age `age`. */
    static double posts(int pop, int age) { return pop / 1e6 * PER_MILLION[age]; }

    // =====================================================================================
    //  EVERY DAY
    // =====================================================================================
    /** Morning: is there time for study today? Once a month: who studies what. */
    public static void day(World w) {
        if (w.day % 30 == 4) appoint(w);
        w.studySafe = w.fireQ >= 65536 && w.food / Math.max(1, (long) w.popCount * Config.RATION) >= 5
                && (meatbox.build.Water.piped(w) || meatbox.build.Water.storeDays(w) >= 1);
    }

    /** Does p study today? Days are spread by a fixed rule, sciPpm in a million of them. */
    public static boolean studies(World w, int p) {
        return w.sciTech[p] != 0 && w.studySafe && (w.day * 618_033L + w.serial[p] * 131_071L) % 1_000_000 < w.sciPpm[p];
    }

    /** p spent today studying (Mind). */
    public static void study(World w, int p) { w.studied[p]++; w.studyDays++; }

    /** May p do this work? A student may not yet; for graduates see best(). */
    static boolean qualified(World w, int p, int t) {
        int y = Config.years(w.age[p]);
        return w.alive[p] && w.eduYear[p] == 0 && y >= MIN_AGE && y <= MAX_AGE && !w.bed[p] && Know.ready(w, p, t);
    }

    /** Share the nation's scientists out over the essentials still to be found. */
    static void appoint(World w) {
        int[] open = Ages.missing(w);
        double posts = posts(w);
        int[] who = new int[Math.max(open.length, (int) Math.ceil(posts))];
        int n = 0;
        boolean[] taken = new boolean[w.popHi];
        if (posts > 0 && open.length > 0)
            for (int k = 0; k < who.length; k++) {                            // round and round the open essentials
                int t = open[k % open.length], p = best(w, t, taken);
                if (p < 0) continue;
                taken[p] = true;
                if (w.sciTech[p] != t + 1) { w.sciTech[p] = (short) (t + 1); w.studied[p] = 0; }
                who[n++] = p;
            }
        for (int p = 0; p < w.popHi; p++) if (!taken[p]) { w.sciTech[p] = 0; w.sciPpm[p] = 0; w.studied[p] = 0; }
        for (int i = 0; i < n; i++) w.sciPpm[who[i]] = (int) Math.max(1, Math.min(1_000_000, Math.round(posts * 1e6 / n)));
    }

    /** The ablest person free to work on t, or -1. Whoever has the work already counts half as much again. */
    static int best(World w, int t, boolean[] taken) {
        int best = -1, age = Ages.us(w);
        double top = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (taken[p] || !qualified(w, p, t)) continue;
            double s = Invent.inventiveness(w, p, Config.years(w.age[p])) * (w.sciTech[p] == t + 1 ? 1.5 : 1)
                    * (w.degree[p] > 0 ? DEGREE_X[age] : 1);
            if (s > top) { top = s; best = p; }
        }
        return best;
    }

    /** What p's study adds to their weight for finding t over the last Invent.EVERY days, in ordinary adults. */
    static double weight(World w, int p, int t) {
        if (w.sciTech[p] != t + 1) return 0;
        double v = (double) FULL_TIME * w.studied[p] / Invent.EVERY;
        return w.degree[p] > 0 || Ages.us(w) < DEGREE_AGE ? v : v / 2;
    }

    /** Invent has used the study days up. */
    static void spent(World w) { Arrays.fill(w.studied, 0, w.popHi, (byte) 0); }

    /** For the browser and the headless report, a line each: "" before there are scholars. */
    public static String describe(World w) {
        double posts = posts(w);
        if (posts == 0) return "";
        StringBuilder sb = new StringBuilder(String.format("scientists: %d in a million, so %.3f full-time for a nation of %d; %,d days of study so far; research goes %.0f times as fast as in the Upper Palaeolithic",
                PER_MILLION[Ages.us(w)], posts, nation(w), w.studyDays, speed(Ages.us(w))));
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && w.sciTech[p] != 0)
                sb.append(String.format("%n  %s, %d%s, works on %s, %.2f %% of days", w.personName(p), Config.years(w.age[p]), w.degree[p] > 0 ? ", a graduate" : "",
                        Techs.ALL.get(w.sciTech[p] - 1).name, w.sciPpm[p] / 10_000.0));
        return sb.toString();
    }
}
