package meatbox.wild;

import meatbox.arts.Arts;
import meatbox.build.Research;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.illness.CatalogueGbd;
import meatbox.land.Game;
import meatbox.land.Places;
import meatbox.society.Society;
import meatbox.tech.Animals;
import meatbox.tech.Animals.Animal;
import meatbox.tech.Items;
import meatbox.weather.Disasters;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  BEASTS  -  what wild animals do, beyond breeding and being shot
 * =============================================================================
 *  land/Game keeps the counts per place and species. This class moves them.
 *
 *  WARINESS (w.wary, 0..100 per place and species): every kill teaches the
 *    survivors, and a little the other kinds around. Wary animals are harder to
 *    hunt and drift away from that place; left alone they forget.
 *  MIGRATION: reindeer are gone in summer, storks and cranes in winter, geese in
 *    the deep of it. They wait in w.wildAway and come back to where there is food.
 *  PREDATORS of 15 kg and up need meat: about 5 kg a day for a wolf [src~ Metz et
 *    al. 2011, Yellowstone: 4-8 kg in early summer]. They take prey where they
 *    are, and dwindle where there is too little. w.packHunger is how short they are.
 *  HARD WINTERS: when far more snow lies than is usual here, grazing animals
 *    starve, wild and kept.
 *  RAIDS: predators near camp take kept animals, more when hungry and in winter.
 *    Each guard dog cuts that by a quarter [src USGS 70237590, villages in Iran].
 *    Deer and boar eat standing grain: crops(), read by land/Farming. Fields by
 *    the forest lose 11-34 % in Ethiopia [src Ango et al., Oryx], with baboons;
 *    here it is meant to be less.
 *  MAN-EATERS: rarely, a wolf, bear or lion learns that people are easy. It comes
 *    back until hunters kill it or it moves on. Tales of it warn others
 *    (arts/Arts.warned), and whoever kills it is admired.
 *
 *  -Dmeatbox.wild=off : none of this. Random numbers: w.wildRng.
 */
public final class Beasts {
    private Beasts() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.wild"));

    static final int KILL_WARY = 20, KIN_WARY = 3, HUNT_WARY = 1, FORGET_PCT = 10;   // [guess] learnt at a kill, by its kind and the others, and from every hunt; forgotten a month
    static final int NAIVE = 120, WARY_COST = 45;                     // [tune] hunting success %: nobody hunted here .. all wary
    static final int STAY_PCT = 30;                // [guess] of a migrating kind stay all year
    static final double NEED_KG = 12;              // [src~] prey a month = 12 x kg^0.6: wolf 110 kg, lion 290, lynx 72
    static final int TAKE_PCT = 6;                 // [guess] % of the prey standing in a place that predators can catch in a month
    static final int STARVE_PCT = 8;               // [guess] % of predators lost a month when there is nothing at all
    static final int SNOW = 800, SNOW_BAD = 170;   // [guess] lying snow any deer can cope with, tenths of mm of water (40 cm); hard from this % of the usual most
    static final int WINTER_KILL = 20, HERD_KILL = 15;   // [guess] % of grazers lost in the very worst winter, wild and kept
    static final int RAID_PCT = 3;                 // [tune] chance of a raid a week per predator near camp
    static final int DOG_PCT = 25;                 // [src] each dog cuts raids by 25 %
    static final int CROP_MAX = 25;                // [src~] most of a harvest that animals take
    static final int BEAST_RATE = 15;              // [tune] man-eaters: per 100,000 weeks and predator near camp
    static final int BEAST_STRIKE = 25, BEAST_LEAVE = 365;   // [guess] % a week that it strikes; days until it moves on

    /** Months of the year (days/30, 0..12) when a species is away, as a bit mask; 0 = stays. */
    static final int[] AWAY = new int[Game.NS];
    static {
        for (int s = 0; s < Game.NS; s++) switch (Game.SPECIES[s].one) {      // [src~]
            case "reindeer" -> AWAY[s] = bits(5, 8);                           // summer on the northern or high pastures
            case "white stork", "common crane" -> { AWAY[s] = bits(0, 1) | bits(9, 12); }   // winter in the south
            case "greylag goose" -> { AWAY[s] = bits(0, 0) | bits(11, 12); }
            default -> { }
        }
    }

    /** Bits a..b set. */
    static int bits(int a, int b) { int m = 0; for (int i = a; i <= b; i++) m |= 1 << i; return m; }

