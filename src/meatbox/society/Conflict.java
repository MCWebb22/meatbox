package meatbox.society;

import meatbox.body.Health;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.CatalogueGbd;
import meatbox.people.Personality;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  CONFLICT  -  quarrels, beatings and killings inside the band; revenge; law.
 * =============================================================================
 *  WHO FIGHTS: each month, everyone who hates someone (a tie of -50 or worse)
 *  may attack them. The chance rises with how deep the hatred is, with their
 *  aggression and impulsiveness today (PSY_AGGRESSION, PSY_IMPULSE from the
 *  psychiatric model: intermittent explosive disorder, mania, psychosis and
 *  drunkenness all show up here), with a custom that praises revenge (C_VIOL),
 *  for young men most [src~ Daly & Wilson 1988: homicide peaks in men 20-30].
 *  Hatred comes from rivalry over a spouse, an affair found out, an earlier
 *  beating, a killed relative (Ties).
 *
 *  THE FIGHT: strength (FN_WORK), sex and age decide who gets hurt. Most fights
 *  are a beating (CatalogueGbd.BEATING); where custom accepts killing or the
 *  hatred is murderous, a knife or spear (STAB), or a gun once there are guns.
 *  Wounds go through the body model: some heal, some fester, some kill.
 *
 *  A KILLING (died()): the victim's close kin and spouse now hate the killer;
 *  where revenge is a duty this starts a feud that can run for generations.
 *  What the band does to a killer depends on its customs and its leader:
 *    - a ranked band with a chief: the chief has the killer put to death, or
 *      takes a payment if the killer is a man of standing
 *    - revenge custom (C_VIOL high): it is left to the victim's family
 *    - otherwise the band talks it over: a blood price paid, or a repeat killer
 *      driven out or killed by common consent [src~ Lee 1979: !Kung killers of
 *      several were executed by the group; Boehm 1999 on egalitarian sanctions]
 */
public final class Conflict {
    private Conflict() {}

    static final int MUSKET = meatbox.tech.Techs.get("musket").id;
    static final int HATE = -50;
    static final int ASSAULT_P = 20;          // [tune] per 10,000 a month at hatred -90, average temper
    static final int RECENT_DAYS = 90;        // a wound counts as the assailant's doing for this long

    /** Daily hook: nothing runs daily yet (quarrels are monthly). */
    static void daily(World w) {}

