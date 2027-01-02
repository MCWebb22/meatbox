package meatbox.core;

import meatbox.body.Abilities;
import meatbox.body.BodyChemistry;
import meatbox.body.Health;
import meatbox.body.Skeleton;
import meatbox.build.Settlement;
import meatbox.build.Water;
import meatbox.land.Food;
import meatbox.mind.Psych;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;
import static meatbox.illness.Afflictions.*;
import static meatbox.illness.Catalogue.*;

/**
 * =============================================================================
 *  PERSON DAY  -  one person, one day, in nine steps.
 * =============================================================================
 *  Sim.day() calls run(p) for every living person. Each step is one method
 *  below, in the order they run:
 *
 *    1 age()          a day older; is it their monthly check today?
 *    2 conditions()   every illness they have does its work (Health)
 *    3 eatAndWarm()   drink, eat from the store, how cold they get
 *    4 bloodstream()  oxygen, infection, temperature, toxins, heart rate,
 *                     and one "systemic stress" number for the organs
 *    5 bodyHeals()    organs heal, age, wear and suffer that stress; starving
 *                     and freezing bodies are damaged; bones knit
 *    6 abilities()    pain, what the body can do, bed or not, state of mind
 *    7 pregnancy()    carry, give birth, breastfeed, or maybe conceive
 *    8 new illness? and what they do today (Mind)
 *    9 diesToday()    did anything kill them? who gets the blame?
 *
 *  KEEP THE ORDER. Steps draw random numbers; moving one changes the world
 *  (the regression test will say so).
 *
 *  The fields below hand results from one step to the next. They only mean
 *  something during run(p) for the current person.
 */
public final class PersonDay {
    final World w;
    final Health h;
    final Sim sim;

    final BodyChemistry chem;
    final Abilities abilities;

    PersonDay(Sim sim) {
        this.sim = sim; this.w = sim.w; this.h = sim.h;
        this.chem = new BodyChemistry(h);
        this.abilities = new Abilities(h);
    }

    // ---- today's numbers for the person being run -------------------------------------
    int p, years;          // who, and their age in whole years
    boolean monthly;       // once every 30 days per person (staggered)
    int painSum;           // pain from conditions (and hunger), before scaling
    int sev, drv;          // worst condition today: its score and its id
    int fat;               // energy reserve after today's meal
    int hyd;               // body water after today's drink (0..10000)
    long coldDrop;         // how far the core cooled, hundredths C
    int perf, temp, path, waste, glu;   // blood: O2 delivery, core temp, infection, toxins, glucose
    int stress, coldStress, sugarStress;   // systemic stress, and the cold / sugar shares of it
    int healPct;           // healing speed today (hunger slows it)
    long painParts;        // pain from damaged parts, before scaling

    /** One whole day for person p. */
    void run(int p) {
        this.p = p;
        age();
        conditions();
        eatAndWarm();
        meatbox.medicine.Care.support(w, p);                     // a carer's water, broth and warmth
        bloodstream();
        bodyHeals();
        abilities();
        pregnancy();
        h.rollTrigger(p, DISEASE, years < CHILD_AGE, years);      // 8a. a new illness?
        sim.act(p, years);                                        // 8b. what they do (Mind)
        if (diesToday()) w.kill(p);
    }

    // =====================================================================================
    //  1. AGE
    // =====================================================================================
    void age() {
        int ageDays = w.age[p];
        if (ageDays < 0xFFFF) ageDays++;
        w.age[p] = (char) ageDays;
        years = Config.years(ageDays);
        if (years >= FERTILE_MIN && w.sex[p] == SEX_M) w.menCount++;
        monthly = (w.day + p) % 30 == 0;
    }

    // =====================================================================================
    //  2. CONDITIONS  (the work is in Health.afflictions)
    // =====================================================================================
    void conditions() {
        h.begin();
        h.afflictions(p, years, monthly);
        painSum = h.painSum;
        sev = h.sev;
        drv = h.drv;
    }

