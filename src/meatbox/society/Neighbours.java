package meatbox.society;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;
import static meatbox.tech.Materials.*;

/**
 * =============================================================================
 *  NEIGHBOURS  -  the other bands: who marries in and out, families joining, trade
 * =============================================================================
 *  Real foragers never lived as one closed band. A band of 25-50 sits inside a
 *  wider tribe and finds most of its spouses in the next band along. Without
 *  that, a band of 40 dies out the first time it runs short of young women.
 *
 *  The neighbours are NEIGHBOURS head counts (w.bandPop), not simulated
 *  bodies. Once a month (MONTH_DAY):
 *
 *    1. drift      each band's head count wanders toward a usual size (yearly)
 *    2. marry      about MARRY_PER_100 marriages a year per 100 of us cross
 *                  band lines, one out and one in, so the head count holds.
 *                  Short of young women: a man marries out, a woman marries in
 *                  (and the other way round). Even: the same sex both ways.
 *                  Nobody of the right sex to send: only the newcomer.
 *    3. fuse       under FUSE_POP people, a family from a big band may join us
 *    4. trade      a visiting party brings what our projects are short of
 *                  (stone, fibre, clay, ore), paid in trade-plot goods, hides, bone, then food
 *
 *  Contact also speeds the tech clock: Research counts CONTACT_PCT % of the
 *  neighbours' people (see contactPop).
 *
 *  Draws from w.rng (it changes the world), only on MONTH_DAY and at the start.
 */
public final class Neighbours {
    private Neighbours() {}

    public static final int MONTH_DAY = 7;        // which day of each 30 the news comes

    /** At the start: each band's size and name. */
    public static void start(World w) {
        for (int b = 0; b < NEIGHBOURS; b++) {
            w.bandPop[b] = BAND_MIN + w.rng.below(BAND_MAX - BAND_MIN + 1);
            w.bandName[b] = (char) w.rng.next32();
        }
    }

    /** "the band of Ketill": a leader's name in the band's own naming tradition (people.Names). */
    public static String bandName(World w, int b) { return "the band of " + meatbox.people.Names.bandLeader(w, b, w.bandName[b]); }

    /** People the tech clock counts: us, and a share of the neighbours. */
    public static int contactPop(World w) {
        int n = 0;
        for (int b = 0; b < NEIGHBOURS; b++) n += w.bandPop[b];
        return w.popCount + n * CONTACT_PCT / 100;
    }

    /** One day: nothing, except once a month. */
    public static void day(World w) {
        if (w.day % 30 != MONTH_DAY || w.popCount == 0) return;
        if (w.day % 365 == MONTH_DAY) drift(w);
        marry(w);
        fuse(w);
        trade(w);
    }

    // =====================================================================================
    //  1. DRIFT
    // =====================================================================================
    static void drift(World w) {
        int usual = (BAND_MIN + BAND_MAX) / 2;
        for (int b = 0; b < NEIGHBOURS; b++) {
            int n = w.bandPop[b];
            int pull = (usual - n) * BAND_GROWTH_PCT * 5 / 100;      // back toward the usual size
            n += pull + w.rng.below(5) - 2;                           // and a little luck
            w.bandPop[b] = Math.max(BAND_MIN / 2, Math.min(BAND_MAX, n));
        }
    }

    // =====================================================================================
    //  2. MARRIAGES ACROSS BAND LINES
    // =====================================================================================
    static void marry(World w) {
        // expected this month = pop x MARRY_PER_100 / 100 / 12: whole ones, then one by chance
        long per1200 = (long) w.popCount * MARRY_PER_100;
        int n = (int) (per1200 / 1200);
        if (w.rng.below(1200) < per1200 % 1200) n++;
        for (int k = 0; k < n; k++) oneMarriage(w);
    }

    static void oneMarriage(World w) {
        int b = w.rng.below(NEIGHBOURS);
        if (w.bandPop[b] < BAND_MIN / 2) return;                     // too few there to spare anyone
        int women = single(w, SEX_F, -1), men = single(w, SEX_M, -1);
        // who comes in: the scarcer sex (by chance when even). Who goes out: the other
        // sex if we are short, else the same sex, so the head count stays the same.
        int in = women < men ? SEX_F : men < women ? SEX_M : w.rng.below(2);
        int outSex = women == men ? in : 1 - in;
        int pool = outSex == SEX_F ? women : men;
        if (pool > 0) {
            int q = single(w, outSex, w.rng.below(pool));
            w.log(w.personName(q) + " married into " + bandName(w, b));
            w.marriedOut++;
            w.bandPop[b]++;
            w.leavingTo = b;
            w.leave(q);
        }
        arrive(w, b, in, "to marry");
    }

