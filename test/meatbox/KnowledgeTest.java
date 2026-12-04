package meatbox;

import meatbox.build.Research;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.knowledge.Invent;
import meatbox.knowledge.Know;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  KNOWLEDGE TEST  -  know-how lives in people, is found, taught and lost
 * =============================================================================
 *  1. At the start old skills are shared by nearly everyone, recent ones by
 *     fewer, and w.known matches the head counts.
 *  2. Lost with its last holder: leave one person who can do a tech, take
 *     them away, and the band no longer knows it.
 *  3. Taught: after 15 years the children born here can do many things.
 *  4. Found: rolling the inventing step on its own long enough finds
 *     something on the band's edge, and the finder is someone who had all its
 *     needs.
 *  5. Need: an empty food store makes food techs likelier to be found.
 *  6. No timeline: 20 years from 20,000 BCE do not race through history.
 *  7. Incomers bring their band's know-how.
 */
public final class KnowledgeTest {
    public static void main(String[] args) {
        int fails = 0;

        // ---- 1. the start ----------------------------------------------------------
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        int adults = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.years(w.age[p]) >= 15) adults++;
        Techs.Tech fire = Techs.get("fire"), micro = Techs.get("microliths");
        System.out.printf("start: %d adults; %d can make fire, %d can make microliths%n", adults, w.holders[fire.id], w.holders[micro.id]);
        if (w.holders[fire.id] < w.holders[micro.id]) { System.out.println("  FAIL: an old skill should be more widely held than a new one"); fails++; }
        for (int t = 0; t < Techs.N; t++)
            if (w.known[t] != (w.holders[t] > 0)) { System.out.println("  FAIL: known[] out of step for " + Techs.ALL.get(t).key); fails++; break; }

        // ---- 2. lost with the last holder -------------------------------------------
        int keep = -1;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && Know.knows(w, p, micro.id)) { if (keep < 0) keep = p; else Know.set(w, p, micro.id, 0); }
        boolean stillKnown = w.holders[micro.id] == 1 && w.known[micro.id];
        int lost0 = w.forgotten;
        w.leave(keep);                                          // before anyone can learn it from them
        sim.day();
        System.out.printf("one holder: known %b; after they left: known %b, %d lost%n", stillKnown, w.known[micro.id], w.forgotten - lost0);
        if (!stillKnown) { System.out.println("  FAIL: one holder should be enough to know it"); fails++; }
        if (w.known[micro.id]) { System.out.println("  FAIL: still known after the last holder left"); fails++; }
        if (w.forgotten == lost0) { System.out.println("  FAIL: the loss was not counted"); fails++; }

        // ---- 3. taught ------------------------------------------------------------------
        World w3 = Main.newWorld(Main.FIXED_SEED);
        Sim sim3 = new Sim(w3);
        int first = w3.lastSerial;
        for (int d = 0; d < 15 * 365; d++) sim3.day();
        int kids = 0, sum = 0;
        for (int p = 0; p < w3.popHi; p++)
            if (w3.alive[p] && w3.serial[p] > first && w3.origin[p] == 0 && w3.years(w3.age[p]) >= 10) { kids++; sum += w3.knowN[p]; }
        int adultsKnow = 0, na = 0;
        for (int p = 0; p < w3.popHi; p++) if (w3.alive[p] && w3.years(w3.age[p]) >= 30) { na++; adultsKnow += w3.knowN[p]; }
        System.out.printf("15 years: %d children born here aged 10+ can do %.1f things each (adults 30+: %.1f)%n",
                kids, kids == 0 ? 0 : sum / (double) kids, na == 0 ? 0 : adultsKnow / (double) na);
        if (kids == 0 || sum < kids * 10) { System.out.println("  FAIL: children learned too little"); fails++; }

        // ---- 4. found -------------------------------------------------------------------
        World w4 = Main.newWorld(Main.FIXED_SEED);
        new Sim(w4);
        int found = 0, tries = 0;
        while (found == 0 && tries < 200_000) {
            w4.day = tries++ * Invent.EVERY + 3;
            Invent.day(w4);
            found = w4.invented;
        }
        int finder = -1, what = -1;
        for (int t = 0; t < Techs.N && what < 0; t++)
            if (w4.holders[t] > 0 && !w4.known[t]) for (int p = 0; p < w4.popHi; p++) if (w4.alive[p] && Know.knows(w4, p, t)) { finder = p; what = t; }
        System.out.printf("inventing alone: first find after %d rolls (%.0f years): %s%n", tries, tries * Invent.EVERY / 365.0,
                what < 0 ? "-" : Techs.ALL.get(what).name);
        if (found == 0) { System.out.println("  FAIL: nothing was ever found"); fails++; }
        if (what >= 0 && !Know.ready(w4, finder, what)) { System.out.println("  FAIL: the finder lacked its needs"); fails++; }

        // ---- 5. need ---------------------------------------------------------------------
        World w5 = Main.newWorld(Main.FIXED_SEED);
        new Sim(w5);
        Techs.Tech food = null;
        for (Techs.Tech t : Know.frontier(w5)) if (Know.CAT[t.id] == Know.C_FOOD) { food = t; break; }
        if (food == null) { System.out.println("  FAIL: no food tech on the edge at the start"); fails++; }
        else {
            w5.foodQ = 65536; w5.returnQ = 65536;
            double fed = Invent.perYear(w5, food);
            w5.foodQ = 0;
            double hungry = Invent.perYear(w5, food);
            System.out.printf("%s: %.4f finds a year when fed, %.4f when starving%n", food.name, fed, hungry);
            if (hungry < fed * 2) { System.out.println("  FAIL: hunger should drive the search for food"); fails++; }
        }

        // ---- 6. no timeline --------------------------------------------------------------
        System.out.printf("20,000 BCE + 15 years: lives like %d, %d found, %d borrowed%n", Research.year(w3), w3.invented, w3.borrowed);
        if (Research.year(w3) > -9_000) { System.out.println("  FAIL: raced through history"); fails++; }
        if (Research.calendar(w3) != START_YEAR + 15) { System.out.println("  FAIL: the calendar should be the start year + years run"); fails++; }

        // ---- 7. incomers -----------------------------------------------------------------
        World w7 = Main.newWorld(Main.FIXED_SEED);
        Sim sim7 = new Sim(w7);
        java.util.List<Techs.Tech> edge = Know.frontier(w7);
        for (Techs.Tech t : edge) w7.bandKnow[t.id] = true;      // band 0 knows our whole edge
        int q = w7.newPerson();
        w7.age[q] = 25 * 365;
        w7.origin[q] = 1;
        sim7.day();
        int brought = 0;
        for (Techs.Tech t : edge) if (Know.knows(w7, q, t.id)) brought++;
        System.out.printf("an incomer from a band that knows %d things we do not brings %d of them%n", edge.size(), brought);
        if (brought == 0) { System.out.println("  FAIL: incomers brought nothing"); fails++; }

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }
}
