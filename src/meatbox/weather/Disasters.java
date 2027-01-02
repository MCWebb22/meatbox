package meatbox.weather;

import meatbox.build.Settlement;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.illness.Catalogue;
import meatbox.illness.CatalogueGbd;
import meatbox.land.Terrain;
import meatbox.society.Society;
import meatbox.tech.Structures;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  DISASTERS  -  floods, gales, hail, drought, wildfire, house fires, earthquakes.
 * =============================================================================
 *  None is scripted: each follows from the day's weather, the season, the land
 *  and what people have built.
 *
 *    flood      the river (Weather.water) tops FLOOD. It takes the wild food and
 *               part of the crop on the floodplain. A camp on low ground by the
 *               river gets it in the houses and the stores, and some may drown.
 *    gale       gusts over STORM_WIND tear at buildings (tents most, stone and
 *               brick least), throw trees, and hurt people caught in the woods.
 *    hail       beats down standing crops.
 *    drought    DROUGHT_DAYS in the growing season with the soil under
 *               DRY_SOIL %: the crop shrinks a little every further day.
 *    wildfire   dry woods, lit by lightning or a careless hearth, burn tile to
 *               tile, faster with the wind. The wood is gone; grass and
 *               seedlings come up in its place.
 *    house fire thatch, hide and timber catch from the hearth. In a town the fire
 *               can jump from roof to roof. A fire brigade and a hearth law help.
 *    earthquake rare; mudbrick and stone kill, tents do not.
 *               [src~ EMS-98: adobe is class A, reinforced buildings D-F]
 *
 *  WHO IS SAVED: people who know a tale of an earlier flood, fire or quake get
 *  out sooner (arts/Arts.warned). On Simeulue the song of the 1907 wave sent
 *  people uphill in 2004: 7 of ~78,000 died.
 *
 *  Random numbers come from w.skyRng only.
 */
public final class Disasters {
    private Disasters() {}

    /** Kinds, for tales (Arts), counts and the report. */
    public static final int K_FLOOD = 0, K_GALE = 1, K_DROUGHT = 2, K_WILDFIRE = 3, K_FIRE = 4, K_QUAKE = 5, K_HAIL = 6, K_FAMINE = 7, NK = 8;
    public static final String[] NAME = {"flood", "great gale", "drought", "wildfire", "house fire", "earthquake", "hailstorm", "famine"};

    public static final int FLOOD = 1400;          // [tune] w.river: out of its banks every few years
    static final int FLOOD_GAP = 60;               // days before another high water counts as a new flood
    static final int STORM_WIND = 95;              // km/h: roofs and trees start to go [src~ Beaufort 10-11]
    public static final int DRY_SOIL = 10, DROUGHT_DAYS = 30;     // [tune] % soil water, days
    static final int DROUGHT_CROP = 1;             // % of the crop lost per further day of drought [guess]
    static final int FIRE_SOIL = 22;               // the woods burn when the soil is drier than this, % [tune]
    static final int LIGHTNING_PCT = 8;            // chance a dry thunderstorm lights the woods when they are that dry [guess]
    static final int HEARTH_WILD_PER_MIL = 1;      // ...or that a camp fire gets away, per dry day [guess]
    static final int HOUSE_FIRE = 4;                // per 100,000 dwelling-days: ~1.5 % of homes a year have a fire on the floor, fewer burn down [guess]
    static final int[] QUAKE_YEARS = {60, 200, 700, 3000};   // [guess] mean years between shocks of intensity VI, VII, VIII, IX here

    /** Daily, from Weather.day: each kind has its turn. */
    static void day(World w) {
        if (w.popCount == 0) return;
        flood(w);
        if (w.skyGust >= STORM_WIND) gale(w);
        if (w.sky == Weather.HAIL) hail(w);
        drought(w);
        wildfire(w);
        houseFires(w);
        quake(w);
    }

    /** Records a disaster: counted, remembered (w.disDay, for tales), and written into the band's history. */
    public static void record(World w, int kind, String text) {
        w.disCount[kind]++;
        w.disDay[kind] = w.day;
        w.disLast = kind;
        if (Society.OFF) w.log(text); else Society.history(w, Society.H_DISASTER, NOBODY, text);
    }

