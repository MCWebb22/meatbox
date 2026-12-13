package meatbox.ui.ascii;

import meatbox.tech.Animals;
import meatbox.tech.Animals.Animal;
import meatbox.tech.Materials;
import meatbox.tech.Structures;
import meatbox.tech.Structures.Structure;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * =============================================================================
 *  GLYPHS  -  every kind of thing the ASCII map can draw: its character and colour.
 * =============================================================================
 *  One entry per KIND (short grass, mature tree, stone wall, hearth, woman,
 *  red deer...). A kind is a character, a colour, a name for the on-screen key
 *  and a group (ground, plants, water, buildings, people, wild animals, kept
 *  animals, stores). The map holds kind numbers; the window and the terminal
 *  print use the table to draw them.
 *
 *  THE RULES (checked when a kind is added, and again by GlyphTest):
 *    1. No two kinds share BOTH character and colour.
 *    2. Two kinds that share a character must have clearly different colours
 *       (CIE76 colour distance at least MIN_DELTA_E).
 *    3. Every colour must stand out on the black background
 *       (WCAG contrast ratio at least MIN_CONTRAST).
 *    4. Characters come from the old IBM PC set (code page 437), which every
 *       font that ships with Windows, macOS and Linux can draw.
 *
 *  ADDING A KIND (other threads: terrain, war, genetics...):
 *      public static final int K_TRENCH = add("trench", "Trench", '\u2592', 0x8C6E50, G_BUILDING);
 *  or let the table pick a free letter and colour:
 *      auto("soldier_x", "Soldier", G_PEOPLE, "Ss", PEOPLE_COLOURS);
 *  add() throws at start-up if a rule is broken, so a clash shows at once.
 *  Then regenerate the key:  java -cp out meatbox.ui.ascii.Glyphs > docs/glyphs.md
 *  Characters are written as Java unicode escapes so the source stays plain
 *  ASCII (javac on Windows reads source as cp1252); docs/glyphs.md shows them.
 *
 *  Catalogue kinds are made automatically: a wall colour for each building
 *  material, a sign letter for every workplace, store and public building
 *  (tech/Structures), and a letter for every animal (tech/Animals): capitals
 *  for 100 kg and up, earthy colours for wild animals, bright ones for kept.
 */
public final class Glyphs {
    private Glyphs() {}

    public static final Color BG = new Color(10, 10, 12);
    public static final double MIN_CONTRAST = 4.0, MIN_DELTA_E = 30;

    // ---- groups, in the order the key lists them ----------------------------------------
    public static final int G_PEOPLE = 0, G_KEPT = 1, G_WILD = 2, G_BUILDING = 3, G_SIGN = 4, G_STORE = 5,
                            G_WATER = 6, G_PLANT = 7, G_GROUND = 8, NGROUP = 9;
    public static final String[] GROUP_NAME = {"People", "Kept animals", "Wild animals", "Buildings",
        "Workplaces and public buildings", "Stores and goods", "Water", "Plants", "Ground"};

    public static final class Kind {
        public final int id, group;
        public final String key, name;
        public final char ch;
        public final Color color;
        Kind(int id, String key, String name, char ch, Color color, int group) {
            this.id = id; this.key = key; this.name = name; this.ch = ch; this.color = color; this.group = group;
        }
        /** The colour as "#RRGGBB". */
        public String hex() { return String.format("#%06X", color.getRGB() & 0xFFFFFF); }
        @Override public String toString() { return ch + " " + name; }
    }

    public static final List<Kind> ALL = new ArrayList<>();
    static final Map<String, Kind> BY_KEY = new HashMap<>();

    /** Add a kind with a fixed character and colour. Returns its id. Throws if it breaks a rule. */
    public static int add(String key, String name, char ch, int rgb, int group) {
        String why = clash(ch, rgb);
        if (why != null) throw new IllegalStateException("glyph for " + key + ": " + why);
        if (BY_KEY.containsKey(key)) throw new IllegalStateException("glyph kind twice: " + key);
        Kind k = new Kind(ALL.size(), key, name, ch, new Color(rgb), group);
        ALL.add(k);
        BY_KEY.put(key, k);
        return k.id;
    }

