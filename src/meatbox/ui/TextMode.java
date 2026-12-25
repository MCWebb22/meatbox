package meatbox.ui;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.land.Places;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  TEXT MODE  -  java -jar meatbox.jar --text N : the browser, printed.
 * =============================================================================
 *  Runs N years (fixed seed) with the journal watching, then prints: the
 *  headline, one line per place, the camp in full with the people there, and
 *  the health and journal of the person with the longest journal.
 *  No window, so it works anywhere and can be diffed between versions.
 */
public final class TextMode {
    private TextMode() {}

    /**
     * --text: runs `years` years through the browser's day step and prints its headline and panels as plain text.
     */
    public static void run(World w, Sim sim, int years, java.io.PrintStream out) {
        Browser b = new Browser(w, sim);
        for (int d = 0; d < years * 365 && w.popCount > 0; d++) b.step();
        out.println(b.headline().trim());
        out.println();
        int[] count = new int[Places.N];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) count[Places.ofPerson(w, p)]++;
        for (int pl = 0; pl < Places.N; pl++) {
            int[] t = Places.tiles(w, pl);
            out.printf("%-17s %3d people  %3d trees  %3d river  %7d kcal  %3d large animals%n", b.places.name[pl], count[pl], t[T_TREE],
                    t[T_WATER], Places.forage(w, pl), b.wild.large(pl));
        }
        out.println();
        out.println("=== " + b.places.name[Places.camp(w)] + " ===");
        out.print(b.placeSummary(Places.camp(w)));
        for (Browser.Row r : b.peopleRows(Places.camp(w))) out.println("  " + r.text());
        // the adult with the longest journal, and their health
        int best = -1;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && b.journal.life[p] != null && (best < 0 || b.journal.life[p].entries.size() > b.journal.life[best].entries.size())) best = p;
        if (best >= 0) {
            out.println("\n=== HEALTH ===");
            out.print(HealthText.of(w, b.journal, best));
            out.println("\n=== JOURNAL of " + w.personName(best) + " ===");
            out.print(Journal.format(b.journal.life[best]));
            out.println("\n=== MIND of " + w.personName(best) + " ===");
            out.print(MindLog.format(w, best, b.journal.life[best], 30));
        }
        out.flush();
    }
}
