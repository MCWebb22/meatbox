package meatbox.lang;

/**
 * =============================================================================
 *  PHON  -  the sounds any language can pick from, and what each one is like.
 * =============================================================================
 *  Words are kept as arrays of sound numbers, not letters, so that sound
 *  changes can work on what a sound IS (a voiceless stop between two vowels,
 *  a k before a front vowel) the way real sound laws do. Letters only come in
 *  at the end, through each language's own spelling (Language.rom).
 *
 *  Consonants 0..28 by place and manner; vowels 32..39 by height, frontness
 *  and rounding, and their long forms 40..47.
 *
 *  FREQ is how often a sound turns up in the world's languages, in % of
 *  languages [src~ PHOIBLE 2.0, Moran & McCloy 2019: m 96, k 90, j 90, p 86,
 *  w 82, n 78, t 68, s 66, l 68, b 63, h 56, g 56, d 55, ŋ 63 ...].
 */
public final class Phon {
    private Phon() {}

    // places
    public static final int LAB = 0, TH = 1, ALV = 2, POST = 3, PAL = 4, VEL = 5, UVU = 6, GLOT = 7;
    // manners
    public static final int STOP = 0, FRIC = 1, AFF = 2, NAS = 3, LAT = 4, RHO = 5, GLIDE = 6;

    public static final int P = 0, B = 1, T = 2, D = 3, K = 4, G = 5, Q = 6, GS = 7,
            F = 8, V = 9, THF = 10, DH = 11, S = 12, Z = 13, SH = 14, ZH = 15, X = 16, GH = 17, H = 18,
            TS = 19, CH = 20, J = 21, M = 22, N = 23, NY = 24, NG = 25, L = 26, R = 27, W = 28, Y = 29;
    public static final int NC = 30;

    public static final int A = 32, E = 33, I = 34, O = 35, U = 36, AE = 37, OE = 38, UE = 39;
    public static final int NV = 8, LONG = 8;            // a long vowel is its short one + LONG
    public static final int N_ALL = 48;

    /** A rough sound name, for the report's inventory line. */
    public static final String[] IPA = new String[N_ALL];
    static final int[] PLACE = new int[NC], MANNER = new int[NC];
    static final boolean[] VOICED = new boolean[NC];
    /** % of the world's languages that have this consonant. */
    static final int[] FREQ = new int[NC];
    /** Vowel height 0 low .. 2 high, frontness 0 back .. 2 front, rounded. */
    static final int[] HEIGHT = new int[NV], FRONT = new int[NV];
    static final boolean[] ROUND = new boolean[NV];

    static {
        c(P, "p", LAB, STOP, false, 86);   c(B, "b", LAB, STOP, true, 63);
        c(T, "t", ALV, STOP, false, 68);   c(D, "d", ALV, STOP, true, 55);
        c(K, "k", VEL, STOP, false, 90);   c(G, "g", VEL, STOP, true, 56);
        c(Q, "q", UVU, STOP, false, 12);   c(GS, "ʔ", GLOT, STOP, false, 38);
        c(F, "f", LAB, FRIC, false, 43);   c(V, "v", LAB, FRIC, true, 26);
        c(THF, "θ", TH, FRIC, false, 4);   c(DH, "ð", TH, FRIC, true, 4);
        c(S, "s", ALV, FRIC, false, 66);   c(Z, "z", ALV, FRIC, true, 30);
        c(SH, "ʃ", POST, FRIC, false, 37); c(ZH, "ʒ", POST, FRIC, true, 16);
        c(X, "x", VEL, FRIC, false, 20);   c(GH, "ɣ", VEL, FRIC, true, 17);
        c(H, "h", GLOT, FRIC, false, 56);
        c(TS, "ts", ALV, AFF, false, 20);  c(CH, "tʃ", POST, AFF, false, 41); c(J, "dʒ", POST, AFF, true, 27);
        c(M, "m", LAB, NAS, true, 96);     c(N, "n", ALV, NAS, true, 78);
        c(NY, "ɲ", PAL, NAS, true, 42);    c(NG, "ŋ", VEL, NAS, true, 63);
        c(L, "l", ALV, LAT, true, 68);     c(R, "r", ALV, RHO, true, 44);
        c(W, "w", LAB, GLIDE, true, 82);   c(Y, "j", PAL, GLIDE, true, 90);
        v(A, "a", 0, 1, false); v(E, "e", 1, 2, false); v(I, "i", 2, 2, false); v(O, "o", 1, 0, true);
        v(U, "u", 2, 0, true);  v(AE, "æ", 0, 2, false); v(OE, "ø", 1, 2, true); v(UE, "y", 2, 2, true);
        for (int k = 0; k < NV; k++) IPA[A + k + LONG] = IPA[A + k] + "ː";
    }