    /** Add a kind with the first free (character, colour) pair: characters in order, then colours. */
    public static int auto(String key, String name, int group, String chars, int[] colours) {
        for (int i = 0; i < chars.length(); i++)
            for (int c : colours)
                if (clash(chars.charAt(i), c) == null) return add(key, name, chars.charAt(i), c, group);
        throw new IllegalStateException("no free glyph for " + key + " in \"" + chars + "\"");
    }

    /** Why (ch, rgb) can't be used, or null if it can. */
    public static String clash(char ch, int rgb) {
        if (!Cp437.has(ch)) return "'" + ch + "' is not in code page 437";
        Color c = new Color(rgb);
        double ct = contrast(c, BG);
        if (ct < MIN_CONTRAST) return String.format("too dark on the background (contrast %.1f)", ct);
        for (Kind k : ALL) {
            if (k.ch != ch) continue;
            if ((k.color.getRGB() & 0xFFFFFF) == (rgb & 0xFFFFFF)) return "same character and colour as " + k.key;
            double d = deltaE(k.color, c);
            if (d < MIN_DELTA_E) return String.format("colour too close to %s (%.0f)", k.key, d);
        }
        return null;
    }

    /** The glyph kind with this id. */
    public static Kind get(int id) { return ALL.get(id); }
    /** The glyph kind with this key; fails loudly if there is none. */
    public static Kind get(String key) {
        Kind k = BY_KEY.get(key);
        if (k == null) throw new IllegalArgumentException("no glyph kind " + key);
        return k;
    }
    /** How many glyph kinds there are. */
    public static int count() { return ALL.size(); }