    /** Young, unmarried-looking people of one sex (MARRY_MIN..MARRY_MAX, not pregnant or nursing).
     *  pick < 0: how many. pick >= 0: the pick-th of them, or NOBODY. */
    static int single(World w, int sex, int pick) {
        int n = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.sex[p] != sex || w.preg[p] != 0) continue;
            int y = years(w.age[p]);
            if (y < MARRY_MIN || y > MARRY_MAX) continue;
            if (n == pick) return p;
            n++;
        }
        return pick < 0 ? n : NOBODY;
    }

    /** Someone from band b joins us at the camp. Returns their number, or NOBODY. */
    static int arrive(World w, int b, int sex, String why) {
        int ageY = MARRY_MIN + w.rng.below(MARRY_MAX - MARRY_MIN - 6);
        return newcomer(w, b, sex, ageY, why);
    }

    static int newcomer(World w, int b, int sex, int ageY, String why) {
        int p = w.newPerson(sex);
        if (p == -1) return NOBODY;
        w.age[p] = (char) Math.min(0xFFFF, ageY * 365 + w.rng.below(365));
        w.x[p] = (byte) HOME_X;
        w.y[p] = (byte) HOME_Y;
        w.fat[p] = FAT_START;
        w.origin[p] = (byte) (b + 1);
        meatbox.body.Genes.immigrant(w, p, b);             // their band's gene pool (own random numbers)
        meatbox.medicine.Healers.folk(w, p, b + 1);        // their band's folk remedies
        meatbox.people.Names.give(w, p);                   // named in their own band's tradition
        w.bandPop[b] = Math.max(0, w.bandPop[b] - 1);
        if (why != null) {
            w.marriedIn++;
            w.log(w.personName(p) + " came from " + bandName(w, b) + " " + why);
        }
        return p;
    }

    // =====================================================================================
    //  3. A FAMILY JOINS A SMALL BAND
    // =====================================================================================
    static void fuse(World w) {
        if (w.popCount >= FUSE_POP || w.rng.below(100) >= FUSE_MONTH_PCT) return;
        int b = 0;
        for (int i = 1; i < NEIGHBOURS; i++) if (w.bandPop[i] > w.bandPop[b]) b = i;
        if (w.bandPop[b] < BAND_MIN) return;
        int mum = newcomer(w, b, SEX_F, 18 + w.rng.below(15), null);
        int dad = newcomer(w, b, SEX_M, 20 + w.rng.below(18), null);
        if (mum == NOBODY || dad == NOBODY) return;
        int kids = w.rng.below(3);
        for (int k = 0; k < kids; k++) {
            int c = newcomer(w, b, w.rng.below(2), 1 + w.rng.below(12), null);
            if (c == NOBODY) break;
            w.mother[c] = (char) mum; w.momSerial[c] = w.serial[mum];
            w.father[c] = (char) dad; w.dadSerial[c] = w.serial[dad];
            meatbox.people.Names.give(w, c);               // a second name from their father
        }
        w.familiesJoined++;
        w.log("a family of " + (2 + kids) + " joined us from " + bandName(w, b));
    }

    // =====================================================================================
    //  4. TRADE
    // =====================================================================================
    static final int[] WANTED = {S_STONE, S_FIBRE, S_CLAY, S_ORE};

    static void trade(World w) {
        if (w.rng.below(100) >= TRADE_MONTH_PCT) return;
        int b = w.rng.below(NEIGHBOURS);
        int got = 0, paidHide = 0, paidBone = 0, paidGoods = 0;
        long paidFood = 0;
        long foodSpare = w.food - (long) w.popCount * RATION * FOOD_MET_DAYS * 2;
        for (int m : WANTED) {
            int want = Math.min(TRADE_LOADS, w.needMat[m] - w.mat[m]);
            for (int k = 0; k < want; k++) {
                if (w.goods > 0) { w.goods--; paidGoods++; }                     // dyes, oil and herbs from the trade plot
                else if (w.mat[S_HIDE] > w.needMat[S_HIDE]) { w.mat[S_HIDE]--; paidHide++; }
                else if (w.mat[S_BONE] > w.needMat[S_BONE]) { w.mat[S_BONE]--; paidBone++; }
                else if (foodSpare >= TRADE_KCAL) { foodSpare -= TRADE_KCAL; w.food -= TRADE_KCAL; paidFood += TRADE_KCAL; }
                else break;
                w.mat[m]++;
                got++;
            }
        }
        if (got == 0) return;
        w.tradeVisits++;
        w.tradeLoads += got;
        w.log("traded with " + bandName(w, b) + ": " + got + " loads for " + (paidGoods > 0 ? paidGoods + " loads of dye, oil and herbs, " : "") + paidHide + " hides, "
                + paidBone + " bone, " + paidFood / 1000 + "k kcal");
    }

    /** For the place screens: is p one of the incomers? */
    public static String from(World w, int p) {
        int o = w.origin[p];
        return o == 0 ? "" : "from " + bandName(w, o - 1);
    }

}