    /**
     * p is in the way of a disaster: with a chance of perMil in 1000 they are hurt by condition cause. Those who
     * know a tale of such a thing get away more often. Returns true if hurt.
     */
    public static boolean strike(World w, int p, int kind, int perMil, int cause, int sev) {
        int ppm = perMil * 1000 * (100 - meatbox.arts.Arts.warned(w, p, kind)) / 100;
        if (w.skyRng.below(1_000_000) >= ppm) return false;
        if (!w.health.giveAff(p, cause, Afflictions.SAME, sev)) return false;
        w.disHurt[kind]++;
        return true;
    }

    /** People hurt, for the end of a sentence: "; 3 were hurt". */
    static String hurt(int n) { return n == 0 ? "" : n == 1 ? "; one person was hurt" : "; " + n + " people were hurt"; }

    /** Is p within a tile of the camp? */
    static boolean atCamp(World w, int p) {
        return Math.max(Math.abs((w.x[p] & 0xFF) - w.homeX), Math.abs((w.y[p] & 0xFF) - w.homeY)) <= 1;
    }

    // =====================================================================================
    //  WATER AND WIND
    // =====================================================================================
    /** Can high water reach the camp: on floodplain or marsh, or on low ground right beside a river? */
    public static boolean lowCamp(World w) {
        int g = w.ground[w.homeY * MAP_W + w.homeX];
        return g == Terrain.G_FLOOD || g == Terrain.G_MARSH || g == Terrain.G_RIVER;
    }

