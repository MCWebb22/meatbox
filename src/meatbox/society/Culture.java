package meatbox.society;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  CULTURE  -  what people hold to be right, how it passes on, and how peoples form.
 * =============================================================================
 *  Each person carries N traits, 0..255 with 128 = middling (w.cult). Each
 *  neighbouring band carries the same traits as a whole (w.bandCult).
 *
 *    C_SHARE   share food with everyone .. keep it in the household
 *    C_HIER    everyone equal .. defer to the headman / chief / king
 *    C_VIOL    violence shameful .. honour, revenge is a duty
 *    C_MERCY   enemies' women, children and captives may be killed .. are spared
 *    C_XENO    strangers are welcome .. strangers are dangerous
 *    C_POLYG   one spouse only .. a big man may take several wives
 *    C_COUSIN  cousins may not marry .. cousin marriage preferred
 *    C_PATRI   the husband moves to the wife's people .. the wife moves to his
 *    C_RITUAL  little ritual .. ritual rules daily life
 *    C_MARK0-2 dress, speech, art: no meaning, they only drift. Peoples tell
 *              each other apart by these (and by looks, see Bridge).
 *
 *  HOW IT PASSES ON  [src~ Cavalli-Sforza & Feldman 1981; Henrich 2016]
 *    - children: the parents' mean, pulled toward the band's mean (conformity)
 *      and toward the most respected person's (prestige bias), plus copying error.
 *    - adults, yearly: drift toward their friends; small copying error.
 *    - incomers bring their band's culture.
 *  WHAT PUSHES IT
 *    - being raided or losing kin to strangers: more violence, more suspicion
 *      of strangers [src~ Bauer et al. 2016: war exposure raises in-group bias]
 *    - famine: more sharing [src~ Cashdan 1985: sharing as insurance]
 *    - a faith's teaching (Faith), a leader's example (Status)
 *
 *  PEOPLES (ethnic groups)
 *  Every group (us and each band) belongs to one people. A people's centre is the
 *  mean culture of its groups. When a group drifts far enough from that centre
 *  (mostly the meaningless markers, the way dialects become languages), it
 *  becomes a people of its own. With little contact this takes many centuries.
 */
public final class Culture {
    private Culture() {}

    public static final int C_SHARE = 0, C_HIER = 1, C_VIOL = 2, C_MERCY = 3, C_XENO = 4, C_POLYG = 5,
            C_COUSIN = 6, C_PATRI = 7, C_RITUAL = 8, C_MARK0 = 9, C_MARK1 = 10, C_MARK2 = 11, N = 12;
    public static final String[] NAME = {"sharing", "hierarchy", "honour and revenge", "mercy to enemies",
            "suspicion of strangers", "polygyny", "cousin marriage", "wife joins husband", "ritual", "dress", "speech", "art"};
    public static final String[] LOW = {"keep food in the household", "everyone is equal", "violence is shameful",
            "enemies' women and children may be killed", "strangers are welcome", "one spouse only", "cousins may not marry",
            "husband joins wife's people", "little ritual", "", "", ""};
    public static final String[] HIGH = {"share food with all", "defer to the chief", "revenge is a duty",
            "enemies' women and children are spared", "strangers are dangerous", "a big man may take several wives",
            "cousin marriage is good", "wife joins husband's people", "ritual rules daily life", "", "", ""};

    /** A typical small forager band [src~ Marlowe 2010: egalitarian, sharing, mild polygyny allowed]. */
    static final int[] FORAGER = {200, 60, 120, 140, 110, 110, 120, 140, 120, 128, 128, 128};
    static final int SD_START = 14;          // [tune] spread between founding groups
    static final int COPY_ERR = 4;           // [tune] copying error per child, per trait
    static final int CONFORM_PCT = 30;       // [src~] share of the way a child moves toward the band's mean
    static final int PRESTIGE_PCT = 10;      // [src~] and toward the leader's
    static final int FRIEND_PCT = 8;         // [tune] yearly pull toward friends
    static final int MARK_DRIFT = 2;         // [tune] yearly random step of a band's markers (x 1/sqrt(pop/50))
    public static final int ETH_SPLIT = 45;  // [tune] distance from its people's centre at which a group is a new people
    public static final int MAX_ETH = 128;

