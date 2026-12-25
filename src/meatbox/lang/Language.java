package meatbox.lang;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static meatbox.lang.Phon.*;

/**
 * =============================================================================
 *  LANGUAGE  -  one made-up language: its sounds, its rules, its words.
 * =============================================================================
 *  Nothing here means anything, but nothing is random letters either. Each
 *  language is a set of conventions drawn at random, and every word, name and
 *  sentence obeys them.
 *
 *  SOUNDS. A root language picks its consonants and vowels, each with its
 *  world-wide frequency (Phon.FREQ), so most have m, k, j, p, n and few have
 *  q or θ. Then its syllable rules: whether a syllable may begin with a vowel,
 *  whether it may end in a consonant and which ones (none at all, only nasals,
 *  a few, or any), whether two consonants may start a syllable (pl, tr, sk),
 *  how long roots are, and vowel harmony (all vowels of a word front or back,
 *  as in Finnish or Turkish). Some sounds are common in this language and some
 *  rare (a weighting of its own). [src~ Maddieson 1984, Patterns of Sounds;
 *  WALS ch. 1-13: CV is universal, codas and clusters are optional extras]
 *
 *  GRAMMAR. Word order of subject, object and verb with world frequencies
 *  (SOV 45 %, SVO 42 %, VSO 9 %, VOS 3 %, OVS and OSV ~1 %), and the orders that
 *  usually go with it: verb-final languages mostly have postpositions and put
 *  the owner before the thing owned [src~ Dryer 1992, WALS ch. 81-97;
 *  Greenberg 1963 universals 2-4]. Words are built by separate particles
 *  (isolating), by stacking affixes (agglutinating) or by affixes that eat into
 *  the stem (fusional); mostly by suffixes [src~ WALS ch. 26: suffixing ~3:1].
 *  Plural, "the", object marking and past tense come and go by language.
 *
 *  NAMES. A language names people its own way: two words joined ("bright
 *  wolf"), one word ("Bear"), or name-only roots with no meaning; girls'
 *  names may take a feminine ending; the second name is the father's name
 *  with a "son"/"daughter" ending, the word for son before or after it, or
 *  nothing [src~ Alford 1988]. Peoples call themselves after a founder with
 *  the language's "folk" ending.
 *
 *  SPELLING. Each language writes its sounds its own way (sh, sch, sj or x;
 *  y or j; long vowels doubled or with h), in plain ASCII letters.
 *
 *  DESCENT. A daughter language (fork) starts as its mother and changes one
 *  thing: a regular sound law that hits every word where it applies (k before
 *  i becomes ch; p, t, k between vowels become b, d, g; final vowels drop;
 *  a becomes o ...), a few words replaced by new ones, or one rule of grammar,
 *  naming or spelling. Because the laws are regular, related languages keep
 *  recognisably related words (Latin "pater" and English "father") [src~
 *  Campbell 2013, Historical Linguistics: regularity of sound change; Swadesh
 *  1955 / Pagel 2007: basic words are replaced at ~10-20 % per 1,000 years].
 *
 *  LOANS. A daughter can also take a few words from another language
 *  (borrow), fitted to her own sounds; a loan counts as cognate with its
 *  source.
 *
 *  No random numbers from the world: every choice comes from a hash of the
 *  language's seed, so a language never moves the world's dice. What being
 *  understood (or not) changes in the world is decided in Talk.
 */
public final class Language {

    // affixes and particles
    static final int PL = 0, DEF = 1, ACC = 2, GEN = 3, LOC = 4, PAST = 5, FEM = 6, PATRO = 7, PATRA = 8, FOLK = 9, NAFF = 10;
    static final String[] AFF_GLOSS = {"PL", "the", "ACC", "GEN", "at", "PAST", "F", "son", "daughter", "folk"};
    static final String[] AFF_NAME = {"plural ending", "word for \"the\"", "object ending", "possessive ending", "word for \"at\"",
            "past-tense ending", "girls' name ending", "\"son of\" ending", "\"daughter of\" ending", "\"folk\" ending"};

    // word orders, with their share of the world's languages [src~ Dryer 2013, WALS ch. 81]
    public static final String[] ORDER = {"SOV", "SVO", "VSO", "VOS", "OVS", "OSV"};
    static final int[] ORDER_W = {45, 42, 9, 3, 1, 1};
    static final int ISOLATING = 0, AGGLUTINATING = 1, FUSIONAL = 2;
    static final String[] MORPH = {"isolating: little particles, words never change",
            "agglutinating: affixes stack up, each with one job", "fusional: endings merge into the word"};
    static final int N_COMPOUND = 0, N_ONE = 1, N_ROOT = 2;
    static final int BY_SUFFIX = 0, BY_WORD = 1, BY_NONE = 2;

    // sound changes
    static final int LENITE = 0, SPIRANT = 1, PALATAL = 2, APOCOPE = 3, FINAL_DEVOICE = 4, LOSS = 5, VSHIFT = 6,
            DEBUCC = 7, CLUSTER = 8, MERGE = 9, UMLAUT = 10, SYNCOPE = 11, EPENTH = 12, NASSIM = 13, GRIMM = 14,
            DEVOICE = 15, SHORTEN = 16, LENGTHEN = 17, NCHANGE = 18;
    static final int[] CHANGE_W = {10, 6, 9, 7, 6, 6, 12, 4, 5, 10, 5, 4, 3, 4, 3, 3, 3, 3};

    public final int id;
    public final Language parent;
    public final long seed;
    public final int born;              // world day it began
    public final int depth;
    public String name;
    /** What made this language differ from its mother, in words ("" for a root). */
    public final String change;

    // ---- the root's sound system (daughters keep their root's and change its output) ----
    final int[] cw = new int[NC];       // consonant weights, 0 = absent
    final int[] vw = new int[NV];       // vowel weights
    int longPct;                        // % of vowels long (0 = no long vowels)
    int onsetPct, codaPct, finalCodaPct, clusterPct;
    boolean sCluster, harmony;
    final boolean[] codaOk = new boolean[NC];
    final int[] sylW = new int[3];      // weight of 1, 2, 3-syllable roots

    // ---- grammar, naming, spelling (copied to daughters, which may change one) ----
    int order, morph, nameStyle, byname;
    boolean post, genFirst, adjFirst, prefix, acc, plural, past, femEnd, longDouble;
    int article;                        // 0 none, 1 word before the noun, 2 word after, 3 affix
    final String[] rom = new String[N_ALL];
    int linkC, epenV;

    // ---- descent ----
    final List<int[]> changes = new ArrayList<>();   // own sound laws: {type, a, b}
    final BitSet replaced = new BitSet();
    final int[][] affOwn = new int[NAFF][];
    /** Words taken over from another language (loanwords), by meaning; null = none. */
    Language[] loanFrom;

    private final int[][] lex = new int[Lexicon.N][];
    private final int[][] aff = new int[NAFF][];

