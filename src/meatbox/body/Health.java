package meatbox.body;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Catalogue;
import meatbox.illness.CatalogueGbd;
import meatbox.illness.Risk;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;
import static meatbox.illness.Afflictions.*;
import static meatbox.illness.Risk.*;

/**
 * =============================================================================
 *  HEALTH  -  the illnesses a person has: running them, giving new ones.
 * =============================================================================
 *  PersonDay calls, per person per day:
 *    begin()          clear today's accumulators (below)
 *    afflictions()    run every active condition: damage, bleeding, infection,
 *                     contagion, complications, and add up their effects on
 *                     abilities, mind and blood chemistry into the accumulators
 *    rollTrigger()    one draw: does a new condition start today?
 *    monthly()        emergent labels (anaemia, CKD, heart failure...)
 *    delirium()       acute confusion when the blood fails an old or tiny brain
 *
 *  Other files read the accumulators the same day:
 *    BodyChemistry (blOff, immunoPct), Abilities (dis, disReg, fnPen),
 *    Psych (psyAcc, stressAdd), PersonDay (painSum, sev, drv, bedAff, fertPct).
 *
 *  Damage goes through hurt() / bleed() / fluidLoss(), which remember who
 *  did it (w.cause, w.bleeder) so the death report can blame the right thing.
 *  The person's exposure to each risk is in illness/Risk.channel.
 *
 *  Hooks for other code:
 *    nutrition(w,p), exposure(w,p)   read the food model's fat / warmth
 *    addStress(w,p,amount)           behaviour code: loneliness, conflict...
 *    injure(p, mechanism, energy)    behaviour code: fights, accidents
 */
public final class Health {
    public final World w;
    public final Rng rng;
    /** The illness engine for world w: shares w's RNG and registers itself as w.health. */
    public Health(World w) { this.w = w; this.rng = w.rng; w.health = this; }

    // ---- hooks ----------------------------------------------------------------------------
    public static int nutrition(World w, int p) { return w.fat[p]; }
    /** How warm p is kept today (World.warmth), for illness risk. */
    public static int exposure(World w, int p)  { return w.warmth[p]; }
    /** Adds to (or takes from) p's stress, kept within 0..HP_MAX. */
    public static void addStress(World w, int p, int amount) {
        w.stress[p] = (char) Math.max(0, Math.min(HP_MAX, w.stress[p] + amount));
    }
    /** For behaviour code: an assault or accident. mech = Bones.M_*; energy ~20 (fall) .. 150 (crush). */
    public int injure(int p, int mech, int energy, int causeId) {
        return Skeleton.injure(w, this, p, mech, energy, 1, causeId, Config.years(w.age[p]));
    }

    // ---- today's accumulators for the person being updated ---------------------------------
    public long dis;              // parts disabled today
    public int disReg;            // bone regions disabled today
    public boolean bedAff;
    public int painSum, drv, sev;
    public final int[] psyAcc = new int[NPSY];
    public final int[] fnPen = new int[NFN];
    public final int[] blOff = new int[BLOOD2_N];
    public int stressAdd, immunoPct, fertPct, bleedxPct, bmdMonth;
    public boolean newbornCtx;

    /** Clears today's accumulators before a person's conditions are run. */
    public void begin() {
        dis = 0; disReg = 0; bedAff = false; painSum = 0; drv = 0; sev = 0;
        for (int i = 0; i < NPSY; i++) psyAcc[i] = 0;
        for (int i = 0; i < NFN; i++) fnPen[i] = 0;
        for (int i = 0; i < BLOOD2_N; i++) blOff[i] = 0;
        stressAdd = 0; immunoPct = 0; fertPct = 100; bleedxPct = 100; bmdMonth = 0;
    }

