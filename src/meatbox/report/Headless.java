package meatbox.report;

import meatbox.build.Crafting;
import meatbox.build.Research;
import meatbox.build.Settlement;
import meatbox.build.Water;
import meatbox.core.Config;
import meatbox.tech.Items;
import meatbox.tech.Materials;
import meatbox.tech.Structures;
import meatbox.tech.Techs;
import meatbox.tech.Units;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.land.Climate;

/**
 * =============================================================================
 *  HEADLESS  -  simulate N years with no window, print the demographics.
 * =============================================================================
 *  Fixed seed, so every run gives the same numbers. (Up to v0.1 the output
 *  matched meatbox_bench.exe exactly; v0.2 changed the rules, so it no longer does.)
 *
 *  Columns: food(d/p) = store in days per person, wood/p = loads per person,
 *  fire% = the worst day's share of heating met that year, fat% = average
 *  energy reserve, land(d/p) = wild food standing on the map, gath(d/p) = food
 *  gathered per person per year, return% = what foragers find vs look for,
 *  coldest = that year's coldest day, winter-dead = deaths that winter,
 *  wood% = standing wood on the map vs old forest everywhere, soil% = the
 *  fields' soil vs good lowland (100 with no fields), rain% = that year's
 *  rain vs normal, moves = camp moves so far.
 *  Rows every 25 years (every 5 for runs of 100 years or less; -Devery=N to change).
 */
public final class Headless {
    private Headless() {}

    /** The --headless run: `years` years from the fixed seed, statistics to stdout. */
    public static void run(World w, Sim sim, int years) { run(w, sim, years, System.out); }