    /** The river tops its banks: floodplain food and crops, then the camp if it lies low. */
    public static void flood(World w) {
        if (w.river < FLOOD || w.disDay[K_FLOOD] > 0 && w.day - w.disDay[K_FLOOD] < FLOOD_GAP) return;
        int high = Math.min(100, 20 + (w.river - FLOOD) * 80 / FLOOD);          // 20 = over the meadows, 100 = the flood of a lifetime
        int drowned = 0, fields = 0;
        for (int i = 0; i < MAP_SIZE; i++) {
            if (w.ground[i] != Terrain.G_FLOOD) continue;
            w.forage[i] -= w.forage[i] * high / 100;
            if (w.map[i] == T_FIELD) fields++;
        }
        if (w.fields > 0 && fields > 0 && meatbox.land.Farming.season(w)) w.fieldWork -= w.fieldWork * fields / w.fields * high / 100;
        String text = high >= 60 ? "a great flood: the river covered its whole plain" : "the river flooded its meadows";
        if (lowCamp(w) && high >= 35) {
            for (int b = 0; b < w.bHi; b++) if (Settlement.standing(w, b)) batter(w, b, high * 60);
            long lost = loseFood(w, high / 4);
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p] || !atCamp(w, p)) continue;
                int y = years(w.age[p]);
                int risk = high / 20 * (y < 6 || y >= 65 || w.bed[p] ? 3 : 1);          // [guess] per 1000
                if (strike(w, p, K_FLOOD, risk, CatalogueGbd.DROWNING.id, -1)) drowned++;
            }
            text = "the river rose into the camp in the night and took " + lost / Math.max(1, (long) w.popCount * RATION) + " days of food" + hurt(drowned);
        }
        if (high >= 35) record(w, K_FLOOD, text);
        else { w.disCount[K_FLOOD]++; w.disDay[K_FLOOD] = w.day; w.log(text); }      // an ordinary high water is no history
    }

    /** Takes pct % of all stored food: the pot and every larder alike. Returns kcal lost. */
    public static long loseFood(World w, int pct) {
        long before = w.food, larders = 0;
        for (int p = 0; p < w.popHi; p++) { w.larder[p] -= w.larder[p] * pct / 100; larders += w.larder[p]; }
        long pot = Math.max(0, before - w.larderSum);
        w.larderSum = larders;
        w.food = larders + pot - pot * pct / 100;
        return before - w.food;
    }

    /** How easily wind and flood damage building b, %: hide and brush most, brick and concrete least. */
    static int flimsy(World w, int b) {
        int life = Settlement.type(w, b).life;                                  // years it stands: a fair guide to how solid it is
        return life <= 5 ? 100 : life <= 15 ? 60 : life <= 40 ? 35 : 15;
    }

    /** Building b loses up to hit (0..10000) of its condition by how flimsy it is; a ruin is cleared at once. */
    static boolean batter(World w, int b, int hit) {
        int c = w.bCond[b] - hit * flimsy(w, b) / 100;
        if (c > 0) { w.bCond[b] = (char) c; return false; }
        Settlement.remove(w, b);
        w.collapsed++;
        w.disWrecked++;
        return true;
    }

    /** A gale: buildings battered, trees thrown, people in the woods struck. */
    static void gale(World w) {
        Rng r = w.skyRng;
        int force = Math.min(100, (w.skyGust - STORM_WIND) * 2 + 20);            // 20 .. 100
        int down = 0, hurt = 0;
        for (int b = 0; b < w.bHi; b++)
            if (Settlement.standing(w, b) && batter(w, b, force * (20 + r.below(100)))) down++;
        for (int i = 0; i < MAP_SIZE; i++)
            if (w.map[i] == T_TREE) w.woodStock[i] -= w.woodStock[i] * force / 1000;   // up to a tenth thrown; the wood rots
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            boolean woods = w.map[(w.y[p] & 0xFF) * MAP_W + (w.x[p] & 0xFF)] == T_TREE;
            if (strike(w, p, K_GALE, woods && !atCamp(w, p) ? force / 20 : 0, Catalogue.CRUSH.id, -1)) hurt++;
        }
        if (force >= 40 || down > 0 || hurt > 0)
            record(w, K_GALE, "a great gale, gusts of " + w.skyGust + " km/h" + (down > 0 ? ", blew down " + down + (down == 1 ? " building" : " buildings") : "") + hurt(hurt));
    }

    /** Hail on the standing crop. */
    static void hail(World w) {
        if (w.fields == 0 || !meatbox.land.Farming.season(w) || w.fieldWork == 0) return;
        int pct = 5 + w.skyRng.below(30);                                       // a hailstorm is narrow: only part of the land [guess]
        w.fieldWork -= w.fieldWork * pct / 100;
        record(w, K_HAIL, "hail beat down " + pct + " % of the crop");
    }

    // =====================================================================================
    //  DROUGHT AND FIRE
    // =====================================================================================
    /** Counts the days the soil has been dry; past DROUGHT_DAYS the crop withers. */
    static void drought(World w) {
        int doy = w.day % 365;
        if (doy < SOW_DAY || doy > 300 || Weather.soilPct(w) >= DRY_SOIL) { w.droughtDays = Math.max(0, w.droughtDays - 3); return; }
        w.droughtDays++;
        if (w.droughtDays == DROUGHT_DAYS && (w.disDay[K_DROUGHT] == 0 || w.day - w.disDay[K_DROUGHT] > 120))
            record(w, K_DROUGHT, "drought: no rain worth the name for weeks, and the ground is cracking");
        if (w.droughtDays > DROUGHT_DAYS && w.fieldWork > 0 && meatbox.land.Farming.season(w)) {
            boolean ditches = w.known[IRRIGATION];                              // irrigation canals keep half of it alive
            if (!ditches || (w.day & 1) == 0) w.fieldWork -= w.fieldWork * DROUGHT_CROP / 100;
        }
    }
    static final int IRRIGATION = meatbox.tech.Techs.get("irrigation").id;

    /** Dry woods may be lit by lightning or by a hearth. */
    static void wildfire(World w) {
        int soil = Weather.soilPct(w);
        if (soil >= FIRE_SOIL || w.snowPack > 0) return;
        Rng r = w.skyRng;
        int from = -1;
        boolean bolt = false;
        if (w.sky == Weather.THUNDER && w.skyRain < 30 && r.below(100) < LIGHTNING_PCT) { from = r.below(MAP_SIZE); bolt = true; }   // a dry thunderstorm
        else if (w.sky == Weather.DRY && r.below(1000) < HEARTH_WILD_PER_MIL) {
            int d = r.below(8);
            int x = w.homeX + 2 * DIR_DX[d], y = w.homeY + 2 * DIR_DY[d];
            if (Integer.compareUnsigned(x, MAP_W) < 0 && Integer.compareUnsigned(y, MAP_H) < 0) from = y * MAP_W + x;
        }
        if (from < 0 || !burnable(w, from)) return;
        int[] done = burn(w, from, 38 + (FIRE_SOIL - soil) + Math.min(25, w.skyGust / 3));
        if (done[0] < 2) return;                                                // a smoulder nobody will remember
        String text = (bolt ? "lightning lit the dry woods" : "a cooking fire got away into the dry woods")
                + ": " + done[0] * 25 / 100.0 + " km2 burned" + hurt(done[1]);
        if (done[0] >= 12 || done[1] > 0) record(w, K_WILDFIRE, text);
        else { w.disCount[K_WILDFIRE]++; w.log(text); }
    }

    /** Can tile i carry a fire: woods, scrub or grass, not water, fields or the camp itself? */
    static boolean burnable(World w, int i) {
        int t = w.map[i];
        if (t == T_WATER || t == T_FIELD || Terrain.wet(w, i) || w.ground[i] == Terrain.G_MARSH) return false;
        int x = i % MAP_W, y = i / MAP_W;
        if (Math.max(Math.abs(x - w.homeX), Math.abs(y - w.homeY)) <= 1) return false;   // trodden bare, and everyone beats it out
        return t >= T_SEED && t <= T_TREE;
    }

    /** Burns from tile `from`, each neighbour catching with pct %. Returns {tiles burned, people hurt}. */
    public static int[] burn(World w, int from, int pct) {
        Rng r = w.skyRng;
        boolean[] lit = new boolean[MAP_SIZE];
        int[] q = new int[MAP_SIZE];
        int n = 0;
        q[n++] = from; lit[from] = true;
        for (int k = 0; k < n; k++) {
            int x = q[k] % MAP_W, y = q[k] / MAP_W;
            for (int d = 0; d < 8; d++) {
                int nx = x + DIR_DX[d], ny = y + DIR_DY[d];
                if (Integer.compareUnsigned(nx, MAP_W) >= 0 || Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
                int j = ny * MAP_W + nx;
                if (lit[j] || !burnable(w, j) || r.below(100) >= pct / 3) continue;
                lit[j] = true;
                q[n++] = j;
            }
        }
        int hurt = 0;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && lit[(w.y[p] & 0xFF) * MAP_W + (w.x[p] & 0xFF)]
                    && strike(w, p, K_WILDFIRE, 15, Catalogue.BURN.id, -1)) hurt++;                // [guess] 1.5 % of those in its path
        for (int k = 0; k < n; k++) {
            int i = q[k];
            w.woodStock[i] = Math.min(w.woodStock[i] / 10, w.woodCap[i] / 20);   // charred trunks and living roots
            w.forage[i] = 0;
            w.map[i] = T_SEED;
            w.soil[i] = (char) Math.min(w.soilMax[i], w.soil[i] + w.soilMax[i] / 50);   // ash
        }
        w.burnedTiles += n;
        w.treesMoved = true;
        return new int[] {n, hurt};
    }

    /** Hearth fires that catch the house, and in a town the houses beside it. */
    static void houseFires(World w) {
        Rng r = w.skyRng;
        int homes = 0;
        for (int b = 0; b < w.bHi; b++) if (Settlement.standing(w, b) && Settlement.type(w, b).kind == Structures.HOME) homes++;
        if (homes == 0) return;
        long chance = (long) homes * HOUSE_FIRE * (w.outT < 500 ? 2 : 1) / 2;    // winter fires burn high
        chance = chance * (100 - Math.min(80, w.wBonus[Structures.W_SAFE])) / 100;
        chance = chance * (100 - meatbox.law.Laws.effect(w, meatbox.law.Laws.HEARTHS) / 2) / 100;
        if (r.below(100_000) >= chance) return;
        int pick = r.below(homes), first = -1;
        for (int b = 0; b < w.bHi && first < 0; b++)
            if (Settlement.standing(w, b) && Settlement.type(w, b).kind == Structures.HOME && pick-- == 0) first = b;
        if (r.below(100) >= flammable(w, first)) return;
        int[] hurt = new int[1];
        int burned = 1;
        boolean town = homes >= 15;                                             // houses wall to wall
        int spread = town ? Math.min(60, 10 + w.skyGust / 2 + (Weather.soilPct(w) < 30 ? 15 : 0)) : 5;
        spread = spread * (100 - Math.min(80, w.wBonus[Structures.W_SAFE])) / 100;
        String what = Settlement.type(w, first).name.toLowerCase();
        burnHouse(w, first, hurt);
        while (burned < homes && r.below(100) < spread) {                       // roof to roof
            int b = r.below(w.bHi);
            if (!Settlement.standing(w, b) || r.below(100) >= flammable(w, b)) continue;
            burnHouse(w, b, hurt);
            burned++;
        }
        record(w, K_FIRE, (burned == 1 ? "a " + what + " burned down" : burned + " buildings burned down in one fire") + hurt(hurt[0]));
    }

    /** % chance that a fire on the hearth takes hold of building b. */
    static int flammable(World w, int b) {
        int[] rec = Settlement.type(w, b).recipe;
        int burns = rec[meatbox.tech.Materials.S_WOOD] + rec[meatbox.tech.Materials.S_FIBRE] + rec[meatbox.tech.Materials.S_HIDE], all = 0;
        for (int m : rec) all += m;
        return all == 0 ? 20 : 10 + 80 * burns / all;
    }

    /** Building b is gone; those who live there may be burned. */
    static void burnHouse(World w, int b, int[] hurt) {
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.home[p] != b) continue;
            if (w.hearth[p] == p) meatbox.market.Market.burned(w, p);
            int y = years(w.age[p]);
            if (strike(w, p, K_FIRE, y < 6 || y >= 65 || w.bed[p] ? 60 : 25, Catalogue.BURN.id, -1)) hurt[0]++;   // [guess]
        }
        Settlement.remove(w, b);
        w.disWrecked++;
    }

    // =====================================================================================
    //  EARTHQUAKES
    // =====================================================================================
    /** One draw a day against each intensity's return time. */
    static void quake(World w) {
        double u = w.skyRng.next32() / 4294967296.0, sum = 0;
        for (int k = QUAKE_YEARS.length - 1; k >= 0; k--) {
            sum += 1 / (365.0 * QUAKE_YEARS[k]);
            if (u < sum) { shake(w, k); return; }
        }
    }

    /** A shock of intensity VI + k: buildings by how they are made, people by what falls on them. */
    public static void shake(World w, int k) {
        Rng r = w.skyRng;
        int down = 0, hurt = 0;
        boolean night = r.below(3) == 0;                                         // a third of the day they are under their roofs
        for (int b = 0; b < w.bHi; b++) {
            if (!Settlement.standing(w, b)) continue;
            int pct = collapse(w, b, k);
            if (r.below(1000) >= pct) { w.bCond[b] = (char) Math.max(1, w.bCond[b] - pct * 10); continue; }
            if (Settlement.type(w, b).kind == Structures.HOME && heavy(w, b) > 0)
                for (int p = 0; p < w.popHi; p++)
                    if (w.alive[p] && w.home[p] == b && (night || w.bed[p])
                            && strike(w, p, K_QUAKE, 350, CatalogueGbd.BURIED.id, -1)) hurt++;          // [src~] a fallen adobe house hurts or kills about a third of those inside
            Settlement.remove(w, b);
            w.collapsed++; w.disWrecked++;
            down++;
        }
        String how = switch (k) { case 0 -> "the ground shook and everyone ran out"; case 1 -> "an earthquake cracked the ground";
            case 2 -> "a strong earthquake"; default -> "a terrible earthquake"; };
        record(w, K_QUAKE, how + (down > 0 ? "; " + down + (down == 1 ? " building" : " buildings") + " fell" : "") + hurt(hurt));
    }

    /** Is building b's own weight dangerous: 0 hide, brush and light timber .. 100 all earth and stone. */
    static int heavy(World w, int b) {
        int[] rec = Settlement.type(w, b).recipe;
        int heavy = rec[meatbox.tech.Materials.S_STONE] + rec[meatbox.tech.Materials.S_CLAY], all = 0;
        for (int m : rec) all += m;
        return all == 0 ? 0 : heavy * 100 / all;
    }

    /** Chance in 1000 that building b falls at intensity VI + k. [src~ EMS-98 damage grades 4-5 for classes A to D] */
    static int collapse(World w, int b, int k) {
        int[] byShock = {5, 60, 300, 650};                                       // adobe and rubble
        int v = byShock[k] * heavy(w, b) / 100 + byShock[k] / 20;
        return Settlement.type(w, b).year() >= 1850 ? v / 5 : v;                 // framed, tied and reinforced
    }

    /** Whole years in d days. */
    static int years(int d) { return meatbox.core.Config.years(d); }

    /** The weather and disaster lines of the report. */
    public static String report(World w) {
        if (Weather.OFF) return "";
        double yrs = Math.max(1, w.day / 365.0);
        StringBuilder sb = new StringBuilder(String.format("%nweather: %.0f mm of rain a year on %.0f wet days, %.0f with snow, %.0f with thunder, %.1f gales a year; now %s%n",
                w.rainTotal / 10.0 / yrs, w.wetDays / yrs, w.snowDays / yrs, w.thunderDays / yrs, w.galeDays / yrs, Weather.describe(w)));
        sb.append("disasters:");
        int last = w.disCount[K_FAMINE] > 0 ? NK : K_FAMINE;                       // famine only where there was one
        for (int k = 0; k < last; k++) sb.append(String.format(" %s %d (%d hurt)%s", NAME[k], w.disCount[k], w.disHurt[k], k < last - 1 ? "," : ""));
        sb.append(String.format("; %.1f km2 of woods burned, %d buildings wrecked%n", w.burnedTiles / 4.0, w.disWrecked));
        return sb.toString();
    }
}