    // =====================================================================================
    //  RUN ACTIVE CONDITIONS
    // =====================================================================================
    /**
     * Every condition p holds does today's work. For each slot, in order:
     *   1 noteSeverity  disabled parts, bed, pain, and which condition is worst
     *   2 doDamage      tissue damage, bleeding, infection, spreading to others
     *   3 addEffects    effects on abilities, mind, blood, immunity, fertility
     *   4 rareEvents    one draw: a complication, sudden death, or remission
     *   5 passTime      count down, recover, flare up / settle, or progress
     * Dormant (between-episode) conditions skip 1-3. The order matters: draws.
     * Only the slots held this morning run: a condition caught today starts tomorrow.
     */
    public void afflictions(int p, int years, boolean monthly) {
        if (w.affN[p] == 0) return;
        final int sb = p * NSLOTS;
        int held = 0;                                                  // bit s: slot s was held this morning
        for (int s = 0; s < NSLOTS; s++) if (w.affId[sb + s] != 0) held |= 1 << s;
        while (held != 0) {
            int s = Integer.numberOfTrailingZeros(held);
            held &= held - 1;
            int id = w.affId[sb + s];
            if (id == 0) continue;
            Aff a = TABLE[id];
            int part = w.affPart[sb + s];
            int raw = w.affSev[sb + s];
            boolean dormant = (raw & 0x8000) != 0;
            int sv = raw & 0x7FFF;
            if (!dormant) {
                boolean onBone = a.has(ON_BONE);
                noteSeverity(a, part, sv, onBone);
                doDamage(p, s, a, part, sv, onBone, years);
                addEffects(a, sv, monthly);
            }
            boolean remitNow = rareEvents(p, a, dormant);
            if (w.affId[sb + s] != id) continue;                       // replaced meanwhile
            passTime(p, s, a, sv, dormant, remitNow, monthly);
        }
        meatbox.medicine.Care.relieve(w, this, p);                     // a remedy's pain relief and effect on the mind
        if (drv != 0 && sev >= SERIOUS_SEV) w.recent[p] = (char) drv;
    }

    /** 1. What the condition stops today, its pain, and whether it is the worst one so far. */
    void noteSeverity(Aff a, int part, int sv, boolean onBone) {
        if (a.has(DISABLE)) {
            if (onBone) disReg |= 1 << Bones.REGION[part];
            else dis |= 1L << part;
        }
        if (a.has(BEDRIDDEN)) bedAff = true;
        painSum += a.pain * sv / HP_MAX;
        int score = ((a.dot + a.bleed + a.sepsis) * sv) / HP_MAX + 1;
        for (int i = 0; i < a.nbl; i++) if (a.blSlot[i] == B2_GLU) score += a.blD[i] * sv / HP_MAX / 10;
        if (score > sev) { sev = score; drv = a.id; }
    }

    /** 2. Damage to its part (and the mirror part, and alsoHit parts), bleeding, infection, contagion. */
    void doDamage(int p, int slot, Aff a, int part, int sv, boolean onBone, int years) {
        final int id = a.id;
        int st = w.affStrain[p * NSLOTS + slot];
        if (st != 0) sv = Math.min(4 * HP_MAX, sv * w.stVir[st] / 1000);         // the strain's virulence
        sv = sv * meatbox.medicine.Care.harmPct(w, p, a) / 100;                  // nursing and remedies today
        if (a.dot != 0) {
            int c = Math.max(1, a.dot * sv / HP_MAX);
            c = ageScale(c, years);
            int amt = (c >>> 1) + rng.below(c);                 // 50%..150%
            if (onBone) Skeleton.hurtBone(w, this, p, part, amt, id, years);
            else {
                hurt(p, part, amt, id);
                if (a.has(BOTH) && MIRROR[part] >= 0) hurt(p, MIRROR[part], amt, id);
            }
            for (int k : a.alsoHit) hurt(p, k, amt >>> 1, id);
        }
        if (a.bleed != 0) {
            int amt = ageScale(Math.max(1, a.bleed * sv / HP_MAX), years);
            if (a.has(FLUID)) fluidLoss(p, amt, id); else bleed(p, amt, id);
        }
        if (a.sepsis != 0) {
            int i = p * BLOOD_N + B_PATH;
            w.blood[i] = (char) Math.min(HP_MAX, w.blood[i] + a.sepsis * sv / HP_MAX);
        }
        if (a.spread != 0) meatbox.pathogen.Contagion.spread(w, this, p, slot, a);   // household, camp-mates, carers
    }