    // =====================================================================================
    //  3. WATER, FOOD AND COLD
    // =====================================================================================
    void eatAndWarm() {
        // Water first: at the river, the well, a tap, or from the camp store.
        int tile = (w.y[p] & 0xFF) * MAP_W + (w.x[p] & 0xFF);
        hyd = Water.drink(w, p, years, sim.mind.distWater[tile]);
        if (hyd < HYD_THIRST) painSum += (HYD_THIRST - hyd) / 150;           // thirst hurts

        // Cold: how far their home (house + clothes) is below comfort, minus whatever the fire covers.
        int coldDef = Math.max(0, COLD_COMFORT - (w.outT - meatbox.weather.Weather.chill(w, p) + Settlement.warmth(w, p) + meatbox.market.Market.warmth(w, p)));
        coldDef -= (int) (((long) coldDef * w.fireQ) >>> 16);

        int need = Food.baseNeed(w, p, years);
        need += need * NEED_COLD_PCT * coldDef / 10000;        // shivering burns food
        int fat = w.fat[p];
        if (fat < FAT_IMMUNE)                                  // metabolism slows when starving
            need -= need * NEED_THRIFT_PCT * (FAT_IMMUNE - fat) / (100 * FAT_IMMUNE);
        int want = fat < HP_MAX ? need + need * REFEED_PCT / 100 : need;
        int ate = eat(want);
        meatbox.diet.Diet.daily(w, p, years, ate, want, milkFrom);   // protein, vitamins, iron (diet/Diet)
        int bal = ate - need, resDays = Food.reserveDays(years) * (24 + w.konst[p]) / 32;
        if (bal >= 0) fat += bal * REFEED_EFF * (HP_MAX / 100) / (need * resDays);
        else fat += bal * HP_MAX / (need * resDays);
        fat = Math.max(0, Math.min(HP_MAX, fat));
        w.fat[p] = (char) fat;
        this.fat = fat;
        if (fat < FAT_HUNGER_PAIN) painSum += (FAT_HUNGER_PAIN - fat) / 100;

        // How much the core cools: babies 3x, toddlers 2x, the old 1.5x; thin people
        // up to 2x (no insulation, no fuel to shiver with); constitution +-25 %.
        int ageQ = years < 1 ? 12 : years < 5 ? 8 : years < 15 ? 5 : years >= 70 ? 6 : 4;
        long drop = (long) coldDef * COLD_K_ADULT * ageQ / 400;
        drop = drop * (HP_MAX - Math.min(fat, 5000)) / 5000;
        drop = drop * (24 + w.konst[p]) / 32;
        w.warmth[p] = (char) Math.max(0, HP_MAX - drop * HP_MAX / 700);
        coldDrop = drop;
    }

    int milkFrom;          // who breastfed the person today (NOBODY = ate from the store)

    /** Today's meal: babies drink their mother's (or a wet nurse's) milk, everyone else eats from the store. Returns kcal. */
    int eat(int want) {
        int mom = years < 1 ? w.carerOf(p) : NOBODY;
        if (mom != NOBODY && mom != w.livingMother(p) && !(w.sex[mom] == SEX_F && w.preg[mom] < 0)) mom = NOBODY;   // a foster parent who is not nursing has no milk
        milkFrom = mom;
        if (mom != NOBODY) {                  // breastfed: mother eats for both
            int milkQ = meatbox.household.Hearths.OFF ? w.foodQ : meatbox.household.Hearths.milkQ(w, mom);
            if (w.fat[mom] < FAT_MILK) milkQ = milkQ * w.fat[mom] / FAT_MILK;
            return (int) (((long) want * milkQ) >>> 16);
        }
        w.demand += want;
        int ate;
        if (!meatbox.household.Hearths.OFF) ate = meatbox.household.Hearths.eat(w, p, want);   // from their own hearth's larder
        else {
            int q = w.foodQ;                                   // short rations aren't shared equally (orphans first, grandmothers' grandchildren last)
            if (q < 65536) q = Math.max(0, Math.min(65536, 2 * q - (meatbox.people.Rearing.rationRank(w, p, years) << 8)));
            ate = (int) Math.min(w.food, ((long) want * q) >>> 16);
            w.food -= ate;
        }
        w.eaten += ate;
        if (years >= 5 && w.milkPct > 0 && !meatbox.body.Genome.lactase(w, p))    // [src~] fresh milk without lactase: bloating,
            ate -= ate * w.milkPct * 30 / 10000;                                  // diarrhoea; cheese and yoghurt keep the rest
        if (years < 1) ate = ate * ORPHAN_MILK_PCT / 100;      // no milk: a poor substitute
        return ate;
    }

