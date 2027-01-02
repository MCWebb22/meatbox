package meatbox.hardship;

import meatbox.arts.Arts;
import meatbox.arts.Works;
import meatbox.body.Health;
import meatbox.build.Settlement;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.household.Estate;
import meatbox.household.Hearths;
import meatbox.land.Farming;
import meatbox.law.Laws;
import meatbox.society.Bonds;
import meatbox.society.Culture;
import meatbox.society.Neighbours;
import meatbox.society.Society;
import meatbox.society.Ties;
import meatbox.weather.Disasters;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  HARDSHIP  -  a bad harvest, and everything it sets off.
 * =============================================================================
 *  Farmers only. The chain: weather and luck make the harvest; the harvest sets
 *  the stores; the stores set the price of food (market/Market) and hardness().
 *
 *  RESERVES: farmers sow for the year ahead and RESERVE_DAYS over, no more
 *    [src~ Halstead 1989: farmers aim at a "normal surplus" against a bad year, not
 *    at years of food]. Where many people know a tale of a famine or a drought
 *    they keep up to TALE_DAYS more (arts/Arts).
 *  DEBT: Debt.lend, Debt.settle.
 *  MARRIAGE is put off in hard times, and a man in debt is a poor match
 *    [src~ Wrigley and Schofield 1981: marriages in England fell when food was dear].
 *  SERVICE: in autumn a poor family may send a child of SERVE_MIN..SERVE_MAX to
 *    live and work in a rich household; most come home or marry within some years
 *    [src~ Laslett, Hajnal: life-cycle servants].
 *  RIOT: when many go hungry beside a full barn, a crowd opens it
 *    [src~ E. P. Thompson 1971 on food riots].
 *  FLIGHT: a landless family sunk in debt may slip away to another band.
 *  FAMINE is declared, and remembered in songs, when stores cover
 *    less than a quarter of what is needed until the harvest (FAMINE_HARD) for a month.
 *
 *  -Dmeatbox.hardship=off : none of this, and the old sowing plan.
 *  Random numbers: w.hardRng.
 */
public final class Hardship {
    private Hardship() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.hardship")) || Hearths.OFF;

    static final int RESERVE_DAYS = 45;            // [tune] [src~ McCloskey and Nash 1984: little grain was carried over in medieval England] food farmers want left over when the new harvest comes in
    static final long SEED_KCAL = 440_000;         // [src~] 130 kg of grain a hectare: about two bushels an acre
    static final int MILK_PCT = 50;                // [tune] so that animals give nearer the tenth of all food they gave in England in 1300 [src Broadberry et al. 2010, table 19]
    static final int TALE_DAYS = 45;               // [guess] more, where everyone knows what a famine is
    static final int SERVE_DAY = 315, SERVE_MIN = 11, SERVE_MAX = 17;    // [src~] hiring at Martinmas, 11 November
    static final int SERVE_LAST = 1920;            // [src~] living-in servants all but vanish after the First World War
    static final int SERVE_PCT = 35;               // [guess] of poor families with a child of that age, a year
    static final int HOME_PCT = 25;                // [guess] of servants go home each year
    static final int FLEE_PCT = 8;                 // [guess] of landless indebted families, a year
    static final int FAMINE_HARD = 75, FAMINE_LEAN = 30;   // [guess]
    static final int RIOT_HUNGRY_PCT = 20;         // [guess] % of households with next to nothing

    /** Does this band live by its fields, so that all this applies? */
    public static boolean on(World w) { return !OFF && Farming.farms(w) && w.lastHarvest > 0; }

    /** Days until the next harvest. */
    public static int toHarvest(World w) { return (HARVEST_DAY - w.day % 365 + 365) % 365; }

    /** Days of food beyond the next harvest that people here mean to keep. */
    public static int reserveDays(World w) { return RESERVE_DAYS + TALE_DAYS * w.taleShare / 100; }

    /** 0..100: how far the stores fall short of reaching the next harvest. */
    public static int hardness(World w) {
        if (!on(w)) return 0;
        long need = (long) w.popCount * RATION * Math.max(20, toHarvest(w));
        return (int) Math.max(0, 100 - w.food * 100 / Math.max(1, need));
    }

    /**
     * Hectares to sow (Farming.wantHa), at most `most`: what a usual harvest needs to give, so that a year later the
     * reserve is still there. Counts what is in store now and what herds, gardens and orchards gave last year.
     */
    public static int sow(World w, int most) {
        long perHa = w.hardYield > 0 ? w.hardYield : 2_000_000;                       // what a hectare gives in a usual year, as people remember it
        long people = Math.max(1, (long) w.popCount * RATION);
        long left = w.food - people * toHarvest(w);                                   // what will be left when the harvest comes in
        long need = people * (365 + reserveDays(w)) - w.otherFood * 9 / 10 - left;
        return (int) Math.max(most / 10, Math.min(most, need / perHa + 1));
    }

    /** Grain kept back as seed from a harvest of ha hectares. */
    public static long seed(World w, int ha) { return OFF ? 0 : ha * SEED_KCAL; }