    /** 3. Add this condition's effects into today's accumulators (read by Psych, Abilities, BodyChemistry...). */
    void addEffects(Aff a, int sv, boolean monthly) {
        for (int i = 0; i < a.npsy; i++) psyAcc[a.psySlot[i]] += a.psyD[i] * sv / HP_MAX;
        for (int i = 0; i < a.nfn; i++) {
            int pen = a.fnPen[i] * sv / HP_MAX;
            if (a.fnSlot[i] == FN_MANIP) { fnPen[FN_MANIP_L] += pen; fnPen[FN_MANIP_R] += pen; }
            else fnPen[a.fnSlot[i]] += pen;
        }
        for (int i = 0; i < a.nbl; i++) blOff[a.blSlot[i]] += a.blD[i] * sv / HP_MAX;
        stressAdd += a.stressDay;
        immunoPct = Math.max(immunoPct, a.immunoPct);
        fertPct = fertPct * a.fertPct / 100;
        bleedxPct = Math.max(bleedxPct, a.bleedxPct);
        if (monthly) bmdMonth += a.bmdMonth * sv / HP_MAX;
    }

    /**
     * 4. One draw for today's rare events: a complication (leads), sudden death (fatal),
     * or remission. The chances are tiny, so splitting one draw into intervals keeps each
     * chance right while drawing once, not 2-6 times. Returns true if it remits today.
     */
    boolean rareEvents(int p, Aff a, boolean dormant) {
        long act = dormant ? 0 : a.act32;
        if (act + a.remit32 == 0) return false;
        long r = rng.next32();
        if (r >= act) return r < act + a.remit32;
        for (int i = 0; i < a.nlead; i++) {
            if (r < a.lead32[i]) { giveAff(p, a.leadId[i], SAME, -1); return false; }
            r -= a.lead32[i];
        }
        int harm = meatbox.medicine.Treatments.harm(w, a.id);                       // medicine saves some
        if (!w.doomed[p] && (harm >= 100 || rng.below(100) < harm)) { w.doomed[p] = true; w.cause[p] = (char) a.id; }
        return false;
    }

    /** 5. A day passes for the condition in slot s: count down, recover, switch episode, or grow worse. */
    void passTime(int p, int s, Aff a, int sv, boolean dormant, boolean remitNow, boolean monthly) {
        final int i = p * NSLOTS + s;
        int days = w.affDays[i];
        if (a.episodic()) {
            if (--days <= 0) {
                dormant = !dormant;
                days = dormant ? a.epiOff + rng.below(a.epiOffRng + 1) : a.epiOn + rng.below(a.epiOnRng + 1);
            }
        } else if (a.has(CHRONIC)) {
            if (days < 0xFFFF) days++;
        } else if (--days <= 0) {                                   // recovered
            meatbox.pathogen.Contagion.remember(w, p, a.id, w.affStrain[i]);
            clearSlot(p, s);
            if (a.immIdx >= 0) w.immune[p] |= 1L << a.immIdx;
            if (a.thenId >= 0 && (a.then16 >= 65536 || (rng.next32() >>> 16) < a.then16))
                giveAff(p, a.thenId, SAME, -1);
            return;
        }
        if (remitNow) { meatbox.pathogen.Contagion.remember(w, p, a.id, w.affStrain[i]); clearSlot(p, s); return; }
        if (monthly && a.progress != 0) sv = Math.min(HP_MAX, sv + a.progress / 12);
        w.affDays[i] = (char) Math.max(1, days);
        w.affSev[i] = (char) (sv | (dormant ? 0x8000 : 0));
    }

    /**
     * Empties condition slot s of p, releasing its strain (if catching) so the strain's live count stays right.
     */
    public void clearSlot(int p, int s) {
        int i = p * NSLOTS + s;
        int st = w.affStrain[i];
        if (st != 0) { if (w.stLive[st] > 0) w.stLive[st]--; w.affStrain[i] = 0; }
        w.affId[i] = 0; w.affPart[i] = 0; w.affDays[i] = 0; w.affSev[i] = 0;
        w.affN[p]--;
    }

    /** Babies get hit 4x as hard, toddlers 2x. */
    public static int ageScale(int v, int years) {
        if (years < 1) return v << 2;
        if (years < 5) return v << 1;
        return v;
    }