    /**
     * Monthly: bad ties may turn into fights between adults; violent customs, men, youth, impulsiveness and
     * anger make it likelier. Fights wound and sometimes kill, which starts feuds.
     */
    static void monthly(World w) {
        Rng r = w.socRng;
        int viol = Culture.us(w, Culture.C_VIOL);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.bed[p]) continue;
            int y = years(w.age[p]);
            if (y < 14) continue;
            int base = p * Ties.N;
            for (int k = 0; k < Ties.N; k++) {
                int v = w.tieVal[base + k], q = w.tieWho[base + k];
                if (v > HATE || q == NOBODY || !w.alive[q] || w.serial[q] != w.tieSer[base + k]) continue;
                long chance = (long) ASSAULT_P * (-v - 40) / 50;
                chance = chance * (2500 + w.psy[p * NPSY + PSY_AGGRESSION]) / 2500;
                chance = chance * (5000 + w.psy[p * NPSY + PSY_IMPULSE]) / 5000;
                int cv = Culture.of(w, p, Culture.C_VIOL);
                chance = chance * cv * cv / (128 * 128);
                chance = chance * (w.sex[p] == SEX_M ? 3 : 1) / 2;
                chance = chance * (y < 35 ? 3 : y < 50 ? 2 : 1) / 2;
                if (!Personality.OFF) chance = chance * (300 - Personality.eff(w, p, Personality.AX_T) / 2 - (255 - Personality.eff(w, p, Personality.AX_A)) / 3) / 200;
                chance = chance * (100 - Math.min(80, w.wBonus[meatbox.tech.Structures.W_SAFE])) / 100;   // police
                chance = chance * (100 - meatbox.law.Laws.effect(w, meatbox.law.Laws.PEACE) * 4 / 10) / 100;   // no weapon drawn in the camp
                if (r.below(10000) >= chance) continue;
                assault(w, p, q, v, viol);
                break;
            }
        }
    }

    /** a attacks b. */
    static void assault(World w, int a, int b, int hate, int viol) {
        Rng r = w.socRng;
        Health h = w.health;
        boolean lethal = Culture.of(w, a, Culture.C_VIOL) > 150 && hate < -90
                || w.psy[a * NPSY + PSY_REALITY] > 5000 || hate <= -120;
        int sa = strength(w, a) + r.below(3000), sb = strength(w, b) + r.below(3000);
        int weapon = lethal ? weapon(w) : CatalogueGbd.BEATING.id;
        int victim = sa >= sb ? b : a, other = victim == b ? a : b;
        int sev = 2000 + r.below(6000) + (lethal ? 2000 : 0);
        h.giveAff(victim, weapon, meatbox.illness.Afflictions.SAME, Math.min(10000, sev));
        mark(w, victim, other, -1);
        if (lethal && r.below(4) == 0) { h.giveAff(other, CatalogueGbd.BEATING.id, meatbox.illness.Afflictions.SAME, 1000 + r.below(3000)); mark(w, other, victim, -1); }
        Ties.add(w, b, a, -40);
        Ties.add(w, a, b, -10);
        for (int k = 0; k < w.popHi; k++)     // the victim's close kin take it badly
            if (k != victim && w.alive[k] && (Kin.r(w, k, victim) >= Kin.HALF || Bonds.married(w, k, victim))) Ties.add(w, k, other, -20);
        w.assaults++;
        String how = weapon == CatalogueGbd.BEATING.id ? "beat" : weapon == CatalogueGbd.GUNSHOT.id ? "shot" : "stabbed";
        String text = victim == b ? Society.who(w, a) + " attacked and " + how + " " + Society.who(w, b)
                                  : Society.who(w, a) + " attacked " + Society.who(w, b) + " but came off worst";
        Society.note(w, a, text);
        Society.note(w, b, text);
    }

    /** Knife and spear until guns are known. */
    static int weapon(World w) {
        return ENV[E_FIREARMS] != 0 || w.known[MUSKET] ? CatalogueGbd.GUNSHOT.id : CatalogueGbd.STAB.id;
    }

    /** How hard p hits: work capacity, less for women, children and the old. */
    static int strength(World w, int p) {
        int s = w.func[p * NFN + FN_WORK];
        if (w.sex[p] == SEX_F) s = s * 6 / 10;
        int y = years(w.age[p]);
        if (y < 16) s = s * (y * 6) / 100;
        else if (y > 50) s = s * Math.max(20, 100 - (y - 50) * 3) / 100;
        return s;
    }

    /** Remember who wounded p (killer < 0 or NOBODY = a stranger from band `band`, -2 = us). */
    static void mark(World w, int p, int by, int band) {
        boolean known = by != NOBODY && by >= 0;
        w.assailant[p] = (char) (known ? by : NOBODY);
        w.assailSer[p] = known ? w.serial[by] : 0;
        w.assailDay[p] = w.day;
        w.assailBand[p] = (short) band;
    }

    /** Kill p outright today (execution, sacrifice, massacre): the body is told it dies; the cause is the wound. */
    public static void slay(World w, int p, int by, int band, int causeId) {
        mark(w, p, by, band);
        w.health.giveAff(p, causeId, meatbox.illness.Afflictions.SAME, 10000);
        w.doomed[p] = true;
        w.cause[p] = (char) causeId;
    }

    // =====================================================================================
    //  A DEATH: was it a killing?
    // =====================================================================================
    static boolean violent(int cause) {
        return cause == CatalogueGbd.STAB.id || cause == CatalogueGbd.BEATING.id || cause == CatalogueGbd.GUNSHOT.id
                || cause == meatbox.illness.Catalogue.WOUNDINF.id || cause == meatbox.illness.Catalogue.TETANUS.id;
    }

    /**
     * p died: if it was a recent violent death by one of ours, the killer is known (or not) and the band
     * may punish them or the kin start a feud. Strangers' killings are counted as war dead.
     */
    static void died(World w, int p) {
        if (w.day - w.assailDay[p] > RECENT_DAYS || !violent(w.cause[p])) return;
        if (w.assailBand[p] != -1) {                         // killed by strangers (War counts these)
            w.warDead++;
            return;
        }
        int k = w.assailant[p];
        boolean known = k != NOBODY && w.serial[k] == w.assailSer[p];
        if (!known) return;
        if (w.executed[p]) { w.executed[p] = false; return; }   // an execution is not a murder
        w.homicides++;
        if (w.alive[k]) w.slain[k]++;
        for (int q = 0; q < w.popHi; q++) {
            if (q == p || q == k || !w.alive[q]) continue;
            int r = Kin.r(w, q, p);
            if (r >= Kin.HALF || Bonds.married(w, q, p)) Ties.add(w, q, k, -127);
            else if (r >= Kin.COUSIN || Ties.get(w, q, p) > 40) Ties.add(w, q, k, -60);
        }
        String motive = motive(w, k, p);
        Society.history(w, Society.H_CRIME, k, Society.who(w, k) + " killed " + Society.who(w, p) + motive);
        if (w.alive[k]) justice(w, k, p);
    }

    /** The killer's motive for the log: spouse, kin, feud or jealousy. */
    static String motive(World w, int k, int p) {
        if (Bonds.married(w, k, p)) return ", " + (w.sex[k] == SEX_M ? "his wife" : "her husband");
        String kin = Kin.word(w, k, p);
        if (!kin.isEmpty()) return ", " + (w.sex[k] == SEX_M ? "his " : "her ") + kin;
        if (w.feudOf[p] != 0) return ", in the feud";
        int lover = w.cuckoldBy[k];
        if (lover == w.serial[p]) return ", who had lain with his wife";
        return "";
    }

    /** What the band does to killer k. */
    static void justice(World w, int k, int victim) {
        Rng r = w.socRng;
        int hier = Culture.us(w, Culture.C_HIER), viol = Culture.us(w, Culture.C_VIOL);
        int lead = Status.leader(w);
        int support = 0;                                     // the killer's kin and friends who will stand by him
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q] || q == k) continue;
            int t = Ties.get(w, q, k);
            if (Kin.r(w, q, k) >= Kin.HALF) t += 60;
            if (t > 40) support++;
        }
        String kn = Society.who(w, k);
        if (lead != NOBODY && lead != k && hier > 150) {
            if (w.prestige[k] > w.prestige[victim] + 2000 && support >= 3) {
                w.prestige[k] = (char) Math.max(0, w.prestige[k] - 1500);
                Society.history(w, Society.H_LAW, k, Society.who(w, lead) + " made " + kn + " pay a blood price");
            } else {
                execute(w, k, lead, "on the word of " + Society.who(w, lead));
            }
            return;
        }
        if (w.slain[k] >= 2 && support < 6) {               // a repeat killer: the band acts, whatever the custom
            if (r.below(2) == 0) execute(w, k, NOBODY, "by common consent, after " + (w.sex[k] == SEX_M ? "his " : "her ") + w.slain[k] + " killings");
            else exile(w, k);
            return;
        }
        if (viol > 160 && !(meatbox.law.Laws.made(w, meatbox.law.Laws.WERGILD) && w.lawRng.below(100) < meatbox.law.Laws.effect(w, meatbox.law.Laws.WERGILD))) {   // left to the family: the feud is theirs
            w.feudOf[k] = w.day;
            w.feuds++;
            Society.history(w, Society.H_LAW, k, "the band left " + kn + " to the vengeance of " + Society.who(w, victim) + "'s kin");
            return;
        }
        if (support < 2) { exile(w, k); return; }
        w.prestige[k] = (char) Math.max(0, w.prestige[k] - 1000);
        for (int q = 0; q < w.popHi; q++)                     // the payment softens the victim's kin
            if (w.alive[q] && Kin.r(w, q, victim) >= Kin.HALF) Ties.add(w, q, k, 50);
        Society.history(w, Society.H_LAW, k, kn + "'s family paid a blood price to " + Society.who(w, victim) + "'s kin");
    }

    /** The band puts killer k to death. */
    static void execute(World w, int k, int by, String how) {
        w.executed[k] = true;
        w.executions++;
        slay(w, k, by, -1, CatalogueGbd.STAB.id);
        Society.history(w, Society.H_LAW, k, Society.who(w, k) + " was put to death " + how);
    }

    /** The band drives killer k out; k goes to a partner band if there is one. */
    static void exile(World w, int k) {
        int b = Neighbours.partnerBand(w);
        w.exiles++;
        Society.history(w, Society.H_LAW, k, Society.who(w, k) + " was driven out of the band" + (b >= 0 ? " and went to " + Bands.name(w, b) : " into the wild"));
        w.leavingTo = b;
        if (b >= 0) w.bandPop[b]++;
        w.leave(k);
        w.leavingTo = -1;
    }

    /** Husband h finds out that his wife m's child is lover's. */
    static void cuckold(World w, int h, int m, int lover) {
        Ties.add(w, h, lover, -110);
        Ties.add(w, h, m, -60);
        w.cuckoldBy[h] = w.serial[lover];
        Society.note(w, h, "found out that " + Society.who(w, m) + " had lain with " + Society.who(w, lover));
    }

    /** Whole years in d days. */
    static int years(int d) { return meatbox.core.Config.years(d); }
}
