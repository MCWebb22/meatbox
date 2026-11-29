package meatbox.build;

import meatbox.core.World;
import meatbox.tech.Eras;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  RESEARCH  -  the tribe's technology year, and learning techs in date order.
 * =============================================================================
 *  The tribe carries one number, its "tech year" (w.techTicks / 10000, a
 *  calendar year). Every day it moves forward by
 *
 *      era pace  x  people in contact / REF_POP (0.25x .. 4x)  x  best FX_PACE %  x  staffed scholars %  x  PACE_PCT %
 *
 *  history-years per sim-year. "People in contact" is us plus CONTACT_PCT % of
 *  the neighbouring bands (Neighbours.contactPop). Whenever it passes the first-known date of the
 *  next technology (Techs.BY_DATE), that tech is learned: its kit, buildings
 *  and trades become possible and its direct effects (w.fx) apply.
 *
 *  So a small band crawls through the Palaeolithic and a big farming village
 *  races through the Bronze Age, as more minds make more inventions (Kremer
 *  1993; Henrich 2004). Stage 1 never forgets: a collapse does not lose techs.
 *  It stops at 2030: the sim does not invent the future.
 */
public final class Research {
    private Research() {}

    public static final long TICKS = 10_000;           // per history-year
    public static final int END_YEAR = 2030;

    public static int year(World w) { return (int) Math.floorDiv(w.techTicks, TICKS); }
    public static Eras.Era era(World w) { return Eras.of(year(w)); }

    /** Start of the world: everything first known by `startYear` is already known. */
    public static void start(World w, int startYear) {
        w.techTicks = startYear * TICKS;
        for (int f = 0; f < Techs.NFX; f++) w.fx[f] = 0;
        learnDue(w, false);
    }

    /** One day. */
    public static void day(World w) {
        if (year(w) >= END_YEAR) return;
        long pace = Eras.of(year(w)).pace();                                  // history-years per sim-year
        long pop = Math.max(REF_POP / 4, Math.min(REF_POP * 4L, meatbox.society.Neighbours.contactPop(w)));
        long rate = pace * TICKS * pop / REF_POP;                             // ticks per sim-year
        rate = rate * Math.max(100, w.fx[Techs.FX_PACE]) / 100;
        rate = rate * (100 + w.wBonus[Structures.W_PACE]) / 100;
        rate = rate * PACE_PCT / 100;
        w.techTicks += rate / 365;
        learnDue(w, true);
    }

    /** Learn every tech whose year has come and whose needs are known. */
    static void learnDue(World w, boolean tell) {
        int y = year(w);
        while (w.nextTech < Techs.N) {
            Techs.Tech t = Techs.BY_DATE[w.nextTech];
            if (t.year > y) break;
            for (int n : t.needIds) if (!w.known[n]) throw new IllegalStateException(t.key + " before " + Techs.ALL.get(n).key);
            w.known[t.id] = true;
            for (int f = 0; f < Techs.NFX; f++) if (t.fx[f] > w.fx[f]) w.fx[f] = t.fx[f];
            w.nextTech++;
            if (tell) { w.learned++; w.log("the tribe learns: " + t.name); }
        }
    }

    public static boolean knows(World w, String key) { return w.known[Techs.get(key).id]; }
}