    /** Harvest day: people remember what a hectare gives in a usual year (kcal = eatable, before luck `pct`). */
    public static void harvested(World w, int ha, long kcal, int pct) {
        if (OFF || ha == 0) return;
        long usual = Math.max(300_000, kcal * 100 / Math.max(30, pct) / ha);
        w.hardYield = w.hardYield == 0 ? usual : (w.hardYield * 3 + usual) / 4;
    }

    /** % of its full milk a herd gives people today: the young drink part, and cows, ewes and goats are dry in winter. */
    public static int milk(World w) { int d = w.day % 365; return OFF ? 100 : d >= 90 && d < 310 ? MILK_PCT : MILK_PCT / 10; }   // [src~] grass-fed animals calve in spring and milk for 6-8 months

    /** Daily, after the market and society. */
    public static void day(World w) {
        if (OFF || w.popCount == 0) return;
        int doy = w.day % 365;
        if (doy == 0) {                                                               // what came in besides grain last year
            long now = w.herdKcal + w.gardenKcal + w.orchardKcal;
            w.otherFood = now - w.otherBase;
            w.otherBase = now;
        }
        if (w.day % 30 == 25) tales(w);
        if (!on(w)) return;
        if (w.day % 7 == 5) { Debt.lend(w); riot(w); }
        if (doy == Debt.SETTLE_DAY) Debt.settle(w);
        if (doy == SERVE_DAY) service(w);
        if (doy == SERVE_DAY + 5) flight(w);
        if (w.day % 30 == 26) strain(w);
        famine(w);
    }

