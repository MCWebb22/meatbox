package meatbox.play;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.society.Society;
import meatbox.society.Ties;

import static meatbox.core.World.*;

/**
 * =============================================================================
 *  PLAY  -  what children learn from their games
 * =============================================================================
 *  PLAY TIME, in quarters of a day: a child of 3 to 14 plays all day when Mind
 *    gives them no work (company, the camp, with mother). Out gathering, a small
 *    child plays half the day and an older one a quarter, as work and play mix.
 *    None in bed or on other work. So poor years cost children their play. Forager children of 3 to 6 play for 9 to 58 % of the time, older ones
 *    less [src Lew-Levy et al. 2022, twelve societies].
 *  THREE SKILLS, 0..100, grow with play until 15 and are then kept:
 *      running   chases, climbing, wrestling: counts in races and matches
 *      aim       throwing and shooting at targets: a better hunter
 *      hands     playing house, digging and cooking in play: a better gatherer
 *    Boys play more at aim, girls more at house [src~ Lew-Levy 2018, 2022].
 *    A parent who is good at it, and playmates, make a child learn faster.
 *  PLAYMATES: each month a child plays most with someone near them in age. Small
 *    camps have few, so ages mix [src~ Konner 2005]. Play makes friends for life
 *    (society/Ties). A child with nobody to play with learns slowly.
 *
 *  Falls in play are already part of the condition "Fall" (illness/Catalogue).
 *  The average adult hunts and gathers as well as before: only the differences
 *  between people are new (AIM_MEAN, HANDS_MEAN).
 *
 *  -Dmeatbox.play=off : none of this, and no Sport. Random numbers: w.playRng.
 */
public final class Play {
    private Play() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.play"));

    public static final int RUN = 0, AIM = 1, HANDS = 2, N = 3;
    static final int FROM = 3, TO = 15;            // ages of play
    static final int FULL_TIME = 80;               // [tune] quarter days of play in a month that teach all a month can
    static final int GROW = 42;                    // [tune] chance % of a point a month in each skill, weight 1
    static final int AIM_MEAN = 55, HANDS_MEAN = 50;   // [tune] the average grown hunter's and gatherer's skill
    static final int MATE_GAP = 4;                 // [guess] years apart at which children still play as equals
    static final int FRIEND = 5;                   // [tune] warmth a month of play adds (it fades by 1 a month)

    /** p's skill k, 0..100; 50 while unknown. */
    public static int skill(World w, int p, int k) { int v = w.playSkill[p * N + k]; return v < 0 ? 50 : v; }

    /** A new person: nothing learnt, nothing known of them yet. */
    public static void clear(World w, int p) {
        for (int k = 0; k < N; k++) w.playSkill[p * N + k] = -1;
        w.playTime[p] = 0;
        w.caps[p] = 0; w.capsWon[p] = 0;
    }

    /** Called from Mind (setGoal) once a day: how much of it was play? */
    public static void today(World w, int p, int goal) {
        if (OFF || w.age[p] < FROM * 365 || w.age[p] >= TO * 365) return;
        int quarters = goal == G_SOCIAL || goal == G_CAMP || goal == G_IDLE || goal == G_FOLLOW || goal == G_EXPLORE ? 4
                : goal == G_FORAGE || goal == G_REST ? (w.age[p] < 10 * 365 ? 2 : 1) : 0;    // [guess]
        w.playTime[p] = (byte) Math.min(120, w.playTime[p] + quarters);       // a month is at most 30 x 4: a child ill on lesson day carries it over, and a byte must hold it
    }

    /** % of a hunter's usual luck: 85 to 115. */
    public static int huntPct(World w, int p) { return OFF ? 100 : 100 + (skill(w, p, AIM) - AIM_MEAN) * 3 / 10; }

    /** % of a grown gatherer's usual haul: 92 to 108. */
    public static int gatherPct(World w, int p, int years) { return OFF || years < TO ? 100 : 100 + (skill(w, p, HANDS) - HANDS_MEAN) * 16 / 100; }

    /** Daily from Sim: the monthly lesson of play, then sport. */
    public static void day(World w) {
        if (OFF || w.popCount == 0) return;
        if (w.day % 30 == 9) month(w);
        Sport.day(w);
    }

    /** Founders and people who came from elsewhere: as skilled as anyone their age. */
    static void meetNew(World w, int p) {
        if (w.playSkill[p * N] >= 0) return;
        int yrs = Config.years(w.age[p]), part = Math.max(0, Math.min(TO - FROM, yrs - FROM));
        for (int k = 0; k < N; k++) w.playSkill[p * N + k] = (byte) ((50 * weight(w, p, k) / 100 - 15 + w.playRng.below(31)) * part / (TO - FROM));
    }

