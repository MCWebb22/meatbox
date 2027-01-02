package meatbox.ui;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.mind.Needs;
import meatbox.people.Names;
import meatbox.people.Personality;
import meatbox.people.Types;

import static meatbox.core.World.*;

/**
 * =============================================================================
 *  MIND LOG  -  the thought log: what each person did, why, and how they felt.
 * =============================================================================
 *  Every day, for every person with a journal, record() packs one int:
 *
 *      bits  0..4   goal (World.G_*)
 *      bits  5..11  why (Needs.WHY_* and its flags: leaning, in the grip)
 *      bits 12..14  most pressing personal need + 1 (0 = none)
 *      bits 15..22  mood, (PSY_MOOD + 10000) / 80     0..250
 *      bits 23..29  stress / 80                        0..125
 *
 *  The last LOG_DAYS days are kept day by day (a ring), and each 30 days of the
 *  whole life is summed into one month line (mood, stress, the main job, days
 *  in the grip), so the browser can draw a life's mood and show its days.
 *
 *  thoughts() adds personality-flavoured lines to the journal: why they chose
 *  today's job, a personal need coming to a head (company, quiet, something
 *  new, something done), falling into and out of the grip of the inferior
 *  function, Turbulent rumination and Assertive calm, and musings in the voice
 *  of their dominant function.
 *
 *  Like the journal it only reads the world; wording comes from the journal's
 *  own random numbers.
 */
public final class MindLog {
    public static final int LOG_DAYS = 730, MONTH = 30;
    static final int K_WHY = 10, K_NEED = 11, K_GRIP = 12, K_RUMINATE = 13, K_VOICE = 14;

    final Journal j;
    final World w;
    final Rng rng;

    MindLog(Journal j) { this.j = j; this.w = j.w; this.rng = j.rng; }

    // =====================================================================================
    //  RECORDING
    // =====================================================================================
    public static int pack(int goal, int why, int need, int mood, int stress) {
        int m = Math.max(0, Math.min(250, (mood + 10000) / 80)), s = Math.max(0, Math.min(125, stress / 80));
        return (goal & 31) | (why & 127) << 5 | (need + 1 & 7) << 12 | m << 15 | s << 23;
    }
    /** Goal from a packed day record. */
    public static int goal(int r)   { return r & 31; }
    /** Why-bits from a packed day record. */
    public static int why(int r)    { return r >>> 5 & 127; }
    /** The unmet personal need (-1 = none) from a packed day record. */
    public static int need(int r)   { return (r >>> 12 & 7) - 1; }
    /** Mood (-10000..10000, steps of 80) from a packed day record. */
    public static int mood(int r)   { return (r >>> 15 & 255) * 80 - 10000; }
    /** Stress (0..10160, steps of 80) from a packed day record. */
    public static int stress(int r) { return (r >>> 23 & 127) * 80; }

    /** Today's line in the log, and the month's running sums. */
    public void record(Journal.Life l, int p) {
        int mb = p * MIND_N, goal = w.mind[mb + M_GOAL] & 0xFF;
        int why = goal == G_BED || goal == G_FOLLOW || goal == G_NONE ? 0 : w.mind[mb + M_WHY] & 0x7F;
        int mood = w.psy[p * NPSY + PSY_MOOD], stress = w.stress[p];
        int r = pack(goal, why, Needs.topNeed(w, p), mood, stress);
        l.log[w.day % LOG_DAYS] = r;
        l.logDay = w.day;
        if (l.logN < LOG_DAYS) l.logN++;
        if (l.mStart < 0) l.mStart = w.day;
        l.mGoal[goal]++; l.mMood += mood; l.mStress += stress; l.mDays++;
        if (w.mind[mb + M_GRIP] != 0) l.mGrip++;
        if (w.day - l.mStart >= MONTH - 1) closeMonth(l);
    }

    /** Ends a month in the log: keeps its averages (mood, stress) and most common goal. */
    void closeMonth(Journal.Life l) {
        int top = 0;
        for (int g = 1; g < NGOALS; g++) if (l.mGoal[g] > l.mGoal[top]) top = g;
        l.months.add(new int[] {l.mStart, (int) (l.mMood / l.mDays), (int) (l.mStress / l.mDays), top, l.mGrip});
        java.util.Arrays.fill(l.mGoal, 0);
        l.mMood = l.mStress = 0; l.mDays = l.mGrip = 0; l.mStart = -1;
    }

