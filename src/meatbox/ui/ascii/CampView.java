package meatbox.ui.ascii;

import meatbox.core.Config;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.land.Climate;
import meatbox.land.Places;
import meatbox.tech.Structures;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;
import static meatbox.ui.ascii.Glyphs.*;

/**
 * =============================================================================
 *  CAMP VIEW  -  the Dwarf Fortress style window:  java -jar meatbox.jar --camp
 * =============================================================================
 *  Left: the camp map, one square cell per metre, every kind of thing in its
 *  own character and colour (Glyphs). Right: the KEY, listing every kind
 *  that is on screen right now, with how many. Bottom: the selected person,
 *  what is under the mouse, and the keys.
 *
 *  M switches to the WORLD view: the whole 64 x 24 tile map, one cell per
 *  500 m tile, in the same colours. Move the cursor and press Enter to look
 *  at that tile up close.
 *
 *  Keys:  arrows / WASD  scroll (Shift = 10 at a time)    C  back to the camp fire
 *         N / P / Tab    next / previous person (the view follows them)
 *         M  world view   Enter  zoom into the tile under the cursor
 *         T  daytime (where the sim has everyone) / evening (everyone at home)
 *         Space pause   + / - speed   Q / Esc quit
 *
 *  Like every window it only watches: the sim runs the same with it or without.
 *  `--camp-snapshot 30 file.png` draws one frame after 30 years to a PNG;
 *  `--camp-text 30` prints it to a colour terminal (24-bit ANSI).
 */
public final class CampView extends JPanel {
    public static final int VIEW_W = 72, VIEW_H = 42;          // map cells on screen
    public static final int CELL = 16;                         // pixels per cell
    public static final int KEY_W = 330, TOP = 26, BOTTOM = 3 * 18 + 10;

    public final World w;
    public final Sim sim;
    public final CampMap map;
    public int vx, vy;                                         // top-left map cell on screen
    public int sel = -1, speedIdx = 1;
    public boolean paused, worldMode;
    public int curX, curY;                                     // world-view cursor
    int mouseX = -1, mouseY = -1;
    Places places;

    final Font glyphFont, glyphBig, glyphBackup, textFont, boldFont;
    /** Glyphs most fonts draw small: drawn a size up so faces and hearths read at a glance. */
    static final String BIG = "\u263A\u263B\u263C\u2663\u2660\u03A9\u0398";

