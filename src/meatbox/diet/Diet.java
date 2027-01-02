package meatbox.diet;

import meatbox.core.Config;
import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  DIET  -  what the food is made of, and how well each person is nourished.
 * =============================================================================
 *  Food used to be kcal only. Now every kcal that reaches the camp store is
 *  tagged with where it came from (SRC_*): wild plants and small things
 *  gathered, hunted game, grain, garden crops, orchard fruit, herd meat, milk.
 *  Each source carries some protein, vitamin C, iron, vitamin D and sugar or
 *  starch that rots teeth, per 1000 kcal (PER below, sources in the comments).
 *
 *  The store is still one pile (w.food). Its make-up is w.storeSrc (kcal per
 *  source). Everything that takes food out (eating, spoiling, raids, trade)
 *  takes the same mix, so once a morning dayStart() scales the sources to
 *  w.food and works out today's density of each nutrient (w.dens). Vitamin C
 *  is kept apart (w.storeVitC, mg) because it fades in storage: dried meat and
 *  a granary of grain have almost none after a few weeks, so a winter on
 *  stores brings scurvy, as it did on every long voyage and in every famine.
 *  Fresh food is eaten first, so its vitamin C is shared over FRESH_DAYS of
 *  the camp's eating, not diluted into the whole granary.
 *
 *  Each person has a STATUS for each nutrient, 0..10000 (w.nutr): 10000 =
 *  replete. Every day it moves toward what today's meal supplied (intake /
 *  need), at the speed of the body's own stores (TAU): protein in a month,
 *  vitamin C in ~6 weeks (scurvy after 1-3 months without), iron in half a
 *  year. N_CARIO is not a status but exposure: how sugary and starchy the
 *  diet has been (0 = none, 10000 = all sticky starch), averaged over months.
 *
 *  Babies on the breast take their nurse's status for protein and vitamin C;
 *  their iron comes from birth stores for ~6 months, then breast milk is short
 *  of iron, which is why anaemia peaks at 6-24 months [src WHO 2001].
 *
 *  Who reads it:
 *    Risk channels CH_PROT_DEF, CH_VITC_DEF, CH_IRON_DEF, CH_SUGAR (and dietary
 *      vitamin D in CH_VITD_DEF) -> kwashiorkor, scurvy, iron-deficiency
 *      anaemia, tooth decay, rickets (illness/Catalogue).
 *    Genome.monthly: a child short of protein, or often sick, grows less
 *      (w.stunt), so a farming diet of grain makes people shorter
 *      [src Mummert et al. 2011; Larsen 2006].
 *
 *  No random numbers are drawn here.
 */
public final class Diet {
    private Diet() {}

    // ---- where food comes from --------------------------------------------------------
    public static final int SRC_WILD = 0, SRC_GAME = 1, SRC_GRAIN = 2, SRC_GARDEN = 3, SRC_FRUIT = 4,
                            SRC_HERD = 5, SRC_MILK = 6, SRC_FISH = 7, NSRC = 8;
    public static final String[] SRC_NAME = {"wild plants", "game", "grain", "garden", "fruit", "herd meat", "milk", "fish"};

    // ---- nutrients ---------------------------------------------------------------------
    public static final int N_PROT = 0, N_VITC = 1, N_IRON = 2, N_VITD = 3, N_CARIO = 4, NNUT = 5;
    public static final String[] NUT_NAME = {"protein", "vitamin C", "iron", "vitamin D", "sugar/starch"};

    /**
     * Per 1000 kcal of each source: usable protein g (digestibility x amino-acid
     * score, PDCAAS), vitamin C mg (fresh), ABSORBED iron in hundredths of a mg,
     * vitamin D in tenths of a microgram, and how cariogenic it is (0..100).
     *
     *   wild: tubers, berries, nuts, greens, honey, grubs and small game a
     *     gatherer brings. Hadza plant foods give ~25-35 g protein per 1000 kcal;
     *     baobab and berries are rich in vitamin C; honey is sweet but eaten
     *     with the comb [src~ Marlowe 2010 ch.5; Crittenden 2011; Schoeninger 2001].
     *   game: lean wild meat with organs, ~22 % protein at ~1.2 kcal/g = ~180 g
     *     per 1000 kcal; haem iron ~25 % absorbed; raw liver and organs carry
     *     some vitamin C (how the Inuit avoided scurvy) [src~ USDA SR28 venison;
     *     Hallberg 1981 haem iron; Fediuk 2000].
     *   grain: wheat/barley ~37 g protein per 1000 kcal, PDCAAS ~0.45 (short of
     *     lysine) -> ~16 usable; no vitamin C; iron ~10 mg but phytate leaves
     *     ~5 % absorbed; sticky starch is the main cause of caries in farmers
     *     [src FAO/WHO/UNU 2007 PDCAAS; Hurrell & Egli 2010; Larsen 1995].
     *   garden: legumes, greens, roots (lentils, peas, cabbage...).
     *   fruit: orchard fruit, much vitamin C and sugar, little protein.
     *   herd: fattier domestic meat. milk: ~50 g protein per 1000 kcal, lactose.
     *   fish: lean and oily kinds mixed, the best food there is for vitamin D [src~].
     */
    public static final int[][] PER = {
        //  prot  vitC  ironAbs  vitD  cario
        {   28,   110,     80,     0,   25},   // wild
        {  170,    20,    650,    20,    0},   // game
        {   16,     0,     50,     0,   80},   // grain
        {   40,    60,     70,     0,   30},   // garden
        {    8,   200,     30,     0,   60},   // fruit
        {  110,     8,    420,    10,    0},   // herd meat
        {   50,    15,     10,    12,   15},   // milk
        {  180,     5,    120,    60,    0},   // fish
    };

