package meatbox;

import meatbox.body.Body;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Catalogue;
import meatbox.report.Headless;
import meatbox.ui.Browser;
import meatbox.ui.TextMode;
import meatbox.ui.Screen;

/**
 * =============================================================================
 *  MEATBOX (Java)  -  entry point
 * =============================================================================
 *    java -cp out meatbox.Main                   text window: places, people, health, journals
 *    java -cp out meatbox.Main --map             the character-map window (Screen)
 *    java -cp out meatbox.Main --camp            the Dwarf Fortress style camp map, 1 m per cell (ui/ascii)
 *    java -cp out meatbox.Main --camp-snapshot 30 camp.png   that map after 30 years, as a PNG
 *    java -cp out meatbox.Main --camp-text 30    that map after 30 years, printed in terminal colour
 *    java -cp out meatbox.Main --text 20         20 years, then print places + one journal
 *    java -cp out meatbox.Main --region 100      100 years, then the 320 km regional map with the bands, as text
 *    java -cp out meatbox.Main --region-snapshot 100 region.png   that map as a PNG
 *    java -cp out meatbox.Main --headless        300 years, print statistics
 *    java -cp out meatbox.Main --headless 1000   any number of years
 *
 *  Start-up order matters (same as the asm): tables, then the map, then people.
 *  Each step draws random numbers; changing the order changes the world.
 */
public final class Main {
    /** The headless seed of meatbox.asm: 2^64 / golden ratio. */
    public static final long FIXED_SEED = 0x9E3779B97F4A7C15L;

    /**
     * Starts a run. No arguments: the windows. --headless [years]: statistics only, from the fixed seed.
     * --text, --camp, --region and their variants: the other views (see README). Interactive runs get a fresh seed.
     */
    public static void main(String[] args) throws Exception {
        boolean headless = args.length > 0 && args[0].equals("--headless");
        int years = 300;
        if (headless && args.length > 1) years = Integer.parseInt(args[1]);

        // Interactive runs get a fresh world each time; "| 1" keeps it non-zero.
        boolean text = args.length > 0 && (args[0].equals("--text") || args[0].startsWith("--camp-") || args[0].startsWith("--region"));
        long seed = headless || text ? FIXED_SEED : (System.nanoTime() * FIXED_SEED) | 1;

        World w = newWorld(seed);
        Sim sim = new Sim(w);

        if (args.length > 1 && args[0].equals("--snapshot")) {   // test: frame -> PNG
            Screen.snapshot(w, sim, Integer.parseInt(args[1]) * 365, "snapshot.png");
            return;
        }
        if (args.length > 1 && args[0].equals("--camp-snapshot")) {   // the camp map -> PNG
            meatbox.ui.ascii.CampView.snapshot(w, sim, Integer.parseInt(args[1]), args.length > 2 ? args[2] : "camp.png");
            return;
        }
        if (args.length > 0 && args[0].equals("--camp-text")) {       // the camp map in a colour terminal
            meatbox.ui.ascii.CampView.printAnsi(w, sim, args.length > 1 ? Integer.parseInt(args[1]) : 20, System.out);
            return;
        }
        if (args.length > 0 && args[0].equals("--region")) {      // the regional map in plain text
            meatbox.ui.RegionView.printText(w, sim, args.length > 1 ? Integer.parseInt(args[1]) : 0, System.out);
            return;
        }
        if (args.length > 1 && args[0].equals("--region-snapshot")) {   // the regional map -> PNG
            meatbox.ui.RegionView.snapshot(w, sim, Integer.parseInt(args[1]), args.length > 2 ? args[2] : "region.png");
            return;
        }
        if (args.length > 0 && args[0].equals("--text")) {        // the browser as plain text
            TextMode.run(w, sim, args.length > 1 ? Integer.parseInt(args[1]) : 20, System.out);
            return;
        }
        if (headless) Headless.run(w, sim, years);
        else if (args.length > 0 && args[0].equals("--map")) Screen.open(w, sim);
        else if (args.length > 0 && args[0].equals("--camp")) meatbox.ui.ascii.CampView.open(w, sim);
        else Browser.open(w, sim);
    }

    /** Build a fresh world from a seed. Also used by the regression test. */
    public static World newWorld(long seed) {
        Body.init();                     // body + bone tables -> fast arrays (+ sanity checks)
        Catalogue.init();                // every condition registered and pre-summed
        World w = new World(seed);       // Afflictions loads itself on first use
        w.worldInit();
        w.popInit();
        return w;
    }
}
