package meatbox;

import meatbox.build.Research;
import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.illness.Catalogue;
import meatbox.tech.TechCatalogue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static meatbox.core.World.*;

/**
 * =============================================================================
 *  MAKING TEST  -  the catalogue holds together, needs come in order, bands meet
 * =============================================================================
 *  1. TechCatalogue.check() finds no problems (unknown keys, bad dates, sizes).
 *  2. docs/tech-catalogue.md is what the tables generate (re-run the generator
 *     after editing src/meatbox/tech/).
 *  3. Water first: with the camp's water and food stores emptied every
 *     morning, nobody builds, crafts, gathers or works a trade, and more
 *     people fetch water than on an ordinary day (only as many as it takes:
 *     the urge falls as the store fills during the day).
 *  4. Shelter last, but it happens: in an ordinary 20 years people build and
 *     craft, the young learn the band's skills, and nobody dies of thirst.
 *  5. Neighbours: in those 20 years people marry in and out of other bands,
 *     the head count is unchanged by it, and trade parties come.
 *  6. A band of 12 left alone gets families from the neighbours.
 *  7. A band of 10 with no neighbours left loses a skill when the last who
 *     could do it dies (the Tasmanian effect).
 *  8. Farming: a world started in 8,000 BCE clears fields, harvests, and
 *     keeps herds within 20 years; hunters kill game.
 *  9. Crops: the first fields grow the founder cereals of the Near East;
 *     by 1700 CE potatoes are in the rotation, and no tropical crop ever is.
 * 10. Gardens, orchards, fibre and trade crops: a world started in 1,000 BCE
 *     has kitchen gardens, plants orchards that bear within 20 years, grows
 *     flax for the fibre stock and dyes, oil and herbs to trade.
 *
 *  Run with  test.sh  /  test.bat  (also in --quick). Exit 0 = pass.
 */
