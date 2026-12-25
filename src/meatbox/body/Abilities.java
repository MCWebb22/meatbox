package meatbox.body;

import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  ABILITIES  -  what the body can do today: the 9 function scores.
 * =============================================================================
 *  compute(p) combines parts, bone regions, joints, muscles, the spinal cord
 *  and the blood into w.func[p*NFN + FN_xxx], 0..10000:
 *      walk, left hand, right hand, sight, hearing, stamina, thinking, speech
 *  and fills the old capability bits (w.cap: EYES, LARM, LLEG...) from them.
 *  workCapacity(p) adds the 9th, FN_WORK, once the mind is known (energy).
 *
 *  A condition that DISABLEs a part or bone region makes it read as 0 today
 *  (h.dis, h.disReg); a condition's fn(...) penalty is taken off the score
 *  (h.fnPen). Both are filled by Health.afflictions earlier the same day.
 *
 *  Hot path: every person, every day. mul(a, b) is a * b / 10000 without a
 *  division; soft(v, floor) maps 0..10000 onto floor..10000 ("hurts, but works").
 *  part(k) and region(r) read today's health of a part or bone region (0 if
 *  disabled today).
 */
public final class Abilities {
    final World w;
    final Health h;
    /** The ability scorer for h's world; one per world, reused for every person. */
    public Abilities(Health h) { this.h = h; this.w = h.w; }

    /** a * b / 10000 without a division: 53687 / 2^29 ~ 1/10000 (error < 0.001%). */
    private static int mul(int a, int b) { return (int) (((long) a * b * 53687L) >>> 29); }
    private static int soft(int v, int floor) { return floor + mul(v, HP_MAX - floor); }   // floor..10000

    // Today's person, loaded once at the top of compute(). A disabled part
    // (h.dis or w.lame bit) or bone region (h.disReg) reads as 0.
    private long off;
    private int rmask, hb, rb;
    private char[] hp, ri;

    /** All 8 body scores for person p, then the capability bits. In order. */
    public void compute(int p, int years, int perf, int pain) {
        load(p);
        // spinal cord: an injury at level L takes everything below it
        final int cord = part(CORD), lvl = w.cordLvl[p];
        final int cordArms = lvl == 0 || lvl > 8 ? soft(cord, 5000) : lvl <= 4 ? cord : soft(cord, (lvl - 4) * 2000);
        final int nerves = soft(part(NERVES), 3000);
        final int brain = part(BRAIN);

        int legL = leg(0, cord, nerves), legR = leg(1, cord, nerves);
        int mob = mobility(legL, legR, pain, years);
        int handL = hand(0, cordArms, nerves, years), handR = hand(1, cordArms, nerves, years);
        int vision = vision(brain), hearing = hearing();
        int stamina = stamina(p, perf);
        int cog = cognition(p, brain, perf, years);
        int speech = speech(brain, years);

        store(p, mob, handL, handR, vision, hearing, stamina, cog, speech);
        capBits(p, cord, legL, legR);
    }

    /** Loads person p's body arrays and disabled-part masks into the fields the scoring helpers read. */
    private void load(int p) {
        off = h.dis | w.lame[p];
        rmask = h.disReg;
        hp = w.hp;
        ri = w.regInt;
        hb = p * NPARTS;
        rb = p * Bones.NREG;
    }

    /** One leg (side 0 = left, 1 = right): bones x muscle x joints x cord x nerves. */
    private int leg(int s, int cord, int nerves) {
        int bone = Math.min(Math.min(region(Bones.L_THIGH + s), region(Bones.L_SHIN + s)), soft(region(Bones.L_FOOT + s), 3000));
        int muscle = soft(part(L_LEG_M + s), 2000);
        int joint = Math.min(Math.min(part(L_HIP + s), part(L_KNEE + s)), soft(part(L_ANKLE + s), 4000));
        return mul(mul(mul(mul(bone, muscle), soft(joint, 2500)), cord), nerves);   // worn joints hurt but still work
    }

    /** Walking: two good legs average, one good leg hobbles at a quarter; times trunk and pain. */
    private int mobility(int legL, int legR, int pain, int years) {
        int trunk = Math.min(region(Bones.PELVIS), Math.min(soft(region(Bones.LUMBAR), 2000), soft(part(SPINE_J), 4000)));
        int mob = legL >= 2500 && legR >= 2500 ? (legL + legR) >> 1 : Math.max(legL, legR) >> 2;
        mob = mul(mul(mob, trunk), HP_MAX - Math.min(7000, pain * 2 / 3));
        if (years < 1) return 0;
        return years < 2 ? mob / 3 : mob;
    }

    /** One hand (side 0 = left): arm bones x hand bones x muscle x joints x cord x nerves. */
    private int hand(int s, int cordArms, int nerves, int years) {
        int bone = Math.min(Math.min(region(Bones.L_UPARM + s), region(Bones.L_FOREARM + s)), soft(region(Bones.L_GIRDLE + s), 3000));
        bone = mul(bone, soft(region(Bones.L_HAND + s), 1000));
        int muscle = soft(part(L_ARM_M + s), 2000);
        int joint = soft(Math.min(Math.min(part(L_SHOULDER + s), part(L_ELBOW + s)), part(L_WRIST + s)), 2500);
        int hand = mul(mul(mul(mul(bone, muscle), joint), cordArms), nerves);
        return years < 3 ? hand * (years + 1) / 4 : hand;
    }

    /** The better eye, plus a quarter of the other; times the brain. */
    private int vision(int brain) {
        int eL = part(L_EYE), eR = part(R_EYE);
        return mul(Math.min(HP_MAX, Math.max(eL, eR) + (Math.min(eL, eR) >> 2)), soft(brain, 5000));
    }

