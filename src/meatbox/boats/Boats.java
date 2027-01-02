package meatbox.boats;

import meatbox.body.Body;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.diet.Diet;
import meatbox.illness.Afflictions;
import meatbox.illness.CatalogueGbd;
import meatbox.land.Region;
import meatbox.land.Terrain;
import meatbox.market.Exotics;
import meatbox.society.Bands;
import meatbox.society.Society;
import meatbox.tech.Items;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;
import static meatbox.tech.Materials.*;

/**
 * =============================================================================
 *  BOATS  -  fishing, shipwreck, and voyages
 * =============================================================================
 *  WATER within reach of the camp: lake and river tiles of the local map within
 *    REACH tiles (inland), and the sea if it is within SEA_KM. First camps are
 *    never closer than 30 km to it (land/Region), so the coast is worked from
 *    fishing camps, and less comes home the farther it is. About half of all
 *    worlds have a sea, and in about one in six it is this near.
 *  FISH: each water has a stock, w.fishPct in hundredths of a %, which grows back
 *    logistically and falls with every catch. Overfished water gives little.
 *  THE FLEET (w.boats per kind): each month the band may build a boat of the best
 *    kind it knows, for lakes and rivers until there is a seat for one in
 *    SEATS_PER people, for the sea for one in SEA_SEATS_PER. Boats rot and wreck.
 *  A DAY'S FISHING (land/Food.forageAct): a grown forager takes a seat when fish
 *    promise more than the land does. So boats matter most in winter and in bad
 *    years. Nobody goes out in a wind the boats cannot bear, or on ice.
 *  SHIPWRECK: seas get up after people have left. Traditional fishing is among
 *    the most dangerous work there is.
 *  VOYAGES: with sails, a crew calls each June on a friendly people by the sea,
 *    far beyond walking: friendship, a treasure, fame for the captain, and a
 *    risk of not coming home.
 *
 *  How far people and trade reach on land and water stays with Techs.FX_TRAVEL.
 *
 *  -Dmeatbox.boats=off : none of this. Random numbers: w.boatRng.
 */
public final class Boats {
    private Boats() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.boats"));

    /** A kind of boat: the tech it needs, seats, mean life in years, km/h of gust it bears, does it need the sea, its materials. */
    public record Kind(String name, String many, String tech, int seats, int life, int wind, boolean sea, int wood, int hide, int fibre, int ore) {}
    public static final Kind[] KINDS = {                                              // [src~] kinds and dates as in tech/Items; the numbers are guesses
        new Kind("skin boat", "skin boats", "needle", 3, 6, 45, true, 1, 4, 1, 0),
        new Kind("dugout canoe", "dugout canoes", "canoe", 3, 12, 40, false, 5, 0, 0, 0),
        new Kind("sailing boat", "sailing boats", "sail", 4, 15, 55, true, 12, 0, 4, 0),
        new Kind("plank ship", "plank ships", "iron", 8, 20, 65, true, 30, 0, 8, 2),
        new Kind("decked ship", "decked ships", "compass", 10, 25, 75, true, 50, 0, 10, 3),
        new Kind("steamer", "steamers", "steamship", 12, 30, 90, true, 30, 0, 0, 12),
    };
    public static final int N = KINDS.length, INLAND = 0, SEA = 1;

    static final int REACH = 6;                    // tiles (3 km) from camp to a landing place
    static final int SEA_KM = 45, SHORE_KM = 12;   // [guess] how far the coast may be; how far along and off it they fish
    static final int SEATS_PER = 8, SEA_SEATS_PER = 15;   // [guess] people per seat wanted
    static final int FISH_KG = 10;                 // [src~] kg a day for one in a boat on full water: 17 kg in Peru [src FAO X6848E], less in cooler water
    static final int KCAL_KG = 600;                // [src~] kcal eaten per kg caught, bones and guts out
    static final double INLAND_KG_HA = 250;        // [guess] live fish a hectare carries: with REGROW it can give ~40 kg/ha a year
    static final double SEA_T_KM2 = 20;            // [guess] the same inshore, tonnes per km2
    static final double REGROW = 0.6;              // [src~] growth rate a year
    static final int UPSET_INLAND = 4, UPSET_SEA = 12;   // [tune] chance per 100,000 that a boat out on a calm day is lost; aim: ~1,000 deaths per 100,000 fishers
                                                         // a year, as on West African coasts [src Pew 2022, fisher mortality]
    static final int DROWN_PCT = 45;               // [guess] of those aboard a lost boat
    static final int VOYAGE_KM = 400, VOYAGE_LOST = 4;   // [guess] how far; % that do not come home