    /** Person p's value of custom t (0..255). */
    public static int of(World w, int p, int t) { return w.cult[p * N + t] & 0xFF; }
    /** Band b's value of custom t. */
    public static int band(World w, int b, int t) { return w.bandCult[b * N + t] & 0xFF; }
    /** Our band's value of custom t (the mean of its adults). */
    public static int us(World w, int t) { return w.usCult[t]; }
    /** The group's trait: g = -1 us, else band g. */
    public static int group(World w, int g, int t) { return g < 0 ? us(w, t) : band(w, g, t); }

    /** Clamps v to 0..255. */
    static int clamp(int v) { return v < 0 ? 0 : v > 255 ? 255 : v; }
    static int gauss(meatbox.core.Rng r, int sd) {   // rough normal: sum of 4 uniforms
        int s = 0;
        for (int k = 0; k < 4; k++) s += r.below(2 * sd + 1) - sd;
        return s / 2;
    }

    /** Nudge one person's trait. */
    public static void shift(World w, int p, int t, int d) { w.cult[p * N + t] = (byte) clamp(of(w, p, t) + d); }
    /** Nudges band b's custom t by d. */
    public static void shiftBand(World w, int b, int t, int d) { w.bandCult[b * N + t] = (byte) clamp(band(w, b, t) + d); }

