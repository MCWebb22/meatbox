package meatbox.mind;

import meatbox.core.World;
import meatbox.people.Personality;
import meatbox.people.Types;

import static meatbox.core.World.*;
import static meatbox.people.Personality.*;

/**
 * =============================================================================
 *  NEEDS  -  the personal needs above survival, and how personality bends choice.
 * =============================================================================
 *  Water, food and warmth are the tribe's needs (Mind.urges). On top, each person
 *  carries four meters in w.mind, 0 = met, 255 = badly missed. Which ones matter
 *  and how fast they build is personality [tune, from the type descriptions]:
 *
 *    M_SOCIAL   company. Builds 1..4 a day, fastest in strong Extraverts (and in
 *               Turbulent types, who want others' approval). A day at the camp
 *               meets a little of it; a day spent socialising meets most.
 *    M_QUIET    time alone. Builds at the camp, 1..4 a day for Introverts (barely
 *               for Extraverts); a day away working alone, resting or exploring
 *               meets it.
 *    M_NOVEL    something new. Builds 0..3 a day, fastest in Intuitive and
 *               Prospecting types (Sentinels hardly feel it); exploring meets it,
 *               hunting and starting a skilled job a little.
 *    M_ACHIEVE  something worthwhile done. Builds on idle and rest days, fastest
 *               in Judging and Turbulent types; a day's work meets some, a day at
 *               a skilled job (build, craft, trade) more.
 *
 *  Each of the 32 variants adds its own small leans (Types.Variant): a Turbulent
 *  Virtuoso tires of routine sooner, an Assertive Adventurer explores more, a
 *  Turbulent Consul needs company more.
 *
 *  Unmet needs lower mood (Psych.needs) and pull choices (Mind): company makes the
 *  "socialise" goal urgent, novelty the "explore" goal, the need for quiet favours
 *  jobs away from camp, the need to achieve favours work over idling.
 *
 *  THE GRIP: under heavy stress a person may fall "in the grip" of their inferior
 *  function (Quenk 2002) and act out of character for a while (Types.GRIP_WHAT).
 *  It starts above GRIP_IN stress (higher for Assertive people) and ends when
 *  stress falls GRIP_GAP below that. M_GRIP counts the days.
 *
 *  Nothing here draws random numbers.
 */
public final class Needs {
    private Needs() {}

    public static final int GRIP_IN = 4500, GRIP_GAP = 1500;     // [tune] stress 0..10000

    /** Why a goal was chosen (low 4 bits of M_WHY), plus flags. */
    public static final int WHY_NONE = 0, WHY_WATER = 1, WHY_FOOD = 2, WHY_COLD = 3, WHY_PROJECT = 4, WHY_STICK = 5,
            WHY_EXHAUSTED = 6, WHY_TIRED = 7, WHY_LONELY = 8, WHY_RESTLESS = 9, WHY_ACHIEVE = 10, WHY_QUIET = 11,
            WHY_IDLE = 12, WHY_WOOD = 13;
    public static final int WHY_LEAN = 16;      // flag: their personality leans to this job (goal % >= 115)
    public static final int WHY_GRIP = 32;      // flag: in the grip today

    /** Types.W_ column for a goal, or -1. */
    public static int col(int goal) {
        return switch (goal) {
            case G_WATER -> Types.W_WATER; case G_FORAGE -> Types.W_FORAGE; case G_HUNT -> Types.W_HUNT;
            case G_FARM -> Types.W_FARM; case G_CHOP -> Types.W_CHOP; case G_BUILD -> Types.W_BUILD;
            case G_CRAFT -> Types.W_CRAFT; case G_GATHER -> Types.W_GATHER; case G_TRADE -> Types.W_TRADE;
            case G_SOCIAL -> Types.W_SOCIAL; case G_EXPLORE -> Types.W_EXPLORE;
            default -> -1;
        };
    }