    /** The camp map window for world w. */
    public CampView(World w, Sim sim) {
        this.w = w;
        this.sim = sim;
        this.map = new CampMap(w);
        curX = w.homeX;
        curY = w.homeY;
        setBackground(BG);
        glyphFont = pickFont(Font.BOLD, 15);
        glyphBig = glyphFont.deriveFont(19f);
        glyphBackup = new Font(Font.DIALOG, Font.BOLD, 15);
        textFont = new Font(Font.MONOSPACED, Font.PLAIN, 13);
        boldFont = textFont.deriveFont(Font.BOLD);
        setPreferredSize(new Dimension(VIEW_W * CELL + KEY_W + 16, TOP + VIEW_H * CELL + BOTTOM));
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);               // or Tab never reaches key()
        addKeyListener(new KeyAdapter() { @Override public void keyPressed(KeyEvent e) { key(e); } });
        MouseAdapter ma = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) { mouseX = e.getX(); mouseY = e.getY(); repaint(); }
            @Override public void mouseClicked(MouseEvent e) { click(e.getX(), e.getY()); }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);
        centre(CampMap.CX, CampMap.CY);
    }

    /** A font that can draw every glyph in the table, if the system has one. */
    static Font pickFont(int style, int size) {
        String[] names = {"DejaVu Sans Mono", "Consolas", "Menlo", "Lucida Console", "Courier New", Font.MONOSPACED};
        for (String n : names) {
            Font f = new Font(n, style, size);
            if (!f.getFamily().equals(n) && !n.equals(Font.MONOSPACED)) continue;
            boolean all = true;
            for (Kind k : ALL) if (!f.canDisplay(k.ch)) { all = false; break; }
            if (all) return f;
        }
        return new Font(Font.MONOSPACED, style, size);
    }

    /** Opens the camp map window (on the Swing thread) and starts the clock. */
    public static void open(World w, Sim sim) {
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Meatbox - camp map");
            CampView v = new CampView(w, sim);
            v.pickSomeone();
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.add(v);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
            v.requestFocusInWindow();
            v.refresh();
            new Timer(FRAME_MS, e -> v.frame()).start();
        });
    }

    /** One tick of the clock: runs the days for the current speed (unless paused) and redraws. */
    public void frame() {
        if (!paused) for (int d = 0; d < SPEEDS[speedIdx]; d++) sim.day();
        refresh();
    }

    /** Rebuild the map (following the selected person to their tile) and repaint. */
    public void refresh() {
        if (sel >= 0 && !w.alive[sel]) sel = -1;
        if (sel < 0) pickSomeone();
        map.rebuild();
        repaint();
    }

    /** Scrolls the view so (x, y) is in the middle, kept on the map. */
    public void centre(int x, int y) {
        vx = Math.max(0, Math.min(CampMap.SIZE - VIEW_W, x - VIEW_W / 2));
        vy = Math.max(0, Math.min(CampMap.SIZE - VIEW_H, y - VIEW_H / 2));
    }

    /** Select the first living person on the shown tile, else anyone. */
    public void pickSomeone() {
        sel = -1;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && (map.evening || (w.x[p] & 0xFF) == map.tx && (w.y[p] & 0xFF) == map.ty)) { sel = p; return; }
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) { sel = p; return; }
    }

    // =====================================================================================
    //  INPUT
    // =====================================================================================
    void key(KeyEvent e) {
        char c = Character.toLowerCase(e.getKeyChar());
        int k = e.getKeyCode(), step = e.isShiftDown() ? 10 : 1;
        int dx = 0, dy = 0;
        if (k == KeyEvent.VK_LEFT || (c == 'a')) dx = -step;
        else if (k == KeyEvent.VK_RIGHT || c == 'd') dx = step;
        else if (k == KeyEvent.VK_UP || c == 'w') dy = -step;
        else if (k == KeyEvent.VK_DOWN || c == 's') dy = step;
        if (dx != 0 || dy != 0) {
            if (worldMode) { curX = clamp(curX + dx, 0, MAP_W - 1); curY = clamp(curY + dy, 0, MAP_H - 1); }
            else { vx = clamp(vx + dx * 2, 0, CampMap.SIZE - VIEW_W); vy = clamp(vy + dy * 2, 0, CampMap.SIZE - VIEW_H); }
        }
        else if (c == ' ') paused = !paused;
        else if (c == '+' || c == '=') { if (speedIdx < SPEEDS.length - 1) speedIdx++; }
        else if (c == '-' || c == '_') { if (speedIdx > 0) speedIdx--; }
        else if (c == 'n' || k == KeyEvent.VK_TAB) step(1);
        else if (c == 'p') step(-1);
        else if (c == 't') map.evening = !map.evening;
        else if (c == 'm') { worldMode = !worldMode; curX = map.tx; curY = map.ty; }
        else if (k == KeyEvent.VK_ENTER) { if (worldMode) { map.show(curX, curY); worldMode = false; centre(CampMap.CX, CampMap.CY); } }
        else if (c == 'c') { map.show(w.homeX, w.homeY); worldMode = false; centre(CampMap.CX, CampMap.CY); }
        else if (c == 'q' || k == KeyEvent.VK_ESCAPE) System.exit(0);
        else return;
        refresh();
    }

    /** Next/previous living person; the view moves to their tile and centres on them. */
    void step(int dir) {
        int hi = w.popHi;
        if (hi == 0) return;
        int i = Math.max(0, sel);
        for (int t = 0; t < hi; t++) {
            i = Math.floorMod(i + dir, hi);
            if (w.alive[i]) { sel = i; break; }
        }
        follow();
    }

    /** Show the selected person's tile and centre on them. */
    void follow() {
        if (sel < 0) return;
        if (!map.evening) map.show(w.x[sel] & 0xFF, w.y[sel] & 0xFF);
        else if (w.home[sel] != NOBODY && w.bType[w.home[sel]] >= 0) map.show(w.bX[w.home[sel]] & 0xFF, w.bY[w.home[sel]] & 0xFF);
        else map.show(w.homeX, w.homeY);
        map.rebuild();
        for (int i = 0; i < map.who.length; i++)
            if (map.who[i] == sel) { centre(i % CampMap.SIZE, i / CampMap.SIZE); return; }
    }

    /** A click: in the world view, opens that tile's map; on the camp map, selects the person there. */
    void click(int px, int py) {
        int[] c = cellAt(px, py);
        if (c == null) return;
        if (worldMode) { curX = c[0]; curY = c[1]; map.show(curX, curY); worldMode = false; centre(CampMap.CX, CampMap.CY); }
        else { int p = map.who[c[1] * CampMap.SIZE + c[0]]; if (p >= 0) sel = p; }
        refresh();
        requestFocusInWindow();
    }

    /** The map cell (or world tile) under a pixel, or null. */
    int[] cellAt(int px, int py) {
        int cx = (px - 8) / CELL, cy = (py - TOP) / CELL;
        if (px < 8 || py < TOP || cx >= VIEW_W || cy >= VIEW_H) return null;
        if (worldMode) return cx < MAP_W && cy < MAP_H ? new int[]{cx, cy} : null;
        return new int[]{vx + cx, vy + cy};
    }

    /** Clamps v to lo..hi. */
    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    // =====================================================================================
    //  WHAT IS ON SCREEN (shared by the window, the PNG and the terminal print)
    // =====================================================================================
    /** Kind of each screen cell, row by row (VIEW_W x VIEW_H); -1 = blank. */
    public int[] screenKinds() {
        int[] out = new int[VIEW_W * VIEW_H];
        java.util.Arrays.fill(out, -1);
        for (int y = 0; y < VIEW_H; y++)
            for (int x = 0; x < VIEW_W; x++) {
                if (worldMode) { if (x < MAP_W && y < MAP_H) out[y * VIEW_W + x] = worldKind(x, y); }
                else out[y * VIEW_W + x] = map.at(vx + x, vy + y);
            }
        return out;
    }

    /** The person shown at a screen cell, or -1. */
    int personAt(int x, int y) { return worldMode ? -1 : map.who[(vy + y) * CampMap.SIZE + vx + x]; }

    /** One world tile as one glyph: people first, then a building, then the land. */
    public int worldKind(int tx, int ty) {
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && (w.x[p] & 0xFF) == tx && (w.y[p] & 0xFF) == ty) return CampLayers.personKind(w, p);
        for (int b = 0; b < w.bHi; b++)
            if (w.bType[b] >= 0 && (w.bX[b] & 0xFF) == tx && (w.bY[b] & 0xFF) == ty) return WALL[CampLayers.wallMaterial(Structures.ALL.get(w.bType[b]))];
        return TILE_KIND[w.map[ty * MAP_W + tx]];
    }
    /** The ground kind that stands for each world tile type T_* in the world view. */
    public static final int[] TILE_KIND = {K_GRASS, K_SEEDLING, K_SAPLING, K_YOUNG, K_TREE, K_STUMP, K_DEEP, K_CROP, K_FRUIT};

    /** How many of each kind are on screen. */
    public int[] visibleCounts() {
        int[] n = new int[count()];
        for (int k : screenKinds()) if (k >= 0) n[k]++;
        return n;
    }

    /** The key: lines of (kind, count) for what is on screen, grouped as Glyphs lists them. */
    public java.util.List<int[]> keyLines() {
        int[] n = visibleCounts();
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int g = 0; g < NGROUP; g++) {
            boolean header = false;
            for (Kind k : ALL) {
                if (k.group != g || n[k.id] == 0) continue;
                if (!header) { out.add(new int[]{-1, g}); header = true; }
                out.add(new int[]{k.id, n[k.id]});
            }
        }
        return out;
    }

    /** The header line: date, season, temperature, people, food days, wood, place, speed. */
    public String headerText() {
        String tile = places().name[Places.of(map.tx, map.ty)];
        return String.format("Year %d Day %d  %s %.0fC  Pop %d  Food %dd  Wood %d   %s  (%s)   x%dd%s",
            w.day / 365, w.day % 365, Climate.SEASON[Climate.season(w.day % 365)], w.outT / 100.0, w.popCount,
            w.food / RATION / Math.max(1, w.popCount), w.wood,
            worldMode ? "WORLD - pick a tile, Enter to look" : tile + " (tile " + map.tx + "," + map.ty + ")",
            worldMode ? "1 cell = 500 m" : "1 cell = 1 m, " + (map.evening ? "evening: everyone home" : "daytime: out at work"), SPEEDS[speedIdx], paused ? "  PAUSED" : "");
    }
    /** Place names, made on first use. */
    Places places() { if (places == null) places = new Places(w); return places; }

    /** One line about person p: name, age, what they are doing, how they are. */
    public String personText(int p) {
        if (p < 0 || !w.alive[p]) return "nobody selected";
        String state = CampLayers.hurtOrSick(w, p) ? (w.bed[p] ? "in bed, " : "") + "hurt or sick" : "well";
        return String.format("%s, %s %d - %s - %s", w.personName(p), w.sex[p] == SEX_M ? "man" : "woman",
            Config.years(w.age[p]), GOAL_NAME[w.mind[p * MIND_N + M_GOAL] & 0xFF], state);
    }

    /** What is under the mouse, in words. */
    String underMouse() {
        int[] c = cellAt(mouseX, mouseY);
        if (c == null) return "";
        if (worldMode) return "tile " + c[0] + "," + c[1] + ": " + places().name[Places.of(c[0], c[1])] + " - " + get(worldKind(c[0], c[1])).name;
        int p = map.who[c[1] * CampMap.SIZE + c[0]];
        String s = get(map.at(c[0], c[1])).name;
        return p >= 0 ? s + ": " + personText(p) : s;
    }

    // =====================================================================================
    //  PAINT
    // =====================================================================================
    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g.setFont(boldFont);
        g.setColor(new Color(242, 242, 242));
        g.drawString(" MEATBOX ", 8, 18);
        g.setFont(textFont);
        g.setColor(new Color(204, 204, 204));
        g.drawString(headerText(), 90, 18);

        int[] ks = screenKinds();
        FontMetrics fm = g.getFontMetrics(glyphFont);
        for (int y = 0; y < VIEW_H; y++)
            for (int x = 0; x < VIEW_W; x++) {
                int k = ks[y * VIEW_W + x];
                if (k < 0) continue;
                int px = 8 + x * CELL, py = TOP + y * CELL;
                boolean selected = !worldMode && sel >= 0 && personAt(x, y) == sel
                                || worldMode && x == curX && y == curY;
                Kind kd = get(k);
                if (selected) { g.setColor(new Color(242, 242, 242)); g.fillRect(px, py, CELL, CELL); }
                glyph(g, kd.ch, px, py, selected ? BG : kd.color, fm);
            }
        if (worldMode && map.tx >= 0) {                                  // outline the tile being shown
            g.setColor(new Color(255, 255, 255, 120));
            g.drawRect(8 + map.tx * CELL, TOP + map.ty * CELL, CELL - 1, CELL - 1);
        }

        // the key
        int kx = 8 + VIEW_W * CELL + 12, ky = TOP + 12;
        g.setFont(boldFont);
        g.setColor(new Color(242, 242, 242));
        g.drawString("KEY - on screen now", kx, ky);
        ky += 20;
        int lineH = 16, maxY = TOP + VIEW_H * CELL;
        java.util.List<int[]> lines = keyLines();
        int shown = 0;
        for (int[] ln : lines) {
            if (ky > maxY - lineH) break;
            if (ln[0] < 0) {
                ky += 4;
                g.setFont(boldFont);
                g.setColor(new Color(160, 160, 160));
                g.drawString(GROUP_NAME[ln[1]], kx, ky);
            } else {
                Kind kd = get(ln[0]);
                glyph(g, kd.ch, kx, ky - 12, kd.color, fm);
                g.setFont(textFont);
                g.setColor(new Color(204, 204, 204));
                String name = kd.name.length() > 30 ? kd.name.substring(0, 29) + "." : kd.name;
                g.drawString(name + (ln[1] > 1 ? "  " + ln[1] : ""), kx + CELL + 6, ky);
            }
            ky += lineH;
            shown++;
        }
        if (shown < lines.size()) {
            g.setColor(new Color(160, 160, 160));
            g.drawString("... and " + (lines.size() - shown) + " more", kx, maxY);
        }

        // bottom: selected person, under the mouse, keys
        int by = TOP + VIEW_H * CELL + 16;
        g.setFont(textFont);
        g.setColor(new Color(90, 210, 255));
        g.drawString(personText(sel), 8, by);
        g.setColor(new Color(204, 204, 204));
        g.drawString(underMouse(), 8, by + 18);
        g.setColor(new Color(118, 118, 118));
        g.drawString("[arrows/WASD] scroll  [N/P] next/prev person  [T] day/evening  [C] camp  [M] world  [Enter] zoom  [Space] pause  [+/-] speed  [Q] quit", 8, by + 36);
    }

    /** One glyph centred in its square cell. */
    void glyph(Graphics2D g, char ch, int px, int py, Color c, FontMetrics fm) {
        Font f = !glyphFont.canDisplay(ch) ? glyphBackup : BIG.indexOf(ch) >= 0 ? glyphBig : glyphFont;
        g.setFont(f);
        FontMetrics m = f == glyphFont ? fm : g.getFontMetrics(f);
        g.setColor(c);
        int cw = m.charWidth(ch);
        g.drawString(String.valueOf(ch), px + (CELL - cw) / 2, py + (CELL - m.getHeight()) / 2 + m.getAscent());
    }

    // =====================================================================================
    //  OUTPUTS WITHOUT A WINDOW
    // =====================================================================================
    /** Run `years`, then a frame centred on the camp fire, as a PNG. */
    public static void snapshot(World w, Sim sim, int years, String file) throws Exception {
        for (int d = 0; d < years * 365; d++) sim.day();
        CampView v = new CampView(w, sim);
        v.map.rebuild();
        v.centre(CampMap.CX + 6, CampMap.CY + 4);
        v.pickSomeone();
        Dimension d = v.getPreferredSize();
        v.setSize(d);
        BufferedImage img = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        v.paint(g);
        g.dispose();
        javax.imageio.ImageIO.write(img, "png", new File(file));
    }

    /** Run `years`, then print the view and its key in 24-bit colour for a terminal. */
    public static void printAnsi(World w, Sim sim, int years, PrintStream out0) {
        PrintStream out = new PrintStream(out0, true, StandardCharsets.UTF_8);
        for (int d = 0; d < years * 365; d++) sim.day();
        CampView v = new CampView(w, sim);
        v.map.rebuild();
        v.centre(CampMap.CX, CampMap.CY);
        out.println(v.headerText());
        int[] ks = v.screenKinds();
        java.util.List<int[]> key = v.keyLines();
        StringBuilder sb = new StringBuilder();
        for (int y = 0; y < VIEW_H; y++) {
            int last = -1;
            for (int x = 0; x < VIEW_W; x++) {
                int k = ks[y * VIEW_W + x];
                if (k < 0) { sb.append(' '); continue; }
                Kind kd = get(k);
                if (k != last) sb.append(ansi(kd.color));
                last = k;
                sb.append(kd.ch);
            }
            sb.append("\u001b[0m   ");
            last = -1;
            if (y < key.size()) {
                int[] ln = key.get(y);
                if (ln[0] < 0) sb.append("\u001b[1m").append(GROUP_NAME[ln[1]]).append("\u001b[0m");
                else { Kind kd = get(ln[0]); sb.append(ansi(kd.color)).append(kd.ch).append("\u001b[0m ").append(kd.name).append(ln[1] > 1 ? "  " + ln[1] : ""); }
            }
            sb.append('\n');
        }
        out.print(sb);
        out.print("\u001b[0m");
        out.flush();
    }
    /** The ANSI escape for 24-bit colour c (for the text dump). */
    static String ansi(Color c) { return "\u001b[38;2;" + c.getRed() + ";" + c.getGreen() + ";" + c.getBlue() + "m"; }
}
