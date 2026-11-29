package meatbox.ui;

import meatbox.body.Body;
import meatbox.body.Bones;
import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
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
 *  Number reuse: when someone dies their person number goes back on the free
 *  list and a newborn may get it, even on the same day. A per-number id (uid)
 *  tells the two apart, and the dead person's journal moves to `departed`.
 */
public final class Journal {
    public static final int ACT = 0, THINK = 1, EVENT = 2;
    public static final String[] KIND = {"did", "thought", "event"};
    public static final int MAX_ENTRIES = 2000;      // per person; oldest dropped first
    public static final int MAX_DEPARTED = 150;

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
        // yesterday
        public int lastWork = -1, lastWorkDay = -999;
        public final int[] seenDay = new int[NGOALS], seenPlace = new int[NGOALS], goalDays = new int[NGOALS];
        public int routine, monthStart;
        { java.util.Arrays.fill(seenPlace, -1); java.util.Arrays.fill(seenDay, -999); }
        public int goal = -1, place = -1, preg, hunger, cold, tired, mood, anx, pain, psych;
        public final char[] aff = new char[NSLOTS];
        public int nextMuse, lastSeason = -1;
        public int[] cool = new int[16];                // day each thought kind may repeat

        public Life(int uid, int slot, String name, int bornDay, int sex) {
            this.uid = uid; this.slot = slot; this.name = name; this.bornDay = bornDay; this.sex = sex;
        }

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
    public int nextUid = 1;
    // tribe-level state from yesterday
    public boolean shortFood, shortFire;
    public int lastDay = -1;