    // =====================================================================================
    //  DAMAGE
    // =====================================================================================
    /** Remove HP from one part. If that loses a VITAL part (or the second of a pair), remember who did it. */
    public void hurt(int p, int part, int amount, int id) {
        if (amount <= 0) return;
        int i = p * NPARTS + part;
        int h = w.hp[i];
        if (h == 0) return;
        int nv = h - amount;
        if (nv > 0) { w.hp[i] = (char) nv; w.hurtMask[p] |= 1L << part; return; }
        w.hp[i] = 0;
        w.hurtMask[p] &= ~(1L << part);
        if (((vitalMask >>> part) & 1) != 0) w.cause[p] = (char) id;
        else if (((pairMask >>> part) & 1) != 0) {
            int other = (part & 1) == 1 ? part + 1 : part - 1;          // L_LUNG=11/R_LUNG=12, L_KIDNEY=19/R=20
            if (other >= 0 && other < NPARTS && ((pairMask >>> other) & 1) != 0 && w.hp[p * NPARTS + other] == 0)
                w.cause[p] = (char) id;
        }
    }

    /** Blood loss. Clotting: liver failure and haemophilia make the same wound bleed more. */
    public void bleed(int p, int amount, int id) {
        if (amount <= 0) return;
        int liver = w.hp[p * NPARTS + LIVER];
        int mul = bleedxPct + (liver < 5000 ? (5000 - liver) / 50 : 0);
        amount = amount * mul / 100;
        int bb = p * BLOOD_N;
        int vol = w.blood[bb + B_VOL];
        w.blood[bb + B_VOL] = (char) Math.max(0, vol - amount);
        int hgb = w.blood2[p * BLOOD2_N + B2_HB];                              // lost red cells: refilled with plasma
        w.blood2[p * BLOOD2_N + B2_HB] = (char) Math.max(500, hgb - hgb * amount / HP_MAX);
        w.bleeder[p] = (char) id;
    }

    /** Dehydration: volume lost, red cells kept. */
    public void fluidLoss(int p, int amount, int id) {
        int bb = p * BLOOD_N;
        w.blood[bb + B_VOL] = (char) Math.max(0, w.blood[bb + B_VOL] - amount);
        w.bleeder[p] = (char) id;
    }

    // =====================================================================================
    //  GIVING A CONDITION
    // =====================================================================================
    public boolean hasAff(int p, int id) {
        if (w.affN[p] == 0) return false;
        int sb = p * NSLOTS;
        for (int s = 0; s < NSLOTS; s++) if (w.affId[sb + s] == id) return true;
        return false;
    }

    /**
     * Give condition id to p. override = a part (or bone) or SAME; sevOverride = -1 for random.
     * In order: can they get it, which slot, where, how long, how bad; then the
     * hit, lasting damage, follow-on conditions, death, pregnancy, and the log.
     * Returns false if they could not get it (wrong sex, immune, age, already have it, no slot).
     */
    /** Give a catching disease with a known strain (contact or spillover). */
    public boolean giveCase(int p, int id, int strain) {
        nextStrain = strain;
        boolean ok = giveAff(p, id, SAME, -1);
        nextStrain = 0;
        return ok;
    }
    int nextStrain;
    static final boolean HLA_OFF = "off".equals(System.getProperty("meatbox.hla"));

