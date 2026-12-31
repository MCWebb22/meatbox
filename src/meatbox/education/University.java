package meatbox.education;

import meatbox.build.Settlement;
import meatbox.core.World;
import meatbox.knowledge.Ages;
import meatbox.people.Personality;
import meatbox.society.Society;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  UNIVERSITY  -  who goes to college, who pays, who finishes.
 * =============================================================================
 *  From the day someone knows what a university is (tech "university"). Each
 *  1 September (day % 365 == 243):
 *    0 from 1870 on children go to school and learn to read; nobody gets into college without reading
 *    1 students of last year finish, go on, or give up: some fail (FINISH_PCT),
 *      some can no longer pay
 *    2 new places open: real enrolment as a share of the young (ENROLLED), so a
 *      village before 1800 sends someone once in a generation or two, a modern
 *      town every second young person
 *    3 the ablest applicants who can pay get them. If too few can pay, places
 *      stay empty.
 *
 *  WHO CAN PAY. A year costs COST_PCT of the middling family's income; it is
 *  dearer away from home, when the town has no college of its own. Against it:
 *    grants   the poorer the family the more, up to GRANT_PCT of the cost,
 *             but only as far as the family finds and fills in what is on offer
 *             [src: help with the US aid form raised college entry from 28 to
 *             35 %, Bettinger, Long, Oreopoulos and Sanbonmatsu 2009]
 *    family   a quarter of its savings each year, and part of what its income
 *             leaves over living costs, more if it handles money well
 *    work     students have always earned part of their keep
 *    loans    from the Atomic age on; repaid from what they earn later
 *
 *  A student studies on most days outside the harvest months and does no other
 *  work, and learns from the most learned of the town. A graduate earns more
 *  (Money.pay), is first in line for the learned trades (Settlement.staff) and
 *  for scientific work (Scholars).
 *
 *  Not modelled: students of a far-off college stay on the map at home.
 *  Random numbers: w.eduRng.
 */
public final class University {
    private University() {}

    static final int TECH = Techs.get("university").id, HALL = Structures.get("university_hall").id;
    static final int SCHOOL = Structures.get("school").id, SCHOOL_AGE = 13;
    static final int FIRST = Ages.AGE_OF[TECH];   // the age the tables start to matter
    public static final int YEARS = 4;            // [src~] a bachelor's degree now; the medieval arts course took 6 to 7 for both degrees