    /** Stored food loses this share of its vitamin C a day [src~ dried/stored foods keep little after weeks]. */
    public static final int VITC_FADE_PCT = 4;
    /** Fresh food is eaten first: vitamin C is spread over at most this many days of the camp's eating, not the whole granary. */
    public static final int FRESH_DAYS = 20;

    /** Days for each status to move ~63 % of the way to today's intake (the body's store) [src~]. */
    public static final int[] TAU = {30, 40, 180, 60, 90};

    // =====================================================================================
    //  THE STORE
    // =====================================================================================
    /** Food of source s came into the store (call next to every w.food += kcal that is new food). */
    public static void add(World w, int s, long kcal) {
        if (kcal <= 0) return;
        w.storeSrc[s] += kcal;
        w.storeVitC += kcal * PER[s][N_VITC] / 1000;
    }

    /**
     * Morning (Food.openStore, after spoiling): scale the sources to what is left
     * in w.food, let vitamin C fade, and set today's densities w.dens.
     */
    public static void dayStart(World w) {
        long total = 0;
        for (long k : w.storeSrc) total += k;
        long food = Math.max(0, w.food);
        if (total <= 0) { java.util.Arrays.fill(w.storeSrc, 0); w.storeSrc[SRC_WILD] = food; w.storeVitC = food * PER[SRC_WILD][N_VITC] / 1000; total = food; }
        else if (total != food) {
            double f = (double) food / total;
            for (int s = 0; s < NSRC; s++) w.storeSrc[s] = (long) (w.storeSrc[s] * f);
        }
        w.storeVitC = Math.max(0, w.storeVitC - w.vitCEaten);      // what was eaten yesterday
        w.vitCEaten = 0;
        if (food == 0) w.storeVitC = 0;
        w.storeVitC -= w.storeVitC * VITC_FADE_PCT / 100;
        if (food <= 0) { java.util.Arrays.fill(w.dens, 0); return; }
        long freshKcal = Math.max(1, Math.min(food, (long) w.popCount * RATION * FRESH_DAYS));
        for (int n = 0; n < NNUT; n++) {
            if (n == N_VITC) { w.dens[n] = (int) Math.min(100000, w.storeVitC * 1000 / freshKcal); continue; }
            long sum = 0;
            for (int s = 0; s < NSRC; s++) sum += w.storeSrc[s] * PER[s][n];
            w.dens[n] = (int) (sum / food);
        }
    }

    /** Share of the store (percent) from one source, for reports. */
    public static int pct(World w, int s) {
        long total = 0;
        for (long k : w.storeSrc) total += k;
        return total <= 0 ? 0 : (int) (w.storeSrc[s] * 100 / total);
    }

    // =====================================================================================
    //  PEOPLE
    // =====================================================================================
    /** A new person: well nourished, no sugar habit. */
    public static void clear(World w, int p) {
        int b = p * NNUT;
        for (int n = 0; n < NNUT; n++) w.nutr[b + n] = (char) (n == N_CARIO ? 0 : HP_MAX);
    }

    /** A baby starts with its mother's stores (a poorly fed mother has a poorly stocked baby). */
    public static void born(World w, int c, int m) {
        for (int n = 0; n < NNUT; n++) w.nutr[c * NNUT + n] = n == N_CARIO ? 0 : w.nutr[m * NNUT + n];
    }

    /**
     * What person p needs, per 1000 kcal of their energy need.
     *   protein: ~6 % of energy for children, ~8 % for adults, ~11 % pregnant or
     *     nursing (1 g = 4 kcal) [src FAO/WHO/UNU 2007 tables 23-25, 33].
     *   vitamin C: 45 mg a day for an adult -> ~18 per 1000 kcal [src WHO/FAO 2004].
     *   iron (absorbed, hundredths of a mg): men ~1.0 mg/day, menstruating women
     *     ~1.5, pregnancy ~3.5, children ~0.6-1.0 (growth) [src WHO/FAO 2004 ch.13; IOM 2001].
     *   vitamin D: 10 ug/day without sun -> ~40 tenths of ug per 1000 kcal [src~ IOM 2011].
     */
    public static int need(World w, int p, int years, int n) {
        boolean female = w.sex[p] == SEX_F;
        boolean preg = w.preg[p] > 0, nurse = w.preg[p] < 0;
        return switch (n) {
            case N_PROT -> preg || nurse ? 27 : years < 15 ? 15 : years >= 60 ? 22 : 20;
            case N_VITC -> preg || nurse ? 24 : 18;
            case N_IRON -> preg ? 135 : years < 4 ? 55 : years < 9 ? 47 : years < 14 ? 50
                         : female && years <= 50 ? (years < 18 ? 64 : 61) : years < 18 ? 52 : 36;
            case N_VITD -> 40;
            default -> 100;
        };
    }

