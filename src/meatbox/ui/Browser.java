package meatbox.ui;

import meatbox.build.Crafting;
import meatbox.build.Research;
import meatbox.build.Settlement;
import meatbox.build.Water;
import meatbox.tech.Items;
import meatbox.tech.Materials;
import meatbox.tech.Structures;
import meatbox.tech.Techs;
import meatbox.tech.Units;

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
    public static final int MOVED = -3;                        // the "Moved away" row
    public static final int SOCIETY = -4;                      // the "Peoples and history" row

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
    public final JTextArea mindText = area();
    public final JTabbedPane tabs = new JTabbedPane();
    public boolean updating;                                   // ignore selection events we cause ourselves

    // ---- what is selected ----
    public int selPlace = -1;
    public int selUid = -1;                                    // living person (Journal uid) or departed uid
    public int journalShownUid = -1, journalShownSize = -1;

    /** A list row: an id plus the text shown. Equal ids = same row (keeps the selection). */
    public record Row(int id, String text) {
        @Override public String toString() { return text; }
        @Override public boolean equals(Object o) { return o instanceof Row r && r.id == id; }
        @Override public int hashCode() { return id; }
    }

    /**
     * The text browser's model for world w: place names, wildlife and journals (it can also run headless, --text).
     */
    public Browser(World w, Sim sim) {
        this.w = w;
        this.sim = sim;
        places = new Places(w);
        selPlace = Places.camp(w);
        wild = new Wildlife(w);
        journal = new Journal(w, places, wild);
    }

    /** A read-only monospaced text panel. */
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
    /** The whole window: the button bar on top; places | place text and people | the person's tabs. */
    public JComponent build() {
        Font listFont = new Font(Font.MONOSPACED, Font.PLAIN, 13);
        JPanel top = buttonBar(listFont);
        JPanel left = placesColumn(listFont);
        JSplitPane middle = placeAndPeople(listFont);
        JPanel right = personColumn(listFont);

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
        placeList.setSelectedValue(new Row(Places.camp(w), ""), true);
        return root;
    }

    /** Pause, speed, +1 day, +1 year, and the status line. */
    private JPanel buttonBar(Font listFont) {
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
        return top;
    }

    /** Left: the list of places. */
    private JPanel placesColumn(Font listFont) {
        placeList.setFont(listFont);
        placeList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        placeList.addListSelectionListener(this::placePicked);
        JPanel left = new JPanel(new BorderLayout());
        left.add(new JLabel(" Places"), BorderLayout.NORTH);
        left.add(new JScrollPane(placeList), BorderLayout.CENTER);
        return left;
    }

    /** Middle: the chosen place's description above the people there. */
    private JSplitPane placeAndPeople(Font listFont) {
        peopleList.setFont(listFont);
        peopleList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        peopleList.addListSelectionListener(this::personPicked);
        JPanel peoplePane = new JPanel(new BorderLayout());
        peoplePane.add(peopleLabel, BorderLayout.NORTH);
        peoplePane.add(new JScrollPane(peopleList), BorderLayout.CENTER);
        JSplitPane middle = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(placeText), peoplePane);
        middle.setResizeWeight(0.45);
        return middle;
    }

    /** Right: the chosen person's name, and the Health and Journal tabs. */
    private JPanel personColumn(Font listFont) {
        tabs.addTab("Health", new JScrollPane(healthText));
        tabs.addTab("Journal", new JScrollPane(journalText));
        tabs.addTab("Mind", new JScrollPane(mindText));
        tabs.addChangeListener(e -> { journalShownUid = -1; showPerson(); });
        JPanel right = new JPanel(new BorderLayout());
        personTitle.setFont(listFont.deriveFont(Font.BOLD, 14f));
        right.add(personTitle, BorderLayout.NORTH);
        right.add(tabs, BorderLayout.CENTER);
        return right;
    }

    /** Opens the browser window (on the Swing thread) and starts the clock. */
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

    /** A person was clicked in the list: show their page and journal. */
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

    /** The journal of someone who died or moved away, by journal id; null if no longer kept. */
    public Journal.Life departed(int uid) {
        for (Journal.Life l : journal.departed) if (l.uid == uid) return l;
        for (Journal.Life l : journal.moved) if (l.uid == uid) return l;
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
                int animals = wild.large(b);
                rows.add(new Row(b, String.format("%-17s %3d people %3d trees %3d animals", places.name[b], count[b], t[T_TREE], animals)));
            }
            rows.add(new Row(DEAD, String.format("%-17s %3d", "Recently died", journal.departed.size())));
            rows.add(new Row(MOVED, String.format("%-17s %3d", "Moved away", journal.moved.size())));
            if (!meatbox.society.Society.OFF)
                rows.add(new Row(SOCIETY, String.format("%-17s %3d", "Peoples, speech", w.history.size())));
            sync(placeModel, rows);
            placeList.setSelectedValue(new Row(selPlace, ""), false);

            placeText.setText(selPlace == DEAD ? deadSummary() : selPlace == MOVED ? movedSummary()
                    : selPlace == SOCIETY ? meatbox.law.Laws.report(w).stripLeading() + meatbox.arts.Arts.report(w) + meatbox.weather.Disasters.report(w) + meatbox.society.Report.text(w, 500) + meatbox.lang.Speech.report(w) : placeSummary(selPlace));
            placeText.setCaretPosition(0);
            List<Row> ppl = selPlace == DEAD ? deadRows() : selPlace == MOVED ? movedRows() : selPlace == SOCIETY ? standingRows() : peopleRows(selPlace);
            peopleLabel.setText(selPlace == DEAD ? " The dead (most recent first)" : selPlace == MOVED ? " Moved to other bands (most recent first)"
                    : selPlace == SOCIETY ? " Everyone, by standing (leader first)"
                    : " People in " + places.name[selPlace] + " now: " + ppl.size());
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

    /** The status line: year, day, season, temperature, people, births, deaths, store, wood, trees. */
    public String headline() {
        int pop = Math.max(1, w.popCount);
        int trees = 0;
        for (byte t : w.map) if (t == T_TREE) trees++;
        return String.format("  %s  Year %d day %d  %s %.0f C   pop %d  born %d  died %d   store %d days%s   wood %d loads%s   trees %d",
                Units.year(Research.calendar(w)), w.day / 365, w.day % 365, Climate.SEASON[Climate.season(w.day % 365)], w.outT / 100.0,
                w.popCount, w.births, w.deaths, w.food / RATION / pop, w.foodQ < 65536 ? " (RATIONED)" : "",
                w.wood, w.fireQ < 65536 ? " (fire short)" : "", trees);
    }

    /** The page for place b: its land, trees, game, who is there, what is happening. */
    public String placeSummary(int b) {
        int[] t = Places.tiles(w, b);
        StringBuilder sb = new StringBuilder();
        sb.append(places.name[b].toUpperCase());
        String side = Places.side(w, b);
        sb.append(b == Places.camp(w) ? "   (where the houses, the stores and the fire are)\n" : side.isEmpty() ? "   (beside the camp)\n" : "   (" + side + " of the camp)\n");
        sb.append(String.format("%nLand (%d tiles):%n", Places.BW * Places.BH));
        sb.append(String.format("  mature trees %3d   young trees %3d   saplings %3d%n", t[T_TREE], t[T_YOUNG], t[T_SAPLING]));
        sb.append(String.format("  seedlings    %3d   open grass  %3d   stumps   %3d%n", t[T_SEED], t[T_GRASS], t[T_STUMP]));
        if (t[T_WATER] > 0) sb.append(String.format("  river        %3d tiles (fish, clay, gravel, bog iron)%n", t[T_WATER]));
        if (t[T_FIELD] > 0) sb.append(String.format("  fields       %3d tiles (%d ha of grain land)%n", t[T_FIELD], t[T_FIELD] * meatbox.land.Farming.FIELD_HA));
        if (t[T_ORCHARD] > 0) sb.append(String.format("  orchards     %3d tiles%n", t[T_ORCHARD]));
        long kcal = Places.forage(w, b);
        sb.append(String.format("%nResources:%n  wild food standing  %,d kcal (%,d person-days)%n", kcal, kcal / RATION));
        sb.append(String.format("  timber              %d trees to fell, %d growing%n", t[T_TREE], t[T_YOUNG] + t[T_SAPLING] + t[T_SEED]));
        if (!meatbox.weather.Weather.OFF) sb.append("\nToday's sky: ").append(wrap(meatbox.weather.Weather.describe(w), 50, "  ")).append('\n');
        if (b == Places.camp(w)) {
            int pop = Math.max(1, w.popCount);
            sb.append(String.format("  the shared store    %,d kcal = %d days for everyone%n", w.food, w.food / RATION / pop));
            sb.append(String.format("  the woodpile        %d loads (target %d)%s%n", w.wood, w.popCount * meatbox.land.Climate.woodTarget(w),
                    w.fireQ < 65536 ? "  - not enough to keep the fire going" : ""));
            sb.append(String.format("  water in camp       %,d L of %,d L (%d days)%s%n", w.water / 1000, w.waterCap / 1000, Water.storeDays(w),
                    Water.piped(w) ? "  - piped to every house" : ""));
            sb.append("  materials          ");
            for (int m = 1; m < Materials.NSIM; m++) sb.append(' ').append(Materials.SIM[m]).append(' ').append(w.mat[m]);
            sb.append('\n');
            camp(sb);
        }
        sb.append("\nAnimals around:\n  ").append(wrap(wild.describe(b), 50, "  ")).append('\n');
        if (b == Places.camp(w)) sb.append("Kept and camp animals:\n  ").append(wrap(wild.kept(), 50, "  ")).append('\n');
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

    /** The camp's buildings (with sizes), what is going up, the kit, and the tribe's technology. */
    void camp(StringBuilder sb) {
        sb.append(String.format("%nTechnology: like %s, %s (%d found here, %d learned from neighbours, %d lost)%n",
                Units.year(Research.year(w)), Research.era(w).name(), w.invented, w.borrowed, w.forgotten));
        sb.append("Age: ").append(wrap(meatbox.knowledge.Ages.describe(w), 60, "  ")).append('\n');
        String sci = meatbox.knowledge.Scholars.describe(w), ind = meatbox.industry.Industry.report(w);
        if (!sci.isEmpty()) sb.append(sci).append('\n');
        sb.append(meatbox.market.Market.report(w)).append(meatbox.wild.Beasts.report(w)).append(meatbox.boats.Boats.report(w)).append(meatbox.play.Play.report(w)).append(meatbox.hardship.Hardship.report(w)).append(meatbox.education.Money.report(w)).append(meatbox.education.University.report(w));
        if (!ind.isEmpty()) sb.append("Industry:\n").append(ind).append('\n');
        if (w.vaccinated > 0 || meatbox.medicine.Treatments.care(w) > 0)
            sb.append(String.format("Medicine: doctors reach %d %% of people; %,d vaccinations%n", meatbox.medicine.Treatments.care(w), w.vaccinated));
        StringBuilder edge = new StringBuilder();
        for (Techs.Tech t : meatbox.knowledge.Know.frontier(w)) edge.append(edge.length() == 0 ? "" : ", ").append(t.name);
        if (edge.length() > 0) sb.append("  nobody here can do yet: ").append(wrap(edge.toString(), 50, "  ")).append('\n');
        if (w.fields > 0 || meatbox.land.Farming.herdHead(w) > 0) {
            sb.append(String.format("%nFarming: %d fields; this season %d ha worked of %d wanted; last harvest %d ha, %,d kcal%n",
                    w.fields, meatbox.land.Farming.croppedHa(w), meatbox.land.Farming.wantHa(w), w.lastHarvestHa, w.lastHarvest));
            StringBuilder sown = new StringBuilder();
            for (meatbox.tech.Crops.Crop c : meatbox.land.Farming.rotation(w))
                sown.append(sown.length() == 0 ? "" : ", ").append(String.format("%s (%,d kg/ha)", c.name(), c.kgHa()));
            if (sown.length() > 0) sb.append("  sown: ").append(wrap(sown.toString(), 50, "  ")).append('\n');
            int y = Research.year(w);
            if (meatbox.land.Farming.gardenHa100(w) > 0)
                sb.append(String.format("  kitchen gardens: %.1f ha of %s; herbs: %s; last gave %,d kcal%n", meatbox.land.Farming.gardenHa100(w) / 100.0,
                        meatbox.tech.Crops.names(meatbox.tech.Crops.garden(y)), meatbox.tech.Crops.names(meatbox.tech.Crops.herbs(y)), w.lastGardenKcal));
            if (meatbox.land.Farming.orchardTotal(w) > 0)
                sb.append(String.format("  orchards: %d ha bearing, %d ha young (%s); last gave %,d kcal%n", w.orchardHa,
                        meatbox.land.Farming.orchardTotal(w) - w.orchardHa, meatbox.tech.Crops.names(meatbox.tech.Crops.orchard(y)), w.lastOrchardKcal));
            if (meatbox.land.Farming.fibreHa100(w) > 0)
                sb.append(String.format("  fibre plot: %.1f ha of %s (%d loads grown so far)%n", meatbox.land.Farming.fibreHa100(w) / 100.0,
                        meatbox.tech.Crops.names(meatbox.tech.Crops.fibre(y)), w.fibreGrown));
            if (meatbox.land.Farming.goodsHa100(w) > 0)
                sb.append(String.format("  trade plot: %.1f ha of %s; %d loads in store for the neighbours%n", meatbox.land.Farming.goodsHa100(w) / 100.0,
                        meatbox.tech.Crops.names(meatbox.tech.Crops.goods(y)), w.goods));
            sb.append("  herds: ").append(wrap(wild.kept(), 50, "  ")).append('\n');
        }
        int[] count = new int[Structures.N];
        for (int i = 0; i < w.bHi; i++) if (Settlement.standing(w, i)) count[w.bType[i]]++;
        sb.append("\nBuildings:\n");
        for (Structures.Structure st : Structures.ALL) {
            if (count[st.id] == 0) continue;
            String who = st.kind == Structures.HOME ? "" : st.prof.isEmpty() ? "" : "  (" + st.prof + ")";
            sb.append(String.format("  %2d x %s%s%n", count[st.id], st.label(), who));
        }
        int homeless = Settlement.homeless(w);
        if (homeless > 0) sb.append("  ").append(homeless).append(" people have no home and sleep by the fire\n");
        for (int pr : new int[] {w.houseProject, w.workProject})
            if (pr >= 0) sb.append(String.format("  going up: %s, %d%% done%n", Settlement.type(w, pr).label(),
                    w.bWork[pr] * 10 / Math.max(1, Settlement.type(w, pr).labour)));
        for (int pl : new int[] {w.housePlan, w.workPlan})
            if (pl >= 0) sb.append("  planned (waiting for materials): ").append(Structures.ALL.get(pl).label()).append('\n');
        sb.append("\nKit in use (have / wanted, best kind known):\n");
        for (int k = 0; k < Items.NKIT; k++) {
            Items.Item best = Crafting.best(w, k);
            sb.append(String.format("  %-26s %3d / %-3d %s%n", Items.KIT_NAME[k], w.kitHave[k], w.kitNeed[k], best == null ? "-" : best.name));
        }
        if (w.craftItem >= 0) sb.append("  being made: ").append(Items.ALL.get(w.craftItem).name).append(w.craftDone < 0 ? " (waiting for materials)" : "").append('\n');
    }

    /** Word-wraps s at width columns, starting new lines with indent. */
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

    /** The list of people in place b, eldest first. */
    public List<Row> peopleRows(int b) {
        List<Integer> ps = new ArrayList<>();
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && journal.life[p] != null && Places.ofPerson(w, p) == b) ps.add(p);
        ps.sort((a, c) -> w.age[c] - w.age[a]);
        List<Row> rows = new ArrayList<>();
        for (int p : ps) rows.add(new Row(journal.uid[p], personLine(p)));
        return rows;
    }

    /** Everyone alive, most respected first (the "Peoples, speech" row). */
    public List<Row> standingRows() {
        List<Integer> ps = new ArrayList<>();
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && journal.life[p] != null) ps.add(p);
        int lead = meatbox.society.Status.leader(w);
        ps.sort((a, c) -> a == lead ? -1 : c == lead ? 1 : w.prestige[c] - w.prestige[a]);
        List<Row> rows = new ArrayList<>();
        for (int p : ps) rows.add(new Row(journal.uid[p], personLine(p)));
        return rows;
    }

    /** One line about p for the list: name, age, what they are doing, and flags (bedridden, hungry...). */
    public String personLine(int p) {
        StringBuilder flags = new StringBuilder();
        if (w.bed[p]) flags.append(" bedridden");
        if (w.fat[p] < FAT_IMMUNE) flags.append(w.fat[p] < FAT_WASTING ? " STARVING" : " hungry");
        if (w.warmth[p] < 6000) flags.append(" cold");
        if (w.hydr[p] < HYD_THIRST) flags.append(" thirsty");
        if (Settlement.hasTrade(w, p)) flags.append(' ').append(Settlement.type(w, w.job[p]).prof);
        if (w.preg[p] > 0) flags.append(" pregnant");
        int worst = 0;
        for (int s = 0; s < NSLOTS; s++) {
            int id = w.affId[p * NSLOTS + s];
            if (id != 0 && !Afflictions.TABLE[id].has(Afflictions.QUIET)) worst++;
        }
        return String.format("%-8s %s %3d  %-16s ill:%-2d%s", w.personName(p), w.sex[p] == SEX_M ? "M" : "F",
                Config.years(w.age[p]), GOAL_NAME[w.mind[p * MIND_N + M_GOAL] & 0xFF], worst, flags);
    }

    /** The "recently died" page heading. */
    public String deadSummary() {
        return "RECENTLY DIED\n\nThe last " + Journal.MAX_DEPARTED + " people to die are kept here with their journals.\n"
                + "Their bodies are gone, so only the journal and cause of death remain.\n\nDeaths so far: " + w.deaths + "\n";
    }

    /** The list of the recently dead, newest first. */
    public List<Row> deadRows() {
        List<Row> rows = new ArrayList<>();
        for (int i = journal.departed.size() - 1; i >= 0; i--) {
            Journal.Life l = journal.departed.get(i);
            rows.add(new Row(l.uid, String.format("%-8s %s %3d  %s  %s", l.name, l.sex == SEX_M ? "M" : "F", l.diedAge,
                    Journal.date(l.diedDay), l.diedOf)));
        }
        return rows;
    }

    /** The "moved away" page heading. */
    public String movedSummary() {
        StringBuilder sb = new StringBuilder("MOVED AWAY\n\nPeople who married into a neighbouring band, were driven out, split off or were carried off. The last "
                + Journal.MAX_DEPARTED + " are kept here with their journals.\n\n");
        sb.append("Married out: ").append(w.marriedOut).append("   married in: ").append(w.marriedIn)
          .append("   families joined: ").append(w.familiesJoined).append("\n\nThe neighbouring bands:\n");
        if (meatbox.society.Society.OFF) for (int b = 0; b < NEIGHBOURS; b++)
            sb.append("  ").append(meatbox.society.Neighbours.bandName(w, b)).append(": about ").append(w.bandPop[b]).append(" people\n");
        else sb.append(meatbox.society.Report.bands(w));
        sb.append("\nTrade visits: ").append(w.tradeVisits).append(" (").append(w.tradeLoads).append(" loads of stone, fibre, clay and ore)\n");
        return sb.toString();
    }

    /** The list of people who left the band, newest first. */
    public List<Row> movedRows() {
        List<Row> rows = new ArrayList<>();
        for (int i = journal.moved.size() - 1; i >= 0; i--) {
            Journal.Life l = journal.moved.get(i);
            rows.add(new Row(l.uid, String.format("%-8s %s %3d  %s  to %s", l.name, l.sex == SEX_M ? "M" : "F", l.diedAge,
                    Journal.date(l.diedDay), l.movedTo)));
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
        if (p >= 0) personTitle.setText(" " + meatbox.people.Names.full(w, p) + (w.sex[p] == SEX_M ? ", man of " : ", woman of ") + Config.years(w.age[p])
                + " - " + GOAL_NAME[w.mind[p * MIND_N + M_GOAL] & 0xFF] + " in " + places.name[Places.ofPerson(w, p)]);
        else if (l.movedTo != null) personTitle.setText(" " + l.name + " - moved to " + l.movedTo + " " + Journal.date(l.diedDay) + " aged " + l.diedAge);
        else personTitle.setText(" " + l.name + " - died " + Journal.date(l.diedDay) + " aged " + l.diedAge + ": " + l.diedOf);

        if (tabs.getSelectedIndex() == 0) {
            int pos = healthText.getCaretPosition();
            healthText.setText(p >= 0 ? HealthText.of(w, journal, p) : l.movedTo != null ? "Moved to " + l.movedTo + " on " + Journal.date(l.diedDay)
                    + ", aged " + l.diedAge + ".\n\nThey live on in another band, which the sim does not follow. See the Journal tab for their life here."
                    : "Died " + Journal.date(l.diedDay) + " at " + l.diedAt + ", aged " + l.diedAge
                    + ".\nCause: " + l.diedOf + "\n\nThe body is no longer simulated. See the Journal tab for their life.");
            healthText.setCaretPosition(Math.min(pos, healthText.getDocument().getLength()));
        } else if (tabs.getSelectedIndex() == 2) {
            int pos = mindText.getCaretPosition();
            mindText.setText((p >= 0 ? meatbox.arts.Arts.person(w, p) + meatbox.play.Play.person(w, p) : "") + MindLog.format(w, p, l, 120));
            mindText.setCaretPosition(Math.min(pos, mindText.getDocument().getLength()));
        } else if (journalShownUid != l.uid || journalShownSize != l.entries.size() + l.dropped) {
            journalShownUid = l.uid;
            journalShownSize = l.entries.size() + l.dropped;
            journalText.setText(Journal.format(l));
            journalText.setCaretPosition(journalText.getDocument().getLength());   // newest at the bottom
        }
    }
}
