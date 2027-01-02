package meatbox.ui;

import meatbox.build.Gathering;
import meatbox.build.Settlement;
import meatbox.build.Water;
import meatbox.tech.Items;
import meatbox.tech.Materials;
import meatbox.tech.Structures;

import meatbox.body.Body;
import meatbox.body.Bones;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.land.Places;
import meatbox.land.Wildlife;

import java.util.List;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  THOUGHTS  -  what gets written in one person's journal today, and its words.
 * =============================================================================
 *  Journal.afterDay calls these for each person, in this order:
 *    actions()        what they did: a new goal, walking on, rest, bed
 *    bodyNews()       fell ill, got better, pregnant, lost a baby
 *    feelings()       hunger, cold, tiredness, mood, worry, pain or psychosis
 *                     crossed a threshold since yesterday (the "bands")
 *    seasonThought()  the season turned
 *    muse()           now and then: animals, children, trees, weather, age
 *
 *  ready(l, K_xxx, days) keeps a kind of thought from repeating too often.
 *  Wording is drawn from the journal's own random numbers (j.pick), never
 *  the world's, so writing a journal never changes what happens.
 */
public final class Thoughts {
    final Journal j;
    final World w;
    final Rng rng;
    final Places places;
    final Wildlife wild;

    Thoughts(Journal j) { this.j = j; this.w = j.w; this.rng = j.rng; this.places = j.places; this.wild = j.wild; }

    /** A thought kind that has been had in the last `days` days stays quiet. */
    public boolean ready(Journal.Life l, int kind, int days) {
        if (w.day < l.cool[kind]) return false;
        l.cool[kind] = w.day + days;
        return true;
    }
    static final int K_HUNGER = 0, K_COLD = 1, K_TIRED = 2, K_MOOD = 3, K_ANX = 4, K_PAIN = 5, K_PSY = 6,
                     K_ILL = 7, K_WORK = 8, K_WALK = 9;

    // =====================================================================================
    //  WHAT THEY DID
    // =====================================================================================
    /** What they did today: a new job or place is news; the same job in the same place is routine. */
    public void actions(Journal.Life l, int p, int yrs) {
        int d = w.day, goal = w.mind[p * MIND_N + M_GOAL] & 0xFF, place = Places.ofPerson(w, p);
        if (l.goal == G_BED && goal != G_BED && goal != G_NONE) l.add(d, Journal.ACT, "Got out of bed at last.");
        l.goalDays[goal]++;
        boolean routine = routine(l, goal, place, d);
        monthEnd(l, d);
        if (goal != l.goal && !routine) newGoal(l, p, d, goal, place, yrs);
        else if (goal == l.goal && place != l.place && (goal == G_FORAGE || goal == G_CHOP) && l.place >= 0) walkedOn(l, d, goal, place);
        if (goal == G_FORAGE || goal == G_CHOP || goal == G_HUNT) l.lastWorkDay = d;
        if (w.killDay[p] == d && w.lastKill[p] >= 0) kill(l, p, d, place);
        if (l.goal == G_FOLLOW && goal != G_FOLLOW && yrs >= FOLLOW_AGE && yrs < FOLLOW_AGE + 1)
            l.add(d, Journal.THINK, "Big enough to wander away from mother now.");
    }

    /**
     * Routine: the same goal in the same place within a month is not news. It is
     * counted instead, and summed up once a month ("past month: gathering 12 days...").
     */
    private boolean routine(Journal.Life l, int goal, int place, int d) {
        boolean routine = goal != l.goal && goal != G_BED && goal != G_FOLLOW
                && l.seenPlace[goal] == place && d - l.seenDay[goal] < 30;
        if (goal != l.goal) { l.seenPlace[goal] = place; l.seenDay[goal] = d; }
        if (routine) l.routine++;
        return routine;
    }

    /** Every 30 days: the month's routine in one line, then start counting again. */
    private void monthEnd(Journal.Life l, int d) {
        if (d - l.monthStart < 30) return;
        if (l.routine > 0) l.add(d, Journal.ACT, monthSummary(l));
        java.util.Arrays.fill(l.goalDays, 0);
        l.routine = 0;
        l.monthStart = d;
    }