public final class MakingTest {
    public static void main(String[] args) throws Exception {
        int fails = 0;

        // ---- 1. catalogue checks ---------------------------------------------
        List<String> bad = TechCatalogue.check();
        for (String b : bad) System.out.println("  catalogue: " + b);
        System.out.println("catalogue problems: " + bad.size());
        if (!bad.isEmpty()) { System.out.println("  FAIL: fix the tables in src/meatbox/tech/"); fails++; }

        // ---- 2. the doc is current -------------------------------------------
        Path doc = Path.of("docs/tech-catalogue.md");
        if (Files.exists(doc)) {
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            PrintStream old = System.out;
            System.setOut(new PrintStream(buf, true, StandardCharsets.UTF_8));
            try { TechCatalogue.main(new String[0]); } finally { System.setOut(old); }
            String want = buf.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
            String have = Files.readString(doc, StandardCharsets.UTF_8).replace("\r\n", "\n");
            boolean same = want.equals(have);
            System.out.println("docs/tech-catalogue.md up to date: " + same);
            if (!same) {
                System.out.println("  FAIL: run  java -cp out meatbox.tech.TechCatalogue > docs/tech-catalogue.md");
                fails++;
            }
        } else System.out.println("docs/tech-catalogue.md not found (run from the repo folder to check it)");

        // ---- 3. water first ---------------------------------------------------
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        for (int d = 0; d < 365 + 150; d++) sim.day();         // a settled camp, in early June: in a glacial January the
        int[] normal = goals(w, sim, 30, false);                // camp drinks at the river and winter fetching is already high
        int[] dry = goals(w, sim, 3, true);
        // making water vessels while they are too few is a water job (Mind.choose), not shelter work
        boolean vesselCraft = w.craftItem >= 0 && meatbox.tech.Items.ALL.get(w.craftItem).kit == meatbox.tech.Items.K_VESSEL;
        int shelterDry = dry[G_BUILD] + (vesselCraft ? 0 : dry[G_CRAFT]) + dry[G_GATHER] + dry[G_TRADE];
        int shelterNormal = normal[G_BUILD] + normal[G_CRAFT] + normal[G_GATHER] + normal[G_TRADE];
        int dryPct = dry[G_WATER] * 100 / Math.max(1, sum(dry));
        int normalPct = normal[G_WATER] * 100 / Math.max(1, sum(normal));
        System.out.printf("ordinary days: %d%% fetch water, %d shelter jobs; dry and hungry days: %d%% fetch water, %d shelter jobs%n",
                normalPct, shelterNormal, dryPct, shelterDry);
        if (shelterDry != 0) { System.out.println("  FAIL: shelter work while there is no water or food"); fails++; }
        if (dryPct <= normalPct) { System.out.println("  FAIL: an empty water store should send people for water"); fails++; }

        // ---- 4. shelter happens ------------------------------------------------
        World w2 = Main.newWorld(Main.FIXED_SEED);
        Sim sim2 = new Sim(w2);
        int[] thirst = {0};
        w2.onDeath = p -> { if (w2.cause[p] == Catalogue.DEHYDRATION.id) thirst[0]++; };
        int[] all = new int[NGOALS];
        int startYear = Research.year(w2);
        for (int d = 0; d < 20 * 365; d++) {
            sim2.day();
            for (int p = 0; p < w2.popHi; p++) if (w2.alive[p]) all[w2.mind[p * MIND_N + M_GOAL] & 0xFF]++;
        }
        System.out.printf("20 years: %d build days, %d craft days, %d items made, %d buildings put up, lives like %d -> %d, %d died of thirst%n",
                all[G_BUILD], all[G_CRAFT], w2.crafted, w2.housesBuilt + w2.workplacesBuilt, startYear, Research.year(w2), thirst[0]);
        if (all[G_BUILD] == 0 || all[G_CRAFT] == 0) { System.out.println("  FAIL: nobody ever built or crafted"); fails++; }
        int kids = 0, kidKnow = 0;                               // know-how is handed down
        for (int p = 0; p < w2.popHi; p++) if (w2.alive[p] && w2.origin[p] == 0 && w2.years(w2.age[p]) >= 12 && w2.years(w2.age[p]) < 20) { kids++; kidKnow += w2.knowN[p]; }
        System.out.printf("  people 12-19 born here can do %.1f things each%n", kids == 0 ? 0 : kidKnow / (double) kids);
        if (kids == 0 || kidKnow < kids * 10) { System.out.println("  FAIL: the young never learned the band's skills"); fails++; }
        if (thirst[0] > 0) { System.out.println("  FAIL: people died of thirst beside a river"); fails++; }

        // ---- 5. neighbours ----------------------------------------------------
        System.out.printf("20 years: married in %d, out %d, families joined %d, trade visits %d (%d loads)%n",
                w2.marriedIn, w2.marriedOut, w2.familiesJoined, w2.tradeVisits, w2.tradeLoads);
        if (w2.marriedIn == 0 || w2.marriedOut == 0) { System.out.println("  FAIL: no marriages across band lines"); fails++; }
        if (w2.tradeVisits == 0) { System.out.println("  FAIL: no trade in 20 years"); fails++; }

        // ---- 6. a small band is not left alone ---------------------------------
        World w3 = Main.newWorld(Main.FIXED_SEED);
        Sim sim3 = new Sim(w3);
        for (int p = 0, kept = 0; p < w3.popHi; p++)            // only 12 stay
            if (w3.alive[p] && ++kept > 12) w3.leave(p);
        for (int d = 0; d < 3 * 365; d++) sim3.day();
        System.out.printf("a band of 12, 3 years on: %d people, %d families joined%n", w3.popCount, w3.familiesJoined);
        if (w3.familiesJoined == 0) { System.out.println("  FAIL: nobody came to help a band of 12"); fails++; }

        // ---- 7. too few minds forget ----------------------------------------------
        World w4 = farmWorld();                                   // started in 8,000 BCE: plenty to forget
        Sim sim4 = new Sim(w4);
        for (int p = 0, kept = 0; p < w4.popHi; p++) if (w4.alive[p] && ++kept > 10) w4.leave(p);
        for (int d = 0; d < 20 * 365; d++) {
            java.util.Arrays.fill(w4.bandPop, 0);                 // nobody left around them
            sim4.day();
        }
        System.out.printf("a lone band of 10, 20 years on: %d people, %d skills forgotten%n", w4.popCount, w4.forgotten);
        if (w4.forgotten == 0) { System.out.println("  FAIL: a lone handful kept every skill"); fails++; }

        // ---- 8. farming and hunting ---------------------------------------------
        World w5 = farmWorld();
        Sim sim5 = new Sim(w5);
        for (int d = 0; d < 20 * 365; d++) sim5.day();
        System.out.printf("from 8,000 BCE, 20 years: %d fields, %,d kcal harvested, %d head in herds, %d kills%n",
                w5.fields, w5.harvested, meatbox.land.Farming.herdHead(w5), w5.hunted);
        if (w5.fields == 0 || w5.harvested == 0) { System.out.println("  FAIL: farmers never harvested"); fails++; }
        if (meatbox.land.Farming.herdHead(w5) == 0) { System.out.println("  FAIL: no herds"); fails++; }
        if (w5.hunted == 0) { System.out.println("  FAIL: nobody killed any game"); fails++; }

        // ---- 9. crops -------------------------------------------------------------
        String first = meatbox.tech.Crops.names(meatbox.tech.Crops.rotation(-9_000));
        String later = meatbox.tech.Crops.names(meatbox.tech.Crops.rotation(1_700));
        System.out.printf("%d crops in the catalogue; fields in 9,000 BCE: %s; in 1700 CE: %s%n", meatbox.tech.Crops.N, first, later);
        if (!first.contains("barley") || !first.contains("emmer")) { System.out.println("  FAIL: the first fields should be barley and emmer"); fails++; }
        if (!later.contains("potato")) { System.out.println("  FAIL: no potatoes by 1700"); fails++; }
        for (meatbox.tech.Crops.Crop c : meatbox.tech.Crops.fieldCrops(2_000))
            if (c.here() == meatbox.tech.Crops.NEVER) { System.out.println("  FAIL: " + c.name() + " cannot ripen here"); fails++; }

        // ---- 10. gardens, orchards, fibre and trade crops -------------------------
        World w6 = Main.newWorld(Main.FIXED_SEED);
        meatbox.build.Research.start(w6, -1_000);
        Sim sim6 = new Sim(w6);
        for (int d = 0; d < 20 * 365; d++) sim6.day();
        System.out.printf("from 1,000 BCE, 20 years: gardens %,d kcal, orchards %d ha bearing (%,d kcal), %d loads of fibre, %d loads of trade goods%n",
                w6.gardenKcal, w6.orchardHa, w6.orchardKcal, w6.fibreGrown, w6.goodsGrown);
        if (w6.gardenKcal == 0) { System.out.println("  FAIL: no kitchen gardens"); fails++; }
        if (w6.orchardKcal == 0) { System.out.println("  FAIL: no orchard ever bore fruit"); fails++; }
        if (w6.fibreGrown == 0) { System.out.println("  FAIL: no flax grown"); fails++; }
        if (w6.goodsGrown == 0) { System.out.println("  FAIL: no trade crops grown"); fails++; }

        System.out.println(fails == 0 ? "PASS" : "FAIL (" + fails + ")");
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Run `days` days and count everyone's goal each evening. With `empty`, the
     *  camp's water and food stores are emptied every morning first. */
    static int[] goals(World w, Sim sim, int days, boolean empty) {
        int[] n = new int[NGOALS];
        for (int d = 0; d < days; d++) {
            if (empty) { w.water = 0; w.food = 0; }
            boolean vessel = vessel(w);
            sim.day();
            vessel |= vessel(w);                                   // vessels were the job at some point today: crafting them is water work
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p]) continue;
                int g = w.mind[p * MIND_N + M_GOAL] & 0xFF;
                if (g == G_CRAFT && vessel && empty) g = G_WATER;
                n[g]++;
            }
        }
        return n;
    }

    /** The fixed-seed world, but starting in 8,000 BCE (farming and the first herds known). */
    static World farmWorld() {
        World w = Main.newWorld(Main.FIXED_SEED);
        meatbox.build.Research.start(w, -8_000);
        return w;
    }

    static boolean vessel(World w) { return w.craftItem >= 0 && meatbox.tech.Items.ALL.get(w.craftItem).kit == meatbox.tech.Items.K_VESSEL; }

    static int sum(int[] a) { int s = 0; for (int x : a) s += x; return s; }
}
