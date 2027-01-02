package meatbox.build;

import meatbox.core.World;
import meatbox.knowledge.Invent;
import meatbox.knowledge.Know;
import meatbox.knowledge.Teach;
import meatbox.tech.Eras;
import meatbox.tech.Techs;

/**
 * =============================================================================
 *  RESEARCH  -  what the band can do, day by day. There is no tech clock.
 * =============================================================================
 *  Know-how lives in people (meatbox.knowledge): each person has a skill in
 *  each tech. Every day
 *
 *      Know.sweep     the dead and departed take what they knew with them;
 *                     incomers bring their band's know-how
 *      Teach.day      children and adults copy parents and skilled people
 *                     (imperfectly); trading visits and neighbouring bands share
 *      Invent.day     someone who can do all of a tech's needs may find it:
 *                     need, work, curiosity and numbers make it likelier
 *      Know.refresh   w.known (someone alive can do it), w.fx, the tech year
 *
 *  So it can take one year or a thousand to find pottery, and a band that
 *  dwindles can lose what only its dead knew. Nothing is scheduled by history:
 *  the historical dates in Techs only set how hard each step is (Know.DIFF)
 *  and what builds on what.
 *
 *  year(w) is the first-known date of the newest thing the band can do: a
 *  rough "they live like people of year X", read by crops, names, buildings.
 *  calendar(w) is the real date in the world (start year + years run).
 */
public final class Research {
    private Research() {}

    /** The tech year of the world: the date whose know-how it has (not the calendar). */
    public static int year(World w) { return w.techYear; }
    /** The era of the world's know-how. */
    public static Eras.Era era(World w) { return Eras.of(year(w)); }
    /** The world's own date: the start year plus the years run. Wild animals live by this, not by know-how. */
    public static int calendar(World w) { return w.startYear + w.day / 365; }

    /** Start of the world: founders and neighbours know what was known by `startYear`. */
    public static void start(World w, int startYear) {
        Know.start(w, startYear);
        meatbox.society.Culture.settle(w);
    }

    /** One day. */
    public static void day(World w) {
        Know.sweep(w);
        Teach.day(w);
        if (w.day % 30 == 23) Invent.bands(w);
        Invent.day(w);
        Know.refresh(w, true);
    }

    /** Does the band know the tech with this key? */
    public static boolean knows(World w, String key) { return w.known[Techs.get(key).id]; }
}