    /** A new goal today, and (sometimes) why. */
    private void newGoal(Journal.Life l, int p, int d, int goal, int place, int yrs) {
        String here = places.name[place];
        // after a short rest, going back to the same job is routine: say it briefly
        boolean back = l.goal == G_REST && goal == l.lastWork && d - l.lastWorkDay < 15;
        if (goal == G_FORAGE || goal == G_CHOP || goal == G_HUNT) l.lastWork = goal;
        switch (goal) {
            case G_FORAGE -> {
                l.add(d, Journal.ACT, (back ? "Back to gathering" : "Went out gathering food") + (place == Places.camp(w) ? " near the camp." : " in " + here + "."));
                if (!back && ready(l, K_WORK, 30)) l.add(d, Journal.THINK, whyForage(p));
            }
            case G_CHOP -> {
                l.add(d, Journal.ACT, (back ? "Back to felling trees" : "Went to fell trees") + (place == Places.camp(w) ? " near the camp." : " in " + here + "."));
                if (!back && ready(l, K_WORK, 30)) l.add(d, Journal.THINK, whyChop(p));
            }
            case G_REST -> l.add(d, Journal.ACT, "Stopped to rest at " + here + ".");
            case G_IDLE -> { if (yrs >= FOLLOW_AGE) l.add(d, Journal.ACT, "Spent the day around " + here + "."); }
            case G_CAMP -> l.add(d, Journal.ACT, yrs < 12 ? j.pick("Helped about the camp.", "Minded the little ones.", "Fetched and carried at the camp.")
                    : j.pick("Pounded and cooked food at the camp.", "Dried and smoked meat at the camp.", "Mended things at the camp.", "Minded the children at the camp."));
            case G_FOLLOW -> { if (l.goal != G_NONE) l.add(d, Journal.ACT, "Stayed close to " + (l.motherName.isEmpty() ? "mother" : l.motherName) + "."); }
            case G_BED -> l.add(d, Journal.ACT, "Took to bed at " + here + ".");
            case G_WATER -> l.add(d, Journal.ACT, (back ? "Back to carrying water" : "Went to fetch water") + " from " + waterName() + ".");
            case G_BUILD -> l.add(d, Journal.ACT, "Worked on " + buildingName() + ".");
            case G_CRAFT -> l.add(d, Journal.ACT, "Sat down to make " + craftName() + ".");
            case G_GATHER -> l.add(d, Journal.ACT, "Went to gather " + gatherName() + ".");
            case G_TRADE -> l.add(d, Journal.ACT, "Worked as " + tradeName(p) + ".");
            case G_FARM -> l.add(d, Journal.ACT, meatbox.land.Farming.season(w) ? (back ? "Back to the fields." : j.pick("Worked in the fields.", "Hoed and weeded the fields.", "Worked the crop by the camp."))
                    : meatbox.land.Farming.orchardWanted(w) > 0 ? j.pick("Planted fruit trees.", "Dug pits for young trees.", "Minded the herds.") : "Minded the herds.");
            case G_HUNT -> l.add(d, Journal.ACT, (back ? "Back to hunting" : "Went hunting") + (place == Places.camp(w) ? " near the camp." : " in " + here + "."));
            case G_SOCIAL -> l.add(d, Journal.ACT, j.pick("Spent the day with the others at " + here + ".", "Sat and talked with the others.",
                    "Visited round the camp: news, stories, laughter."));
            case G_EXPLORE -> l.add(d, Journal.ACT, "Went exploring" + (place == Places.camp(w) ? " beyond the camp." : " into " + here + "."));
            case G_STUDY -> l.add(d, Journal.ACT, w.eduYear[p] > 0 ? j.pick("Went to lectures.", "Sat over the books.", "Argued a point with the other students.") : w.sciTech[p] == 0 ? "Read and thought." : j.pick("Studied", "Worked at the notes", "Tried things out") + ", still looking for: "
                    + meatbox.tech.Techs.ALL.get(w.sciTech[p] - 1).name + ".");
            case G_NURSE -> { int pt = w.nursing[p]; l.add(d, Journal.ACT, "Sat with " + (pt != NOBODY && w.alive[pt] ? w.personName(pt) : "the sick")
                    + j.pick(", bringing water and broth.", ", keeping them warm.", ", watching over them.")); }
            default -> { }
        }
    }

    /** A kill today: what it was, and sometimes how it felt. */
    private void kill(Journal.Life l, int p, int d, int place) {
        meatbox.tech.Animals.Animal a = meatbox.land.Game.SPECIES[w.lastKill[p]];
        boolean small = a.kg < HUNT_SMALL_KG;
        l.add(d, Journal.ACT, small ? "Caught " + a.many + " in " + places.name[place] + "."
                : "Killed " + (a.one.matches("^[aeiou].*") ? "an " : "a ") + a.one + " in " + places.name[place] + ".");
        if (!small && ready(l, K_WORK, 20))
            l.add(d, Journal.THINK, a.kg >= 100 ? j.pick("Meat for everyone tonight.", "We will need help carrying it home.",
                    "The " + a.one + " fought hard. Its hide will keep someone warm.")
                    : j.pick("A good day.", "Something for the store, and a hide.", "My arm is steadier than last year."));
    }

