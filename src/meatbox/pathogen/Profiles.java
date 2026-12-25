package meatbox.pathogen;

import meatbox.illness.Afflictions;
import meatbox.illness.Afflictions.Aff;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  PROFILES  -  how each catching disease passes between people.
 * =============================================================================
 *  The catalogue says what a disease does to a body. This table says how it
 *  travels and how it changes:
 *
 *    route     AIR (coughs, shared air), CLOSE (touch, bedding, nursing),
 *              FECAL (hands, food, water), SEX (partners), VECTOR (insects:
 *              spread to camp-mates only as far as the insects allow)
 *    r0        new cases one case causes in a fully open band [src~ the usual
 *              textbook ranges, e.g. measles 12-18, smallpox 5-7, flu 1.3-2]
 *    days      how long a case stays catching (sets the per-contact chance)
 *    mu        chance a passed-on infection carries a new mutation (a new strain)
 *    drift     outside the band, the circulating strain's coat changes this
 *              many times a year (rhinoviruses: many types; measles: none)
 *    cross     how many of the 32 coat bits may differ before old immunity
 *              stops recognising a strain at all
 *    prot      best protection after recovery (1 = complete)
 *    wane      years for that protection to fade to a third (0 = lifelong)
 *    imp       share of the catalogue's yearly onset rate kept as cases brought
 *              in from outside; the rest now has to come from contact here
 *    emerge    calendar year the disease first exists in the wider world [src~];
 *              before then nobody can bring it in. ALWAYS = older than people.
 *
 *  The crowd diseases are young: they need towns to keep going and came from
 *  farm animals (measles from cattle plague in the first millennium BCE,
 *  Duex 2020). A small band catches them from outsiders, burns through its
 *  non-immune people and is clear again until the next visitor brings it.
 */
public final class Profiles {
    private Profiles() {}

    public static final int AIR = 0, CLOSE = 1, FECAL = 2, SEX = 3, VECTOR = 4;
    public static final String[] ROUTE = {"air", "touch", "food and water", "sex", "insects"};
    /** Contacts a typical case has per day by route, for turning r0 into a per-contact chance [tune]. */
    static final double[] TYPICAL_CONTACTS = {13, 9, 10, 0.35, 8};
    public static final int ALWAYS = Integer.MIN_VALUE;

    public static final class Prof {
        public final String cond, note;
        public final int route, emerge;
        public final double r0, days, mu, drift, prot, wane, imp;
        public final int cross;
        public int idx, condId = -1;
        public long beta32;                      // per contact per day, 2^32 scale
        public long drift32, mu32;               // per year / per transmission
        Prof(String cond, int route, double r0, double days, double mu, double drift, int cross,
             double prot, double wane, double imp, int emerge, String note) {
            this.cond = cond; this.route = route; this.r0 = r0; this.days = days; this.mu = mu; this.drift = drift;
            this.cross = cross; this.prot = prot; this.wane = wane; this.imp = imp; this.emerge = emerge; this.note = note;
        }
    }

    public static final List<Prof> ALL = new ArrayList<>();
    static void p(String cond, int route, double r0, double days, double mu, double drift, int cross,
                  double prot, double wane, double imp, int emerge, String note) {
        ALL.add(new Prof(cond, route, r0, days, mu, drift, cross, prot, wane, imp, emerge, note));
    }