    // =====================================================================================
    //  4. BLOODSTREAM
    // =====================================================================================
    /** Today's blood, in order: chemistry, volume, oxygen to the tissues, infection, temperature, toxins, heart rate. */
    void bloodstream() {
        final int bb = p * BLOOD_N, b2 = p * BLOOD2_N;
        chem.update(p, years, fat);
        int vol = Math.min(HP_MAX, w.blood[bb + B_VOL] + VOL_REGEN);
        w.blood[bb + B_VOL] = (char) vol;
        perf = oxygen(vol);
        chem.pressure(p, vol);
        path = infection();
        int meta = w.blood2[b2 + B2_META];
        temp = (int) Math.max(2000, Math.min(4300, (path >>> 3) + 3700 + (meta - HP_MAX) / 20) - coldDrop);   // fever; thyroid heat; cold
        w.blood[bb + B_TEMP] = (char) temp;
        waste = toxins();
        heartRate(vol, meta);
        glu = w.blood2[b2 + B2_GLU];
        systemicStress();
    }

    /** SpO2 from lungs, airway and diaphragm; then oxygen reaching the tissues (B_PERF), which it returns. */
    private int oxygen(int vol) {
        final char[] hp = w.hp, blood = w.blood;
        final int hb = p * NPARTS, bb = p * BLOOD_N;
        // breathing needs both lungs' worth of tissue, an open airway and a working diaphragm
        int lungs = (hp[hb + L_LUNG] + hp[hb + R_LUNG]) / 2;
        int breath = Math.min(Math.min(HP_MAX, hp[hb + AIRWAY] * 2), Math.min(HP_MAX, hp[hb + CORE_M] * 3 / 2));
        int o2 = (lungs * 4 / 10 + 6000) * breath / HP_MAX;     // SpO2 = 60% + 40% * lungs
        blood[bb + B_O2] = (char) o2;
        int hbv = w.blood2[p * BLOOD2_N + B2_HB];
        int carry = (int) ((long) o2 * Math.min(HP_MAX, hbv * 10 / 8) / HP_MAX);   // anaemia: the heart compensates down to ~80% Hb [tune]
        int volc = Math.min(HP_MAX, (vol * 5) >>> 2);           // vessels hide early loss
        int t = (int) ((long) carry * volc / HP_MAX);
        int pump = Math.min(HP_MAX, hp[hb + HEART] * 15 / 10);  // heart reserve
        pump = pump * (6000 + hp[hb + VESSELS] * 4 / 10) / HP_MAX;   // hardened arteries
        int perf = Math.min(HP_MAX, (int) ((long) pump * t / HP_MAX));
        blood[bb + B_PERF] = (char) perf;
        return perf;
    }

    /** Infection in the blood (B_PATH) grows, and the immune system clears some. Returns the new level. */
    private int infection() {
        final int bb = p * BLOOD_N;
        int imm = chem.immunity(p, years) * IMMUNE_CLEAR / HP_MAX;   // always called: it updates w.immun
        int path = w.blood[bb + B_PATH];
        if (path == 0) return 0;
        path += path >>> PATH_GROWTH_SH;                       // infection grows...
        if (fat < FAT_IMMUNE) imm = imm * (40 + 60 * fat / FAT_IMMUNE) / 100;  // [src] malnutrition
        path = Math.min(HP_MAX, Math.max(0, path - imm));      // ...immune system clears
        w.blood[bb + B_PATH] = (char) path;
        return path;
    }

    /** Toxins (B_WASTE): made every day, cleared by kidneys and liver in proportion to blood flow. */
    private int toxins() {
        final char[] hp = w.hp;
        final int hb = p * NPARTS, bb = p * BLOOD_N;
        int kid = hp[hb + L_KIDNEY] + hp[hb + R_KIDNEY];
        int clear = (int) (((long) (kid + hp[hb + LIVER]) * perf) / (100L * HP_MAX));
        int waste = Math.min(HP_MAX, Math.max(0, w.blood[bb + B_WASTE] + WASTE_GEN - clear));
        w.blood[bb + B_WASTE] = (char) waste;
        return waste;
    }