    public Journal(World w, Places places, Wildlife wild) {
        this.w = w; this.places = places; this.wild = wild;
        this.rng = new Rng(0x10A7E5L + w.day);
        w.onDeath = this::died;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p]) {
                Life l = start(p, w.day - w.age[p]);
                l.add(w.day, EVENT, "Begins this journal at " + where(p) + ", aged " + years(p) + ".");
                remember(l, p);
            }
    }

    public int years(int p) { return Config.years(w.age[p]); }
    public String where(int p) { return places.name[Places.ofPerson(w, p)]; }
    public String name(int p) { return w.personName(p); }
    public String pick(String... s) { return s[rng.below(s.length)]; }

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
    public void afterDay() {
        if (w.day == lastDay) return;
        lastDay = w.day;
        wild.tick();
        int d = w.day;

        // ---- 1. who died, who is new (number reused, or a fresh number) ----------------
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
        for (int c : born) newborn(c);
        for (Life l : died) mourn(l);

        // ---- 2. tribe-wide news --------------------------------------------------------
        boolean sf = w.foodQ < 65536, sfire = w.fireQ < 65536;
        int season = Climate.season(d % 365);

        // ---- 3. each person ------------------------------------------------------------
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || life[p] == null) continue;
            Life l = life[p];
            int yrs = years(p);
            if (l.goal >= 0) {                      // not their first day in the journal
                actions(l, p, yrs);
                health(l, p);
                if (yrs >= 6) {
                    feelings(l, p, yrs);
                    if (sf && !shortFood) l.add(d, EVENT, "Rations were cut: the store is running out.");
                    if (!sf && shortFood) l.add(d, EVENT, "Full rations again.");
                    if (sfire && !shortFire) {
                        l.add(d, EVENT, "The fire burned low: not enough wood.");
                        if (yrs >= 12) l.add(d, THINK, pick("We should have cut more wood.", "Who let the woodpile run down?",
                                "Cold nights ahead unless someone fetches wood."));
                    }
                    if (season != l.lastSeason && l.lastSeason >= 0) seasonThought(l, p, season, yrs);
                    if (d >= l.nextMuse) { muse(l, p, yrs); l.nextMuse = d + 8 + rng.below(25); }
                }
            }
            l.lastSeason = season;
            remember(l, p);
        }
        shortFood = sf; shortFire = sfire;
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
        System.arraycopy(w.affId, p * NSLOTS, l.aff, 0, NSLOTS);
    }

    public int hungerBand(int p) { int f = w.fat[p]; return f < FAT_WASTING ? 4 : f < FAT_HUNGER_PAIN ? 3 : f < FAT_IMMUNE ? 2 : f < FAT_OK ? 1 : 0; }
    public int coldBand(int p)   { int t = w.warmth[p]; return t < 3000 ? 3 : t < 6000 ? 2 : t < 8500 ? 1 : 0; }
    public int tiredBand(int p)  { int t = w.mind[p * MIND_N + M_TIRED] & 0xFF; return t >= EXHAUSTED ? 3 : t >= SEEK_REST ? 2 : t >= 100 ? 1 : 0; }
    public int moodBand(int p)   { int m = w.psy[p * NPSY + PSY_MOOD]; return m < -6000 ? 0 : m < -2500 ? 1 : m < 2500 ? 2 : m < 6000 ? 3 : 4; }
    public int anxBand(int p)    { int a = w.psy[p * NPSY + PSY_ANXIETY]; return a >= 7000 ? 2 : a >= 4500 ? 1 : 0; }
    public int painBand(int p)   { int v = w.blood[p * BLOOD_N + B_PAIN]; return v >= 6000 ? 3 : v >= 3000 ? 2 : v >= 1200 ? 1 : 0; }
    public int psychBand(int p)  { int v = w.psy[p * NPSY + PSY_REALITY]; return v >= 6000 ? 2 : v >= 3000 ? 1 : 0; }

    /** A thought kind that has been had in the last `days` days stays quiet. */
    public boolean ready(Life l, int kind, int days) {
        if (w.day < l.cool[kind]) return false;
        l.cool[kind] = w.day + days;
        return true;
    }
    public static final int K_HUNGER = 0, K_COLD = 1, K_TIRED = 2, K_MOOD = 3, K_ANX = 4, K_PAIN = 5, K_PSY = 6,
                     K_ILL = 7, K_WORK = 8, K_WALK = 9;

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

    public void bury(Life l, int c) {
        l.diedDay = w.day;
        l.diedAge = Config.years(Math.max(0, w.day - l.bornDay));
        l.diedOf = c >= 0 && c < Afflictions.COUNT ? Afflictions.TABLE[c].name : "unknown causes";
        l.diedAt = l.place >= 0 ? places.name[l.place] : "?";
        l.add(w.day, EVENT, "Died at " + l.diedAt + ", aged " + l.diedAge + ": " + l.diedOf + ".");
        departed.add(l);
        if (departed.size() > MAX_DEPARTED) departed.remove(0);
    }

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

    public String grief(String rel, Life dead) {
        boolean child = rel.endsWith("son") || rel.endsWith("daughter");
        if (child && dead.diedAge < 2) return pick("So small. I keep reaching for " + dead.name + ".",
                "Why " + dead.name + "? Why so soon?", "I can still feel the weight of " + dead.name + " in my arms.");
        if (child) return pick("A parent should not bury a child.", "I cannot stop thinking of " + dead.name + ".",
                "The camp is too quiet without " + dead.name + ".");
        return pick("I miss " + dead.name + " already.", dead.name + " is gone. I don't know what to do.",
                "Everything reminds me of " + dead.name + ".", "I keep expecting to see " + dead.name + " by the fire.");
    }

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
    //  WHAT THEY DID
    // =====================================================================================
    public void actions(Life l, int p, int yrs) {
        int d = w.day, goal = w.mind[p * MIND_N + M_GOAL] & 0xFF, place = Places.ofPerson(w, p);
        String here = places.name[place];
        if (l.goal == G_BED && goal != G_BED && goal != G_NONE) l.add(d, ACT, "Got out of bed at last.");
        l.goalDays[goal]++;
        // Routine: the same goal in the same place within a month is not news. It is
        // counted instead, and summed up once a month ("past month: gathering 12 days...").
        boolean routine = goal != l.goal && goal != G_BED && goal != G_FOLLOW
                && l.seenPlace[goal] == place && d - l.seenDay[goal] < 30;
        if (goal != l.goal) { l.seenPlace[goal] = place; l.seenDay[goal] = d; }
        if (routine) l.routine++;
        if (d - l.monthStart >= 30) {
            if (l.routine > 0) l.add(d, ACT, monthSummary(l));
            java.util.Arrays.fill(l.goalDays, 0);
            l.routine = 0;
            l.monthStart = d;
        }
        if (goal != l.goal && !routine) {
            // after a short rest, going back to the same job is routine: say it briefly
            boolean back = l.goal == G_REST && goal == l.lastWork && d - l.lastWorkDay < 15;
            if (goal == G_FORAGE || goal == G_CHOP) l.lastWork = goal;
            switch (goal) {
                case G_FORAGE -> {
                    l.add(d, ACT, (back ? "Back to gathering" : "Went out gathering food") + (place == Places.CAMP ? " near the camp." : " in " + here + "."));
                    if (!back && ready(l, K_WORK, 30)) l.add(d, THINK, whyForage(p));
                }
                case G_CHOP -> {
                    l.add(d, ACT, (back ? "Back to felling trees" : "Went to fell trees") + (place == Places.CAMP ? " near the camp." : " in " + here + "."));
                    if (!back && ready(l, K_WORK, 30)) l.add(d, THINK, whyChop(p));
                }
                case G_REST -> l.add(d, ACT, "Stopped to rest at " + here + ".");
                case G_IDLE -> { if (yrs >= FOLLOW_AGE) l.add(d, ACT, "Spent the day around " + here + "."); }
                case G_FOLLOW -> { if (l.goal != G_NONE) l.add(d, ACT, "Stayed close to " + (l.motherName.isEmpty() ? "mother" : l.motherName) + "."); }
                case G_BED -> l.add(d, ACT, "Took to bed at " + here + ".");
                default -> { }
            }
        } else if (goal == l.goal && place != l.place && (goal == G_FORAGE || goal == G_CHOP) && l.place >= 0) {
            l.add(d, ACT, (goal == G_FORAGE ? "Searched on into " : "Walked on to ") + here + ".");
            if (ready(l, K_WALK, 20)) {
                int s = wild.pick(place, rng);
                if (s >= 0) l.add(d, THINK, sighting(s, here));
            }
        }
        if (goal == G_FORAGE || goal == G_CHOP) l.lastWorkDay = d;
        if (l.goal == G_FOLLOW && goal != G_FOLLOW && yrs >= FOLLOW_AGE && yrs < FOLLOW_AGE + 1)
            l.add(d, THINK, "Big enough to wander away from mother now.");
    }

    public String monthSummary(Life l) {
        StringBuilder sb = new StringBuilder("The past month: ");
        String[] what = {"", "gathering", "felling trees", "resting", "around camp", "with mother", "in bed"};
        int n = 0;
        for (int g = 1; g < NGOALS; g++) {
            if (l.goalDays[g] == 0) continue;
            sb.append(n++ > 0 ? ", " : "").append(what[g]).append(' ').append(l.goalDays[g]).append(l.goalDays[g] == 1 ? " day" : " days");
        }
        return sb.append('.').toString();
    }

    public String whyForage(int p) {
        long perDay = Math.max(1, (long) w.popCount * RATION);
        long store = w.food / perDay;
        if (w.fat[p] < FAT_IMMUNE) return pick("My belly is empty. I have to find something.", "Hungry. There must be berries somewhere.");
        if (store < 20) return pick("The store is almost bare. We'll starve if nobody gathers.", "Only a few days of food left in the store.");
        if (store < 60) return pick("The store is getting low.", "Better gather while there is still something to find.");
        return pick("A good day to gather.", "Roots, nuts, berries: whatever I can carry.", "Fill the baskets before the season turns.");
    }

    public String whyChop(int p) {
        int target = w.popCount * WOOD_TARGET;
        if (w.warmth[p] < WARM_OK) return pick("I'm freezing. We need wood for the fire.", "Cold to the bone. More wood.");
        if (w.wood < target / 4) return pick("The woodpile is nearly gone.", "Hardly any wood left. Winter will kill us.");
        return pick("We'll need wood before winter.", "The woodpile could be bigger.", "My axe arm is strong today.");
    }

    public String sighting(int s, String where) {
        Wildlife.Species sp = Wildlife.SPECIES[s];
        return switch (sp.one()) {
            case "wolf" -> pick("Heard wolves howling in " + where + ". I kept my back to a tree.", "Wolf tracks in " + where + ". Fresh.");
            case "brown bear" -> pick("A bear in " + where + "! I stayed well away.", "Claw marks on a tree in " + where + ". A bear lives here.");
            case "wild boar" -> pick("Boar have been rooting up " + where + ".", "A sow and her piglets crashed through " + where + ".");
            case "red deer", "roe deer" -> pick("Saw " + sp.many() + " grazing in " + where + ". If only we hunted.", "A " + sp.one() + " watched me from the trees in " + where + ".");
            case "hare" -> pick("A hare bolted across " + where + ".", "Hares everywhere in " + where + " this year.");
            case "red squirrel" -> pick("Squirrels chattering at me in " + where + ".", "The squirrels in " + where + " have beaten me to the nuts.");
            default -> pick("Saw a " + sp.one() + " in " + where + ".", "Signs of " + sp.many() + " in " + where + ".");
        };
    }

    // =====================================================================================
    //  BODY: new conditions, recoveries, pregnancy
    // =====================================================================================
    public void health(Life l, int p) {
        int d = w.day, base = p * NSLOTS;
        // new conditions (id in a slot today that was not anywhere yesterday)
        for (int s = 0; s < NSLOTS; s++) {
            int id = w.affId[base + s];
            if (id == 0 || has(l.aff, id)) continue;
            Afflictions.Aff a = Afflictions.TABLE[id];
            if (a.has(Afflictions.QUIET) && painBand(p) < 2) continue;      // a scrape: not worth a line
            String site = site(a, w.affPart[base + s]);
            boolean injury = a.cat == Afflictions.C_INJURY;
            l.add(d, EVENT, (injury ? "Injured: " : "Began to suffer from ") + a.name + (site.isEmpty() ? "" : " (" + site + ")") + ".");
            if (ready(l, K_ILL, 6) && years(p) >= 5) l.add(d, THINK, illThought(a, site));
        }
        // conditions that ended (in yesterday's list, nowhere today)
        for (int s = 0; s < NSLOTS; s++) {
            int id = l.aff[s];
            if (id == 0 || hasNow(base, id)) continue;
            Afflictions.Aff a = Afflictions.TABLE[id];
            if (a.has(Afflictions.QUIET)) continue;
            l.add(d, EVENT, "Got over " + a.name + ".");
        }
        // pregnancy
        int pr = w.preg[p];
        if (l.preg > GESTATION_DAYS - 60 && pr <= GESTATION_DAYS - 60 && pr > 0) {
            l.add(d, EVENT, "Is with child.");
            l.add(d, THINK, pick("I'm sure of it now: a baby is coming.", "A child in the spring... or the snow.", "Another baby. I hope there's food enough."));
        }
        if (l.preg > 0 && pr <= 0) {
            boolean baby = false;
            for (int q = 0; q < w.popHi; q++) if (w.alive[q] && life[q] != null && life[q].motherUid == l.uid && w.age[q] == 0) baby = true;
            if (!baby) {
                l.add(d, EVENT, l.preg < 20 ? "The baby was born dead." : "Lost the baby.");
                l.add(d, THINK, pick("I had already chosen a name.", "Empty. Just empty.", "The others don't know what to say to me."));
            }
        }
    }

    public boolean has(char[] ids, int id) { for (char c : ids) if (c == id) return true; return false; }
    public boolean hasNow(int base, int id) { for (int s = 0; s < NSLOTS; s++) if (w.affId[base + s] == id) return true; return false; }

    public String site(Afflictions.Aff a, int part) {
        if (a.has(Afflictions.ON_BONE)) return part < Bones.NBONES ? Bones.name(part) : "";
        return part < Body.NPARTS ? Body.PARTS[part].name() : "";
    }

    public String illThought(Afflictions.Aff a, String site) {
        String s = site.isEmpty() ? "" : site.toLowerCase();
        return switch (a.cat) {
            case Afflictions.C_INJURY -> s.isEmpty() ? pick("That hurt.", "Clumsy. Stupid.") : pick("My " + s + "! That hurt.", "Something gave way in my " + s + ".");
            case Afflictions.C_INFECT -> pick("Hot and shivering. Something is in me.", "Fever. I need to lie by the fire.", "I feel sick all through.");
            case Afflictions.C_MENTAL -> pick("My head isn't right lately.", "The others look at me strangely.", "I don't feel like myself.");
            case Afflictions.C_CANCER -> pick("Something is growing in me. I can feel it.", "A lump that wasn't there before.");
            default -> s.isEmpty() ? pick("I don't feel right.", "Something is wrong with me.") : pick("Something is wrong with my " + s + ".", "My " + s + " doesn't feel right.");
        };
    }

    // =====================================================================================
    //  FEELINGS: band changes in hunger, cold, tiredness, mood, worry, pain, psychosis
    // =====================================================================================
    public void feelings(Life l, int p, int yrs) {
        int d = w.day;
        int h = hungerBand(p);
        if (h > l.hunger && h >= 2 && ready(l, K_HUNGER, 10)) l.add(d, THINK, switch (h) {
            case 2 -> pick("I'm getting thin.", "Always a little hungry these days.");
            case 3 -> pick("Hunger gnaws at me all day.", "My belt has new holes in it.", "I dream about food.");
            default -> pick("I'm starving. My legs shake when I stand.", "I can't remember the last real meal.");
        });
        if (h == 0 && l.hunger >= 2) l.add(d, THINK, pick("Eating well again. My strength is coming back.", "A full belly at last."));
        int c = coldBand(p);
        if (c > l.cold && c >= 1 && ready(l, K_COLD, 10)) l.add(d, THINK, switch (c) {
            case 1 -> pick("Chilly. I'd like to sit nearer the fire.", "The wind cuts through my furs.");
            case 2 -> pick("So cold I can't feel my fingers.", "Shivering all night.");
            default -> pick("The cold is killing me.", "I can't stop shaking. I'm so tired...");
        });
        int t = tiredBand(p);
        if (t > l.tired && t >= 2 && ready(l, K_TIRED, t == 3 ? 8 : 45)) l.add(d, THINK, t == 3
                ? pick("Worn out. I can't take another step.", "Every bone aches with tiredness.")
                : pick("I need a day off.", "Tired. My arms are heavy."));
        int m = moodBand(p);
        if (m != l.mood && ready(l, K_MOOD, 15)) {
            if (m == 0) l.add(d, THINK, pick("What's the point of any of it?", "Everything is grey.", "I wish I could sleep and not wake up."));
            else if (m == 1 && l.mood > 1) l.add(d, THINK, pick("A heavy, low day.", "I don't want to talk to anyone."));
            else if (m >= 3 && l.mood < 3) l.add(d, THINK, m == 4 ? pick("I feel wonderful. Like I could carry the whole forest.", "Everything is bright today!")
                                                                  : pick("A good day.", "Life isn't so bad.", "I laughed today."));
            else if (m == 2 && l.mood <= 1) l.add(d, THINK, pick("The fog is lifting a little.", "Better today."));
        }
        int a = anxBand(p);
        if (a > l.anx && ready(l, K_ANX, 15)) l.add(d, THINK, a == 2 ? pick("My heart races and I don't know why.", "Something terrible is going to happen.")
                                                                    : pick("I can't stop worrying.", "I keep checking the store."));
        int pn = painBand(p);
        if (pn > l.pain && pn >= 2 && ready(l, K_PAIN, 7)) {
            String part = worstPart(p);
            l.add(d, THINK, pn == 3 ? pick("The pain! I can't think of anything else.", "My " + part + " is agony.")
                                    : pick("My " + part + " hurts.", "An ache in my " + part + " that won't go."));
        }
        int ps = psychBand(p);
        if (ps > l.psych && ready(l, K_PSY, 20)) l.add(d, THINK, ps == 2
                ? pick("The trees are talking about me.", "They're putting something in the food.", "I am being watched from the forest.")
                : pick("I heard my name in the wind.", "The others are whispering about me, I'm sure of it."));
    }

    public String worstPart(int p) {
        int best = -1, bestHp = Integer.MAX_VALUE, base = p * Body.NPARTS;
        for (int i = 0; i < Body.NPARTS; i++) {
            int v = w.hp[base + i];
            if (v == 0 || Body.PARTS[i].pain() == 0) continue;
            if (v < bestHp) { bestHp = v; best = i; }
        }
        return best < 0 || bestHp >= HP_MAX ? "head" : Body.PARTS[best].name().toLowerCase();
    }

    // =====================================================================================
    //  SEASONS AND IDLE MUSINGS
    // =====================================================================================
    public void seasonThought(Life l, int p, int season, int yrs) {
        int d = w.day;
        int perPerson = w.wood / Math.max(1, w.popCount);
        long store = w.food / Math.max(1, (long) w.popCount * RATION);
        switch (season) {
            case 0 -> l.add(d, THINK, perPerson < WOOD_TARGET / 2 ? pick("Winter, and the woodpile is too small.", "Snow coming and not enough wood. I'm afraid.")
                    : store < 60 ? pick("Winter. The store won't last until spring.", "A hungry winter ahead.")
                    : pick("Winter. At least the store is full.", "Snow on the ground. We'll sit close by the fire."));
            case 1 -> l.add(d, THINK, pick("Spring! Green shoots everywhere.", "The days are longer. We made it through.", "Birdsong in the mornings again."));
            case 2 -> l.add(d, THINK, pick("Summer. The berries are coming.", "Hot days. Good for gathering.", "Long light evenings."));
            default -> l.add(d, THINK, pick("Autumn. Nuts and mushrooms in the woods.", "The leaves are turning. Time to store food.", "Cold mornings already."));
        }
    }

    public void muse(Life l, int p, int yrs) {
        int d = w.day, place = Places.ofPerson(w, p), r = rng.below(6);
        String here = places.name[place];
        if (r == 0) {
            int s = wild.pick(place, rng);
            if (s >= 0) { l.add(d, THINK, sighting(s, here)); return; }
        }
        if (r == 1) {
            List<Integer> kids = children(p);
            if (!kids.isEmpty()) {
                int k = kids.get(rng.below(kids.size()));
                int ky = years(k);
                l.add(d, THINK, ky < 3 ? pick(name(k) + " is learning to walk.", name(k) + " cried all night.")
                        : ky < 15 ? pick(name(k) + " is growing so fast.", name(k) + " was naughty again today.", "Watched " + name(k) + " play by the stream.")
                        : pick("Proud of " + name(k) + ".", name(k) + " works as hard as anyone now.", "I worry about " + name(k) + "."));
                return;
            }
            if (isParent(w.mother[p], l.motherUid) && yrs < 30) {
                l.add(d, THINK, pick("Mother looks tired.", "I should help " + l.motherName + " more.", l.motherName + " told me stories about the old forest."));
                return;
            }
        }
        if (r == 2) {
            int pct = Places.treePct(w, place);
            l.add(d, THINK, pct < 10 ? pick(here + " is all stumps now.", "Hardly a tree left in " + here + ".")
                    : pct > 60 ? pick("The trees in " + here + " are so tall.", "Dark and quiet in " + here + ".")
                    : pick(here + " smells of pine resin.", "Good open ground in " + here + "."));
            return;
        }
        if (r == 3 && w.outT < -500) { l.add(d, THINK, pick("Bitter cold today. Frost on everything.", "The stream is frozen.")); return; }
        if (r == 3 && w.outT > 2500) { l.add(d, THINK, pick("Too hot to work.", "Sweat in my eyes all day.")); return; }
        if (r == 4 && yrs >= 50) {
            l.add(d, THINK, pick("My knees aren't what they were.", "I remember when the camp was smaller.", "How many winters do I have left?"));
            return;
        }
        int m = moodBand(p);
        l.add(d, THINK, m <= 1 ? pick("I sat alone by the fire.", "Nothing tastes of anything.")
                : m >= 3 ? pick("Sang while I worked.", "The others make me laugh.", "Watched the stars a long time.")
                : pick("Ordinary day.", "Mended my shoes.", "Sharpened my knife by the fire.", "Listened to the old ones' stories."));
    }

    // =====================================================================================
    //  TEXT for the browser
    // =====================================================================================
    public static String date(int day) { return "Y" + day / 365 + " d" + String.format("%03d", day % 365); }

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