    /**
     * Defines consonant `id`: IPA symbol, place, manner, voicing and how common it is in the world's languages.
     */
    private static void c(int id, String ipa, int place, int manner, boolean voiced, int freq) {
        IPA[id] = ipa; PLACE[id] = place; MANNER[id] = manner; VOICED[id] = voiced; FREQ[id] = freq;
    }

    /** Defines vowel `id`: IPA symbol, height, frontness, rounding. */
    private static void v(int id, String ipa, int height, int front, boolean round) {
        IPA[id] = ipa; HEIGHT[id - A] = height; FRONT[id - A] = front; ROUND[id - A] = round;
    }

    /** Is sound s a vowel? */
    public static boolean vowel(int s) { return s >= A; }
    /** Is sound s a long vowel? */
    public static boolean longV(int s) { return s >= A + LONG; }
    /** The short form of vowel s (other sounds unchanged). */
    public static int shortOf(int s) { return s >= A + LONG ? s - LONG : s; }
    /** The long form of short vowel s (other sounds unchanged). */
    public static int longOf(int s) { return s >= A && s < A + LONG ? s + LONG : s; }
    /** Is s a front vowel? */
    public static boolean front(int s) { return vowel(s) && FRONT[shortOf(s) - A] == 2; }
    /** Is s a high (close) vowel? */
    public static boolean high(int s) { return vowel(s) && HEIGHT[shortOf(s) - A] == 2; }
    /** Is s a back vowel? */
    public static boolean back(int s) { return vowel(s) && FRONT[shortOf(s) - A] == 0; }
    /** Place of articulation of consonant s. */
    public static int place(int s) { return PLACE[s]; }
    /** Manner of articulation of consonant s. */
    public static int manner(int s) { return MANNER[s]; }
    /** Is consonant s voiced? */
    public static boolean voiced(int s) { return !vowel(s) && VOICED[s]; }
    /** Is s a stop (the glottal stop excluded)? */
    public static boolean stop(int s) { return !vowel(s) && MANNER[s] == STOP && s != GS; }
    /** Is s an obstruent (stop, fricative or affricate)? */
    public static boolean obstruent(int s) { return !vowel(s) && MANNER[s] <= AFF; }
    /** Is s a sonorant consonant (nasal, liquid, glide)? */
    public static boolean sonorant(int s) { return !vowel(s) && MANNER[s] >= NAS; }
    /** Is s l or r? */
    public static boolean liquid(int s) { return s == L || s == R; }

    /** The same consonant, voiced or not (if there is one). */
    public static int voice(int s, boolean on) {
        for (int c = 0; c < NC; c++)
            if (PLACE[c] == PLACE[s] && MANNER[c] == MANNER[s] && VOICED[c] == on && c != GS && s != GS) return c;
        return s;
    }

    /** The front partner of a back vowel (a->æ, o->ø, u->y), keeping length. */
    public static int fronted(int s) {
        int b = shortOf(s), f = b == A ? AE : b == O ? OE : b == U ? UE : b;
        return longV(s) ? f + LONG : f;
    }
}
