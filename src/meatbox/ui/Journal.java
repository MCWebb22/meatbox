package meatbox.ui;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.society.Neighbours;
import meatbox.illness.Afflictions;
import meatbox.land.Climate;
import meatbox.land.Places;
import meatbox.land.Wildlife;

import java.util.ArrayList;
import java.util.List;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  JOURNAL  -  each person's life story: what they did, what they thought.
 * =============================================================================
 *  After each simulated day, afterDay() compares every person with how they
 *  were yesterday and writes what changed into that person's journal:
 *
 *    did      a new goal (went foraging, went to fell trees, rested, took to
 *             bed), walking on to another place, giving birth
 *    thought  first-person thoughts that follow from the state the sim really
 *             holds: hunger (w.fat), cold (w.warmth), tiredness (M_TIRED),
 *             mood, anxiety, psychosis (w.psy), pain, the store and the fire,
 *             the season, the animals around, grief
 *    event    things that happened to them: born, fell ill, injured, got
 *             better, a relative born or died, pregnancy, death
 *
 *  It only READS the world and uses its own random numbers (for wording), so
 *  the simulation runs exactly the same with or without it. Thoughts are a
 *  window on the state; they do not drive behaviour (Mind.java does that).
 *
 *  This file keeps the books (who has a journal, births, deaths, grief, and
 *  yesterday's snapshot). Thoughts.java decides what to write each day.
 *
 *  Number reuse: when someone dies their person number goes back on the free
 *  list and a newborn may get it, even on the same day. A per-number id (uid)
 *  tells the two apart, and the dead person's journal moves to `departed`.
 */
public final class Journal {
    public static final int ACT = 0, THINK = 1, EVENT = 2;
    public static final String[] KIND = {"did", "thought", "event"};
    public static final int MAX_ENTRIES = 2000;      // per person; oldest dropped first
    public static final int MAX_DEPARTED = 150;

    /** One journal line: the day, its kind (EVENT, THOUGHT...) and the text. */
    public record Entry(int day, int kind, String text) {}

    /** One person's journal and what the journal remembers about yesterday. */
    public static final class Life {
        public final int uid, slot;
        public final String name;
        public final int bornDay, sex;
        public int motherUid = -1, fatherUid = -1;
        public String motherName = "", fatherName = "";
        public final List<Entry> entries = new ArrayList<>();
        public int dropped;                             // entries dropped off the front
        // death (filled in when they die)
        public int diedDay = -1, diedAge; public String diedOf, diedAt;
        public String movedTo;                          // set instead of diedOf when they moved to another band
        // yesterday
        public int lastWork = -1, lastWorkDay = -999;
        public final int[] seenDay = new int[NGOALS], seenPlace = new int[NGOALS], goalDays = new int[NGOALS];
        public int routine, monthStart;
        { java.util.Arrays.fill(seenPlace, -1); java.util.Arrays.fill(seenDay, -999); }
        public int goal = -1, place = -1, preg, hunger, cold, tired, mood, anx, pain, psych;
        public final char[] aff = new char[NSLOTS];
        public int nextMuse, lastSeason = -1;
        public int[] cool = new int[16];                // day each thought kind may repeat
        // the thought log (MindLog): a packed record per day for the last LOG_DAYS days,
        // and one line per month for the whole life
        public final int[] log = new int[MindLog.LOG_DAYS];
        public int logDay = -1, logN;                   // last day recorded, days recorded (<= LOG_DAYS)
        public final List<int[]> months = new ArrayList<>();
        public final int[] mGoal = new int[NGOALS];
        public long mMood, mStress; public int mDays, mGrip, mStart = -1;
        public int grip, need = -1;                     // yesterday: in the grip? most pressing personal need

        /** A new, empty journal for the person in slot `slot` (uid survives the slot being reused). */
        public Life(int uid, int slot, String name, int bornDay, int sex) {
            this.uid = uid; this.slot = slot; this.name = name; this.bornDay = bornDay; this.sex = sex;
        }

        /** Adds a line; the oldest goes once MAX_ENTRIES are kept. */
        public void add(int day, int kind, String text) {
            if (entries.size() >= MAX_ENTRIES) { entries.remove(0); dropped++; }
            entries.add(new Entry(day, kind, text));
        }
    }

    public final World w;
    public final Places places;
    public final Wildlife wild;
    public final Rng rng;
    public final Life[] life = new Life[MAX_POP];
    public final int[] uid = new int[MAX_POP];          // current holder of each person number
    public final List<Life> departed = new ArrayList<>();
    public final List<Life> moved = new ArrayList<>();     // married into another band (kept like departed)
    public int nextUid = 1;
    // tribe-level state from yesterday
    public boolean shortFood, shortFire;
    public int lastDay = -1;

    final Thoughts thoughts;
    final MindLog mind;

    /** Journals for world w; its own RNG, so writing them never moves the sim's numbers. */
    public Journal(World w, Places places, Wildlife wild) {
        this.w = w; this.places = places; this.wild = wild;
        this.rng = new Rng(0x10A7E5L + w.day);
        this.thoughts = new Thoughts(this);
        this.mind = new MindLog(this);
        w.onDeath = this::died;
        w.onLeave = this::left;
        w.onNote = this::note;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p]) {
                Life l = start(p, w.day - w.age[p]);
                l.add(w.day, EVENT, "Begins this journal at " + where(p) + ", aged " + years(p) + ".");
                remember(l, p);
            }
    }

    /** A line from society (married, fought, converted, killed ...) for p's journal. */
    void note(int p, String text) {
        Life l = life[p];
        if (l == null || l.goal < 0 && l.entries.isEmpty() || text.isEmpty()) return;
        l.add(w.day, EVENT, Character.toUpperCase(text.charAt(0)) + text.substring(1) + ".");
    }

    /** p's age in years. */
    public int years(int p) { return Config.years(w.age[p]); }
    /** The name of the place p is in. */
    public String where(int p) { return places.name[Places.ofPerson(w, p)]; }
    /** p's full name. */
    public String name(int p) { return w.personName(p); }
    /** One of the phrasings, at random (journal RNG). */
    public String pick(String... s) { return s[rng.below(s.length)]; }

    /** Opens a journal for p (born on bornDay), linked to their parents' journals. */
    public Life start(int p, int bornDay) {
        uid[p] = nextUid++;
        Life l = new Life(uid[p], p, name(p), bornDay, w.sex[p]);
        int m = w.mother[p], f = w.father[p];
        if (m != NOBODY && life[m] != null && w.alive[m]) { l.motherUid = uid[m]; l.motherName = name(m); }
        if (f != NOBODY && life[f] != null && w.alive[f]) { l.fatherUid = uid[f]; l.fatherName = name(f); }
        l.nextMuse = w.day + 3 + rng.below(20);
        l.monthStart = w.day;
        life[p] = l;
        return l;
    }

    /** Is person number q still the mother/father this journal recorded? */
    public boolean isParent(int q, int parentUid) { return q != NOBODY && parentUid > 0 && uid[q] == parentUid && w.alive[q]; }

    /** The living children of person p (by uid, so reused numbers are not mixed up). */
    public List<Integer> children(int p) {
        List<Integer> out = new ArrayList<>();
        int u = uid[p];
        for (int c = 0; c < w.popHi; c++) {
            if (!w.alive[c] || life[c] == null || c == p) continue;
            if (life[c].motherUid == u || life[c].fatherUid == u) out.add(c);
        }
        return out;
    }

    // =====================================================================================
    //  ONCE A DAY, after Sim.day()
    // =====================================================================================
    /** Once a day: who died and who is new, then each living person's entries. */
    public void afterDay() {
        if (w.day == lastDay) return;
        lastDay = w.day;
        wild.tick();
        int d = w.day;
        deathsAndBirths(d);
        boolean sf = w.foodQ < 65536, sfire = w.fireQ < 65536;    // tribe-wide news
        int season = Climate.season(d % 365);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || life[p] == null) continue;
            Life l = life[p];
            if (l.goal >= 0) personDay(l, p, d, sf, sfire, season);   // not their first day in the journal
            l.lastSeason = season;
            remember(l, p);
        }
        shortFood = sf; shortFire = sfire;
    }

    /** 1. Who died, who is new (a reused number, or a fresh one). Then births, then mourning. */
    private void deathsAndBirths(int d) {
        List<Life> died = new ArrayList<>();
        for (int p = 0; p < MAX_POP; p++) {
            Life l = life[p];
            boolean same = l != null && w.alive[p] && w.name[p] == nameSeed(l) && w.age[p] >= Math.max(0, d - 1 - l.bornDay);
            if (l != null && !same) { died.add(l); life[p] = null; }
        }
        for (Life l : died) bury(l, -1);                 // missed by died(): should not happen
        List<Integer> born = new ArrayList<>();
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && life[p] == null) { start(p, d - w.age[p]); born.add(p); }
        for (int c : born) if (w.origin[c] != 0 && w.age[c] > 30) arrived(c); else newborn(c);
        for (Life l : died) mourn(l);
    }

    /** 2. One person's entries today: actions and body news; from age 6 feelings, tribe news, the season, musing. */
    private void personDay(Life l, int p, int d, boolean sf, boolean sfire, int season) {
        int yrs = years(p);
        mind.record(l, p);
        thoughts.actions(l, p, yrs);
        thoughts.bodyNews(l, p);
        if (yrs < 6) return;
        thoughts.feelings(l, p, yrs);
        mind.thoughts(l, p, yrs);
        if (sf && !shortFood) l.add(d, EVENT, "Rations were cut: the store is running out.");
        if (!sf && shortFood) l.add(d, EVENT, "Full rations again.");
        if (sfire && !shortFire) {
            l.add(d, EVENT, "The fire burned low: not enough wood.");
            if (yrs >= 12) l.add(d, THINK, pick("We should have cut more wood.", "Who let the woodpile run down?",
                    "Cold nights ahead unless someone fetches wood."));
        }
        if (season != l.lastSeason && l.lastSeason >= 0) thoughts.seasonThought(l, p, season, yrs);
        if (d >= l.nextMuse) { thoughts.muse(l, p, yrs); l.nextMuse = d + 8 + rng.below(25); }
    }

    /** The name seed the journal started with (names never change). */
    public char nameSeed(Life l) { return nameSeeds[l.uid & (nameSeeds.length - 1)]; }
    public final char[] nameSeeds = new char[1 << 16];   // uid -> name seed (uids wrap after 65536; harmless)

    // ---- yesterday's snapshot ------------------------------------------------------------
    public void remember(Life l, int p) {
        nameSeeds[l.uid & (nameSeeds.length - 1)] = w.name[p];
        l.goal = w.mind[p * MIND_N + M_GOAL] & 0xFF;
        l.place = Places.ofPerson(w, p);
        l.preg = w.preg[p];
        l.hunger = hungerBand(p); l.cold = coldBand(p); l.tired = tiredBand(p);
        l.mood = moodBand(p); l.anx = anxBand(p); l.pain = painBand(p); l.psych = psychBand(p);
        l.grip = w.mind[p * MIND_N + M_GRIP] != 0 ? 1 : 0; l.need = meatbox.mind.Needs.topNeed(w, p);
        System.arraycopy(w.affId, p * NSLOTS, l.aff, 0, NSLOTS);
    }

    /** Hunger in words-sized steps: 0 fed .. 4 wasting. */
    public int hungerBand(int p) { int f = w.fat[p]; return f < FAT_WASTING ? 4 : f < FAT_HUNGER_PAIN ? 3 : f < FAT_IMMUNE ? 2 : f < FAT_OK ? 1 : 0; }
    /** Cold: 0 warm .. 3 freezing. */
    public int coldBand(int p)   { int t = w.warmth[p]; return t < 3000 ? 3 : t < 6000 ? 2 : t < 8500 ? 1 : 0; }
    /** Tiredness: 0 fresh .. 3 exhausted. */
    public int tiredBand(int p)  { int t = w.mind[p * MIND_N + M_TIRED] & 0xFF; return t >= EXHAUSTED ? 3 : t >= SEEK_REST ? 2 : t >= 100 ? 1 : 0; }
    /** Mood: 0 very low .. 4 very good. */
    public int moodBand(int p)   { int m = w.psy[p * NPSY + PSY_MOOD]; return m < -6000 ? 0 : m < -2500 ? 1 : m < 2500 ? 2 : m < 6000 ? 3 : 4; }
    /** Anxiety: 0 calm .. 2 very anxious. */
    public int anxBand(int p)    { int a = w.psy[p * NPSY + PSY_ANXIETY]; return a >= 7000 ? 2 : a >= 4500 ? 1 : 0; }
    /** Pain: 0 none .. 3 severe. */
    public int painBand(int p)   { int v = w.blood[p * BLOOD_N + B_PAIN]; return v >= 6000 ? 3 : v >= 3000 ? 2 : v >= 1200 ? 1 : 0; }
    /** Losing touch with reality: 0 no .. 2 badly. */
    public int psychBand(int p)  { int v = w.psy[p * NPSY + PSY_REALITY]; return v >= 6000 ? 2 : v >= 3000 ? 1 : 0; }

    // =====================================================================================
    //  DEATHS AND BIRTHS
    // =====================================================================================
    /** Called by World.kill, while the dead person's numbers are still theirs. */
    public void died(int p) {
        Life l = life[p];
        if (l == null) return;
        life[p] = null;
        l.place = Places.ofPerson(w, p);
        bury(l, w.cause[p]);
        mourn(l);
    }

    /** Called by World.leave: p is moving to another band (Neighbours). */
    public void left(int p) {
        Life l = life[p];
        if (l == null) return;
        life[p] = null;
        l.place = Places.ofPerson(w, p);
        l.diedDay = w.day;
        l.diedAge = Config.years(Math.max(0, w.day - l.bornDay));
        l.movedTo = w.leavingTo >= 0 ? Neighbours.bandName(w, w.leavingTo) : "another band";
        l.diedAt = l.place >= 0 ? places.name[l.place] : "?";
        l.add(w.day, ACT, "Left to marry into " + l.movedTo + ", aged " + l.diedAge + ".");
        l.add(w.day, THINK, pick("A new band, a new fire. I hope they are kind.", "I will miss my mother's voice.",
                "It is only a few days' walk. I will visit.", "Everyone there is a stranger, except one."));
        moved.add(l);
        if (moved.size() > MAX_DEPARTED) moved.remove(0);
        for (int q = 0; q < w.popHi; q++) {                      // the family hears
            if (!w.alive[q] || life[q] == null || q == p) continue;
            Life o = life[q];
            String rel = null;
            if (o.motherUid == l.uid || o.fatherUid == l.uid) rel = l.sex == SEX_M ? "My father" : "My mother";
            else if (l.motherUid == o.uid || l.fatherUid == o.uid) rel = l.sex == SEX_M ? "My son" : "My daughter";
            else if (l.motherUid > 0 && l.motherUid == o.motherUid) rel = l.sex == SEX_M ? "My brother" : "My sister";
            if (rel != null) o.add(w.day, EVENT, rel + " " + l.name + " left to marry into " + l.movedTo + ".");
        }
    }

    /** Someone from another band arrived (to marry, or a family joining). */
    public void arrived(int c) {
        Life l = life[c];
        l.add(w.day, EVENT, "Came to " + where(c) + " " + Neighbours.from(w, c) + ", aged " + years(c) + ".");
        if (years(c) >= 12) l.add(w.day, THINK, pick("New faces everywhere. I will learn their names.",
                "The river here is wider than at home.", "They talk a little differently here.", "I hope I was right to come."));
    }

    /** Closes a journal at death: when, at what age, of what (condition c) and where. */
    public void bury(Life l, int c) {
        l.diedDay = w.day;
        l.diedAge = Config.years(Math.max(0, w.day - l.bornDay));
        l.diedOf = c >= 0 && c < Afflictions.COUNT ? Afflictions.TABLE[c].name : "unknown causes";
        l.diedAt = l.place >= 0 ? places.name[l.place] : "?";
        l.add(w.day, EVENT, "Died at " + l.diedAt + ", aged " + l.diedAge + ": " + l.diedOf + ".");
        departed.add(l);
        if (departed.size() > MAX_DEPARTED) departed.remove(0);
    }

    /** A death is written into the journals of the dead person's family, in their own words. */
    public void mourn(Life dead) {
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q] || life[q] == null) continue;
            Life l = life[q];
            String rel = null;
            if (l.motherUid == dead.uid) rel = "My mother";
            else if (l.fatherUid == dead.uid) rel = "My father";
            else if (dead.motherUid == l.uid || dead.fatherUid == l.uid) rel = dead.sex == SEX_M ? "My son" : "My daughter";
            else if (dead.motherUid > 0 && dead.motherUid == l.motherUid) rel = dead.sex == SEX_M ? "My brother" : "My sister";
            if (rel == null) continue;
            l.add(w.day, EVENT, rel + " " + dead.name + " died (" + dead.diedOf + ").");
            if (years(q) >= 4) l.add(w.day, THINK, grief(rel, dead));
        }
    }

    /**
     * A grief line for the death of `dead`, who was the writer's rel ("My son"...); babies are mourned differently.
     */
    public String grief(String rel, Life dead) {
        boolean child = rel.endsWith("son") || rel.endsWith("daughter");
        if (child && dead.diedAge < 2) return pick("So small. I keep reaching for " + dead.name + ".",
                "Why " + dead.name + "? Why so soon?", "I can still feel the weight of " + dead.name + " in my arms.");
        if (child) return pick("A parent should not bury a child.", "I cannot stop thinking of " + dead.name + ".",
                "The camp is too quiet without " + dead.name + ".");
        return pick("I miss " + dead.name + " already.", dead.name + " is gone. I don't know what to do.",
                "Everything reminds me of " + dead.name + ".", "I keep expecting to see " + dead.name + " by the fire.");
    }

    /** A birth: noted in the baby's journal and the mother's (and the father's). */
    public void newborn(int c) {
        Life l = life[c];
        int m = w.mother[c];
        boolean real = l.motherUid > 0;
        l.add(w.day, EVENT, "Born at " + where(c) + (real ? " to " + l.motherName : "") + ".");
        if (!real) return;
        Life ml = life[m];
        ml.add(w.day, ACT, "Gave birth to a " + (w.sex[c] == SEX_M ? "son" : "daughter") + ", " + l.name + ", at " + where(m) + ".");
        ml.add(w.day, THINK, pick("Tiny fingers. " + l.name + " has my eyes.", "Exhausted, but " + l.name + " is here and breathing.",
                "Another mouth to feed... but look at " + l.name + ".", "Please let " + l.name + " live through the first winter."));
        if (l.fatherUid > 0 && life[w.father[c]] != null)
            life[w.father[c]].add(w.day, EVENT, l.name + " was born to " + l.motherName + ": my " + (w.sex[c] == SEX_M ? "son" : "daughter") + ".");
        for (int q = 0; q < w.popHi; q++)            // brothers and sisters
            if (q != c && w.alive[q] && life[q] != null && life[q].motherUid == ml.uid && years(q) >= 3)
                life[q].add(w.day, EVENT, "My mother had a baby: " + l.name + ".");
    }

    // =====================================================================================
    //  TEXT for the browser
    // =====================================================================================
    public static String date(int day) { return "Y" + day / 365 + " d" + String.format("%03d", day % 365); }

    /** A whole journal as text, one block per day. */
    public static String format(Life l) {
        StringBuilder sb = new StringBuilder();
        if (l.dropped > 0) sb.append("(").append(l.dropped).append(" earlier entries not kept)\n");
        int lastDay = -1;
        for (Entry e : l.entries) {
            sb.append(e.day() == lastDay ? "           " : String.format("%-10s ", date(e.day())));
            lastDay = e.day();
            switch (e.kind()) {
                case THINK -> sb.append("  \"").append(e.text()).append("\"\n");
                case EVENT -> sb.append("* ").append(e.text()).append('\n');
                default -> sb.append("  ").append(e.text()).append('\n');
            }
        }
        return sb.toString();
    }
}
