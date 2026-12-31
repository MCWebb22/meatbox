package meatbox.medicine;

import meatbox.body.Health;
import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.illness.Afflictions.Aff;
import meatbox.illness.Catalogue;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  CARE  -  nursing the sick, and giving them remedies.
 * =============================================================================
 *  Each morning (Sim.day, before anyone's day):
 *
 *   1 OBSERVE   yesterday's doses: the giver and the patient judge them
 *               (Healers.learn)
 *   2 HERBS     yesterday's foragers bring back plants they believe in that
 *               grow where they were, in season (w.herbStock)
 *   3 CARERS    every sick person (in bed, feverish, in great pain) gets a
 *               carer if anyone is free: a child's mother; else someone of
 *               their home, kin first; else the band's healer. A carer of
 *               someone in bed spends the day with them (Mind G_NURSE).
 *   4 DOSES     the carer or the healer on rounds names the complaint (a
 *               practised eye names it right more often), picks the remedy
 *               they believe in most that is in store - or now and then
 *               tries one they don't know - and gives it (w.dose)
 *
 *  What nursing does [src~ / guess]: water and broth for someone who can't
 *  fetch them (blood volume back after diarrhoea and fever), warmth, turning
 *  (fewer pressure sores), clean dressings: today's harm from each condition
 *  x 0.9 at worst, x 0.75 from a skilled carer. Remedies then cut the harm of
 *  conditions of their use by their TRUE effect, pain and the mind as noted,
 *  cure worms and scurvy outright now and then, and poison by their tox.
 *  Carers sit close to the sick, so they catch what the patient has (Contagion).
 */
public final class Care {
    private Care() {}

    public static final int NURSE_TIRE = 6;            // a day at the sickbed tires (vs ~10 for felling) [guess]
    static final int NURSE_FLUID = 300;                // blood volume a carer's water and broth restore per day [tune]
    static final int HEALER_ROUNDS = 8;                // patients the healer can dose a day [guess]
    static final int EXPLORE_PCT = 12;                 // chance of trying an unknown remedy instead [tune]
    static final int SICK_TEMP = 3850, SICK_PAIN = 5000;

    // =====================================================================================
    //  MORNING
    // =====================================================================================
    /** -Dmeatbox.care=off : nobody nurses or doses (for comparison runs). */
    public static final boolean OFF = "off".equals(System.getProperty("meatbox.care"));

    /**
     * Morning: the healer's monthly round, then for each sick person a carer (kept, or found: mother, housemate,
     * healer). While water, fire and food are safe, up to a tenth of the band may nurse the gravely ill and small
     * children all day; everyone else is cared for around work. Each carer or the healer may give a remedy.
     */
    public static void day(World w) {
        if (OFF) return;
        Rng r = w.rng;
        if (w.day % 30 == 11) Healers.monthly(w);
        w.milkPct = w.gathered <= 0 ? 0 : (int) Math.min(100, w.herdKcal * 100 / w.gathered);
        observe(w, r);
        gather(w, r);
        int healer = Healers.healer(w), rounds = 0;
        // full days at the sickbed (the gravely ill, small children) only while water, fire and food are safe, at most
        // a tenth of the band: otherwise care is given around the day's work [tune]
        boolean safe = meatbox.build.Water.storeDays(w) >= 2 && w.fireQ >= 65536 && w.food / Math.max(1, (long) w.popCount * RATION) >= 5;
        int fullLeft = safe ? w.popCount / 10 : 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            w.nurseAllDay[p] = false;
        }
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            if (!sick(w, p)) {
                if (w.carer[p] != NOBODY) release(w, p);
                continue;
            }
            int c = w.carer[p];
            if (c == NOBODY || !w.alive[c] || w.nursing[c] != p || sick(w, c)) {
                if (c != NOBODY) release(w, p);
                c = findCarer(w, r, p, healer);
                if (c != NOBODY) { w.carer[p] = (char) c; w.nursing[c] = (char) p; }
            }
            if (c != NOBODY && w.bed[p] && ill(w, p) && fullLeft > 0 && (Config.years(w.age[p]) < 5 || w.blood[p * BLOOD_N + B_VOL] < 8000
                    || w.blood[p * BLOOD_N + B_TEMP] >= 3900)) { w.nurseAllDay[c] = true; fullLeft--; }   // the gravely ill and small children
            int giver = c;
            if (healer != NOBODY && healer != p && rounds < HEALER_ROUNDS && !sick(w, healer)) { giver = healer; rounds++; }
            if (giver != NOBODY) {
                w.healSkill[giver] = (char) Math.min(HP_MAX, w.healSkill[giver] + (giver == healer ? 8 : 3));
                if (c != NOBODY) w.nurseDays++;
                dose(w, r, giver, p);
            }
        }
    }

    /** Sick enough to need looking after. */
    public static boolean sick(World w, int p) {
        return w.bed[p] || w.blood[p * BLOOD_N + B_TEMP] >= SICK_TEMP || w.blood[p * BLOOD_N + B_PAIN] >= SICK_PAIN;
    }

    /** In bed because of an illness or injury (not only thirst, hunger or cold, which need fetching, not nursing). */
    static boolean ill(World w, int p) {
        return w.affN[p] > 0 && (w.blood[p * BLOOD_N + B_TEMP] >= SICK_TEMP || w.blood[p * BLOOD_N + B_PAIN] >= SICK_PAIN
                || w.recent[p] != 0 || w.boneBed[p]);
    }

    /** p no longer has a carer, and their carer no longer nurses them. */
    static void release(World w, int p) {
        int c = w.carer[p];
        if (c != NOBODY && w.nursing[c] == p) w.nursing[c] = (char) NOBODY;
        w.carer[p] = (char) NOBODY;
    }

    /** Who looks after p: mother (children), then a housemate (kin first), then the healer. */
    static int findCarer(World w, Rng r, int p, int healer) {
        int yrs = Config.years(w.age[p]);
        int m = w.livingMother(p);
        if (yrs < 15 && free(w, m)) return m;
        meatbox.pathogen.Contagion.Index x = w.ctIndex;
        int home = w.home[p];
        if (x != null && home != NOBODY) {
            int best = NOBODY, bestS = -1;
            for (int i = x.homeStart[home], e = x.homeStart[home + 1]; i < e; i++) {
                int q = x.homeList[i];
                if (q == p || !free(w, q) || Config.years(w.age[q]) < 10) continue;
                int s = (w.isChildOf(p, q) || w.isChildOf(q, p) ? 3 : w.sameMother(p, q) ? 2 : 0)
                      + (Config.years(w.age[q]) >= 16 ? 1 : 0) + (w.sex[q] == SEX_F ? 1 : 0);    // [src~] women did most nursing
                if (s > bestS) { bestS = s; best = q; }
            }
            if (best != NOBODY) return best;
        }
        int f = w.livingFather(p);
        if (yrs < 15 && free(w, f)) return f;
        if (free(w, healer) && healer != p) return healer;
        return NOBODY;
    }

    /** Can q take on a patient: alive, 8 or older, not sick, and not already nursing someone? */
    static boolean free(World w, int q) {
        return q != NOBODY && w.alive[q] && w.nursing[q] == NOBODY && !sick(w, q) && Config.years(w.age[q]) >= 8;
    }

    // =====================================================================================
    //  GIVING A REMEDY
    // =====================================================================================
    static void dose(World w, Rng r, int giver, int p) {
        int use = complaint(w, p);
        if (use < 0) return;
        // a practised eye names the complaint right more often [guess]: 35 % wrong for a novice, 5 % for a master
        int wrongPct = 35 - w.healSkill[giver] * 30 / HP_MAX;
        if (r.below(100) < wrongPct) use = r.below(Herbs.NUSE);
        int month = (w.day % 365) / 31, year = meatbox.build.Research.year(w);
        int pick = -1, bestB = 0;
        boolean explore = r.below(100) < EXPLORE_PCT;
        if (explore) {                                            // try something not yet known for this
            int start = r.below(Herbs.N);
            for (int k = 0; k < Herbs.N; k++) {
                int h = (start + k) % Herbs.N;
                if (available(w, h, year) && Healers.tries(w, giver, h, use) == 0 && Healers.belief(w, giver, h, use) >= 0
                        && knowsPlant(w, giver, h)) { pick = h; break; }
            }
        }
        if (pick < 0) {
            for (int h = 0; h < Herbs.N; h++) {
                int b = Healers.trust(w, giver, h, use);
                if (b > bestB && available(w, h, year)) { bestB = b; pick = h; }
            }
            if (bestB < 8) pick = -1;                             // nothing they trust: no remedy
        }
        if (pick < 0) return;
        Herbs.Herb x = Herbs.get(pick);
        if (x.habitat != Herbs.CAMP) w.herbStock[pick]--;
        w.dose[p] = (short) pick;
        w.doseUse[p] = (byte) use;
        w.doseBy[p] = (char) giver;
        w.doseSerial[p] = w.serial[giver];
        w.herbDoses++;
        poison(w, r, p, x);
        cure(w, r, p, x);
    }

    /** Can herb h be used in this year: known to exist by then, and grown at camp or held in store? */
    static boolean available(World w, int h, int year) {
        Herbs.Herb x = Herbs.get(h);
        if (x.fromYear > year) return false;
        return x.habitat == Herbs.CAMP || w.herbStock[h] > 0;
    }
    /** Does p know herb h for anything (any belief at all), or is it a camp plant everyone knows? */
    static boolean knowsPlant(World w, int p, int h) {
        int b = p * Herbs.NKNOW + h * Herbs.NUSE;
        for (int u = 0; u < Herbs.NUSE; u++) if (w.herbBelief[b + u] != 0) return true;
        return Herbs.get(h).habitat == Herbs.CAMP;
    }

    /** The main complaint, as a use: the worst-scoring condition's use, else pain or fever. -1 = nothing to treat. */
    public static int complaint(World w, int p) {
        int sb = p * NSLOTS, best = -1, bestSev = 0;
        for (int s = 0; s < NSLOTS; s++) {
            int id = w.affId[sb + s];
            if (id == 0) continue;
            int u = USE_OF[id];
            if (u < 0) continue;
            int sv = w.affSev[sb + s] & 0x7FFF;
            if (sv > bestSev) { bestSev = sv; best = u; }
        }
        if (best >= 0) return best;
        if (w.blood[p * BLOOD_N + B_TEMP] >= SICK_TEMP) return Herbs.U_FEVER;
        if (w.blood[p * BLOOD_N + B_PAIN] >= 2000) return Herbs.U_PAIN;
        return -1;
    }

    /** Toxic doses: organ damage, now and then death; abortifacients end pregnancies. */
    static void poison(World w, Rng r, int p, Herbs.Herb x) {
        if (x.abort && w.preg[p] > 0 && r.below(100) < 40) { w.preg[p] = -90; w.miscarriages++; }
        if (x.tox < 10) return;                                 // mild herbs: an upset at most
        int yrs = Config.years(w.age[p]);
        int amt = x.tox * 5 * (yrs < 5 ? 3 : yrs < 12 ? 2 : 1);
        Health h = w.health;
        int part = switch (x.organ) {
            case Herbs.ORG_LIVER -> LIVER; case Herbs.ORG_KIDNEY -> L_KIDNEY; case Herbs.ORG_HEART -> HEART;
            case Herbs.ORG_BRAIN -> BRAIN; case Herbs.ORG_GUT -> SMALL_INT; default -> -1;
        };
        int pid = POISONING.id;
        if (part >= 0) h.hurt(p, part, amt, pid);
        if (part == L_KIDNEY) h.hurt(p, R_KIDNEY, amt, pid);
        // [tune] a fatal overdose: (tox/100)^3 x 0.3 % per dose, x2 for small children (hemlock ~0.2 %, foxglove ~0.06 %)
        long fatal = (long) x.tox * x.tox * x.tox * (yrs < 5 ? 2 : 1) * 4294967296L / 300000000L;
        if (r.next32() < fatal && !w.doomed[p]) { w.doomed[p] = true; w.cause[p] = (char) pid; w.herbHarm++; }
    }

    /** Remedies that clear a condition outright: worms expelled, scurvy reversed. */
    static void cure(World w, Rng r, int p, Herbs.Herb x) {
        int sb = p * NSLOTS;
        for (int s = 0; s < NSLOTS; s++) {
            int id = w.affId[sb + s];
            if (id == 0) continue;
            int u = USE_OF[id];
            if ((u == Herbs.U_WORMS || u == Herbs.U_SCURVY || u == Herbs.U_SKIN) && x.effect[u] > 0
                    && r.below(500) < x.effect[u]) { w.health.clearSlot(p, s); return; }   // ~ effect/5 % a dose
        }
    }

    // =====================================================================================
    //  DURING THE PATIENT'S DAY (called from Health / PersonDay)
    // =====================================================================================
    /** Today's harm from condition a, in % (nursing and remedies). */
    public static int harmPct(World w, int p, Aff a) {
        int pct = 100;
        int c = w.carer[p];
        if (c != NOBODY) pct -= 10 + 15 * w.healSkill[c] / HP_MAX;
        int h = w.dose[p];
        if (h >= 0) {
            Herbs.Herb x = Herbs.get(h);
            int u = USE_OF[a.id];
            int e = u >= 0 ? x.effect[u] : 0;
            if (a.sepsis > 0) e = Math.max(e, x.effect[Herbs.U_FEVER] / 3);        // fever kept down
            pct = pct * (100 - e) / 100;
        }
        return pct * Treatments.harm(w, a.id) / 100;                              // later medicine
    }

    /** After today's conditions are added up: pain relief and the remedies that act on the mind. */
    public static void relieve(World w, Health h, int p) {
        int d = w.dose[p];
        if (d < 0) return;
        Herbs.Herb x = Herbs.get(d);
        h.painSum = h.painSum * (100 - x.effect[Herbs.U_PAIN]) / 100;
        h.psyAcc[PSY_ANXIETY] -= x.effect[Herbs.U_SLEEP] * 40;
        h.psyAcc[PSY_MOOD] += x.effect[Herbs.U_MOOD] * 40;
    }

    /** Water and broth from a carer: blood volume back (after diarrhoea, bleeding, fever). */
    public static void support(World w, int p) {
        int c = w.carer[p];
        if (c == NOBODY) return;
        int i = p * BLOOD_N + B_VOL;
        int q = 60 + 40 * w.healSkill[c] / HP_MAX;
        w.blood[i] = (char) Math.min(HP_MAX, w.blood[i] + NURSE_FLUID * q / 100);
        w.warmth[p] = (char) Math.min(HP_MAX, w.warmth[p] + 1500);
    }

    /** Pressure sores: a turned patient is less immobile (Risk.CH_IMMOBILE). */
    public static boolean turned(World w, int p) { return w.carer[p] != NOBODY; }

    // =====================================================================================
    //  NEXT MORNING: what did they see?
    // =====================================================================================
    static void observe(World w, Rng r) {
        for (int p = 0; p < w.popHi; p++) {
            int h = w.dose[p];
            if (h < 0) continue;
            w.dose[p] = -1;
            if (!w.alive[p]) continue;
            judge(w, r, p, h, w.doseUse[p], false);
        }
    }

    /** The giver (if still the same person) and an adult patient judge a dose. died: the patient died on it. */
    static void judge(World w, Rng r, int p, int h, int use, boolean died) {
        Herbs.Herb x = Herbs.get(h);
        double seen = x.effect[use] * Herbs.CLARITY[use] + 30 * Healers.gauss(r) + 8;   // hope makes every remedy look a little good
        if (x.tox >= 30) seen -= x.tox / 2.0;                                            // visible poisoning
        if (died) seen -= 80;
        else if (!sick(w, p)) seen += 10;                                                // they got better (whatever the reason)
        int g = w.doseBy[p];
        if (g != NOBODY && w.alive[g] && w.serial[g] == w.doseSerial[p]) Healers.learn(w, g, h, use, seen);
        if (!died && Config.years(w.age[p]) >= 12 && g != p) Healers.learn(w, p, h, use, seen + 10 * Healers.gauss(r));
    }

    /** A patient died with a dose in them (World.kill): the giver blames the remedy. */
    public static void died(World w, int p) {
        int h = w.dose[p];
        if (h >= 0) { judge(w, w.rng, p, h, w.doseUse[p], true); w.dose[p] = -1; }
        if (w.carer[p] != NOBODY) release(w, p);
        int pt = w.nursing[p];
        if (pt != NOBODY && w.carer[pt] == p) w.carer[pt] = (char) NOBODY;
        w.nursing[p] = (char) NOBODY;
    }

    // =====================================================================================
    //  HERB GATHERING
    // =====================================================================================
    /** Yesterday's foragers bring back what they believe in (belief 15+), if it grows where they were, in season. */
    static void gather(World w, Rng r) {
        int month = (w.day % 365) / 31, year = meatbox.build.Research.year(w);
        if (month > 11) month = 11;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int goal = w.mind[p * MIND_N + M_GOAL] & 0xFF;
            if (goal != G_FORAGE && goal != G_GATHER && goal != G_HUNT) continue;
            if (r.below(4) != 0) continue;                           // one day in four they find some [guess]
            int tile = (w.y[p] & 0xFF) * MAP_W + (w.x[p] & 0xFF);
            int hab = habitat(w, tile);
            int b = p * Herbs.NKNOW, best = -1, bestB = 14;
            for (int h = 0; h < Herbs.N; h++) {
                Herbs.Herb x = Herbs.get(h);
                if (x.habitat != hab && !(hab == Herbs.WET && x.habitat == Herbs.MEADOW)) continue;
                if (!x.inSeason(month) || x.fromYear > year) continue;
                if (w.herbStock[h] > 20 + w.popCount / 5) continue;   // the store has plenty
                for (int u = 0; u < Herbs.NUSE; u++) {
                    int v = w.herbBelief[b + h * Herbs.NUSE + u];
                    if (v > bestB) { bestB = v; best = h; }
                }
            }
            if (best < 0) continue;
            int n = 1 + r.below(3);
            w.herbStock[best] += n;
            w.herbsGathered += n;
        }
    }

    /** What kind of ground a tile is, for herbs. */
    static int habitat(World w, int tile) {
        int t = w.map[tile];
        if (w.sim != null && w.sim.mind.distWater[tile] <= 1) return Herbs.WET;
        if (t == T_TREE || t == T_YOUNG || t == T_SAPLING) return Herbs.FOREST;
        if (t == T_FIELD || t == T_ORCHARD || t == T_STUMP) return Herbs.FARM;
        return Herbs.MEADOW;
    }

    // =====================================================================================
    //  CONDITION -> USE (built once)
    // =====================================================================================
    static final Aff POISONING = Afflictions.BY_NAME.get("Plant or mushroom poisoning");
    public static final int[] USE_OF = new int[Afflictions.COUNT];
    static {
        java.util.Arrays.fill(USE_OF, -1);
        for (Aff a : Afflictions.TABLE) USE_OF[a.id] = useOf(a);
    }

    /** The remedy use (Herbs.U_) that treats condition a, from its name and kind. */
    static int useOf(Aff a) {
        String n = a.name.toLowerCase();
        if (n.contains("worm") || n.contains("hookworm") || n.contains("tapeworm") || n.contains("ascari")) return Herbs.U_WORMS;
        if (a == Catalogue.SCURVY) return Herbs.U_SCURVY;
        if (a == Catalogue.HF || n.equals("heart failure")) return Herbs.U_HEART;
        if (a == Catalogue.HEMOR) return Herbs.U_BIRTH;
        if (n.contains("scabies") || n.contains("lice") || n.contains("fungal skin")) return Herbs.U_SKIN;
        if (a.has(Afflictions.FLUID) && (a.cat == Afflictions.C_INFECT || a.cat == Afflictions.C_DIGEST)) return Herbs.U_BOWEL;
        if (a.cat == Afflictions.C_MENTAL) {
            for (int i = 0; i < a.npsy; i++) if (a.psySlot[i] == PSY_MOOD && a.psyD[i] < 0) return Herbs.U_MOOD;
            for (int i = 0; i < a.npsy; i++) if (a.psySlot[i] == PSY_ANXIETY && a.psyD[i] > 0) return Herbs.U_SLEEP;
            return -1;
        }
        boolean skin = false, chest = false;
        for (int s : a.sites) { if (s == SKIN) skin = true; if (s == AIRWAY || s == L_LUNG || s == R_LUNG) chest = true; }
        if (a.cat == Afflictions.C_INJURY || a == Catalogue.WOUNDINF || skin && (a.sepsis > 0 || a.cat == Afflictions.C_INFECT))
            return Herbs.U_WOUND;
        if (chest && (a.cat == Afflictions.C_INFECT || a.cat == Afflictions.C_RESP)) return Herbs.U_COUGH;
        if (a.sepsis > 0) return Herbs.U_FEVER;
        if (a.pain >= 30) return Herbs.U_PAIN;
        return -1;
    }
}