    /**
     * Gives p condition `id`: finds a free slot (or one it may replace), picks the body site (override, or by the
     * condition's rules), sets its length and severity (sevOverride >= 0 forces it), and applies the first hit.
     * False when there is no room for it.
     */
    public boolean giveAff(int p, int id, int override, int sevOverride) {
        Aff a = TABLE[id];
        int years = Config.years(w.age[p]);
        int free = freeSlot(p, id, a, years);
        if (free < 0) return false;

        boolean onBone = a.has(ON_BONE);
        int part = pickSite(a, onBone, override);
        int days = a.episodic() ? a.epiOn + rng.below(a.epiOnRng + 1)
                 : a.has(CHRONIC) ? 1
                 : Math.max(1, Math.min(0xFFFF, a.durMin + rng.below(a.durRng + 1)));
        int sv = sevOverride >= 0 ? sevOverride : a.sevMin + rng.below(a.sevMax - a.sevMin + 1);
        int i = p * NSLOTS + free;
        int strain = nextStrain != 0 ? nextStrain : a.spread != 0 ? meatbox.pathogen.Contagion.outsideStrain(w, id) : 0;
        nextStrain = 0;
        if (strain != 0) {                                     // HLA: how well this body sees the strain [tune]
            int seen = HLA_OFF ? 1 : meatbox.pathogen.Contagion.presented(w, p, strain);
            if (seen == 0) { sv = sv * 13 / 10; days = days * 13 / 10; }
            else if (seen == 2) { sv = sv * 4 / 5; days = Math.max(1, days * 17 / 20); }
            days = Math.min(0xFFFF, Math.max(1, days));
            w.stCases[strain]++; w.stLive[strain]++;
        }
        w.affStrain[i] = (char) strain;
        w.affId[i] = (char) id; w.affPart[i] = (char) part; w.affDays[i] = (char) days;
        w.affSev[i] = (char) Math.max(1, Math.min(HP_MAX, sv));
        w.affN[p]++;
        w.caseCount[id]++;

        firstHit(p, id, a, onBone, part, sv, years);
        lastingDamage(p, a, onBone, part, sv);
        if (a.mech >= 0) Skeleton.injure(w, this, p, a.mech, a.energy, a.impacts, id, years);
        for (int k = 0; k < a.nonset; k++)
            if ((rng.next32() >>> 16) < a.onset16[k]) giveAff(p, a.onsetId[k], SAME, -1);
        if (a.has(SUDDEN) && !w.doomed[p]) { w.doomed[p] = true; w.cause[p] = (char) id; }
        else if (a.caseFatal32 != 0 && !w.doomed[p] && rng.next32() < (strain == 0 ? a.caseFatal32 : Math.min(0xFFFFFFFFL, a.caseFatal32 * w.stVir[strain] / 1000)) * meatbox.medicine.Treatments.harm(w, id) / 100) { w.doomed[p] = true; w.cause[p] = (char) id; }
        if (w.preg[p] > 0) duringPregnancy(p, a);
        if (!a.has(QUIET) && (a.cat == C_CANCER || a.cat == C_MENTAL || a.cat == C_NEURO || a.cat == C_CONGEN))
            w.log(w.personName(p) + ": " + a.name);
        return true;
    }

    /** The first empty slot, or -1 if p can't get a right now. Draws no random numbers. */
    private int freeSlot(int p, int id, Aff a, int years) {
        if ((w.sex[p] == SEX_M ? a.mMul : a.fMul) == 0) return -1;
        if (a.immIdx >= 0 && ((w.immune[p] >>> a.immIdx) & 1) != 0) return -1;
        if (a.trigger == NONE && (years < a.minAge || years > a.maxAge)) return -1;
        int sb = p * NSLOTS, free = -1;
        for (int s = 0; s < NSLOTS; s++) {
            int cur = w.affId[sb + s];
            if (cur == id) return -1;
            if (cur == 0 && free == -1) free = s;
        }
        if (free == -1) w.slotFull++;
        return free;
    }

    /** The part (or bone) it sits on: the override, or a random one of its sites. */
    private int pickSite(Aff a, boolean onBone, int override) {
        if (override != SAME && !(onBone && override >= Bones.NBONES)) return override;
        int site = a.sites[rng.below(a.sites.length)];
        return onBone ? Bones.pickBone(rng, site) : site;
    }

    /** The damage done on day one (Aff.hit, scaled by severity): the site, its mirror, alsoHit parts. */
    private void firstHit(int p, int id, Aff a, boolean onBone, int part, int sv, int years) {
        if (a.hit == 0) return;
        int h = a.hit * sv / HP_MAX;
        if (onBone) Skeleton.hurtBone(w, this, p, part, h, id, years);
        else {
            hurt(p, part, h, id);
            if (a.has(BOTH) && MIRROR[part] >= 0) hurt(p, MIRROR[part], h, id);
        }
        for (int k : a.alsoHit) hurt(p, k, h, id);
    }

