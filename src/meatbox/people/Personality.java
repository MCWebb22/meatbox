package meatbox.people;

import meatbox.body.Genes;
import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;

import static meatbox.core.Config.*;

/**
 * =============================================================================
 *  PERSONALITY  -  each person's five scales, their type and variant.
 * =============================================================================
 *  w.pers[p * NAX + AX_x] holds five scales, 0..255, split at 128 (16Personalities'
 *  model, see Types):
 *
 *      AX_E  Energy    < 128 Introverted (I)   >= 128 Extraverted (E)
 *      AX_N  Mind      < 128 Observant (S)     >= 128 iNtuitive (N)
 *      AX_T  Nature    < 128 Feeling (F)       >= 128 Thinking (T)
 *      AX_J  Tactics   < 128 Prospecting (P)   >= 128 Judging (J)
 *      AX_A  Identity  < 128 Turbulent (-T)    >= 128 Assertive (-A)
 *
 *  So a person is one of 16 types in one of 2 variants (32 in all), and how far
 *  from 128 each scale sits says how strongly (an ISTJ at 60 on Energy is far more
 *  reserved than one at 120). Behaviour reads both the type (Types table) and the
 *  scale strengths (needs, mood, stress).
 *
 *  WHERE IT COMES FROM
 *   - founders: drawn from population averages chosen to give the MBTI Manual's
 *     US frequencies [src~ MBTI Manual 1998]: E 49 %, S 73 %, J 54 %; Thinking
 *     56 % of men and 25 % of women. Identity leans on the anxiety and mood genes
 *     (Genes G_ANXIETY, G_MOOD), because Turbulent ~ Big Five neuroticism.
 *   - children: half the parents' average departure from the mean (heritability
 *     about 0.45, twin studies of the MBTI scales [src~ Bouchard et al. 1998])
 *     plus fresh variation. Siblings differ.
 *   - with age (read live, not stored): people grow more Assertive and more
 *     Judging from 20 to 60, the "maturity principle" [src~ Roberts et al. 2006],
 *     and childhood bereavement (w.ace) leaves them more Turbulent.
 *
 *  Random numbers come from w.persRng, the personalities' own generator, so
 *  adding personalities did not move a single draw of w.rng.
 */
public final class Personality {
    private Personality() {}

    /** -Dmeatbox.personality=off : everyone acts as a neutral type, for comparison runs. Must reproduce the old world exactly. */
    public static final boolean OFF = "off".equals(System.getProperty("meatbox.personality"));

    public static final int AX_E = 0, AX_N = 1, AX_T = 2, AX_J = 3, AX_A = 4, NAX = 5;
    public static final String[] AX_NAME = {"Energy", "Mind", "Nature", "Tactics", "Identity"};
    public static final String[] LOW = {"Introverted", "Observant", "Feeling", "Prospecting", "Turbulent"};
    public static final String[] HIGH = {"Extraverted", "Intuitive", "Thinking", "Judging", "Assertive"};

    static final int SD = 40;                         // spread of a scale [tune]
    static final int MEAN_E = 0, MEAN_N = -25, MEAN_T_M = 6, MEAN_T_F = -27, MEAN_J = 4;   // offsets from 128 (frequencies above)
    static final int HERIT_PCT = 45;                  // [src~] share of the parents' departure passed on

    // =====================================================================================
    //  BIRTH
    // =====================================================================================
    /** A person with no known parents: drawn from the population. */
    public static void founder(World w, int p) {
        Rng r = w.persRng;
        int b = p * NAX;
        w.pers[b + AX_E] = scale(128 + MEAN_E + z(r, SD));
        w.pers[b + AX_N] = scale(128 + MEAN_N + z(r, SD));
        w.pers[b + AX_T] = scale(128 + (w.sex[p] == SEX_M ? MEAN_T_M : MEAN_T_F) + z(r, SD));
        w.pers[b + AX_J] = scale(128 + MEAN_J + z(r, SD));
        w.pers[b + AX_A] = scale(128 + genesA(w, p) + z(r, 34));
    }

    /** Child c of mother m and father f (f < 0: unknown, the population stands in). */
    public static void inherit(World w, int c, int m, int f) {
        Rng r = w.persRng;
        int cb = c * NAX;
        for (int ax = 0; ax < NAX; ax++) {
            int mean = mean(w, c, ax);
            int dm = (w.pers[m * NAX + ax] & 0xFF) - mean(w, m, ax);
            int df = f >= 0 ? (w.pers[f * NAX + ax] & 0xFF) - mean(w, f, ax) : 0;
            int v = mean + (dm + df) / 2 * HERIT_PCT / 100 + z(r, ax == AX_A ? 30 : 37);
            if (ax == AX_A) v += genesA(w, c) / 2;     // the child's own anxiety and mood genes
            w.pers[cb + ax] = scale(v);
        }
    }

    /** The population mean of a scale for someone of p's sex. */
    static int mean(World w, int p, int ax) {
        return 128 + switch (ax) {
            case AX_E -> MEAN_E; case AX_N -> MEAN_N; case AX_J -> MEAN_J;
            case AX_T -> w.sex[p] == SEX_M ? MEAN_T_M : MEAN_T_F;
            default -> 0;
        };
    }

