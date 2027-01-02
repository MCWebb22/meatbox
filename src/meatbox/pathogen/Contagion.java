package meatbox.pathogen;

import meatbox.body.Genome;
import meatbox.body.Health;
import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.illness.Afflictions.Aff;
import meatbox.illness.Risk;
import meatbox.land.Places;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  CONTAGION  -  who meets whom, who catches what, and what immunity remembers.
 * =============================================================================
 *  Before v0.6 a sick person checked ONE random person anywhere in the world
 *  each day and infected them if they stood within 2 tiles. Now each catching
 *  case meets real contacts every day (Profiles.route decides which):
 *
 *    household    everyone sharing their home (all routes but SEX)
 *    camp-mates   a few random people in the same place (AIR 6, CLOSE 2,
 *                 FECAL 3, VECTOR 6) - none if the case is in bed
 *    carers       whoever nurses them, and the patient of a carer, count 2x
 *                 (washing, feeding and lifting the sick: Ebola, smallpox)
 *    partner      SEX route: a sexual partner about every third day
 *
 *  Each contact is caught with the profile's per-contact chance, scaled by
 *  the strain's transmissibility (and dirty water for FECAL), unless the
 *  contact is protected:
 *
 *    lifelong immunity    catalogue IMMUNE conditions (w.immune bit)
 *    remembered strains   up to MEM per person (w.memCond/memAnti/memDay):
 *                         protection = prot x (1 - coat bits different / cross),
 *                         fading over 'wane' years
 *    mother's antibodies  babies under 6 months whose mother is immune
 *    genes                CCR5-delta32 (HIV), FUT2 non-secretor (norovirus)
 *
 *  A new case's strain sets its virulence; the host's HLA types set how well
 *  it is cleared (Genome): 0 types that see the strain = worse and longer,
 *  2 = milder and shorter [tune; Carrington 1999 heterozygote advantage].
 *
 *  Cases brought in from outside (the catalogue's onset roll) are cut to the
 *  profile's 'imp' share and carry the wider world's strain, and only once the
 *  disease exists (Profiles.emerge vs the calendar year).
 */
public final class Contagion {
    private Contagion() {}

    public static final int MEM = 8;
    static final int[] RANDOM_CONTACTS = {6, 2, 3, 0, 6};
    static final int CARER_WEIGHT = 2;

    // ---- the daily index: people by place and by home (rebuilt each morning) -------------
    public static final class Index {
        public final int[] placeStart = new int[Places.N + 1], placeList = new int[MAX_POP];
        public final int[] homeStart = new int[MAX_BUILD + 1], homeList = new int[MAX_POP];
        final int[] placeFill = new int[Places.N], homeFill = new int[MAX_BUILD];   // dayStart's scratch counters, reused
        int day = -1;
    }
    /** This world's contact index, made on first use. */
    static Index index(World w) {
        if (w.ctIndex == null) w.ctIndex = new Index();
        return w.ctIndex;
    }

    /** Morning: bucket the living by place and by home. Draws nothing. */
    public static void dayStart(World w) {
        Index x = index(w);
        x.day = w.day;
        java.util.Arrays.fill(x.placeStart, 0);
        java.util.Arrays.fill(x.homeStart, 0);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            x.placeStart[Places.ofPerson(w, p) + 1]++;
            if (w.home[p] != NOBODY) x.homeStart[w.home[p] + 1]++;
        }
        for (int i = 0; i < Places.N; i++) x.placeStart[i + 1] += x.placeStart[i];
        for (int i = 0; i < MAX_BUILD; i++) x.homeStart[i + 1] += x.homeStart[i];
        int[] pf = x.placeFill, hf = x.homeFill;
        java.util.Arrays.fill(pf, 0);
        java.util.Arrays.fill(hf, 0);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int pl = Places.ofPerson(w, p);
            x.placeList[x.placeStart[pl] + pf[pl]++] = p;
            int h = w.home[p];
            if (h != NOBODY) x.homeList[x.homeStart[h] + hf[h]++] = p;
        }
        if (w.day % 30 == 0) {
            Strains.driftReservoirs(w);
            Spillover.monthly(w);
        }
    }

    // =====================================================================================
    //  SPREAD: called by Health for each catching case, each day it is active
    // =====================================================================================
    public static void spread(World w, Health h, int p, int slot, Aff a) {
        Profiles.Prof f = Profiles.of(a.id);
        if (f == null) return;
        Index x = index(w);
        if (x.day != w.day) dayStart(w);
        Rng r = w.rng;
        int s = w.affStrain[p * NSLOTS + slot];
        if (s == 0) { s = w.resStrain[f.idx]; w.affStrain[p * NSLOTS + slot] = (char) s; if (s != 0) w.stLive[s]++; }
        long beta = f.beta32 * (s == 0 ? 1000 : w.stTrans[s]) / 1000;
        if (f.route == Profiles.FECAL) beta = beta * (5000 + w.contam / 2) / 10000;          // clean water halves it
        if (f.route == Profiles.VECTOR) beta = beta * Risk.channel(w, h, p, vectorChannel(a)) / HP_MAX;
        beta = beta * meatbox.medicine.Treatments.prevent(w, a.id) / 100;                     // hygiene, insecticides
        if (beta <= 0) return;
        boolean inBed = w.bed[p];
        int hla = w.hla[p];

        if (f.route == Profiles.SEX) {
            if (r.below(3) != 0) return;
            int q = partner(w, p, r);
            if (q != NOBODY) tryInfect(w, h, r, q, a, f, s, beta, hla);
            return;
        }
        // household
        int home = w.home[p];
        if (home != NOBODY) {
            boolean flats = meatbox.build.Settlement.type(w, home).people > meatbox.build.Settlement.BLOCK;   // a block of flats: each hearth is its own household
            for (int i = x.homeStart[home], e = x.homeStart[home + 1]; i < e; i++) {
                int q = x.homeList[i];
                if (flats && w.hearth[q] != w.hearth[p]) continue;
                if (q != p) tryInfect(w, h, r, q, a, f, s, beta, hla);
            }
        }
        // carers and patients
        int c = w.carer[p];
        if (c != NOBODY && w.alive[c]) tryInfect(w, h, r, c, a, f, s, beta * CARER_WEIGHT, hla);
        int pt = w.nursing[p];
        if (pt != NOBODY && w.alive[pt]) tryInfect(w, h, r, pt, a, f, s, beta * CARER_WEIGHT, hla);
        // camp-mates (not from a sickbed; and the homeless meet more people)
        int k = inBed ? 0 : RANDOM_CONTACTS[f.route] + (home == NOBODY ? 2 : 0);
        if (k > 0 && meatbox.law.Laws.made(w, meatbox.law.Laws.ISOLATE) && !a.has(meatbox.illness.Afflictions.QUIET) && r.below(100) < meatbox.law.Laws.effect(w, meatbox.law.Laws.ISOLATE)) k = 0;   // kept apart by law
        if (k == 0) return;
        int pl = Places.ofPerson(w, p);
        int n = x.placeStart[pl + 1] - x.placeStart[pl];
        if (n <= 1) return;
        for (int j = 0; j < k; j++) {
            int q = x.placeList[x.placeStart[pl] + r.below(n)];
            if (q != p) tryInfect(w, h, r, q, a, f, s, beta, hla);
        }
    }

    /**
     * The risk channel of the insect that carries condition a (its first vector channel), mosquitoes by default.
     */
    static int vectorChannel(Aff a) {
        for (int i = 0; i < a.nch; i++) if (a.chMode[i] == 1) return a.ch[i];
        return Risk.CH_MOSQUITO;
    }

    /** A sexual partner: (later: the spouse) for now an opposite-sex adult at home, else in the same place. */
    static int partner(World w, int p, Rng r) {
        int yrs = Config.years(w.age[p]);
        if (yrs < SEX_ACTIVE_MIN || yrs > SEX_ACTIVE_MAX) return NOBODY;
        if (w.partnerOf != null) return w.partnerOf.applyAsInt(p);
        Index x = index(w);
        int home = w.home[p];
        if (home != NOBODY)
            for (int i = x.homeStart[home], e = x.homeStart[home + 1]; i < e; i++) {
                int q = x.homeList[i];
                if (w.sex[q] != w.sex[p] && Config.years(w.age[q]) >= SEX_ACTIVE_MIN && Config.years(w.age[q]) <= SEX_ACTIVE_MAX) return q;
            }
        int pl = Places.ofPerson(w, p);
        int n = x.placeStart[pl + 1] - x.placeStart[pl];
        if (n <= 1) return NOBODY;
        int q = x.placeList[x.placeStart[pl] + r.below(n)];
        return w.sex[q] != w.sex[p] && Config.years(w.age[q]) >= SEX_ACTIVE_MIN ? q : NOBODY;
    }

    /** One contact: one draw for the exposure, then protection, then the case (maybe a new strain). */
    static void tryInfect(World w, Health h, Rng r, int q, Aff a, Profiles.Prof f, int s, long beta, int srcHla) {
        if (!w.alive[q]) return;
        if (f.route == Profiles.FECAL) beta = beta * meatbox.market.Market.hands(w, q) / 100;    // soap in the house
        if (r.next32() >= Math.min(beta, 0xFFFFFFFFL)) return;
        int target = a.spreadId;
        if (h.hasAff(q, target)) return;
        if (!susceptible(w, h, r, q, f, s)) { w.blocked++; return; }
        int ns = s == 0 ? 0 : Strains.maybeMutate(w, r, s, f, srcHla);
        if (h.giveCase(q, target, ns)) w.transmissions++;
    }

    /** Does immunity, a mother's antibodies or a protective gene stop this exposure? (one draw at most) */
    public static boolean susceptible(World w, Health h, Rng r, int q, Profiles.Prof f, int s) {
        Aff a = Afflictions.TABLE[f.condId];
        if (w.vacc[q] != 0 && meatbox.medicine.Treatments.immune(w, q, f)) return false;
        if (a.immIdx >= 0 && ((w.immune[q] >>> a.immIdx) & 1) != 0) return false;
        double prot = protection(w, q, f, s);
        if (f.cond.equals("HIV infection")) prot = Math.max(prot, Genome.copies(w, q, Genome.L_CCR5) == 2 ? 0.99 : 0);
        if (f.cond.equals("Gastroenteritis") && Genome.copies(w, q, Genome.L_FUT2) == 2) prot = 1 - (1 - prot) * 0.8;   // [src~] norovirus ~20% of cases
        if (w.age[q] < 180) {                                          // mother's antibodies, fading over 6 months
            int m = w.livingMother(q);
            if (m != NOBODY) {
                double pm = (a.immIdx >= 0 && ((w.immune[m] >>> a.immIdx) & 1) != 0) ? 0.95 : protection(w, m, f, s) * 0.9;
                prot = Math.max(prot, pm * (180 - w.age[q]) / 180.0);
            }
        }
        if (prot <= 0) return true;
        if (prot >= 1) return false;
        return r.next32() >= (long) (prot * 4294967296.0);
    }

    /** Best protection p's remembered strains give against strain s (0..prot). */
    public static double protection(World w, int p, Profiles.Prof f, int s) {
        double best = 0;
        int anti = s == 0 ? 0 : w.stAnti[s];
        for (int k = 0; k < MEM; k++) {
            int i = p * MEM + k;
            if (w.memCond[i] != f.idx + 1) continue;
            int d = Integer.bitCount(w.memAnti[i] ^ anti);
            double v = f.prot * Math.max(0, 1 - d / (double) f.cross);
            if (f.wane > 0) v *= Math.exp(-(w.day - w.memDay[i]) / (365.0 * f.wane));
            best = Math.max(best, v);
        }
        return best;
    }

    /** Recovery from a strain: remember its coat (replace the oldest memory of the same disease, else the oldest). */
    public static void remember(World w, int p, int condId, int s) {
        Profiles.Prof f = Profiles.of(condId);
        if (f == null || s == 0) return;
        int slot = -1, oldest = Integer.MAX_VALUE;
        for (int k = 0; k < MEM; k++) {
            int i = p * MEM + k;
            if (w.memCond[i] == 0) { slot = i; break; }
            int age = w.memDay[i] - (w.memCond[i] == f.idx + 1 ? 100000 : 0);
            if (age < oldest) { oldest = age; slot = i; }
        }
        w.memCond[slot] = (char) (f.idx + 1);
        w.memAnti[slot] = w.stAnti[s];
        w.memDay[slot] = w.day;
    }

    /**
     * How well p's HLA types see strain s: 0, 1 or 2. Bit a of the coat = an
     * epitope HLA type a can present. Homozygotes have one type, so at most 1.
     */
    public static int presented(World w, int p, int s) {
        if (s == 0) return 1;
        int a1 = w.hla[p] & 0x1F, a2 = (w.hla[p] >>> 8) & 0x1F, anti = w.stAnti[s];
        int n = (anti >>> a1) & 1;
        if (a2 != a1) n += (anti >>> a2) & 1;
        return n;
    }

    // =====================================================================================
    //  CASES FROM OUTSIDE
    // =====================================================================================
    /** The catalogue's onset roll picked a catching disease: does it really arrive today? (one draw) */
    public static boolean imported(World w, int condId) {
        Profiles.Prof f = Profiles.of(condId);
        if (f == null) return true;
        if (!exists(w, f)) return false;
        if (f.imp <= 0) return false;
        return w.rng.next32() < (long) (f.imp * 4294967296.0);
    }

    /** Has the disease arisen in the wider world yet? */
    public static boolean exists(World w, Profiles.Prof f) {
        return f.emerge == Profiles.ALWAYS || worldYear(w) >= f.emerge;
    }

    /** The calendar year (the tribe's tech clock stands in for the wider world's history). */
    public static int worldYear(World w) { return meatbox.build.Research.year(w); }

    /** The strain a case starting now carries: from outside, the wider world's. */
    public static int outsideStrain(World w, int condId) {
        Profiles.Prof f = Profiles.of(condId);
        return f == null ? 0 : w.resStrain[f.idx];
    }

    /** A death: blame the strain of the case that killed them, then as gone(). */
    public static void died(World w, int p) {
        int c = w.cause[p];
        for (int k = 0; k < NSLOTS; k++) {
            int i = p * NSLOTS + k;
            if (w.affId[i] == c && w.affStrain[i] != 0) { w.stDeaths[w.affStrain[i]]++; break; }
        }
        gone(w, p);
    }

    /** A person dies or leaves: their cases stop counting as live. */
    public static void gone(World w, int p) {
        for (int k = 0; k < NSLOTS; k++) {
            int i = p * NSLOTS + k;
            int s = w.affStrain[i];
            if (s != 0) { if (w.stLive[s] > 0) w.stLive[s]--; w.affStrain[i] = 0; }
        }
        if (w.carer[p] != NOBODY) { int c = w.carer[p]; if (w.nursing[c] == p) w.nursing[c] = (char) NOBODY; }
        if (w.nursing[p] != NOBODY) { int pt = w.nursing[p]; if (w.carer[pt] == p) w.carer[pt] = (char) NOBODY; }
        w.carer[p] = (char) NOBODY; w.nursing[p] = (char) NOBODY;
    }
}