    /** A chance of a part disabled for good (Aff.perm), and a bone region deformed (Aff.deform). */
    private void lastingDamage(int p, Aff a, boolean onBone, int part, int sv) {
        if (a.perm16 != 0 && (rng.next32() >>> 16) < a.perm16) {
            int pp = a.permPart == SAME ? (onBone ? -1 : part)
                   : a.permPart == ANY_LIMB ? LIMB_MUSCLES[rng.below(4)]
                   : a.permPart == ANY_LEG ? (rng.below(2) == 0 ? L_LEG_M : R_LEG_M) : a.permPart;
            if (pp >= 0 && ((w.lame[p] >>> pp) & 1) == 0) {
                w.lame[p] |= 1L << pp;
                w.disabledN++;
                w.log(w.personName(p) + ": " + Body.name(pp) + " disabled for good (" + a.name + ")");
            }
        }
        if (a.deformReg >= 0) {
            int ri = p * Bones.NREG + a.deformReg;
            int loss = rng.below(a.deformPct + 1) * sv / HP_MAX;
            w.regCap[ri] = (byte) Math.max(20, (w.regCap[ri] & 0xFF) - loss);
            Skeleton.regionUpdate(w, p, a.deformReg);
        }
    }

    /** A pregnant woman: miscarriage, or a flag that will harm the baby at birth. */
    private void duringPregnancy(int p, Aff a) {
        if (a.has(END_PREG)) { w.preg[p] = -90; w.miscarriages++; }
        else if (a == Catalogue.RUBELLA) w.pregFlags[p] |= PF_RUBELLA;
        else if (a == Catalogue.SYPHILIS) w.pregFlags[p] |= PF_SYPHILIS;
        else if (a == CatalogueGbd.ZIKA) w.pregFlags[p] |= PF_ZIKA;
    }

    // =====================================================================================
    //  ROLLS: is there a new case today?
    // =====================================================================================
    /**
     * ONE random number against the pre-summed worst-case total for this person's
     * sex and age band: usually "no". On a hit, find which condition (binary search)
     * and accept it with chance (this person's real multiplier / worst case).
     */
    public void rollTrigger(int p, int trig, boolean child, int years) {
        if (trig == CHOP) w.labour[p] = (char) Math.min(HP_MAX, w.labour[p] + 300);
        int sex = w.sex[p];
        int band = Math.min(NBAND - 1, years / 5);
        long total = TOTAL[trig][sex][band];
        if (total == 0) return;
        long r = rng.next32();
        if (r >= total) return;
        long[] cum = CUM[trig][sex][band];
        int lo = 0, hi = cum.length - 1;
        while (lo < hi) { int mid = (lo + hi) >>> 1; if (r < cum[mid]) hi = mid; else lo = mid + 1; }
        Aff a = TABLE[CUM_ID[trig][sex][band][lo]];
        if (a.spread != 0 && !meatbox.pathogen.Contagion.imported(w, a.id)) return;   // catching: most cases now come from contact
        if (accept(p, a, years)) giveAff(p, a.id, SAME, -1);
    }

    /** Event triggers (birth, bereavement, trauma): every condition rolls independently. */
    public void rollEvent(int p, int trig, int sevOverride) {
        int years = Config.years(w.age[p]);
        newbornCtx = trig == NEWBORN;
        for (int id : EVENT_IDS[trig]) {
            Aff a = TABLE[id];
            if (a.eventRate32 == 0 || rng.next32() >= a.eventRate32) continue;
            if (accept(p, a, years)) giveAff(p, id, SAME, sevOverride);
        }
        newbornCtx = false;
    }

    /**
     * Does p actually get condition a after a trigger roll? Outside its ages, never. Otherwise with chance
     * (p's own risk multiplier / the worst case the roll assumed), so rolls can use one table for everyone.
     */
    public boolean accept(int p, Aff a, int years) {
        if (w.vacc[p] != 0 && a.spread != 0) {
            meatbox.pathogen.Profiles.Prof f = meatbox.pathogen.Profiles.of(a.id);
            if (f != null && meatbox.medicine.Treatments.immune(w, p, f)) return false;
        }
        if (years < a.minAge || years > a.maxAge) return false;
        double m = mult(p, a);
        if (m <= 0) return false;
        if (m >= a.cap) return true;
        return rng.next32() < (long) (m / a.cap * 4294967296.0);
    }

