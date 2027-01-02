package meatbox.arts;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.people.Personality;
import meatbox.society.Bonds;
import meatbox.society.Culture;
import meatbox.society.Society;
import meatbox.society.Ties;
import meatbox.tech.Techs;
import meatbox.weather.Weather;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  ARTS  -  who has the gift, evenings by the fire, learning, forgetting, feasts.
 * =============================================================================
 *  THE GIFT (w.artGift, 0..100) is born: half the parents' mean, half luck, more
 *  in Intuitive and Feeling people. Skill (w.artSkill) comes with performing.
 *
 *  EVENINGS: every EVENING_DAYS days, unless the weather is foul, someone in each
 *  place where people are gathered performs a piece they know. 81 % of the Ju/'hoansi's
 *  long evening talks were stories, against almost none by day [src Wiessner 2014].
 *    - company: the audience's loneliness and stress ease a little
 *    - the performer wins friends and standing. Agta camps chose good
 *      storytellers over good foragers to live with [src Smith et al. 2017]
 *    - the lesson of the piece rubs off (Culture traits)
 *    - a few hearers, mostly the young, learn it for themselves
 *
 *  MEMORY: a person holds REP pieces. How well (artKnow, 0..100) fades each
 *  month unless they perform or hear it. A piece nobody can perform any more is
 *  lost, unless it was written down; so a small band loses its songs when an old
 *  singer dies.
 *
 *  WARNING TALES: knowing a tale of a flood, fire or quake makes people quicker
 *  out of its way (warned(), read by weather/Disasters).
 *
 *  FEASTS: midsummer and midwinter, and after a harvest, if there is food in
 *  store: everyone sings and dances, and the young race and wrestle.
 *
 *  Random numbers come from w.artRng only. -Dmeatbox.arts=off : none of this.
 */
public final class Arts {
    private Arts() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.arts"));

    public static final int REP = 12;               // pieces one person can hold [guess]
    static final int EVENING_DAYS = 5;              // [src~ Wiessner 2014: women sang and danced on 8 of 36 evenings]
    static final int MAKE_PER_100K = 220;           // [tune] monthly chance per 100,000 that an adult with an average gift makes something
    static final int AUDIENCE = 30;                 // who can hear one voice at a fire [src~]
    static final int LEARN_PCT = 5;                 // chance a grown hearer picks a piece up at one hearing; children three times that [guess]
    static final int FADE = 1;                      // how much a piece fades from memory a month [guess: ~8 years unperformed]
    static final int MIDSUMMER = 172, MIDWINTER = 355;
    static final int WRITING = Techs.get("writing").id, BROADCAST = Techs.get("radio").id, BOW = Techs.get("bow").id;

    /** p's gift for making and performing, 0..100. */
    public static int gift(World w, int p) { return w.artGift[p]; }

