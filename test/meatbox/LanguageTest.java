package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.lang.Language;
import meatbox.lang.Lexicon;
import meatbox.lang.Phon;
import meatbox.lang.Speech;
import meatbox.lang.Talk;
import meatbox.people.Names;

/**
 * =============================================================================
 *  LANGUAGE TEST  -  made-up languages have structure, descend, and name people
 * =============================================================================
 *  1. 300 root languages: words are never empty and only use letters, every
 *     language spells its sounds unambiguously enough to read back, word
 *     orders come out with roughly the world's frequencies (SOV and SVO most).
 *  2. Structure, not noise: within one language, words share its sounds and
 *     syllable shapes; two unrelated languages have no cognates.
 *  3. Descent: after 8 changes a daughter keeps most of its mother's basic
 *     words as cognates, and still sounds like her more than an unrelated one.
 *  4. Same seed, same language, word for word.
 *  5. Loanwords: a borrowed word is said with the borrower's sounds and
 *     counts as cognate with its source.
 *  6. A fixed-seed world, 220 years: everyone alive has a name in letters,
 *     our speech has changed, and every band speaks a language of the world;
 *     everyone has a mother tongue, incomers are learning ours, children of
 *     incomer mothers speak her tongue too.
 *
 *  Run with  test.sh  /  test.bat . Exit 0 = pass.
 */