    /** This person's real risk multiplier for a condition (<= a.cap). */
    public double mult(int p, Aff a) {
        double m = meatbox.medicine.Treatments.prevent(w, a.id) / 100.0;
        if (a.geneFam >= 0) m *= Genes.mult(w.liab[p * Genes.NFAM + a.geneFam] & 0xFF, a.geneFold);
        for (int i = 0; i < a.nch; i++) {
            double v = Risk.channel(w, this, p, a.ch[i]) / 10000.0;
            switch (a.chMode[i]) {
                case 0: m *= 1 + (a.chMax[i] - 1) * v; break;
                case 1: if (v <= 0) return 0; m *= a.chMax[i] * v; break;
                default: m *= 1 - (1 - a.chMax[i]) * v; break;
            }
        }
        for (int i = 0; i < a.nafter; i++) {
            if (a.afterMul[i] == -2) {
                int ix = TABLE[a.afterId[i]].immIdx;
                if (ix < 0 || ((w.immune[p] >>> ix) & 1) == 0) return 0;
                continue;
            }
            boolean has = hasAff(p, a.afterId[i]);
            if (a.afterMul[i] < 0) { if (!has) return 0; }
            else if (has) m *= a.afterMul[i];
        }
        return m;
    }

    // =====================================================================================
    //  MONTHLY: bones, emergent labels
    // =====================================================================================
    public void monthly(int p, int years) {
        Skeleton.monthly(w, p, years, bmdMonth);
        Genome.monthly(w, p, years);                                    // hungry childhood months stunt growth
        w.labour[p] = (char) (w.labour[p] * 4 / 5);
        final int hb = p * NPARTS;
        final char[] hp = w.hp;
        if (w.bmd[p] < OSTEO_BMD) giveAff(p, Catalogue.OSTEOPOROSIS.id, SAME, -1);
        if (w.blood2[p * BLOOD2_N + B2_HB] < HB_ANAEMIA) giveAff(p, Catalogue.ANAEMIA.id, SAME, -1);
        if (hp[hb + L_KIDNEY] + hp[hb + R_KIDNEY] < HP_MAX) giveAff(p, Catalogue.CKD.id, SAME, -1);
        if (hp[hb + HEART] < 4000) giveAff(p, Catalogue.HF.id, SAME, -1);
        if (hp[hb + VESSELS] < 6000) giveAff(p, Catalogue.ATHERO.id, SAME, -1);
        if (hp[hb + NERVES] < 6000) giveAff(p, Catalogue.NEUROPATHY.id, SAME, -1);
        if (years >= 3 && w.func[p * NFN + FN_VISION] < 1000) giveAff(p, Catalogue.BLINDNESS.id, SAME, -1);
        if (years >= 3 && w.func[p * NFN + FN_HEARING] < 1000) giveAff(p, Catalogue.DEAFNESS.id, SAME, -1);
        if (years >= 50 && (hp[hb + L_LEG_M] + hp[hb + R_LEG_M] + hp[hb + L_ARM_M] + hp[hb + R_ARM_M]) < 2 * HP_MAX)
            giveAff(p, Catalogue.SARCOPENIA.id, SAME, -1);
        if (Math.min(Math.min(hp[hb + L_KNEE], hp[hb + R_KNEE]), Math.min(hp[hb + L_HIP], hp[hb + R_HIP])) < 5000)
            giveAff(p, Catalogue.OA_LABEL.id, SAME, -1);
        if (nutrition(w, p) < 2500) giveAff(p, Catalogue.MALNUTRITION.id, SAME, -1);
        if (years >= 30 && hp[hb + MOUTH] < 3000) giveAff(p, CatalogueGbd.EDENTULISM.id, SAME, -1);
    }

    /** Daily: acute delirium in the vulnerable (elderly, small children) when the blood is failing the brain. */
    public void delirium(int p, int years, int perf, int temp, int waste, int glu, int path) {
        if (years >= 5 && years < 65) return;
        if (temp >= 3900 || waste > UREMIA_T || glu < 300 || perf < 6500 || path > SEPSIS_T)
            giveAff(p, Catalogue.DELIRIUM.id, SAME, -1);
    }
}
