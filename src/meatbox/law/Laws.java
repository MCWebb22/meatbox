package meatbox.law;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.household.Hearths;
import meatbox.land.Farming;
import meatbox.society.Culture;
import meatbox.society.Kin;
import meatbox.society.Repute;
import meatbox.society.Society;
import meatbox.society.Status;
import meatbox.society.Ties;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  LAWS  -  who decides, what they decide, and whether anyone obeys.
 * =============================================================================
 *  HOW THE BAND DECIDES (form(), re-read every year from its size and customs):
 *    talk       a small band with no strong ruler talks it over until nearly
 *               everyone agrees (two in three adults) [src~ Boehm 1999]
 *    council    in a bigger or more ranked group the elders of standing decide
 *    ruler      where custom defers to rank (C_HIER high) the chief or king does
 *    assembly   a literate town with weak ranks votes, a simple majority
 *               [src~ Athens; the assemblies of the medieval communes]
 *
 *  A LAW IS PROPOSED ONLY FOR A PROBLEM: each year measure() scores how badly
 *  each law is wanted (0..100) from what happened that year: thefts, assaults,
 *  killings, houses burned, bowel sickness, hungry winters, game running out,
 *  slaves held. Each one who decides weighs the need against their own values.
 *  A law whose problem has gone, or that nobody keeps, may be dropped.
 *
 *  KEEPING IT: lawForce drifts toward what the group can enforce: gossip in a
 *  small band, a respected ruler, writing it down, constables (W_SAFE). In a
 *  town of hundreds with none of these a law is mostly words.
 *  effect() = the strength other files read, 0..100.
 *
 *  THE ELEVEN LAWS and what reads them
 *    THEFT      thieves are sought out and pay double   household/Theft, inquiry()
 *    PEACE      no weapon drawn in the camp             society/Conflict
 *    WERGILD    a killing is paid for, not avenged      society/Conflict.justice
 *    GRANARY    a tenth of the harvest is laid by       land/Farming, granary()
 *    GAME       spare the animals that are running out  land/Game.hunt
 *    HEARTHS    fires are covered at night              weather/Disasters
 *    CLEAN      filth is kept away from the water       land/Dirt
 *    ISOLATE    the sick are kept apart                 pathogen/Contagion
 *    FREEDOM    nobody may be held as a slave           year()
 *    DEBT       debts wiped out, land safe, lenders shy  hardship/Debt
 *    PRICE      a ceiling on the price of food, which also empties the stalls   market/Market
 *  [src~ blood money and fines for theft are among the oldest written laws (Ur-Nammu,
 *  ~2100 BCE); Ragusa set the first quarantine in 1377]
 *
 *  Random numbers come from w.lawRng, except ISOLATE's in Contagion (w.rng, and
 *  only while that law stands). -Dmeatbox.law=off : no laws.
 */
public final class Laws {
    private Laws() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.law")) || Society.OFF || Hearths.OFF;

    public static final int THEFT = 0, PEACE = 1, WERGILD = 2, GRANARY = 3, GAME = 4, HEARTHS = 5, CLEAN = 6, ISOLATE = 7, FREEDOM = 8, DEBT = 9, PRICE = 10, N = 11;
    public static final String[] NAME = {"Thieves pay back double", "No weapon is drawn in the camp", "A killing is paid for, not avenged",
            "A tenth of every harvest goes to the common granary", "Animals that are running out are not hunted", "Fires are covered at night",
            "Filth is kept away from the water", "The sick are kept apart", "Nobody may be held as a slave",
            "Debts are wiped out, and no land is taken for them", "Food is sold at a fair price"};

    public static final int TALK = 0, COUNCIL = 1, RULER = 2, ASSEMBLY = 3;
    static final String[] FORM = {"everyone talks it over", "a council of elders", "the ruler's word", "a voting assembly"};
    static final int WRITING = Techs.get("writing").id, ALPHABET = Techs.get("alphabet").id, GERMS = Techs.get("germ_theory").id;