    // =====================================================================================
    //  THE FIXED KINDS
    // =====================================================================================
    // ground
    public static final int K_EARTH    = add("earth",       "Bare earth, trodden path",   '.', 0xB4966E, G_GROUND);
    public static final int K_GRASS    = add("grass",       "Short grass",                ',', 0x46B946, G_GROUND);
    public static final int K_TALL     = add("tall_grass",  "Tall grass and herbs",       '"', 0xAACD46, G_GROUND);
    public static final int K_LITTER   = add("litter",      "Forest floor, leaf litter",  '`', 0x9A9A50, G_GROUND);
    public static final int K_ROCK     = add("rock",        "Boulder",                    '\u2022', 0xA5A5AF, G_GROUND);
    public static final int K_TILLED   = add("tilled",      "Tilled soil, furrows",       '=', 0x8C7350, G_GROUND);
    // plants
    public static final int K_SEEDLING = add("seedling",    "Tree seedling",              '\u207F', 0x8CE68C, G_PLANT);
    public static final int K_SAPLING  = add("sapling",     "Sapling",                    '\u03C4', 0x5ADC5A, G_PLANT);
    public static final int K_YOUNG    = add("young_tree",  "Young tree",                 '\u2660', 0x37BE37, G_PLANT);
    public static final int K_TREE     = add("tree",        "Mature tree",                '\u2663', 0x23D25A, G_PLANT);
    public static final int K_FRUIT    = add("fruit_tree",  "Orchard tree",               '\u2663', 0xFF9673, G_PLANT);
    public static final int K_STUMP    = add("stump",       "Tree stump",                 '\u2229', 0xC88C50, G_PLANT);
    public static final int K_CROP     = add("crop",        "Growing crop",               '\u221A', 0x9BE141, G_PLANT);
    public static final int K_RIPE     = add("ripe_crop",   "Ripe crop",                  '\u221A', 0xFFD232, G_PLANT);
    public static final int K_REEDS    = add("reeds",       "Reeds",                      '\u00A5', 0x82BE8C, G_PLANT);
    // water
    public static final int K_SHALLOW  = add("shallow",     "Shallow water",              '~', 0x5AB9FF, G_WATER);
    public static final int K_DEEP     = add("deep",        "Deep water",                 '\u2248', 0x5A82FF, G_WATER);
    // buildings
    public static final int K_FLOOR    = add("floor",       "Floor",                      '\u00B7', 0x968C82, G_BUILDING);
    public static final int K_DOOR     = add("door",        "Doorway",                    '+', 0xF0AA55, G_BUILDING);
    public static final int K_HEARTH   = add("hearth",      "Hearth, burning",            '\u263C', 0xFF8C1E, G_BUILDING);
    public static final int K_COLD     = add("cold_hearth", "Hearth, cold",               '\u263C', 0x8C8C96, G_BUILDING);
    public static final int K_WELL     = add("well",        "Well",                       '\u03A9', 0x64C8FF, G_BUILDING);
    public static final int K_CISTERN  = add("cistern",     "Cistern",                    '\u0398', 0x3CDCC8, G_BUILDING);
    public static final int K_SITE     = add("site",        "Building going up",          '\u2591', 0xDCC83C, G_BUILDING);
    public static final int K_RUIN     = add("ruin",        "Wall falling down",          '\u2592', 0xAA9682, G_BUILDING);
    public static final int K_FENCE    = add("fence",       "Fence, animal pen",          '\u2500', 0xD2AA78, G_BUILDING);
    public static final int K_FENCE_V  = add("fence_post",  "Fence, animal pen (side)",   '\u2502', 0xD2AA78, G_BUILDING);
    public static final int K_YARD     = add("yard",        "Open work yard",             '\u2591', 0x8C826E, G_BUILDING);
    // people (colour = age and sex; elders get the filled face; red = hurt or sick)
    public static final int K_MAN      = add("man",         "Man",                        '\u263A', 0x32AAFF, G_PEOPLE);
    public static final int K_WOMAN    = add("woman",       "Woman",                      '\u263A', 0xFF50BE, G_PEOPLE);
    public static final int K_BOY      = add("boy",         "Boy (under 16)",             '\u263A', 0xC8F5FF, G_PEOPLE);
    public static final int K_GIRL     = add("girl",        "Girl (under 16)",            '\u263A', 0xFFCDF0, G_PEOPLE);
    public static final int K_OLD_MAN  = add("old_man",     "Old man (60 and over)",      '\u263B', 0x32AAFF, G_PEOPLE);
    public static final int K_OLD_WOMAN= add("old_woman",   "Old woman (60 and over)",    '\u263B', 0xFF50BE, G_PEOPLE);
    public static final int K_SICK     = add("sick",        "Person hurt or sick",        '\u263A', 0xFF3C3C, G_PEOPLE);
    public static final int K_OLD_SICK = add("old_sick",    "Old person hurt or sick",    '\u263B', 0xFF3C3C, G_PEOPLE);
    // stores and goods
    public static final int K_FOOD     = add("food",        "Food store",                 '%', 0xFF8C78, G_STORE);
    public static final int K_VESSEL   = add("vessel",      "Water vessel",               '\u00F6', 0xE6823C, G_STORE);
    public static final int K_AXE      = add("axe",         "Axes",                       '/', 0xC8C8E1, G_STORE);
    public static final int K_DIGGER   = add("digger",      "Digging and reaping tools",  '\u2310', 0xD2B482, G_STORE);
    public static final int K_WEAPON   = add("weapon",      "Hunting gear",               ')', 0xE6E6E6, G_STORE);
    public static final int K_CLOTHES  = add("clothes",     "Clothes",                    '(', 0xC8A0FF, G_STORE);
    public static final int K_GOODS    = add("goods",       "Trade goods",                '\u2666', 0xFFD700, G_STORE);

    /** The kit classes of tech/Items, in K_ order (axes, vessels, diggers, hunting gear, clothes). */
    public static final int[] KIT_KIND = {K_AXE, K_VESSEL, K_DIGGER, K_WEAPON, K_CLOTHES};