    // =====================================================================================
    //  THOUGHTS
    // =====================================================================================
    /** From age 6: the personal side of the day. */
    public void thoughts(Journal.Life l, int p, int yrs) {
        if (Personality.OFF) return;
        Types.Type t = Personality.type(w, p);
        int d = w.day, mb = p * MIND_N;
        int goal = w.mind[mb + M_GOAL] & 0xFF, why = w.mind[mb + M_WHY] & 0x7F;
        boolean turb = !Personality.assertive(w, p);
        // falling into, or coming out of, the grip
        int grip = w.mind[mb + M_GRIP] != 0 ? 1 : 0;
        if (grip == 1 && l.grip == 0) {
            l.add(d, Journal.EVENT, "Not themselves: in the grip of " + t.stack()[3] + " (" + Types.GRIP_WHAT[t.grip()].substring(Types.GRIP_WHAT[t.grip()].indexOf(':') + 2) + ").");
            if (yrs >= 10) l.add(d, Journal.THINK, gripIn(t.grip()));
        } else if (grip == 0 && l.grip == 1) {
            l.add(d, Journal.EVENT, "Back to their old self.");
            if (yrs >= 10) l.add(d, Journal.THINK, gripOut(t.stack()[0]));
        }
        if (yrs < 10) return;
        // why today's job, when it is a new one (the action line is already written)
        if (goal != l.goal && goal != G_BED && goal != G_FOLLOW && goal != G_NONE && ready(l, K_WHY, 12)) {
            String s = whyLine(p, t, goal, why);
            if (s != null) l.add(d, Journal.THINK, s);
        }
        // a personal need coming to a head
        int need = Needs.topNeed(w, p);
        if (need >= 0 && need != l.need && ready(l, K_NEED, 20)) l.add(d, Journal.THINK, needLine(p, need));
        // stress: Turbulent people ruminate, Assertive ones shrug
        int s = w.stress[p];
        if (s >= 3000 && ready(l, K_RUMINATE, turb ? 25 : 60))
            l.add(d, Journal.THINK, turb ? j.pick("Did I do it wrong? I keep going over it.", "They must think I'm useless.",
                    "I should be doing more. Everyone else copes.", "I lie awake listing what could go wrong.",
                    "Was that a look? What did I say?")
                    : j.pick("Hard times. They pass.", "Worrying won't fill the store.", "I've come through worse.",
                    "One thing at a time."));
        // now and then, a thought in the voice of their dominant function
        if (rng.below(40) == 0 && ready(l, K_VOICE, 30)) l.add(d, Journal.THINK, voice(t.stack()[0], p));
    }

    /** Has the cool-down for this kind of thought passed? If so, starts a new one of `days`. */
    boolean ready(Journal.Life l, int kind, int days) {
        if (w.day < l.cool[kind]) return false;
        l.cool[kind] = w.day + days;
        return true;
    }

    /** A thought on why p chose goal: their liking for it, the grip, or their type's way. */
    String whyLine(int p, Types.Type t, int goal, int why) {
        boolean lean = (why & Needs.WHY_LEAN) != 0, grip = (why & Needs.WHY_GRIP) != 0;
        int e = Personality.eff(w, p, Personality.AX_E);
        if (grip) return switch (t.grip()) {
            case Types.GRIP_SE -> j.pick("To blazes with the plan. I want to be out there.", "Why not? Let's see what happens.");
            case Types.GRIP_NE -> j.pick("We have to get ready. Something bad is coming.", "Store up while we can. You never know.");
            case Types.GRIP_SI -> j.pick("I just want everyone to leave me alone.", "My body aches. Everything is an effort.");
            case Types.GRIP_NI -> j.pick("Nobody tells me what they're really planning.", "It's all going to end badly, I can feel it.");
            case Types.GRIP_TE -> j.pick("If I don't do it, nobody will do it right.", "Work. Work is the only thing that helps.");
            case Types.GRIP_TI -> j.pick("They're all doing it wrong.", "None of it makes sense. I'll fix my own corner.");
            case Types.GRIP_FE -> j.pick("Do they even like me? I need to be with them.", "I can't bear being on my own today.");
            default -> j.pick("Nobody sees what I do for them.", "Leave me be. I'll manage on my own.");
        };
        switch (why & 15) {
            case Needs.WHY_LONELY: return e >= 128 ? j.pick("Too long on my own. I want voices around me.", "A day with the others. I've missed them.", "Stories by the fire tonight.")
                                                  : j.pick("Even I need company sometimes.", "I'll sit with the others a while.");
            case Needs.WHY_RESTLESS: return j.pick("Same paths, same faces. I want to see what's over the ridge.", "Something new today. I'll go and look.",
                                                  "I've never been past the far stream.");
            case Needs.WHY_QUIET: return j.pick("Too many people. I need quiet.", "A day to myself.", "The noise of the camp wears me out.");
            case Needs.WHY_ACHIEVE: return j.pick("I want something to show for my days.", "Idle hands. Let me make something.", "Time I did something worthwhile.");
            case Needs.WHY_TIRED: return null;     // the feelings already say it
            case Needs.WHY_STICK: return null;
            default: break;
        }
        if (lean) return switch (goal) {
            case G_HUNT -> j.pick("I'm good at this, and I like the chase.", "Out after game. That's where I belong.");
            case G_CRAFT -> j.pick("I like making things well.", "Give me a quiet bench and good tools.");
            case G_BUILD -> j.pick("Let's get it built properly.", "A good wall stands for a lifetime.");
            case G_TRADE -> j.pick("My trade, my craft.", "People rely on me for this.");
            case G_FARM -> j.pick("The fields need tending, and I like tending them.", "Steady work. I like seeing things grow.");
            case G_FORAGE -> j.pick("I know where the best patches are.", "Out in the woods: suits me.");
            case G_CHOP -> j.pick("Hard work, honest work.", "I like the swing of the axe.");
            case G_WATER -> j.pick("Someone has to keep the jars full.", "The walk to the water clears my head.");
            case G_GATHER -> j.pick("Good stone, good clay. I know where to look.", "Gathering for the others.");
            default -> null;
        };
        return null;
    }

