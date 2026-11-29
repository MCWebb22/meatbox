package meatbox.ui;

import meatbox.body.Body;
import meatbox.body.Bones;
import meatbox.core.Config;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.land.Climate;
import meatbox.land.Places;
import meatbox.land.Wildlife;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  BROWSER  -  the text-only window: places, the people in them, their health
 *              and their journals. No map, no pictures: lists and text.
 * =============================================================================
 *   left    every place: how many people, trees and animals are there
 *           (and, at the bottom, "Recently died")
 *   middle  the chosen place: land, wild food, wood, animals, then the list
 *           of people there right now
 *   right   the chosen person:  Health   - vital signs, what the body can do,
 *                                          mind, all 52 organs, bones, every
 *                                          condition they have
 *                               Journal  - their life in order, what they did
 *                                          mixed with what they thought
 *
 *  The sim keeps running while you browse (Pause to stop it). Lists keep your
 *  selection: a person stays selected when they walk to another place, until
 *  you pick someone else. Same threading as Screen: a Swing Timer runs the
 *  days on the Event Dispatch Thread, so nothing needs locks.
 *
 *    java -jar meatbox.jar            this window
 *    java -jar meatbox.jar --map      the old character-map window
 *    java -jar meatbox.jar --text 20  20 years, then print it all as text
 */
public final class Browser {
    public static final int[] SPEEDS = {1, 3, 10, 30, 365};
    public static final String[] SPEED_NAME = {"1 day", "3 days", "10 days", "1 month", "1 year"};
    public static final int DEAD = -2;                         // the "Recently died" row

    public final World w;
    public final Sim sim;
    public final Places places;
    public final Wildlife wild;
    public final Journal journal;

    // ---- widgets ----
    public final JLabel status = new JLabel();
    public final JToggleButton pause = new JToggleButton("Pause");
    public final JComboBox<String> speed = new JComboBox<>(SPEED_NAME);
    public final DefaultListModel<Row> placeModel = new DefaultListModel<>();
    public final JList<Row> placeList = new JList<>(placeModel);
    public final JTextArea placeText = area();
    public final JLabel peopleLabel = new JLabel(" People here");
    public final DefaultListModel<Row> peopleModel = new DefaultListModel<>();
    public final JList<Row> peopleList = new JList<>(peopleModel);
    public final JLabel personTitle = new JLabel(" Pick a place, then a person");
    public final JTextArea healthText = area();
    public final JTextArea journalText = area();
    public final JTabbedPane tabs = new JTabbedPane();
    public boolean updating;                                   // ignore selection events we cause ourselves

    // ---- what is selected ----
    public int selPlace = Places.CAMP;
    public int selUid = -1;                                    // living person (Journal uid) or departed uid
    public int journalShownUid = -1, journalShownSize = -1;

    /** A list row: an id plus the text shown. Equal ids = same row (keeps the selection). */
    public record Row(int id, String text) {
        @Override public String toString() { return text; }
        @Override public boolean equals(Object o) { return o instanceof Row r && r.id == id; }
        @Override public int hashCode() { return id; }
    }

    public Browser(World w, Sim sim) {
        this.w = w;
        this.sim = sim;
        places = new Places(w);
        wild = new Wildlife(w);
        journal = new Journal(w, places, wild);
    }

    public static JTextArea area() {
        JTextArea t = new JTextArea();
        t.setEditable(false);
        t.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        t.setLineWrap(false);
        return t;
    }

    /** One simulated day, with the journal keeping up. */
    public void step() {
        sim.day();
        journal.afterDay();
    }

