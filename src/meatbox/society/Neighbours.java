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
        if (Society.OFF) { for (int b = 0; b < NEIGHBOURS; b++) n += w.bandPop[b]; return w.popCount + n * CONTACT_PCT / 100; }
        int reach = Bands.reachKm(w);
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int d = Bands.distKm(w, b, -1);
            if (d > reach) continue;
            int pct = w.bandAtt[b] < -3000 ? CONTACT_PCT / 3 : CONTACT_PCT;   // enemies share less
            n += w.bandPop[b] * pct / 100 * (reach - d / 2) / reach;
        }
        return w.popCount + n;
    }

    /** A band someone of ours marries into (or comes from): near, friendly, big bands we can talk to most often. -1 if none. */
    static int partnerBand(World w) {
        if (Society.OFF) return w.rng.below(NEIGHBOURS);
        int reach = Bands.reachKm(w);
        long total = 0;
        long[] wt = new long[w.nBands];
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || w.bandPop[b] < BAND_MIN / 2 || w.bandWarSince[b] != 0) continue;
            int d = Bands.distKm(w, b, -1);
            if (d > reach) continue;
            int att = Math.min(w.bandAtt[b], w.usAtt[b]);
            if (att < -2000) continue;
            wt[b] = (long) w.bandPop[b] * (reach - d + 5) * (att + 4000) / 1000;
            wt[b] = wt[b] * meatbox.lang.Talk.partnerPct(w, b) / 100;   // a band we can talk to (lang.Talk)
            total += wt[b];
        }
        if (total <= 0) return -1;
        long pick = (long) (w.socRng.next32() % total);
        for (int b = 0; b < w.nBands; b++) { pick -= wt[b]; if (pick < 0) return b; }
        return -1;
    }

    /** The biggest living band within reach that is not at war with us, feelings aside; -1 if none. */
    static int biggestAtPeace(World w) {
        int reach = Bands.reachKm(w), best = -1;
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || w.bandWarSince[b] != 0 || Bands.distKm(w, b, -1) > reach) continue;
            if (best < 0 || w.bandPop[b] > w.bandPop[best]) best = b;
        }
        return best;
    }

    /** One day: nothing, except once a month. */
    public static void day(World w) {
        if (w.day % 30 != MONTH_DAY || w.popCount == 0) return;
        if (w.day % 365 < 30 && Society.OFF) drift(w);
        marry(w);
        fuse(w);
        trade(w);
        disperse(w);
    }

    // =====================================================================================
    //  HUNGRY TIMES: FAMILIES GO TO KIN ELSEWHERE
    // =====================================================================================
    static final int DISPERSE_DAYS = 60;      // [tune] under 60 days of food a head...
    static final int DISPERSE_LEAN = 65536 * 20 / 100;   // [tune] ...while foraging is near its leanest (w.leanQ under 20 %)...
    static final int DISPERSE_MIN_POP = 25;   // [tune] ...a family leaves each month, while the band keeps this many

    /**
     * When the land near camp has been stripped (w.leanQ under DISPERSE_LEAN) and the store runs low,
     * forager families scatter to kin and partners in other bands rather than all
     * starve together: the !Kung, Hadza and Inuit all did so in bad years
     * [src~ Lee 1979; Wiessner 1982 (hxaro); Kelly 1995 ch. 4]. Monthly: one
     * mother with her husband and young children goes to a friendly band in reach,
     * or if none is friendly to the biggest one at peace with us. This is what keeps
     * a band in step with its land: with 5-6 births a woman and over half the children
     * growing up, it raises more people than its range feeds, and they live elsewhere.
     */
    static void disperse(World w) {
        if (Society.OFF || w.leanQ > DISPERSE_LEAN || w.popCount <= DISPERSE_MIN_POP) return;
        if (w.food >= (long) w.popCount * RATION * DISPERSE_DAYS) return;
        int b = partnerBand(w);
        if (b < 0) b = biggestAtPeace(w);                      // hungry people go to whoever will have them
        if (b < 0) return;
        int mom = NOBODY;
        for (int tries = 0; tries < 40 && mom == NOBODY; tries++) {
            int q = w.socRng.below(w.popHi);
            if (w.alive[q] && !w.doomed[q] && w.sex[q] == SEX_F && years(w.age[q]) >= 16 && Status.leader(w) != q) mom = q;
        }
        if (mom != NOBODY) familyGoes(w, mom, b, "in a hungry time");
    }

    /** A family goes to live with a friendly band, or the biggest at peace with us. False if there is none to take them. */
    public static boolean familyLeaves(World w, int mom, String why) {
        int b = partnerBand(w);
        if (b < 0) b = biggestAtPeace(w);
        if (b < 0 || Status.leader(w) == mom) return false;
        familyGoes(w, mom, b, why);
        return true;
    }

    /** A mother, her husband and her children under 15 move to band b. */
    static void familyGoes(World w, int mom, int b, String why) {
        int dad = Bonds.spouseOf(w, mom);
        String name = Society.who(w, mom);
        int n = 0;
        w.leavingTo = b;
        for (int c = 0; c < w.popHi; c++) {
            if (!w.alive[c] || c == mom || years(w.age[c]) >= 15 || w.livingMother(c) != mom) continue;
            w.bandPop[b]++; w.leave(c); n++;
        }
        if (dad != NOBODY && w.alive[dad] && Status.leader(w) != dad) { w.bandPop[b]++; w.leave(dad); n++; }
        w.bandPop[b]++; w.leave(mom); n++;
        w.leavingTo = -1;
        w.dispersed += n;
        Society.history(w, Society.H_BAND, -1, name + "'s family (" + n + ") went to live with " + Bands.name(w, b) + " " + why);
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

    /**
     * One marriage exchange with a partner band: the scarcer sex here comes in, the other sex goes out if we
     * have singles to spare.
     */
    static void oneMarriage(World w) {
        int b = partnerBand(w);
        if (b < 0 || w.bandPop[b] < BAND_MIN / 2) return;            // too few there to spare anyone
        int women = single(w, SEX_F, -1), men = single(w, SEX_M, -1);
        // who comes in: the scarcer sex (by chance when even). Who goes out: the other
        // sex if we are short, else the same sex, so the head count stays the same.
        int in = women < men ? SEX_F : men < women ? SEX_M : w.rng.below(2);
        int outSex = women == men ? in : 1 - in;
        int pool = outSex == SEX_F ? women : men;
        if (pool > 0) {
            int q = single(w, outSex, w.rng.below(pool));
            if (!Society.OFF) { w.usAtt[b] = (short) Math.min(10000, w.usAtt[b] + 150); w.bandAtt[b] = (short) Math.min(10000, w.bandAtt[b] + 150); }
            w.log(w.personName(q) + " married into " + bandName(w, b));
            w.marriedOut++;
            meatbox.lang.Talk.contact(w, b, 2);
            w.bandPop[b]++;
            w.leavingTo = b;
            w.leave(q);
        }
        int p = arrive(w, b, in, "to marry");
        if (p != NOBODY) Bonds.arranged(w, p);
    }

    /** Young, unmarried-looking people of one sex (MARRY_MIN..MARRY_MAX, not pregnant or nursing).
     *  pick < 0: how many. pick >= 0: the pick-th of them, or NOBODY. */
    static int single(World w, int sex, int pick) {
        int n = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.sex[p] != sex || w.preg[p] != 0) continue;
            if (!Society.OFF && (Bonds.spouseOf(w, p) != NOBODY || w.station[p] != Society.ST_FREE)) continue;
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

    /**
     * Makes a newcomer from band b (sex, age in years, why they came): a new person at the camp, with
     * genes, culture, language and know-how from that band. NOBODY if there is no room.
     */
    static int newcomer(World w, int b, int sex, int ageY, String why) {
        int p = w.newPerson(sex);
        if (p == -1) return NOBODY;
        w.age[p] = (char) Math.min(0xFFFF, ageY * 365 + w.rng.below(365));
        w.x[p] = (byte) w.homeX;
        w.y[p] = (byte) w.homeY;
        w.fat[p] = FAT_START;
        w.origin[p] = (byte) (b + 1);
        meatbox.body.Genes.immigrant(w, p, b);             // their band's gene pool (own random numbers)
        meatbox.medicine.Healers.folk(w, p, b + 1);        // their band's folk remedies
        meatbox.people.Names.give(w, p);                   // named in their own band's tradition
        w.bandPop[b] = Math.max(0, w.bandPop[b] - 1);
        meatbox.lang.Talk.contact(w, b, 2);
        if (!Society.OFF) {
            Culture.fromBand(w, p, b);
            w.faith[p] = w.bandFaith[b];
            w.piety[p] = (byte) (30 + w.socRng.below(50));
            w.prestige[p] = 1500;
            Bridge.immigrant(w, p, b);
        }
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
        if (Society.OFF) { for (int i = 1; i < NEIGHBOURS; i++) if (w.bandPop[i] > w.bandPop[b]) b = i; }
        else {
            b = partnerBand(w);
            if (b < 0) b = biggestAtPeace(w);   // a dying band takes in anyone who will come
            if (b < 0) return;
        }
        if (w.bandPop[b] < BAND_MIN) return;
        int mum = newcomer(w, b, SEX_F, 18 + w.rng.below(15), null);
        int dad = newcomer(w, b, SEX_M, 20 + w.rng.below(18), null);
        if (mum == NOBODY || dad == NOBODY) return;
        int kids = w.rng.below(3);
        for (int k = 0; k < kids; k++) {
            int c = newcomer(w, b, w.rng.below(2), 1 + w.rng.below(Math.min(12, Math.min(years(w.age[mum]), years(w.age[dad])) - 16)), null);   // born when both were grown
            if (c == NOBODY) break;
            w.mother[c] = (char) mum; w.momSerial[c] = w.serial[mum];
            w.father[c] = (char) dad; w.dadSerial[c] = w.serial[dad];
            meatbox.body.Genes.inherit(w, c, mum, dad);    // their parents' genes, not any two people's of that band
            meatbox.body.Genes.express(w, w.health, c);
            meatbox.people.Personality.inherit(w, c, mum, dad);
            meatbox.people.Names.give(w, c);               // a second name from their father
            if (!Society.OFF) Kin.born(w, c, mum, dad);
        }
        if (!Society.OFF) { Bonds.marry(w, mum, dad); }
        w.familiesJoined++;
        w.log("a family of " + (2 + kids) + " joined us from " + bandName(w, b));
    }

    // =====================================================================================
    //  4. TRADE
    // =====================================================================================
    static final int[] WANTED = {S_STONE, S_FIBRE, S_CLAY, S_ORE};

    /** Most loads of one thing a trading visit carries: more with coin, ships, railways and lorries, and markets and banks. */
    public static int visitLoads(World w) {
        return TRADE_LOADS * Math.max(100, w.fx[meatbox.tech.Techs.FX_TRADE]) / 100 * (100 + w.wBonus[meatbox.tech.Structures.W_TRADE]) / 100;
    }

    /**
     * Monthly chance of trade with a partner band: spare food, hides, bone and goods for the materials and
     * kit we are short of.
     */
    static void trade(World w) {
        if (w.rng.below(100) >= TRADE_MONTH_PCT) return;
        int b = w.rng.below(NEIGHBOURS);
        if (!Society.OFF) { b = partnerBand(w); if (b < 0) return; }
        int got = 0, paidHide = 0, paidBone = 0, paidGoods = 0;
        long paidFood = 0;
        long foodSpare = w.food - (long) w.popCount * RATION * FOOD_MET_DAYS * 2;
        for (int m : WANTED) {
            int want = Math.min(visitLoads(w), w.needMat[m] - meatbox.build.Crafting.stock(w, m));
            if (want > 1 && !Society.OFF) want = Math.max(1, want * meatbox.lang.Talk.tradePct(w, b) / 100);   // hard bargaining without words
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
        meatbox.lang.Talk.contact(w, b, 1);
        String how = Society.OFF ? "" : meatbox.lang.Talk.brokered(w, b);
        if (!Society.OFF) { w.usAtt[b] = (short) Math.min(10000, w.usAtt[b] + 100); w.bandAtt[b] = (short) Math.min(10000, w.bandAtt[b] + 100); }
        w.log("traded with " + bandName(w, b) + how + ": " + got + " loads for " + (paidGoods > 0 ? paidGoods + " loads of dye, oil and herbs, " : "") + paidHide + " hides, "
                + paidBone + " bone, " + paidFood / 1000 + "k kcal");
    }

    /** Survivors of a destroyed band come to us as refugees: their people, faith and ways. */
    static void refugees(World w, int b, int n) {
        int came = 0;
        for (; came < n; came++) {
            int sex = w.socRng.below(2);
            int age = w.socRng.below(50);
            int p = newcomer(w, b, sex, age, null);
            if (p == NOBODY) break;
            w.prestige[p] = 500;
        }
        if (came > 0) Society.history(w, Society.H_BAND, -1, came + " survivors of " + Bands.name(w, b) + " came to live with us");
    }

    /** For the place screens: is p one of the incomers? */
    public static String from(World w, int p) {
        int o = w.origin[p];
        return o == 0 ? "" : "from " + (Society.OFF ? bandName(w, o - 1) : Bands.name(w, o - 1));
    }

}
