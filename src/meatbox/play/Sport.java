package meatbox.play;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Catalogue;
import meatbox.society.Bands;
import meatbox.society.Society;
import meatbox.society.Ties;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;
import static meatbox.tech.Materials.S_HIDE;

/**
 * =============================================================================
 *  SPORT  -  matches against other bands
 * =============================================================================
 *  THE MATCH: once a summer the band meets a neighbour it is not at war with, at
 *    one of the games it knows (GAMES). The team is the best of the
 *    fit people from 16 to 37: body, skill from childhood play (Play) and age.
 *    Friends play better together (Ties), which is how a village's childhood
 *    shows on the field. The other side's strength is its size and form, w.form.
 *  STAKES: hides, as the peoples of North America bet goods on stickball. Such
 *    games also settled disputes that could have ended in battle
 *    [src Wikipedia, Indigenous North American stickball], so a match with a band
 *    we quarrel with eases the quarrel.
 *  OR THE OPPOSITE: a close, rough game between people who dislike each other
 *    may end in a brawl, which makes things worse.
 *  HURT: strains and falls, more in the rough games.
 *  THE SEASON: with the telegraph and railways come leagues [src~ the English
 *    Football League began in 1888]: eight rounds a year, a table, a champion.
 *
 *  Part of -Dmeatbox.play. Random numbers: w.playRng.
 */
public final class Sport {
    private Sport() {}

    /** A game: the tech it needs, players a side, injuries per 1,000 players, and what counts (% running, % aim, the rest strength). */
    public record Game(String name, String tech, int side, int hurt, int run, int aim) {}
    public static final Game[] GAMES = {                                       // [guess] all numbers
        new Game("wrestling", "", 5, 30, 20, 0),
        new Game("spear throwing", "wood_spear", 5, 4, 10, 70),
        new Game("a relay race", "", 5, 8, 90, 0),
        new Game("stickball", "cordage", 9, 45, 50, 25),
        new Game("archery", "bow", 5, 2, 0, 90),
        new Game("a horse race", "horse", 4, 35, 40, 20),
        new Game("a chariot race", "chariot", 4, 50, 30, 40),
        new Game("mob football", "horse_collar", 15, 50, 50, 0),
        new Game("football", "telegraph", 11, 25, 65, 15),
    };
    static final int LEAGUE_GAME = GAMES.length - 1;
    static final int DAY = 190;                    // the summer match, early July
    static final int KM = 60;                      // [guess] how far people walk for a match
    static final int ROUNDS = 8;
    static final int STAKE = 4;                    // [guess] hides staked

    /** Daily from Play: the summer match, or the rounds of the season. */
    static void day(World w) {
        if (Society.OFF) return;
        int d = w.day % 365;
        if (d == 5) form(w);
        if (!league(w)) { if (d == DAY) summer(w); return; }
        if (d >= 70 && d < 70 + ROUNDS * 30 && (d - 70) % 30 == 0) round(w);
        if (d == 70 + ROUNDS * 30) crown(w);
    }

    /** Are there leagues yet? */
    static boolean league(World w) { return w.known[Techs.get(GAMES[LEAGUE_GAME].tech).id]; }

    /** Yearly: bands' form drifts toward ordinary, and the season's table starts empty. */
    static void form(World w) {
        for (int b = 0; b < w.nBands; b++) w.form[b] = (byte) Math.max(-30, Math.min(30, w.form[b] * 3 / 4 + w.playRng.below(15) - 7));
        java.util.Arrays.fill(w.points, 0);
    }

    /** Can we play band b: alive, at peace, big enough, near enough, and not a bitter enemy? */
    static boolean willing(World w, int b) {
        return w.bandAlive[b] && w.bandWarSince[b] == 0 && w.bandPop[b] >= 15 && Math.min(w.usAtt[b], w.bandAtt[b]) > -6000
                && Bands.distKm(w, b, -1) <= (league(w) ? Math.max(KM, Bands.reachKm(w)) : KM);
    }

    /** One willing neighbour at random, old rivals three times as likely; -1 none. */
    static int opponent(World w) {
        int pick = -1, n = 0;
        for (int b = 0; b < w.nBands; b++) {
            if (!willing(w, b)) continue;
            int weight = w.met[b] >= 3 ? 3 : 1;
            n += weight;
            if (w.playRng.below(n) < weight) pick = b;
        }
        return pick;
    }