    // ---- materials: a stockpile glyph and a wall colour for each --------------------------
    public static final int[] MAT_RGB = {
        0xB4783C,   // wood
        0xA0A0AA,   // stone
        0xE6DC64,   // fibre (thatch, brush)
        0xFFAAB4,   // hide
        0xFAF5E6,   // bone
        0xF0553C,   // clay, mudbrick, brick
        0x78A0FF};  // ore (metal)
    public static final char[] PILE_CH = {'\u2261', '\u25A0', '\u00A7', '\u00B6', '\u00AC', '\u25A0', '*'};
    public static final int[] PILE = new int[Materials.NSIM], WALL = new int[Materials.NSIM];
    static {
        String[] nice = {"Wood", "Stone", "Fibre", "Hide", "Bone", "Clay", "Ore"};
        for (int m = 0; m < Materials.NSIM; m++) {
            PILE[m] = add("pile_" + Materials.SIM[m], nice[m] + " stockpile", PILE_CH[m], MAT_RGB[m], G_STORE);
            WALL[m] = add("wall_" + Materials.SIM[m], nice[m] + " wall", '#', MAT_RGB[m], G_BUILDING);
        }
    }

    // ---- a sign letter for every building that isn't a home -----------------------------
    /** Colours tried, in order, for workplace signs. */
    public static final int[] SIGN_COLOURS = {0xFFFF5A, 0x78FFFF, 0xFF78FF, 0xB4FF78, 0xFFFFFF, 0xFF9632,
        0xAAAAFF, 0xFF8282, 0x64FFB4, 0xFFD2A0};
    /** SIGN[structure id] = kind of its sign, or -1 for homes. */
    public static final int[] SIGN = new int[Structures.ALL.size()];
    static {
        for (Structure s : Structures.ALL) {
            SIGN[s.id] = -1;
            if (s.kind == Structures.HOME || s.key.equals("well") || s.key.equals("cistern")) continue;
            SIGN[s.id] = auto("sign_" + s.key, s.name, G_SIGN, letters(s.name, true), SIGN_COLOURS);
        }
    }

    // ---- a letter for every animal -------------------------------------------------------
    /** Earthy colours for wild animals. */
    public static final int[] WILD_COLOURS = {0xD2AA6E, 0xBE8C5A, 0xAAAA96, 0xD27855, 0xA0BE6E, 0xE6D2A5,
        0xC8A0A0, 0x8CB4AA, 0xB4B4B4, 0xC8BE82, 0xE1AA8C};
    /** Bright colours for kept animals. */
    public static final int[] KEPT_COLOURS = {0xFFFFFF, 0xFFFF6E, 0xFFB4B4, 0xB4B4FF, 0x6EFFA0, 0xFFDC96,
        0xDCA0FF, 0x96FFFF};
    /** WILD_K[animal id] / KEPT_K[animal id] = its kind as a wild or a kept animal, -1 if it is never one. */
    public static final int[] WILD_K = new int[Animals.ALL.size()], KEPT_K = new int[Animals.ALL.size()];
    static {
        for (Animal a : Animals.ALL) {
            WILD_K[a.id] = KEPT_K[a.id] = -1;
            boolean big = a.kg >= 100;
            String ls = letters(a.one, false);
            ls = big ? ls.toUpperCase() + ls.toLowerCase() : ls.toLowerCase() + ls.toUpperCase();
            if (a.wild() || a.withPeople > 0)
                WILD_K[a.id] = auto("wild_" + slug(a.one), cap(a.one) + (a.withPeople > 0 ? " (lives with people)" : ""),
                                    G_WILD, ls, WILD_COLOURS);
            if (a.domYear != Animals.STILL)
                KEPT_K[a.id] = auto("kept_" + slug(a.one), cap(a.one) + " (kept)", G_KEPT, ls, KEPT_COLOURS);
        }
    }