    // =====================================================================================
    //  WATER AND FISH
    // =====================================================================================
    /** Counts the water in reach of the camp: w.fishRoom, in kg of fish it carries. Yearly, and when the camp moved. */
    static void water(World w) {
        int tiles = 0;
        for (int y = Math.max(0, w.homeY - REACH); y <= Math.min(MAP_H - 1, w.homeY + REACH); y++)
            for (int x = Math.max(0, w.homeX - REACH); x <= Math.min(MAP_W - 1, w.homeX + REACH); x++)
                if (Terrain.wet(w, y * MAP_W + x)) tiles++;
        w.fishRoom[INLAND] = (long) (tiles * 25 * INLAND_KG_HA);
        int sea = 0;
        double near = 9999;
        Region g = w.region;
        if (g != null) {
            int sx = 0, sy = 0, hx = (int) Region.localKmX(g, w.homeX), hy = (int) Region.localKmY(g, w.homeY);
            for (int c = 0; c < Region.N; c++) {
                double d = Math.hypot(Region.kmX(c) - hx, Region.kmY(c) - hy);
                if (g.ground[c] == Region.R_SEA && d < near) { near = d; sx = Region.kmX(c); sy = Region.kmY(c); }
            }
            if (near <= SEA_KM) for (int c = 0; c < Region.N; c++)
                if (g.ground[c] == Region.R_SEA && Math.hypot(Region.kmX(c) - sx, Region.kmY(c) - sy) <= SHORE_KM) sea++;
        }
        w.seaKm = (int) Math.min(9999, near);
        w.fishRoom[SEA] = (long) (sea * Region.CELL_KM * Region.CELL_KM * SEA_T_KM2 * 1000);
        if (w.boatMoves != w.campMoves) { w.boatMoves = w.campMoves; java.util.Arrays.fill(w.fishPct, FULL); }   // fresh water
    }
    public static final int FULL = 10_000;

    /** Monthly: the fish grow back. */
    static void grow(World w) {
        for (int i = 0; i < w.fishPct.length; i++) {
            double v = Math.max(200, w.fishPct[i]);
            w.fishPct[i] = (int) Math.min(FULL, Math.round(v + REGROW / 12 * v * (1 - v / FULL)));
        }
    }

    // =====================================================================================
    //  THE FLEET
    // =====================================================================================
    /** Seats in all boats for a water. */
    public static int seats(World w, int water) { int n = 0; for (int k = 0; k < N; k++) if (KINDS[k].sea == (water == SEA)) n += w.boats[k] * KINDS[k].seats; return n; }

    /** The best kind for a water that this band knows how to build and has the material for, -1 none. The hearths' wood comes first. */
    static int kind(World w, int water) {
        if (w.fishRoom[water] == 0) return -1;
        for (int k = N - 1; k >= 0; k--) {
            Kind b = KINDS[k];
            if (b.sea == (water == SEA) && w.known[Techs.get(b.tech).id] && w.wood >= b.wood * 2
                    && w.mat[S_HIDE] >= b.hide && w.mat[S_FIBRE] >= b.fibre && w.mat[S_ORE] >= b.ore) return k;
        }
        return -1;
    }

    /** Monthly: old boats rot; for each water one new boat is built if seats are short and there is material. */
    public static void build(World w) {
        Rng r = w.boatRng;
        for (int k = 0; k < N; k++)
            for (int i = w.boats[k]; i > 0; i--) if (r.below(KINDS[k].life * 12) == 0) w.boats[k]--;
        if (w.popCount < 10) return;
        for (int water = INLAND; water <= SEA; water++) {
            int k = kind(w, water);
            if (k < 0 || seats(w, water) * (water == SEA ? SEA_SEATS_PER : SEATS_PER) >= w.popCount) continue;
            Kind b = KINDS[k];
            w.wood -= b.wood;
            w.mat[S_HIDE] -= b.hide; w.mat[S_FIBRE] -= b.fibre; w.mat[S_ORE] -= b.ore;
            w.boats[k]++;
            w.boatsBuilt++;
            int p = someone(w, r);
            if (p != NOBODY) { w.prestige[p] = (char) Math.min(HP_MAX, w.prestige[p] + 60); if (!Society.OFF) Society.note(w, p, "built a " + b.name); }
            if (w.boatsBuilt == 1) w.log("the first boat: a " + b.name);
        }
    }