    /** The summer match, if there is food to spare and somebody to play. */
    static void summer(World w) {
        if (w.popCount < 15 || w.food < (long) w.popCount * RATION * 5) return;
        int b = opponent(w);
        if (b < 0) return;
        int g = -1, n = 0;
        for (int i = 0; i < LEAGUE_GAME; i++)
            if (GAMES[i].tech.isEmpty() || w.known[Techs.get(GAMES[i].tech).id]) if (w.playRng.below(++n) == 0) g = i;
        match(w, b, g, true);
    }

    /** How good p is at game g, about 0..100. */
    public static int score(World w, int p, int g) {
        Game a = GAMES[g];
        int fb = p * NFN, strength = w.func[fb + FN_WORK] / 100 - 20 + w.konst[p];
        int s = (Play.skill(w, p, Play.RUN) * a.run + Play.skill(w, p, Play.AIM) * a.aim + strength * (100 - a.run - a.aim)) / 100;
        return s * (100 - Math.abs(Config.years(w.age[p]) - 26) * 2) / 100;                 // best at 26
    }

    /** Our best players of one sex for game g: fewer than `side` only if too few are fit. */
    static int[] team(World w, int g, int sex) {
        int side = GAMES[g].side, n = 0;
        int[] t = new int[side], s = new int[side];
        for (int p = 0; p < w.popHi; p++) {
            if (w.sex[p] != sex || !Play.fit(w, p)) continue;
            int v = score(w, p, g), i = n < side ? n++ : side;
            if (i == side) { if (v <= s[side - 1]) continue; i = side - 1; }
            while (i > 0 && s[i - 1] < v) { s[i] = s[i - 1]; t[i] = t[i - 1]; i--; }
            s[i] = v; t[i] = p;
        }
        return java.util.Arrays.copyOf(t, n);
    }

    /** How well the team knows each other: -10 (they cannot stand each other) to 15 (friends since childhood). */
    static int together(World w, int[] t) {
        int sum = 0, n = 0;
        for (int a : t) for (int b : t) if (a != b) { sum += Ties.get(w, a, b); n++; }
        return n == 0 ? 0 : Math.max(-10, Math.min(15, sum / n / 2));
    }

    /** One match against band b at game g: 1 won, 0 drawn, -1 lost, -2 not played. */
    public static int match(World w, int b, int g, boolean stakes) {
        Rng r = w.playRng;
        int[] t = team(w, g, r.below(4) == 0 ? SEX_F : SEX_M);
        if (t.length < Math.min(4, GAMES[g].side)) return -2;
        int us = 0;
        for (int p : t) us += score(w, p, g);
        us = us / t.length + together(w, t) - (GAMES[g].side - t.length) * 2;               // short-handed
        int them = 57 + w.form[b] + (int) Math.round(6 * Math.log(w.bandPop[b] / 50.0));     // more people to choose from
        int margin = us - them + r.below(41) - 20, out = margin > 3 ? 1 : margin < -3 ? -1 : 0;
        w.matches++;
        if (w.met[b] < 30000) w.met[b]++;
        if (out > 0) { w.matchesWon++; if (w.beat[b] < 30000) w.beat[b]++; }
        if (out == 0) w.matchesDrawn++;
        w.form[b] = (byte) Math.max(-30, Math.min(30, w.form[b] - out * 2));

        for (int i = 0; i < t.length; i++) {
            int p = t[i];
            if (w.caps[p] < 30000) w.caps[p]++;
            if (out > 0 && w.capsWon[p] < 30000) w.capsWon[p]++;
            Ties.both(w, p, t[(i + 1) % t.length], 4);
            hurt(w, p, GAMES[g].hurt, r);
        }
        boolean feud = w.usAtt[b] < -500 || w.bandAtt[b] < -500;
        boolean brawl = r.below(1000) < GAMES[g].hurt * (feud ? 3 : 1) * (Math.abs(margin) < 8 ? 2 : 1) / 2;
        if (brawl) brawl(w, b, t, g);
        else { int d = feud ? 500 : 120; w.usAtt[b] = att(w.usAtt[b] + d); w.bandAtt[b] = att(w.bandAtt[b] + d); if (feud) w.feudsPlayed++; }
        if (stakes) w.mat[S_HIDE] = Math.max(0, w.mat[S_HIDE] + (out > 0 ? STAKE : out < 0 ? -STAKE : 0));
        if (out > 0) {
            int star = t[0];
            w.prestige[star] = (char) Math.min(HP_MAX, w.prestige[star] + (stakes ? 200 : 50));
            if (stakes) Society.note(w, star, "was the best of our side when we beat " + Bands.name(w, b) + " at " + GAMES[g].name);
        }
        if (stakes && w.met[b] == 10) Society.history(w, Society.H_BAND, NOBODY, "we met " + Bands.name(w, b) + " in the summer games for the tenth time, and have won " + w.beat[b]);
        return out;
    }