    /** How much p plays at skill k, % of an even share. */
    static int weight(World w, int p, int k) {
        if (k == RUN) return 100;
        return (k == AIM) == (w.sex[p] == Config.SEX_M) ? 125 : 75;                          // [guess] for the size of the difference
    }

    /** Monthly: every child finds a playmate and learns from the time played. */
    static void month(World w) {
        int[] kids = new int[w.popCount];
        int n = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            meetNew(w, p);
            if (w.age[p] >= FROM * 365 && w.age[p] < TO * 365 && !w.bed[p]) kids[n++] = p;
        }
        Rng r = w.playRng;
        for (int i = 0; i < n; i++) {
            int p = kids[i], time = w.playTime[p];
            w.playTime[p] = 0;
            if (time == 0) continue;
            w.playMonths++;
            w.playSum += time;
            int mate = mate(w, p, kids, n, r);
            if (mate == NOBODY) w.playAlone++;
            else Ties.add(w, p, mate, FRIEND);
            learn(w, p, time, mate, r);
        }
    }

    /** The best playmate for p: of five children met, the nearest in age, warmer to a friend. NOBODY if all are too old or too young. */
    static int mate(World w, int p, int[] kids, int n, Rng r) {
        int best = NOBODY, bestV = MATE_GAP * 365;
        for (int i = 0; i < 5; i++) {
            int q = kids[r.below(n)];
            if (q == p) continue;
            int gap = Math.abs(w.age[p] - w.age[q]);
            if (gap > MATE_GAP * 365) continue;
            int v = gap - Ties.get(w, p, q) * 10;
            if (best == NOBODY || v < bestV) { bestV = v; best = q; }
        }
        return best;
    }

    /** One month's learning from `time` quarter days of play. */
    static void learn(World w, int p, int time, int mate, Rng r) {
        int m = w.livingMother(p), f = w.livingFather(p);
        for (int k = 0; k < N; k++) {
            int i = p * N + k, have = w.playSkill[i], chance = GROW * weight(w, p, k) / 100 * Math.min(time, FULL_TIME) / FULL_TIME;
            int model = Math.max(m == NOBODY ? 0 : skill(w, m, k), f == NOBODY ? 0 : skill(w, f, k));
            if (model > have + 20) chance = chance * 115 / 100;                       // someone at home to copy
            if (mate == NOBODY) chance = chance * 60 / 100;
            else if (w.playSkill[mate * N + k] > have) chance = chance * 110 / 100;      // keeping up with a better one
            if (have < 100 && r.below(100) < chance) w.playSkill[i]++;
        }
    }

    // =====================================================================================
    //  FOR THE WINDOW AND THE REPORT
    // =====================================================================================
    /** What p learnt in play and their matches, for their page. */
    public static String person(World w, int p) {
        if (OFF || w.playSkill[p * N] < 0 || w.age[p] < FROM * 365) return "";
        return String.format("PLAY AND SPORT%n  learnt in play: running %d, aim %d, hands %d (of 100)%s%n%n", skill(w, p, RUN), skill(w, p, AIM), skill(w, p, HANDS),
                w.caps[p] == 0 ? "" : String.format("; played %d matches, won %d", (int) w.caps[p], (int) w.capsWon[p]));
    }

    /** The report's section on play and sport. */
    public static String report(World w) {
        if (OFF || w.playMonths == 0) return "";
        long[] sum = new long[N];
        int n = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.age[p] >= TO * 365) { n++; for (int k = 0; k < N; k++) sum[k] += skill(w, p, k); }
        return String.format("%nPLAY AND SPORT%n  children play for %.0f days' worth a month; %d %% of months without a playmate; grown people's running %d, aim %d, hands %d%n%s",
                w.playSum / 4.0 / w.playMonths, 100L * w.playAlone / w.playMonths, n == 0 ? 0 : sum[0] / n, n == 0 ? 0 : sum[1] / n, n == 0 ? 0 : sum[2] / n,
                Sport.report(w));
    }

    /** Is p grown, free and fit enough to take the field? */
    static boolean fit(World w, int p) {
        return w.alive[p] && !w.bed[p] && w.preg[p] <= 0 && w.station[p] == Society.ST_FREE && w.age[p] >= 16 * 365 && w.age[p] < 38 * 365
                && w.func[p * NFN + FN_MOBILITY] > 7000 && w.func[p * NFN + FN_WORK] > 6000;
    }
}
