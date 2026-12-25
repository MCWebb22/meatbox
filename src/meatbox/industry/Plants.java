package meatbox.industry;

import meatbox.tech.Materials;
import meatbox.tech.Structures;

import java.util.ArrayList;
import java.util.List;

import static meatbox.industry.Goods.*;

/**
 * =============================================================================
 *  PLANTS  -  what each mine, works and power station makes in a staffed day.
 * =============================================================================
 *  One line per building of tech/Structures:
 *      p(building, makes, amount, "inputs", mine?)
 *  amount is kg a day for goods, loads for stone and ore, and people served
 *  for electricity. Inputs are kg of goods or loads of gathered materials. A
 *  plant short of an input stands idle. mine = its output grows with
 *  Techs.FX_MINE (pumps, explosives, power tools).
 *
 *  One building stands for a small works with its crew, one worker being the
 *  one the sim follows, as for every workshop (Settlement.staff). [tune]
 */
public final class Plants {
    private Plants() {}

    /** needsPower = runs only while the town has electricity. good -1 = makes gathered material mat instead. */
    public record Plant(int building, String key, int good, int mat, int amount, int[] goodsIn, int[] matsIn, boolean mine, boolean needsPower) {}

    public static final List<Plant> ALL = new ArrayList<>();
    static final Plant[] BY_BUILDING = new Plant[Structures.N];

    /** The plant a building of this type is, or null. */
    public static Plant of(int building) { return BY_BUILDING[building]; }

    static void p(String key, int good, int mat, int amount, String in, boolean mine) {
        int[] g = new int[N], m = new int[Materials.NSIM];
        boolean power = false;
        String[] s = in.isBlank() ? new String[0] : in.trim().split("\\s+");
        for (int i = 0; i < s.length; i += 2) {
            int n = Integer.parseInt(s[i + 1]);
            switch (s[i]) {
                case "power" -> power = true;
                case "coal" -> g[COAL] = n;
                case "iron" -> g[IRON] = n;
                default -> m[Materials.simId(s[i])] = n;
            }
        }
        Plant x = new Plant(Structures.get(key).id, key, good, mat, amount, g, m, mine, power);
        ALL.add(x);
        BY_BUILDING[x.building] = x;
    }

    static {
        p("quarry",         -1, Materials.S_STONE, 10, "", true);
        p("iron_mine",      -1, Materials.S_ORE, 5, "", true);
        p("colliery",       COAL,   -1, 1500, "", true);
        p("blast_furnace",  IRON,   -1, 300, "ore 3 coal 300", false);
        p("cement_works",   CEMENT, -1, 600, "stone 5 clay 2 coal 150", false);
        p("steelworks",     STEEL,  -1, 300, "iron 300 coal 200", false);
        p("oil_field",      FUEL,   -1, 1200, "", true);
        p("chemical_works", CHEM,   -1, 700, "coal 200 power 1", false);
        p("chip_fab",       CHIPS,  -1, 40, "stone 1 power 1", false);
        // electricity: people served
        p("power_station",  POWER,  -1, 1000, "coal 400", false);
        p("hydro_plant",    POWER,  -1, 700, "", false);
        p("nuclear_plant",  POWER,  -1, 4000, "", false);
        p("wind_farm",      POWER,  -1, 350, "", false);
        p("solar_farm",     POWER,  -1, 400, "", false);
    }
}
