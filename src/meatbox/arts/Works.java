package meatbox.arts;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.society.Culture;
import meatbox.society.Society;
import meatbox.weather.Disasters;

import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  WORKS  -  every work of art: who made it, what it is about, whether it lives.
 * =============================================================================
 *  A work is a slot in the wk... arrays of World (Work numbers are never seen by
 *  the player). WHAT IT IS ABOUT comes from its maker's life and the band's
 *  memory: someone newly widowed makes a lament, a hunter sings of a kill, a
 *  flood in living memory gives a tale of the flood, a killing a song of blood.
 *
 *  MEANING: a tale or song also carries a lesson, its maker's strongest view
 *  (Culture traits). About 70 % of forager stories teach how to behave toward
 *  others [src Smith et al. 2017, 89 stories]; hearers lean that way a little.
 *
 *  When all MAX slots are full a new work takes the place of one long lost.
 */
public final class Works {
    private Works() {}

    public static final int MAX = 1024, NONE = 0xFFFF;

    // what a work is about (wkTheme)
    public static final int T_LAMENT = 0, T_LOVE = 1, T_HUNT = 2, T_WAR = 3, T_DISASTER = 4, T_LEADER = 5, T_LAND = 6,
            T_ANIMAL = 7, T_SPIRIT = 8, T_CHILD = 9, T_TRICKSTER = 10, NT = 11;
    public static final String[] THEME = {"the dead", "love", "the hunt", "war", "disaster", "great leaders", "the land",
            "animals", "spirits", "children", "a trickster"};
    static final String[] LAND = {"river", "hills", "first snow", "long road", "morning star", "north wind", "tall pines", "spring thaw", "marsh lights", "autumn mist"};
    static final String[] TRICK = {"the Fox and the Moon", "the Raven Who Stole Fire", "the Hare's Bargain", "the Lazy Son-in-Law", "the Man Who Married a Bear", "the Two Liars", "the Wolf at the Feast"};

    /** p makes a new work. Returns its slot, or -1 if there is no room. */
    public static int make(World w, int p) { return make(w, p, false); }

    /** The same; brought = an old piece p learned from their own people, so it is not about p's life and p did not make it. */
    public static int make(World w, int p, boolean brought) {
        Rng r = w.artRng;
        int form = pickForm(w, r);
        int k = slot(w);
        if (form < 0 || k < 0) return -1;
        Forms.Form f = Forms.ALL[form];
        w.wkForm[k] = (byte) form;
        w.wkBorn[k] = w.day;
        w.wkEnd[k] = 0;
        w.wkGood[k] = (byte) Math.max(5, Math.min(100, Arts.gift(w, p) * 6 / 10 + w.artSkill[p] * 3 / 10 + r.below(40) - 12));
        w.wkMakerSer[k] = brought ? 0 : w.serial[p];
        w.wkMaker[k] = Society.OFF ? w.personName(p) : brought ? Society.nameOf(w, w.origin[p] == 0 ? -1 : (w.origin[p] & 0xFF) - 1, r.below(1 << 30), r.below(2) == 0) + " of old" : Society.who(w, p);
        w.wkHeard[k] = 0;
        w.wkLast[k] = -9999;
        w.wkWritten[k] = false;
        w.wkBand[k] = -1;
        w.wkDis[k] = -1;
        lesson(w, k, p);
        for (int t = 0; t < 5; t++) { subject(w, k, p, r, brought); if (!taken(w, k)) break; }   // a few tries for a title nobody uses
        w.wkHolders[k] = 0;
        w.worksMade++;
        if (!f.made()) Arts.learn(w, p, k, 100);
        return k;
    }

    /** A form the band can make today, by weight. */
    static int pickForm(World w, Rng r) {
        int sum = 0;
        for (Forms.Form f : Forms.ALL) if (f.open(w.known)) sum += f.weight();
        int x = r.below(Math.max(1, sum));
        for (int i = 0; i < Forms.N; i++) if (Forms.ALL[i].open(w.known) && (x -= Forms.ALL[i].weight()) < 0) return i;
        return -1;
    }

    /** A free slot, or the one lost longest ago; -1 if every work is still alive. */
    static int slot(World w) {
        if (w.nWorks < MAX) return w.nWorks++;
        int best = -1;
        for (int k = 0; k < MAX; k++) if (w.wkEnd[k] != 0 && (best < 0 || w.wkEnd[k] < w.wkEnd[best])) best = k;
        return best;
    }

    /** Is work k still alive: remembered, standing, or written down? */
    public static boolean alive(World w, int k) { return k >= 0 && k < w.nWorks && w.wkEnd[k] == 0; }

    /** The view its maker holds most strongly, as the work's lesson: a trait and a direction (0 = none). */
    static void lesson(World w, int k, int p) {
        int best = -1, far = 40;
        if (!Society.OFF)
            for (int t = 0; t < Culture.C_MARK0; t++) {
                int d = Culture.of(w, p, t) - 128;
                if (Math.abs(d) > far) { far = Math.abs(d); best = t; }
            }
        w.wkTrait[k] = (byte) (best < 0 || w.artRng.below(100) >= 70 ? -1 : best);
        w.wkLean[k] = (byte) (best < 0 ? 0 : Integer.signum(Culture.of(w, p, best) - 128));
    }