    static {
        //  condition                    route   r0    days  mu     drift cross prot  wane imp   emerge
        p("Common cold",                 AIR,    1.4,  7,    .02,   6,   2,  .95,   2, .15, ALWAYS, "[src~] >160 rhinovirus types: immunity to one barely covers the next");
        p("Influenza",                   AIR,    1.4,  4,    .03,   2,   5,  .90,   5, .20, ALWAYS, "[src~] antigenic drift; seasonal r0 1.3-2");
        p("Gastroenteritis",             FECAL,  1.6,  3,    .004,  2,   3,  .80,   1, .30, ALWAYS, "[src~] norovirus/rotavirus; household attack rates ~30%. Mutation [tune]: at .02 a town of 800 bred 40 strains at once and half of it was ill for months");
        p("Tuberculosis",                AIR,    8,    700,  .002,  0,  32,  .50,   0, .30, -4000, "[src] Bos 2014: human TB's common ancestor < 6,000 years; most infections stay latent");
        p("Polio",                       FECAL,  6,    14,   .005,  0,  32,  .99,   0, .10, -3000, "[guess] Egyptian stele ~1400 BCE");
        p("Measles",                     AIR,   15,    8,    .001,  0,  32,  .99,   0, .05,  -600, "[src] Duex 2020: split from cattle plague ~6th century BCE");
        p("Smallpox",                    CLOSE,  5.5,  14,   .001,  0,  32,  .99,   0, .05, -1500, "[src~] lesions on Ramses V (d. 1145 BCE); CFR ~30%");
        p("Whooping cough",              AIR,   14,    21,   .005,  0,  32,  .90,  10, .05, -2000, "[src~] immunity fades in 4-20 years [guess] emergence");
        p("Diphtheria",                  AIR,    6.5,  14,   .005,  0,  32,  .90,  15, .10,  -500, "[src~] described by Hippocrates");
        p("Strep throat",                CLOSE,  1.1,  10,   .02,   3,   3,  .80,   3, .30, ALWAYS, "[src~] ~200 M-protein types");
        p("Chickenpox",                  AIR,   11,    7,    .001,  0,  32,  .99,   0, .10, ALWAYS, "[src] hides in nerves and returns as shingles, so it lasts even in tiny bands");
        p("Mumps",                       AIR,    5,    9,    .002,  0,  32,  .98,   0, .10,  -400, "[src~] described by Hippocrates");
        p("Rubella",                     AIR,    6.5,  10,   .002,  0,  32,  .99,   0, .10,  -500, "[guess] emergence");
        p("Cholera",                     FECAL,  2.5,  4,    .01,   1,   4,  .80,   3, .30, ALWAYS, "[src~] mostly through water; Bengal reservoir");
        p("Dysentery",                   FECAL,  1.5,  7,    .02,   2,   3,  .60,   2, .30, ALWAYS, "[src~] Shigella: ~10 bacteria are enough");
        p("Hepatitis A",                 FECAL,  2.5,  21,   .002,  0,  32,  .99,   0, .20, ALWAYS, "");
        p("Hepatitis B",                 SEX,    1.5,  45,   .005,  0,  32,  .99,   0, .50, ALWAYS, "[src] found in 7,000-year-old skeletons (Kruger 2018)");
        p("Plague",                      AIR,    1.3,  4,    .002,  0,  32,  .80,  10, .80, -3000, "[src] Rasmussen 2015: Y. pestis in Bronze Age people; mostly from fleas");
        p("Leprosy",                     CLOSE,  1.5,  3650, .001,  0,  32,  .50,   0, .50, -2000, "[src~] Indian skeleton ~2000 BCE");
        p("Syphilis",                    SEX,    1.5,  45,   .002,  0,  32,  .50,   5, .30,  1490, "[src~] contested: the 1495 European epidemic");
        p("Gonorrhoea",                  SEX,    1.2,  45,   .01,   1,   4,  .20,   1, .30, ALWAYS, "");
        p("Scabies",                     CLOSE,  1.05,  45,   .001,  0,  32,  .50,   1, .30, ALWAYS, "");
        p("Fungal skin infection",       CLOSE,  0.7,  21,   .001,  0,  32,  .20,   1, .50, ALWAYS, "");
        p("Trachoma",                    CLOSE,  0.9,  30,   .002,  0,  32,  .30,   1, .30, ALWAYS, "");
        p("Conjunctivitis",              CLOSE,  0.8,  5,    .01,   2,   4,  .50,   1, .30, ALWAYS, "");
        p("COVID-19",                    AIR,    3.0,  8,    .03,   2,   5,  .85,   1, .20, ALWAYS, "[src~] ancestral strain r0 2.5-3 (needs Config.ENV)");
        p("HIV infection",               SEX,    2.0,  3650, .05,   1,   4,  .00,   0, .50, ALWAYS, "[src~] needs Config.ENV; mutates fast inside each host");
        p("Chlamydia",                   SEX,    1.2,  200,  .002,  0,  32,  .20,   1, .30, ALWAYS, "");
        p("Trichomoniasis",              SEX,    1.2,  300,  .002,  0,  32,  .10,   1, .30, ALWAYS, "");
        p("Genital herpes",              SEX,    1.1,  3650, .001,  0,  32,  .00,   0, .30, ALWAYS, "");
        p("Chancroid",                   SEX,    1.2,  30,   .002,  0,  32,  .20,   1, .30, ALWAYS, "");
        p("Ebola",                       CLOSE,  1.8,  10,   .01,   0,  32,  .99,   0, .50, ALWAYS, "[src] spread by nursing and burial: carers catch it (needs Config.ENV)");
        p("Yaws",                        CLOSE,  1.5,  365,  .001,  0,  32,  .50,   0, .30, ALWAYS, "");
        p("Epidemic typhus",             CLOSE,  1.2,  14,   .002,  0,  32,  .90,  10, .30, ALWAYS, "louse-borne: crowding, famine and war");
        p("Impetigo",                    CLOSE,  0.8,  14,   .005,  1,   4,  .30,   1, .30, ALWAYS, "");
        p("Warts",                       CLOSE,  0.8,  300,  .001,  0,  32,  .50,   2, .30, ALWAYS, "");
        p("Dengue",                      VECTOR, 2.0,  5,    .005,  0,  32,  .99,   0, .50, ALWAYS, "mosquitoes");
        p("Yellow fever",                VECTOR, 2.0,  5,    .002,  0,  32,  .99,   0, .50, ALWAYS, "mosquitoes");
        p("Zika",                        VECTOR, 2.0,  5,    .002,  0,  32,  .99,   0, .50, ALWAYS, "mosquitoes");
        // new diseases from animals (Spillover): virulence and spread set per strain
        p(Spillover.RESP,                AIR,    1.0,  6,    .05,   0,   4,  .90,   5, 0,   ALWAYS, "a new virus from animals");
        p(Spillover.BOWEL,               FECAL,  1.0,  5,    .05,   0,   4,  .80,   2, 0,   ALWAYS, "a new germ from animals");
        p(Spillover.POX,                 CLOSE,  1.0,  12,   .03,   0,   4,  .99,   0, 0,   ALWAYS, "a new pox from animals");
    }