    // =====================================================================================
    //  A ROOT LANGUAGE
    // =====================================================================================
    public Language(int id, long seed, int day) {
        this.id = id; this.parent = null; this.seed = seed; this.born = day; this.depth = 0; this.change = "";
        Mix r = new Mix(seed);
        // consonants: each by its world frequency, scaled so most get 14-24
        int scale = 70 + r.below(70);
        int[] pref = new int[NC];
        for (int c = 0; c < NC; c++) {
            if (r.below(100 * 100) < FREQ[c] * scale) cw[c] = 1 + r.below(9) + FREQ[c] / 12;
            pref[c] = cw[c];
        }
        for (int c : new int[] {M, N, K, T}) if (cw[c] == 0 && r.pct(70)) cw[c] = 3 + r.below(6);
        if (cw[M] + cw[N] == 0) cw[N] = 6;
        int stops = 0;
        for (int c = 0; c < NC; c++) if (cw[c] > 0 && stop(c)) stops++;
        if (stops < 2) { cw[K] = Math.max(cw[K], 6); cw[T] = Math.max(cw[T], 5); }
        // vowels: 3, 5 or 5 plus front rounded / ae
        int vs = r.below(100);
        int[] base = vs < 15 ? new int[] {A, I, U} : new int[] {A, E, I, O, U};
        for (int v : base) vw[v - A] = 4 + r.below(10);
        if (vs >= 70) for (int v : new int[] {AE, OE, UE}) if (r.pct(55)) vw[v - A] = 2 + r.below(5);
        vw[0] += 4;                                              // a is the commonest vowel nearly everywhere
        longPct = r.pct(30) ? 10 + r.below(20) : 0;
        harmony = r.pct(vw[OE - A] + vw[UE - A] + vw[AE - A] > 0 ? 45 : 10);
        // syllables
        onsetPct = r.pct(35) ? 100 : 70 + r.below(30);
        int codas = r.below(100);
        if (codas < 30) { codaPct = 0; finalCodaPct = 0; }
        else {
            codaPct = 15 + r.below(35);
            finalCodaPct = r.pct(30) ? 0 : 20 + r.below(50);
            for (int c = 0; c < NC; c++) {
                if (cw[c] == 0 || c == Y || c == W) continue;
                codaOk[c] = codas < 55 ? manner(c) == NAS
                        : codas < 80 ? manner(c) == NAS || liquid(c) || c == S || r.pct(15)
                        : !voiced(c) || sonorant(c) || r.pct(50);
            }
            boolean any = false;
            for (int c = 0; c < NC; c++) any |= codaOk[c];
            if (!any) { codaOk[cw[N] > 0 ? N : M] = true; }
        }
        clusterPct = r.pct(35) && (cw[L] + cw[R] + cw[W] + cw[Y] > 0) ? 8 + r.below(18) : 0;
        sCluster = clusterPct > 0 && cw[S] > 0 && r.pct(40);
        sylW[0] = r.below(4); sylW[1] = 4 + r.below(6); sylW[2] = r.below(5);
        if (codaPct == 0 && clusterPct == 0) sylW[2] += 3;      // simple syllables, longer words
        // grammar
        order = r.pick(ORDER_W);
        boolean ov = order == 0 || order == 4 || order == 5;
        post = r.pct(ov ? 88 : 12);
        genFirst = r.pct(ov ? 85 : 30);
        adjFirst = r.pct(ov ? 50 : 35);
        morph = r.pick(new int[] {25, 50, 25});
        prefix = r.pct(ov ? 12 : 35);
        acc = r.pct(ov ? 70 : 25);
        plural = r.pct(85);
        past = r.pct(70);
        article = r.pct(45) ? (morph == ISOLATING ? 1 + r.below(2) : 1 + r.below(3)) : 0;
        nameStyle = r.pick(new int[] {35, 20, 45});
        byname = r.pick(new int[] {45, 30, 25});
        femEnd = r.pct(60);
        // spelling
        spell(r);
        // glue sounds
        epenV = vw[I - A] > 0 && r.pct(50) ? I : vw[E - A] > 0 && r.pct(50) ? E : A;
        int[] glue = {N, R, Y, L, W, H, T, M};
        linkC = N;
        for (int g : glue) if (cw[g] > 0 && r.pct(55)) { linkC = g; break; }
        if (cw[linkC] == 0) linkC = cw[N] > 0 ? N : M;
        name = cap(render(word(Lexicon.PEOPLE)));
    }

    /** Each sound's letters: one of a few real-world conventions, all ASCII. */
    private void spell(Mix r) {
        for (int s = 0; s < N_ALL; s++) if (s < NC || vowel(s)) rom[s] = IPA[s];
        rom[GS] = "'"; rom[THF] = "th"; rom[DH] = r.pct(50) ? "dh" : "dd";
        rom[SH] = pickS(r, "sh", "sch", "sj", "x");
        rom[ZH] = pickS(r, "zh", "zj", "jh");
        rom[X] = pickS(r, "kh", "x", "ch");
        rom[GH] = pickS(r, "gh", "rh");
        rom[TS] = pickS(r, "ts", "tz", "c");
        rom[CH] = pickS(r, "ch", "tsh", "c", "tj");
        rom[J] = pickS(r, "j", "dj", "dzh");
        rom[NY] = pickS(r, "ny", "nj", "gn");
        rom[NG] = pickS(r, "ng", "nh");
        rom[Y] = pickS(r, "y", "j", "i");
        rom[AE] = pickS(r, "ae", "ea");
        rom[OE] = pickS(r, "oe", "eu");
        rom[UE] = pickS(r, "ue", "y", "iu");
        longDouble = cw[H] > 0 || r.pct(70);
        fixClashes();
    }

    /** One of the options, picked at random. */
    private static String pickS(Mix r, String... o) { return o[r.below(o.length)]; }

    /** No two sounds of this language spelled alike; long vowels follow their short ones. */
    private void fixClashes() {
        String[] first = {"'", "th", "dh", "sh", "zh", "kh", "gh", "ts", "ch", "j", "ny", "ng", "y", "ae", "oe", "ue"};
        String[] second = {"'", "th", "dd", "sch", "zj", "x", "rh", "tz", "tsh", "dj", "nj", "nh", "j", "ea", "eu", "iu"};
        int[] ids = {GS, THF, DH, SH, ZH, X, GH, TS, CH, J, NY, NG, Y, AE, OE, UE};
        for (int pass = 0; pass < 4; pass++)
            for (int a = 0; a < A + NV; a++) for (int b = a + 1; b < A + NV; b++) {
                if (rom[a] == null || !rom[a].equals(rom[b])) continue;
                int ka = -1, kb = -1;
                for (int k = 0; k < ids.length; k++) { if (ids[k] == a) ka = k; if (ids[k] == b) kb = k; }
                int victim = kb >= 0 ? b : a, k = kb >= 0 ? kb : ka;
                if (k < 0) continue;
                rom[victim] = rom[victim].equals(first[k]) ? second[k] : first[k];
            }
        for (int v = A; v < A + NV; v++) rom[v + LONG] = longDouble ? rom[v] + rom[v] : rom[v] + "h";
    }

    // =====================================================================================
    //  A DAUGHTER LANGUAGE
    // =====================================================================================
    public static final int F_SOUND = 0, F_WORDS = 1, F_GRAMMAR = 2, F_LOAN = 3;

    /** A daughter language of mum with no loanwords. */
    private Language(int id, Language mum, long seed, int day, Mix r, int kind) { this(id, mum, seed, day, r, kind, null); }

