package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.society.Society;
import meatbox.ui.Browser;
import meatbox.ui.Journal;
import meatbox.ui.MindLog;
import meatbox.ui.Screen;
import meatbox.ui.ascii.CampView;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  FAULTS TEST  -  the faults found by stress testing stay fixed
 * =============================================================================
 *  1. Every goal a person can have has its words in the journal and the mind log.
 *  2. Yearly work that hangs on a monthly day is done once in every year.
 *  3. Captives are counted out of their band once; a full world turns no one into thin air.
 *  4. A full table of bands is left alone by a band that wants to split.
 *  5. In a big town slaves and bonded debtors still count toward new laws.
 *  6. Nobody who joins us with children had them before 15.
 *  7. A child ill on lesson day does not overflow the play counter.
 *  8. Bad arguments are refused with a reason; good ones are not.
 *  9. The windows take every key and draw, with people, at the people cap and with everyone dead.
 * 10. Worlds from five ages run through the window's day step with their sums and links intact.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class FaultsTest {
    static int fails = 0;

    /** Prints one result and counts a failure. */
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok: " : "  FAIL: ") + what);
        if (!ok) fails++;
    }

    /** Calls a method of the sim that other packages cannot see. */
    static Object call(String cls, String name, Object... args) throws Exception {
        for (Method m : Class.forName("meatbox." + cls).getDeclaredMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            m.setAccessible(true);
            try { return m.invoke(null, args); }
            catch (InvocationTargetException e) { throw e.getCause() instanceof Exception x ? x : e; }
        }
        throw new NoSuchMethodException(cls + "." + name);
    }

    public static void main(String[] args) throws Exception {
        words();
        yearly();
        captives();
        bandTable();
        laws();
        mothers();
        play();
        arguments();
        windows();
        ages();
        System.out.println(fails == 0 ? "FAULTS TEST PASSED" : "FAULTS TEST FAILED: " + fails);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** 1. */
    static void words() throws Exception {
        World w = Main.newWorld(5);
        Browser b = new Browser(w, new Sim(w));
        b.step();
        Journal.Life l = null;
        for (int p = 0; p < w.popHi && l == null; p++) l = b.journal.life[p];
        boolean ok = GOAL_NAME.length == NGOALS;
        try {
            Arrays.fill(l.goalDays, 1);
            var make = meatbox.ui.Thoughts.class.getDeclaredConstructor(Journal.class);
            make.setAccessible(true);
            make.newInstance(b.journal).monthSummary(l);
            l.logN = NGOALS;
            l.logDay = NGOALS - 1;
            for (int g = 0; g < NGOALS; g++) l.log[g] = MindLog.pack(g, 0, 0, 0, 0);
            MindLog.format(w, -1, l, NGOALS);
        } catch (ArrayIndexOutOfBoundsException e) { ok = false; }
        check(ok, "all " + NGOALS + " goals have words in the journal and the mind log");
    }

    /** 2. */
    static void yearly() {
        World w = Main.newWorld(5);
        int years = 0, drifts = 0;
        for (int y = 1; y <= 12; y++) {
            w.usLoss = 1;
            for (int d = 0; d < 365; d++) { w.day = y * 365 + d; if (d % 365 < 31) Society.day(w); }
            if (w.usLoss == 0) years++;
        }
        check(years == 12, "society's yearly work was done in " + years + " of 12 years");
        // a band of 6 forgets what it cannot keep up, every year
        World v = Main.newWorld(5);
        for (int y = 1; y <= 12; y++) {
            Arrays.fill(v.bandKnow, true);
            v.bandPop[0] = 6;
            for (int d = 0; d < 31; d++) { v.day = y * 365 + d; if (v.day % 30 == 17) try { call("knowledge.Teach", "bands", v, v.knowRng); } catch (Exception e) { throw new RuntimeException(e); } }
            int known = 0;
            for (int t = 0; t < meatbox.knowledge.Know.N; t++) if (v.bandKnow[t]) known++;
            if (known < meatbox.knowledge.Know.N) drifts++;
        }
        check(drifts == 12, "small bands forgot skills in " + drifts + " of 12 years");
    }

    /** 3. */
    static void captives() throws Exception {
        World w = Main.newWorld(7);
        w.bandPop[1] = 50;
        int before = w.popCount;
        call("society.War", "takeCaptives", w, 1, 8, w.socRng);
        check(w.popCount == before + 8 && w.bandPop[1] == 50, "8 captives came and their band was not charged twice (" + w.bandPop[1] + " of 50 left)");
        fill(w);
        w.bandPop[1] = 50;
        call("society.War", "takeCaptives", w, 1, 8, w.socRng);
        check(w.bandPop[1] == 58, "no room for captives: they stay with their band");
        int h = w.history.size();
        call("society.Neighbours", "refugees", w, 1, 8);
        check(w.history.size() == h, "no room for refugees: none are said to have come");
    }

    /** Fills the world with newcomers up to the people cap. */
    static void fill(World w) throws Exception {
        for (int i = 0; w.popCount < MAX_POP; i++) {
            w.bandPop[0] = 100;
            if ((int) call("society.Neighbours", "newcomer", w, 0, i & 1, 1 + i * 7 % 60, null) == NOBODY) break;
        }
    }

    /** 4. */
    static void bandTable() throws Exception {
        World w = Main.newWorld(9);
        w.nBands = MAX_BANDS;
        w.bandFam[0] = 3;
        w.bandFam[MAX_BANDS - 1] = 5;
        w.bandPop[0] = 300;
        call("society.Bands", "splitBand", w, 0, w.socRng);
        check(w.bandFam[MAX_BANDS - 1] == 5 && w.bandPop[0] == 300, "a full table of bands: nobody splits, nothing is overwritten");
    }

    /** 5. */
    static void laws() {
        World w = Main.newWorld(5);
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) w.station[p] = Society.ST_SLAVE;
        int real = w.popCount;
        w.popCount = 2000;
        meatbox.law.Laws.measure(w);
        w.popCount = real;
        check(w.lawNeed[meatbox.law.Laws.FREEDOM] > 0, real + " slaves in a town of 2,000 are felt as a wrong (" + w.lawNeed[meatbox.law.Laws.FREEDOM] + ")");
    }

    /** 6. */
    static void mothers() throws Exception {
        int kids = 0, young = 0;
        for (int s = 1; s <= 4; s++) {
            World w = Main.newWorld(s);
            for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.popCount > 5) w.kill(p);
            for (int i = 0; i < 600 && w.popCount < FUSE_POP; i++) {
                for (int b = 0; b < NEIGHBOURS; b++) w.bandPop[b] = BAND_MAX;
                call("society.Neighbours", "fuse", w);
            }
            for (int p = 0; p < w.popHi; p++) {
                int m = w.livingMother(p);
                if (!w.alive[p] || m == NOBODY || w.origin[p] == 0) continue;
                kids++;
                int f = w.livingFather(p);
                if (w.age[m] - w.age[p] < 15 * 365 || f != NOBODY && w.age[f] - w.age[p] < 15 * 365) young++;
            }
        }
        check(kids > 5 && young == 0, kids + " children joined with their parents, " + young + " born before both were 15");
    }

    /** 7. */
    static void play() {
        if (meatbox.play.Play.OFF) return;
        World w = Main.newWorld(5);
        int c = 0;
        while (!w.alive[c]) c++;
        w.age[c] = 6 * 365;
        for (int d = 0; d < 90; d++) meatbox.play.Play.today(w, c, G_IDLE);
        check(w.playTime[c] > 0, "90 days of play without a lesson still count as play (" + w.playTime[c] + ")");
    }

    /** 8. */
    static void arguments() {
        String[][] good = {{}, {"--headless"}, {"--headless", "0"}, {"--text", "5"}, {"--region"}, {"--camp-text"}, {"--map"}, {"--camp"},
                {"--snapshot", "1"}, {"--camp-snapshot", "1"}, {"--region-snapshot", "1", "x.png"}};
        String[][] bad = {{"--headles"}, {"30"}, {"--headless", "abc"}, {"--headless", "-1"}, {"--headless", "99999999999"}, {"--headless", "5", "6"},
                {"--headless", ""}, {"--snapshot"}, {"--camp-snapshot"}, {"--region-snapshot"}, {"--map", "5"}, {"--text", "2000000000"},
                {"--camp-snapshot", "1", "no/such/folder/x.png"}};
        int wrong = 0;
        for (String[] a : good) if (Main.problem(a) != null) { wrong++; System.out.println("    refused: " + Arrays.toString(a) + " " + Main.problem(a)); }
        for (String[] a : bad) if (Main.problem(a) == null) { wrong++; System.out.println("    let through: " + Arrays.toString(a)); }
        check(wrong == 0, good.length + " good command lines taken, " + bad.length + " bad ones refused");
    }

    /** 9. */
    static void windows() throws Exception {
        for (int kind = 0; kind < 3; kind++) {
            World w = Main.newWorld(11 + kind);
            Sim sim = new Sim(w);
            sim.day();
            if (kind == 1) fill(w);
            if (kind == 2) for (int p = 0; p < w.popHi; p++) if (w.alive[p]) w.kill(p);
            String error = "";
            try { useAll(w, sim); } catch (RuntimeException e) { error = ": " + e + " at " + Arrays.toString(Arrays.copyOf(e.getStackTrace(), 3)); }
            check(error.isEmpty(), "the windows, every key and tab, with " + w.popCount + " people" + error);
        }
        World w = Main.newWorld(3);
        check(!new Screen(w, new Sim(w)).getFocusTraversalKeysEnabled() && !new CampView(w, new Sim(w)).getFocusTraversalKeysEnabled(), "Tab reaches the map windows");
    }

    /** Presses keys, picks rows and draws in all three windows (no screen needed). */
    static void useAll(World w, Sim sim) {
        int[] keys = {KeyEvent.VK_TAB, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_ENTER, KeyEvent.VK_F1};
        String chars = "np  ++++++------tnpmwasd\nmctcnx";
        Screen s = new Screen(w, sim);
        CampView v = new CampView(w, sim);
        s.build();
        v.refresh();
        for (int k : keys) for (boolean shift : new boolean[] {false, true}) { press(s, k, KeyEvent.CHAR_UNDEFINED, shift); press(v, k, KeyEvent.CHAR_UNDEFINED, shift); }
        for (char c : chars.toCharArray()) { press(s, 0, c, false); press(v, c == '\n' ? KeyEvent.VK_ENTER : 0, c, false); draw(v); }
        for (int i = 0; i < 40; i++) press(v, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED, true);    // far past the edge of the map
        for (int i = 0; i < 40; i++) press(v, KeyEvent.VK_RIGHT, KeyEvent.CHAR_UNDEFINED, true);
        draw(s);
        draw(v);
        s.frame();
        v.frame();
        Browser b = new Browser(w, sim);
        b.build();
        for (int d = 0; d < 3; d++) b.step();
        b.refresh();
        for (int i = 0; i < b.placeModel.size(); i++) {
            b.placeList.setSelectedIndex(i);
            if (!b.peopleModel.isEmpty()) b.peopleList.setSelectedIndex(b.peopleModel.size() - 1);
            for (int t = 0; t < b.tabs.getTabCount(); t++) b.tabs.setSelectedIndex(t);
        }
    }

    /** One key pressed in a window's panel. */
    static void press(Component c, int code, char ch, boolean shift) {
        KeyEvent e = new KeyEvent(c, KeyEvent.KEY_PRESSED, 0, shift ? KeyEvent.SHIFT_DOWN_MASK : 0, code, ch);
        for (var l : c.getKeyListeners()) l.keyPressed(e);
    }

    /** Draws a panel into a picture. */
    static void draw(Container c) {
        c.setSize(c.getPreferredSize());
        var img = new java.awt.image.BufferedImage(c.getWidth(), c.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        c.paint(g);
        g.dispose();
    }

    /** 10. */
    static void ages() {
        int[] start = {-9_000, 1_200, 1_750, 1_960, 2_100};
        for (int i = 0; i < start.length; i++) {
            World w = Main.newWorld(21 + i);
            meatbox.build.Research.start(w, start[i]);
            Browser b = new Browser(w, new Sim(w));
            String wrong = "";
            try {
                for (int d = 1; d <= 6 * 365 && wrong.isEmpty(); d++) {
                    b.step();
                    if (d % 10 == 0) wrong = broken(w);
                    if (d % 365 == 0) wrong += unreadable(b, w);
                }
            } catch (RuntimeException e) { wrong = e + " at " + Arrays.toString(Arrays.copyOf(e.getStackTrace(), 3)); }
            check(wrong.isEmpty(), "six years from " + start[i] + ", seen through the window" + (wrong.isEmpty() ? "" : ": " + wrong));
        }
    }

    /** The first thing wrong with the world's sums and links, or "". */
    static String broken(World w) {
        int n = 0;
        long larders = 0;
        int[] occ = new int[w.bHi];
        for (int p = 0; p < w.popHi; p++) {
            larders += w.larder[p];
            if (w.larder[p] < 0) return "a larder below nothing, day " + w.day;
            if (!w.alive[p]) continue;
            n++;
            if (w.home[p] != NOBODY) { if (w.bType[w.home[p]] < 0) return "someone lives in a building that is gone, day " + w.day; occ[w.home[p]]++; }
            int j = w.job[p];
            if (j != NOBODY && (w.bType[j] < 0 || w.bWorker[j] != p)) return "someone works where they do not, day " + w.day;
            if (!meatbox.household.Hearths.OFF && !w.alive[w.hearth[p]]) return "someone eats at a dead person's hearth, day " + w.day;
        }
        if (n != w.popCount) return "people " + n + " but counted " + w.popCount + ", day " + w.day;
        if (w.food < 0 || w.wood < 0 || w.water < 0) return "a store below nothing, day " + w.day;
        if (!meatbox.household.Hearths.OFF && (larders != w.larderSum || larders > w.food)) return "the larders do not add up, day " + w.day;
        for (int b = 0; b < w.bHi; b++) if (w.bType[b] >= 0 && occ[b] != w.bOcc[b]) return "a house's head count is wrong, day " + w.day;
        for (int b = 0; b < w.nBands; b++) if (w.bandPop[b] < 0 || !w.bandAlive[b] && w.bandPop[b] != 0) return "a band's head count is wrong, day " + w.day;
        return "";
    }

    /** What reads badly on the pages of the window, or "". */
    static String unreadable(Browser b, World w) {
        StringBuilder sb = new StringBuilder(b.headline());
        for (int pl = 0; pl < meatbox.land.Places.N; pl++) sb.append(b.placeSummary(pl));
        sb.append(b.movedSummary()).append(meatbox.society.Report.text(w, 100));
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && b.journal.life[p] != null)
                sb.append(meatbox.ui.HealthText.of(w, b.journal, p)).append(Journal.format(b.journal.life[p])).append(MindLog.format(w, p, b.journal.life[p], 30));
        for (String s : new String[] {"null", "NaN", "Infinity", "-2147483648"}) if (sb.indexOf(s) >= 0) return "a page says " + s + ", day " + w.day;
        return "";
    }
}