    /** Jobs done away from the camp, alone or nearly. */
    public static boolean solitary(int goal) {
        return goal == G_FORAGE || goal == G_HUNT || goal == G_CHOP || goal == G_GATHER || goal == G_EXPLORE || goal == G_WATER;
    }

    /**
     * How much person p leans to a goal today, in percent: their type's goal %,
     * Assertive boldness for hunting and exploring, the need for quiet (away from
     * camp), and the grip. 100 = no lean.
     */
    public static int weight(World w, int p, Types.Type t, int goal) {
        int c = col(goal);
        if (c < 0 || Personality.OFF) return 100;
        int pct = t.goal()[c];
        if (goal == G_SOCIAL) pct += Personality.variant(w, p).social();          // the variant only matters for these two
        else if (goal == G_EXPLORE) pct += Personality.variant(w, p).explore();
        int mb = p * MIND_N;
        if (goal == G_HUNT || goal == G_EXPLORE) pct += lean(w, p, AX_A) / 8;              // bolder when Assertive
        int quiet = w.mind[mb + M_QUIET] & 0xFF;
        if (solitary(goal)) pct += quiet / 6; else if (goal != G_WATER) pct -= quiet / 8;     // up to +42 / -31
        int ach = w.mind[mb + M_ACHIEVE] & 0xFF;
        if (goal != G_SOCIAL && goal != G_EXPLORE) pct += ach / 10;                          // anything worthwhile
        if ((w.mind[mb + M_GRIP] & 0xFF) > 0) pct = pct * grip(t.grip(), goal) / 100;
        return Math.max(20, pct);
    }

    /** How the grip bends a goal, percent. */
    static int grip(int kind, int goal) {
        boolean work = goal != G_SOCIAL && goal != G_EXPLORE;
        return switch (kind) {
            case Types.GRIP_SE -> goal == G_HUNT || goal == G_EXPLORE ? 160 : work ? 80 : 100;          // reckless sensation
            case Types.GRIP_NE -> goal == G_WATER || goal == G_FORAGE || goal == G_CHOP ? 140 : goal == G_SOCIAL ? 60 : 100;   // hoard against disaster
            case Types.GRIP_SI -> goal == G_SOCIAL || goal == G_EXPLORE ? 40 : 75;                        // withdraw, everything heavy
            case Types.GRIP_NI -> goal == G_SOCIAL ? 40 : goal == G_EXPLORE ? 60 : 100;                   // dark forebodings, distrust
            case Types.GRIP_TE -> work ? 135 : 50;                                                        // compulsive work
            case Types.GRIP_TI -> goal == G_SOCIAL ? 55 : goal == G_CRAFT ? 130 : 100;                    // cold, nit-picking
            case Types.GRIP_FE -> goal == G_SOCIAL ? 170 : 90;                                           // needs reassurance
            default -> goal == G_SOCIAL ? 50 : work ? 85 : 100;                                           // GRIP_FI: hurt, withdrawn
        };
    }

    /** The urge to socialise and to explore, 0..255, from the needs and the type. */
    public static int socialUrge(World w, int p, Types.Type t) {
        if (Personality.OFF) return 0;
        int need = w.mind[p * MIND_N + M_SOCIAL] & 0xFF;
        int e = eff(w, p, AX_E);                                   // 0..255
        return clamp(need * (96 + e / 2) / 160 * weight(w, p, t, G_SOCIAL) / 100);
    }

    /** The urge to explore: p's unmet need for novelty, by their personality's weight for exploring. */
    public static int exploreUrge(World w, int p, Types.Type t) {
        if (Personality.OFF) return 0;
        int need = w.mind[p * MIND_N + M_NOVEL] & 0xFF;
        return clamp(need * weight(w, p, t, G_EXPLORE) / 100);
    }

