package meatbox.market;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.society.Bands;
import meatbox.society.Society;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  EXOTICS  -  obsidian, sea shells, amber: treasures that walk from band to band.
 * =============================================================================
 *  Long before markets, things from hundreds of kilometres away turn up in camps,
 *  handed on from one gift partner to the next. Each world has one source of each
 *  kind, somewhere 80 to 600 km off. Once a month someone may be given a piece by
 *  another band in reach:
 *    the chance falls with the distance to the source: full within NEAR_KM,
 *    halved for every HALF_KM beyond [src~ Renfrew, Dixon and Cann 1968 on
 *    obsidian: most tools within 240-320 km of the source, then an exponential fall-off]
 *    it comes only from a band nearer the source than we are, and not from an enemy
 *    it goes to someone with a gift partner there, else to someone of standing
 *  A piece brings its owner a little standing. At death it is buried with them
 *  (GRAVE_PCT) or goes to the heir.
 *
 *  Random numbers: w.mktRng only.
 */
public final class Exotics {
    private Exotics() {}

    public static final int N = 3;
    public static final String[] NAME = {"obsidian blade", "sea-shell necklace", "amber bead"};
    static final int NEAR_KM = 280, HALF_KM = 60;     // km. near: [src~] 240 to 320 (Renfrew, Dixon and Cann); half: [guess]
    static final int MONTH_PCT = 12;                  // [guess] chance a month of a piece, close to the source
    static final int GRAVE_PCT = 40;                  // [guess] buried with their owner

    /** Where the source of kind g is, km from the first camp: fixed for a world. Element 0 x, 1 y. */
    static int[] source(World w, int g) {
        Rng r = new Rng(w.seed ^ (0xE807L + g * 7919L));
        double turn = r.below(360) * Math.PI / 180;
        int km = 80 + r.below(521);
        return new int[] {(int) (StrictMath.cos(turn) * km), (int) (StrictMath.sin(turn) * km)};
    }

    /** km from (x, y) to a source. */
    static int km(int[] s, int x, int y) { return (int) StrictMath.hypot(s[0] - x, s[1] - y); }

    /** Chance of a piece this month in 10,000, at `km` from its source. */
    public static int chance(int km) {
        return (int) (MONTH_PCT * 100 * StrictMath.pow(0.5, Math.max(0, km - NEAR_KM) / (double) HALF_KM));
    }

    /** Once a month: does a piece of each kind reach us? */
    static void month(World w) {
        if (Society.OFF) return;
        Rng r = w.mktRng;
        int reach = Bands.reachKm(w);
        for (int g = 0; g < N; g++) {
            int[] s = source(w, g);
            int us = km(s, 0, 0);
            if (r.below(10_000) >= chance(us)) continue;
            int from = -1;
            for (int i = 0; i < w.nBands; i++) {
                int b = (i + r.below(w.nBands)) % w.nBands;
                if (!w.bandAlive[b] || w.bandWarSince[b] != 0 || w.bandAtt[b] < -2000 || Bands.distKm(w, b, -1) > reach) continue;
                if (us > 30 && km(s, w.bandX[b], w.bandY[b]) >= us) continue;
                from = b;
                break;
            }
            if (from < 0) continue;
            int to = NOBODY, best = -1;
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p] || w.age[p] < 16 * 365 || w.station[p] != Society.ST_FREE) continue;
                int v = r.below(4000) + w.prestige[p] / 2 + (w.giftBand[p] == from ? 6000 : 0) - has(w, p) * 2000;
                if (v > best) { best = v; to = p; }
            }
            if (to == NOBODY) continue;
            w.exo[to * N + g] = (byte) Math.min(100, w.exo[to * N + g] + 1);
            w.exoCame[g]++;
            w.prestige[to] = (char) Math.min(HP_MAX, w.prestige[to] + 100);
            Society.note(w, to, "was given " + a(NAME[g]) + " by " + Bands.name(w, from) + ", from " + (us < 100 ? "a few days" : "many days") + " away");
        }
    }

    /** "an amber bead". */
    static String a(String s) { return ("aeiou".indexOf(s.charAt(0)) >= 0 ? "an " : "a ") + s; }

    /** Pieces p has. */
    public static int has(World w, int p) {
        int n = 0;
        for (int g = 0; g < N; g++) n += w.exo[p * N + g];
        return n;
    }

    /** p died or left: buried with them or handed on. */
    static void pass(World w, int p, int heir) {
        for (int g = 0; g < N; g++) {
            int n = w.exo[p * N + g];
            if (n == 0) continue;
            w.exo[p * N + g] = 0;
            for (int i = 0; i < n; i++) {
                if (heir == NOBODY || w.mktRng.below(100) < GRAVE_PCT) { w.exoLost++; continue; }
                w.exo[heir * N + g] = (byte) Math.min(100, w.exo[heir * N + g] + 1);
            }
        }
    }

    /** One line for the report: "" if nothing ever came. */
    static String report(World w) {
        StringBuilder sb = new StringBuilder();
        for (int g = 0; g < N; g++) {
            int here = 0;
            for (int p = 0; p < w.popHi; p++) if (w.alive[p]) here += w.exo[p * N + g];
            if (w.exoCame[g] > 0) sb.append(sb.isEmpty() ? "" : "; ").append(w.exoCame[g]).append(' ').append(NAME[g]).append(w.exoCame[g] == 1 ? "" : "s")
                    .append(" (source ").append(km(source(w, g), 0, 0)).append(" km away, ").append(here).append(" here now)");
        }
        return sb.isEmpty() ? "" : String.format("%nfrom far away: %s; %d buried or lost%n", sb, w.exoLost);
    }

    /** What p treasures, for their page. */
    static String person(World w, int p) {
        StringBuilder sb = new StringBuilder();
        for (int g = 0; g < N; g++) if (w.exo[p * N + g] > 0) sb.append(sb.isEmpty() ? "Treasures: " : ", ").append(w.exo[p * N + g] == 1 ? a(NAME[g]) : w.exo[p * N + g] + " " + NAME[g] + "s");
        return sb.isEmpty() ? "" : sb.append('\n').toString();
    }
}
