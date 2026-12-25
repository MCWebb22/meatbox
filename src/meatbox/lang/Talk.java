package meatbox.lang;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  TALK  -  who can understand whom, and what that changes.
 * =============================================================================
 *  Speech (the made-up languages) used to be names only. Here it starts to
 *  matter, the way it did for real foragers and early farmers:
 *
 *  1. INTELLIGIBILITY between two languages, 0..100, from the share of basic
 *     words that are still cognate and sound alike (Language.shared): a dialect
 *     (80 %+ of words) is understood well, close kin (55-80 %) partly, anything
 *     else not at all; a different word order costs a little more [src~
 *     Gooskens 2007 on Scandinavian and Dutch-German: lexical distance is the
 *     best predictor of mutual intelligibility].
 *  2. MOTHER TONGUE AND SECOND LANGUAGE for every person (w.tongue, w.tongue2,
 *     w.fluent2), set the same way whatever naming mode is used. Our children
 *     speak ours; a child of an incomer mother also speaks hers, well if she
 *     speaks ours badly [src~ De Houwer 2007: the mother's language use
 *     decides whether the heritage language is passed on]. Incomers learn ours,
 *     children fast and fully, adults slowly and never quite natively [src~
 *     Johnson & Newport 1989; Hartshorne et al. 2018: the critical period ends
 *     around 17]. A heritage language with no native speaker left fades: by the
 *     third generation it is usually gone [src~ Fishman 1966; Alba et al. 2002].
 *  3. GO-BETWEENS: our people who speak a band's language and ours well. With
 *     even one, talking with that band works almost as well as with kin.
 *  4. MARRIAGE: spouses from bands we cannot talk to are rarer. Most forager
 *     marriages stay inside one language group, though some peoples marry
 *     across on purpose [src~ Jackson 1983 on Vaupés linguistic exogamy is the
 *     exception; Marlowe 2010, Hadza; Hill et al. 2011].
 *  5. TRADE: a party that cannot bargain (silent trade, signs) carries home
 *     less [src~ Herodotus 4.196 and Grierson 1903 on silent trade].
 *     Go-betweens who make a deal gain standing.
 *  6. TRUST AND FOREIGNNESS: groups that do not understand each other feel
 *     more foreign (War.feel), which feeds raids, wars and how mercilessly a
 *     camp is overrun [src~ Kinzler et al. 2007: even infants prefer speakers
 *     of their own language; Pinker 2011 on "barbarians"]. People who share no
 *     tongue rarely become friends or choose each other as spouses.
 *  7. FAITH travels with a shared tongue: missionaries need words.
 *  8. LOANWORDS: steady contact (marriages, trade, newcomers living with us)
 *     makes one language take words from the other, words for new things and
 *     power first; a loan is cognate with its source, so contact pulls
 *     languages a little closer [src~ Haspelmath & Tadmor 2009; Thomason &
 *     Kaufman 1988].
 *  9. LANGUAGE SHIFT: a small band long paying tribute to a bigger group gives
 *     up its own tongue for its overlord's, keeping some of its old words
 *     [src~ Thomason & Kaufman 1988 on substrate; Nettle & Romaine 2000].
 *
 *  Everything here is hashes and counts, never the world's random numbers:
 *  the society code draws as before, only with weights that now depend on speech.
 *  -Dmeatbox.lang=off makes everyone understand everyone (and stops loans and
 *  shifts), to compare.
 */
public final class Talk {
    private Talk() {}

    public static final boolean ON = !"off".equals(System.getProperty("meatbox.lang"));

    static final int DIALECT = 80;           // intelligibility from which nobody needs a second language (a dialect)
    static final int RATE_CHILD = 35, RATE_YOUTH = 22, RATE_TEEN = 14, RATE_ADULT = 7;   // fluency points a year, learning ours
    static final int ADULT_CAP = 88;         // learned after childhood: never quite native
    static final int GO_BETWEEN = 65;        // fluency (x intelligibility) in both tongues to be a go-between
    static final int LOAN_PCT_MAX = 30;      // [tune] most % a year that contact brings loanwords
    static final int SHIFT_PER_1000 = 25;    // [tune] chance a year (per 1,000) a small tributary band shifts tongue