    /** A thought on an unmet personal need (company, quiet, novelty, achievement), by Extraversion. */
    String needLine(int p, int need) {
        boolean ext = Personality.high(w, p, Personality.AX_E);
        return switch (need) {
            case 0 -> ext ? j.pick("I haven't really talked to anyone for days.", "I miss the noise and the laughing.")
                          : j.pick("Lonely, if I'm honest.", "I'd like one good talk with someone.");
            case 1 -> j.pick("Everybody wants something from me. I need some peace.", "Too many voices. My head is full.", "I need to be alone a while.");
            case 2 -> j.pick("Every day the same.", "Bored. I need something new.", "The same paths, over and over.");
            default -> j.pick("What have I done with my days?", "I feel useless sitting about.", "I need to get something done.");
        };
    }

    /** A thought going into the grip of the inferior function. */
    String gripIn(int kind) {
        return switch (kind) {
            case Types.GRIP_SE -> j.pick("I ate too much and I don't care.", "I want to do something wild.", "Everything is too loud and too bright.");
            case Types.GRIP_NE -> j.pick("What if the river floods? What if the store rots?", "Every cough is the plague. Every cloud a storm.");
            case Types.GRIP_SI -> j.pick("My back, my teeth, my knees. I'm falling apart.", "I can't face anyone today.");
            case Types.GRIP_NI -> j.pick("They're planning something without me.", "Nothing good is coming. I can see it.");
            case Types.GRIP_TE -> j.pick("Useless, all of them. I'll do it myself.", "If I stop working I'll fall apart.");
            case Types.GRIP_TI -> j.pick("That's wrong. And that. And that.", "I can't think straight. Nothing adds up.");
            case Types.GRIP_FE -> j.pick("I shouted at them. I don't know why.", "Does anyone here care about me?");
            default -> j.pick("They don't appreciate anything I do.", "I cried and couldn't say why.", "So angry, and I don't know at what.");
        };
    }

    /** A thought coming out of the grip. */
    String gripOut(String dom) {
        return j.pick("Like waking from a fever. I'm myself again.", "I don't know what came over me.",
                "Better. I owe some people an apology.", dom.startsWith("T") ? "Thinking clearly again." : dom.startsWith("F") ? "I can feel what matters again."
                : dom.startsWith("N") ? "I can see the shape of things again." : "Back on my feet, eyes open.");
    }

    /** A musing in the voice of the dominant function (Ni Ne Si Se Ti Te Fi Fe). */
    String voice(String f, int p) {
        String kin = j.isParent(w.mother[p], j.life[p].motherUid) ? j.name(w.mother[p]) : "the old ones";
        return switch (f) {
            case "Ni" -> j.pick("I can see how this year will go.", "There's a pattern in it all, if you look long enough.", "In ten winters this camp will be a village.");
            case "Ne" -> j.pick("What if we dammed the stream?", "So many things we could try.", "I had three new ideas before breakfast.");
            case "Si" -> j.pick("We did it this way last year, and it worked.", "I remember when " + kin + " taught me this.", "The old ways are the safe ways.");
            case "Se" -> j.pick("Smell of rain coming.", "Fast water, cold and loud. I love it.", "I noticed a fox before anyone else did.");
            case "Ti" -> j.pick("There's a better way to stack the wood. I worked it out.", "Why does smoke rise? I keep wondering.", "If you think it through, it's simple.");
            case "Te" -> j.pick("We need a plan for the store, and someone in charge of it.", "Too much talk, not enough doing.", "I counted the baskets. We need more.");
            case "Fi" -> j.pick("I know what I believe in.", "It wasn't fair, what they did to " + kin + ".", "I'd rather be true than liked.");
            default -> j.pick("Everyone was happy tonight. That matters.", "I should check on " + kin + ".", "We do better when we pull together.");
        };
    }