    /** Heart rate: by age, up with blood loss, fever, thyroid and anaemia. */
    private void heartRate(int vol, int meta) {
        int hbv = w.blood2[p * BLOOD2_N + B2_HB];
        int hr = years < 1 ? 130 : years < 10 ? 95 : 75;
        hr += (HP_MAX - vol) >>> 6;
        hr += (temp - 3700) >> 4;                              // fever up, hypothermia down
        hr += (meta - HP_MAX) / 200;
        if (hbv < HP_MAX) hr += (HP_MAX - hbv) / 150;          // anaemia: the heart races
        w.blood[p * BLOOD_N + B_HR] = (char) Math.max(20, Math.min(220, hr));
    }

    /** "The blood is failing the organs", as one number (0..16383). */
    void systemicStress() {
        int stress = 0;
        if (perf < PERF_OK) stress += PERF_OK - perf;          // starvation of O2
        if (path > SEPSIS_T) stress += path - SEPSIS_T;        // sepsis
        if (waste > UREMIA_T) stress += (waste - UREMIA_T) >>> 1;  // toxins
        if (temp > HEAT_T) stress += (temp - HEAT_T) << 2;     // heat
        coldStress = temp < HYPO_T ? (HYPO_T - temp) << 1 : 0;   // hypothermia [tune]
        stress += coldStress;
        sugarStress = glu > GLU_COMA ? (glu - GLU_COMA) : glu < 250 ? (250 - glu) * 20 : 0;  // ketoacidosis / hypo
        stress += sugarStress;
        this.stress = Math.min(16383, stress);
    }

    // =====================================================================================
    //  5. BODY: heal, age, wear, suffer the stress
    // =====================================================================================
    void bodyHeals() {
        int sen = 0;
        int over = years - ((w.konst[p] & 0xFF) + SEN_ONSET - 8);
        if (over > 0) sen = Math.min(0xFFFF, (over * over) >>> SEN_SHIFT);
        healPct = fat >= FAT_HEAL ? 100 : 25 + 75 * fat / FAT_HEAL;   // hungry heal slowly
        final boolean worn = chem.wear(p);
        // Fast path (most days for most people): no ageing, stress or wear, so only
        // parts below full can change. Same result as the full loop, less work.
        if (sen == 0 && stress == 0 && !worn) healHurtParts();
        else healAllParts(sen, worn);

        if (fat < FAT_WASTING) {                               // [tune] reserve gone: wasting
            int s = Health.ageScale(FAT_WASTING - fat, years); // 0..1000, children x2-4
            h.hurt(p, HEART,  s * 3 / 10, STARVATION.id);      // cardiac wasting, arrhythmia
            for (int m : LIMB_MUSCLES) h.hurt(p, m, s / 5, STARVATION.id);   // muscle
            h.hurt(p, SMALL_INT, s * 3 / 20, STARVATION.id);   // gut lining
            h.hurt(p, LIVER,  s / 10,     STARVATION.id);
        }
        if (hyd < HYD_DAMAGE) {                                // [src~] severe dehydration: kidneys, then brain and heart
            int s = Health.ageScale((HYD_DAMAGE - hyd) / 2, years);
            h.hurt(p, L_KIDNEY, s, DEHYDRATION.id);
            h.hurt(p, R_KIDNEY, s, DEHYDRATION.id);
            h.hurt(p, BRAIN, s / 2, DEHYDRATION.id);
            h.hurt(p, HEART, s / 3, DEHYDRATION.id);
        }
        if (temp < HYPO_HEART_T)                               // [tune] cold heart misfires
            h.hurt(p, HEART, HYPO_HEART_T - temp, HYPOTHERMIA.id);
        Skeleton.dailyHeal(w, p, years, healPct);
        if (monthly) h.monthly(p, years);
    }

    /** Heal only the parts listed in w.hurtMask[p] (between 0 and full). Adds up their pain. */
    void healHurtParts() {
        final char[] hp = w.hp;
        final int hb = p * NPARTS;
        long m = w.hurtMask[p], healed = 0, pain = 0;
        while (m != 0) {
            int k = Long.numberOfTrailingZeros(m);
            m &= m - 1;
            int v = hp[hb + k] + (healPct == 100 ? REGEN[k] : REGEN[k] * healPct / 100);
            if (v >= HP_MAX) { v = HP_MAX; healed |= 1L << k; }
            hp[hb + k] = (char) v;
            pain += (HP_MAX - v) * PAINW[k];
        }
        w.hurtMask[p] &= ~healed;
        painParts = pain;
    }