    // =====================================================================================
    //  1. INTELLIGIBILITY
    // =====================================================================================
    /** How well speakers of language a understand language b, 0..100 (ids into w.langs). */
    public static int intel(World w, int a, int b) {
        if (!ON || a == b) return 100;
        if (a < 0 || b < 0 || a >= w.langs.size() || b >= w.langs.size()) return 0;
        long key = ((long) Math.min(a, b) << 32) | Math.max(a, b);
        Integer v = w.intelCache.get(key);
        if (v != null) return v;
        Language la = w.langs.get(a), lb = w.langs.get(b);
        int sh = la.common(lb) == null && la.loanCount() + lb.loanCount() == 0 ? 0 : la.shared(lb);
        int i = Math.max(0, Math.min(100, (sh - 45) * 100 / 45));
        if (la.order != lb.order) i = Math.max(0, i - 10);
        w.intelCache.put(key, i);
        return i;
    }

    /** Between two groups' speech (-1 us, else a band). */
    public static int groups(World w, int g, int h) { return intel(w, lang(w, g), lang(w, h)); }

    /** The language group g speaks (-1 = us, else band g). */
    static int lang(World w, int g) { return g < 0 ? w.usLang : w.bandLang[g]; }

    /** How well p gets by in language l: their best tongue's fluency times how close it is. */
    public static int speaks(World w, int p, int l) {
        int a = intel(w, w.tongue[p], l);
        int t2 = w.tongue2[p];
        if (t2 >= 0) a = Math.max(a, w.fluent2[p] * intel(w, t2, l) / 100);
        return a;
    }

    /** How well a and b can talk with each other, 0..100. */
    public static int person(World w, int a, int b) {
        if (!ON) return 100;
        int best = intel(w, w.tongue[a], w.tongue[b]);
        if (best >= 100) return 100;
        if (w.tongue2[b] >= 0) best = Math.max(best, w.fluent2[b] * intel(w, w.tongue[a], w.tongue2[b]) / 100);
        if (w.tongue2[a] >= 0) {
            best = Math.max(best, w.fluent2[a] * intel(w, w.tongue2[a], w.tongue[b]) / 100);
            if (w.tongue2[b] >= 0) best = Math.max(best, Math.min(w.fluent2[a], w.fluent2[b]) * intel(w, w.tongue2[a], w.tongue2[b]) / 100);
        }
        return best;
    }

    // =====================================================================================
    //  2. MOTHER TONGUE AND SECOND LANGUAGE
    // =====================================================================================
    /** When someone is named (born, or arrived): what they speak. No random numbers. */
    public static void firstTongue(World w, int p, int mum, int dad) {
        if (w.langs.isEmpty()) return;
        w.tongue2[p] = -1; w.fluent2[p] = 0;
        if (w.origin[p] != 0) {                                  // grew up in band origin-1
            int l = w.bandLang[w.origin[p] - 1];
            w.tongue[p] = (short) l;
            int i = intel(w, l, w.usLang);
            if (i < DIALECT) {                                   // some come knowing a little of ours already
                long h = Language.mix(w.seed ^ 0x7A1CL, w.serial[p]);
                int known = Math.min(60, w.langContact[w.origin[p] - 1] * 3 + (int) Long.remainderUnsigned(h, 25));
                w.tongue2[p] = (short) w.usLang;
                w.fluent2[p] = (byte) Math.max(i, known);
            }
            return;
        }
        w.tongue[p] = (short) w.usLang;
        // a heritage language from mother (more) or father (less)
        int bestL = -1, bestF = 0;
        int[] par = {mum, dad};
        for (int k = 0; k < 2; k++) {
            int q = par[k];
            if (q == NOBODY || !w.alive[q]) continue;
            int l = -1, f = 0;
            if (w.tongue[q] != w.usLang && intel(w, w.tongue[q], w.usLang) < DIALECT) {
                l = w.tongue[q];
                f = 60 + (100 - speaks(w, q, w.usLang)) * 40 / 100;   // a mother who speaks ours badly speaks hers at home
            } else if (w.tongue2[q] >= 0 && w.tongue2[q] != w.usLang && intel(w, w.tongue2[q], w.usLang) < DIALECT) {
                l = w.tongue2[q];
                f = w.fluent2[q] / 2;                                  // the second generation passes on half
            }
            if (k == 1) f = f * 60 / 100;
            if (l >= 0 && f > bestF) { bestF = f; bestL = l; }
        }
        if (bestL >= 0 && bestF >= 20) { w.tongue2[p] = (short) bestL; w.fluent2[p] = (byte) Math.min(100, bestF); }
    }

