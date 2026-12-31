package meatbox.knowledge;

import meatbox.core.World;
import meatbox.tech.Eras;
import meatbox.tech.Techs;

/**
 * =============================================================================
 *  AGES  -  which age a people is in, and what it must still find to leave it.
 * =============================================================================
 *  Every age has a short list of essential technologies (Eras.ESSENTIAL). A
 *  people is in the first age whose essentials it does not all know. Until it
 *  finds them, nobody there can invent, or take up from neighbours or books,
 *  anything that belongs to a later age: no steam engine before paper, printing
 *  and the blast furnace.
 *
 *  The gate only says what must be known first. Finding it is as unscripted as
 *  any invention (Invent): it may take one year or a thousand. What people can
 *  already do keeps working whatever the age, and incomers bring what they
 *  know. If the last person who can write dies, the age falls back with them
 *  until writing is found again.
 *
 *  Scientists are put to work on the open essentials: see Scholars.
 */
public final class Ages {
    private Ages() {}

    public static final int LAST = Eras.ALL.length - 1;
    /** The essential techs of each age, as tech ids. */
    public static final int[][] ESSENTIAL = new int[Eras.ALL.length][];
    /** The age each tech belongs to, by its first-known date. */
    public static final int[] AGE_OF = new int[Techs.N];
    static final boolean[] IS_ESSENTIAL = new boolean[Techs.N];
    static {
        for (int e = 0; e < ESSENTIAL.length; e++) {
            ESSENTIAL[e] = new int[Eras.ESSENTIAL[e].length];
            for (int i = 0; i < ESSENTIAL[e].length; i++) IS_ESSENTIAL[ESSENTIAL[e][i] = Techs.get(Eras.ESSENTIAL[e][i]).id] = true;
        }
        for (Techs.Tech t : Techs.ALL) AGE_OF[t.id] = t.era().id();
    }

    /** Does group b (-1 = us) know tech t? */
    static boolean knows(World w, int b, int t) { return b < 0 ? w.known[t] : w.bandKnow[b * Know.N + t]; }

    /** The age group b (-1 = us) is in: the first whose essentials it does not all know, else the last. */
    public static int of(World w, int b) {
        for (int e = 0; e < LAST; e++)
            for (int t : ESSENTIAL[e]) if (!knows(w, b, t)) return e;
        return LAST;
    }
    public static int us(World w) { return of(w, -1); }

    /** Can people in this age find or take up tech t? */
    public static boolean open(int age, int t) { return AGE_OF[t] <= age; }

    /** The essentials of our age that nobody here can do yet. */
    public static int[] missing(World w) {
        return java.util.Arrays.stream(ESSENTIAL[us(w)]).filter(t -> !w.known[t]).toArray();
    }

    /** "Bronze Age: 1 of 3 essential techs known; still to find: writing, tin bronze" */
    public static String describe(World w) {
        int a = us(w), n = ESSENTIAL[a].length;
        int[] miss = missing(w);
        StringBuilder sb = new StringBuilder(Eras.ALL[a].name()).append(": ").append(n - miss.length).append(" of ").append(n).append(" essential techs known");
        for (int i = 0; i < miss.length; i++) sb.append(i == 0 ? "; still to find: " : ", ").append(Techs.ALL.get(miss[i]).name);
        return sb.toString();
    }
}