    // =====================================================================================
    //  LAYOUT
    // =====================================================================================
    public JComponent build() {
        Font listFont = new Font(Font.MONOSPACED, Font.PLAIN, 13);
        placeList.setFont(listFont);
        peopleList.setFont(listFont);
        placeList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        peopleList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        placeList.addListSelectionListener(this::placePicked);
        peopleList.addListSelectionListener(this::personPicked);

        JPanel top = new JPanel(new BorderLayout(8, 0));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        JButton day = new JButton("+1 day"), year = new JButton("+1 year");
        day.addActionListener(e -> { step(); refresh(); });
        year.addActionListener(e -> { for (int i = 0; i < 365; i++) step(); refresh(); });
        speed.setSelectedIndex(1);
        buttons.add(pause); buttons.add(new JLabel(" speed per tick")); buttons.add(speed);
        buttons.add(day); buttons.add(year);
        top.add(buttons, BorderLayout.WEST);
        status.setFont(listFont);
        top.add(status, BorderLayout.CENTER);

        JPanel left = new JPanel(new BorderLayout());
        left.add(new JLabel(" Places"), BorderLayout.NORTH);
        left.add(new JScrollPane(placeList), BorderLayout.CENTER);

        JPanel peoplePane = new JPanel(new BorderLayout());
        peoplePane.add(peopleLabel, BorderLayout.NORTH);
        peoplePane.add(new JScrollPane(peopleList), BorderLayout.CENTER);
        JSplitPane middle = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(placeText), peoplePane);
        middle.setResizeWeight(0.45);

        tabs.addTab("Health", new JScrollPane(healthText));
        tabs.addTab("Journal", new JScrollPane(journalText));
        tabs.addChangeListener(e -> { journalShownUid = -1; showPerson(); });
        JPanel right = new JPanel(new BorderLayout());
        personTitle.setFont(listFont.deriveFont(Font.BOLD, 14f));
        right.add(personTitle, BorderLayout.NORTH);
        right.add(tabs, BorderLayout.CENTER);