    /** Where water comes from: the tap, the well or the river. */
    String waterName() {
        return Water.piped(w) ? "the tap" : Water.countStanding(w, "well") > 0 ? "the well" : "the river";
    }

    /** What is being built (or repaired), for a builder's thought. */
    String buildingName() {
        int b = w.houseProject >= 0 ? w.houseProject : w.workProject;
        if (b < 0) return "repairs to the houses";
        Structures.Structure s = Settlement.type(w, b);
        return "a new " + s.name.toLowerCase() + " (" + s.size() + ")";
    }

    /** What is being crafted, for a crafter's thought. */
    String craftName() {
        return w.craftItem < 0 ? "something" : "a " + Items.ALL.get(w.craftItem).name.toLowerCase();
    }

    /** The material most needed, for a gatherer's thought. */
    String gatherName() {
        int m = Gathering.mostNeeded(w);
        return m < 0 ? "materials" : Materials.SIM[m];
    }

    /** p's trade and workplace ("a smith at the forge"). */
    String tradeName(int p) {
        int j = w.job[p];
        if (j == NOBODY || !Settlement.standing(w, j)) return "a worker";
        String t = Settlement.type(w, j).prof;
        return (t.matches("^[aeiou].*") ? "an " : "a ") + t + " at the " + Settlement.type(w, j).name.toLowerCase();
    }

    /** Same job, new place: they walked on, and may see an animal. */
    private void walkedOn(Journal.Life l, int d, int goal, int place) {
        String here = places.name[place];
        l.add(d, Journal.ACT, (goal == G_FORAGE ? "Searched on into " : "Walked on to ") + here + ".");
        if (ready(l, K_WALK, 20)) {
            int s = wild.pick(place, rng);
            if (s >= 0) l.add(d, Journal.THINK, sighting(s, here));
        }
    }

    /** The month in one line: what the writer did most. */
    public String monthSummary(Journal.Life l) {
        StringBuilder sb = new StringBuilder("The past month: ");
        String[] what = {"", "gathering", "felling trees", "resting", "around camp", "with mother", "in bed",
                         "carrying water", "building", "making things", "gathering materials", "at their trade", "hunting", "farming",
                         "with the others", "exploring", "nursing the sick", "working about camp", "studying"};
        int n = 0;
        for (int g = 1; g < NGOALS; g++) {
            if (l.goalDays[g] == 0) continue;
            sb.append(n++ > 0 ? ", " : "").append(what[g]).append(' ').append(l.goalDays[g]).append(l.goalDays[g] == 1 ? " day" : " days");
        }
        return sb.append('.').toString();
    }

    /** A thought on why p is foraging: hunger, a low store, or the season. */
    public String whyForage(int p) {
        long perDay = Math.max(1, (long) w.popCount * RATION);
        long store = w.food / perDay;
        if (w.fat[p] < FAT_IMMUNE) return j.pick("My belly is empty. I have to find something.", "Hungry. There must be berries somewhere.");
        if (store < 20) return j.pick("The store is almost bare. We'll starve if nobody gathers.", "Only a few days of food left in the store.");
        if (store < 60) return j.pick("The store is getting low.", "Better gather while there is still something to find.");
        return j.pick("A good day to gather.", "Roots, nuts, berries: whatever I can carry.", "Fill the baskets before the season turns.");
    }

    /** A thought on why p is fetching wood: cold, a low woodpile, or winter coming. */
    public String whyChop(int p) {
        int target = w.popCount * meatbox.land.Climate.woodTarget(w);
        if (w.warmth[p] < WARM_OK) return j.pick("I'm freezing. We need wood for the fire.", "Cold to the bone. More wood.");
        if (w.wood < target / 4) return j.pick("The woodpile is nearly gone.", "Hardly any wood left. Winter will kill us.");
        return j.pick("We'll need wood before winter.", "The woodpile could be bigger.", "My axe arm is strong today.");
    }