    /** Is species s away from here this month? */
    public static boolean away(World w, int s) { return !OFF && (AWAY[s] >> w.day % 365 / 30 & 1) != 0; }

    /** Is s a predator that lives on big prey? */
    public static boolean hunter(int s) {
        Animal a = Game.SPECIES[s];
        return a.group == Animals.MAMMAL && a.diet == Animals.CARNIVORE && a.kg >= 15;
    }

    /** Head x 100 of roaming predators that come into a place holding v of a possible k this month. */
    public static double roam(World w, int s, double v, double k) {
        return OFF || v >= k / 2 || !fierce(s) && !hunter(s) ? 0 : k * 0.03 * w.gameWild[s] / Game.REGION_FULL;   // [guess]
    }

    /** Would s attack people or cattle: wolves, lions, hyenas, bears? */
    static boolean fierce(int s) {
        Animal a = Game.SPECIES[s];
        return a.group == Animals.MAMMAL && a.danger >= Animals.DANGEROUS && (a.diet == Animals.CARNIVORE || a.diet == Animals.OMNIVORE && a.danger == Animals.DEADLY);
    }

    // =====================================================================================
    //  HUNTING (land/Game.hunt)
    // =====================================================================================
    /** Hunting success in place b, % of the usual: lower where the game has learnt. */
    public static int ease(World w, int b) {
        if (OFF) return 100;
        double sum = 0, kg = 0;
        for (int s = 0; s < Game.NS; s++) {
            int n = w.game[b * Game.NS + s];
            if (n == 0 || !Game.quarry(s)) continue;
            double m = n * Game.SPECIES[s].kg;
            kg += m;
            sum += m * w.wary[b * Game.NS + s];
        }
        return kg == 0 ? 100 : (int) (NAIVE - WARY_COST * sum / kg / 100);
    }

    /** Hunters walked place b today. */
    public static void stalked(World w, int b) {
        if (OFF) return;
        for (int i = b * Game.NS, e = i + Game.NS; i < e; i++) w.wary[i] = (byte) Math.min(100, w.wary[i] + HUNT_WARY);
        w.easeSum += ease(w, b);
        w.easeN++;
    }

    /** Some of species s were killed in place b. */
    public static void killed(World w, int b, int s) {
        if (OFF) return;
        for (int i = 0; i < Game.NS; i++) {
            int k = b * Game.NS + i;
            w.wary[k] = (byte) Math.min(100, w.wary[k] + (i == s ? KILL_WARY : KIN_WARY));
        }
    }

    // =====================================================================================
    //  MONTHLY, after Game.month
    // =====================================================================================
    /** Animals forget, flee, migrate, eat each other and starve. */
    public static void month(World w) {
        if (OFF) return;
        flee(w);
        migrate(w);
        eat(w);
        winter(w);
        for (int i = 0; i < w.wary.length; i++) w.wary[i] = (byte) (w.wary[i] * (100 - FORGET_PCT) / 100);
    }

    /** Wary animals drift to calmer places next door. */
    static void flee(World w) {
        int[] move = new int[w.game.length];
        for (int b = 0; b < Places.N; b++) {
            int[] nb = Places.neighbours(b);
            for (int s = 0; s < Game.NS; s++) {
                int i = b * Game.NS + s;
                if (w.wary[i] < 10 || w.game[i] < 10) continue;
                int calm = -1;
                for (int j : nb) if (calm < 0 || w.wary[j * Game.NS + s] < w.wary[calm * Game.NS + s]) calm = j;
                if (calm < 0 || w.wary[calm * Game.NS + s] >= w.wary[i]) continue;
                int go = (int) ((long) w.game[i] * w.wary[i] / 1000);              // up to 10 %
                w.game[i] -= go;
                move[calm * Game.NS + s] += go;
            }
        }
        for (int i = 0; i < move.length; i++) w.game[i] += move[i];
    }