    /** A grown man of working age at random, NOBODY if there is none. */
    static int someone(World w, Rng r) {
        int best = NOBODY, n = 0;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && !w.bed[p] && w.sex[p] == SEX_M && w.age[p] >= 16 * 365 && w.age[p] < 55 * 365 && r.below(++n) == 0) best = p;
        return best;
    }

    // =====================================================================================
    //  A DAY ON THE WATER
    // =====================================================================================
    /** Daily: yesterday's boats come home or do not; can they go out today? */
    public static void day(World w) {
        if (OFF || w.popCount == 0) return;
        if (w.day % 365 == 1 || w.boatMoves != w.campMoves) water(w);
        for (int water = INLAND; water <= SEA; water++) if (w.seatsUsed[water] > 0) upset(w, water);
        if (w.day % 30 == 17) { grow(w); build(w); }
        if (w.day % 365 == 160) voyage(w);
        java.util.Arrays.fill(w.seatsUsed, 0);
        java.util.Arrays.fill(w.seatsToday, 0);
        for (int k = 0; k < N; k++) {
            int water = KINDS[k].sea ? SEA : INLAND;
            if (w.fishRoom[water] > 0 && w.skyGust < KINDS[k].wind * 8 / 10 && (water == SEA || w.outT >= -300)) w.seatsToday[water] += w.boats[k] * KINDS[k].seats;   // no wind too strong, no ice
        }
    }

    /** What a day's fishing in a water promises a grown person now, kcal. */
    public static int promise(World w, int water) {
        if (w.fishRoom[water] == 0) return 0;
        int home = water == SEA ? 100 - w.seaKm * 3 / 2 : 100;                          // % that is worth carrying home, dried
        return (int) ((long) FISH_KG * KCAL_KG * home / 100 * w.kitEff[Items.K_HUNT] / 100 * w.fishPct[water] / FULL);
    }

    /** p means to forage: do they take a boat out instead? kcal landed, 0 if they stay ashore. */
    public static int fish(World w, int p, int years, int cap) {
        if (OFF || years < 15 || years > 60 || w.preg[p] > 0 || (cap & Body.ARMS) != Body.ARMS) return 0;
        int in = w.seatsUsed[INLAND] < w.seatsToday[INLAND] ? promise(w, INLAND) : 0, sea = w.seatsUsed[SEA] < w.seatsToday[SEA] ? promise(w, SEA) : 0;
        int water = sea > in ? SEA : INLAND, hope = Math.max(sea, in), px = w.x[p] & 0xFF, py = w.y[p] & 0xFF;
        if (hope <= Math.min(GATHER_ADULT, w.forage[py * MAP_W + px])) return 0;       // the land gives more today
        w.seatsUsed[water]++;
        w.boatDay[p] = w.day;
        w.boatSea[p] = water == SEA;
        int kcal = (int) ((long) hope * (40 + w.boatRng.below(121)) / 100 * w.func[p * NFN + FN_WORK] / HP_MAX);   // 40..160 %: luck
        long room = w.fishRoom[water] * KCAL_KG;
        kcal = (int) Math.min(kcal, room * w.fishPct[water] / FULL / 20);
        if (kcal <= 0) return 0;
        w.fishOwed[water] += (double) kcal * FULL / room;
        int whole = (int) w.fishOwed[water];
        w.fishOwed[water] -= whole;
        w.fishPct[water] = Math.max(0, w.fishPct[water] - whole);
        w.food += kcal;
        Diet.add(w, Diet.SRC_FISH, kcal);
        w.gathered += kcal;
        w.fishKcal += kcal;
        w.boatDays++;
        meatbox.household.Hearths.plants(w, p, kcal);                                   // mostly for their own hearth
        return kcal;
    }

    /** Was the water kind to yesterday's boats? A lost boat takes some of its crew. */
    static void upset(World w, int water) {
        Rng r = w.boatRng;
        int left = w.seatsUsed[water];
        for (int k = N - 1; k >= 0; k--) {
            if (KINDS[k].sea != (water == SEA)) continue;
            for (int i = w.boats[k]; i > 0 && left > 0; i--) {
                left -= KINDS[k].seats;
                long odds = (long) (water == SEA ? UPSET_SEA : UPSET_INLAND) * (100 + 300L * Math.min(100, w.skyGust * 100 / KINDS[k].wind) / 100) / 100;
                if (r.below(100_000) < odds) wreck(w, k, KINDS[k].seats, w.day - 1);
            }
        }
    }

    /** One boat of kind k is lost with up to `crew` of those who were out on `day`. */
    public static int wreck(World w, int k, int crew, int day) {
        Rng r = w.boatRng;
        w.boats[k] = Math.max(0, w.boats[k] - 1);
        w.wrecks++;
        int aboard = 0, lost = 0;
        for (int p = 0; p < w.popHi && aboard < crew; p++) {
            if (!w.alive[p] || w.boatDay[p] != day || w.boatSea[p] != KINDS[k].sea) continue;
            aboard++;
            if (r.below(100) < DROWN_PCT && w.health.giveAff(p, CatalogueGbd.DROWNING.id, Afflictions.SAME, 3)) lost++;
        }
        w.drowned += lost;
        String text = "a " + KINDS[k].name + " was lost" + (lost == 0 ? "; its crew got ashore" : lost == 1 ? "; one of the crew went under" : "; " + lost + " of the crew went under");
        if (lost > 0 && !Society.OFF) Society.history(w, Society.H_DISASTER, NOBODY, text); else w.log(text);
        return lost;
    }

    // =====================================================================================
    //  VOYAGES
    // =====================================================================================
    /** Is there a shore within SHORE_KM of (xKm, yKm)? */
    static boolean byCoast(Region g, int xKm, int yKm) {
        for (int c = 0; c < Region.N; c++) if (g.coast[c] && Math.hypot(Region.kmX(c) - xKm, Region.kmY(c) - yKm) <= SHORE_KM) return true;
        return false;
    }

    /** Each June, with a sailing vessel and a sea: a crew visits the farthest friendly people on the coast. */
    public static void voyage(World w) {
        if (Society.OFF || w.fishRoom[SEA] == 0 || w.popCount < 30) return;
        int ship = -1;
        for (int k = 2; k < N; k++) if (w.boats[k] > 0) ship = k;
        if (ship < 0) return;
        int to = -1, far = 0;
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || w.bandWarSince[b] != 0 || w.bandAtt[b] < 0 || w.region == null) continue;
            if (!byCoast(w.region, w.bandX[b], w.bandY[b])) continue;
            int km = Bands.crowKm(w, b, -1);
            if (km <= VOYAGE_KM && km > far) { far = km; to = b; }
        }
        if (to < 0 || far < 20) return;
        Rng r = w.boatRng;
        int captain = NOBODY, n = 0;
        for (int i = 0; i < KINDS[ship].seats; i++) {
            int p = someone(w, r);
            if (p == NOBODY || w.boatDay[p] == w.day) continue;
            w.boatDay[p] = w.day;
            w.boatSea[p] = true;
            n++;
            if (captain == NOBODY || w.prestige[p] > w.prestige[captain]) captain = p;
        }
        if (captain == NOBODY) return;
        w.voyages++;
        if (r.below(100) < VOYAGE_LOST) { wreck(w, ship, n, w.day); return; }
        w.bandAtt[to] = (short) Math.min(10_000, w.bandAtt[to] + 600);
        w.usAtt[to] = (short) Math.min(10_000, w.usAtt[to] + 400);
        w.prestige[captain] = (char) Math.min(HP_MAX, w.prestige[captain] + 250);
        int g = r.below(Exotics.N), i = captain * Exotics.N + g;
        w.exo[i] = (byte) Math.min(100, w.exo[i] + 1);
        w.exoCame[g]++;
        Society.note(w, captain, "sailed " + far + " km to " + Bands.name(w, to) + " and came home with a present");
        if (w.voyages == 1 || far > w.voyageFar) Society.history(w, Society.H_BAND, NOBODY, Society.who(w, captain) + " sailed " + far + " km to " + Bands.name(w, to));
        w.voyageFar = Math.max(w.voyageFar, far);
    }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    /** The boats' section of the report: "" until there has been a boat. */
    public static String report(World w) {
        if (OFF || w.boatsBuilt == 0) return "";
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < N; k++) if (w.boats[k] > 0) sb.append(sb.isEmpty() ? "" : ", ").append(w.boats[k]).append(' ').append(w.boats[k] == 1 ? KINDS[k].name : KINDS[k].many);
        StringBuilder fish = new StringBuilder();
        if (w.fishRoom[INLAND] > 0) fish.append("; fish in lakes and rivers at ").append(w.fishPct[INLAND] / 100).append(" % of full");
        if (w.fishRoom[SEA] > 0) fish.append("; the sea ").append(w.seaKm).append(" km away, fish at ").append(w.fishPct[SEA] / 100).append(" %");
        return String.format("%nBOATS%n%s%s%n  %,d days out brought %,.0f person-days of food; %d boats built, %d wrecked, %d people went under; %d voyages%s%n",
                sb.isEmpty() ? "no boats now" : sb, fish, w.boatDays, w.fishKcal / (double) RATION, w.boatsBuilt, w.wrecks, w.drowned, w.voyages,
                w.voyages > 0 ? ", the farthest " + w.voyageFar + " km" : "");
    }
}