    /** Daily: new people get their gift; evenings; monthly making and fading; yearly losses, books; feasts. */
    public static void day(World w) {
        if (OFF || w.popCount == 0) return;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.artSer[p] != w.serial[p]) arrive(w, p);
        if (w.day % EVENING_DAYS == 0 && w.sky != Weather.STORM && w.sky != Weather.HEAVY) evening(w);
        if (w.day % 30 == 12) month(w);
        int doy = w.day % 365;
        if (doy == 5) year(w);
        if (doy == MIDSUMMER) feast(w, "midsummer");
        else if (doy == MIDWINTER) feast(w, "midwinter");
        else if (doy == HARVEST_DAY + 10 && w.lastHarvest > 0 && w.fields > 0) feast(w, "harvest");
    }

    /** A newborn or incomer: their gift; a grown incomer or founder brings pieces their people know. */
    static void arrive(World w, int p) {
        Rng r = w.artRng;
        w.artSer[p] = w.serial[p];
        int m = w.livingMother(p), f = w.livingFather(p);
        int luck = (r.below(101) + r.below(101) + r.below(101)) / 3;
        int g = luck;
        if (m != NOBODY && f != NOBODY) g = (luck + (w.artGift[m] + w.artGift[f]) / 2) / 2;
        else if (m != NOBODY) g = (luck * 3 + w.artGift[m]) / 4;
        if (!Personality.OFF) g += (Personality.eff(w, p, Personality.AX_N) - 128) / 12 + (Personality.eff(w, p, Personality.AX_T) < 128 ? 0 : 5);
        w.artGift[p] = (byte) Math.max(0, Math.min(100, g));
        w.artSkill[p] = 0;
        w.artWins[p] = 0;
        java.util.Arrays.fill(w.artRep, p * REP, (p + 1) * REP, (char) Works.NONE);
        java.util.Arrays.fill(w.artKnow, p * REP, (p + 1) * REP, (byte) 0);
        int y = years(w.age[p]);
        if (y < 14) return;
        w.artSkill[p] = (byte) Math.min(60, w.artGift[p] * Math.min(y, 40) / 80);
        if (r.below(100) >= 25) return;                                          // one in four brings a piece the band has not heard
        int k = Works.make(w, p, true);
        if (k < 0) return;
        w.wkBorn[k] = w.day - (30 + r.below(120)) * 365;                         // old already where they come from
        w.worksMade--;
        if (w.origin[p] != 0) w.wkBand[k] = (short) ((w.origin[p] & 0xFF) - 1);
        w.worksBrought++;
    }

    // =====================================================================================
    //  PERFORMING AND LEARNING
    // =====================================================================================
    /** p learns work k to level lvl, forgetting their weakest piece if they hold too many already. */
    public static void learn(World w, int p, int k, int lvl) {
        int b = p * REP, at = -1, low = 101;
        for (int i = 0; i < REP; i++) {
            int x = w.artRep[b + i];
            if (x == k) { w.artKnow[b + i] = (byte) Math.min(100, w.artKnow[b + i] + 15); return; }
            int v = x == Works.NONE ? -1 : w.artKnow[b + i];
            if (v < low) { low = v; at = i; }
        }
        if (low >= lvl) return;
        int old = w.artRep[b + at];
        if (old != Works.NONE && w.wkHolders[old] > 0) w.wkHolders[old]--;
        w.artRep[b + at] = (char) k;
        w.artKnow[b + at] = (byte) lvl;
        w.wkHolders[k]++;
    }

    /** One evening: people are at the fires where they stand; at each, the best performer about gives a piece. */
    static void evening(World w) {
        Rng r = w.artRng;
        int[] who = new int[w.popHi];
        int n = 0;
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p] && w.age[p] >= 4 * 365 && !w.bed[p] && Math.max(Math.abs((w.x[p] & 0xFF) - w.homeX), Math.abs((w.y[p] & 0xFF) - w.homeY)) <= HOME_R) who[n++] = p;
        if (n < 2) return;
        for (int i = n - 1; i > 0; i--) { int j = r.below(i + 1), t = who[i]; who[i] = who[j]; who[j] = t; }   // who sits where
        for (int from = 0; from < n; from += AUDIENCE) {
            int to = Math.min(n, from + AUDIENCE);
            if (to - from < 2) break;
            int best = -1, bestS = -1, song = Works.NONE;
            for (int i = from; i < to; i++) {
                int p = who[i];
                if (w.age[p] < 12 * 365 || w.func[p * NFN + FN_SPEECH] < 5000) continue;
                int s = w.artGift[p] + w.artSkill[p] + r.below(100);
                if (s <= bestS) continue;
                int k = piece(w, p, r);
                if (k != Works.NONE) { bestS = s; best = p; song = k; }
            }
            if (best < 0) continue;
            perform(w, best, song, who, from, to);
        }
        w.artNights++;
    }

    /** A piece p can perform tonight: a few looks through their memory, the best remembered of them; NONE if none. */
    static int piece(World w, int p, Rng r) {
        int b = p * REP, best = Works.NONE, bestV = -99;
        for (int t = 0; t < 4; t++) {
            int i = r.below(REP), k = w.artRep[b + i];
            if (k == Works.NONE || !Works.alive(w, k)) continue;
            int v = w.artKnow[b + i] + w.wkGood[k] / 2 - Math.max(0, 90 - (w.day - w.wkLast[k]));   // nobody wants last week's song again
            if (w.artKnow[b + i] > 15 && v > bestV) { bestV = v; best = k; }
        }
        return best;
    }

    /** p performs k for who[from..to): company, friendship, standing, the lesson, and new hands to carry it on. */
    static void perform(World w, int p, int k, int[] who, int from, int to) {
        Rng r = w.artRng;
        int b = p * REP, know = 0;
        for (int i = 0; i < REP; i++) if (w.artRep[b + i] == k) { w.artKnow[b + i] = (byte) Math.min(100, w.artKnow[b + i] + 10); know = w.artKnow[b + i]; }
        if (r.below(100) < w.artGift[p] && w.artSkill[p] < 100) w.artSkill[p]++;
        int good = (w.wkGood[k] + know + w.artSkill[p]) / 3;                      // 0..100, tonight
        w.wkHeard[k]++;
        w.wkLast[k] = w.day;
        w.artShows++;
        for (int i = from; i < to; i++) {
            int q = who[i];
            if (q == p) continue;
            int mb = q * MIND_N + M_SOCIAL;
            w.mind[mb] = (byte) Math.max(0, (w.mind[mb] & 0xFF) - 5 - good / 10);
            w.stress[q] -= w.stress[q] * good / 5000;                              // up to 2 %
            if (!Society.OFF) {
                if (r.below(400) < good) Ties.add(w, q, p, 2);
                int t = w.wkTrait[k];
                if (t >= 0 && r.below(5000) < good)                            // [guess] a step of 1 in 256 per ~100 good tellings,
                    Culture.shift(w, q, t, Integer.signum((w.wkLean[k] & 0xFF) - Culture.of(w, q, t)));   // toward the maker's view, never past it
            }
            int y = years(w.age[q]);
            if (r.below(10_000) < LEARN_PCT * (y < 20 ? 3 : 1) * (50 + good)) learn(w, q, k, 25 + r.below(20) + w.artGift[q] / 4);
        }
        if (!Society.OFF && good >= 40) w.prestige[p] = (char) Math.min(HP_MAX, w.prestige[p] + good / 4);
    }

    // =====================================================================================
    //  MAKING, FADING, LOSING
    // =====================================================================================
    /** Monthly: a few people make something; every unpractised piece fades a little. */
    public static void month(World w) {
        Rng r = w.artRng;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int b = p * REP;
            for (int i = 0; i < REP; i++) {
                int k = w.artRep[b + i];
                if (k == Works.NONE) continue;
                int v = w.artKnow[b + i] - FADE;
                if (v > 0 && Works.alive(w, k)) { w.artKnow[b + i] = (byte) v; continue; }
                w.artRep[b + i] = (char) Works.NONE;
                w.artKnow[b + i] = 0;
            }
            int y = years(w.age[p]);
            if (y < 14 || w.bed[p]) continue;
            int g = w.artGift[p] + w.artSkill[p] / 2;
            long chance = (long) MAKE_PER_100K * g * g / 2500;                     // the gifted make most of it
            if (w.widowDay[p] > 0 && w.day - w.widowDay[p] < 365) chance *= 2;      // grief makes songs
            if (r.below(100_000) >= chance) continue;
            int k = Works.make(w, p);
            if (k < 0) continue;
            if (Forms.ALL[w.wkForm[k]].made() && !Society.OFF) w.prestige[p] = (char) Math.min(HP_MAX, w.prestige[p] + w.wkGood[k] * 2);
            if (!Society.OFF) Society.note(w, p, "made \"" + w.wkTitle[k] + "\", " + Works.a(Forms.ALL[w.wkForm[k]].name()) + " about " + Works.THEME[w.wkTheme[k]]);
            if (w.wkGood[k] >= 97 && !Society.OFF)
                Society.history(w, Society.H_ART, p, w.wkMaker[k] + " " + Forms.ALL[w.wkForm[k]].how() + " \"" + w.wkTitle[k] + "\", and people came from every fire to it");
        }
        count(w);
    }

    /** Who still holds each piece; what nobody holds is lost, unless it was written down. */
    public static void count(World w) {
        java.util.Arrays.fill(w.wkHolders, 0);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.artSer[p] != w.serial[p]) continue;
            for (int i = 0; i < REP; i++) { int k = w.artRep[p * REP + i]; if (k != Works.NONE) w.wkHolders[k]++; }
        }
        for (int k = 0; k < w.nWorks; k++)
            if (w.wkEnd[k] == 0 && !Forms.ALL[w.wkForm[k]].made() && !w.wkWritten[k] && w.wkHolders[k] == 0)
                Works.lose(w, k, "nobody is left who knows it");
    }

    /** Yearly: things wear out or were left behind when the camp moved; scribes write pieces down; books teach. */
    public static void year(World w) {
        Rng r = w.artRng;
        boolean moved = w.campMoves != w.artMoves;
        w.artMoves = w.campMoves;
        int scribes = w.known[WRITING] ? 1 + w.popCount / 200 : 0;
        for (int k = 0; k < w.nWorks; k++) {
            if (w.wkEnd[k] != 0) continue;
            Forms.Form f = Forms.ALL[w.wkForm[k]];
            if (f.made()) {
                if (moved && !f.carry()) Works.lose(w, k, "left behind at the old camp");
                else if (r.below(f.life()) == 0) Works.lose(w, k, "worn away at last");
            } else if (!w.wkWritten[k] && scribes > 0 && r.below(100) < 5 + w.wkGood[k] / 5) {
                w.wkWritten[k] = true;
                w.worksWritten++;
                scribes--;
            } else if (w.wkWritten[k] && w.wkHolders[k] < 3 && w.popCount > 0) {   // read again out of the book
                int p = r.below(w.popHi);
                if (w.alive[p] && w.age[p] > 10 * 365) learn(w, p, k, 40);
            }
        }
    }

    // =====================================================================================
    //  WARNING TALES, FEASTS AND GAMES
    // =====================================================================================
    static final int SAVES = 60;                    // % fewer hurt among those who know the tale [guess; Simeulue 2004 did far better]

    /** % less likely p is to be hurt by a disaster of this kind, from the tales they know of one (a listener's half is as good as a carer's). */
    public static int warned(World w, int p, int kind) {
        if (OFF) return 0;
        int q = p;
        if (w.age[p] < 10 * 365) { q = w.carerOf(p); if (q == NOBODY) return 0; }   // children go where they are led
        for (int i = 0; i < REP; i++) {
            int k = w.artRep[q * REP + i];
            if (k != Works.NONE && Works.alive(w, k) && w.wkDis[k] == kind) return SAVES;
        }
        return 0;
    }

    /** A feast, if there are 40 days of food: loneliness and stress lift, friendships warm, the young compete. */
    static void feast(World w, String when) {
        if (w.food < (long) w.popCount * RATION * 40 || w.popCount < 10) return;
        w.artFeasts++;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.bed[p]) continue;
            w.mind[p * MIND_N + M_SOCIAL] = 0;
            w.stress[p] -= w.stress[p] / 20;
        }
        evening(w);
        games(w, when);
    }

    static final String[] GAME = {"the foot race", "the wrestling", "the spear throwing", "the shooting"};
    /** One contest: the strongest, fastest or surest of the young adults, with a day's luck. */
    static void games(World w, String when) {
        Rng r = w.artRng;
        int g = r.below(w.known[BOW] ? 4 : 3), best = NOBODY, bestS = -1, n = 0;
        boolean women = r.below(2) == 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.bed[p] || w.preg[p] > 0) continue;
            int y = years(w.age[p]);
            if (y < 14 || y > 45 || (w.sex[p] == SEX_F) != women) continue;
            n++;
            int fb = p * NFN;
            int s = g == 0 ? (w.func[fb + FN_MOBILITY] + w.func[fb + FN_STAMINA]) / 2 : g == 1 ? w.func[fb + FN_WORK]
                    : (w.func[fb + FN_VISION] + w.func[fb + FN_WORK]) / 2;
            s = s * (100 - Math.abs(y - 26)) / 100 + w.konst[p] * 60 + r.below(2500);
            if (!meatbox.play.Play.OFF) s += (meatbox.play.Play.skill(w, p, g >= 2 ? meatbox.play.Play.AIM : meatbox.play.Play.RUN) - 50) * 30;   // learnt in play
            if (s > bestS) { bestS = s; best = p; }
        }
        if (n < 4) return;
        w.artGames++;
        if (w.artWins[best] < 120) w.artWins[best]++;
        if (Society.OFF) return;
        w.prestige[best] = (char) Math.min(HP_MAX, w.prestige[best] + 300);
        Society.note(w, best, "won " + GAME[g] + " at the " + when + " feast");
        if (w.artWins[best] == 5) Society.history(w, Society.H_ART, best, Society.who(w, best) + " won " + GAME[g] + ", a fifth victory at the feasts");
    }

    /** Whole years in d days. */
    static int years(int d) { return meatbox.core.Config.years(d); }

    // =====================================================================================
    //  FOR THE WINDOW AND THE REPORT
    // =====================================================================================
    /** p's gift and the pieces they carry, for their page. */
    public static String person(World w, int p) {
        if (OFF || w.artSer[p] != w.serial[p]) return "";
        int g = w.artGift[p];
        StringBuilder sb = new StringBuilder("ART\n  gift ").append(g).append("/100 (").append(g < 30 ? "tone-deaf" : g < 50 ? "ordinary" : g < 65 ? "a good voice at the fire" : g < 80 ? "gifted" : "extraordinary")
                .append("), skill ").append(w.artSkill[p]).append("/100");
        if (w.artWins[p] > 0) sb.append("; ").append(w.artWins[p]).append(w.artWins[p] == 1 ? " win at the feasts" : " wins at the feasts");
        sb.append('\n');
        for (int i = 0; i < REP; i++) {
            int k = w.artRep[p * REP + i];
            if (k != Works.NONE && Works.alive(w, k)) sb.append(String.format("  knows %3d %%  %s%s%n", w.artKnow[p * REP + i], Works.line(w, k), w.wkMakerSer[k] == w.serial[p] ? " (their own)" : ""));
        }
        return sb.append('\n').toString();
    }

    /** The arts section of the report: counts, then the most performed living works and the oldest. */
    public static String report(World w) {
        if (OFF) return "";
        int live = 0, dis = 0;
        for (int k = 0; k < w.nWorks; k++) if (Works.alive(w, k)) { live++; if (w.wkDis[k] >= 0) dis++; }
        StringBuilder sb = new StringBuilder(String.format("%nARTS%n%d works made here, %d brought, %d lost, %d written down; %d alive now, %d of them tell of a disaster%n",
                w.worksMade, w.worksBrought, w.worksLost, w.worksWritten, live, dis));
        sb.append(String.format("%d evenings by the fire, %d performances, %d feasts, %d contests%n", w.artNights, w.artShows, w.artFeasts, w.artGames));
        boolean[] shown = new boolean[w.nWorks];
        for (int n = 0; n < 8; n++) {
            int best = -1;
            for (int k = 0; k < w.nWorks; k++) if (Works.alive(w, k) && !shown[k] && (best < 0 || rank(w, k) > rank(w, best))) best = k;
            if (best < 0) break;
            shown[best] = true;
            sb.append("  ").append(Works.line(w, best)).append(w.wkHeard[best] > 0 ? ", performed " + w.wkHeard[best] + " times" : "").append('\n');
        }
        return sb.toString();
    }

    /** What is worth listing first: often performed, good, old. */
    static long rank(World w, int k) { return w.wkHeard[k] * 3L + w.wkGood[k] + (w.day - w.wkBorn[k]) / 365; }
}