    /** Herds and flocks leave, and come back to the places that can feed them. */
    public static void migrate(World w) {
        for (int s = 0; s < Game.NS; s++) {
            if (AWAY[s] == 0) continue;
            if (away(w, s)) {
                long out = 0;
                for (int b = 0; b < Places.N; b++) {
                    int i = b * Game.NS + s, go = (int) ((long) w.game[i] * (100 - STAY_PCT) / 100);   // some herds never leave
                    w.game[i] -= go;
                    out += go;
                }
                if (out > 100L * Game.H && w.wildAway[s] == 0) w.log("the " + Game.SPECIES[s].many + " have gone");
                w.wildAway[s] += (int) out;
                w.wildAway[s] += (int) (w.wildAway[s] * Game.SPECIES[s].r / 24);      // young born elsewhere, fewer than in a good place
            } else if (w.wildAway[s] > 0) {
                double[] k = new double[Places.N];
                double sum = 0;
                for (int b = 0; b < Places.N; b++) sum += k[b] = Game.capacity(w, b, s, 0);
                int back = w.wildAway[s];
                w.wildAway[s] = 0;
                if (sum <= 0) continue;                                             // no place for them any more
                for (int b = 0; b < Places.N; b++) w.game[b * Game.NS + s] += (int) Math.min(back * k[b] / sum, k[b] * Game.H * 1.2);
                if (back > 100 * Game.H) w.log("the " + Game.SPECIES[s].many + " are back");
            }
        }
    }

    /** Predators feed on the big prey around them; the hungry dwindle. */
    public static void eat(World w) {
        double need = 0, got = 0;
        for (int b = 0; b < Places.N; b++) {
            double want = 0, prey = 0;
            for (int s = 0; s < Game.NS; s++) {
                int n = w.game[b * Game.NS + s];
                if (n == 0) continue;
                if (hunter(s)) want += n / (double) Game.H * NEED_KG * Math.pow(Game.SPECIES[s].kg, 0.6);
                else if (isPrey(s)) prey += n / (double) Game.H * Game.SPECIES[s].kg;
            }
            if (want <= 0) continue;
            double take = Math.min(want, prey * TAKE_PCT / 100);
            need += want;
            got += take;
            for (int s = 0; s < Game.NS; s++) {
                int i = b * Game.NS + s;
                if (hunter(s)) w.game[i] -= (int) Math.round(w.game[i] * (1 - take / want) * STARVE_PCT / 100);
                else if (prey > 0 && isPrey(s)) w.game[i] -= (int) (w.game[i] * take / prey / 2);   // half would have died anyway [src~ compensatory mortality]
            }
            w.preyEaten += (long) take;
        }
        w.packHunger = need <= 0 ? 0 : (int) (100 - got * 100 / need);
    }

    /** Animals that big predators live on. */
    static boolean isPrey(int s) {
        Animal a = Game.SPECIES[s];
        return a.group == Animals.MAMMAL && a.kg >= 15 && a.kg <= 800 && (a.diet == Animals.GRAZER || a.diet == Animals.BROWSER || a.diet == Animals.OMNIVORE && a.danger < Animals.DEADLY);
    }

    /** At the end of February: after a far snowier winter than usual, grazers, wild and kept, have starved. */
    public static void winter(World w) {
        if (w.day % 365 / 30 != 2) return;
        int most = w.snowMost;
        w.snowMost = 0;
        int usual = Math.max(SNOW, w.snowUsual);                                    // animals here are used to this much
        w.snowUsual = w.snowUsual == 0 ? most : (w.snowUsual * 9 + most) / 10;
        int bad = Math.min(100, (most * 100 / usual - SNOW_BAD) * 100 / SNOW_BAD);
        if (w.day < 3 * 365 || bad <= 0) return;
        for (int s = 0; s < Game.NS; s++) if (isPrey(s))
            for (int b = 0; b < Places.N; b++) { int i = b * Game.NS + s; w.game[i] -= (int) ((long) w.game[i] * WINTER_KILL * bad / 10_000); }
        int lost = 0;
        for (Animal a : Animals.ALL) if (w.herd[a.id] > 0 && a.diet != Animals.CARNIVORE) {
            int n = (int) ((long) w.herd[a.id] * HERD_KILL * bad / 10_000);
            w.herd[a.id] -= n;
            lost += n;
        }
        w.herdNeedCache = -1;
        w.winterKilled += lost / 100;
        w.hardWinters++;
        w.log("a hard winter: deer starved in the deep snow" + (lost >= 100 ? ", and " + lost / 100 + " of the herds with them" : ""));
    }

    // =====================================================================================
    //  RAIDS
    // =====================================================================================
    /** Head x 100 of species s that come by the camp: a pack's range (100-300 km2) is most of this map (384 km2). */
    static int near(World w, int s) {
        int n = 0;
        for (int b = 0; b < Places.N; b++) n += Math.max(0, w.game[b * Game.NS + s]);
        return n / 2;
    }