    /** A line about seeing animal s in place `where`. */
    public String sighting(int s, String where) {
        meatbox.tech.Animals.Animal sp = Wildlife.SPECIES[s];
        return switch (sp.one) {
            case "wolf" -> j.pick("Heard wolves howling in " + where + ". I kept my back to a tree.", "Wolf tracks in " + where + ". Fresh.");
            case "brown bear" -> j.pick("A bear in " + where + "! I stayed well away.", "Claw marks on a tree in " + where + ". A bear lives here.");
            case "wild boar" -> j.pick("Boar have been rooting up " + where + ".", "A sow and her piglets crashed through " + where + ".");
            case "red deer", "roe deer", "elk", "aurochs", "European bison", "wild horse", "reindeer" ->
                j.pick("Saw " + sp.many + " grazing in " + where + ". If only we hunted.", "A " + sp.one + " watched me from the trees in " + where + ".");
            case "woolly mammoth" -> j.pick("Mammoths moving through " + where + ". The ground shook.", "Mammoth dung in " + where + ", still warm.");
            case "cave lion" -> j.pick("A cave lion roared near " + where + ". Nobody slept.", "Lion tracks in " + where + ".");
            case "brown hare" -> j.pick("A hare bolted across " + where + ".", "Hares everywhere in " + where + " this year.");
            case "red squirrel" -> j.pick("Squirrels chattering at me in " + where + ".", "The squirrels in " + where + " have beaten me to the nuts.");
            default -> j.pick("Saw " + (sp.one.matches("^[aeiouAEIOU].*") ? "an " : "a ") + sp.one + " in " + where + ".", "Signs of " + sp.many + " in " + where + ".");
        };
    }

    // =====================================================================================
    //  BODY NEWS: new conditions, recoveries, pregnancy
    // =====================================================================================
    public void bodyNews(Journal.Life l, int p) {
        int d = w.day, base = p * NSLOTS;
        // new conditions (id in a slot today that was not anywhere yesterday)
        for (int s = 0; s < NSLOTS; s++) {
            int id = w.affId[base + s];
            if (id == 0 || has(l.aff, id)) continue;
            Afflictions.Aff a = Afflictions.TABLE[id];
            if (a.has(Afflictions.QUIET) && j.painBand(p) < 2) continue;      // a scrape: not worth a line
            String site = site(a, w.affPart[base + s]);
            boolean injury = a.cat == Afflictions.C_INJURY;
            l.add(d, Journal.EVENT, (injury ? "Injured: " : "Began to suffer from ") + a.name + (site.isEmpty() ? "" : " (" + site + ")") + ".");
            if (ready(l, K_ILL, 6) && j.years(p) >= 5) l.add(d, Journal.THINK, illThought(a, site));
        }
        // conditions that ended (in yesterday's list, nowhere today)
        for (int s = 0; s < NSLOTS; s++) {
            int id = l.aff[s];
            if (id == 0 || hasNow(base, id)) continue;
            Afflictions.Aff a = Afflictions.TABLE[id];
            if (a.has(Afflictions.QUIET)) continue;
            l.add(d, Journal.EVENT, "Got over " + a.name + ".");
        }
        // pregnancy
        int pr = w.preg[p];
        if (l.preg > GESTATION_DAYS - 60 && pr <= GESTATION_DAYS - 60 && pr > 0) {
            l.add(d, Journal.EVENT, "Is with child.");
            l.add(d, Journal.THINK, j.pick("I'm sure of it now: a baby is coming.", "A child in the spring... or the snow.", "Another baby. I hope there's food enough."));
        }
        if (l.preg > 0 && pr <= 0) {
            boolean baby = false;
            for (int q = 0; q < w.popHi; q++) if (w.alive[q] && j.life[q] != null && j.life[q].motherUid == l.uid && w.age[q] == 0) baby = true;
            if (!baby) {
                l.add(d, Journal.EVENT, l.preg < 20 ? "The baby was born dead." : "Lost the baby.");
                l.add(d, Journal.THINK, j.pick("I had already chosen a name.", "Empty. Just empty.", "The others don't know what to say to me."));
            }
        }
    }

    /** Is id in the list? */
    public boolean has(char[] ids, int id) { for (char c : ids) if (c == id) return true; return false; }
    /** Does the person whose slots start at base have condition id now? */
    public boolean hasNow(int base, int id) { for (int s = 0; s < NSLOTS; s++) if (w.affId[base + s] == id) return true; return false; }

    /** The body part or bone a condition is in, by name ("" if none). */
    public String site(Afflictions.Aff a, int part) {
        if (a.has(Afflictions.ON_BONE)) return part < Bones.NBONES ? Bones.name(part) : "";
        return part < Body.NPARTS ? Body.PARTS[part].name() : "";
    }