    /** The letters of a name, most telling first: word initials (last word first), then the rest, then a-z. */
    static String letters(String name, boolean upper) {
        StringBuilder sb = new StringBuilder();
        String[] words = name.replaceAll("[^A-Za-z ]", " ").trim().split("\\s+");
        for (int i = words.length - 1; i >= 0; i--) if (!words[i].isEmpty()) addLetter(sb, words[i].charAt(0));
        for (String wd : words) for (char c : wd.toCharArray()) addLetter(sb, c);
        for (char c = 'a'; c <= 'z'; c++) addLetter(sb, c);
        String s = sb.toString();
        return upper ? s.toUpperCase() + s.toLowerCase() : s;
    }
    /** Adds letter c (lower-cased) to sb if it is a-z and not there yet. */
    static void addLetter(StringBuilder sb, char c) {
        c = Character.toLowerCase(c);
        if (c >= 'a' && c <= 'z' && sb.indexOf(String.valueOf(c)) < 0) sb.append(c);
    }
    /** A name as a key: lower case, runs of other characters as "_". */
    static String slug(String s) { return s.toLowerCase().replaceAll("[^a-z]+", "_"); }
    /** s with a capital first letter. */
    static String cap(String s) { return Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    // =====================================================================================
    //  COLOUR MATHS
    // =====================================================================================
    /** WCAG contrast ratio, 1 (none) .. 21 (black on white). */
    public static double contrast(Color a, Color b) {
        double la = lum(a), lb = lum(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }
    /** Relative luminance of c (sRGB). */
    static double lum(Color c) { return 0.2126 * lin(c.getRed()) + 0.7152 * lin(c.getGreen()) + 0.0722 * lin(c.getBlue()); }
    /** An sRGB channel 0..255 as linear light 0..1. */
    static double lin(int v) { double s = v / 255.0; return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4); }

    /** CIE76 colour distance in L*a*b*: about 2 is just noticeable, 20+ is plainly different. */
    public static double deltaE(Color a, Color b) {
        double[] p = lab(a), q = lab(b);
        return Math.sqrt(sq(p[0] - q[0]) + sq(p[1] - q[1]) + sq(p[2] - q[2]));
    }
    /** v squared. */
    static double sq(double v) { return v * v; }
    /** c in CIE L*a*b* (D65 white). */
    static double[] lab(Color c) {
        double r = lin(c.getRed()), g = lin(c.getGreen()), b = lin(c.getBlue());
        double x = (0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.95047;
        double y = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        double z = (0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.08883;
        double fx = f(x), fy = f(y), fz = f(z);
        return new double[]{116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)};
    }
    /** The L*a*b* helper function. */
    static double f(double t) { return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116.0; }

    // =====================================================================================
    //  THE KEY AS A DOCUMENT:  java -cp out meatbox.ui.ascii.Glyphs > docs/glyphs.md
    // =====================================================================================
    public static void main(String[] args) {
        java.io.PrintStream out = new java.io.PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, java.nio.charset.StandardCharsets.UTF_8);
        out.print(markdown());
        out.flush();
    }

    /** The map key as Markdown: every glyph kind, its character, colour and meaning. */
    public static String markdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("# ASCII map key\n\n");
        sb.append("Every kind of thing the camp map (`--camp`) can draw. Made by `java -cp out meatbox.ui.ascii.Glyphs > docs/glyphs.md`;\n");
        sb.append("the glyph test fails if this file is out of date. No two kinds share both character and colour;\n");
        sb.append("see `src/meatbox/ui/ascii/Glyphs.java` for the rules and how to add a kind.\n\n");
        sb.append(count()).append(" kinds.\n");
        for (int g = 0; g < NGROUP; g++) {
            sb.append("\n## ").append(GROUP_NAME[g]).append("\n\n| Char | Colour | What |\n|---|---|---|\n");
            for (Kind k : ALL)
                if (k.group == g) sb.append("| ").append(k.ch == '`' ? "`` ` ``" : "`" + k.ch + "`").append(" | ").append(k.hex()).append(" | ").append(k.name).append(" |\n");
        }
        return sb.toString();
    }
}
