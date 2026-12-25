package meatbox.lang;

/**
 * =============================================================================
 *  LEXICON  -  the meanings every language has a word for.
 * =============================================================================
 *  Mostly the basic, slow-changing vocabulary linguists use to compare
 *  languages (the Swadesh list), plus the words names and sentences are built
 *  from. Each language makes up its own word for each meaning (Language.word);
 *  a daughter language keeps its mother's words, changed by its sound laws,
 *  except for the few it replaces.
 *
 *  NAME marks the meanings that go into personal names: worldwide, names are
 *  built from animals, strength, light, weapons, land and kin [src~ Alford
 *  1988, Naming and Identity: a cross-cultural study of 60 societies].
 */
public final class Lexicon {
    private Lexicon() {}

    public static final int NOUN = 0, VERB = 1, ADJ = 2;

    // meanings the code uses by number
    public static final int PERSON = 0, MAN = 1, WOMAN = 2, CHILD = 3, SON = 4, DAUGHTER = 5, PEOPLE = 6,
            CHIEF = 7, SPEECH = 8, LAND = 9, HUNTER = 10;

    public static final String[] GLOSS = {
            "person", "man", "woman", "child", "son", "daughter", "people", "chief", "speech", "land", "hunter",
            "mother", "father", "friend", "enemy", "spirit", "ancestor", "god",
            "water", "river", "lake", "hill", "stone", "tree", "wood", "forest", "fire", "sun", "moon", "star",
            "sky", "rain", "snow", "wind", "earth", "field", "grain", "path", "house", "hearth",
            "deer", "wolf", "bear", "boar", "horse", "dog", "bird", "eagle", "fish", "snake", "meat", "bone",
            "blood", "hand", "eye", "heart", "spear", "knife", "bow", "shield",
            "see", "go", "come", "eat", "give", "kill", "love", "find", "carry", "make", "sleep", "die",
            "big", "small", "old", "new", "red", "black", "white", "strong", "good", "far", "high", "bright",
            "swift", "wise", "bold", "true"};

    public static final byte[] POS = new byte[GLOSS.length];
    public static final boolean[] NAME = new boolean[GLOSS.length];
    public static final int N = GLOSS.length;

    static {
        String verbs = " see go come eat give kill love find carry make sleep die ";
        String adjs = " big small old new red black white strong good far high bright swift wise bold true ";
        String names = " friend spirit god water river lake hill stone tree fire sun moon star sky rain snow wind earth"
                + " deer wolf bear boar horse eagle fish snake heart spear bow shield"
                + " big old red black white strong good high bright swift wise bold true ";
        for (int c = 0; c < N; c++) {
            String g = " " + GLOSS[c] + " ";
            POS[c] = (byte) (verbs.contains(g) ? VERB : adjs.contains(g) ? ADJ : NOUN);
            NAME[c] = names.contains(g);
        }
    }

    /** The meaning number of a gloss ("water"); fails loudly if there is none. */
    public static int of(String gloss) {
        for (int c = 0; c < N; c++) if (GLOSS[c].equals(gloss)) return c;
        throw new IllegalArgumentException(gloss);
    }

    /** Meanings of one part of speech that go into names. */
    static int[] nameWords(int pos) {
        int n = 0;
        for (int c = 0; c < N; c++) if (NAME[c] && POS[c] == pos) n++;
        int[] out = new int[n];
        n = 0;
        for (int c = 0; c < N; c++) if (NAME[c] && POS[c] == pos) out[n++] = c;
        return out;
    }
}