    static final int WANTED = 35;            // need at which a law is worth raising [tune]
    static final int LEVY_PCT = 10;          // the tithe [src~ the usual rate from Mesopotamia to medieval Europe]
    static final int GRANARY_DAYS = 120;     // it stops filling at this many days of food
    static final int SCARCE = 3000;          // w.gameWild (of 10000) under which a species is spared
    static final int KEEP_YEARS = 8;         // a law is given this long before anyone moves to drop it

    /** Is law k in force on paper? */
    public static boolean made(World w, int k) { return w.lawSince[k] != 0; }

    /** How strongly law k works today, 0..100 (0 = no such law). */
    public static int effect(World w, int k) { return w.lawSince[k] == 0 ? 0 : w.lawForce[k]; }

    /** Daily: the granary; yearly, in February: measure the troubles, enforce, decide. */
    public static void day(World w) {
        if (OFF || w.popCount == 0) return;
        granary(w);
        if (w.day % 365 == 40 && w.day > 365) year(w);
    }

    // =====================================================================================
    //  THE YEAR'S BUSINESS
    // =====================================================================================
    /** Reads the year's troubles, lets old laws settle or fade, and brings the most wanted question to a decision. */
    static void year(World w) {
        measure(w);
        w.lawForm = form(w);
        int can = enforcement(w);
        for (int k = 0; k < N; k++) if (made(w, k)) w.lawForce[k] += (can - w.lawForce[k]) / 4 + Integer.signum(can - w.lawForce[k]);
        int most = -1;
        for (int k = 0; k < N; k++) if (!made(w, k) && w.lawNeed[k] >= WANTED && (most < 0 || w.lawNeed[k] > w.lawNeed[most])) most = k;
        if (most >= 0) propose(w, most, can);
        for (int k = 0; k < N; k++)
            if (made(w, k) && k != FREEDOM && w.day - w.lawSince[k] > KEEP_YEARS * 365 && w.lawNeed[k] < 5 && w.lawForce[k] < 40 && w.lawRng.below(100) < 15) {
                w.lawSince[k] = 0;
                w.lawRepealed++;
                Society.history(w, Society.H_LAW, NOBODY, "nobody keeps the old law any more: \"" + NAME[k] + "\"");
            }
        if (made(w, FREEDOM)) {
            int freed = 0;
            for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.station[p] != Society.ST_FREE && w.lawRng.below(100) < effect(w, FREEDOM)) { w.station[p] = Society.ST_FREE; freed++; }
            if (freed > 0) Society.history(w, Society.H_LAW, NOBODY, freed + (freed == 1 ? " slave or captive was" : " slaves and captives were") + " set free by law");
        }
    }

    /** What went wrong this year, as a need for each law, 0..100, blended with the last years' (people forget slowly). */
    public static void measure(World w) {
        int pop = Math.max(20, w.popCount);
        int[] now = {w.thefts, w.assaults, w.homicides, w.disCount[meatbox.weather.Disasters.K_FIRE], bowel(w), plague(w), w.gameExtinct, w.landTaken + w.bondedEver, w.riots};
        int[] d = new int[now.length];
        for (int i = 0; i < now.length; i++) { d[i] = Math.max(0, now[i] - w.lawBase[i]); w.lawBase[i] = now[i]; }
        int[] need = new int[N];
        need[THEFT] = d[0] * 1500 / pop;                                         // [tune] one theft a year per 40 people = wanted
        need[PEACE] = d[1] * 1500 / pop + d[2] * 30;
        need[WERGILD] = d[2] * 60;
        need[GRANARY] = !Farming.farms(w) ? 0 : (w.harvestPct < 85 || w.foodQ < 65536 ? 60 : 10) + (w.disDay[meatbox.weather.Disasters.K_DROUGHT] > w.day - 365 && w.disDay[meatbox.weather.Disasters.K_DROUGHT] > 0 ? 30 : 0);
        need[GAME] = d[6] * 80;
        for (int s = 0; s < meatbox.land.Game.NS; s++)
            if (meatbox.land.Game.quarry(s) && w.gameWild[s] > 0 && w.gameWild[s] < SCARCE && meatbox.land.Game.SPECIES[s].presentIn(meatbox.build.Research.calendar(w))) need[GAME] += 15;
        need[HEARTHS] = d[3] * 40;
        need[CLEAN] = d[4] * 400 / pop * (w.known[GERMS] ? 3 : 1) / 3;            // before germs people only suspect the water
        need[ISOLATE] = d[5] * 600 / pop;
        int unfree = 0, bound = 0;                                                // counted first: a share each would round to nothing in a town
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) {
            if (w.station[p] != Society.ST_FREE) unfree++;
            if (meatbox.hardship.Debt.bonded(w, p)) bound++;
        }
        need[FREEDOM] = unfree * 1500 / pop;
        need[DEBT] = (d[7] * 2500 + bound * 800) / pop;
        need[PRICE] = d[8] * 70 + (w.foodPrice > 0 && w.dearDay > w.day - 365 ? 60 : 0);
        for (int k = 0; k < N; k++) w.lawNeed[k] = Math.min(100, (w.lawNeed[k] * 2 + Math.min(100, need[k])) / 3 + (need[k] >= 100 ? 10 : 0));
    }

    /** Deaths so far from bowel infections. */
    static int bowel(World w) { return w.causeCount[id("Gastroenteritis")] + w.causeCount[id("Dysentery")] + w.causeCount[id("Cholera")] + w.causeCount[id("Typhoid fever")]; }

    /** Deaths so far from the infections people see pass from one to another. */
    static int plague(World w) { return w.causeCount[id("Plague")] + w.causeCount[id("Smallpox")] + w.causeCount[id("Measles")] + w.causeCount[id("Influenza")] + w.causeCount[id("Leprosy")] + w.causeCount[id("Tuberculosis")] + w.causeCount[id("Cholera")]; }

    private static final java.util.Map<String, Integer> IDS = new java.util.concurrent.ConcurrentHashMap<>();
    /** A condition's number by its name; id 0 (old age, never counted here) if the catalogue has none. */
    static int id(String name) {
        return IDS.computeIfAbsent(name, n -> {
            for (int i = 0; i < meatbox.illness.Afflictions.COUNT; i++) if (meatbox.illness.Afflictions.TABLE[i].name.equals(n)) return i;
            throw new IllegalStateException("no condition " + n);
        });
    }

    /** How this group decides, from its size, its customs and its letters. */
    public static int form(World w) {
        int hier = Culture.us(w, Culture.C_HIER), lead = Status.leader(w);
        if (hier > 150 && lead != NOBODY) return RULER;
        if (w.known[ALPHABET] && w.popCount >= 150 && hier < 130) return ASSEMBLY;
        return w.popCount > 150 || hier > 110 ? COUNCIL : TALK;
    }

    /** How well this group can make people keep a law, 0..95. */
    public static int enforcement(World w) {
        int lead = Status.leader(w);
        int eyes = Math.max(5, 65 - Math.max(0, w.popCount - 60) / 5);            // everyone sees everything in a small band [src~ Boehm 1999]
        int rule = lead == NOBODY ? 0 : Culture.us(w, Culture.C_HIER) * w.prestige[lead] / HP_MAX / 6;   // 0..42
        int police = Math.min(40, w.wBonus[meatbox.tech.Structures.W_SAFE]);
        return Math.min(95, eyes + rule + police + (w.known[WRITING] ? 10 : 0));
    }

    /** Does p favour law k: the need, their own values, and whom it would touch? */
    static boolean favours(World w, int p, int k) {
        int hier = Culture.of(w, p, Culture.C_HIER) - 128, viol = Culture.of(w, p, Culture.C_VIOL) - 128, share = Culture.of(w, p, Culture.C_SHARE) - 128;
        int s = w.lawNeed[k] - 45 + w.lawRng.below(41) - 20;
        s += switch (k) {
            case THEFT -> (w.caught[p] > 0 ? -40 : 0) + w.tier[p] * 8 - share / 6;   // those with full larders want it most
            case PEACE -> -viol / 3;
            case WERGILD -> -viol / 3 + (w.slain[p] > 0 ? 30 : 0);
            case GRANARY -> share / 3 - w.tier[p] * 10 + (w.known[WRITING] ? 10 : 0);
            case GAME -> w.killDay[p] >= 0 && w.day - w.killDay[p] < 365 ? -20 : 5;
            case FREEDOM -> (w.station[p] != Society.ST_FREE ? 80 : -10) - hier / 2 + (Culture.of(w, p, Culture.C_MERCY) - 128) / 2;
            case DEBT -> (meatbox.hardship.Debt.owes(w, p) ? 60 : 0) + (1 - w.tier[p]) * 25 - hier / 3;   // those who lend are against it
            case PRICE -> (1 - w.tier[p]) * 20 + share / 4;
            default -> 10;
        };
        return s > 0;
    }

    /** Law k is put to those who decide; if they agree it is made. */
    public static void propose(World w, int k, int can) {
        int yes = 0, all = 0, lead = Status.leader(w);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 18 * 365) continue;
            boolean has = switch (w.lawForm) {
                case RULER -> p == lead;
                case COUNCIL -> w.age[p] >= 40 * 365 && w.prestige[p] >= 2500 && w.station[p] == Society.ST_FREE;
                default -> w.station[p] == Society.ST_FREE;
            };
            if (!has) continue;
            all++;
            if (favours(w, p, k)) yes++;
        }
        if (all == 0) return;
        w.lawVotes++;
        boolean passed = w.lawForm == TALK ? yes * 3 >= all * 2 : yes * 2 > all;
        if (!passed) { w.lawRefused++; return; }
        w.lawSince[k] = w.day;
        w.lawTimes[k]++;
        w.lawForce[k] = can * 3 / 4;
        if (k == DEBT) meatbox.hardship.Debt.cancel(w);
        String by = switch (w.lawForm) {
            case RULER -> Society.who(w, lead) + " laid down a law";
            case COUNCIL -> "the elders made a law, " + yes + " of " + all + " for it";
            case ASSEMBLY -> "the assembly passed a law by " + yes + " votes to " + (all - yes);
            default -> "the band talked it over and agreed, " + yes + " of " + all;
        };
        Society.history(w, Society.H_LAW, w.lawForm == RULER ? lead : NOBODY, by + ": \"" + NAME[k] + "\"");
    }

    // =====================================================================================
    //  TRIALS
    // =====================================================================================
    /**
     * A theft whose thief got away: under the THEFT law the matter is tried. Suspicion falls on people with a bad
     * name; the more of the band keeps the law, the likelier the true thief is found. The one judged guilty pays
     * back double, rightly or not. Friends and kin of the accused stand up for them.
     */
    public static void inquiry(World w, int thief, int victim, long kcal) {
        Rng r = w.lawRng;
        if (OFF || !made(w, THEFT) || r.below(100) >= effect(w, THEFT)) return;
        w.trials++;
        int accused = NOBODY, worst = -1;
        if (r.below(100) < 30 + effect(w, THEFT) / 3) accused = thief;            // seen, or found with the food [guess]
        else for (int i = 0; i < 12; i++) {
            int q = r.below(w.popHi);
            if (!w.alive[q] || q == victim || w.age[q] < 14 * 365 || w.hearth[q] == w.hearth[victim]) continue;
            int s = 10000 - w.repute[q] + w.caught[q] * 3000 - Ties.get(w, victim, q) * 40 + r.below(4000);
            if (s > worst) { worst = s; accused = q; }
        }
        if (accused == NOBODY) return;
        int speak = 0;
        for (int q = 0; q < w.popHi; q++)
            if (w.alive[q] && q != accused && (Kin.r(w, q, accused) >= Kin.HALF || Ties.get(w, q, accused) > 50)) speak++;
        int guilty = (accused == thief ? 75 : 45) - Math.min(25, speak * 4) - w.prestige[accused] / 400;
        if (r.below(100) >= guilty) return;                                      // let go
        w.convicted++;
        Hearths.move(w, w.hearth[accused], w.hearth[victim], kcal * 2);
        Repute.blame(w, accused, Repute.K_THEFT);
        Repute.deed(w, accused, -1200, false);
        Ties.add(w, victim, accused, -30);
        Society.note(w, accused, "was judged a thief and made to pay back double" + (accused == thief ? "" : ", though it was not " + (w.sex[accused] == SEX_F ? "her" : "him")));
        if (accused != thief) { w.wrongly++; Ties.add(w, accused, victim, -50); meatbox.body.Health.addStress(w, accused, 1500); }
    }

    /** Under the GAME law: does the hunter let this animal go because its kind is running out? */
    public static boolean spared(World w, int species) {
        return made(w, GAME) && w.gameWild[species] < SCARCE && w.lawRng.below(100) < effect(w, GAME);
    }

    // =====================================================================================
    //  THE COMMON GRANARY
    // =====================================================================================
    /** Harvest day: the part of kcal that goes to the granary (Farming takes it off the crop before it is shared). */
    public static long levy(World w, long kcal) {
        if (OFF || !made(w, GRANARY)) return 0;
        long room = Math.max(0, (long) w.popCount * RATION * GRANARY_DAYS - w.reserve);
        long in = Math.min(room, kcal * LEVY_PCT / 100 * effect(w, GRANARY) / 100);
        w.reserve += in;
        w.reserveIn += in;
        return in;
    }

    /** Daily: grain keeps badly (a tenth a year is lost); when food runs short the doors are opened. */
    public static void granary(World w) {
        if (w.reserve == 0) return;
        w.reserve -= w.reserve / 3650;
        if (w.reserve < RATION) { w.reserve = 0; return; }
        if (w.food >= (long) w.popCount * RATION * 20 && meatbox.hardship.Hardship.hardness(w) < 35) return;
        long out = Math.min(w.reserve, (long) w.popCount * RATION * 7 / 10);
        if (w.day - w.reserveDay > 60) w.log("the common granary is opened");
        w.reserveDay = w.day;
        w.reserve -= out;
        w.reserveOut += out;
        w.food += out;                                                           // into the pot, shared by household/Hearths
        meatbox.diet.Diet.add(w, meatbox.diet.Diet.SRC_GRAIN, out);
    }

    /** The law section of the report. */
    public static String report(World w) {
        if (OFF) return "";
        StringBuilder sb = new StringBuilder(String.format("%nLAW%ndecided by: %s; %d questions raised, %d refused, %d laws dropped%n", FORM[w.lawForm], w.lawVotes, w.lawRefused, w.lawRepealed));
        for (int k = 0; k < N; k++)
            if (made(w, k)) sb.append(String.format("  \"%s\" since year %d, kept %d %%%n", NAME[k], w.lawSince[k] / 365, w.lawForce[k]));
        if (w.trials > 0) sb.append(String.format("  %d thefts tried, %d judged guilty, %d of them innocent%n", w.trials, w.convicted, w.wrongly));
        if (w.reserveIn > 0) sb.append(String.format("  common granary: %,d kcal now (%d days), %,d paid in, %,d given out%n", w.reserve, w.reserve / RATION / Math.max(1, w.popCount), w.reserveIn, w.reserveOut));
        return sb.toString();
    }
}
