package meatbox.people;

import meatbox.core.World;
import meatbox.people.Cultures.Family;
import meatbox.people.Cultures.Member;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  NAMES  -  who is called what, by their people's tradition and their era.
 * =============================================================================
 *  The catalogue is NameLists (7,000+ names in 301 traditions, collected from
 *  behindthename.com plus hand-added ancient ones) grouped into families with
 *  dates by Cultures. Each person keeps:
 *
 *      w.given[p]    their given name (an index into NAME)
 *      w.fam[p]      the family of traditions they belong to (and name their children in)
 *      w.byGiven[p]  the parent their second name comes from (an index into NAME, or NONE)
 *
 *  Who belongs where:
 *    - founders and most children: the tribe's family (w.tribeFam)
 *    - someone who married in or joined from a neighbouring band: that band's
 *      family (w.bandFam), and their children may be named in it too: a child of
 *      a mother from another tradition takes her tradition one time in three
 *
 *  How a child is named, in order:
 *    1. after a grandparent of the same sex, in the family's share of cases
 *       (Cultures grandPct: half of all Greek children, a third of Norse ones)
 *    2. otherwise from the names of the traditions in use this calendar year,
 *       skipping names that a living person of the same family and sex already
 *       has, when it can
 *
 *  NO RANDOM NUMBERS from w.rng: the choice comes from a hash of the name seed
 *  the world already draws (w.name) and the person's serial number. So naming
 *  never changes what happens in the world, only what people are called.
 */
public final class Names {
    private Names() {}

    public static final char NONE = 0xFFFF;

    /** Every name, its tradition, and whether it is masculine (m), feminine (f) or either (u). */
    public static final String[] NAME;
    public static final short[] TRAD;
    public static final byte[] SEX;
    /** Every tradition's key, and the names it lists for each sex (unisex in both). */
    public static final String[] KEY;
    static final int[][] MALE, FEMALE;
    static final Map<String, Integer> TRAD_OF = new HashMap<>();

    static {
        String[] lines = NameLists.LINES;
        KEY = new String[lines.length];
        MALE = new int[lines.length][];
        FEMALE = new int[lines.length][];
        List<String> names = new ArrayList<>();
        List<Integer> trad = new ArrayList<>();
        List<Byte> sex = new ArrayList<>();
        for (int t = 0; t < lines.length; t++) {
            String[] parts = (lines[t] + "|x").split("\\|", -1);
            KEY[t] = parts[0];
            TRAD_OF.put(parts[0], t);
            List<Integer> m = new ArrayList<>(), f = new ArrayList<>();
            for (int s = 0; s < 3; s++) {
                if (parts[s + 1].isEmpty()) continue;
                for (String n : parts[s + 1].split(",")) {
                    int id = names.size();
                    names.add(n);
                    trad.add(t);
                    sex.add((byte) "mfu".charAt(s));
                    if (s != 1) m.add(id);
                    if (s != 0) f.add(id);
                }
            }
            MALE[t] = m.stream().mapToInt(Integer::intValue).toArray();
            FEMALE[t] = f.stream().mapToInt(Integer::intValue).toArray();
        }
        NAME = names.toArray(new String[0]);
        TRAD = new short[NAME.length];
        SEX = new byte[NAME.length];
        for (int i = 0; i < NAME.length; i++) { TRAD[i] = (short) (int) trad.get(i); SEX[i] = sex.get(i); }
        for (Family fam : Cultures.ALL)
            for (Member mm : fam.members())
                if (!TRAD_OF.containsKey(mm.key())) throw new IllegalStateException("no names for " + mm.key() + " in " + fam.name());
    }

    /** The index of naming tradition `key`, or -1. */
    public static int trad(String key) { Integer t = TRAD_OF.get(key); return t == null ? -1 : t; }