public final class LanguageTest {
    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static boolean letters(String s) {
        if (s.isEmpty()) return false;
        for (char c : s.toCharArray()) if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '\'' || c == ' ' || c == '-')) return false;
        return true;
    }

    public static void main(String[] args) {
        System.out.println("300 root languages:");
        int[] order = new int[6];
        boolean words = true, spelled = true, names = true;
        String bad = "";
        for (int k = 0; k < 300; k++) {
            Language l = new Language(k, Language.mix(99, k), 0);
            for (int c = 0; c < Lexicon.N; c++) if (!letters(l.w(c))) { words = false; bad = l.name + " " + Lexicon.GLOSS[c] + "=" + l.w(c); }
            for (int s = 0; s < 64; s++) {
                String g = l.given(s * 1013, (s & 1) == 1);
                if (!letters(g) || !Character.isUpperCase(g.charAt(g.charAt(0) == '\'' ? 1 : 0))) { names = false; bad = g; }
            }
            if (!letters(l.name)) spelled = false;
            order[java.util.Arrays.asList(Language.ORDER).indexOf(l.grammar().substring(0, 3))]++;
        }
        check(words, "every word is made of letters" + (words ? "" : ": " + bad));
        check(names, "every name is made of letters and starts with a capital" + (names ? "" : ": " + bad));
        check(spelled, "every language's name is made of letters");
        check(order[0] + order[1] > 210 && order[0] > 90 && order[1] > 90 && order[4] + order[5] < 20,
                "word orders like the world's: SOV " + order[0] + " SVO " + order[1] + " VSO " + order[2] + " VOS " + order[3] + " OVS " + order[4] + " OSV " + order[5]);

        System.out.println("structure:");
        Language a = new Language(0, Language.mix(5, 1), 0), b = new Language(1, Language.mix(5, 2), 0);
        check(a.common(b) == null && a.cognates(b) == 0, "two root languages share no cognates");
        check(!a.inventory().equals(b.inventory()) || !a.grammar().equals(b.grammar()), "two root languages differ in sounds or grammar");
        int within = 0, across = 0;
        for (int c = 0; c < 40; c++) {
            within += sharedLetters(a.w(c), a.w(c + 40));
            across += sharedLetters(a.w(c), b.w(c + 40));
        }
        check(within > across, "a language's words share its sounds (" + within + " letters in common within, " + across + " across)");
        String[] s = a.sentence(7);
        check(s[0].split(" ").length >= 4 && s[1].split(" ").length == s[0].split(" ").length,
                "a sample sentence has a gloss for every word: " + s[0] + " / " + s[1]);

        System.out.println("descent:");
        Language d = a;
        for (int g = 1; g <= 8; g++) d = d.fork(10 + g, Language.mix(77, g), g * 3650, g % 3 == 0 ? Language.F_WORDS : Language.F_SOUND);
        check(d.common(a) == a, "a daughter's ancestor is her mother");
        check(d.cognates(a) >= 70, "after 8 changes " + d.cognates(a) + " % of basic words are still cognate");
        check(d.shared(a) > d.shared(b), "she sounds like her mother (" + d.shared(a) + " %) more than a stranger (" + d.shared(b) + " %)");
        check(!d.w(Lexicon.of("water")).equals(a.w(Lexicon.of("water"))) || !d.w(Lexicon.of("fire")).equals(a.w(Lexicon.of("fire")))
                || !d.w(Lexicon.of("man")).equals(a.w(Lexicon.of("man"))), "some basic words changed");

        System.out.println("determinism:");
        Language a2 = new Language(0, Language.mix(5, 1), 0);
        boolean same = a2.name.equals(a.name) && a2.grammar().equals(a.grammar());
        for (int c = 0; c < Lexicon.N; c++) same &= a2.w(c).equals(a.w(c));
        check(same, "the same seed makes the same language");

        System.out.println("loanwords:");
        Language borrower = b.borrow(50, Language.mix(31, 1), 0, a);
        int loans = 0, alien = 0;
        boolean[] own = new boolean[Phon.N_ALL];
        for (int c = 0; c < Lexicon.N; c++) for (int x : b.word(c)) own[x] = true;
        for (int c = 0; c < Lexicon.N; c++) if (!borrower.w(c).equals(b.w(c))) { loans++; for (int x : borrower.word(c)) if (!own[x] && Phon.vowel(x) == false) alien++; }
        check(loans >= 1 && loans <= 3 && borrower.loanCount() == loans, loans + " words borrowed from an unrelated language: " + borrower.change);
        check(borrower.cognates(a) > 0 && b.cognates(a) == 0, "a loanword counts as cognate with its source (" + borrower.cognates(a) + " %)");
        check(alien == 0, "loanwords are said with the borrower's own consonants");
        check(!b.canBorrow(b) && b.canBorrow(a), "a language cannot borrow from itself, but can from another");

        System.out.println("a world, 220 years:");
        World w = Main.newWorld(Main.FIXED_SEED);
        Sim sim = new Sim(w);
        check(w.langs.size() > 1, w.langs.size() + " languages at the start (roots and the groups' speech)");
        check(Speech.group(w, 0).common(Speech.group(w, -1)) != null, "the first neighbouring band speaks a cousin of our language");
        for (int day = 0; day < 220 * 365; day++) sim.day();
        boolean named = true;
        String who = "";
        for (int p = 0; p < w.popHi; p++) if (w.alive[p] && !letters(Names.full(w, p))) { named = false; who = Names.full(w, p); }
        check(!Speech.ON || named, "everyone alive has a name in letters" + (named ? "" : ": " + who));
        check(w.langChanges > 0 && !w.langLog.isEmpty(), w.langChanges + " changes in all; our speech changed " + w.langLog.size() + " times");
        boolean known = true;
        for (int g = 0; g < w.nBands; g++) if (w.bandAlive[g] && w.bandLang[g] >= w.langs.size()) known = false;
        check(known, "every living band speaks a language of the world");
        String rep = Speech.report(w);
        check(rep.contains("we speak " + Speech.group(w, -1).name), "the report names our language");

        System.out.println("who can talk to whom:");
        check(Talk.intel(w, w.usLang, w.usLang) == 100, "everyone understands their own language");
        int unrelated = -1;
        for (int g = 0; g < w.nBands; g++) if (w.bandAlive[g] && Speech.group(w, g).common(Speech.group(w, -1)) == null && Speech.group(w, g).loanCount() + Speech.group(w, -1).loanCount() == 0) unrelated = g;
        check(unrelated < 0 || Talk.groups(w, -1, unrelated) == 0, "an unrelated language is not understood");
        int incomers = 0, learning = 0, valid = 0, alive = 0, mixedKids = 0, heritageKids = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            alive++;
            if (w.tongue[p] >= 0 && w.tongue[p] < w.langs.size() && w.tongue2[p] < w.langs.size()) valid++;
            if (w.tongue[p] != w.usLang && Talk.intel(w, w.tongue[p], w.usLang) < 80) { incomers++; if (w.tongue2[p] == w.usLang && w.fluent2[p] > 0) learning++; }
            int m = w.mother[p];
            if (w.origin[p] == 0 && m != World.NOBODY && w.alive[m] && w.serial[m] == w.momSerial[p] && w.tongue[m] != w.usLang
                    && Talk.intel(w, w.tongue[m], w.usLang) < 80 && w.age[p] < 10 * 365) { mixedKids++; if (w.tongue2[p] >= 0) heritageKids++; }
        }
        check(valid == alive, "everyone alive has a mother tongue of the world");
        check(learning == incomers, learning + " of " + incomers + " who grew up on another tongue are learning ours");
        check(mixedKids == 0 || heritageKids * 2 >= mixedKids, heritageKids + " of " + mixedKids + " young children of incomer mothers also speak her tongue");
        check(rep.contains("can we talk with them?"), "the report says how well we understand each band");
        int me = -1;
        for (int p = 0; p < w.popHi && me < 0; p++) if (w.alive[p]) me = p;
        check(me < 0 || Talk.person(w, me, me) == 100, "a person understands themselves");

        if (fails > 0) { System.out.println("FAIL: " + fails + " language checks"); System.exit(1); }
        System.out.println("PASS: language");
    }

    static int sharedLetters(String x, String y) {
        int n = 0;
        for (char c : x.toCharArray()) if (y.indexOf(c) >= 0) n++;
        return n;
    }
}
