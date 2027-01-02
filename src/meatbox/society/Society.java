package meatbox.society;

import meatbox.core.World;
import meatbox.people.Names;

import java.util.ArrayList;
import java.util.List;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  SOCIETY  -  couples, kin, friends and enemies, leaders, culture, faith,
 *              neighbouring peoples, feuds, raids, wars and states.
 * =============================================================================
 *  Nothing here is scripted. Every war, faith, people and kingdom in a run comes
 *  from individual and group decisions that follow from the state of the world:
 *
 *    Ties      who likes or hates whom, from time together and from events
 *    Kin       how related two people are, from the family tree
 *    Bonds     courtship, marriage (one or several wives, by custom), divorce,
 *              widowhood, affairs; the father of a child is usually the husband
 *    Status    standing (prestige), the leader, inherited rule when custom allows,
 *              who eats first when food is short
 *    Culture   values and customs passed from parents, friends and leaders;
 *              peoples (ethnic groups) form as groups drift apart
 *    Faith     folk religions; prophets in hard times; conversion along
 *              friendships; schisms; sacrifice where a faith demands it
 *    Bands     the neighbouring bands as groups: they grow, starve, split,
 *              move, merge and die out; our own band splits when it is too
 *              big for its customs to hold together
 *    Conflict  quarrels, beatings and killings inside the band, revenge,
 *              feuds, and what the band does to a killer
 *    War       raids, battles, captives, massacres, conquest and tribute,
 *              rebellion, and the destruction of whole peoples
 *
 *  ORDER: Society.day runs once a day after Neighbours; the work is monthly
 *  (day 15 of each 30) and yearly. Births, deaths and departures call in.
 *
 *  RANDOM NUMBERS come from w.socRng, so the old world's draws are untouched.
 *  -Dmeatbox.society=off turns all of it off and reproduces the world before
 *  it existed, draw for draw (the regression test checks this).
 *
 *  HISTORY: notable events go into w.history (one line each, with the day),
 *  shown by the browser and printed by the headless report; things that happen
 *  to one person also go to their journal through w.onNote.
 */
public final class Society {
    private Society() {}

    /** -Dmeatbox.society=off : no couples, culture, faith or war; must reproduce the old world exactly. */
    public static final boolean OFF = "off".equals(System.getProperty("meatbox.society"));

    public static final int MONTH_DAY = 15;           // which day of each 30 the monthly work runs
    public static final int ST_FREE = 0, ST_CAPTIVE = 1, ST_SLAVE = 2;
    public static final String[] STATION = {"free", "captive", "slave"};

    // history kinds
    public static final int H_FAMILY = 0, H_LEADER = 1, H_PEOPLE = 2, H_FAITH = 3, H_CRIME = 4, H_LAW = 5,
            H_RAID = 6, H_WAR = 7, H_ATROCITY = 8, H_STATE = 9, H_BAND = 10, H_DISASTER = 11, H_ART = 12, NH = 13;
    public static final String[] H_NAME = {"family", "leaders", "peoples", "faith", "violence", "law",
            "raids", "war", "atrocities", "states", "bands", "disaster", "art"};
    public static final int HISTORY_MAX = 20000;

    /** One line of the band's history: day, kind (H_), text. */
    public record Event(int day, int kind, String text) {}

    // =====================================================================================
    //  START, DAY
    // =====================================================================================
    /** After popInit: culture, faith, kin and starting couples for the founders; the bands. */
    public static void start(World w) {
        if (OFF) return;
        Bands.start(w);
        Culture.start(w);
        Faith.start(w);
        Bonds.start(w);
        Status.monthly(w);
    }

    /**
     * Daily: feuds and violence; then, on the monthly day, crisis, ties, status, couples, customs, faith,
     * neighbouring bands, war and (once a year) realms, in that order.
     */
    public static void day(World w) {
        if (OFF || w.popCount == 0) return;
        Conflict.daily(w);
        if (w.day % 30 != MONTH_DAY) return;
        boolean year = w.day % 365 < 30;                     // the first monthly turn of each year: exactly one, whatever day it falls on
        crisis(w);
        Ties.monthly(w);
        Status.monthly(w);
        Bonds.monthly(w);
        Faith.monthly(w);
        Conflict.monthly(w);
        Repute.monthly(w);
        Bands.monthly(w);
        War.monthly(w);
        if (year) {
            Culture.yearly(w);
            Faith.yearly(w);
            Bands.yearly(w);
            War.yearly(w);
        }
    }

    /** Hard times, 0..10000: deaths over the last year beyond the usual, hunger, war dead. */
    static void crisis(World w) {
        int m = (w.day / 30) % 12;
        w.monthDeaths[m] = w.deaths - w.deathsAtMonth;
        w.deathsAtMonth = w.deaths;
        int dead = 0;
        for (int d : w.monthDeaths) dead += d;
        int pop = Math.max(20, w.popCount);
        int rate = dead * 10000 / pop;                 // deaths per 10,000 a year
        int c = Math.max(0, rate - 400) * 4;           // [tune] over 4 % a year is hard times
        if (w.foodQ < 60000) c += (65536 - w.foodQ) / 8;
        c += w.usLoss * 20000 / pop;
        w.crisis = Math.min(10000, (w.crisis * 3 + Math.min(10000, c)) / 4);
    }