    /**
     * A daughter language of mum: inherits its grammar and words, then changes by `kind` (a sound law, new words
     * or a grammar shift) and may borrow from donor.
     */
    private Language(int id, Language mum, long seed, int day, Mix r, int kind, Language donor) {
        this.id = id; this.parent = mum; this.seed = seed; this.born = day; this.depth = mum.depth + 1;
        order = mum.order; morph = mum.morph; nameStyle = mum.nameStyle; byname = mum.byname;
        post = mum.post; genFirst = mum.genFirst; adjFirst = mum.adjFirst; prefix = mum.prefix; acc = mum.acc;
        plural = mum.plural; past = mum.past; femEnd = mum.femEnd; longDouble = mum.longDouble; article = mum.article;
        System.arraycopy(mum.rom, 0, rom, 0, N_ALL);
        linkC = mum.linkC; epenV = mum.epenV;
        String what = kind == F_LOAN ? loans(r, donor) : kind == F_SOUND ? soundLaw(r) : kind == F_WORDS ? newWords(r) : grammarShift(r);
        if (what == null) what = newWords(r);
        this.change = what;
        int[] lc = applyOwn(new int[] {linkC}, true);
        if (lc.length == 1 && !vowel(lc[0])) linkC = lc[0];
        int[] ev = applyOwn(new int[] {epenV}, true);
        if (ev.length == 1 && vowel(ev[0])) epenV = shortOf(ev[0]);
        name = cap(render(word(Lexicon.PEOPLE)));
    }

    /** A daughter of this language that differs in one way (kind F_*). */
    public Language fork(int newId, long forkSeed, int day, int kind) {
        return new Language(newId, this, forkSeed, day, new Mix(forkSeed), kind);
    }

    /**
     * A daughter that has taken a few words over from donor (loanwords), fitted to her
     * own sounds. Words for new things, power and trade go first, basic words seldom
     * [src~ Haspelmath & Tadmor 2009, Loanwords in the World's Languages: nouns for
     * culture and religion are borrowed most, body parts, kin and basic verbs least;
     * Thomason & Kaufman 1988 on borrowing scales].
     */
    public Language borrow(int newId, long forkSeed, int day, Language donor) {
        return new Language(newId, this, forkSeed, day, new Mix(forkSeed), F_LOAN, donor);
    }

    /** How readily a meaning's word is borrowed (Haspelmath & Tadmor 2009, roughly). */
    static int borrowable(int c) {
        String g = " " + Lexicon.GLOSS[c] + " ";
        if (c == Lexicon.PEOPLE) return 0;
        if (" chief spirit god ancestor grain field house horse dog bow shield spear knife boar path hearth enemy friend hunter ".contains(g)) return 10;
        if (" person man woman child son daughter mother father eye hand blood heart water fire sun moon star see eat die sleep come go give ".contains(g)) return 1;
        return Lexicon.POS[c] == Lexicon.VERB ? 2 : Lexicon.POS[c] == Lexicon.ADJ ? 3 : 4;
    }