    /**
     * After the day: the needs build or are met by what they did.
     *   goal   today's goal      worked  they did the work, not only walked
     *   camp   they ended the day at the camp
     *   fresh  a new job or a new place today (not routine)
     */
    public static void afterDay(World w, int p, int goal, boolean worked, boolean camp, boolean fresh) {
        int mb = p * MIND_N;
        int e = eff(w, p, AX_E), n = eff(w, p, AX_N), j = eff(w, p, AX_J);
        int turb = Personality.turbulence(w, p);                       // 0..100
        int social = w.mind[mb + M_SOCIAL] & 0xFF, quiet = w.mind[mb + M_QUIET] & 0xFF;
        int novel = w.mind[mb + M_NOVEL] & 0xFF, ach = w.mind[mb + M_ACHIEVE] & 0xFF;

        // company: builds everywhere, met by the camp and by socialising
        social += 1 + e * 3 / 255 + (turb > 60 ? 1 : 0);
        if (goal == G_SOCIAL) social -= 70;
        else if (camp && (goal == G_BUILD || goal == G_CRAFT || goal == G_TRADE || goal == G_FARM || goal == G_CAMP)) social -= 20;   // working alongside others
        else if (camp) social -= 12;                                                       // evenings round the fire
        // quiet: builds at the camp for introverts; met away from it
        if (camp || goal == G_SOCIAL) quiet += (255 - e) * 4 / 255 + (goal == G_SOCIAL ? 2 : 0);
        else quiet -= goal == G_EXPLORE ? 40 : 12;
        if (goal == G_REST) quiet -= 6;
        // novelty: builds a little every day, fastest for N and P types (the same camp,
        // the same paths); exploring meets it, hunting and a new skilled job a little
        novel += Math.max(0, (n + (255 - j)) * 3 / 510 + Personality.variant(w, p).novel());
        if (goal == G_EXPLORE) novel -= 80;
        else if (goal == G_HUNT) novel -= 6;
        else if (fresh && (goal == G_BUILD || goal == G_CRAFT || goal == G_TRADE || goal == G_GATHER || goal == G_FARM)) novel -= 8;
        // achievement: builds when nothing gets done; met by work
        if (goal == G_CAMP) ach -= 3;                                                      // light work about the camp: something done
        else if (!worked && goal != G_SOCIAL) ach += 1 + (j * 2 / 255) + turb / 50;
        if (worked) ach -= goal == G_BUILD || goal == G_CRAFT || goal == G_TRADE ? 16 : 9;

        w.mind[mb + M_SOCIAL] = (byte) clamp(social);
        w.mind[mb + M_QUIET] = (byte) clamp(quiet);
        w.mind[mb + M_NOVEL] = (byte) clamp(novel);
        w.mind[mb + M_ACHIEVE] = (byte) clamp(ach);
    }

    /** Into or out of the grip, by today's stress. Called from Psych each day. */
    public static void grip(World w, int p) {
        int mb = p * MIND_N;
        int in = GRIP_IN + lean(w, p, AX_A) * 12;                 // Assertive people hold out longer
        int s = Personality.OFF ? 0 : w.stress[p], g = w.mind[mb + M_GRIP] & 0xFF;
        if (g == 0 && s >= in) g = 1;
        else if (g > 0 && s < in - GRIP_GAP) g = 0;
        else if (g > 0 && g < 255) g++;
        w.mind[mb + M_GRIP] = (byte) g;
    }

    /** The most pressing personal need: 0 company, 1 quiet, 2 novelty, 3 achievement; -1 none over 120. */
    public static int topNeed(World w, int p) {
        int mb = p * MIND_N, best = -1, top = 120;
        int[] v = {w.mind[mb + M_SOCIAL] & 0xFF, w.mind[mb + M_QUIET] & 0xFF, w.mind[mb + M_NOVEL] & 0xFF, w.mind[mb + M_ACHIEVE] & 0xFF};
        for (int i = 0; i < 4; i++) if (v[i] > top) { top = v[i]; best = i; }
        return best;
    }
    public static final String[] NEED_NAME = {"company", "time alone", "something new", "to get something done"};

    /** Clamps v to 0..255. */
    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
}
