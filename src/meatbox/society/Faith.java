package meatbox.society;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.people.Personality;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  FAITH  -  folk religions, prophets, conversion, schism, sacrifice.
 * =============================================================================
 *  A faith is a row in the faith table: what it teaches (doctrines, 0..255),
 *  where it came from (parent faith, founder, day). Everyone holds one faith
 *  (w.faith) with some devotion (w.piety); each band holds one as a whole.
 *
 *    D_ANCESTOR  the dead watch over the living
 *    D_GODS      spirits in everything (animism) .. many gods .. one god
 *    D_AFTERLIFE what waits after death matters more than this life
 *    D_SACRIFICE offerings: food and animals .. at the top, people
 *    D_ZEAL      the faith must be spread
 *    D_EXCL      other faiths are false and their followers dangerous
 *    D_PEACE     killing is forbidden
 *    D_HEAL      rites and herbs to heal the sick
 *
 *  AT THE START every people has its own folk faith ("the old ways"), animist,
 *  honouring the ancestors, healing by ritual [src~ Peoples, Duda & Marlowe 2016:
 *  animism and afterlife belief are near-universal among foragers; moralising
 *  high gods are rare before large societies].
 *
 *  PROPHETS: in hard times (Society.crisis: deaths, hunger, war) someone may
 *  have a revelation. Visions come most to those whose minds already see what
 *  is not there (PSY_REALITY, from the psychiatric model), to intuitive
 *  personalities and to respected people. The new teaching answers the crisis:
 *  plague -> healing and purity; famine -> sacrifice; defeat -> zeal and
 *  exclusivity, or the reverse, peace. Most new faiths die with their prophet.
 *  [src~ Wallace 1956, revitalization movements follow crises]
 *
 *  CONVERSION spreads along friendships: a devout friend of another faith, in
 *  hard times, wins over the less devout. Children take their parents' faith.
 *  Bands convert as a whole through contact with zealous neighbours, or by force
 *  under a zealous overlord (War).
 *
 *  BIGGER SOCIETIES, BIGGER GODS: as bands grow and rank appears, faiths move
 *  toward moralising high gods [src~ Norenzayan 2013; Whitehouse et al. 2019 Seshat].
 *
 *  SACRIFICE: where a faith's D_SACRIFICE is very high and times are hard, the
 *  band kills a captive or slave (failing those, someone without standing) as
 *  an offering [src~ Watts et al. 2016: human sacrifice in 43 % of Austronesian
 *  societies, used to keep social control].
 */
public final class Faith {
    private Faith() {}

    public static final int D_ANCESTOR = 0, D_GODS = 1, D_AFTERLIFE = 2, D_SACRIFICE = 3, D_ZEAL = 4,
            D_EXCL = 5, D_PEACE = 6, D_HEAL = 7, ND = 8;
    public static final String[] D_NAME = {"ancestors", "gods", "afterlife", "sacrifice", "zeal", "exclusivity", "peace", "healing"};
    public static final int MAX_FAITH = 256;
    static final int[] FOLK = {170, 30, 120, 70, 20, 30, 110, 150};   // [src~] forager folk religion
    static final long PROPHET_P = 4;                // [tune] per 1,000,000 adults a month, in good times
    static final int CRISIS_MULT = 25;              // [tune] up to x25 in the worst times

    /** Faith f's stance on doctrine d (0..255). */
    public static int doc(World w, int f, int d) { return w.faithDoc[f * ND + d] & 0xFF; }
    /** Sets faith f's stance on doctrine d, kept in 0..255. */
    static void setDoc(World w, int f, int d, int v) { w.faithDoc[f * ND + d] = (byte) Math.max(0, Math.min(255, v)); }