    // =====================================================================================
    //  START
    // =====================================================================================
    public static void start(World w) {
        var r = w.socRng;
        int[] ours = new int[N];
        for (int t = 0; t < N; t++) ours[t] = clamp(FORAGER[t] + gauss(r, SD_START));
        System.arraycopy(ours, 0, w.usCultBase, 0, N);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            for (int t = 0; t < N; t++) w.cult[p * N + t] = (byte) clamp(ours[t] + gauss(r, COPY_ERR * 2));
        }
        for (int b = 0; b < NEIGHBOURS; b++) {
            // the first band shares our naming family: a close cousin people; the others are further off
            int sd = b == 0 ? SD_START / 2 : SD_START;
            for (int t = 0; t < N; t++)
                w.bandCult[b * N + t] = (byte) clamp((b == 0 ? ours[t] : FORAGER[t]) + gauss(r, sd) + (t >= C_MARK0 && b > 0 ? gauss(r, 40) : 0));
        }
        means(w);
        // peoples: us, and each band its own unless it is close to us
        w.nEth = 0;
        w.usEth = newPeople(w, -1, -1, 0);
        for (int b = 0; b < NEIGHBOURS; b++)
            w.bandEth[b] = (char) (distance(w, b, -1) < ETH_SPLIT / 2 ? w.usEth : newPeople(w, b, -1, 0));
    }

    // =====================================================================================
    //  BIRTH, NEWCOMERS
    // =====================================================================================
    public static void born(World w, int c, int m, int f) {
        var r = w.socRng;
        int lead = Status.leader(w);
        for (int t = 0; t < N; t++) {
            int v = m != NOBODY ? of(w, m, t) : us(w, t);
            if (f >= 0 && f != NOBODY) v = (v + of(w, f, t)) / 2;
            v += (us(w, t) - v) * CONFORM_PCT / 100;
            if (lead != NOBODY) v += (of(w, lead, t) - v) * PRESTIGE_PCT / 100;
            w.cult[c * N + t] = (byte) clamp(v + gauss(r, COPY_ERR));
        }
    }

    /** Someone from band b joins us: they bring b's ways. */
    public static void fromBand(World w, int p, int b) {
        for (int t = 0; t < N; t++) w.cult[p * N + t] = (byte) clamp(band(w, b, t) + gauss(w.socRng, COPY_ERR * 2));
    }

    // =====================================================================================
    //  MEANS AND DISTANCES
    // =====================================================================================
    /** Our band's mean culture (w.usCult). */
    public static void means(World w) {
        long[] s = new long[N];
        int n = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 15 * 365) continue;
            for (int t = 0; t < N; t++) s[t] += w.cult[p * N + t] & 0xFF;
            n++;
        }
        if (n == 0) return;
        for (int t = 0; t < N; t++) w.usCult[t] = (int) (s[t] / n);
    }

    /** How different two groups' ways are (g = -1 us): markers count fully, values half. */
    public static int distance(World w, int g, int h) {
        int d = 0;
        for (int t = 0; t < N; t++) {
            int x = Math.abs(group(w, g, t) - group(w, h, t));
            d += t >= C_MARK0 ? x : x / 4;
        }
        return d;
    }

    // =====================================================================================
    //  YEARLY: adults drift, bands drift, peoples split
    // =====================================================================================
    public static void yearly(World w) {
        var r = w.socRng;
        int lead = Status.leader(w);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 12 * 365) continue;
            int base = p * Ties.N;
            for (int t = 0; t < N; t++) {
                long sum = 0; int wsum = 0;
                for (int k = 0; k < Ties.N; k++) {
                    int who = w.tieWho[base + k], v = w.tieVal[base + k];
                    if (who == NOBODY || v <= 20 || !w.alive[who] || w.serial[who] != w.tieSer[base + k]) continue;
                    sum += (long) v * of(w, who, t);
                    wsum += v;
                }
                int cur = of(w, p, t), nv = cur;
                if (wsum > 0) nv += (int) ((sum / wsum - cur) * FRIEND_PCT / 100);
                if (lead != NOBODY && lead != p) nv += (of(w, lead, t) - cur) * 3 / 100;
                if (r.below(4) == 0) nv += r.below(3) - 1;
                w.cult[p * N + t] = (byte) clamp(nv);
            }
        }
        // in peace, war-hardened customs slowly relax back toward their old ways [src~ Bauer 2016: effects fade over years]
        boolean war = w.usLoss > 0;
        for (int b = 0; b < w.nBands && !war; b++) if (w.bandWarSince[b] != 0) war = true;
        if (!war) for (int p = 0; p < w.popHi; p++) if (w.alive[p]) {
            if (of(w, p, C_VIOL) > w.usCultBase[C_VIOL]) shift(w, p, C_VIOL, -1);
            if (of(w, p, C_XENO) > w.usCultBase[C_XENO]) shift(w, p, C_XENO, -1);
            if (of(w, p, C_MERCY) < w.usCultBase[C_MERCY]) shift(w, p, C_MERCY, 1);
        }
        // fashions and speech: now and then a new way of dressing or saying things catches on in the whole band
        int ustep = Math.max(1, (int) (MARK_DRIFT * Math.sqrt(50.0 / Math.max(10, w.popCount)) + 0.5));
        for (int t = C_MARK0; t <= C_MARK2; t++) {
            int d = r.below(2 * ustep + 1) - ustep;
            if (d != 0) for (int p = 0; p < w.popHi; p++) if (w.alive[p]) shift(w, p, t, d);
        }
        pressures(w);
        means(w);
        // bands: markers wander (faster when small), values drift slightly toward friendly neighbours
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int pop = Math.max(10, w.bandPop[b]);
            int step = Math.max(1, (int) (MARK_DRIFT * Math.sqrt(50.0 / pop) + 0.5));
            for (int t = C_MARK0; t <= C_MARK2; t++) shiftBand(w, b, t, r.below(2 * step + 1) - step);
            for (int t = 0; t < C_MARK0; t++) if (r.below(3) == 0) shiftBand(w, b, t, r.below(3) - 1);
            // contact blends: friendly neighbours within reach pull each other's ways together
            int closest = -2, best = 0;
            for (int c = -1; c < w.nBands; c++) {
                if (c == b || (c >= 0 && !w.bandAlive[c])) continue;
                int att = c < 0 ? w.bandAtt[b] : w.bandRel[b * MAX_BANDS + c];
                int score = att / 10 - Bands.distKm(w, b, c) * 3;
                if (att > 4000 && score > best) { best = score; closest = c; }
            }
            if (closest > -2) for (int t = 0; t < N; t++) {
                int d = group(w, closest, t) - band(w, b, t);
                if (d != 0 && (t < C_MARK0 || r.below(2) == 0)) shiftBand(w, b, t, Integer.signum(d));
            }
        }
        peoples(w);
    }

    // =====================================================================================
    //  WHAT PUSHES CUSTOMS: how people live
    // =====================================================================================
    /**
     * Ways of life pull customs [src~ Johnson & Earle 2000; Boehm 1999; Mattison et al. 2016 on
     * the origins of inequality; Murdock's Ethnographic Atlas correlations]:
     *   - stored surplus and farming: less sharing beyond the household, more rank,
     *     more polygyny (some men become rich), wives move to husbands (land and herds pass in the male line)
     *   - a big group: more rank (someone must decide)
     *   - war: more rank (war leaders), more revenge custom
     * Each year every person's value moves one step toward what their band's way of life favours.
     */
    static void pressures(World w) {
        int fx = Math.max(100, w.fx[meatbox.tech.Techs.FX_FORAGE]);
        boolean war = w.usLoss > 0;
        for (int b = 0; b < w.nBands && !war; b++) if (w.bandWarSince[b] != 0) war = true;
        int[] target = targets(fx, w.popCount, war, w.usOver >= 0 || w.usRealm != null);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 12 * 365) continue;
            for (int t = 0; t < C_MARK0; t++) {
                int tg = target[t];
                if (tg < 0) continue;
                int v = of(w, p, t);
                if (v != tg && w.socRng.below(2) == 0) shift(w, p, t, Integer.signum(tg - v));
            }
        }
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int[] tb = targets(fx, w.bandPop[b], w.bandWarSince[b] != 0 || w.bandLoss[b] > 0, w.bandOver[b] != -1 || w.bandRealm[b] != null);
            for (int t = 0; t < C_MARK0; t++) {
                if (tb[t] < 0) continue;
                int v = band(w, b, t);
                if (v != tb[t] && w.socRng.below(2) == 0) shiftBand(w, b, t, Integer.signum(tb[t] - v));
            }
        }
    }

    /** A world that begins in a farming age: its people have lived that way for generations, so their customs fit it. */
    public static void settle(World w) {
        if (Society.OFF || !meatbox.land.Farming.farms(w)) return;
        int fx = Math.max(100, w.fx[meatbox.tech.Techs.FX_FORAGE]);
        int[] to = targets(fx, w.popCount, false, false);
        for (int t = 0; t < C_MARK0; t++) {
            if (to[t] < 0) continue;
            int d = to[t] - us(w, t);
            for (int p = 0; p < w.popHi; p++) if (w.alive[p]) shift(w, p, t, d);
        }
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int[] tb = targets(fx, w.bandPop[b], false, false);
            for (int t = 0; t < C_MARK0; t++) if (tb[t] >= 0) shiftBand(w, b, t, tb[t] - FORAGER[t]);   // keeps how bands differ
        }
        means(w);
    }

    /** What a way of life pulls each custom toward (-1 = no pull). */
    static int[] targets(int fx, int pop, boolean war, boolean realm) {
        int[] t = new int[N];
        java.util.Arrays.fill(t, -1);
        int farm = Math.min(250, fx - 100);                 // 0 foraging .. 250+ intensive farming
        t[C_HIER] = Math.min(240, 50 + farm / 2 + Math.max(0, pop - 100) / 10 + (war ? 25 : 0) + (realm ? 30 : 0));
        t[C_SHARE] = Math.max(40, 200 - farm / 2);
        t[C_POLYG] = Math.min(220, 100 + farm / 4 + (war ? 10 : 0));
        t[C_PATRI] = Math.min(230, 130 + farm / 4 + (war ? 15 : 0));
        return t;
    }

    /** Re-centre each people and split off any group that has drifted far enough. */
    static void peoples(World w) {
        int[] sum = new int[MAX_ETH * N];
        int[] cnt = new int[MAX_ETH], groups = new int[MAX_ETH];
        for (int g = -1; g < w.nBands; g++) {
            if (g >= 0 && !w.bandAlive[g]) continue;
            int e = g < 0 ? w.usEth : w.bandEth[g];
            int pop = g < 0 ? w.popCount : w.bandPop[g];
            if (pop <= 0) continue;
            int wgt = Math.max(1, (int) Math.sqrt(pop));
            for (int t = 0; t < N; t++) sum[e * N + t] += group(w, g, t) * wgt;
            cnt[e] += wgt;
            groups[e]++;
        }
        for (int e = 0; e < w.nEth; e++) if (cnt[e] > 0)
            for (int t = 0; t < N; t++) w.ethCult[e * N + t] = (byte) (sum[e * N + t] / cnt[e]);
        for (int g = -1; g < w.nBands; g++) {
            if (g >= 0 && !w.bandAlive[g]) continue;
            int e = g < 0 ? w.usEth : w.bandEth[g];
            if (groups[e] <= 1) continue;                                   // alone in its people already
            int d = 0;
            for (int t = 0; t < N; t++) {
                int x = Math.abs(group(w, g, t) - (w.ethCult[e * N + t] & 0xFF));
                d += t >= C_MARK0 ? x : x / 4;
            }
            if (d < ETH_SPLIT || w.nEth >= MAX_ETH) continue;
            int ne = newPeople(w, g, e, w.day);
            groups[e]--;
            if (g < 0) w.usEth = ne; else w.bandEth[g] = (char) ne;
            Society.history(w, Society.H_PEOPLE, -1, (g < 0 ? "we" : Bands.name(w, g)) + " now speak and dress so differently from the rest of "
                    + peopleName(w, e) + " that we are a people of our own: " + peopleName(w, ne));
        }
    }

    /**
     * Group g becomes a new people (ethnic group) branching from `parent`: its customs, naming family and
     * language are copied from g. Returns the new people's index.
     */
    static int newPeople(World w, int g, int parent, int day) {
        int e = w.nEth++;
        for (int t = 0; t < N; t++) w.ethCult[e * N + t] = (byte) group(w, g, t);
        w.ethParent[e] = (short) parent;
        w.ethBorn[e] = day;
        w.ethFam[e] = g < 0 ? (byte) w.tribeFam : w.bandFam[g];
        w.ethName[e] = (char) w.socRng.next32();
        w.ethLang[e] = (short) (g < 0 ? w.usLang : w.bandLang[g]);
        return e;
    }

    /** "the Ketilsfolk": a people named after a founding figure in their own tradition. */
    public static String peopleName(World w, int e) {
        if (meatbox.lang.Speech.ON && !w.langs.isEmpty()) return "the " + w.langs.get(w.ethLang[e]).ethnonym(w.ethName[e]);
        return "the " + Society.nameIn(w, w.ethFam[e] & 0xFF, w.ethName[e], false) + " people";
    }

    /** The trait in words: "revenge is a duty (190)". */
    public static String describe(int t, int v) {
        if (t >= C_MARK0) return NAME[t] + " " + v;
        return (v >= 160 ? HIGH[t] : v <= 96 ? LOW[t] : "middling on " + NAME[t]);
    }
}