    // =====================================================================================
    //  TEXT for the browser
    // =====================================================================================
    static final String[] SHORT = {"-", "forage", "chop", "rest", "idle", "w/mother", "in bed", "water", "build",
            "craft", "gather", "trade", "hunt", "farm", "socialise", "explore", "nurse", "camp work", "study"};
    static final String[] WHY = {"", "water needed", "food needed", "cold", "the camp's project", "kept at it",
            "exhausted", "tired", "lonely", "restless", "wants to achieve", "wants quiet", "nothing to do", "wood needed"};

    /** The why-bits in words ("water short, likes it"). */
    public static String whyText(int why) {
        String s = WHY[why & 15];
        if ((why & Needs.WHY_LEAN) != 0) s += (s.isEmpty() ? "" : ", ") + "likes it";
        if ((why & Needs.WHY_GRIP) != 0) s += (s.isEmpty() ? "" : ", ") + "in the grip";
        return s;
    }

    /** The thought log tab: who they are, needs now, mood over the life, the last days. */
    public static String format(World w, int p, Journal.Life l, int days) {
        StringBuilder sb = new StringBuilder();
        if (p >= 0 && w.alive[p]) {
            sb.append(Names.full(w, p)).append("   ").append(Names.origin(w, p)).append("\n\n");
            sb.append(Personality.describe(w, p)).append('\n');
            int mb = p * MIND_N;
            sb.append("NEEDS (0 met .. 255 badly missed)\n");
            String[] nm = Needs.NEED_NAME;
            int[] slot = {M_SOCIAL, M_QUIET, M_NOVEL, M_ACHIEVE};
            for (int i = 0; i < 4; i++) {
                int v = w.mind[mb + slot[i]] & 0xFF;
                sb.append(String.format("  %-22s %s %3d%n", nm[i], bar(v, 255, 20), v));
            }
            int g = w.mind[mb + M_GRIP] & 0xFF;
            sb.append(String.format("  stress %5d / 10000   mood %+6d%s%n%n", (int) w.stress[p], w.psy[p * NPSY + PSY_MOOD],
                    g > 0 ? "   IN THE GRIP for " + g + " days" : ""));
        }
        if (!l.months.isEmpty()) {
            sb.append("MOOD BY MONTH, one mark a month (_ low  . -  - even  ~  ^ high;  ! some days in the grip)\n");
            int from = Math.max(0, l.months.size() - 12 * 40);
            for (int i = from; i < l.months.size(); i += 72) {
                int[] first = l.months.get(i);
                sb.append(String.format("  Y%-4d ", first[0] / 365));
                for (int k = i; k < Math.min(l.months.size(), i + 72); k++) {
                    int[] m = l.months.get(k);
                    sb.append(m[4] > 0 ? '!' : "_.-~^".charAt(moodLevel(m[1])));
                }
                sb.append('\n');
            }
            sb.append('\n');
        }
        int n = Math.min(days, l.logN);
        sb.append("THE LAST ").append(n).append(" DAYS (newest first)\n");
        sb.append("  date        doing      why                              mood  stress  missing\n");
        for (int k = 0; k < n; k++) {
            int day = l.logDay - k, r = l.log[day % LOG_DAYS];
            int nd = need(r);
            sb.append(String.format("  %-10s  %-9s  %-30s  %+5d  %5d   %s%n", Journal.date(day), SHORT[goal(r)], whyText(why(r)),
                    mood(r) / 100, stress(r) / 100, nd < 0 ? "" : Needs.NEED_NAME[nd]));
        }
        return sb.toString();
    }

    /** Five levels of mood for the month line: most people sit between -4000 and +2000. */
    static int moodLevel(int m) { return m < -4000 ? 0 : m < -1500 ? 1 : m < 500 ? 2 : m < 2000 ? 3 : 4; }

    /** A text bar of `width` cells filled to v / max. */
    static String bar(int v, int max, int width) {
        int k = Math.max(0, Math.min(width, v * width / max));
        return "[" + "#".repeat(k) + ".".repeat(width - k) + "]";
    }

    /** p's age in years. */
    static int years(World w, int p) { return Config.years(w.age[p]); }
}