    /** All fierce animals near camp, head x 100. */
    static int packs(World w) {
        int n = 0;
        for (int s = 0; s < Game.NS; s++) if (fierce(s)) n += near(w, s);
        return n;
    }

    /** Dogs that guard the camp, 0..4. */
    static int dogs(World w) {
        for (Animal a : Animals.ALL) if (a.one.equals("dog")) return !a.keptIn(Research.year(w)) ? 0 : (int) Math.min(4, w.popCount * a.perPerson / 5);
        return 0;
    }

    /** What is left of raids with the dogs there are, %. */
    static int guard(World w) {
        int left = 100;
        for (int i = dogs(w); i > 0; i--) left = left * (100 - DOG_PCT) / 100;
        return left;
    }

    /** Daily: once a week the raids and the man-eater have their turn. */
    public static void day(World w) {
        if (OFF) return;
        w.snowMost = Math.max(w.snowMost, w.snowPack);
        if (w.popCount == 0 || w.day % 7 != 2) return;
        raid(w);
        beast(w);
    }

    /** Predators take kept animals in the night. */
    public static void raid(World w) {
        int packs = packs(w), d = w.day % 365;
        if (packs == 0) return;
        int pct100 = (int) Math.min(4000, (long) packs * RAID_PCT * (100 + w.packHunger) / 100 * (d < 90 || d > 320 ? 150 : 100) / 100 * guard(w) / 100);
        if (w.wildRng.below(10_000) >= pct100) return;
        long sum = 0;
        for (Animal a : Animals.ALL) if (food(a)) sum += w.herd[a.id] / 100;
        if (sum == 0) return;
        long r = w.wildRng.next32() * sum >>> 32;
        Animal hit = null;
        for (Animal a : Animals.ALL) if (food(a) && w.herd[a.id] >= 100) { r -= w.herd[a.id] / 100; if (r < 0) { hit = a; break; } }
        if (hit == null) return;
        int n = Math.min(w.herd[hit.id] / 100, hit.kg > 100 ? 1 : 1 + w.wildRng.below(4));
        w.herd[hit.id] -= n * 100;
        w.herdNeedCache = -1;
        w.herdRaids++;
        w.raidHead += n;
        int s = culprit(w, packs);
        w.log((Game.SPECIES[s].one.equals("wolf") ? "wolves" : "a " + Game.SPECIES[s].one) + " took " + n + " " + (n == 1 ? hit.one : hit.many) + " in the night");
        if (w.wildRng.below(100) < 20) { shoot(w, s); w.wolvesShot++; }              // followed, and killed
    }

    /** Kept animals a wolf can take. */
    static boolean food(Animal a) { return a.domYear != Animals.STILL && a.kg >= 10 && a.diet != Animals.CARNIVORE; }

    /** Which kind did it, by how many of each are near. */
    static int culprit(World w, int packs) {
        long r = w.wildRng.next32() * packs >>> 32;
        for (int s = 0; s < Game.NS; s++) if (fierce(s) && (r -= near(w, s)) < 0) return s;
        throw new IllegalStateException("no predators near camp");
    }

    /** One animal of species s is dead. */
    static void shoot(World w, int s) {
        int best = 0;
        for (int b = 1; b < Places.N; b++) if (w.game[b * Game.NS + s] > w.game[best * Game.NS + s]) best = b;
        w.game[best * Game.NS + s] = Math.max(0, w.game[best * Game.NS + s] - Game.H);
        w.gameKills[s]++;
    }

    /** Head x 100 of species s in the camp's place and those around it. */
    static int about(World w, int s) {
        int c = Places.camp(w), n = w.game[c * Game.NS + s];
        for (int b : Places.neighbours(c)) n += w.game[b * Game.NS + s];
        return n;
    }

    /** % of the standing grain that deer and boar eat before the harvest (Farming.harvest). */
    public static int crops(World w) {
        if (OFF) return 0;
        int c = Places.camp(w), places = 1 + Places.neighbours(c).length;
        double n = 0;
        for (int s = 0; s < Game.NS; s++) {
            Animal a = Game.SPECIES[s];
            if (!isPrey(s) || a.kg > 200) continue;
            n += about(w, s) / (double) Game.H * (a.diet == Animals.OMNIVORE ? 3 : 1) * (100 - w.wary[c * Game.NS + s] / 2) / 100;
        }
        double perKm2 = n / (places * Places.BW * Places.BH * Game.KM2_PER_TILE);
        int pct = (int) Math.min(CROP_MAX, perKm2 * (50 + guard(w) / 2) / 100);
        w.cropEaten = pct;
        return pct;
    }

