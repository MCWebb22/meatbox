package meatbox;

import meatbox.body.Body;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.land.Places;
import meatbox.ui.Browser;
import meatbox.ui.HealthText;
import meatbox.ui.Journal;

/**
 * =============================================================================
 *  JOURNAL TEST  -  the text browser watches without changing anything
 * =============================================================================
 *  1. The same seed run with and without the browser's journal must give the
 *     same world (it only reads, and has its own random numbers).
 *  2. Every living person has a journal; every death lands in "Recently died";
 *     journals hold both things done and thoughts.
 *  3. Every place has a name, and the health text builds for everyone alive.
 *
 *  Run with  test.sh  /  test.bat. Exit 0 = pass.
 */
public final class JournalTest {
    public static void main(String[] args) {
        int fails = 0, years = 40;

        World a = Main.newWorld(Main.FIXED_SEED);
        Sim sa = new Sim(a);
        for (int d = 0; d < years * 365; d++) sa.day();

        World b = Main.newWorld(Main.FIXED_SEED);
        Sim sb = new Sim(b);
        Browser br = new Browser(b, sb);
        for (int d = 0; d < years * 365; d++) br.step();

        long ha = hash(a), hb = hash(b);
        System.out.printf("without journal: pop %d births %d deaths %d hash %x%n", a.popCount, a.births, a.deaths, ha);
        System.out.printf("with journal:    pop %d births %d deaths %d hash %x%n", b.popCount, b.births, b.deaths, hb);
        if (ha != hb) { System.out.println("  FAIL: the journal changed the world"); fails++; }

        Journal j = br.journal;
        int missing = 0, acts = 0, thoughts = 0, events = 0;
        for (int p = 0; p < b.popHi; p++) {
            if (!b.alive[p]) continue;
            if (j.life[p] == null) { missing++; continue; }
            for (Journal.Entry e : j.life[p].entries)
                if (e.kind() == Journal.ACT) acts++; else if (e.kind() == Journal.THINK) thoughts++; else events++;
            HealthText.of(b, j, p);
        }
        System.out.printf("journal entries of the living: %d did, %d thought, %d events%n", acts, thoughts, events);
        if (missing > 0) { System.out.println("  FAIL: " + missing + " living people have no journal"); fails++; }
        if (acts == 0 || thoughts == 0 || events == 0) { System.out.println("  FAIL: a kind of entry never appears"); fails++; }

        int wantDead = Math.min(b.deaths, Journal.MAX_DEPARTED);
        System.out.printf("recently died: %d (deaths %d, kept at most %d)%n", j.departed.size(), b.deaths, Journal.MAX_DEPARTED);
        if (j.departed.size() != wantDead) { System.out.println("  FAIL: deaths and departed journals don't match"); fails++; }
        int unknown = 0;
        for (Journal.Life l : j.departed) if (l.diedOf.equals("unknown causes")) unknown++;
        System.out.println("departed with unknown cause: " + unknown);
        if (unknown > j.departed.size() / 10) { System.out.println("  FAIL: too many deaths without a cause"); fails++; }

        for (int p = 0; p < Places.N; p++)
            if (br.places.name[p] == null || br.places.name[p].isEmpty()) { System.out.println("  FAIL: place " + p + " has no name"); fails++; }

        System.out.println(fails == 0 ? "JOURNAL TEST PASSED" : "JOURNAL TEST FAILED (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Everything that matters about the people and the land, folded into one number. */
    static long hash(World w) {
        long h = w.day * 31L + w.popCount;
        h = h * 31 + w.food; h = h * 31 + w.wood;
        for (byte t : w.map) h = h * 31 + t;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            h = h * 31 + p; h = h * 31 + w.age[p]; h = h * 31 + w.x[p]; h = h * 31 + w.y[p]; h = h * 31 + w.fat[p];
            for (int i = 0; i < Body.NPARTS; i++) h = h * 31 + w.hp[p * Body.NPARTS + i];
        }
        return h;
    }
}
