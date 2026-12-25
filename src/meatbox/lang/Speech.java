package meatbox.lang;

import meatbox.core.World;

import java.util.HashMap;
import java.util.Map;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  SPEECH  -  who speaks what, and how speech drifts apart after a split.
 * =============================================================================
 *  Every group (our band and each neighbouring band) speaks one Language.
 *  A band that splits off takes its mother's speech with it. From then on each
 *  group's speech changes by itself: about once in CHANGE_YEARS years a sound
 *  law, a few new words or a shift of grammar (Language.fork). Neighbours
 *  speaking the same tongue usually pick the change up too (most within
 *  NEAR_KM, some within FAR_KM): that keeps nearby villages talking alike and
 *  lets far ones drift into dialects and then into separate languages
 *  [src~ wave model, Schmidt 1872; dialect continua; basic vocabulary loses
 *  ~10-20 % per 1,000 years, Swadesh 1955 / Pagel et al. 2007; sim runs are
 *  only centuries long, so the clock here runs a few times faster].
 *
 *  At the start each family of naming traditions (Names.pickTribe) has a root
 *  language that nobody speaks any more; each group speaks a descendant of its
 *  family's root a few changes down. So the first neighbouring band, which
 *  shares our family, speaks a cousin of our language, and the others speak
 *  unrelated ones.
 *
 *  People are named in their mother tongue (w.speaks[p] = the language as it
 *  was when they were named), so names follow the sound laws: a grandson named
 *  after his grandfather gets the old name as his speech now says it.
 *
 *  -Dmeatbox.names=real keeps the real-world name catalogue (PR #6) instead.
 *  Either way nothing here draws from the world's random numbers, and who
 *  speaks what (Talk) is set the same way, so the world runs exactly the same
 *  in both modes; only what things are called changes. What language does to
 *  marriage, trade, trust and faith is in Talk.
 */
public final class Speech {
    private Speech() {}

    /** Names from the made-up languages (default) or from the real-world catalogue. */
    public static final boolean ON = !"real".equals(System.getProperty("meatbox.names", "made-up"));

    static final int CHANGE_YEARS = 60;     // [tune] a group's speech changes about once in this many years
    static final int NEAR_KM = 25, FAR_KM = 60;
    static final int NEAR_PCT = 75, FAR_PCT = 25;   // [tune] chance a neighbour on the same speech takes the change up
    static final int START_FORKS = 3;       // changes between a family's root and each starting group's speech

    /** Language number id of this world. */
    public static Language lang(World w, int id) { return w.langs.get(id); }

    /** The speech of group g (-1 us, else band g). */
    public static Language group(World w, int g) { return w.langs.get(g < 0 ? w.usLang : w.bandLang[g]); }

    /** Adds language l to the world's list; returns its id. */
    static int add(World w, Language l) { w.langs.add(l); return l.id; }

    // =====================================================================================
    //  START
    // =====================================================================================
    /** After Names.pickTribe: a root language per naming family; each group a descendant. */
    public static void start(World w) {
        w.langs.clear();
        Map<Integer, Language> roots = new HashMap<>();
        for (int g = -1; g < NEIGHBOURS; g++) {
            int fam = g < 0 ? w.tribeFam : w.bandFam[g] & 0xFF;
            Language root = roots.get(fam);
            if (root == null) {
                root = new Language(w.langs.size(), Language.mix(w.seed ^ 0x1A46L, fam), 0);
                add(w, root);
                roots.put(fam, root);
            }
            Language l = root;
            for (int k = 0; k < START_FORKS; k++) {
                long h = Language.mix(w.seed ^ 0xF04CL, (g + 1) * 31L + k);
                l = l.fork(w.langs.size(), h, 0, kind(h));
                add(w, l);
            }
            if (g < 0) w.usLang = (short) l.id; else w.bandLang[g] = (short) l.id;
        }
    }

    /**
     * What kind of change a new daughter language starts with, from a hash: sounds 50 %, words 30 %, grammar 20 %.
     */
    static int kind(long h) {
        int k = (int) Long.remainderUnsigned(h >>> 20, 10);
        return k < 5 ? Language.F_SOUND : k < 8 ? Language.F_WORDS : Language.F_GRAMMAR;
    }

    /** A new band (parent -2 or -1 = us) speaks as its mother group does. */
    public static void bandFounded(World w, int nb, int parent) {
        if (w.langs.isEmpty()) return;
        w.bandLang[nb] = parent < 0 ? (short) w.usLang : w.bandLang[parent];
    }

    // =====================================================================================
    //  YEARLY DRIFT
    // =====================================================================================
    public static void day(World w) {
        if (w.day % 365 != 180 || w.langs.isEmpty()) return;
        int year = w.day / 365;
        int n = w.nBands;
        boolean[] done = new boolean[n + 1];
        for (int g = -1; g < n; g++) {
            if (done[g + 1] || (g >= 0 && (!w.bandAlive[g] || w.bandPop[g] <= 0))) continue;
            long h = Language.mix(w.seed ^ 0xD41F7L, (long) year * 1000 + g + 1);
            if (Long.remainderUnsigned(h, CHANGE_YEARS) != 0) continue;
            Language old = group(w, g);
            Language nl = old.fork(w.langs.size(), Language.mix(h, 7), w.day, kind(h));
            add(w, nl);
            set(w, g, nl.id);
            done[g + 1] = true;
            w.langChanges++;
            for (int o = -1; o < n; o++) {
                if (o == g || done[o + 1] || (o >= 0 && !w.bandAlive[o]) || group(w, o) != old) continue;
                int km = km(w, g, o);
                long ho = Language.mix(h, o + 2);
                int pct = km <= NEAR_KM ? NEAR_PCT : km <= FAR_KM ? FAR_PCT : 0;
                if (Long.remainderUnsigned(ho, 100) >= pct) continue;
                set(w, o, nl.id);
                done[o + 1] = true;
                if (o < 0) w.langLog.add(new int[] {w.day, nl.id});
            }
            if (g < 0) w.langLog.add(new int[] {w.day, nl.id});
        }
        Talk.yearly(w);                  // learning, loanwords, language shift
    }

    /** Group g (-1 = us) now speaks language id; for us, people's tongues are remapped too. */
    private static void set(World w, int g, int id) {
        if (g < 0) { int old = w.usLang; w.usLang = (short) id; Talk.remap(w, old, id); }
        else w.bandLang[g] = (short) id;
    }

    /** Distance between two groups: Bands.distKm, so speech spreads over the land as people travel. */
    static int km(World w, int g, int h) { return meatbox.society.Bands.distKm(w, g, h); }

    // =====================================================================================
    //  NAMES
    // =====================================================================================
    /** Someone's language: the one they were named in. */
    public static Language of(World w, int p) { return w.langs.get(w.speaks[p]); }

    /** p's given name, spelled in their language. */
    public static String given(World w, int p) { return of(w, p).given(w.given[p], w.sex[p] == SEX_F); }

    /** p's byname (patronymic, clan name...) in their language, or "" if they have none. */
    public static String byname(World w, int p) {
        if (w.byGiven[p] == meatbox.people.Names.NONE) return "";
        return of(w, p).byname(w.byGiven[p], w.sex[p] == SEX_F);
    }

    /** "Taza name, 'bright wolf'". */
    public static String origin(World w, int p) {
        Language l = of(w, p);
        String m = l.meaning(w.given[p], w.sex[p] == SEX_F);
        return l.name + " name" + (m.isEmpty() ? "" : ", meaning '" + m + "'");
    }

    /** A name in group g's speech, from a seed. */
    public static String nameIn(World w, int g, int seed, boolean female) {
        return Language.cap(group(w, g).given(seed & 0xFFFF, female));
    }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    /** The languages spoken now, for the headless report and the window. */
    public static String report(World w) {
        if (w.langs.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        Language us = group(w, -1);
        long sent = Language.mix(w.seed, 0x5E47);
        sb.append(String.format("%nLANGUAGES%n"));
        sb.append(String.format("%d changes so far (sound laws, new words, grammar); %d languages have been spoken%n", w.langChanges, w.langs.size()));
        sb.append(describe(us, "we speak", sent));
        sb.append("  how our speech changed:");
        if (w.langLog.isEmpty()) sb.append(" not yet\n");
        else {
            sb.append('\n');
            for (int[] e : w.langLog) sb.append(String.format("    Y%-4d %s%n", e[0] / 365, w.langs.get(e[1]).change));
        }
        // the other languages, each once
        java.util.LinkedHashMap<Language, StringBuilder> who = new java.util.LinkedHashMap<>();
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            Language l = group(w, b);
            if (l == us) continue;
            who.computeIfAbsent(l, k -> new StringBuilder());
            StringBuilder s = who.get(l);
            s.append(s.length() > 0 ? ", " : "").append(meatbox.society.Bands.name(w, b));
        }
        sb.append(Talk.report(w));
        int same = 0;
        for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b] && group(w, b) == us) same++;
        if (same > 0) sb.append(String.format("  %d neighbouring band%s still speak%s just as we do%n", same, same == 1 ? "" : "s", same == 1 ? "s" : ""));
        for (Map.Entry<Language, StringBuilder> e : who.entrySet()) {
            Language l = e.getKey();
            Language c = l.common(us);
            int sh = l.shared(us);
            String rel = c == null ? "unrelated to ours" : String.format("related to ours: %d %% of basic words cognate, %d %% still sound alike (%s)",
                    l.cognates(us), sh, sh >= 80 ? "a dialect: we understand each other" : sh >= 55 ? "close kin: hard going" : "a foreign tongue");
            sb.append(describe(l, e.getValue() + " speak", sent).replaceFirst("\n", "; " + rel + "\n"));
        }
        return sb.toString();
    }

    /** A language described for the report: grammar, sounds, syllables, sample words and a sentence. */
    static String describe(Language l, String who, long sent) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%s %s%n", who, l.name));
        sb.append(String.format("  grammar: %s%n", l.grammar()));
        sb.append(String.format("  sounds: %s; syllables %s%n", l.inventory(), l.syllable()));
        sb.append("  words:");
        for (String g : new String[] {"water", "fire", "sun", "man", "woman", "child", "wolf", "river", "big", "see"})
            sb.append(' ').append(g).append(' ').append(l.w(Lexicon.of(g))).append(',');
        sb.setLength(sb.length() - 1);
        sb.append('\n');
        String[] s = l.sentence(sent);
        sb.append(String.format("  \"%s\"  (%s: '%s')%n", s[0], s[1], s[2]));
        sb.append(String.format("  names: %s, %s, %s (boys); %s, %s (girls)%n", nm(l, 101, false), nm(l, 202, false), nm(l, 303, false),
                nm(l, 404, true), nm(l, 505, true)));
        return sb.toString();
    }

    /** A sample name in language l: given name, byname and what it means. */
    private static String nm(Language l, int seed, boolean f) {
        String m = l.meaning(seed, f);
        String by = l.byname(seed * 7 + 1, f);
        return l.given(seed, f) + (by.isEmpty() ? "" : " " + by) + (m.isEmpty() ? "" : " '" + m + "'");
    }
}