    /** Our speech changed from old to nu: those who spoke the old one now speak the new. */
    static void remap(World w, int old, int nu) {
        for (int p = 0; p < w.popHi; p++) {
            if (w.tongue[p] == old) w.tongue[p] = (short) nu;
            if (w.tongue2[p] == old) w.tongue2[p] = (short) nu;
        }
        w.talkMonth = -1;
    }

    /** Yearly: incomers learn ours, heritage tongues fade, contact brings loans, small subject bands shift. */
    static void yearly(World w) {
        if (w.langs.isEmpty()) return;
        learn(w);
        if (ON) { loans(w); shifts(w); }
        for (int b = 0; b < w.nBands; b++) w.langContact[b] /= 2;
        w.talkMonth = -1;
    }

    /**
     * Yearly: people pick up the band's speech and a second tongue from those they live with, and lose a
     * second tongue nobody here speaks from birth any more.
     */
    static void learn(World w) {
        int us = w.usLang;
        // native speakers of each language living with us (a heritage tongue lives on while someone speaks it from birth)
        java.util.HashMap<Integer, Integer> natives = new java.util.HashMap<>();
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) natives.merge((int) w.tongue[p], 1, Integer::sum);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int y = years(w.age[p]);
            int t2 = w.tongue2[p];
            if (w.tongue[p] != us && intel(w, w.tongue[p], us) < DIALECT) {
                if (t2 != us) { w.tongue2[p] = (short) us; w.fluent2[p] = (byte) intel(w, w.tongue[p], us); t2 = us; }
                int f = w.fluent2[p];
                int rate = y < 7 ? RATE_CHILD : y < 13 ? RATE_YOUTH : y < 18 ? RATE_TEEN : RATE_ADULT;
                if (y >= 50) rate = rate / 2 + 1;
                int cap = y < 13 ? 100 : y < 18 ? 95 : ADULT_CAP;
                if (f < cap) w.fluent2[p] = (byte) Math.min(cap, f + rate);
                if (y < 13 && w.fluent2[p] >= 95) {             // a child brought here: ours becomes their first tongue
                    int old = w.tongue[p];
                    w.tongue[p] = (short) us;
                    w.tongue2[p] = (short) old;
                    w.fluent2[p] = (byte) 70;
                }
            } else if (t2 >= 0 && t2 != us) {                  // a heritage tongue: kept while native speakers are about
                int f = w.fluent2[p] - (natives.getOrDefault(t2, 0) > 0 ? 1 : 5);
                if (f < 10) { w.tongue2[p] = -1; w.fluent2[p] = 0; }
                else w.fluent2[p] = (byte) f;
            }
        }
    }

    // =====================================================================================
    //  3. GO-BETWEENS (monthly cache)
    // =====================================================================================
    /** How well we can talk with band b this month, 0..100: our speech's closeness or our go-betweens. */
    public static int bridge(World w, int b) {
        if (!ON) return 100;
        refresh(w);
        return w.bridgeQ[b];
    }

    /** How many of our people can speak for us with band b. */
    public static int goBetweens(World w, int b) { refresh(w); return w.bridgers[b]; }

    /**
     * Once a month: for each band, how well we can talk with it (closeness of speech, or our go-betweens: people
     * of 12 and over who speak both well) and how many go-betweens there are. Cached for the month.
     */
    static void refresh(World w) {
        int m = w.day / 30;
        if (w.talkMonth == m) return;
        w.talkMonth = m;
        int us = w.usLang;
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) { w.bridgeQ[b] = 0; w.bridgers[b] = 0; continue; }
            int base = groups(w, -1, b), l = w.bandLang[b], n = 0;
            if (base < DIALECT)
                for (int p = 0; p < w.popHi; p++) {
                    if (!w.alive[p] || w.age[p] < 12 * 365) continue;
                    if (w.tongue2[p] < 0 && w.tongue[p] == us) continue;
                    if (speaks(w, p, l) >= GO_BETWEEN && speaks(w, p, us) >= GO_BETWEEN) n++;
                }
            w.bridgers[b] = (short) n;
            w.bridgeQ[b] = (byte) Math.max(base, n == 0 ? 0 : Math.min(95, 62 + 8 * n));
        }
    }

    /** The one of ours who speaks best for us with band b, or NOBODY. */
    public static int bestGoBetween(World w, int b) {
        int us = w.usLang, l = w.bandLang[b], best = NOBODY, bestS = GO_BETWEEN - 1;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 15 * 365 || (w.tongue2[p] < 0 && w.tongue[p] == us)) continue;
            int s = Math.min(speaks(w, p, l), speaks(w, p, us));
            if (s > bestS) { bestS = s; best = p; }
        }
        return best;
    }

    // =====================================================================================
    //  4-7. WHAT IT CHANGES (called by society)
    // =====================================================================================
    /** Weight, in %, of a marriage partner band (also families joining, trade partners). */
    public static int partnerPct(World w, int b) { return 20 + 80 * bridge(w, b) / 100; }

    /** Share, in %, of the loads a trade party can bargain for. */
    public static int tradePct(World w, int b) { return 40 + 60 * bridge(w, b) / 100; }

    /** How foreign h's speech makes them seem to g (added to War.feel's and the overrun's foreignness). */
    public static int foreign(World w, int g, int h) { return ON ? (100 - groups(w, g, h)) * 20 : 0; }

    /** How much a language barrier spoils a's time with b (Ties.meet), 0..8. */
    public static int barrier(World w, int a, int b) { return (100 - person(w, a, b)) / 12; }

    /** Share, in %, of a faith's pull that gets across between groups g and h. */
    public static int faithPct(World w, int g, int h) { return 20 + 80 * groups(w, g, h) / 100; }

    /** Contact with band b: a marriage, a newcomer, a trade visit (weights by kind). */
    public static void contact(World w, int b, int n) { if (b >= 0 && b < w.langContact.length) w.langContact[b] += n; }

    /** A trade went through a go-between: they gain standing. */
    public static String brokered(World w, int b) {
        if (!ON || groups(w, -1, b) >= DIALECT) return "";
        int p = bestGoBetween(w, b);
        if (p == NOBODY) return " by signs";
        w.prestige[p] = (char) Math.min(10000, w.prestige[p] + 60);
        return ", " + w.personName(p) + " speaking for us";
    }

    // =====================================================================================
    //  8. LOANWORDS
    // =====================================================================================
    static void loans(World w) {
        int year = w.day / 365;
        java.util.HashMap<Integer, Integer> natives = new java.util.HashMap<>();
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) natives.merge((int) w.tongue[p], 1, Integer::sum);
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || w.bandLang[b] == w.usLang) continue;
            int c = w.langContact[b] + natives.getOrDefault((int) w.bandLang[b], 0);
            if (c <= 0) continue;
            int pct = Math.min(LOAN_PCT_MAX, c * 2);
            boolean weOwe = w.usOver == b, theyOwe = w.bandOver[b] == -2;
            // we take from them
            long h = Language.mix(w.seed ^ 0x10A2L, (long) year * 131 + b);
            int ours = weOwe ? Math.min(60, pct * 2) : pct;
            if ((int) Long.remainderUnsigned(h, 100) < ours) {
                Language us = Speech.group(w, -1), them = Speech.group(w, b);
                if (us.canBorrow(them)) {
                    int old = w.usLang;
                    Language nl = us.borrow(w.langs.size(), Language.mix(h, 3), w.day, them);
                    Speech.add(w, nl);
                    w.usLang = nl.id;
                    remap(w, old, nl.id);
                    w.langLog.add(new int[] {w.day, nl.id});
                    w.langChanges++;
                    w.loansTaken++;
                }
            }
            // they take from us
            long h2 = Language.mix(h, 0xB0B);
            int theirs = theyOwe ? Math.min(60, pct * 2) : pct;
            if ((int) Long.remainderUnsigned(h2, 100) < theirs) {
                Language us = Speech.group(w, -1), them = Speech.group(w, b);
                if (them.canBorrow(us)) {
                    Language nl = them.borrow(w.langs.size(), Language.mix(h2, 3), w.day, us);
                    Speech.add(w, nl);
                    w.bandLang[b] = (short) nl.id;
                    w.langChanges++;
                    w.loansGiven++;
                }
            }
        }
    }

    // =====================================================================================
    //  9. LANGUAGE SHIFT
    // =====================================================================================
    static void shifts(World w) {
        int year = w.day / 365;
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int o = w.bandOver[b];
            if (o == -1) continue;
            int g = o == -2 ? -1 : o;
            if (g >= 0 && !w.bandAlive[g]) continue;
            int popO = g < 0 ? w.popCount : w.bandPop[g];
            if (w.bandPop[b] * 2 > popO || groups(w, b, g) >= DIALECT) continue;
            long h = Language.mix(w.seed ^ 0x5417L, (long) year * 257 + b);
            if ((int) Long.remainderUnsigned(h, 1000) >= SHIFT_PER_1000) continue;
            Language old = Speech.group(w, b), master = Speech.group(w, g);
            Language nl = master.canBorrow(old) ? master.borrow(w.langs.size(), Language.mix(h, 9), w.day, old) : master;
            if (nl != master) Speech.add(w, nl);
            w.bandLang[b] = (short) nl.id;
            w.langShifts++;
            meatbox.society.Society.history(w, meatbox.society.Society.H_PEOPLE, -1, meatbox.society.Bands.name(w, b) + " gave up " + old.name
                    + " and now speak " + master.name + " like " + (g < 0 ? "us, their overlords" : meatbox.society.Bands.name(w, g) + ", their overlords")
                    + (nl != master ? ", keeping a few old words" : ""));
        }
    }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    /** Who speaks what among us, and how we get on with each band's speech. */
    static String report(World w) {
        if (w.langs.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        int us = w.usLang, alive = 0, foreignBorn = 0, learners = 0, heritage = 0;
        long fl = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            alive++;
            if (w.tongue[p] != us && intel(w, w.tongue[p], us) < DIALECT) { foreignBorn++; fl += w.tongue2[p] == us ? w.fluent2[p] : 0; }
            else if (w.tongue2[p] >= 0 && w.tongue2[p] != us) heritage++;
            if (w.tongue2[p] >= 0) learners++;
        }
        sb.append(String.format("  among us: %d of %d speak two languages; %d grew up speaking another tongue (speak ours %d %% on average), %d of ours keep a parent's tongue%n",
                learners, alive, foreignBorn, foreignBorn == 0 ? 0 : (int) (fl / foreignBorn), heritage));
        sb.append(String.format("  loanwords: we took words %d times, bands took ours %d times; %d of our basic words are loans; %d bands changed their tongue%n",
                w.loansTaken, w.loansGiven, Speech.group(w, -1).loanCount(), w.langShifts));
        sb.append("  can we talk with them? (understood %, go-betweens among us):");
        int k = 0;
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            if (k++ % 3 == 0) sb.append("\n   ");
            sb.append(String.format(" %s %d %%%s;", meatbox.society.Bands.name(w, b), groups(w, -1, b),
                    goBetweens(w, b) > 0 ? " +" + goBetweens(w, b) : ""));
        }
        if (k > 0) sb.setLength(sb.length() - 1);
        sb.append('\n');
        return sb.toString();
    }

    /** "Taza (mother tongue), Iru (fair)". */
    public static String describe(World w, int p) {
        if (w.langs.isEmpty()) return "";
        String s = w.langs.get(w.tongue[p]).name + " (mother tongue)";
        if (w.tongue2[p] >= 0) {
            int f = w.fluent2[p];
            s += ", " + w.langs.get(w.tongue2[p]).name + " (" + (f >= 90 ? "fluent" : f >= 65 ? "good" : f >= 40 ? "fair" : "a little") + ")";
        }
        return s;
    }
}