    /** A thought on getting condition a (at site), by kind: injury, infection, mind... */
    public String illThought(Afflictions.Aff a, String site) {
        String s = site.isEmpty() ? "" : site.toLowerCase();
        return switch (a.cat) {
            case Afflictions.C_INJURY -> s.isEmpty() ? j.pick("That hurt.", "Clumsy. Stupid.") : j.pick("My " + s + "! That hurt.", "Something gave way in my " + s + ".");
            case Afflictions.C_INFECT -> j.pick("Hot and shivering. Something is in me.", "Fever. I need to lie by the fire.", "I feel sick all through.");
            case Afflictions.C_MENTAL -> j.pick("My head isn't right lately.", "The others look at me strangely.", "I don't feel like myself.");
            case Afflictions.C_CANCER -> j.pick("Something is growing in me. I can feel it.", "A lump that wasn't there before.");
            default -> s.isEmpty() ? j.pick("I don't feel right.", "Something is wrong with me.") : j.pick("Something is wrong with my " + s + ".", "My " + s + " doesn't feel right.");
        };
    }

    // =====================================================================================
    //  FEELINGS: band changes in hunger, cold, tiredness, mood, worry, pain, psychosis
    // =====================================================================================
    public void feelings(Journal.Life l, int p, int yrs) {
        int d = w.day;
        int h = j.hungerBand(p);
        if (h > l.hunger && h >= 2 && ready(l, K_HUNGER, 10)) l.add(d, Journal.THINK, switch (h) {
            case 2 -> j.pick("I'm getting thin.", "Always a little hungry these days.");
            case 3 -> j.pick("Hunger gnaws at me all day.", "My belt has new holes in it.", "I dream about food.");
            default -> j.pick("I'm starving. My legs shake when I stand.", "I can't remember the last real meal.");
        });
        if (h == 0 && l.hunger >= 2) l.add(d, Journal.THINK, j.pick("Eating well again. My strength is coming back.", "A full belly at last."));
        int c = j.coldBand(p);
        if (c > l.cold && c >= 1 && ready(l, K_COLD, 10)) l.add(d, Journal.THINK, switch (c) {
            case 1 -> j.pick("Chilly. I'd like to sit nearer the fire.", "The wind cuts through my furs.");
            case 2 -> j.pick("So cold I can't feel my fingers.", "Shivering all night.");
            default -> j.pick("The cold is killing me.", "I can't stop shaking. I'm so tired...");
        });
        int t = j.tiredBand(p);
        if (t > l.tired && t >= 2 && ready(l, K_TIRED, t == 3 ? 8 : 45)) l.add(d, Journal.THINK, t == 3
                ? j.pick("Worn out. I can't take another step.", "Every bone aches with tiredness.")
                : j.pick("I need a day off.", "Tired. My arms are heavy."));
        int m = j.moodBand(p);
        if (m != l.mood && ready(l, K_MOOD, 15)) {
            if (m == 0) l.add(d, Journal.THINK, j.pick("What's the point of any of it?", "Everything is grey.", "I wish I could sleep and not wake up."));
            else if (m == 1 && l.mood > 1) l.add(d, Journal.THINK, j.pick("A heavy, low day.", "I don't want to talk to anyone."));
            else if (m >= 3 && l.mood < 3) l.add(d, Journal.THINK, m == 4 ? j.pick("I feel wonderful. Like I could carry the whole forest.", "Everything is bright today!")
                                                                  : j.pick("A good day.", "Life isn't so bad.", "I laughed today."));
            else if (m == 2 && l.mood <= 1) l.add(d, Journal.THINK, j.pick("The fog is lifting a little.", "Better today."));
        }
        int a = j.anxBand(p);
        if (a > l.anx && ready(l, K_ANX, 15)) l.add(d, Journal.THINK, a == 2 ? j.pick("My heart races and I don't know why.", "Something terrible is going to happen.")
                                                                    : j.pick("I can't stop worrying.", "I keep checking the store."));
        int pn = j.painBand(p);
        if (pn > l.pain && pn >= 2 && ready(l, K_PAIN, 7)) {
            String part = worstPart(p);
            l.add(d, Journal.THINK, pn == 3 ? j.pick("The pain! I can't think of anything else.", "My " + part + " is agony.")
                                    : j.pick("My " + part + " hurts.", "An ache in my " + part + " that won't go."));
        }
        int ps = j.psychBand(p);
        if (ps > l.psych && ready(l, K_PSY, 20)) l.add(d, Journal.THINK, ps == 2
                ? j.pick("The trees are talking about me.", "They're putting something in the food.", "I am being watched from the forest.")
                : j.pick("I heard my name in the wind.", "The others are whispering about me, I'm sure of it."));
    }