    /** What it is about, from the maker's life first and the band's memory second; sets the theme and the title. */
    static void subject(World w, int k, int p, Rng r, boolean brought) {
        w.wkDis[k] = -1;
        String f = Forms.ALL[w.wkForm[k]].name();
        String F = Character.toUpperCase(f.charAt(0)) + f.substring(1);
        int roll = brought ? 100 : r.below(100);                               // 100 = none of the subjects from life
        int dis = -1;                                                           // the disaster freshest in memory (within 30 years)
        for (int d = 0; d < Disasters.NK; d++)
            if (w.disDay[d] > 0 && w.day - w.disDay[d] < 30 * 365 && (dis < 0 || w.disDay[d] > w.disDay[dis])) dis = d;
        int sp = Society.OFF ? NOBODY : meatbox.society.Bonds.spouseOf(w, p);
        int theme;
        String title;
        if (w.widowDay[p] > 0 && w.day - w.widowDay[p] < 3 * 365 && roll < 60) {
            theme = T_LAMENT;
            title = "Lament for the " + (w.sex[p] == meatbox.core.Config.SEX_F ? "Husband" : "Wife") + " of " + w.personName(p);
        } else if (dis >= 0 && roll < (w.day - w.disDay[dis] < 3 * 365 ? 45 : 15)) {
            theme = T_DISASTER;
            w.wkDis[k] = (byte) dis;
            title = F + " of the " + cap(Disasters.NAME[dis]);
        } else if (w.killDay[p] >= 0 && w.day - w.killDay[p] < 365 && w.lastKill[p] >= 0 && roll < 60) {
            theme = T_HUNT;
            title = F + " of " + w.personName(p) + " and the " + cap(meatbox.land.Game.SPECIES[w.lastKill[p]].one.replaceFirst("^an? ", ""));
        } else if (!Society.OFF && w.usLoss > 0 && roll < 70) {
            theme = T_WAR;
            title = F + " of the Fallen";
        } else if (sp != NOBODY && w.day - w.marriedDay[p] < 4 * 365 && roll < 75) {
            theme = T_LOVE;
            title = F + " for " + w.personName(sp);
        } else if (!Society.OFF && roll < 25 && !w.leaderName.isEmpty()) {
            theme = T_LEADER;
            title = F + " of " + w.leaderName;
        } else {
            theme = switch (r.below(5)) { case 0 -> T_LAND; case 1 -> T_ANIMAL; case 2 -> T_SPIRIT; case 3 -> T_CHILD; default -> T_TRICKSTER; };
            title = switch (theme) {
                case T_LAND -> F + " of the " + cap(LAND[r.below(LAND.length)]);
                case T_ANIMAL -> F + " of the " + cap(animal(w, r));
                case T_SPIRIT -> F + " of the Spirit in the " + cap(LAND[r.below(LAND.length)]);
                case T_CHILD -> f.equals("song") ? "Cradle Song" + (brought ? " of the Old People" : " of " + w.personName(p)) : F + " of the Lost Child";
                default -> TRICK[r.below(TRICK.length)].replaceFirst("^the", "The");
            };
        }
        w.wkTheme[k] = (byte) theme;
        w.wkTitle[k] = title;
    }

    /** Does another living work already have k's title? */
    static boolean taken(World w, int k) {
        for (int j = 0; j < w.nWorks; j++) if (j != k && w.wkEnd[j] == 0 && w.wkTitle[k].equals(w.wkTitle[j])) return true;
        return false;
    }

    /** An animal that lives here now. */
    static String animal(World w, Rng r) {
        int year = meatbox.build.Research.calendar(w), s = 0;
        for (int i = 0; i < 20; i++) {
            s = r.below(meatbox.land.Game.NS);
            if (meatbox.land.Game.SPECIES[s].presentIn(year)) break;
        }
        return meatbox.land.Game.SPECIES[s].one.replaceFirst("^an? ", "");
    }

    /** Each Word With a Capital. */
    static String cap(String s) {
        StringBuilder b = new StringBuilder();
        for (String x : s.split(" ")) if (!x.isEmpty()) b.append(b.length() == 0 ? "" : " ").append(Character.toUpperCase(x.charAt(0))).append(x.substring(1));
        return b.toString();
    }

    /** Work k is gone for good. */
    static void lose(World w, int k, String why) {
        w.wkEnd[k] = Math.max(1, w.day);
        w.worksLost++;
        if (w.wkHeard[k] >= 300 || w.day - w.wkBorn[k] > 200 * 365) {              // only the loss of something loved or very old is noticed
            String text = "\"" + w.wkTitle[k] + "\" is lost: " + why;
            if (Society.OFF) w.log(text); else Society.history(w, Society.H_ART, NOBODY, text);
        }
    }

    /** "a song", "an epic". */
    static String a(String s) { return ("aeiou".indexOf(s.charAt(0)) >= 0 ? "an " : "a ") + s; }

    /** One line about work k: title, form, maker, age. */
    public static String line(World w, int k) {
        return String.format("\"%s\", %s about %s by %s%s, %d years old%s", w.wkTitle[k], a(Forms.ALL[w.wkForm[k]].name()), THEME[w.wkTheme[k]],
                w.wkMaker[k], w.wkBand[k] >= 0 ? " (from another band)" : "", (w.day - w.wkBorn[k]) / 365,
                Forms.ALL[w.wkForm[k]].made() ? "" : ", known by " + w.wkHolders[k] + (w.wkWritten[k] ? ", written down" : ""));
    }
}