    /** prof index by condition id (-1 = not a catching disease). Built by link(). */
    public static int[] BY_COND = new int[0];
    public static Prof[] TABLE;
    public static int N;

    /** After the catalogue is built: ids, chances, and the reduced import rates. */
    public static synchronized void link() {
        if (TABLE != null) return;
        if (meatbox.illness.Catalogue.COLD == null) throw new IllegalStateException("catalogue not loaded");
        BY_COND = new int[Afflictions.COUNT];
        java.util.Arrays.fill(BY_COND, -1);
        for (int i = 0; i < ALL.size(); i++) {
            Prof f = ALL.get(i);
            f.idx = i;
            Aff a = Afflictions.BY_NAME.get(f.cond);
            if (a == null) throw new IllegalStateException("Profiles: no condition " + f.cond);
            f.condId = a.id;
            BY_COND[a.id] = i;
            double beta = Math.min(0.9, f.r0 / (TYPICAL_CONTACTS[f.route] * f.days));
            f.beta32 = (long) (beta * 4294967296.0);
            f.mu32 = (long) (f.mu * 4294967296.0);
            f.drift32 = (long) (Math.min(0.999, f.drift / 12.0) * 4294967296.0);   // checked monthly
        }
        StringBuilder missing = new StringBuilder();
        for (Aff a : Afflictions.TABLE) if (a.spread != 0 && BY_COND[a.id] < 0) missing.append(a.name).append("; ");
        if (missing.length() > 0) throw new IllegalStateException("Profiles: no profile for " + missing);
        TABLE = ALL.toArray(new Prof[0]);
        N = TABLE.length;
        if (N > 64) throw new IllegalStateException("Profiles: 64 at most");
    }

    /** The spread profile of catalogue condition condId, or null if it does not spread. */
    public static Prof of(int condId) {
        if (TABLE == null) link();
        int i = condId < BY_COND.length ? BY_COND[condId] : -1;
        return i < 0 ? null : TABLE[i];
    }
}