    /** Monthly: how many grown people know a tale of a famine or a drought, %. */
    static void tales(World w) {
        int n = 0, know = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 16 * 365) continue;
            n++;
            for (int i = 0; i < Arts.REP; i++) {
                int k = w.artRep[p * Arts.REP + i];
                if (k != Works.NONE && Works.alive(w, k) && (w.wkDis[k] == Disasters.K_FAMINE || w.wkDis[k] == Disasters.K_DROUGHT)) { know++; break; }
            }
        }
        w.taleShare = n == 0 ? 0 : know * 100 / n;
    }

    /** Monthly: owing weighs on people, and on their marriages. */
    static void strain(World w) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || !Debt.owes(w, p)) continue;
            int hit = Debt.bonded(w, p) ? 400 : 150;                              // [guess]
            Health.addStress(w, p, hit);
            int s = Bonds.spouseOf(w, p);
            if (s == NOBODY) continue;
            Health.addStress(w, s, hit);
            if (w.hardRng.below(100) < 15) Ties.both(w, p, s, -3);                 // quarrels about money
        }
    }

    // =====================================================================================
    //  MARRIAGE (society/Bonds)
    // =====================================================================================
    /** % of the usual courting that goes on in times like these. */
    public static int courting(World w) { return OFF ? 100 : 100 - hardness(w) / 2; }

    /** How much less appealing a man who owes is. */
    public static int badMatch(World w, int man) { return OFF || !Debt.owes(w, man) ? 0 : Debt.bonded(w, man) ? 500 : 200; }

    // =====================================================================================
    //  SERVICE
    // =====================================================================================
    /** The keeper of the household p serves in, or NOBODY (Hearths.keeper). */
    public static int master(World w, int p) {
        int m = w.master[p];
        return !OFF && m != NOBODY && w.alive[m] && w.serial[m] == w.masterSer[p] ? m : NOBODY;
    }

    /** Autumn: servants who have had enough go home; poor families send a child to a rich house. */
    public static void service(World w) {
        Rng r = w.hardRng;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.master[p] == NOBODY) continue;
            if (master(w, p) == NOBODY || years(w.age[p]) >= 25 || Bonds.spouseOf(w, p) != NOBODY || r.below(100) < HOME_PCT) w.master[p] = (char) NOBODY;
        }
        if (Culture.us(w, Culture.C_SHARE) > 190 || meatbox.build.Research.year(w) > SERVE_LAST) return;
        java.util.List<Integer> rich = new java.util.ArrayList<>();
        for (int k = 0; k < w.popHi; k++)
            if (w.alive[k] && w.hearth[k] == k && w.tier[k] == 2 && w.larder[k] > (long) Hearths.need(w, k) * (toHarvest(w) + 30)) rich.add(k);
        if (rich.isEmpty()) return;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.station[p] != Society.ST_FREE || w.master[p] != NOBODY || w.eduYear[p] > 0) continue;
            int y = years(w.age[p]), k = w.hearth[p];
            if (y < SERVE_MIN || y > SERVE_MAX || w.tier[p] != 0 || k == p || w.hhSize[k] < 3) continue;
            boolean pressed = w.larder[k] < (long) Hearths.need(w, k) * toHarvest(w) || Debt.owes(w, Estate.head(w, k));
            if (!pressed || r.below(100) >= SERVE_PCT) continue;
            int m = rich.get(r.below(rich.size()));
            if (m == k) continue;
            w.master[p] = (char) m; w.masterSer[p] = w.serial[m];
            w.served++;
            if (w.home[m] != NOBODY && w.home[p] != w.home[m]) Settlement.moveIn(w, p, w.home[m]);
            Society.note(w, p, "went into service with " + Society.who(w, m));
        }
    }

    // =====================================================================================
    //  RIOT, FLIGHT, FAMINE
    // =====================================================================================
    /** Weekly: when many are hungry beside a full barn, they open it. */
    public static void riot(World w) {
        if (w.day - w.riotDay < 180 || w.popCount < 40) return;
        int homes = 0, empty = 0, full = NOBODY;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            homes++;
            if (w.larder[k] < Hearths.need(w, k) * 7L) empty++;
            if (full == NOBODY || w.larder[k] > w.larder[full]) full = k;
        }
        if (full == NOBODY || empty * 100 < homes * RIOT_HUNGRY_PCT || empty < 4) return;
        long hoard = w.larder[full] - (long) Hearths.need(w, full) * (toHarvest(w) + 30);
        if (hoard < (long) empty * RATION * 20) return;                             // nothing worth a riot
        if (w.hardRng.below(100) >= 25 * (100 - Laws.effect(w, Laws.PEACE) / 2) / 100) return;
        w.riotDay = w.day;
        w.riots++;
        long each = hoard / 2 / empty;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k || k == full || w.larder[k] >= Hearths.need(w, k) * 7L) continue;
            Hearths.move(w, full, k, each);
            Ties.add(w, full, k, -30);
        }
        Health.addStress(w, full, 2000);
        Society.history(w, Society.H_CRIME, NOBODY, "a hungry crowd broke open the barn of " + Society.who(w, Estate.head(w, full)) + " and shared out the grain");
    }

    /** After the harvest: some landless families sunk in debt slip away to another band. */
    static void flight(World w) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || !Debt.bonded(w, p) || w.popCount < 40 || w.hardRng.below(100) >= FLEE_PCT) continue;
            int mom = w.sex[p] == SEX_F ? p : Bonds.spouseOf(w, p);
            if (mom == NOBODY) continue;
            String lender = Society.who(w, w.owesTo[p]);
            if (Neighbours.familyLeaves(w, mom, "to get away from a debt to " + lender)) w.fled++;
        }
    }

    /** Daily: a famine is declared after FAMINE_LEAN days with stores FAMINE_HARD % short of the next harvest. */
    static void famine(World w) {
        w.leanDays = hardness(w) >= FAMINE_HARD ? w.leanDays + 1 : Math.max(0, w.leanDays - 2);
        if (w.leanDays != FAMINE_LEAN || w.disDay[Disasters.K_FAMINE] > 0 && w.day - w.disDay[Disasters.K_FAMINE] < 300) return;
        Disasters.record(w, Disasters.K_FAMINE, "famine: food for " + w.food / RATION / Math.max(1, w.popCount) + " days, and " + toHarvest(w) + " to the harvest");
    }

    // =====================================================================================
    //  PEOPLE COME AND GO; REPORT
    // =====================================================================================
    /** A new person: no debt, no master. */
    public static void clear(World w, int p) { Debt.clear(w, p); w.master[p] = (char) NOBODY; w.masterSer[p] = 0; }

    /** The hardship section of the report: "" before farming. */
    public static String report(World w) {
        if (!on(w)) return "";
        int[] c = Debt.count(w);
        int serve = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && master(w, p) != NOBODY) serve++;
        return String.format("%nHARD TIMES%nstores short of the next harvest by %d %%; people mean to keep %d days over (%d %% know a tale of famine or drought)%n"
                + "  %d loans of grain, %d paid back, %d wiped out, %d refused; %d households owe now, %d work it off%n"
                + "  land taken for debt %d times (%.1f ha); %d children sent into service, %d serving now; %d families fled; %d riots; %d famines%n",
                hardness(w), reserveDays(w), w.taleShare, w.loans, w.loansPaid, w.loansVoid, w.noLoan, c[0], c[1],
                w.landTaken, w.landLost / 100.0, w.served, serve, w.fled, w.riots, w.disCount[Disasters.K_FAMINE]);
    }

    /** What weighs on p, for their page: "" if nothing. */
    public static String person(World w, int p) {
        if (OFF || !w.alive[p]) return "";
        String s = "";
        if (Debt.owes(w, p)) s = "Owes " + w.owes[p] / RATION + " days of food to " + Society.who(w, w.owesTo[p]) + (Debt.bonded(w, p) ? " and works it off in their fields" : "") + "\n";
        long owed = 0;
        for (int q = 0; q < w.popHi; q++) if (w.alive[q] && w.owesTo[q] == p && Debt.owes(w, q)) owed += w.owes[q];
        if (owed > 0) s += "Is owed " + owed / RATION + " days of food\n";
        int m = master(w, p);
        return m == NOBODY ? s : s + "In service with " + Society.who(w, m) + "\n";
    }
}