    /** Every part: heal or scar, age, take the systemic stress. Rebuilds w.hurtMask[p]. */
    void healAllParts(int sen, boolean worn) {
        final char[] hp = w.hp;
        final int hb = p * NPARTS;
        final int[] wear = chem.wear;
        final int stress4 = stress * 4;
        long mask = 0, pain = 0;
        for (int k = 0; k < NPARTS; k++) {
            int v = hp[hb + k];
            if (v == 0) continue;                              // lost stays lost
            if (worn && wear[k] != 0) v -= wear[k];            // scarring: no healing today
            else v += healPct == 100 ? REGEN[k] : REGEN[k] * healPct / 100;
            if (sen != 0) v -= (sen * AGEW[k]) >>> 4;          // ageing loss = sen * AGEW / 16
            if (stress4 != 0) v -= (stress4 * O2X64[k]) >>> 16; // = stress * o2 / 256
            v = v < 0 ? 0 : v > HP_MAX ? HP_MAX : v;
            hp[hb + k] = (char) v;
            pain += (HP_MAX - v) * PAINW[k];
            if (v != 0 && v < HP_MAX) mask |= 1L << k;
        }
        w.hurtMask[p] = mask;
        painParts = pain;
    }

    // =====================================================================================
    //  6. ABILITIES + PAIN + MIND
    // =====================================================================================
    void abilities() {
        int pain = (int) Math.min(HP_MAX, (painParts >>> PAIN_SHIFT) + painSum * PAIN_AFF_SCALE + w.bonePain[p]);
        w.blood[p * BLOOD_N + B_PAIN] = (char) pain;
        abilities.compute(p, years, perf, pain);
        w.bed[p] = h.bedAff || pain >= PAIN_BED || perf < BED_PERF || temp >= BED_TEMP
                 || temp < HYPO_BED_T || fat < FAT_BED || hyd < HYD_BED || w.boneBed[p];
        if (w.bed[p] && w.bedDays[p] < 31) w.bedDays[p]++;
        h.delirium(p, years, perf, temp, waste, glu, path);
        Psych.compute(w, h, p, years);
        abilities.workCapacity(p);
    }

    private static final int PILL = meatbox.tech.Techs.get("pill").id;

    /** Living children of p in the band. */
    private int children() {
        int n = 0;
        for (int c = 0; c < w.popHi; c++) if (w.alive[c] && w.livingMother(c) == p) n++;
        return n;
    }

    // =====================================================================================
    //  7. PREGNANCY
    // =====================================================================================
    void pregnancy() {
        final int hb = p * NPARTS;
        int pr = w.preg[p];
        if (pr > 0) {
            w.preg[p] = (short) --pr;
            if (pr == 0) sim.giveBirth(p);
        } else if (pr < 0) {
            w.preg[p] = (short) Math.min(0, pr + meatbox.people.Rearing.pauseStep(w, fat));   // nursing pause (people/Rearing)
        } else if (w.sex[p] == SEX_M) {
            if (years >= FERTILE_MIN) w.menFertSum += (long) h.fertPct * w.hp[hb + GONADS] / HP_MAX;
        } else if (w.sex[p] == SEX_F && years >= FERTILE_MIN && years <= FERTILE_MAX
                   && w.menPrev != 0 && fat > FAT_FERTILE_LO) {
            // fertility: her conditions and organs, times the average man's (male infertility)
            long fert = (long) h.fertPct * Math.min(w.hp[hb + GONADS], w.hp[hb + UTERUS]) / HP_MAX * w.menFertPrev / 100;
            fert = fert * meatbox.society.Bonds.conceivePct(w, p) / 100;   // married women; the unmarried less often
            fert = years >= sterileAge(w.serial[p]) ? 0 : fert * fecundPct(years) / 100;   // falls with age; then sterile
            if (meatbox.industry.Industry.works(w, PILL) && fert > 0 && children() >= 2) fert = fert * 25 / 100;   // [guess] the pill: enough children
            if (sim.rng.next32() < conceiveP32(fat) * fert / 100) {
                w.preg[p] = GESTATION_DAYS;
                w.pregFlags[p] = 0;
            }
        }
    }