        JSplitPane lm = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, middle);
        lm.setResizeWeight(0.5);
        JSplitPane all = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, lm, right);
        all.setResizeWeight(0.45);
        lm.setDividerLocation(440);
        all.setDividerLocation(900);

        JPanel root = new JPanel(new BorderLayout());
        root.add(top, BorderLayout.NORTH);
        root.add(all, BorderLayout.CENTER);
        root.setPreferredSize(new Dimension(1680, 900));
        refresh();
        placeList.setSelectedValue(new Row(Places.CAMP, ""), true);
        return root;
    }

    public static void open(World w, Sim sim) {
        SwingUtilities.invokeLater(() -> {
            Browser b = new Browser(w, sim);
            JFrame frame = new JFrame("Meatbox - places and people");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(b.build());
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            new Timer(250, e -> {
                if (b.pause.isSelected()) return;
                int n = SPEEDS[b.speed.getSelectedIndex()];
                for (int i = 0; i < n && w.popCount > 0; i++) b.step();
                b.refresh();
            }).start();
        });
    }

    // =====================================================================================
    //  SELECTION
    // =====================================================================================
    public void placePicked(ListSelectionEvent e) {
        if (updating || e.getValueIsAdjusting()) return;
        Row r = placeList.getSelectedValue();
        if (r == null) return;
        selPlace = r.id;
        refresh();
    }

    public void personPicked(ListSelectionEvent e) {
        if (updating || e.getValueIsAdjusting()) return;
        Row r = peopleList.getSelectedValue();
        if (r == null) return;
        selUid = r.id;
        journalShownUid = -1;
        showPerson();
    }

    /** The living person number for a journal uid, or -1. */
    public int slotOf(int uid) {
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && journal.life[p] != null && journal.uid[p] == uid) return p;
        return -1;
    }

    public Journal.Life departed(int uid) {
        for (Journal.Life l : journal.departed) if (l.uid == uid) return l;
        return null;
    }

    // =====================================================================================
    //  REFRESH (every tick and after every click)
    // =====================================================================================
    public void refresh() {
        updating = true;
        try {
            status.setText(headline());
            int[] count = new int[Places.N];
            for (int p = 0; p < w.popHi; p++) if (w.alive[p]) count[Places.ofPerson(w, p)]++;
            List<Row> rows = new ArrayList<>();
            for (int b = 0; b < Places.N; b++) {
                int[] t = Places.tiles(w, b);
                int animals = 0;
                for (int s = 0; s < Wildlife.NS; s++) animals += wild.count(b, s);
                rows.add(new Row(b, String.format("%-17s %3d people %3d trees %3d animals", places.name[b], count[b], t[T_TREE], animals)));
            }
            rows.add(new Row(DEAD, String.format("%-17s %3d", "Recently died", journal.departed.size())));
            sync(placeModel, rows);
            placeList.setSelectedValue(new Row(selPlace, ""), false);

            placeText.setText(selPlace == DEAD ? deadSummary() : placeSummary(selPlace));
            placeText.setCaretPosition(0);
            List<Row> ppl = selPlace == DEAD ? deadRows() : peopleRows(selPlace);
            peopleLabel.setText(selPlace == DEAD ? " The dead (most recent first)" : " People in " + places.name[selPlace] + " now: " + ppl.size());
            sync(peopleModel, ppl);
            if (selUid >= 0) {
                Row want = new Row(selUid, "");
                if (peopleModel.contains(want)) peopleList.setSelectedValue(want, false);
                else peopleList.clearSelection();
            }
        } finally { updating = false; }
        showPerson();
    }

    /** Replace a list model's rows, touching only rows that changed (keeps scrolling calm). */
    public static void sync(DefaultListModel<Row> m, List<Row> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (i < m.size()) {
                Row old = m.get(i);
                if (!old.equals(rows.get(i)) || !old.text.equals(rows.get(i).text)) m.set(i, rows.get(i));
            } else m.addElement(rows.get(i));
        }
        while (m.size() > rows.size()) m.remove(m.size() - 1);
    }

    public String headline() {
        int pop = Math.max(1, w.popCount);
        int trees = 0;
        for (byte t : w.map) if (t == T_TREE) trees++;
        return String.format("  Year %d day %d  %s %.0f C   pop %d  born %d  died %d   store %d days%s   wood %d loads%s   trees %d",
                w.day / 365, w.day % 365, Climate.SEASON[Climate.season(w.day % 365)], w.outT / 100.0,
                w.popCount, w.births, w.deaths, w.food / RATION / pop, w.foodQ < 65536 ? " (RATIONED)" : "",
                w.wood, w.fireQ < 65536 ? " (fire short)" : "", trees);
    }

    public String placeSummary(int b) {
        int[] t = Places.tiles(w, b);
        StringBuilder sb = new StringBuilder();
        sb.append(places.name[b].toUpperCase());
        String side = Places.side(b);
        sb.append(b == Places.CAMP ? "   (where everyone sleeps, eats and keeps the fire)\n" : side.isEmpty() ? "   (beside the camp)\n" : "   (" + side + " of the camp)\n");
        sb.append(String.format("%nLand (%d tiles):%n", Places.BW * Places.BH));
        sb.append(String.format("  mature trees %3d   young trees %3d   saplings %3d%n", t[T_TREE], t[T_YOUNG], t[T_SAPLING]));
        sb.append(String.format("  seedlings    %3d   open grass  %3d   stumps   %3d%n", t[T_SEED], t[T_GRASS], t[T_STUMP]));
        long kcal = Places.forage(w, b);
        sb.append(String.format("%nResources:%n  wild food standing  %,d kcal (%,d person-days)%n", kcal, kcal / RATION));
        sb.append(String.format("  timber              %d trees to fell, %d growing%n", t[T_TREE], t[T_YOUNG] + t[T_SAPLING] + t[T_SEED]));
        if (b == Places.CAMP) {
            int pop = Math.max(1, w.popCount);
            sb.append(String.format("  the shared store    %,d kcal = %d days for everyone%n", w.food, w.food / RATION / pop));
            sb.append(String.format("  the woodpile        %d loads (target %d)%s%n", w.wood, w.popCount * WOOD_TARGET,
                    w.fireQ < 65536 ? "  - not enough to keep the fire going" : ""));
        }
        sb.append("\nAnimals around (not hunted yet):\n  ").append(wrap(wild.describe(b), 50, "  ")).append('\n');
        int busy[] = new int[NGOALS], n = 0, kids = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || Places.ofPerson(w, p) != b) continue;
            n++;
            if (Config.years(w.age[p]) < 15) kids++;
            busy[w.mind[p * MIND_N + M_GOAL] & 0xFF]++;
        }
        sb.append(String.format("%nPeople: %d (%d children)", n, kids));
        if (n > 0) {
            sb.append("  -");
            for (int g = 1; g < NGOALS; g++) if (busy[g] > 0) sb.append(' ').append(GOAL_NAME[g]).append(' ').append(busy[g]).append(',');
            sb.setLength(sb.length() - 1);
        }
        sb.append('\n');
        return sb.toString();
    }

    public static String wrap(String s, int width, String indent) {
        StringBuilder out = new StringBuilder();
        int col = 0;
        for (String word : s.split(" ")) {
            if (col + word.length() > width) { out.append('\n').append(indent); col = 0; }
            out.append(word).append(' ');
            col += word.length() + 1;
        }
        return out.toString().trim();
    }

    public List<Row> peopleRows(int b) {
        List<Integer> ps = new ArrayList<>();
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && journal.life[p] != null && Places.ofPerson(w, p) == b) ps.add(p);
        ps.sort((a, c) -> w.age[c] - w.age[a]);
        List<Row> rows = new ArrayList<>();
        for (int p : ps) rows.add(new Row(journal.uid[p], personLine(p)));
        return rows;
    }

    public String personLine(int p) {
        StringBuilder flags = new StringBuilder();
        if (w.bed[p]) flags.append(" bedridden");
        if (w.fat[p] < FAT_IMMUNE) flags.append(w.fat[p] < FAT_WASTING ? " STARVING" : " hungry");
        if (w.warmth[p] < 6000) flags.append(" cold");
        if (w.preg[p] > 0) flags.append(" pregnant");
        int worst = 0;
        for (int s = 0; s < NSLOTS; s++) {
            int id = w.affId[p * NSLOTS + s];
            if (id != 0 && !Afflictions.TABLE[id].has(Afflictions.QUIET)) worst++;
        }
        return String.format("%-8s %s %3d  %-11s ill:%-2d%s", w.personName(p), w.sex[p] == SEX_M ? "M" : "F",
                Config.years(w.age[p]), GOAL_NAME[w.mind[p * MIND_N + M_GOAL] & 0xFF], worst, flags);
    }

    public String deadSummary() {
        return "RECENTLY DIED\n\nThe last " + Journal.MAX_DEPARTED + " people to die are kept here with their journals.\n"
                + "Their bodies are gone, so only the journal and cause of death remain.\n\nDeaths so far: " + w.deaths + "\n";
    }

    public List<Row> deadRows() {
        List<Row> rows = new ArrayList<>();
        for (int i = journal.departed.size() - 1; i >= 0; i--) {
            Journal.Life l = journal.departed.get(i);
            rows.add(new Row(l.uid, String.format("%-8s %s %3d  %s  %s", l.name, l.sex == SEX_M ? "M" : "F", l.diedAge,
                    Journal.date(l.diedDay), l.diedOf)));
        }
        return rows;
    }

    // =====================================================================================
    //  THE PERSON PANEL
    // =====================================================================================
    public void showPerson() {
        if (selUid < 0) return;
        int p = slotOf(selUid);
        Journal.Life l = p >= 0 ? journal.life[p] : departed(selUid);
        if (l == null) { personTitle.setText(" (no longer here)"); return; }
        if (p >= 0) personTitle.setText(" " + l.name + (w.sex[p] == SEX_M ? ", man of " : ", woman of ") + Config.years(w.age[p])
                + " - " + GOAL_NAME[w.mind[p * MIND_N + M_GOAL] & 0xFF] + " in " + places.name[Places.ofPerson(w, p)]);
        else personTitle.setText(" " + l.name + " - died " + Journal.date(l.diedDay) + " aged " + l.diedAge + ": " + l.diedOf);

        if (tabs.getSelectedIndex() == 0) {
            int pos = healthText.getCaretPosition();
            healthText.setText(p >= 0 ? health(w, journal, p) : "Died " + Journal.date(l.diedDay) + " at " + l.diedAt + ", aged " + l.diedAge
                    + ".\nCause: " + l.diedOf + "\n\nThe body is no longer simulated. See the Journal tab for their life.");
            healthText.setCaretPosition(Math.min(pos, healthText.getDocument().getLength()));
        } else if (journalShownUid != l.uid || journalShownSize != l.entries.size() + l.dropped) {
            journalShownUid = l.uid;
            journalShownSize = l.entries.size() + l.dropped;
            journalText.setText(Journal.format(l));
            journalText.setCaretPosition(journalText.getDocument().getLength());   // newest at the bottom
        }
    }

    // ---- the health report, as plain text (also used by --text) -------------------------
    public static String health(World w, Journal j, int p) {
        StringBuilder sb = new StringBuilder();
        int bb = p * BLOOD_N, b2 = p * BLOOD2_N, yrs = Config.years(w.age[p]);
        Journal.Life l = j == null ? null : j.life[p];
        sb.append(w.personName(p)).append(w.sex[p] == SEX_M ? ", male, " : ", female, ").append(yrs).append(" years\n");
        if (l != null) {
            sb.append("Mother: ").append(l.motherName.isEmpty() ? "-" : l.motherName + (j.isParent(w.mother[p], l.motherUid) ? "" : " (dead)"));
            sb.append("   Father: ").append(l.fatherName.isEmpty() ? "unknown" : l.fatherName + (j.isParent(w.father[p], l.fatherUid) ? "" : " (dead)"));
            List<Integer> kids = j.children(p);
            sb.append("   Children living: ").append(kids.size());
            if (!kids.isEmpty()) {
                sb.append(" (");
                for (int i = 0; i < kids.size(); i++) sb.append(i > 0 ? ", " : "").append(w.personName(kids.get(i)));
                sb.append(')');
            }
            sb.append('\n');
        }
        int mb = p * MIND_N;
        sb.append(String.format("Doing: %s (%d days)   tired %d%%   urges: food %d work %d rest %d%n", GOAL_NAME[w.mind[mb + M_GOAL] & 0xFF],
                w.mind[mb + M_GDAYS] & 0xFF, (w.mind[mb + M_TIRED] & 0xFF) * 100 / 255,
                w.mind[mb + M_U_FOOD] & 0xFF, w.mind[mb + M_U_WORK] & 0xFF, w.mind[mb + M_U_REST] & 0xFF));
        List<String> st = new ArrayList<>();
        if (w.bed[p]) st.add("BEDRIDDEN");
        if (w.preg[p] > 0) st.add("pregnant, " + w.preg[p] + " days to go");
        if (w.fat[p] < FAT_IMMUNE) st.add(w.fat[p] < FAT_WASTING ? "STARVING" : "hungry");
        if (w.blood[bb + B_TEMP] < HYPO_T) st.add("HYPOTHERMIC");
        if (w.cordLvl[p] > 0) st.add("spinal cord injury");
        if (!st.isEmpty()) sb.append("State: ").append(String.join(", ", st)).append('\n');

        int t = w.blood[bb + B_TEMP], g = w.blood2[b2 + B2_GLU];
        sb.append("\nVITAL SIGNS\n");
        sb.append(String.format("  blood volume %3d%%   oxygen sat %3d%%   tissue oxygen %3d%%   heart rate %d%n",
                w.blood[bb + B_VOL] / 100, w.blood[bb + B_O2] / 100, w.blood[bb + B_PERF] / 100, (int) w.blood[bb + B_HR]));
        sb.append(String.format("  temperature %d.%d C   infection %d%%   toxins %d%%   pain %d%%%n",
                t / 100, (t % 100) / 10, w.blood[bb + B_PATH] / 100, w.blood[bb + B_WASTE] / 100, w.blood[bb + B_PAIN] / 100));
        sb.append(String.format("  haemoglobin %d%%   glucose %d.%d mmol/L   blood pressure %d   metabolism %d%%%n",
                w.blood2[b2 + B2_HB] / 100, g / 100, (g % 100) / 10, (int) w.blood2[b2 + B2_BP], w.blood2[b2 + B2_META] / 100));
        sb.append(String.format("  nourishment %d%%   warmth %d%%   immunity %d%%   stress %d%%%n",
                w.fat[p] / 100, w.warmth[p] / 100, w.immun[p] / 100, w.stress[p] / 100));

        sb.append("\nWHAT THE BODY CAN DO (100 = full)");
        for (int i = 0; i < NFN; i++) sb.append(i % 5 == 0 ? "\n  " : "").append(String.format("%-8s %3d   ", FN_NAME[i], w.func[p * NFN + i] / 100));
        sb.append("\n\nMIND");
        for (int i = 0; i < NPSY; i++) sb.append(i % 4 == 0 ? "\n  " : "").append(String.format("%-10s %4d   ", PSY_NAME[i], w.psy[p * NPSY + i] / 100));
        sb.append("\n  (mood and social run -100..100, the rest 0..100)\n");

        sb.append("\nORGANS, MUSCLES AND JOINTS (health %)\n");
        long absent = w.sex[p] == SEX_M ? Body.femaleOnly : Body.maleOnly;
        int col = 0;
        for (int i = 0; i < Body.NPARTS; i++) {
            if (((absent >>> i) & 1) != 0) continue;
            int h = w.hp[p * Body.NPARTS + i];
            boolean lame = ((w.lame[p] >>> i) & 1) != 0;
            String v = h == 0 ? "LOST" : String.valueOf(h / 100) + (lame ? "!" : "") + (h < 3334 ? "<" : "");
            sb.append(String.format("  %-16s %5s", Body.PARTS[i].name(), v));
            if (++col % 3 == 0) sb.append('\n');
        }
        if (col % 3 != 0) sb.append('\n');
        sb.append("  (! = can't be used for good, < = badly damaged)\n");

        sb.append("\nBONES\n");
        sb.append(String.format("  density %d%%   bone strength %d%%%n", w.bmd[p] / 100, w.boneStr[p]));
        int base = p * Bones.NBONES, nb = 0;
        for (int bn = 0; bn < Bones.NBONES; bn++) {
            int v = w.bone[base + bn];
            if (v >= HP_MAX) continue;
            sb.append(nb++ == 0 ? "  damaged: " : ", ").append(Bones.name(bn)).append(' ').append(v / 100).append('%');
        }
        sb.append(nb == 0 ? "  all 206 bones whole\n" : "\n");

        sb.append("\nCONDITIONS (").append(w.affN[p]).append(")\n");
        int lines = 0;
        for (int s = 0; s < NSLOTS; s++) {
            int id = w.affId[p * NSLOTS + s];
            if (id == 0) continue;
            Afflictions.Aff a = Afflictions.TABLE[id];
            int part = w.affPart[p * NSLOTS + s], sv = w.affSev[p * NSLOTS + s];
            String site = a.has(Afflictions.ON_BONE) ? Bones.name(part) : part < Body.NPARTS ? Body.PARTS[part].name() : "";
            String state = (sv & 0x8000) != 0 ? "dormant"
                    : a.has(Afflictions.CHRONIC) || a.episodic() ? "severity " + (sv & 0x7FFF) / 100 + "%, for " + since(w.affDays[p * NSLOTS + s])
                    : (int) w.affDays[p * NSLOTS + s] + " days left";
            sb.append(String.format("  %-36s %-15s %s%n", a.name.length() > 36 ? a.name.substring(0, 35) + "." : a.name, site, state));
            sb.append(String.format("      %s%s%s%n", Afflictions.CAT_NAME[a.cat], a.has(Afflictions.CHRONIC) ? ", chronic" : "",
                    a.src == null || a.src.isEmpty() ? "" : "   source: " + a.src));
            lines++;
        }
        if (lines == 0) sb.append("  none\n");
        return sb.toString();
    }

    public static String since(int days) { return days >= 730 ? days / 365 + " years" : days >= 60 ? days / 30 + " months" : days + " days"; }

    // =====================================================================================
    //  --text N : run N years, then print every place and a few people, no window
    // =====================================================================================
    public static void text(World w, Sim sim, int years, java.io.PrintStream out) {
        Browser b = new Browser(w, sim);
        for (int d = 0; d < years * 365 && w.popCount > 0; d++) b.step();
        out.println(b.headline().trim());
        out.println();
        int[] count = new int[Places.N];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) count[Places.ofPerson(w, p)]++;
        for (int pl = 0; pl < Places.N; pl++) {
            int[] t = Places.tiles(w, pl);
            out.printf("%-17s %3d people  %3d trees  %6d kcal  %s%n", b.places.name[pl], count[pl], t[T_TREE],
                    Places.forage(w, pl), b.wild.describe(pl));
        }
        out.println();
        out.println("=== " + b.places.name[Places.CAMP] + " ===");
        out.print(b.placeSummary(Places.CAMP));
        for (Row r : b.peopleRows(Places.CAMP)) out.println("  " + r.text);
        // the adult with the longest journal, and their health
        int best = -1;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && b.journal.life[p] != null && (best < 0 || b.journal.life[p].entries.size() > b.journal.life[best].entries.size())) best = p;
        if (best >= 0) {
            out.println("\n=== HEALTH ===");
            out.print(health(w, b.journal, best));
            out.println("\n=== JOURNAL of " + w.personName(best) + " ===");
            out.print(Journal.format(b.journal.life[best]));
        }
        Objects.requireNonNull(out).flush();
    }
}
