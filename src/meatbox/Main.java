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

    static final int MAX_YEARS = 1_000_000;          // days are counted in an int: this stays well inside it

    static final String USAGE = """
            usage: java -jar meatbox.jar [option]
              (none)                          the text window: places, people, health, journals
              --map                           the character-map window
              --camp                          the camp map, 1 m per cell
              --headless [years]              statistics only (300 years)
              --text [years]                  places and one journal, as text (20 years)
              --region [years]                the regional map, as text (0 years)
              --camp-text [years]             the camp map in terminal colour (20 years)
              --snapshot years                the character map as snapshot.png
              --camp-snapshot years [file]    the camp map as a PNG (camp.png)
              --region-snapshot years [file]  the regional map as a PNG (region.png)
            years: a whole number, 0 to 1000000""";

    /**
     * What is wrong with these arguments, or null if they are fine: an unknown option, years missing
     * where they are needed, years that are not a whole number in range, or words too many.
     */
    static String problem(String[] args) {
        if (args.length == 0) return null;
        boolean needYears = false, file = false, window = false;
        switch (args[0]) {
            case "--map", "--camp" -> window = true;
            case "--headless", "--text", "--region", "--camp-text" -> { }
            case "--snapshot" -> needYears = true;
            case "--camp-snapshot", "--region-snapshot" -> needYears = file = true;
            default -> { return "unknown option " + args[0]; }
        }
        if (args.length == 1) return needYears ? args[0] + " needs a number of years" : null;
        if (args.length > (window ? 1 : file ? 3 : 2)) return "too many words after " + args[0];
        try {
            int y = Integer.parseInt(args[1]);
            if (y < 0 || y > MAX_YEARS) return "years must be 0 to " + MAX_YEARS + ", not " + y;
        } catch (NumberFormatException e) {
            return "years must be a whole number, not \"" + args[1] + "\"";
        }
        if (args.length > 2) {                                   // found out now, not after the years have run
            java.io.File f = new java.io.File(args[2]).getAbsoluteFile();
            if (f.isDirectory() || !f.getParentFile().isDirectory()) return "cannot write a picture to " + args[2];
        }
        return null;
    }

    /**
     * Starts a run. No arguments: the windows. --headless [years]: statistics only, from the fixed seed.
     * --text, --camp, --region and their variants: the other views (see USAGE). Interactive runs get a fresh
     * seed. Bad arguments print what is wrong and the usage, and exit with code 2.
     */
    public static void main(String[] args) throws Exception {
        String opt = args.length > 0 ? args[0] : "";
        if (opt.equals("--help") || opt.equals("-h")) { System.out.println(USAGE); return; }
        String bad = problem(args);
        if (bad != null) {
            System.err.println("meatbox: " + bad + "\n" + USAGE);
            System.exit(2);
        }
        boolean window = opt.isEmpty() || opt.equals("--map") || opt.equals("--camp");
        // Windows get a fresh world each time; "| 1" keeps it non-zero. Everything else repeats the same one.
        World w = newWorld(window ? (System.nanoTime() * FIXED_SEED) | 1 : FIXED_SEED);
        Sim sim = new Sim(w);
        int given = args.length > 1 ? Integer.parseInt(args[1]) : -1;
        switch (opt) {
            case "--headless" -> Headless.run(w, sim, given < 0 ? 300 : given);
            case "--text" -> TextMode.run(w, sim, given < 0 ? 20 : given, System.out);
            case "--region" -> meatbox.ui.RegionView.printText(w, sim, Math.max(0, given), System.out);
            case "--camp-text" -> meatbox.ui.ascii.CampView.printAnsi(w, sim, given < 0 ? 20 : given, System.out);
            case "--snapshot" -> Screen.snapshot(w, sim, given * 365, "snapshot.png");
            case "--camp-snapshot" -> meatbox.ui.ascii.CampView.snapshot(w, sim, given, args.length > 2 ? args[2] : "camp.png");
            case "--region-snapshot" -> meatbox.ui.RegionView.snapshot(w, sim, given, args.length > 2 ? args[2] : "region.png");
            case "--map" -> Screen.open(w, sim);
            case "--camp" -> meatbox.ui.ascii.CampView.open(w, sim);
            default -> Browser.open(w, sim);
        }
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