    // =====================================================================================
    //  MAN-EATERS
    // =====================================================================================
    /** Weekly: one may appear; it strikes, is hunted, or moves on. */
    static void beast(World w) {
        Rng r = w.wildRng;
        if (w.beast < 0) {
            int packs = packs(w);
            if (packs == 0 || r.below(10_000_000) >= (long) packs * BEAST_RATE * (100 + 2 * w.packHunger) / 100) return;
            appear(w, culprit(w, packs));
            return;
        }
        String one = Game.SPECIES[w.beast].one;
        if (w.day - w.beastDay > BEAST_LEAVE) { w.log("the " + one + " that hunted people has not been seen for weeks"); w.beast = -1; return; }
        if (r.below(100) < BEAST_STRIKE) strike(w);
        track(w);
    }

    /** A man-eater of species s has come. */
    public static void appear(World w, int s) {
        w.beast = (short) s;
        w.beastDay = w.day;
        w.beastHurt = 0;
        Disasters.record(w, Disasters.K_BEAST, "a " + Game.SPECIES[s].one + " has begun to hunt people");
    }

    /** It goes for someone out of doors, children first. */
    public static void strike(World w) {
        Rng r = w.wildRng;
        int p = NOBODY;
        for (int i = 0; i < 40 && p == NOBODY; i++) {
            int q = r.below(w.popHi);
            int y = w.alive[q] ? years(w.age[q]) : 0;
            if (y < 4 || w.bed[q] || y >= 15 && r.below(3) > 0) continue;              // [src~ most victims were children minding animals]
            p = q;
        }
        if (p == NOBODY || r.below(100) < Arts.warned(w, p, Disasters.K_BEAST)) return;
        if (!w.health.giveAff(p, CatalogueGbd.MAULED.id, Afflictions.SAME, 3)) return;
        w.beastHurt++;
        w.disHurt[Disasters.K_BEAST]++;
        w.log("the " + Game.SPECIES[w.beast].one + " mauled " + w.personName(p));
    }

    /** The hunters go after it together. */
    public static void track(World w) {
        Rng r = w.wildRng;
        int n = 0, best = NOBODY;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.bed[p] || w.sex[p] != SEX_M || w.age[p] < 16 * 365 || w.age[p] > 55 * 365) continue;
            n++;
            if (best == NOBODY || r.below(n) == 0) best = p;
        }
        if (n < 2 || r.below(100) >= (1 + Math.min(6, n)) * Math.min(200, w.kitEff[Items.K_HUNT]) / 100) return;
        int s = w.beast;
        shoot(w, s);
        w.beast = -1;
        w.beastsKilled++;
        w.prestige[best] = (char) Math.min(HP_MAX, w.prestige[best] + 800);
        w.lastKill[best] = (short) s;
        w.killDay[best] = w.day;
        String text = w.personName(best) + " killed the " + Game.SPECIES[s].one + " that hunted people";
        if (Society.OFF) w.log(text); else Society.history(w, Society.H_DISASTER, NOBODY, text);
    }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    /** The animals' section of the report. */
    public static String report(World w) {
        if (OFF) return "";
        StringBuilder away = new StringBuilder();
        for (int s = 0; s < Game.NS; s++) if (w.wildAway[s] >= Game.H) away.append(away.length() == 0 ? "; away now: " : ", ").append(Game.SPECIES[s].many);
        return String.format("%nANIMALS%nhunters have found the game %d %% as easy to kill as usual; predators find %d %% of the meat they need%s%n"
                + "  %d raids on the herds, %d animals lost, %d raiders killed; last harvest %d %% eaten by deer and boar%n"
                + "  %d hard winters killed %d kept animals; %d man-eaters came, %d people mauled, %d of the beasts killed%n",
                w.easeN == 0 ? 100 : w.easeSum / w.easeN, 100 - w.packHunger, away, w.herdRaids, w.raidHead, w.wolvesShot, w.cropEaten,
                w.hardWinters, w.winterKilled, w.disCount[Disasters.K_BEAST], w.disHurt[Disasters.K_BEAST], w.beastsKilled);
    }
}