    /**
     * Borrows 1 to 3 words from donor that the parent's words are not already cognate with, likeliest the
     * borrowable ones (culture words over core words). Returns a note of them, or null with no donor.
     */
    private String loans(Mix r, Language donor) {
        if (donor == null) return null;
        loanFrom = new Language[Lexicon.N];
        int[] wt = new int[Lexicon.N];
        for (int c = 0; c < Lexicon.N; c++) {
            boolean same = java.util.Arrays.equals(parent.word(c), donor.word(c));
            wt[c] = same || parent.cognateWith(c, donor) ? 0 : borrowable(c);
        }
        int n = 1 + r.below(3);
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int c = r.pick(wt);
            if (wt[c] == 0) break;
            wt[c] = 0;
            replaced.set(c);
            loanFrom[c] = donor;
            sb.append(sb.length() > 0 ? ", " : "").append('"').append(Lexicon.GLOSS[c]).append("\" (").append(donor.w(c)).append(')');
        }
        if (sb.length() == 0) { loanFrom = null; return null; }
        return "borrowed words from " + donor.name + ": " + sb;
    }

    /** A donor's word said with this language's sounds and syllables. */
    int[] adapt(int[] word) {
        boolean[] has = new boolean[N_ALL];
        for (int c = 0; c < Lexicon.N; c++) if (loanFrom == null || loanFrom[c] == null) for (int s : word(c)) has[s] = true;
        Language rt = root();
        int[] o = new int[word.length * 2 + 2];
        int n = 0;
        for (int i = 0; i < word.length; i++) {
            int s = nearest(word[i], has);
            boolean prevC = n > 0 && !vowel(o[n - 1]);
            if (!vowel(s) && prevC && rt.clusterPct == 0) o[n++] = epenV;        // no clusters: break it up
            o[n++] = s;
        }
        if (n > 0 && !vowel(o[n - 1]) && (rt.finalCodaPct == 0 || !rt.codaOk[o[n - 1]])) o[n++] = epenV;   // no such final consonant
        return java.util.Arrays.copyOf(o, n);
    }

    /** The closest sound this language has to s. */
    static int nearest(int s, boolean[] has) {
        if (has[s]) return s;
        int best = -1, bestD = Integer.MAX_VALUE;
        for (int t = 0; t < N_ALL; t++) {
            if (!has[t] || vowel(t) != vowel(s)) continue;
            int d;
            if (vowel(s)) {
                int a = shortOf(s) - A, b = shortOf(t) - A;
                d = Math.abs(HEIGHT[a] - HEIGHT[b]) * 3 + Math.abs(FRONT[a] - FRONT[b]) * 3 + (ROUND[a] != ROUND[b] ? 2 : 0) + (longV(s) != longV(t) ? 1 : 0);
            } else {
                d = (MANNER[s] != MANNER[t] ? 6 : 0) + Math.abs(PLACE[s] - PLACE[t]) * 2 + (VOICED[s] != VOICED[t] ? 1 : 0);
            }
            if (d < bestD) { bestD = d; best = t; }
        }
        return best < 0 ? s : best;
    }

    /** The first language of this family (the root of its tree). */
    public Language root() { Language l = this; while (l.parent != null) l = l.parent; return l; }

    /** A sound law that changes at least a few of the mother's words. */
    private String soundLaw(Mix r) {
        boolean[] has = mumSounds();
        for (int tries = 0; tries < 30; tries++) {
            int t = r.pick(CHANGE_W), a = 0, b = 0;
            switch (t) {
                case PALATAL -> {
                    int[][] opts = {{K, CH}, {G, J}, {T, TS}, {S, SH}, {K, TS}, {T, CH}, {D, J}};
                    int[] o = opts[r.below(opts.length)];
                    a = o[0]; b = o[1];
                }
                case LOSS -> { int[] o = {H, GS, GH, W, Y, H}; a = o[r.below(o.length)]; }
                case VSHIFT -> {
                    int[][] opts = {{A, O}, {O, U}, {E, I}, {I, E}, {U, O}, {A, E}, {AE, E}, {OE, E}, {UE, I}, {O, A}, {E, A}, {U, UE}};
                    int[] o = opts[r.below(opts.length)];
                    a = o[0]; b = o[1];
                }
                case MERGE -> {
                    int[][] opts = {{X, H}, {THF, F}, {THF, T}, {DH, D}, {DH, Z}, {Q, K}, {GH, G}, {R, L}, {L, R}, {TS, S},
                            {V, W}, {W, V}, {NY, N}, {NG, N}, {ZH, J}, {CH, SH}, {J, ZH}, {F, H}, {P, F}, {B, V}, {Y, J}};
                    int[] o = opts[r.below(opts.length)];
                    a = o[0]; b = o[1];
                }
                case EPENTH -> b = epenV;
                default -> { }
            }
            if (t == VSHIFT && (!has[a] && !has[longOf(a)])) continue;
            if ((t == PALATAL || t == MERGE || t == LOSS) && !has[a]) continue;
            changes.add(new int[] {t, a, b});
            int hit = 0;
            for (int c = 0; c < Lexicon.N; c++) {
                int[] before = parent.word(c), after = applyOne(changes.get(0), before, false);
                if (!java.util.Arrays.equals(before, after)) hit++;
            }
            if (hit >= 3) return describe(changes.get(0));
            changes.clear();
        }
        return null;
    }

    /** Which sounds the mother language's words use. */
    private boolean[] mumSounds() {
        boolean[] has = new boolean[N_ALL];
        for (int c = 0; c < Lexicon.N; c++) for (int s : parent.word(c)) has[s] = true;
        return has;
    }

    /** A few words replaced: a new coinage, a borrowing, a taboo word, a slang word that stuck. */
    private String newWords(Mix r) {
        int n = 2 + r.below(5);
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int c = r.below(Lexicon.N);
            if (c == Lexicon.PEOPLE || replaced.get(c)) continue;
            replaced.set(c);
            sb.append(sb.length() > 0 ? ", " : "").append('"').append(Lexicon.GLOSS[c]).append('"');
        }
        return "new words for " + sb;
    }

    /** One rule of grammar, naming or spelling shifts. */
    private String grammarShift(Mix r) {
        int k = r.below(9);
        switch (k) {
            case 0 -> {   // word order: SOV <-> SVO, VSO <-> SVO are the common shifts [src~ Gell-Mann & Ruhlen 2011]
                int was = order;
                order = order == 0 ? 1 : order == 1 ? (r.pct(50) ? 0 : 2) : 1;
                return "word order moved from " + ORDER[was] + " to " + ORDER[order];
            }
            case 1 -> { acc = !acc; return acc ? "began to mark the object" : "stopped marking the object"; }
            case 2 -> {
                int was = article;
                article = article == 0 ? 1 + r.below(morph == ISOLATING ? 2 : 3) : 0;
                return was == 0 ? "the word for \"that\" became an article, \"the\"" : "lost its article";
            }
            case 3 -> {
                int a = r.below(NAFF);
                affOwn[a] = parent.fresh(r.next(), true);
                return "a new " + AFF_NAME[a];
            }
            case 4 -> {
                int was = byname;
                byname = (byname + 1 + r.below(2)) % 3;
                return "second names changed from " + BYNAME[was] + " to " + BYNAME[byname];
            }
            case 5 -> {
                int s = new int[] {SH, CH, J, Y, X, TS, NY}[r.below(7)];
                String was = rom[s];
                spellOne(s, r);
                return was.equals(rom[s]) ? null : "began writing \"" + was + "\" as \"" + rom[s] + "\"";
            }
            case 6 -> { femEnd = !femEnd; return femEnd ? "girls' names took a feminine ending" : "girls' names lost their feminine ending"; }
            case 7 -> {
                if (morph == FUSIONAL) { morph = AGGLUTINATING; return "endings wore down into separate, stackable affixes"; }
                if (morph == ISOLATING) { morph = AGGLUTINATING; return "particles fused onto words as affixes"; }
                morph = r.pct(50) ? FUSIONAL : ISOLATING;
                return morph == FUSIONAL ? "affixes fused into the stem" : "affixes broke off into particles";
            }
            default -> { past = !past; return past ? "verbs began to mark the past" : "verbs stopped marking the past"; }
        }
    }

    /** Chooses how sound s is spelled in this language (sh, sch, sj or x...). */
    private void spellOne(int s, Mix r) {
        String[][] o = {{"sh", "sch", "sj", "x"}, {"ch", "tsh", "c", "tj"}, {"j", "dj", "dzh"}, {"y", "j", "i"},
                {"kh", "x", "ch"}, {"ts", "tz", "c"}, {"ny", "nj", "gn"}};
        int[] ids = {SH, CH, J, Y, X, TS, NY};
        for (int k = 0; k < ids.length; k++) if (ids[k] == s) rom[s] = o[k][r.below(o[k].length)];
        fixClashes();
    }

    static final String[] BYNAME = {"father's name with an ending", "\"son of\" father's name", "none"};

    // =====================================================================================
    //  WORDS
    // =====================================================================================
    /** This language's word for meaning c (Lexicon), as sounds. */
    public int[] word(int c) {
        if (lex[c] != null) return lex[c];
        int[] f;
        if (parent == null) f = gen(new Mix(mix(seed ^ 0x5EED, c)), Lexicon.POS[c] == Lexicon.VERB ? 1 : 0, false);
        else if (loanFrom != null && loanFrom[c] != null) f = adapt(loanFrom[c].word(c));
        else if (replaced.get(c)) f = applyOwn(parent.fresh(mix(seed, c), false), false);
        else f = applyOwn(parent.word(c), false);
        return lex[c] = f;
    }

    /** A brand-new word (or affix) made by the root's rules and passed down through every sound law since. */
    int[] fresh(long s, boolean affix) {
        if (parent == null) return gen(new Mix(s), 0, affix);
        return applyOwn(parent.fresh(s, affix), affix);
    }

    /** A name root: the same seed gives cognate names in related languages. */
    int[] nameRoot(long s) {
        if (parent == null) return gen(new Mix(mix(s, 0xA3EL)), 2, false);
        return applyOwn(parent.nameRoot(s), false);
    }

    /**
     * Grammatical affix k: the language's own, else the root's coinage, else the parent's after this language's
     * sound laws. A worn-away affix leaves a bare vowel. Cached.
     */
    int[] affix(int k) {
        if (aff[k] != null) return aff[k];
        int[] f;
        if (affOwn[k] != null) f = affOwn[k];
        else if (parent == null) f = gen(new Mix(mix(seed ^ 0xAFF1, k)), 0, true);
        else f = applyOwn(parent.affix(k), true);
        if (f.length == 0) f = new int[] {epenV};                   // worn away: a bare vowel stays
        return aff[k] = f;
    }

    /** A root by this (root) language's syllable rules. extra: 1 verbs a little shorter, 2 names a little longer. */
    private int[] gen(Mix r, int extra, boolean affix) {
        int syl = affix ? 1 : 1 + r.pick(sylW);
        if (extra == 1 && syl > 1 && r.pct(40)) syl--;
        if (extra == 2 && syl < 3 && r.pct(60)) syl++;
        int[] out = new int[syl * 5];
        int n = 0, cls = -1;                           // vowel class for harmony: 0 back, 2 front
        for (int k = 0; k < syl; k++) {
            boolean first = k == 0, last = k == syl - 1;
            boolean onset = affix ? r.pct(onsetPct == 100 ? 100 : 55) : r.pct(first ? onsetPct : Math.max(onsetPct, 85));
            if (!first && n > 0 && vowel(out[n - 1])) onset = onset || r.pct(85);   // avoid vowel clashes
            int v = pickV(r, cls);
            if (harmony && Phon.FRONT[shortOf(v) - A] != 1 && v != I && v != E) cls = Phon.FRONT[shortOf(v) - A];
            if (onset) {
                if (clusterPct > 0 && !affix && r.pct(clusterPct)) {
                    if (sCluster && r.pct(30) && n == 0) { out[n++] = S; out[n++] = pickC(r, true, false); }
                    else { out[n++] = pickC(r, true, true); out[n++] = pickLiquid(r); }
                } else {
                    int c;
                    int guard = 0;
                    do { c = pickC(r, false, false); } while (guard++ < 6 && (n > 0 && out[n - 1] == c || clash(c, v)));
                    out[n++] = c;
                }
            }
            if (longPct > 0 && r.pct(longPct)) v = longOf(v);
            out[n++] = v;
            int cp = last ? finalCodaPct : codaPct;
            if (cp > 0 && r.pct(cp)) {
                int c = pickCoda(r);
                if (c >= 0) out[n++] = c;
            }
        }
        return java.util.Arrays.copyOf(out, n);
    }

    /** Would consonant c before vowel v be a clumsy pair (yi, wu)? */
    private static boolean clash(int c, int v) { return c == Y && shortOf(v) == I || c == W && shortOf(v) == U; }

    /**
     * A vowel by this language's weights; with vowel harmony, only those of class cls (and the neutral ones).
     */
    private int pickV(Mix r, int cls) {
        int[] w = vw.clone();
        if (harmony && cls >= 0)
            for (int k = 0; k < NV; k++) if (Phon.FRONT[k] != cls && Phon.FRONT[k] != 1 && k != I - A && k != E - A) w[k] = 0;
        int tot = 0;
        for (int x : w) tot += x;
        if (tot == 0) w = vw;
        return A + r.pick(w);
    }

    /** A consonant by this language's weights; obstruentOnly keeps stops (and f, heading a cluster). */
    private int pickC(Mix r, boolean obstruentOnly, boolean clusterHead) {
        int[] w = new int[NC];
        for (int c = 0; c < NC; c++) {
            if (cw[c] == 0) continue;
            if (obstruentOnly && !(clusterHead ? stop(c) || c == F : stop(c))) continue;
            w[c] = cw[c];
        }
        int tot = 0;
        for (int x : w) tot += x;
        return tot == 0 ? (cw[K] > 0 ? K : T) : r.pick(w);
    }

    /** l, r, w or y by this language's weights (n if it has none). */
    private int pickLiquid(Mix r) {
        int[] w = new int[NC];
        for (int c : new int[] {L, R, W, Y}) w[c] = cw[c];
        int tot = 0;
        for (int x : w) tot += x;
        return tot == 0 ? N : r.pick(w);
    }

    /** A consonant allowed at a syllable's end, by weight; -1 if none is. */
    private int pickCoda(Mix r) {
        int[] w = new int[NC];
        int tot = 0;
        for (int c = 0; c < NC; c++) if (codaOk[c]) { w[c] = cw[c]; tot += w[c]; }
        return tot == 0 ? -1 : r.pick(w);
    }

    // =====================================================================================
    //  SOUND LAWS
    // =====================================================================================
    int[] applyOwn(int[] w, boolean affix) {
        for (int[] ch : changes) w = applyOne(ch, w, affix);
        return w;
    }

    /** One sound law on one word. affix: skip the laws that depend on where the word ends. */
    static int[] applyOne(int[] ch, int[] w, boolean affix) {
        int t = ch[0], a = ch[1], b = ch[2], n = w.length;
        int[] o = w.clone();
        switch (t) {
            case LENITE -> { for (int i = 1; i < n - 1; i++) if (vowel(o[i - 1]) && vowel(o[i + 1]) && (o[i] == P || o[i] == T || o[i] == K)) o[i] = voice(o[i], true); }
            case SPIRANT -> { for (int i = 1; i < n - 1; i++) if (vowel(o[i - 1]) && vowel(o[i + 1])) o[i] = o[i] == B ? V : o[i] == D ? DH : o[i] == G ? GH : o[i]; }
            case PALATAL -> { for (int i = 0; i < n - 1; i++) if (o[i] == a && front(o[i + 1])) o[i] = b; }
            case APOCOPE -> {
                if (affix || n < 3 || !vowel(o[n - 1]) || longV(o[n - 1]) || vowel(o[n - 2])) return o;
                int vs = 0;
                for (int s : o) if (vowel(s)) vs++;
                if (vs < 2 || !vowel(o[n - 3])) return o;
                return java.util.Arrays.copyOf(o, n - 1);
            }
            case FINAL_DEVOICE -> { if (!affix && n > 1 && obstruent(o[n - 1])) o[n - 1] = voice(o[n - 1], false); }
            case LOSS -> {
                int[] r = new int[n];
                int k = 0;
                for (int i = 0; i < n; i++) {
                    if (o[i] == a) {
                        boolean between = i > 0 && i < n - 1 && vowel(o[i - 1]) && vowel(o[i + 1]);
                        if (between && shortOf(o[i - 1]) == shortOf(o[i + 1])) { r[k - 1] = longOf(o[i - 1]); i++; continue; }
                        if (k > 0 && vowel(r[k - 1]) && (i == n - 1 || !vowel(o[i + 1]))) r[k - 1] = longOf(r[k - 1]);  // compensatory lengthening
                        continue;
                    }
                    r[k++] = o[i];
                }
                return k == 0 ? o : java.util.Arrays.copyOf(r, k);
            }
            case VSHIFT -> { for (int i = 0; i < n; i++) if (shortOf(o[i]) == a) o[i] = longV(o[i]) ? b + LONG : b; }
            case DEBUCC -> { for (int i = 0; i < n; i++) if (o[i] == S && (i == 0 || i < n - 1 && vowel(o[i - 1]) && vowel(o[i + 1]))) o[i] = H; }
            case CLUSTER -> {
                int[] r = new int[n];
                int k = 0;
                for (int i = 0; i < n; i++) {
                    if (i < n - 1 && stop(o[i]) && !vowel(o[i + 1]) && i > 0 && vowel(o[i - 1])) continue;
                    r[k++] = o[i];
                }
                return java.util.Arrays.copyOf(r, k);
            }
            case MERGE -> { for (int i = 0; i < n; i++) if (o[i] == a) o[i] = b; }
            case UMLAUT -> {
                for (int i = 0; i < n; i++) {
                    if (!back(o[i]) && shortOf(o[i]) != A) continue;
                    for (int j = i + 1; j < n; j++) if (vowel(o[j])) { if (shortOf(o[j]) == I) o[i] = fronted(o[i]); break; }
                }
            }
            case SYNCOPE -> {
                if (affix) return o;
                int vs = 0, second = -1;
                for (int i = 0; i < n; i++) if (vowel(o[i])) { vs++; if (vs == 2) second = i; }
                if (vs < 3 || longV(o[second]) || second == 0 || second == n - 1 || vowel(o[second - 1]) || vowel(o[second + 1])
                        || second < 2 || !vowel(o[second - 2]) || second + 2 >= n || !vowel(o[second + 2])) return o;
                int[] r = new int[n - 1];
                System.arraycopy(o, 0, r, 0, second);
                System.arraycopy(o, second + 1, r, second, n - second - 1);
                return r;
            }
            case EPENTH -> {
                if (affix || n == 0 || vowel(o[n - 1])) return o;
                int[] r = java.util.Arrays.copyOf(o, n + 1);
                r[n] = b;
                return r;
            }
            case NASSIM -> {
                for (int i = 0; i < n - 1; i++) if (o[i] == N && !vowel(o[i + 1])) {
                    if (place(o[i + 1]) == LAB) o[i] = M; else if (place(o[i + 1]) == VEL) o[i] = NG;
                }
            }
            case GRIMM -> { for (int i = 0; i < n; i++) if ((i == 0 || o[i - 1] != S) && (o[i] == P || o[i] == T || o[i] == K)) o[i] = o[i] == P ? F : o[i] == T ? THF : X; }
            case DEVOICE -> { for (int i = 0; i < n; i++) if (o[i] == B || o[i] == D || o[i] == G) o[i] = voice(o[i], false); }
            case SHORTEN -> { for (int i = 0; i < n; i++) o[i] = shortOf(o[i]); }
            case LENGTHEN -> {
                int[] r = new int[n];
                int k = 0;
                for (int i = 0; i < n; i++) {
                    if ((o[i] == H || o[i] == GS || o[i] == X) && k > 0 && vowel(r[k - 1]) && i < n - 1 && !vowel(o[i + 1])) {
                        r[k - 1] = longOf(r[k - 1]);
                        continue;
                    }
                    r[k++] = o[i];
                }
                return java.util.Arrays.copyOf(r, k);
            }
            default -> { }
        }
        return o;
    }

    /** A sound law in words ("p, t, k between vowels became b, d, g"). */
    String describe(int[] ch) {
        String a = rom[ch[1]] == null ? "" : rom[ch[1]], b = rom[ch[2]] == null ? "" : rom[ch[2]];
        return switch (ch[0]) {
            case LENITE -> "p, t, k between vowels became b, d, g";
            case SPIRANT -> "b, d, g between vowels softened to " + rom[V] + ", " + rom[DH] + ", " + rom[GH];
            case PALATAL -> a + " before e and i became " + b;
            case APOCOPE -> "short final vowels dropped";
            case FINAL_DEVOICE -> "voiced sounds at the end of a word lost their voice";
            case LOSS -> a + " fell silent";
            case VSHIFT -> a + " became " + b;
            case DEBUCC -> "s became h at the start of words and between vowels";
            case CLUSTER -> "a stop before another consonant dropped";
            case MERGE -> a + " became " + b;
            case UMLAUT -> "a, o, u took on the colour of a following i";
            case SYNCOPE -> "the second vowel of long words dropped";
            case EPENTH -> "words ending in a consonant took a final " + b;
            case NASSIM -> "n took the place of the next consonant (mb, ngk)";
            case GRIMM -> "p, t, k became f, " + rom[THF] + ", " + rom[X];
            case DEVOICE -> "b, d, g became p, t, k";
            case SHORTEN -> "long vowels became short";
            case LENGTHEN -> "h, " + rom[GS] + " and " + rom[X] + " before a consonant dropped, lengthening the vowel";
            default -> "";
        };
    }

    // =====================================================================================
    //  BUILDING WORDS, NAMES AND SENTENCES
    // =====================================================================================
    /** Stem plus affix, by this language's way of joining. */
    int[] attach(int[] stem, int[] af, boolean before) {
        if (af.length == 0) return stem;
        if (before) {
            int[] a = af, s = stem;
            if (vowel(a[a.length - 1]) && vowel(s[0])) return join(a, new int[] {linkC}, s);
            if (!vowel(a[a.length - 1]) && !vowel(s[0])) return join(a, new int[] {epenV}, s);
            return join(a, s);
        }
        boolean sv = vowel(stem[stem.length - 1]), av = vowel(af[0]);
        if (sv && av) {
            if (morph == FUSIONAL && stem.length > 2) return join(java.util.Arrays.copyOf(stem, stem.length - 1), af);
            return join(stem, new int[] {linkC}, af);
        }
        if (!sv && !av) {
            Language R = root();
            boolean ok = R.codaOk[stem[stem.length - 1]] && R.codaPct > 0 && !(R.clusterPct == 0 && !vowel(af.length > 1 ? af[1] : af[0]));
            if (!ok) return join(stem, new int[] {epenV}, af);
        }
        return join(stem, af);
    }

    /** The arrays end to end. */
    private static int[] join(int[]... parts) {
        int n = 0;
        for (int[] p : parts) n += p.length;
        int[] o = new int[n];
        int k = 0;
        for (int[] p : parts) { System.arraycopy(p, 0, o, k, p.length); k += p.length; }
        return o;
    }

    /** Letters for a sound string. */
    public String render(int[] w) {
        StringBuilder sb = new StringBuilder();
        for (int s : w) sb.append(rom[s]);
        return sb.toString();
    }

    /** s with its first letter capitalised (after a leading glottal-stop mark). */
    public static String cap(String s) {
        if (s.isEmpty()) return s;
        int i = s.charAt(0) == '\'' && s.length() > 1 ? 1 : 0;
        return s.substring(0, i) + Character.toUpperCase(s.charAt(i)) + s.substring(i + 1);
    }

    /** Word for meaning c, spelled. */
    public String w(int c) { return render(word(c)); }

    /** A personal name from a 16-bit seed. */
    public String given(int seed, boolean female) { return cap(render(givenForm(seed, female))); }

    /**
     * The sounds of a given name from a seed: a two-part compound of words, or a root with an affix, by style.
     */
    int[] givenForm(int seed, boolean female) {
        long h = mix(seed * 0x9E3779B97F4A7C15L, female ? 0xF : 0x3);
        int[] f;
        if (nameStyle == N_COMPOUND) {
            int[] nouns = NOUNS, mods = (h & 1) == 0 ? ADJS : NOUNS;
            int a = mods[(int) Long.remainderUnsigned(h >>> 8, mods.length)], b = nouns[(int) Long.remainderUnsigned(h >>> 24, nouns.length)];
            if (a == b) b = nouns[(int) Long.remainderUnsigned((h >>> 24) + 1, nouns.length)];
            int[] x = word(a), y = word(b);
            f = genFirst ? compound(x, y) : compound(y, x);
        } else if (nameStyle == N_ONE) {
            int[] pool = (h & 1) == 0 ? NOUNS : ADJS;
            f = word(pool[(int) Long.remainderUnsigned(h >>> 8, pool.length)]);
        } else f = nameRoot(h);
        if (female && femEnd) f = attach(f, affix(FEM), false);
        return f;
    }

    /** The first n syllables of a word, with at most one consonant after the last vowel kept. */
    static int[] firstSyl(int[] f, int n) {
        int vs = 0;
        for (int i = 0; i < f.length; i++) if (vowel(f[i]) && ++vs == n) {
            int end = i + 1;
            if (end < f.length && !vowel(f[end]) && (end + 1 >= f.length || !vowel(f[end + 1]))) end++;
            return java.util.Arrays.copyOf(f, end);
        }
        return f;
    }

    /** Number of syllables (vowels) in a word. */
    static int syllables(int[] f) { int n = 0; for (int s : f) if (vowel(s)) n++; return n; }

    /** Two words joined into a name of at most about 3 syllables, with a linking vowel between consonants. */
    private int[] compound(int[] x, int[] y) {
        x = firstSyl(x, syllables(x) >= 3 ? 1 : 2);
        y = firstSyl(y, syllables(x) + syllables(y) > 3 ? Math.max(1, 3 - syllables(x)) : 2);
        if (!vowel(x[x.length - 1]) && !vowel(y[0])) return join(x, new int[] {epenV}, y);
        if (vowel(x[x.length - 1]) && vowel(y[0])) return join(x, y.length > 2 ? java.util.Arrays.copyOfRange(y, 1, y.length) : y);
        return join(x, y);
    }

    /** What a name means: "bright wolf", or "" for a name-only root. */
    public String meaning(int seed, boolean female) {
        long h = mix(seed * 0x9E3779B97F4A7C15L, female ? 0xF : 0x3);
        if (nameStyle == N_COMPOUND) {
            int[] mods = (h & 1) == 0 ? ADJS : NOUNS;
            int a = mods[(int) Long.remainderUnsigned(h >>> 8, mods.length)], b = NOUNS[(int) Long.remainderUnsigned(h >>> 24, NOUNS.length)];
            if (a == b) b = NOUNS[(int) Long.remainderUnsigned((h >>> 24) + 1, NOUNS.length)];
            return Lexicon.GLOSS[a] + " " + Lexicon.GLOSS[b];
        }
        if (nameStyle == N_ONE) {
            int[] pool = (h & 1) == 0 ? NOUNS : ADJS;
            return Lexicon.GLOSS[pool[(int) Long.remainderUnsigned(h >>> 8, pool.length)]];
        }
        return "";
    }

    static final int[] NOUNS = Lexicon.nameWords(Lexicon.NOUN), ADJS = Lexicon.nameWords(Lexicon.ADJ);

    /** "Tarvak" + father: "Tarvaksen", "ben Oru", or nothing, by this language's custom. */
    public String byname(int fatherSeed, boolean female) {
        if (byname == BY_NONE) return "";
        int[] dad = givenForm(fatherSeed, false);
        if (byname == BY_SUFFIX) return cap(render(attach(dad, affix(female ? PATRA : PATRO), false)));
        String kin = render(word(female ? Lexicon.DAUGHTER : Lexicon.SON));
        return genFirst ? cap(render(dad)) + " " + kin : kin + " " + cap(render(dad));
    }

    /** What a people calls itself: a founder's name with the "folk" ending. */
    public String ethnonym(int seed) {
        int[] f = attach(nameRoot(mix(seed, 0xE7)), affix(FOLK), prefix);
        return cap(render(f));
    }

    /** A noun phrase: the noun, maybe an adjective, plural, "the" and a case, as words with glosses. */
    private void np(List<String[]> out, int noun, int adj, boolean pl, boolean def, int kase) {
        int[] f = word(noun);
        String g = Lexicon.GLOSS[noun];
        List<String[]> pre = new ArrayList<>(), postL = new ArrayList<>();
        boolean iso = morph == ISOLATING;
        if (pl && plural) {
            if (iso) (prefix ? pre : postL).add(new String[] {render(affix(PL)), "PL"});
            else { f = attach(f, affix(PL), prefix); g = prefix ? "PL-" + g : g + "-PL"; }
        }
        if (def && article > 0) {
            if (article == 3 && !iso) { f = attach(f, affix(DEF), prefix); g = prefix ? "the-" + g : g + "-the"; }
            else (article == 1 ? pre : postL).add(new String[] {render(affix(DEF)), "the"});
        }
        if (kase == ACC && acc) {
            if (iso) postL.add(new String[] {render(affix(ACC)), "ACC"});
            else { f = attach(f, affix(ACC), prefix); g = prefix ? "ACC-" + g : g + "-ACC"; }
        }
        String[] n = {render(f), g};
        String[] a = adj >= 0 ? new String[] {w(adj), Lexicon.GLOSS[adj]} : null;
        out.addAll(pre);
        if (a != null && adjFirst) out.add(a);
        out.add(n);
        if (a != null && !adjFirst) out.add(a);
        out.addAll(postL);
    }

    /**
     * A sample sentence from a seed shared by all languages, so related
     * languages can be compared word by word: {sentence, gloss, English}.
     */
    public String[] sentence(long s) {
        Mix r = new Mix(s);
        int[] agents = {Lexicon.MAN, Lexicon.WOMAN, Lexicon.CHILD, Lexicon.CHIEF, Lexicon.HUNTER};
        int[] verbs = {Lexicon.of("see"), Lexicon.of("kill"), Lexicon.of("find"), Lexicon.of("carry"), Lexicon.of("love")};
        int[] things = {Lexicon.of("deer"), Lexicon.of("wolf"), Lexicon.of("spear"), Lexicon.of("fish"), Lexicon.of("bear"), Lexicon.of("horse")};
        int[] places = {Lexicon.of("river"), Lexicon.of("hill"), Lexicon.of("forest"), Lexicon.of("lake"), Lexicon.of("house")};
        int[] adjs = {Lexicon.of("big"), Lexicon.of("old"), Lexicon.of("black"), Lexicon.of("white"), Lexicon.of("swift")};
        int ag = agents[r.below(agents.length)], vb = verbs[r.below(verbs.length)], th = things[r.below(things.length)];
        int pl = places[r.below(places.length)], ad = adjs[r.below(adjs.length)];
        boolean many = r.pct(50);
        List<String[]> S = new ArrayList<>(), O = new ArrayList<>(), V = new ArrayList<>(), PP = new ArrayList<>();
        np(S, ag, -1, false, true, 0);
        np(O, th, ad, many, true, ACC);
        int[] vf = word(vb);
        String vg = Lexicon.GLOSS[vb];
        if (past && morph != ISOLATING) { vf = attach(vf, affix(PAST), prefix); vg = prefix ? "PAST-" + vg : vg + "-PAST"; }
        V.add(new String[] {render(vf), vg});
        if (past && morph == ISOLATING) V.add(prefix ? 0 : 1, new String[] {render(affix(PAST)), "PAST"});
        List<String[]> place = new ArrayList<>();
        np(place, pl, -1, false, true, 0);
        String[] adp = {render(affix(LOC)), "at"};
        if (!post) PP.add(adp);
        PP.addAll(place);
        if (post) PP.add(adp);
        List<String[]> all = new ArrayList<>();
        String ord = ORDER[order];
        boolean vo = ord.indexOf('V') < ord.indexOf('O');
        for (char ch : ord.toCharArray()) {
            if (ch == 'V' && !vo) all.addAll(PP);
            all.addAll(ch == 'S' ? S : ch == 'O' ? O : V);
        }
        if (vo) all.addAll(PP);
        StringBuilder a = new StringBuilder(), b = new StringBuilder();
        for (String[] x : all) {
            a.append(a.length() > 0 ? " " : "").append(x[0]);
            b.append(b.length() > 0 ? " " : "").append(x[1]);
        }
        String sent = cap(a.toString()) + ".";
        String eng = "the " + Lexicon.GLOSS[ag] + (past ? " " + pastTense(Lexicon.GLOSS[vb]) : " " + Lexicon.GLOSS[vb] + "s") + " the "
                + Lexicon.GLOSS[ad] + " " + Lexicon.GLOSS[th] + (many ? (th == Lexicon.of("deer") || th == Lexicon.of("fish") ? "" : "s") : "")
                + " by the " + Lexicon.GLOSS[pl];
        return new String[] {sent, b.toString(), eng};
    }

    /** Past tense of the few verbs used in sample sentences. */
    private static String pastTense(String v) {
        return switch (v) { case "see" -> "saw"; case "kill" -> "killed"; case "find" -> "found"; case "carry" -> "carried";
            case "love" -> "loved"; default -> v + "ed"; };
    }

    // =====================================================================================
    //  DESCRIBING AND COMPARING
    // =====================================================================================
    /** Which sounds the language's words actually use now. */
    public String inventory() {
        boolean[] has = new boolean[N_ALL];
        for (int c = 0; c < Lexicon.N; c++) for (int s : word(c)) has[s] = true;
        for (int k = 0; k < NAFF; k++) for (int s : affix(k)) has[s] = true;
        StringBuilder cs = new StringBuilder(), vs = new StringBuilder();
        int nc = 0, nv = 0;
        for (int s = 0; s < N_ALL; s++) {
            if (!has[s]) continue;
            if (vowel(s)) { vs.append(vs.length() > 0 ? " " : "").append(rom[s]); nv++; }
            else { cs.append(cs.length() > 0 ? " " : "").append(rom[s]); nc++; }
        }
        return nc + " consonants (" + cs + "), " + nv + " vowels (" + vs + ")";
    }

    /** Syllable shape read off the words: "(C)(C)V(C)". */
    public String syllable() {
        int maxOn = 0, maxCoda = 0;
        boolean vInit = false;
        for (int c = 0; c < Lexicon.N; c++) {
            int[] f = word(c);
            int k = 0;
            while (k < f.length && !vowel(f[k])) k++;
            if (k == 0) vInit = true;
            maxOn = Math.max(maxOn, k);
            int e = 0;
            while (e < f.length && !vowel(f[f.length - 1 - e])) e++;
            maxCoda = Math.max(maxCoda, e);
        }
        StringBuilder sb = new StringBuilder();
        for (int k = 0; k < maxOn; k++) sb.append(vInit || k > 0 ? "(C)" : "C");
        sb.append("V");
        for (int k = 0; k < maxCoda; k++) sb.append("(C)");
        return sb.toString();
    }

    /** One line of grammar. */
    public String grammar() {
        String nm = nameStyle == N_COMPOUND ? "two words joined" : nameStyle == N_ONE ? "one word" : "name-only roots";
        return ORDER[order] + ", " + (post ? "postpositions" : "prepositions") + ", " + (genFirst ? "owner before owned" : "owned before owner")
                + ", " + (adjFirst ? "adjective first" : "adjective after") + "; " + MORPH[morph].substring(0, MORPH[morph].indexOf(':'))
                + (morph == ISOLATING ? "" : prefix ? " with prefixes" : " with suffixes")
                + (acc ? ", object marked" : "") + (article > 0 ? ", has \"the\"" : "") + (past ? "" : ", no past tense")
                + "; names: " + nm + (femEnd ? ", girls' names end in -" + render(affix(FEM)) : "")
                + ", second name " + BYNAME[byname];
    }

    /** Share of basic words that come down from the same word (cognates), 0..100. */
    public int cognates(Language o) {
        int same = 0;
        for (int c = 0; c < Lexicon.N; c++) if (cognate(c, o)) same++;
        return same * 100 / Lexicon.N;
    }

    /** Share of basic words a speaker of one would still recognise in the other (cognate and close in sound), 0..100. */
    public int shared(Language o) {
        int same = 0;
        for (int c = 0; c < Lexicon.N; c++) {
            int[] a = word(c), b = o.word(c);
            if (cognate(c, o) && dist(a, b) * 2 <= Math.max(a.length, b.length)) same++;
        }
        return same * 100 / Lexicon.N;
    }

    /** Do both words for c come down from one ancestor's word? */
    boolean cognate(int c, Language o) {
        Language a = this, b = o;
        // find who coined each word
        Language ca = coiner(a, c), cb = coiner(b, c);
        return ca == cb;
    }

    /** The language that coined the word for meaning c as l has it (following loans back to their donor). */
    private static Language coiner(Language l, int c) {
        while (l.parent != null && !l.replaced.get(c)) l = l.parent;
        if (l.loanFrom != null && l.loanFrom[c] != null) return coiner(l.loanFrom[c], c);   // a loanword comes down from the donor's word
        return l;
    }

    /** Do this language and o share the word for c by descent? */
    boolean cognateWith(int c, Language o) { return cognate(c, o); }

    /** Has donor any word this language could take over (one not already cognate)? */
    public boolean canBorrow(Language donor) {
        if (donor == this) return false;
        for (int c = 0; c < Lexicon.N; c++) if (borrowable(c) > 0 && !cognate(c, donor)) return true;
        return false;
    }

    /** How many of this language's basic words are loans (its own or its ancestors'). */
    public int loanCount() {
        int n = 0;
        for (int c = 0; c < Lexicon.N; c++) {
            Language l = this;
            while (l.parent != null && !l.replaced.get(c)) l = l.parent;
            if (l.loanFrom != null && l.loanFrom[c] != null) n++;
        }
        return n;
    }

    /** The nearest common ancestor, or null if unrelated. */
    public Language common(Language o) {
        for (Language a = this; a != null; a = a.parent)
            for (Language b = o; b != null; b = b.parent) if (a == b) return a;
        return null;
    }

    /** Edit (Levenshtein) distance between two words' sounds. */
    static int dist(int[] a, int[] b) {
        int[] prev = new int[b.length + 1], cur = new int[b.length + 1];
        for (int j = 0; j <= b.length; j++) prev[j] = j;
        for (int i = 1; i <= a.length; i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length; j++)
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + (a[i - 1] == b[j - 1] ? 0 : 1));
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length];
    }

    // =====================================================================================
    //  HASHING
    // =====================================================================================
    public static long mix(long a, long b) {
        long z = a * 0x9E3779B97F4A7C15L + b;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** A little stream of hash numbers (SplitMix64): never touches the world's random numbers. */
    static final class Mix {
        private long s;
        Mix(long seed) { s = seed; }
        /** The next 64-bit number (SplitMix64). */
        long next() {
            long z = (s += 0x9E3779B97F4A7C15L);
            z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
            z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
            return z ^ (z >>> 31);
        }
        /** 0..n-1. */
        int below(int n) { return (int) Long.remainderUnsigned(next(), n); }
        /** True with chance p %. */
        boolean pct(int p) { return below(100) < p; }
        /** An index drawn by weight (0 if all weights are 0). */
        int pick(int[] w) {
            int tot = 0;
            for (int x : w) tot += x;
            if (tot <= 0) return 0;
            int r = below(tot);
            for (int k = 0; k < w.length; k++) { r -= w[k]; if (r < 0) return k; }
            return w.length - 1;
        }
    }
}