    /** The better ear, plus a quarter of the other; both need the ossicles. */
    private int hearing() {
        int oss = region(Bones.OSSICLES);
        int earL = mul(part(L_EAR), oss), earR = mul(part(R_EAR), oss);
        return Math.min(HP_MAX, Math.max(earL, earR) + (Math.min(earL, earR) >> 2));
    }

    /** Tissue oxygen x muscle (raw health, even if disabled today); fever cuts it. */
    private int stamina(int p, int perf) {
        int musc = (hp[hb + L_LEG_M] + hp[hb + R_LEG_M] + hp[hb + L_ARM_M] + hp[hb + R_ARM_M] + 2 * hp[hb + CORE_M]) / 6;
        int stamina = mul(perf, soft(musc, 2000));
        int temp = w.blood[p * BLOOD_N + B_TEMP];
        if (temp > 3800) stamina = mul(stamina, Math.max(2000, HP_MAX - (temp - 3800) * 40));
        return stamina;
    }

    /** Thinking: brain, cut by low oxygen, low sugar, toxins; children still developing. */
    private int cognition(int p, int brain, int perf, int years) {
        int cog = brain;
        if (perf < 7000) cog = mul(cog, soft(perf * 10 / 7, 3000));
        int glu = w.blood2[p * BLOOD2_N + B2_GLU];
        if (glu < 300) cog = mul(cog, soft(glu * 10000 / 300, 2000));
        int waste = w.blood[p * BLOOD_N + B_WASTE];
        if (waste > UREMIA_T) cog = mul(cog, Math.max(2000, HP_MAX - (waste - UREMIA_T)));
        if (years < 18) cog = mul(cog, 3000 + years * 7000 / 18);      // still developing
        return cog;
    }

    /** Speech: brain x (airway, mouth) x face bones; none before age 2. */
    private int speech(int brain, int years) {
        int speech = Math.min(HP_MAX, mul(soft(brain, 0), Math.min(part(AIRWAY) * 2, soft(part(MOUTH), 5000))));
        speech = mul(speech, soft(region(Bones.FACE), 5000));
        return years < 2 ? speech * years / 2 : speech;
    }

    /** Write the 8 scores, each minus today's condition penalty (h.fnPen), into w.func. */
    private void store(int p, int mob, int handL, int handR, int vision, int hearing, int stamina, int cog, int speech) {
        final char[] fn = w.func;
        final int[] pen = h.fnPen;
        final int fb = p * NFN;
        fn[fb + FN_MOBILITY]  = (char) clampHp(mob - pen[FN_MOBILITY]);
        fn[fb + FN_MANIP_L]   = (char) clampHp(handL - pen[FN_MANIP_L]);
        fn[fb + FN_MANIP_R]   = (char) clampHp(handR - pen[FN_MANIP_R]);
        fn[fb + FN_VISION]    = (char) clampHp(vision - pen[FN_VISION]);
        fn[fb + FN_HEARING]   = (char) clampHp(hearing - pen[FN_HEARING]);
        fn[fb + FN_STAMINA]   = (char) clampHp(stamina - pen[FN_STAMINA]);
        fn[fb + FN_COGNITION] = (char) clampHp(cog - pen[FN_COGNITION]);
        fn[fb + FN_SPEECH]    = (char) clampHp(speech - pen[FN_SPEECH]);
    }

    /** The old capability bits (w.cap) that v0.1 behaviour code reads, from the scores just stored. */
    private void capBits(int p, int cord, int legL, int legR) {
        final int fb = p * NFN;
        int vVis = w.func[fb + FN_VISION], vL = w.func[fb + FN_MANIP_L], vR = w.func[fb + FN_MANIP_R], vMob = w.func[fb + FN_MOBILITY];
        int c = 0;
        if (vVis >= USABLE_HP) c |= 1 << EYES;
        if (cord >= USABLE_HP) c |= 1 << SPINE;
        if (vL >= USABLE_HP) c |= 1 << LARM;
        if (vR >= USABLE_HP) c |= 1 << RARM;
        if (vMob >= USABLE_HP) c |= (1 << LLEG) | (1 << RLEG);
        else if (vMob >= 600) c |= 1 << (legL >= legR ? LLEG : RLEG);   // hobbling on one leg
        w.cap[p] = (char) c;
    }

    /** Health of body part k today (0..10000), or 0 if a condition has disabled it. */
    private int part(int k) { return ((off >>> k) & 1) != 0 ? 0 : hp[hb + k]; }
    /** Integrity of bone region r today (0..10000), or 0 if a condition has disabled it. */
    private int region(int r) { return ((rmask >>> r) & 1) != 0 ? 0 : ri[rb + r]; }
    /** Clamps v to 0..HP_MAX. */
    private static int clampHp(int v) { return v < 0 ? 0 : v > HP_MAX ? HP_MAX : v; }

    /** Work capacity once the mind is known: body x energy. */
    public void workCapacity(int p) {
        final int fb = p * NFN;
        int hands = Math.max(w.func[fb + FN_MANIP_L], w.func[fb + FN_MANIP_R]);
        int body = Math.min(w.func[fb + FN_STAMINA], Math.min(hands, Math.max(w.func[fb + FN_MOBILITY], 3000)));
        int energy = Math.max(0, w.psy[p * NPSY + PSY_ENERGY]);
        int pain = w.blood[p * BLOOD_N + B_PAIN];
        int v = mul(mul(body, Math.min(HP_MAX, energy * 5 / 4)), HP_MAX - pain / 2);
        if (w.bed[p]) v = 0;
        w.func[fb + FN_WORK] = (char) Math.max(0, Math.min(HP_MAX, v));
    }
}