    // =====================================================================================
    //  START
    // =====================================================================================
    static void start(World w) {
        w.nFaith = 0;
        int ours = folk(w, w.usEth);
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) { w.faith[p] = (char) ours; w.piety[p] = (byte) (40 + w.socRng.below(40)); }
        for (int b = 0; b < NEIGHBOURS; b++)
            w.bandFaith[b] = (char) (w.bandEth[b] == w.usEth ? ours : folk(w, w.bandEth[b]));
    }

    /** A people's own folk faith. */
    static int folk(World w, int eth) {
        int f = w.nFaith++;
        Rng r = w.socRng;
        for (int d = 0; d < ND; d++) setDoc(w, f, d, FOLK[d] + r.below(41) - 20);
        w.faithParent[f] = -1;
        w.faithBorn[f] = 0;
        w.faithFounder[f] = "";
        w.faithEth[f] = (short) eth;
        w.faithName[f] = "the old ways of " + Culture.peopleName(w, eth);
        return f;
    }

    /** Faith f's name. */
    public static String name(World w, int f) { return w.faithName[f]; }

    // =====================================================================================
    //  BIRTH
    // =====================================================================================
    static void born(World w, int c, int m, int f) {
        int src = m;
        if (f >= 0 && f != NOBODY && w.alive[f] && Culture.us(w, Culture.C_PATRI) > 160) src = f;
        w.faith[c] = w.faith[src];
        w.piety[c] = (byte) Math.max(10, w.piety[src] / 2);
    }

    // =====================================================================================
    //  MONTHLY: prophets, conversion, sacrifice
    // =====================================================================================
    static void monthly(World w) {
        prophets(w);
        convert(w);
        sacrifice(w);
    }

    /** Monthly: a free adult may become a prophet; visions (from psychosis) and a crisis make it likelier. */
    static void prophets(World w) {
        if (w.nFaith >= MAX_FAITH) return;
        Rng r = w.socRng;
        long mult = 1 + (long) w.crisis * CRISIS_MULT / 10000;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || years(w.age[p]) < 18 || w.station[p] != Society.ST_FREE) continue;
            long chance = PROPHET_P * mult;
            int vis = w.psy[p * NPSY + PSY_REALITY];
            if (vis > 2000) chance *= 1 + vis / 1000;                   // voices and visions
            if (!Personality.OFF && Personality.eff(w, p, Personality.AX_N) > 170) chance *= 2;
            if (w.prestige[p] > 5000) chance *= 2;
            chance = chance * (40 + w.piety[p]) / 80;
            if (r.below(1_000_000) >= chance) continue;
            reveal(w, p, vis > 2000);
            return;                                                     // one a month at most
        }
    }

    /**
     * p founds a new faith: its doctrines drift from p's old one and answer the times (war, deaths, hunger).
     */
    static void reveal(World w, int p, boolean visions) {
        Rng r = w.socRng;
        int old = w.faith[p], f = w.nFaith++;
        for (int d = 0; d < ND; d++) setDoc(w, f, d, doc(w, old, d) + r.below(61) - 30);
        // the message answers the times
        int deaths = 0;
        for (int x : w.monthDeaths) deaths += x;
        if (w.usLoss > 0 || w.lastDefeat > w.day - 730) {
            if (r.below(3) == 0) { setDoc(w, f, D_PEACE, doc(w, f, D_PEACE) + 80); setDoc(w, f, D_ZEAL, doc(w, f, D_ZEAL) + 30); }
            else { setDoc(w, f, D_ZEAL, doc(w, f, D_ZEAL) + 70); setDoc(w, f, D_EXCL, doc(w, f, D_EXCL) + 70); setDoc(w, f, D_PEACE, doc(w, f, D_PEACE) - 60); }
        } else if (w.foodQ < 60000) {
            setDoc(w, f, D_SACRIFICE, doc(w, f, D_SACRIFICE) + 70);
            setDoc(w, f, D_GODS, doc(w, f, D_GODS) + 40);
        } else if (deaths > w.popCount / 20) {
            setDoc(w, f, D_HEAL, doc(w, f, D_HEAL) + 60);
            setDoc(w, f, D_AFTERLIFE, doc(w, f, D_AFTERLIFE) + 50);
        }
        if (w.popCount > 150 || Culture.us(w, Culture.C_HIER) > 150) setDoc(w, f, D_GODS, doc(w, f, D_GODS) + 50);   // big societies, big gods
        w.faithParent[f] = (short) old;
        w.faithBorn[f] = w.day;
        w.faithFounder[f] = Society.who(w, p);
        w.faithEth[f] = (short) w.usEth;
        w.faithName[f] = "the way of " + meatbox.people.Names.given(w, p);
        w.faith[p] = (char) f;
        w.piety[p] = 127;
        w.prophetOf[p] = (char) f;
        w.prophetSer[p] = w.serial[p];
        w.prophets++;
        Society.note(w, p, (visions ? "heard the spirits speak" : "had a revelation") + " and began to preach " + w.faithName[f]
                + " (" + teaching(w, f) + ")");
        w.faithFollowers[f] = 1;
    }

    /** What a faith teaches, in a few words. */
    public static String teaching(World w, int f) {
        StringBuilder sb = new StringBuilder();
        int g = doc(w, f, D_GODS);
        sb.append(g < 90 ? "spirits in all things" : g < 190 ? "many gods" : "one god above all");
        if (doc(w, f, D_ANCESTOR) > 170) sb.append(", the ancestors watch");
        if (doc(w, f, D_AFTERLIFE) > 180) sb.append(", judgement after death");
        int s = doc(w, f, D_SACRIFICE);
        if (s > 215) sb.append(", human sacrifice"); else if (s > 160) sb.append(", blood offerings");
        if (doc(w, f, D_ZEAL) > 170) sb.append(", must be spread");
        if (doc(w, f, D_EXCL) > 170) sb.append(", other faiths are false");
        if (doc(w, f, D_PEACE) > 190) sb.append(", killing forbidden");
        if (doc(w, f, D_HEAL) > 190) sb.append(", healing rites");
        return sb.toString();
    }

    /**
     * Monthly: people may convert, pulled by how many hold a faith, the leader's faith, crisis and their ties.
     */
    static void convert(World w) {
        Rng r = w.socRng;
        int crisis = w.crisis;
        int[] n = new int[MAX_FAITH];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) n[w.faith[p]]++;
        int leadF = Status.leader(w) == NOBODY ? -1 : w.faith[Status.leader(w)];
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 12 * 365) continue;
            int base = p * Ties.N, best = NOBODY, bestV = 0;
            for (int k = 0; k < Ties.N; k++) {
                int who = w.tieWho[base + k];
                if (who == NOBODY || !w.alive[who] || w.serial[who] != w.tieSer[base + k] || w.faith[who] == w.faith[p]) continue;
                int v = w.tieVal[base + k] * w.piety[who];
                if (v > bestV) { bestV = v; best = who; }
            }
            if (best == NOBODY) continue;
            int f = w.faith[best];
            long chance = (long) bestV * (60 + doc(w, f, D_ZEAL)) / 300;    // up to ~16000 x ...
            chance = chance * (3000 + crisis) / 10000;
            chance = chance * (140 - w.piety[p]) / 140;
            if (f == leadF) chance = chance * 3 / 2;                    // the leader's faith has pull
            if (doc(w, w.faith[p], D_EXCL) > 180) chance /= 2;          // a jealous faith holds its own
            if (r.below(400_000) >= chance) continue;
            int was = w.faith[p];
            n[was]--; n[f]++;
            w.faith[p] = (char) f;
            w.piety[p] = (byte) Math.min(127, 30 + w.piety[best] / 3);
            w.conversions++;
            Society.note(w, p, "came to " + w.faithName[f] + " through " + Society.who(w, best) + ", leaving " + w.faithName[was]);
            if (n[f] == 10 && w.faithBorn[f] > 0)
                Society.history(w, Society.H_FAITH, -1, w.faithName[f] + ", first preached by " + w.faithFounder[f]
                        + ", now has ten followers among us (" + teaching(w, f) + ")");
            int total = 0; for (int q = 0; q < MAX_FAITH; q++) total += n[q];
            if (n[f] * 2 > total && n[f] - 1 <= total / 2 && w.faithMajor != f) {
                w.faithMajor = f;
                Society.history(w, Society.H_FAITH, -1, "most of us now follow " + w.faithName[f]);
            }
        }
        for (int f = 0; f < w.nFaith; f++) w.faithFollowers[f] = n[f];
    }

    /** In hard times a faith that demands blood takes a life. */
    static void sacrifice(World w) {
        int f = w.faithMajor;
        if (f < 0 || doc(w, f, D_SACRIFICE) < 215 || w.crisis < 2500) return;
        Rng r = w.socRng;
        if (r.below(100) >= 25) return;
        int victim = NOBODY, low = Integer.MAX_VALUE;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int score = w.prestige[p] + (w.station[p] == Society.ST_FREE ? 20000 : 0) + (w.faith[p] == f ? 5000 : 0) + r.below(500);
            if (Status.leader(w) != NOBODY && Kin.r(w, p, Status.leader(w)) >= Kin.HALF) continue;
            if (score < low) { low = score; victim = p; }
        }
        if (victim == NOBODY || (w.station[victim] == Society.ST_FREE && doc(w, f, D_SACRIFICE) < 240)) return;
        String what = w.station[victim] != Society.ST_FREE ? Society.STATION[w.station[victim]] : years(w.age[victim]) < 15 ? "child" : "member of the band";
        Conflict.slay(w, victim, NOBODY, -1, meatbox.illness.CatalogueGbd.STAB.id);
        w.sacrifices++;
        Society.history(w, Society.H_ATROCITY, victim, "in the hard times the band offered " + Society.who(w, victim)
                + ", a " + what + " aged " + years(w.age[victim]) + ", as a sacrifice under " + w.faithName[f]);
    }

    // =====================================================================================
    //  YEARLY: piety, faiths die out, bands' faiths
    // =====================================================================================
    static void yearly(World w) {
        Rng r = w.socRng;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int pi = w.piety[p];
            int target = 20 + Culture.of(w, p, Culture.C_RITUAL) / 4 + w.crisis / 200 + years(w.age[p]) / 3;
            pi += Integer.signum(target - pi) * Math.min(Math.abs(target - pi), 6);
            w.piety[p] = (byte) Math.max(0, Math.min(127, pi));
        }
        // the ritual custom of the band follows its faith a little
        if (w.faithMajor >= 0) {
            int pull = doc(w, w.faithMajor, D_PEACE) > 190 ? -1 : doc(w, w.faithMajor, D_ZEAL) > 180 ? 1 : 0;
            if (pull != 0) for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.faith[p] == w.faithMajor) Culture.shift(w, p, Culture.C_VIOL, pull);
        }
        // a prophet's faith with no followers left dies quietly
        for (int f = 0; f < w.nFaith; f++) {
            if (w.faithFollowers[f] == 0 && w.faithBorn[f] > 0 && w.faithEnded[f] == 0 && !heldByBand(w, f)) {
                w.faithEnded[f] = w.day;
                if (w.faithPeak[f] >= 10) Society.history(w, Society.H_FAITH, -1, w.faithName[f] + " has no followers left");
            }
            w.faithPeak[f] = Math.max(w.faithPeak[f], w.faithFollowers[f]);
        }
        Bands.faiths(w, r);
    }

    /** Is faith f the faith of any living band? */
    static boolean heldByBand(World w, int f) {
        for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b] && w.bandFaith[b] == f) return true;
        return false;
    }

    /** Extra standing for a prophet or the devout. */
    static int standing(World w, int p) {
        int s = w.piety[p] * Culture.of(w, p, Culture.C_RITUAL) / 40;
        if (w.prophetOf[p] != NOBODY && w.prophetSer[p] == w.serial[p]) s += 1500;
        return s;
    }

    /** How much a's faith counts against b's, by how jealous a's faith is. */
    static int otherness(World w, int a, int b) {
        return doc(w, w.faith[a], D_EXCL) * 4 + w.piety[a] * 4;
    }

    /** Hostility between two faiths, 0..10000. */
    public static int hostility(World w, int f, int g) {
        if (f == g) return 0;
        int ex = Math.max(doc(w, f, D_EXCL), doc(w, g, D_EXCL));
        boolean kin = w.faithParent[f] == g || w.faithParent[g] == f;
        return ex * 30 + (kin ? 1500 : 500);                     // a heresy is hated more than a stranger's faith
    }

    /** Whole years in ageDays days. */
    static int years(int ageDays) { return meatbox.core.Config.years(ageDays); }
}