    /** The name of p's most damaged body part that hurts, or "" if none. */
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
    public void seasonThought(Journal.Life l, int p, int season, int yrs) {
        int d = w.day;
        int perPerson = w.wood / Math.max(1, w.popCount);
        long store = w.food / Math.max(1, (long) w.popCount * RATION);
        switch (season) {
            case 0 -> l.add(d, Journal.THINK, perPerson < meatbox.land.Climate.woodTarget(w) / 2 ? j.pick("Winter, and the woodpile is too small.", "Snow coming and not enough wood. I'm afraid.")
                    : store < 60 ? j.pick("Winter. The store won't last until spring.", "A hungry winter ahead.")
                    : j.pick("Winter. At least the store is full.", "Snow on the ground. We'll sit close by the fire."));
            case 1 -> l.add(d, Journal.THINK, j.pick("Spring! Green shoots everywhere.", "The days are longer. We made it through.", "Birdsong in the mornings again."));
            case 2 -> l.add(d, Journal.THINK, j.pick("Summer. The berries are coming.", "Hot days. Good for gathering.", "Long light evenings."));
            default -> l.add(d, Journal.THINK, j.pick("Autumn. Nuts and mushrooms in the woods.", "The leaves are turning. Time to store food.", "Cold mornings already."));
        }
    }

    /** Now and then, a thought about nothing in particular: animals, the weather, the place. */
    public void muse(Journal.Life l, int p, int yrs) {
        int d = w.day, place = Places.ofPerson(w, p), r = rng.below(6);
        String here = places.name[place];
        if (r == 0) {
            int s = wild.pick(place, rng);
            if (s >= 0) { l.add(d, Journal.THINK, sighting(s, here)); return; }
        }
        if (r == 1) {
            List<Integer> kids = j.children(p);
            if (!kids.isEmpty()) {
                int k = kids.get(rng.below(kids.size()));
                int ky = j.years(k);
                l.add(d, Journal.THINK, ky < 3 ? j.pick(j.name(k) + " is learning to walk.", j.name(k) + " cried all night.")
                        : ky < 15 ? j.pick(j.name(k) + " is growing so fast.", j.name(k) + " was naughty again today.", "Watched " + j.name(k) + " play by the stream.")
                        : j.pick("Proud of " + j.name(k) + ".", j.name(k) + " works as hard as anyone now.", "I worry about " + j.name(k) + "."));
                return;
            }
            if (j.isParent(w.mother[p], l.motherUid) && yrs < 30) {
                l.add(d, Journal.THINK, j.pick("Mother looks tired.", "I should help " + l.motherName + " more.", l.motherName + " told me stories about the old forest."));
                return;
            }
        }
        if (r == 2) {
            int pct = Places.treePct(w, place);
            l.add(d, Journal.THINK, pct < 10 ? j.pick(here + " is all stumps now.", "Hardly a tree left in " + here + ".")
                    : pct > 60 ? j.pick("The trees in " + here + " are so tall.", "Dark and quiet in " + here + ".")
                    : j.pick(here + " smells of pine resin.", "Good open ground in " + here + "."));
            return;
        }
        if (r == 3 && w.outT < -500) { l.add(d, Journal.THINK, j.pick("Bitter cold today. Frost on everything.", "The stream is frozen.")); return; }
        if (r == 3 && w.outT > 2500) { l.add(d, Journal.THINK, j.pick("Too hot to work.", "Sweat in my eyes all day.")); return; }
        if (r == 4 && yrs >= 50) {
            l.add(d, Journal.THINK, j.pick("My knees aren't what they were.", "I remember when the camp was smaller.", "How many winters do I have left?"));
            return;
        }
        int m = j.moodBand(p);
        l.add(d, Journal.THINK, m <= 1 ? j.pick("I sat alone by the fire.", "Nothing tastes of anything.")
                : m >= 3 ? j.pick("Sang while I worked.", "The others make me laugh.", "Watched the stars a long time.")
                : j.pick("Ordinary day.", "Mended my shoes.", "Sharpened my knife by the fire.", "Listened to the old ones' stories."));
    }
}