    /** Same as above, but writes to {@code out} - the regression test captures it this way. */
    public static void run(World w, Sim sim, int years, java.io.PrintStream out) {
        long t0 = System.nanoTime();
        int every = Math.max(1, Integer.getInteger("every", years <= 100 ? 5 : 25));
        out.println("year    pop  births  deaths  disab  food(d/p)  wood/p  fire%  trees  fat%  harvest%"
                  + "  land(d/p)  gath(d/p)  return%  coldest  winter-dead  water(d)  thirsty  homes  homeless  tech year    wood%  soil%  rain%  moves");
        long gath0 = 0;
        for (int yr = 1; yr <= years; yr++) {
            int minT = Integer.MAX_VALUE, minFire = 65536, winterDead = 0;
            for (int d = 0; d < 365; d++) {
                int before = w.deaths;
                sim.day();
                minT = Math.min(minT, w.outT);
                minFire = Math.min(minFire, w.fireQ);
                if (Climate.season(w.day % 365) == 0) winterDead += w.deaths - before;
            }
            if (yr % every == 0) {
                yearRow(out, w, yr, every, gath0, minT, minFire, winterDead);
                gath0 = w.gathered;
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;

        StringBuilder sb = new StringBuilder(4096);
        deaths(sb, w);
        timeUse(sb, sim);
        making(sb, w);
        land(sb, w);
        BiologyReport.append(sb, w);
        HealthReport.append(w, sb);
        footer(sb, w, ms);
        out.print(sb);
        out.flush();
    }

    /** One row of the yearly table. gath0 = w.gathered at the last row. */
    static void yearRow(java.io.PrintStream out, World w, int yr, int every, long gath0, int minT, int minFire, int winterDead) {
        int trees = 0;
        for (byte t : w.map) if (t == Config.T_TREE) trees++;
        long fatSum = 0;
        for (int i = 0; i < w.popHi; i++) if (w.alive[i]) fatSum += w.fat[i];
        int pop = Math.max(1, w.popCount);
        long land = 0;
        for (int f : w.forage) land += f;
        int homes = 0;
        for (int b = 0; b < w.bHi; b++) if (Settlement.standing(w, b) && Settlement.type(w, b).kind == Structures.HOME) homes++;
        out.printf("%4d  %5d  %6d  %6d  %5d  %9d  %6d  %5d  %5d  %4d  %8d  %9d  %9d  %7d  %6.1fC  %11d  %8d  %7d  %5d  %8d  %-11s  %5d  %5d  %5d  %5d%n",
                yr, w.popCount, w.births, w.deaths, w.disabledN,
                w.food / Config.RATION / pop, w.wood / pop, minFire * 100 / 65536, trees,
                fatSum / pop / 100, w.harvestPct, land / Config.RATION / pop,
                (w.gathered - gath0) / Config.RATION / pop / every, w.returnQ * 100 / 65536,
                minT / 100.0, winterDead, Water.storeDays(w), w.dehydrated / 365 / every, homes, Settlement.homeless(w),
                Units.year(Research.year(w)), meatbox.land.Trees.woodlandPct(w), meatbox.land.Soil.fieldSoilPct(w), w.rain, w.campMoves);
        w.dehydrated = 0;
    }

    /** The land at the end: ground kinds, the camp, its moves, soil and woods. */
    static void land(StringBuilder sb, World w) {
        int[] n = new int[meatbox.land.Terrain.NG];
        int lo = Integer.MAX_VALUE, hi = 0;
        for (int i = 0; i < Config.MAP_SIZE; i++) { n[w.ground[i]]++; lo = Math.min(lo, w.elev[i]); hi = Math.max(hi, w.elev[i]); }
        sb.append(String.format("%nland: %d-%d m high;", lo, hi));
        for (int g = 0; g < n.length; g++) sb.append(' ').append(meatbox.land.Terrain.G_NAME[g]).append(' ').append(n[g]);
        sb.append(" tiles\n");
        int home = w.homeY * Config.MAP_W + w.homeX;
        sb.append(String.format("camp: tile %d,%d (%s); moved %d times, %d.%d km in all%n", w.homeX, w.homeY,
                meatbox.land.Terrain.describe(w, home), w.campMoves, w.campKm10 / 10, w.campKm10 % 10));
        sb.append(String.format("woods: %d %% of old-forest wood standing, %d loads cut in the run, %s%n",
                meatbox.land.Trees.woodlandPct(w), w.woodCut, w.woodManaged ? "coppiced on rotation" : "not managed"));
        sb.append(String.format("fields: %d now, soil %d %% of good lowland; %d worn fields left to fallow, %d cut out of woodland%n",
                w.fields, meatbox.land.Soil.fieldSoilPct(w), w.fieldsRested, w.fieldsCleared));
        sb.append(meatbox.land.Region.summary(w)).append('\n');
    }

    /** Deaths by age and season, infant deaths, mean age at death, and every cause of death. */
    static void deaths(StringBuilder sb, World w) {
        int[] b = w.ageBucket;
        sb.append(String.format("%ndeaths by age:  <1 %d  1-14 %d  15-49 %d  50-69 %d  70+ %d%n",
                b[0], b[1], b[2], b[3], b[4]));
        sb.append("infant deaths per 1000 births: ")
           .append(w.births == 0 ? 0 : b[0] * 1000 / w.births).append('\n');
        sb.append("mean age at death (all): ")
           .append(w.deaths == 0 ? 0 : w.allAgeSum / w.deaths)
           .append("   (those who reached 15): ")
           .append(w.adultDeaths == 0 ? 0 : w.adultAgeSum / w.adultDeaths).append('\n');
        sb.append(String.format("deaths by season:  winter %d  spring %d  summer %d  autumn %d%n",
                w.seasonDeaths[0], w.seasonDeaths[1], w.seasonDeaths[2], w.seasonDeaths[3]));
        sb.append("causes of death:                       deaths  under-15  mean age\n");
        for (int id = 0; id < Afflictions.COUNT; id++) {
            int n = w.causeCount[id];
            if (n != 0) sb.append(String.format("  %-36s%6d  %8d  %8d%n", Afflictions.TABLE[id].name, n,
                    w.causeKids[id], w.causeAgeSum[id] / n));
        }
    }

    /** Share of person-days per goal, and tiles walked per person-day. */
    static void timeUse(StringBuilder sb, Sim sim) {
        long all = 0;
        for (long g : sim.mind.goalDays) all += g;
        sb.append("how person-days were spent:");
        for (int g = 1; g < World.NGOALS; g++)
            if (g < World.G_SOCIAL || sim.mind.goalDays[g] > 0)          // the pastimes only when someone had one (personality off: none)
            sb.append(String.format("  %s %.1f%%", World.GOAL_NAME[g], all == 0 ? 0 : sim.mind.goalDays[g] * 100.0 / all));
        sb.append(String.format("%ntiles walked per person-day: %.2f%n", all == 0 ? 0 : sim.mind.stepsWalked * 1.0 / all));
    }

    /** Technology, buildings standing, the kit, the stocks. */
    static void making(StringBuilder sb, World w) {
        sb.append(String.format("%ntechnology: like %s (%s) in %s; %d techs new to the band (%d found here, %d from neighbours), %d lost%n",
                Units.year(Research.year(w)), Research.era(w).name(), Units.year(Research.calendar(w)), w.learned, w.invented, w.borrowed, w.forgotten));
        sb.append("age: ").append(meatbox.knowledge.Ages.describe(w)).append('\n');
        String sci = meatbox.knowledge.Scholars.describe(w), ind = meatbox.industry.Industry.report(w);
        if (!sci.isEmpty()) sb.append(sci).append('\n');
        sb.append(meatbox.education.Money.report(w)).append(meatbox.education.University.report(w));
        if (!ind.isEmpty()) sb.append("industry:\n").append(ind).append('\n');
        if (w.vaccinated > 0 || meatbox.medicine.Treatments.care(w) > 0 || w.relearned > 0)
            sb.append(String.format("medicine: doctors reach %d %% of people, %,d vaccinations; %d skills learned again from books%n", meatbox.medicine.Treatments.care(w), w.vaccinated, w.relearned));
        int[] count = new int[Structures.N];
        for (int b = 0; b < w.bHi; b++) if (Settlement.standing(w, b)) count[w.bType[b]]++;
        sb.append(String.format("buildings: %d houses and %d workplaces built during the run, %d fell down; standing:%n",
                w.housesBuilt, w.workplacesBuilt, w.collapsed));
        for (Structures.Structure s : Structures.ALL)
            if (count[s.id] > 0) sb.append(String.format("  %3d x %s%n", count[s.id], s.label()));
        sb.append("kit (have/need, effect):");
        for (int k = 0; k < Items.NKIT; k++)
            sb.append(String.format("  %s %d/%d %d", Items.KIT_NAME[k], w.kitHave[k], w.kitNeed[k], w.kitEff[k]));
        sb.append(String.format("%nitems crafted: %d   stocks:", w.crafted));
        for (int m = 0; m < Materials.NSIM; m++) sb.append(' ').append(Materials.SIM[m]).append(' ').append(Crafting.stock(w, m));
        sb.append(String.format("%nwater: fetched %,d L, drunk %,d L%n", w.fetched / 1000, w.drunk / 1000));
        sb.append(String.format("neighbours: married in %d, married out %d, families joined %d, trade visits %d (%d loads); bands now",
                w.marriedIn, w.marriedOut, w.familiesJoined, w.tradeVisits, w.tradeLoads));
        for (int b = 0; b < (meatbox.society.Society.OFF ? meatbox.core.Config.NEIGHBOURS : w.nBands); b++) if (meatbox.society.Society.OFF || w.bandAlive[b]) sb.append(' ').append(w.bandPop[b]);
        sb.append('\n');
        sb.append(String.format("hunting: %d hunter-days, %d kills, %,d kg, %d hunters hurt%n", w.hunts, w.hunted, w.huntedKg, w.huntInjuries));
        sb.append(meatbox.land.Game.regionLine(w)).append('\n');
        sb.append(String.format("climate: %+.1f C against today, CO2 %d ppm, sea %d m below today's, %d eruptions, %d cold summers; water fouled %d %%, rodents %d %%%n",
                w.climAnom / 100.0, w.co2, -w.seaLevelM, w.eruptions, w.coldSummers, w.contam / 100, w.rodents / 100));
        sb.append(String.format("farming: %d fields, last harvest %d ha = %,d kcal; all harvests %,d kcal; herds gave %,d kcal; herds now:",
                w.fields, w.lastHarvestHa, w.lastHarvest, w.harvested, w.herdKcal));
        for (meatbox.tech.Animals.Animal a : meatbox.tech.Animals.ALL) if (w.herd[a.id] >= 100) sb.append(' ').append(w.herd[a.id] / 100).append(' ').append(a.many);
        sb.append('\n');
        sb.append(String.format("gardens gave %,d kcal; orchards %d ha bearing (%d planted), gave %,d kcal; fibre grown %d loads; trade goods grown %d loads%n",
                w.gardenKcal, w.orchardHa, meatbox.land.Farming.orchardTotal(w), w.orchardKcal, w.fibreGrown, w.goodsGrown));
        sb.append(meatbox.weather.Disasters.report(w));
        sb.append(meatbox.market.Market.report(w));
        sb.append(meatbox.wild.Beasts.report(w));
        sb.append(meatbox.boats.Boats.report(w));
        sb.append(meatbox.play.Play.report(w));
        sb.append(meatbox.hardship.Hardship.report(w));
        sb.append(meatbox.arts.Arts.report(w));
        sb.append(meatbox.law.Laws.report(w));
        if (!meatbox.society.Society.OFF) sb.append(meatbox.society.Report.text(w, Integer.getInteger("history", 40)));
        sb.append(meatbox.household.Estate.report(w));
        sb.append(meatbox.lang.Speech.report(w));
    }

    /** A sanity check on the alive flags, and the speed. */
    static void footer(StringBuilder sb, World w, long ms) {
        int aliveFlags = 0;
        for (int i = 0; i < w.popHi; i++) if (w.alive[i]) aliveFlags++;
        if (aliveFlags != w.popCount) sb.append("INVARIANT FAILED: alive flags != pop_count\n");
        sb.append("person-days simulated: ").append(w.personDays).append('\n');
        sb.append("elapsed ms: ").append(ms).append('\n');
        if (w.personDays > 0)
            sb.append(String.format("ns per person-day: %.1f%n", ms * 1e6 / w.personDays));
    }
}