    /**
     * Today's meal for person p (PersonDay.eatAndWarm): ate kcal of a need of
     * {@code needKcal}. nurse = who breastfed them today (NOBODY = they ate from
     * the store). Moves each status toward the day's intake.
     */
    public static void daily(World w, int p, int years, int ate, int needKcal, int nurse) {
        final int b = p * NNUT;
        if (nurse != NOBODY) {                                  // on the breast
            int nb = nurse * NNUT;
            int milkQ = needKcal <= 0 ? HP_MAX : (int) Math.min(HP_MAX, (long) ate * HP_MAX / needKcal);
            move(w, b + N_PROT, (int) ((long) w.nutr[nb + N_PROT] * milkQ / HP_MAX), TAU[N_PROT]);
            move(w, b + N_VITC, w.nutr[nb + N_VITC], TAU[N_VITC]);
            int iron = w.age[p] < 180 ? HP_MAX : w.nutr[nb + N_IRON] * 6 / 10;   // birth stores, then milk is short of iron
            move(w, b + N_IRON, iron, TAU[N_IRON]);
            move(w, b + N_VITD, w.nutr[nb + N_VITD] * 7 / 10, TAU[N_VITD]);
            return;
        }
        long amt = needKcal <= 0 ? 0 : (long) ate * 10000 / needKcal;   // share of the energy need eaten, x10000
        w.vitCEaten += (long) ate * w.dens[N_VITC] / 1000;
        for (int n = 0; n < NNUT; n++) {
            int target;
            if (n == N_CARIO) target = Math.min(HP_MAX, w.dens[n] * 100);
            else target = (int) Math.min(HP_MAX, amt * w.dens[n] / need(w, p, years, n));
            move(w, b + n, target, TAU[n]);
        }
    }

    /** Moves nutrient status i a 1/tau step toward target (at least 1 a day), clamped to 0..HP_MAX. */
    private static void move(World w, int i, int target, int tau) {
        int s = w.nutr[i];
        int d = (target - s) / tau;
        if (d == 0 && target != s) d = target > s ? 1 : -1;
        w.nutr[i] = (char) Math.max(0, Math.min(HP_MAX, s + d));
    }

    /** p's status of nutrient n (N_ index), 0..10000. */
    public static int status(World w, int p, int n) { return w.nutr[p * NNUT + n]; }

    // ---- risk channels (illness/Risk) ---------------------------------------------------
    private static int clamp(long v) { return (int) Math.max(0, Math.min(HP_MAX, v)); }

    /** Protein deficiency, 0..10000: none above 70 % status, full at 0. */
    public static int protDef(World w, int p)  { return clamp((7000L - status(w, p, N_PROT)) * 10000 / 7000); }
    /** Vitamin C: none above a quarter of the full intake (~10 mg a day prevents scurvy [src Hodges 1971]). */
    public static int vitcDef(World w, int p)  { return clamp((2500L - status(w, p, N_VITC)) * 4); }
    /** Iron: none above 70 % of stores. */
    public static int ironDef(World w, int p)  { return clamp((7000L - status(w, p, N_IRON)) * 10000 / 7000); }
    /** Dietary vitamin D, 0..10000 = none..enough without sun. */
    public static int vitdDiet(World w, int p) { return status(w, p, N_VITD); }
    /** How sugary and starchy the diet has been, 0..10000. */
    public static int sugar(World w, int p)    { return status(w, p, N_CARIO); }

    /**
     * Growth this month (Genome.monthly, children): extra mm of adult height lost
     * to too little protein and to sickness. Infection and diarrhoea stunt as
     * much as diet does [src Victora et al. 2008 Lancet; Dewey & Mayers 2011].
     */
    public static int stuntMm(World w, int p, int years) {
        int mm = 0;
        int prot = status(w, p, N_PROT);
        if (prot < 8500) mm += (8500 - prot) / 1500 + 1;
        if (w.blood[p * BLOOD_N + B_PATH] > 0 || w.bed[p]) mm += 1;
        if (status(w, p, N_IRON) < 5000) mm += 1;               // [src~] iron and zinc go short together
        if (years < 3) mm *= 2;                                 // the first 1000 days count most [src Victora 2008]
        return mm;
    }

    /** For reports: the camp's diet as "game 31 %, wild plants 60 %...". */
    public static String mix(World w) {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s < NSRC; s++) {
            int pc = pct(w, s);
            if (pc > 0) sb.append(sb.length() > 0 ? ", " : "").append(SRC_NAME[s]).append(' ').append(pc).append(" %");
        }
        return sb.length() == 0 ? "empty" : sb.toString();
    }

    static { if (Config.HP_MAX != 10000) throw new IllegalStateException("Diet assumes HP_MAX 10000"); }
}