    /** Identity from the genes: anxious, low-mood liabilities pull toward Turbulent. */
    static int genesA(World w, int p) {
        int lb = p * Genes.NFAM;
        return -((w.liab[lb + Genes.G_ANXIETY] & 0xFF) - 128) / 2 - ((w.liab[lb + Genes.G_MOOD] & 0xFF) - 128) / 4;
    }

    /** About normal: the sum of four uniforms, scaled to standard deviation sd. */
    static int z(Rng r, int sd) {
        int s = r.below(1000) + r.below(1000) + r.below(1000) + r.below(1000) - 1998;   // sd ~ 577
        return s * sd / 577;
    }

    /** A stored scale value, kept in 1..255. */
    static byte scale(int v) { return (byte) Math.max(1, Math.min(255, v)); }

    // =====================================================================================
    //  READING IT
    // =====================================================================================
    /** The scale as it is today: stored value, plus age and childhood loss. 0..255. */
    public static int eff(World w, int p, int ax) {
        int v = w.pers[p * NAX + ax] & 0xFF;
        if (ax == AX_A || ax == AX_J) {
            int y = Config.years(w.age[p]);
            int grown = Math.max(0, Math.min(40, y - 20));          // 20..60
            v += ax == AX_A ? grown / 4 : grown / 6;                  // up to +10 Assertive, +6 Judging
            if (ax == AX_A) v -= Math.min(5, w.ace[p]) * 6;           // each childhood bereavement
        }
        return Math.max(0, Math.min(255, v));
    }

    /** -128..127: how far to the high side (E, N, T, J, A) a scale sits today. */
    public static int lean(World w, int p, int ax) { return eff(w, p, ax) - 128; }

    /** Does p sit on the high side (E, N, T, J or A) of scale ax today? */
    public static boolean high(World w, int p, int ax) { return eff(w, p, ax) >= 128; }

    /** p's Myers-Briggs type as an index into Types.ALL. */
    public static int typeIndex(World w, int p) {
        return Types.index(high(w, p, AX_E), high(w, p, AX_N), high(w, p, AX_T), high(w, p, AX_J));
    }

    /** p's type today (NEUTRAL when personality is turned off). */
    public static Types.Type type(World w, int p) { return OFF ? Types.NEUTRAL : Types.ALL[typeIndex(w, p)]; }

    /** Is p Assertive (rather than Turbulent) today? */
    public static boolean assertive(World w, int p) { return high(w, p, AX_A); }

    /** Their variant (type plus Assertive or Turbulent) and its extra leans. */
    public static Types.Variant variant(World w, int p) { return Types.variant(type(w, p), assertive(w, p)); }

    /** 0..100: how Turbulent (100 = very). */
    public static int turbulence(World w, int p) { if (OFF) return 50; return Math.max(0, Math.min(100, (176 - eff(w, p, AX_A)) * 100 / 128)); }

    /** "ISTJ-A". */
    public static String code(World w, int p) { return type(w, p).code() + (assertive(w, p) ? "-A" : "-T"); }

    /** 0 Confident Individualism, 1 People Mastery, 2 Constant Improvement, 3 Social Engagement. */
    public static int strategy(World w, int p) { return (high(w, p, AX_E) ? 1 : 0) + (assertive(w, p) ? 0 : 2); }

    /** "Extraverted 71 %" style: the side and how strongly (50..100 %). */
    public static String scaleText(World w, int p, int ax) {
        int v = eff(w, p, ax);
        boolean hi = v >= 128;
        int pct = 50 + Math.abs(v - 128) * 50 / 128;
        return (hi ? HIGH[ax] : LOW[ax]) + " " + pct + "%";
    }

    /** A short paragraph: type, variant, role, strategy, scales, functions and how they act. */
    public static String describe(World w, int p) {
        Types.Type t = type(w, p);
        boolean a = assertive(w, p);
        int st = strategy(w, p);
        StringBuilder sb = new StringBuilder();
        sb.append(code(w, p)).append("  ").append(a ? "Assertive " : "Turbulent ").append(t.nick())
          .append("  (").append(t.roleName()).append(", ").append(Types.STRATEGY[st]).append(")\n");
        for (int ax = 0; ax < NAX; ax++) sb.append(ax == 0 ? "  " : ", ").append(scaleText(w, p, ax));
        sb.append("\n  Functions: ").append(String.join(" > ", t.stack())).append("   under heavy stress: ").append(Types.GRIP_WHAT[t.grip()]).append('\n');
        sb.append("  ").append(t.acts()).append('\n');
        sb.append("  Strengths: ").append(String.join(", ", t.strengths())).append('\n');
        sb.append("  Weaknesses: ").append(String.join(", ", t.weaknesses())).append('\n');
        sb.append("  ").append(Types.STRATEGY[st]).append(": ").append(Types.STRATEGY_WHAT[st]).append('\n');
        Types.Variant v = variant(w, p);
        if (!v.note().isEmpty()) sb.append("  As ").append(a ? "an Assertive " : "a Turbulent ").append(t.nick()).append(": ").append(v.note()).append('\n');
        return sb.toString();
    }
}