    /** -10000..10000. */
    static short att(int v) { return (short) Math.max(-10_000, Math.min(10_000, v)); }

    /** Did p get hurt: mostly a strain, one time in six a fall with all it may break. */
    static void hurt(World w, int p, int perThousand, Rng r) {
        if (r.below(1000) >= perThousand) return;
        w.sportHurt++;
        w.health.giveAff(p, r.below(6) == 0 ? Catalogue.FALL.id : Catalogue.STRAIN.id, meatbox.illness.Afflictions.SAME, -1);
    }

    /** The match ends in a fight: both bands resent it, and some get hurt. */
    static void brawl(World w, int b, int[] t, int g) {
        w.brawls++;
        w.usAtt[b] = att(w.usAtt[b] - 400);
        w.bandAtt[b] = att(w.bandAtt[b] - 400);
        for (int p : t) hurt(w, p, 100, w.playRng);
        Society.history(w, Society.H_CRIME, NOBODY, GAMES[g].name + " against " + Bands.name(w, b) + " ended in a brawl");
    }

    // =====================================================================================
    //  THE SEASON
    // =====================================================================================
    /** One round of the league: we play somebody, and the others play each other. */
    static void round(World w) {
        Rng r = w.playRng;
        int b = opponent(w);
        if (b < 0) return;
        int out = match(w, b, LEAGUE_GAME, false);
        if (out > -2) { w.points[MAX_BANDS] += out > 0 ? 3 : out == 0 ? 1 : 0; w.points[b] += out < 0 ? 3 : out == 0 ? 1 : 0; }
        int wait = -1;
        for (int c = 0; c < w.nBands; c++) {
            if (c == b || !willing(w, c)) continue;
            if (wait < 0) { wait = c; continue; }
            int m = w.form[c] - w.form[wait] + (int) Math.round(6 * Math.log(w.bandPop[c] / (double) w.bandPop[wait])) + r.below(41) - 20;
            w.points[c] += m > 3 ? 3 : m < -3 ? 0 : 1;
            w.points[wait] += m > 3 ? 0 : m < -3 ? 3 : 1;
            wait = -1;
        }
    }

    /** The end of the season: the top of the table is champion. */
    static void crown(World w) {
        int best = w.points[MAX_BANDS], who = best > 0 ? -1 : -2;
        for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b] && w.points[b] > best) { best = w.points[b]; who = b; }
        if (who == -2) return;
        w.seasons++;
        w.champion = who;
        if (who != -1) return;
        w.titles++;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) w.stress[p] -= w.stress[p] / 20;
        Society.history(w, Society.H_BAND, NOBODY, "we are football champions" + (w.titles == 1 ? " for the first time" : ", title number " + w.titles));
    }

    /** The sport lines of the report. */
    static String report(World w) {
        if (w.matches == 0) return "";
        int rival = -1;
        for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b] && w.met[b] > 0 && (rival < 0 || w.met[b] > w.met[rival])) rival = b;
        String s = String.format("  %d matches: %d won, %d drawn, %d lost; %d players hurt, %d brawls, %d quarrels eased%s%n", w.matches, w.matchesWon, w.matchesDrawn,
                w.matches - w.matchesWon - w.matchesDrawn, w.sportHurt, w.brawls, w.feudsPlayed,
                rival < 0 ? "" : "; old rivals: " + Bands.name(w, rival) + " (met " + w.met[rival] + ", beaten " + w.beat[rival] + ")");
        if (w.seasons > 0) s += String.format("  %d league seasons, %d titles; champions now: %s%n", w.seasons, w.titles, w.champion < 0 ? "us" : Bands.name(w, w.champion));
        return s;
    }
}
