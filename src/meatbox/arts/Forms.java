package meatbox.arts;

import meatbox.tech.Techs;

/**
 * =============================================================================
 *  FORMS  -  the kinds of art, data only.
 * =============================================================================
 *  A PERFORMED form (song, tale, dance...) lives only in the memories of those
 *  who learned it, unless someone writes it down. A MADE form (carving, painting,
 *  book) is a thing: it lasts `life` years if it is looked after, and heavy ones
 *  are left behind when the camp moves.
 *
 *  tech = what must be known to make one; weight = how often it is chosen.
 *  Dates are the techs' own; singing, telling and dancing need none [src~ every
 *  known people has all three: Brown 1991].
 */
public final class Forms {
    private Forms() {}

    /** One kind of art. made: a thing, not a performance; carry: light enough to move with the camp. */
    public record Form(String name, String tech, int weight, boolean made, boolean carry, int life, String how) {
        /** Can this be made with what the band knows? */
        public boolean open(boolean[] known) { return tech.isEmpty() || known[Techs.get(tech).id]; }
    }

    public static final int SONG = 0, TALE = 1, DANCE = 2, TUNE = 3, CARVING = 4, PAINTING = 5, BEADS = 6;
    public static final Form[] ALL = {
        new Form("song", "", 30, false, true, 0, "sang"),
        new Form("tale", "", 34, false, true, 0, "told"),
        new Form("dance", "", 10, false, true, 0, "danced"),
        new Form("flute tune", "bone_tools", 8, false, true, 0, "played"),                                // Geissenkloesterle flutes, ~42,000 years old
        new Form("carving", "blades", 7, true, true, 300, "carved"),                                      // Hohle Fels ivories, ~40,000
        new Form("rock painting", "ochre", 5, true, false, 20_000, "painted"),                            // Chauvet, ~36,000
        new Form("beadwork", "needle", 6, true, true, 80, "sewed"),                                       // Sungir, ~34,000
        new Form("clay figure", "fired_clay", 5, true, true, 60, "shaped"),                               // Dolni Vestonice, ~29,000
        new Form("painted pot", "pottery", 5, true, true, 30, "painted"),
        new Form("wall painting", "plaster", 5, true, false, 200, "painted"),                             // Catalhoeyuek
        new Form("woven hanging", "weaving", 5, true, true, 100, "wove"),
        new Form("statue", "polished_axe", 3, true, false, 5_000, "cut"),
        new Form("bronze figure", "lost_wax", 3, true, true, 3_000, "cast"),
        new Form("epic", "writing", 4, false, true, 0, "recited"),                                        // Gilgamesh
        new Form("play", "alphabet", 6, false, true, 0, "staged"),                                        // Athens, 5th century BCE
        new Form("glass window", "glassblowing", 2, true, false, 800, "leaded"),
        new Form("printed book", "printing", 14, true, true, 400, "wrote"),
        new Form("photograph", "photography", 12, true, true, 150, "took"),
        new Form("radio play", "radio", 6, false, true, 0, "broadcast"),
        new Form("film", "television", 10, true, true, 100, "filmed"),
        new Form("computer game", "pc", 8, true, true, 40, "wrote"),
    };
    public static final int N = ALL.length;
}
