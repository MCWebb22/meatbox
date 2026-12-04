package meatbox;

import meatbox.core.Config;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.ui.ascii.CampMap;
import meatbox.ui.ascii.CampView;
import meatbox.ui.ascii.Cp437;
import meatbox.ui.ascii.Glyphs;
import meatbox.ui.ascii.Glyphs.Kind;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * =============================================================================
 *  GLYPH TEST  -  the ASCII camp map is clear, complete and only watches
 * =============================================================================
 *  1. Every kind in the key keeps the rules: no two share character AND
 *     colour, kinds sharing a character differ plainly in colour, every
 *     colour stands out on black, every character is in code page 437.
 *  2. docs/glyphs.md matches the table (regenerate it if this fails).
 *  3. Drawing the camp map every month for 40 years leaves the world exactly
 *     as it was without it.
 *  4. Every cell is a known kind; everything on screen is in the on-screen
 *     key; everyone on the tile (daytime) or at home there (evening) is drawn.
 *  5. Another part of the program can add its own kind and layer.
 *
 *  Run with  test.sh  /  test.bat. Exit 0 = pass.
 */
public final class GlyphTest {
    static int fails = 0;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        // ---- 1. the rules ----
        int n = Glyphs.count();
        for (int i = 0; i < n; i++) {
            Kind a = Glyphs.get(i);
            if (!Cp437.has(a.ch)) fail(a.key + " uses a character outside code page 437");
            double ct = Glyphs.contrast(a.color, Glyphs.BG);
            if (ct < Glyphs.MIN_CONTRAST) fail(String.format("%s too dark (contrast %.1f)", a.key, ct));
            for (int j = i + 1; j < n; j++) {
                Kind b = Glyphs.get(j);
                if (a.ch != b.ch) continue;
                if (a.color.equals(b.color)) fail(a.key + " and " + b.key + " share character and colour");
                double d = Glyphs.deltaE(a.color, b.color);
                if (d < Glyphs.MIN_DELTA_E) fail(String.format("%s and %s: same character, colours too close (%.0f)", a.key, b.key, d));
            }
        }
        System.out.println(n + " kinds checked");

        // ---- 2. the key document ----
        Path doc = Path.of("docs/glyphs.md");
        String want = Glyphs.markdown();
        if (!Files.exists(doc) || !Files.readString(doc, StandardCharsets.UTF_8).equals(want))
            fail("docs/glyphs.md is out of date: java -cp out meatbox.ui.ascii.Glyphs > docs/glyphs.md");

        // ---- 3. watch only ----
        int years = 40;
        World a = Main.newWorld(Main.FIXED_SEED);
        Sim sa = new Sim(a);
        for (int d = 0; d < years * 365; d++) sa.day();
        World b = Main.newWorld(Main.FIXED_SEED);
        Sim sb = new Sim(b);
        CampView v = new CampView(b, sb);
        for (int d = 0; d < years * 365; d++) {
            sb.day();
            if (d % 30 == 0) {
                v.map.evening = (d / 30) % 2 == 0;
                v.map.show(d % 90 == 0 ? Config.HOME_X + 1 : Config.HOME_X, Config.HOME_Y);
                v.map.rebuild();
                v.keyLines();
            }
        }
        long ha = JournalTest.hash(a), hb = JournalTest.hash(b);
        System.out.printf("without map: hash %x   with map: hash %x%n", ha, hb);
        if (ha != hb) fail("drawing the camp map changed the world");

        // ---- 4. complete ----
        v.map.show(Config.HOME_X, Config.HOME_Y);
        for (boolean evening : new boolean[]{false, true}) {
            v.map.evening = evening;
            v.map.rebuild();
            for (short k : v.map.kind) if (k < 0 || k >= Glyphs.count()) { fail("a cell holds an unknown kind " + k); break; }
            int drawn = 0, want4 = 0;
            for (int c : v.map.who) if (c >= 0) drawn++;
            for (int p = 0; p < b.popHi; p++) {
                if (!b.alive[p]) continue;
                if (!evening) { if ((b.x[p] & 0xFF) == Config.HOME_X && (b.y[p] & 0xFF) == Config.HOME_Y) want4++; }
                else if (b.home[p] == World.NOBODY || b.bType[b.home[p]] < 0
                         || (b.bX[b.home[p]] & 0xFF) == Config.HOME_X && (b.bY[b.home[p]] & 0xFF) == Config.HOME_Y) want4++;
            }
            System.out.printf("%s: %d people drawn on the camp tile, %d expected%n", evening ? "evening" : "daytime", drawn, want4);
            if (drawn != want4) fail("not everyone on the camp tile was drawn (" + (evening ? "evening" : "daytime") + ")");
            v.centre(CampMap.CX, CampMap.CY);
            int[] shown = v.visibleCounts();
            java.util.Set<Integer> inKey = new java.util.HashSet<>();
            for (int[] ln : v.keyLines()) if (ln[0] >= 0) inKey.add(ln[0]);
            for (int k = 0; k < shown.length; k++)
                if (shown[k] > 0 && !inKey.contains(k)) fail(Glyphs.get(k).key + " is on screen but not in the key");
            if (evening && drawn > 0 && shown[Glyphs.K_HEARTH] + shown[Glyphs.K_COLD] == 0) fail("no hearth by the camp fire");
        }

        // ---- 5. extension ----
        int kTest = Glyphs.add("test_marker", "Test marker", '!', 0xFF00FF, Glyphs.G_BUILDING);
        try { Glyphs.add("test_clash", "Clash", '!', 0xFF00FF, Glyphs.G_BUILDING); fail("a clashing kind was accepted"); }
        catch (IllegalStateException expected) { }
        CampMap.addLayer(99, "test", m -> m.set(CampMap.CX, CampMap.CY, kTest));
        v.map.rebuild();
        if (v.map.at(CampMap.CX, CampMap.CY) != kTest) fail("an added layer did not draw");

        System.out.println(fails == 0 ? "GLYPH TEST PASSED" : "GLYPH TEST FAILED (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    static void fail(String s) { System.out.println("  FAIL: " + s); fails++; }
}