    /**
     * Students in 1,000 people of 18 to 24, by age (Eras ids).
     *   [src]  1870-1914: 1890 18, 1900 23, 1910 29; 1914-45: 1920 47, 1930 72, 1940 91; 1945-70: 1950 165, 1960 223, 1970 326
     *          (US fall enrolment, Snyder / Historical Statistics, NBER c6079); 1970-2000: 1970 257, 1980 257, 1990 321, 1998 365 (NCES Digest 1999 table 189)
     *   [src~] 2000 on: about 400
     *   [src~] Middle Ages: 300,000 students in the Empire from 1350 to 1550 (Schwinges), 1,500 a year of some 250,000 who came of age: 6; taken as 5
     *   [guess] 1450-1870
     */
    public static final int[] ENROLLED = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5, 9, 12, 24, 72, 223, 300, 400};
    /** Women in 100 students, by age. [src] USA 21 in 1870, 36 in 1900, 40 in 1910, 47 in 1920, 44 in 1930, 30 in 1950, 36 in 1960, 51 in 1980, 56 in 2000, 57 in 2020 (NCES Digest 2021 table 301.20); statutes kept them out of the old universities */
    public static final int[] WOMEN = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5, 37, 44, 35, 51, 57};
    /**
     * A year's cost, % of the middling family's income.
     *   [src] US public four-year college with board: 15 % in 1975-76, 34 % in 2015-16, 29 % in 2023-24 (private 31, 70, 63)
     *   [guess] before 1945: board was the bulk of it, and took far more of an income
     */
    public static final int[] COST_PCT = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 60, 60, 60, 50, 40, 20, 20, 31};
    /** What grants, endowed places and waived fees take off for the poorest, %. [src~] 15-25 % of medieval students were poor and had fees waived; [guess] the sizes */
    static final int[] GRANT_PCT = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 60, 60, 40, 35, 35, 35, 40, 50};
    /** Of 100 who start, how many take the degree if money lasts. [src~] at least half of German students to 1550 never took one; [src] 57 % of US students starting around 2000 finished within six years (NCES Digest 2010 table 341) */
    static final int[] FINISH_PCT = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 40, 40, 45, 50, 55, 57, 57, 62};
    static final int LOAN_AGE = 15, LOAN_PCT = 7;   // [src~] US federal student loans start in 1958; [guess] the most a year, % of the middling income
    static final int WORK_PCT = 5;           // [guess] % of the middling income a student earns a year
    static final int EFFORT_PCT = 35;        // [src~] the US aid formula expects 22 to 47 % of income left after living costs
    static final int PREPARED = 10;          // [tune] merit points a better-off home adds per third: books, better schools, tutors
    static final int AWAY_PCT = 125;         // [guess] cost with no college in the town

    /** % of people of 25 and over with a degree, x10, by calendar year. [src] 1910-2021: NCES Digest 2021 table 104.10; [guess] before */
    static final int[][] ATTAINED = {{1088, 0}, {1400, 2}, {1800, 5}, {1870, 15}, {1910, 27}, {1940, 46}, {1950, 62}, {1960, 77}, {1970, 110}, {1980, 170}, {1990, 213}, {2000, 256}, {2010, 299}, {2021, 379}};

    /** Does anybody here know what a university is, and is there money to pay it with? */
    public static boolean on(World w) { return w.known[TECH] && Money.on(w); }

    static int age(World w) { return Math.max(FIRST, Ages.us(w)); }

    /** Is there a college in the town, with a scholar in it? */
    public static boolean local(World w) {
        for (int b = 0; b < w.bHi; b++) if (w.bType[b] == HALL && Settlement.standing(w, b) && w.bWorker[b] != NOBODY) return true;
        return false;
    }

    public static void day(World w) {
        if (!on(w)) return;
        if (w.day % 30 == 12) arrivals(w);
        if (w.day % 30 == 14) lectures(w);
        if (w.day % 365 == 243) autumn(w);
    }

    // =====================================================================================
    //  STUDYING
    // =====================================================================================
    /** Does p spend today at their books? Five days in seven, but not in the harvest months, nor when the stores are low. */
    public static boolean studies(World w, int p) {
        if (w.eduYear[p] == 0 || !w.studySafe) return false;
        int d = w.day % 365;
        return (d < 180 || d >= 243) && (w.day + w.serial[p]) % 7 < 5;
    }

    /** Once a month in term each student learns a few things from the most learned person in town. */
    static void lectures(World w) {
        int d = w.day % 365, best = -1;
        if (d >= 180 && d < 243) return;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.eduYear[p] == 0 && (best < 0 || w.knowN[p] > w.knowN[best])) best = p;
        if (best < 0) return;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && w.eduYear[p] > 0) for (int i = 0; i < 3; i++) meatbox.knowledge.Teach.learnFrom(w, p, best, w.eduRng);
    }

    /** Founders and incomers of 25 and over: some already have a degree, as many as in the age they come from. */
    static void arrivals(World w) {
        int share = attained(meatbox.build.Research.year(w));
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.eduFrom[p] != 0) continue;
            boolean incomer = w.origin[p] > 0 || w.momSerial[p] == 0;
            w.eduFrom[p] = 1;                                    // seen
            if (incomer && years(w.age[p]) >= 25 && w.station[p] == Society.ST_FREE && w.eduRng.below(1000) < share) w.degree[p] = 1;
        }
    }

    /** Graduates in 1,000 people of 25 and over in a calendar year. */
    static int attained(int year) {
        int[][] a = ATTAINED;
        if (year <= a[0][0]) return 0;
        for (int i = 1; i < a.length; i++)
            if (year <= a[i][0]) return a[i - 1][1] + (a[i][1] - a[i - 1][1]) * (year - a[i - 1][0]) / (a[i][0] - a[i - 1][0]);
        return a[a.length - 1][1];
    }

    // =====================================================================================
    //  1 SEPTEMBER
    // =====================================================================================
    /** What going to college would mean for someone's family this year, in thousandths of a day's pay. */
    public record Offer(long cost, long grant, long family, long savings, long work, long loan) {
        public long net() { return Math.max(0, cost - grant); }
        public boolean canPay() { return family + savings + work + loan >= net(); }
    }

    /** The town's families this autumn. */
    static final class Town {
        final World w;
        final long[] inc, sav;
        final double[] eaters;
        final int[] third;
        final long middling;
        final double living;
        final boolean local;
        final int age;

        Town(World w) {
            this.w = w;
            age = age(w);
            local = local(w);
            inc = Money.familyIncome(w);
            sav = Money.familySavings(w);
            eaters = new double[w.popHi];
            double all = 0, heads = 0;
            for (int p = 0; p < w.popHi; p++) if (w.alive[p]) { double e = w.age[p] < 15 * 365 ? 0.5 : 1; eaters[w.hearth[p]] += e; heads += e; all += w.income[p]; }
            living = heads == 0 ? 0 : all / heads * Money.LIVING_PCT[Ages.us(w)] / 100;
            int[] ks = families();
            third = new int[w.popHi];
            for (int i = 0; i < ks.length; i++) third[ks[i]] = i * 3 / ks.length;
            middling = ks.length == 0 ? 0 : inc[ks[ks.length / 2]];
        }

        /** The families with someone of 10 to 24, poorest first: the thirds and the middling income are theirs (of all if nobody is that age). */
        int[] families() {
            boolean[] has = new boolean[w.popHi];
            for (int p = 0; p < w.popHi; p++) if (w.alive[p] && years(w.age[p]) >= 10 && years(w.age[p]) <= 24) has[familyOf(w, p)] = true;
            int[] all = Money.byIncome(w, inc), some = java.util.Arrays.stream(all).filter(k -> has[k]).toArray();
            return some.length == 0 ? all : some;
        }

        /** The cost of a year for p, and where the money would come from. */
        Offer offer(int p) {
            int k = familyOf(w, p), skill = Money.familySkill(w, k);
            long cost = middling * COST_PCT[age] / 100 * (local ? 100 : AWAY_PCT) / 100;
            double need = Math.max(0, Math.min(1, 1.5 - inc[k] / (double) Math.max(1, middling)));      // all of it below half the middling income, none above 1.5 times
            long grant = (long) (cost * GRANT_PCT[age] / 100.0 * need * (0.4 + 0.6 * skill / 100));
            long left = Math.max(0, inc[k] - (long) (living * eaters[k]));
            int kids = 0;
            for (int q = 0; q < w.popHi; q++) if (w.alive[q] && q != p && w.eduYear[q] > 0 && familyOf(w, q) == k) kids++;   // brothers and sisters there already
            long family = (long) (left * EFFORT_PCT / 100.0 * (0.6 + 0.8 * skill / 100)) / (1 + kids);
            long loan = age < LOAN_AGE ? 0 : (long) (middling * LOAN_PCT / 100.0 * (0.5 + 0.5 * skill / 100));
            return new Offer(cost, grant, family, sav[k] / 4 / (1 + kids), middling * WORK_PCT / 100, loan);
        }
    }

    /** The hearth that would pay for p: the mother's, else the father's, also when p has married out of it; an orphan's own. */
    static int familyOf(World w, int p) {
        int q = w.livingMother(p);
        if (q == NOBODY) q = w.livingFather(p);
        return w.hearth[q == NOBODY ? p : q];
    }

    /** What p's family would be offered today (for the tests and the browser). */
    public static Offer offer(World w, int p) { return new Town(w).offer(p); }

    /** Bright, clear-headed, curious and steady: 0..100. A graduate parent helps. */
    static double merit(World w, int p) {
        double m = 45.0 * w.func[p * NFN + FN_COGNITION] / HP_MAX + 20.0 * Personality.eff(w, p, Personality.AX_N) / 255
                + 10.0 * Personality.eff(w, p, Personality.AX_J) / 255 + 15 * Money.trait(w, p, 2);
        int a = w.livingMother(p), b = w.livingFather(p);
        return m + (a != NOBODY && w.degree[a] > 0 || b != NOBODY && w.degree[b] > 0 ? 10 : 0);
    }

    /** May p apply: young, free, reading, clear-headed, never been? (A place at a trade is given up for it.) */
    static boolean mayApply(World w, int p, int age) {
        int y = years(w.age[p]);
        return w.alive[p] && y >= (age < 13 ? 15 : 17) && y <= 24 && w.degree[p] == 0 && w.eduYear[p] == 0 && w.eduFrom[p] < 2
                && w.station[p] == Society.ST_FREE && !w.bed[p] && w.preg[p] <= 0
                && w.func[p * NFN + FN_COGNITION] >= 5000 && w.skill[p * Techs.N + Money.WRITING] >= KNOW_MIN;
    }

    static void autumn(World w) {
        Town t = new Town(w);
        if (t.middling == 0) return;                             // nobody has earned a year's income yet
        school(w, t.age);
        census(w, t);
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.eduYear[p] > 0) goOn(w, t, p);
        double stay = 0, keep = Math.pow(FINISH_PCT[t.age] / 100.0, 1.0 / YEARS);
        for (int i = 0; i < YEARS; i++) stay += Math.pow(keep, i);                 // years a student stays, on average
        int youth = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && years(w.age[p]) >= 18 && years(w.age[p]) <= 24) youth++;
        for (int sex = 0; sex < 2; sex++) {
            int share = sex == SEX_F ? WOMEN[t.age] : 100 - WOMEN[t.age];
            double fresh = youth * ENROLLED[t.age] / 1000.0 * share / 100 / stay;
            w.eduPlaces[sex] = Math.min(w.eduPlaces[sex] + fresh, Math.max(1, 2 * fresh));      // an empty place waits a year or so
            while (w.eduPlaces[sex] >= 1) {
                int best = -1;
                double top = 0;
                for (int p = 0; p < w.popHi; p++) {
                    if (w.sex[p] != sex || !mayApply(w, p, t.age)) continue;
                    double m = merit(w, p) + PREPARED * t.third[familyOf(w, p)];
                    if (m > top && t.offer(p).canPay()) { top = m; best = p; }
                }
                if (best < 0) break;
                w.eduPlaces[sex]--;
                w.eduFrom[best] = 2;
                w.eduYear[best] = 1;
                w.eduStarted++;
                if (w.job[best] != NOBODY) { w.bWorker[w.job[best]] = NOBODY; w.job[best] = NOBODY; }
                pay(w, best, t.offer(best));
                w.log(w.personName(best) + " goes to college");
            }
        }
    }

    /**
     * School, once children must go (from 1870): each year half the children of 7 to 14 who cannot read yet
     * learn it where the town has its own school, else three in ten. [src~] illiterate in the USA: 20 % in 1870, 11 % in 1900, 3 % in 1940 (NCES)
     */
    static void school(World w, int age) {
        if (age < SCHOOL_AGE) return;
        int chance = 30;                                          // a village school, or the walk to the next place that has one
        for (int b = 0; b < w.bHi; b++) if (w.bType[b] == SCHOOL && Settlement.standing(w, b) && w.bWorker[b] != NOBODY) chance = 50;
        for (int p = 0; p < w.popHi; p++) {
            int y = years(w.age[p]);
            if (!w.alive[p] || y < 7 || y > 14 || w.station[p] != Society.ST_FREE || w.skill[p * Techs.N + Money.WRITING] >= KNOW_MIN) continue;
            if (w.eduRng.below(100) < chance) meatbox.knowledge.Know.teach(w, p, Money.WRITING, 50);
        }
    }

    /** A student's new year: the degree, or another year if they pass and can still pay. */
    static void goOn(World w, Town t, int p) {
        w.fee[p] = 0;
        double keep = Math.pow(FINISH_PCT[t.age] / 100.0, 1.0 / YEARS);
        if (w.eduRng.below(10000) >= keep * 10000) { w.eduYear[p] = 0; w.eduFailed++; w.log(w.personName(p) + " leaves college without a degree"); return; }
        if (w.eduYear[p] >= YEARS) {
            w.eduYear[p] = 0;
            w.degree[p] = 1;
            w.eduGraduates++;
            w.log(w.personName(p) + " takes a degree");
            return;
        }
        Offer o = t.offer(p);
        if (!o.canPay()) { w.eduYear[p] = 0; w.eduBroke++; w.log(w.personName(p) + " leaves college: the money ran out"); return; }
        w.eduYear[p]++;
        pay(w, p, o);
    }

    /** The year's bill: work, a part loan for those with a grant, the family's income (through the year), savings, and a loan for what is left. */
    static void pay(World w, int p, Offer o) {
        long due = Math.max(0, o.net() - o.work());
        long borrowed = o.grant() > 0 ? Math.min(o.loan(), due / 3) : 0;   // [guess] whoever gets a grant borrows part of it too, even if the family could just pay
        due -= borrowed;
        w.loan[p] += borrowed; w.collegeLent += borrowed;
        long fromIncome = Math.min(due, o.family());
        w.fee[p] = fromIncome;
        due -= fromIncome;
        due -= Money.take(w, familyOf(w, p), Math.min(due, o.savings()));
        w.loan[p] += due;
        w.feesPaid += o.net();
        w.grantsGiven += Math.min(o.cost(), o.grant());
        w.collegeLent += due;
    }

    /**
     * Who goes, for the report. At 18 a person's family is noted: its third by
     * income, and whether it handles money better than half the families do; at
     * 25 they are counted as having gone or not.
     */
    static void census(World w, Town t) {
        int[] ks = t.families();
        int[] s = java.util.Arrays.stream(ks).map(k -> Money.familySkill(w, k)).sorted().toArray();
        int half = s.length == 0 ? 0 : s[s.length / 2];
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int y = years(w.age[p]);
            if (y == 18) w.eduHome[p] = (byte) (1 + t.third[familyOf(w, p)] * 2 + (Money.familySkill(w, familyOf(w, p)) >= half ? 1 : 0));
            if (y == 25 && w.eduHome[p] > 0) {
                int i = w.eduHome[p] - 1;
                w.eduCohort[i]++;
                if (w.eduFrom[p] >= 2) w.eduWent[i]++;
                w.eduHome[p] = 0;
            }
        }
    }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    public static int students(World w) { int n = 0; for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.eduYear[p] > 0) n++; return n; }

    /** Of 100 who grew up in these families (income third, -1 = any; money handled better than half do 1, worse 0, -1 any), how many went; -1 if none grew up. */
    public static int wentPct(World w, int third, int better) {
        int n = 0, go = 0;
        for (int i = 0; i < 6; i++)
            if ((third < 0 || i / 2 == third) && (better < 0 || i % 2 == better)) { n += w.eduCohort[i]; go += w.eduWent[i]; }
        return n == 0 ? -1 : go * 100 / n;
    }

    private static String pct(int v) { return v < 0 ? "-" : v + " %"; }

    /** For the headless report and the browser: "" before there are universities. */
    public static String report(World w) {
        if (!on(w)) return "";
        int adults = 0, grads = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && years(w.age[p]) >= 25) { adults++; if (w.degree[p] > 0) grads++; }
        Town t = new Town(w);
        StringBuilder sb = new StringBuilder(String.format("college: %s; %d students now, %d started so far: %d took a degree, %d failed, %d ran out of money; %.1f %% of people over 25 have a degree%n",
                t.local ? "one in the town" : "far from home", students(w), w.eduStarted, w.eduGraduates, w.eduFailed, w.eduBroke, adults == 0 ? 0 : grads * 100.0 / adults));
        sb.append(String.format("  a year costs %d %% of a middling family's income (%d days' pay); so far %d days' pay in fees, %d in grants, %d lent, %d paid back%n",
                COST_PCT[t.age] * (t.local ? 100 : AWAY_PCT) / 100, t.middling * COST_PCT[t.age] / 100 * (t.local ? 100 : AWAY_PCT) / 100 / Money.UNIT,
                w.feesPaid / Money.UNIT, w.grantsGiven / Money.UNIT, w.collegeLent / Money.UNIT, w.collegeRepaid / Money.UNIT));
        if (wentPct(w, -1, -1) >= 0)
            sb.append(String.format("  went to college, of those who grew up here: poor families %s, middling %s, rich %s; families good with money %s, the others %s%n",
                    pct(wentPct(w, 0, -1)), pct(wentPct(w, 1, -1)), pct(wentPct(w, 2, -1)), pct(wentPct(w, -1, 1)), pct(wentPct(w, -1, 0))));
        return sb.toString();
    }

    /** One person's schooling, for the browser: "" if there is nothing to say. */
    public static String person(World w, int p) {
        if (w.eduYear[p] > 0) return "College: in year " + w.eduYear[p] + " of " + YEARS + "\n";
        if (w.degree[p] > 0) return "College: has a degree\n";
        if (w.eduFrom[p] >= 2) return "College: left without a degree\n";
        if (!on(w) || !mayApply(w, p, age(w)) || w.sex[p] == SEX_F && WOMEN[age(w)] == 0) return "";
        Offer o = offer(w, p);
        return o.cost() == 0 ? "" : "College: " + (o.canPay() ? "the family could pay for it\n" : "the family cannot pay for it\n");
    }
}