    /** A woman's chance to conceive by age, % of her early twenties' (natural-fertility schedule:
     *  Coale & Trussell 1974 / Henry 1961, relative marital fertility 20-24 = 100; under 20 lowered
     *  for adolescent subfecundity [src~ Ellison 1996]). */
    static int fecundPct(int years) {
        return years < 18 ? 50 : years < 20 ? 75 : years < 30 ? 100 : years < 35 ? 95 : years < 40 ? 85 : 70;
    }

    /** Women sterile by age (%), 20..50 in steps of 5: Trussell & Wilson 1985 (Population Studies 39:269),
     *  from natural-fertility populations. Age at last birth then comes out near 40, as among foragers. */
    static final int[] STERILE_PCT = {3, 6, 10, 16, 31, 69, 100};

    /** The age a woman becomes sterile, from her serial (fixed for life; draws no random number). */
    static int sterileAge(int serial) {
        int u = (int) ((((serial * 0x9E3779B97F4A7C15L) >>> 32) & 0xFFFF) * 100 / 65536);   // 0..99
        if (u < STERILE_PCT[0]) return 20 * u / STERILE_PCT[0];
        for (int k = 1; k < STERILE_PCT.length; k++)
            if (u < STERILE_PCT[k]) return 20 + 5 * (k - 1) + 5 * (u - STERILE_PCT[k - 1]) / (STERILE_PCT[k] - STERILE_PCT[k - 1]);
        return 50;
    }

    /** Hungry women conceive less: full chance above FAT_FERTILE_HI, none at FAT_FERTILE_LO;
     *  and fewer when the store is low (w.fertQ). */
    long conceiveP32(int fat) {
        long c = (CONCEIVE_P32 * (meatbox.household.Hearths.OFF ? w.fertQ : meatbox.household.Hearths.fertQ(w, p))) >>> 16;   // her own hearth's food security
        if (fat >= FAT_FERTILE_HI) return c;
        return c * (fat - FAT_FERTILE_LO) / (FAT_FERTILE_HI - FAT_FERTILE_LO);
    }

    // =====================================================================================
    //  9. DEATH CHECK  (sets w.cause[p] when it returns true)
    // =====================================================================================
    boolean diesToday() {
        if (w.doomed[p]) return true;                           // sudden death; cause already set
        if (Psych.suicide(w, p, years)) { w.cause[p] = (char) SUICIDE.id; return true; }
        if (w.blood[p * BLOOD_N + B_VOL] < VOL_DEATH) {         // bled out
            int b = w.bleeder[p];
            w.cause[p] = (char) (b != 0 ? b : ORGANFAIL.id);
            return true;
        }
        if (!vitalGone()) return false;
        if (w.cause[p] == 0) w.cause[p] = (char) blame();
        return true;
    }

    /** A vital part at zero, or both lungs, or both kidneys. */
    boolean vitalGone() {
        final char[] hp = w.hp;
        final int hb = p * NPARTS;
        for (int k : VITALS) if (hp[hb + k] == 0) return true;
        return (hp[hb + L_LUNG] | hp[hb + R_LUNG]) == 0 || (hp[hb + L_KIDNEY] | hp[hb + R_KIDNEY]) == 0;
    }

    /** Indirect death: blame the cold, sugar, the worst active illness, hunger, old age,
     *  the last serious illness, or else "Organ failure" - first that fits. */
    int blame() {
        if (coldStress * 2 > stress) return HYPOTHERMIA.id;    // mostly the cold
        if (sugarStress * 2 > stress && glu > GLU_COMA) return DKA.id;
        if (hyd < HYD_DAMAGE) return DEHYDRATION.id;           // thirst kills long before hunger
        if (sev >= SERIOUS_SEV) return drv;
        if (fat == 0) return STARVATION.id;
        if (years >= OLD_AGE_YEARS) return OLDAGE.id;
        if (w.recent[p] != 0) return w.recent[p];
        return ORGANFAIL.id;
    }
}