    // =====================================================================================
    //  BIRTH, DEATH, LEAVING
    // =====================================================================================
    /** Clear one person's society fields (World.identity calls this; no random numbers). */
    public static void clear(World w, int p) {
        w.spouse[p] = (char) NOBODY; w.spouseSer[p] = 0; w.marriedDay[p] = 0; w.wives[p] = 0;
        for (int k = 0; k < 4; k++) w.gpSer[p * 4 + k] = 0;
        Ties.clear(w, p);
        w.prestige[p] = 0; w.faith[p] = 0; w.piety[p] = 0; w.station[p] = ST_FREE;
        w.assailant[p] = (char) NOBODY; w.assailSer[p] = 0; w.assailDay[p] = -9999; w.assailBand[p] = -1;
        w.slain[p] = 0;
        w.prophetOf[p] = (char) NOBODY; w.prophetSer[p] = 0; w.widowDay[p] = 0; w.feudOf[p] = 0; w.cuckoldBy[p] = 0;
        w.executed[p] = false;
    }

    /** A baby is born to m (father f, or -1). */
    public static void born(World w, int c, int m, int f) {
        if (OFF) return;
        Kin.born(w, c, m, f);
        Culture.born(w, c, m, f);
        Faith.born(w, c, m, f);
        if (w.station[m] == ST_SLAVE && Culture.us(w, Culture.C_HIER) > 170) w.station[c] = ST_SLAVE;   // hereditary slavery
    }

    /** Just before p's death is recorded (World.kill). */
    public static void died(World w, int p) {
        if (OFF) return;
        Conflict.died(w, p);
        Bonds.died(w, p);
        Status.died(w, p);
    }

    /** Someone leaves for another band (World.leave). */
    public static void left(World w, int p) {
        if (OFF) return;
        Bonds.left(w, p);
        Status.died(w, p);
    }

    // =====================================================================================
    //  HISTORY AND NOTES
    // =====================================================================================
    public static void history(World w, int kind, int p, String text) {
        if (w.history.size() >= HISTORY_MAX) w.history.remove(0);
        w.history.add(new Event(w.day, kind, text));
        w.histCount[kind]++;
        w.log(text);
        if (p != NOBODY && p >= 0 && w.onNote != null) w.onNote.accept(p, text);
    }

    /** A line for one person's journal only. */
    public static void note(World w, int p, String text) {
        if (w.onNote != null && p != NOBODY && p >= 0) w.onNote.accept(p, text);
    }

    /** "Ketill": a name of the given naming family, chosen by a seed (no random numbers). */
    public static String nameIn(World w, int fam, int seed, boolean female) {
        int[] pool = Names.pool(fam, meatbox.build.Research.year(w), female);
        if (pool.length == 0) return World.nameFromSeed(seed);
        return Names.NAME[pool[(int) Long.remainderUnsigned(Names.mix(seed * 0x9E37L + fam), pool.length)]];
    }

    /** A name in group g's (-1 us, else band g) language, or its naming family's when names are real. */
    public static String nameOf(World w, int g, int seed, boolean female) {
        if (meatbox.lang.Speech.ON) return meatbox.lang.Speech.nameIn(w, g, seed, female);
        return nameIn(w, g < 0 ? w.tribeFam : w.bandFam[g] & 0xFF, seed, female);
    }

    /** "Helgi Ketilsson", or where the family uses no second name yet, "Masensen son of Jugurtha". */
    public static String who(World w, int p) {
        String full = Names.full(w, p), given = Names.given(w, p);
        if (meatbox.lang.Speech.ON) {
            if (!full.equals(given) || w.byGiven[p] == Names.NONE) return full;
            return given + (w.sex[p] == SEX_F ? " daughter of " : " son of ") + meatbox.lang.Speech.of(w, p).given(w.byGiven[p], false);
        }
        char b = w.byGiven[p];
        if (!full.equals(given) || b == Names.NONE || b >= Names.NAME.length) return full;
        return given + (w.sex[p] == SEX_F ? " daughter of " : " son of ") + Names.NAME[b];
    }

    /** p's age in whole years. */
    public static int years(World w, int p) { return meatbox.core.Config.years(w.age[p]); }

    /** Adults we count for the band's mean opinions. */
    static boolean adult(World w, int p) { return w.alive[p] && w.age[p] >= 15 * 365; }

    /** The last n history events of a kind (-1 = any), newest first. */
    public static List<Event> recent(World w, int kind, int n) {
        List<Event> out = new ArrayList<>();
        for (int i = w.history.size() - 1; i >= 0 && out.size() < n; i--) {
            Event e = w.history.get(i);
            if (kind < 0 || e.kind() == kind) out.add(e);
        }
        return out;
    }
}