    /** "ancient-scandinavian" -> "Ancient Scandinavian". */
    public static String label(String key) {
        StringBuilder sb = new StringBuilder();
        for (String part : key.split("-")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    // =====================================================================================
    //  WHICH TRADITIONS A FAMILY USES IN A GIVEN YEAR
    // =====================================================================================
    /** The members of family f in use in calendar year y; before the oldest, the oldest (a stand-in). */
    public static List<Member> inUse(int f, int year) {
        Family fam = Cultures.ALL.get(f);
        List<Member> out = new ArrayList<>();
        for (Member m : fam.members()) if (m.from() <= year && year < m.to()) out.add(m);
        if (!out.isEmpty()) return out;
        int oldest = fam.oldest();
        if (year < oldest) {
            for (Member m : fam.members()) if (m.from() == oldest) out.add(m);
            return out;
        }
        // a gap between members (e.g. after an old tradition ended): the latest one that ended
        Member best = null;
        for (Member m : fam.members()) if (m.to() <= year && (best == null || m.to() > best.to())) best = m;
        out.add(best);
        return out;
    }

    /** Is family f naming from a stand-in in year y (no record that old)? */
    public static boolean standIn(int f, int year) { return year < Cultures.ALL.get(f).oldest(); }

    /** All names of one sex that family f gives in year y. */
    public static int[] pool(int f, int year, boolean female) {
        List<Member> use = inUse(f, year);
        int n = 0;
        for (Member m : use) n += (female ? FEMALE : MALE)[trad(m.key())].length;
        if (n == 0) {                                    // a tradition with names of the other sex only
            for (Member m : Cultures.ALL.get(f).members()) n += (female ? FEMALE : MALE)[trad(m.key())].length;
            use = Cultures.ALL.get(f).members();
        }
        int[] out = new int[n];
        int k = 0;
        for (Member m : use) for (int id : (female ? FEMALE : MALE)[trad(m.key())]) out[k++] = id;
        return out;
    }

    // =====================================================================================
    //  THE TRIBE AND ITS NEIGHBOURS
    // =====================================================================================
    /**
     * The tribe's family: -Dmeatbox.culture=Norse (any family name, or "any" for the
     * whole world), else one of the European and Near Eastern families, by the seed.
     * Neighbouring bands: the first shares the tribe's family; the others are
     * families of the same region.
     */
    public static void pickTribe(World w) {
        String want = System.getProperty("meatbox.culture", "");
        List<Integer> fit = new ArrayList<>();
        for (Family f : Cultures.ALL)
            if (want.equals("any") || f.region() == Cultures.EUROPE || f.region() == Cultures.NEAR_EAST) fit.add(f.id());
        int chosen = want.isEmpty() || want.equals("any") ? -1 : Cultures.byName(want);
        long h = mix(w.seed ^ 0x6E616D6573L);
        w.tribeFam = chosen >= 0 ? chosen : fit.get((int) Long.remainderUnsigned(h, fit.size()));
        int region = Cultures.ALL.get(w.tribeFam).region();
        List<Integer> near = new ArrayList<>();
        for (Family f : Cultures.ALL) if (f.region() == region && f.id() != w.tribeFam) near.add(f.id());
        for (int b = 0; b < w.bandFam.length; b++) {
            h = mix(h + b);
            w.bandFam[b] = (byte) (b == 0 || near.isEmpty() ? w.tribeFam : near.get((int) Long.remainderUnsigned(h, near.size())));
        }
    }

    // =====================================================================================
    //  NAMING ONE PERSON
    // =====================================================================================
    /**
     * Name person p (again, if they already had a name): call once their mother,
     * father and origin are set. Draws nothing from w.rng.
     */
    public static void give(World w, int p) {
        long h = mix(((long) w.serial[p] << 16) ^ w.name[p] ^ w.seed);
        int year = meatbox.build.Research.year(w);
        boolean female = w.sex[p] == SEX_F;
        int mum = parentOf(w, p, true), dad = parentOf(w, p, false);
        // 1. which tradition
        int fam;
        if (w.origin[p] != 0) fam = w.bandFam[w.origin[p] - 1] & 0xFF;
        else if (mum != NOBODY && (w.fam[mum] & 0xFF) != w.tribeFam && (h & 3) == 0) fam = w.fam[mum] & 0xFF;
        else if (dad != NOBODY && (w.fam[dad] & 0xFF) != w.tribeFam && ((h >>> 2) & 3) == 0) fam = w.fam[dad] & 0xFF;
        else fam = w.tribeFam;
        w.fam[p] = (byte) fam;
        meatbox.lang.Talk.firstTongue(w, p, mum, dad);   // what they speak (the same in either naming mode)
        if (meatbox.lang.Speech.ON && !w.langs.isEmpty()) { giveMadeUp(w, p, h, mum, dad, female); return; }
        Family F = Cultures.ALL.get(fam);
        // 2. after a grandparent?
        int id = -1;
        if ((int) Long.remainderUnsigned(h >>> 8, 100) < F.grandPct()) {
            int side = ((h >>> 20) & 1) == 0 ? mum : dad;
            if (side == NOBODY) side = mum != NOBODY ? mum : dad;
            if (side != NOBODY) {
                int g = parentOf(w, side, female);
                if (g != NOBODY && w.given[g] != NONE && !sibling(w, p, w.given[g])) id = w.given[g];
            }
        }
        // 3. else from the pool, avoiding names already taken among the living
        if (id < 0) {
            int[] pool = pool(fam, year, female);
            int start = (int) Long.remainderUnsigned(h >>> 24, pool.length);
            id = pool[start];
            boolean free = false;
            for (int k = 0; k < pool.length && !free; k++) {
                int c = pool[(start + k) % pool.length];
                if (!taken(w, p, c, fam)) { id = c; free = true; }
            }
            // every name in use (a small, ancient list): share one, but never with a brother or sister
            for (int k = 0; k < pool.length && !free; k++) {
                int c = pool[(start + k) % pool.length];
                if (!sibling(w, p, c)) { id = c; free = true; }
            }
        }
        w.given[p] = (char) id;
        // 4. the second name comes from the father, or the mother if he is unknown
        int from = dad != NOBODY ? dad : mum;
        if (from != NOBODY) w.byGiven[p] = w.given[from];
        else {                                           // founders and newcomers: a parent we never see
            int[] fathers = pool(fam, year, false);
            w.byGiven[p] = (char) fathers[(int) Long.remainderUnsigned(mix(h), fathers.length)];
        }
    }

    /**
     * Made-up languages (meatbox.lang): p is named in their mother tongue: their
     * band's speech if they came from one, now and then their mother's or
     * father's if that differs from ours, else ours as it is today. The given
     * name is a 16-bit seed the language turns into a name; a grandparent's
     * seed is reused in the same share of cases as the real-name rule above,
     * so the old name comes back as today's speech says it.
     */
    static void giveMadeUp(World w, int p, long h, int mum, int dad, boolean female) {
        int lang;
        if (w.origin[p] != 0) lang = w.bandLang[w.origin[p] - 1];
        else if (mum != NOBODY && w.speaks[mum] != w.usLang && w.langs.get(w.speaks[mum]).common(w.langs.get(w.usLang)) != w.langs.get(w.speaks[mum])
                && (h & 3) == 0) lang = w.speaks[mum];
        else if (dad != NOBODY && w.speaks[dad] != w.usLang && w.langs.get(w.speaks[dad]).common(w.langs.get(w.usLang)) != w.langs.get(w.speaks[dad])
                && ((h >>> 2) & 3) == 0) lang = w.speaks[dad];
        else lang = w.usLang;
        w.speaks[p] = (short) lang;
        int id = -1;
        if ((int) Long.remainderUnsigned(h >>> 8, 100) < 30) {
            int side = ((h >>> 20) & 1) == 0 ? mum : dad;
            if (side == NOBODY) side = mum != NOBODY ? mum : dad;
            if (side != NOBODY) {
                int g = parentOf(w, side, female);
                if (g != NOBODY && w.given[g] != NONE && !sibling(w, p, w.given[g])) id = w.given[g];
            }
        }
        for (int k = 0; id < 0 || id == NONE; k++) {
            int c = (int) ((h >>> 24) + k * 40503L) & 0xFFFF;
            if (c != NONE && (k > 8 || !sibling(w, p, c))) id = c;
        }
        w.given[p] = (char) id;
        int from = dad != NOBODY ? dad : mum;
        w.byGiven[p] = from != NOBODY ? w.given[from] : (char) (mix(h) & 0x7FFF);
    }

    /** p's mother (or father), alive, or dead with the number not yet reused. */
    static int parentOf(World w, int p, boolean mother) {
        int q = mother ? w.mother[p] : w.father[p];
        int s = mother ? w.momSerial[p] : w.dadSerial[p];
        return q != NOBODY && s != 0 && w.serial[q] == s ? q : NOBODY;
    }

    /** Does a living brother or sister of p (same mother) have this name? */
    static boolean sibling(World w, int p, int id) {
        int m = parentOf(w, p, true);
        if (m == NOBODY) return false;
        for (int i = 0; i < w.popHi; i++)
            if (i != p && w.alive[i] && w.given[i] == id && parentOf(w, i, true) == m) return true;
        return false;
    }

    /**
     * Is given name id already used by a living member of family fam (other than p)? Siblings get different names.
     */
    static boolean taken(World w, int p, int id, int fam) {
        for (int i = 0; i < w.popHi; i++)
            if (i != p && w.alive[i] && w.given[i] == id && (w.fam[i] & 0xFF) == fam) return true;
        return false;
    }

    // =====================================================================================
    //  READING NAMES
    // =====================================================================================
    public static String given(World w, int p) {
        char g = w.given[p];
        if (meatbox.lang.Speech.ON && !w.langs.isEmpty() && g != NONE) return meatbox.lang.Speech.given(w, p);
        return g == NONE || g >= NAME.length ? World.nameFromSeed(w.name[p]) : NAME[g];
    }

    /** Given name and, if their family used one by now, the second name ("Helgi Ketilsson"). */
    public static String full(World w, int p) {
        String g = given(w, p);
        char b = w.byGiven[p];
        if (meatbox.lang.Speech.ON && !w.langs.isEmpty() && w.given[p] != NONE) {
            String by = meatbox.lang.Speech.byname(w, p);
            return by.isEmpty() ? g : g + " " + by;
        }
        if (b == NONE || b >= NAME.length) return g;
        Family F = Cultures.ALL.get(w.fam[p] & 0xFF);
        if (F.byname() == Cultures.Byname.NONE || meatbox.build.Research.year(w) < F.bynameFrom()) return g;
        String by = F.byname().of(NAME[b], w.sex[p] == SEX_F);
        return by.isEmpty() ? g : g + " " + by;
    }

    /** "Old Norse name (Norse family)" or "... stand-in: no records this old". */
    public static String origin(World w, int p) {
        char g = w.given[p];
        if (meatbox.lang.Speech.ON && !w.langs.isEmpty() && g != NONE) return meatbox.lang.Speech.origin(w, p);
        if (g == NONE || g >= NAME.length) return "";
        Family F = Cultures.ALL.get(w.fam[p] & 0xFF);
        return label(KEY[TRAD[g]]) + " name, " + F.name() + " family";
    }

    /** A neighbouring band's name: "the band of Ketill" in its own tradition. */
    public static String bandLeader(World w, int b, int seed) {
        if (meatbox.lang.Speech.ON && !w.langs.isEmpty()) return meatbox.lang.Speech.nameIn(w, b, seed, false);
        int[] pool = pool(w.bandFam[b] & 0xFF, meatbox.build.Research.year(w), false);
        return NAME[pool[(int) Long.remainderUnsigned(mix(seed * 31L + b), pool.length)]];
    }

    /** SplitMix64 finaliser: a good 64-bit hash. */
    public static long mix(long z) {
        z += 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** How many names there are in all traditions. */
    public static int count() { return NAME.length; }
}
