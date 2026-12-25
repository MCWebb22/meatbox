package meatbox.society;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.household.Hearths;
import meatbox.people.Personality;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  REPUTE  -  a good or bad name: gossip, and how a band keeps people in line.
 * =============================================================================
 *  Prestige (Status) is how much people look up to you. Repute (w.repute,
 *  -10000 .. +10000) is whether they trust you: do you share, do you work, do you
 *  keep your hands off others' food, do you try to boss them about.
 *  [src~ Boehm 1999 "Hierarchy in the Forest": egalitarian bands hold down
 *  would-be dominants and free riders by criticism, ridicule, shunning, expulsion
 *  and, at the last, killing; Wiessner 2005, 2014: !Kung criticism and talk;
 *  Dunbar 1996: gossip as the band's way of knowing who is who.]
 *
 *  DEEDS (deed()): sharing meat and giving food to those who ask raise it;
 *  refusing kin while holding plenty, theft, shirking and bossing lower it. A
 *  public deed (a theft found out, a kill shared) is known at once; a private one
 *  goes into w.deeds and spreads by GOSSIP each month: in a small band everyone
 *  hears in a month; in a big one a smaller share does [tune: 150 / people].
 *  A name fades back toward nothing over a couple of years.
 *
 *  SHIRKERS: a healthy adult (18-55, not nursing) who worked fewer than SHIRK_DAYS
 *  of the month while the band is not in plenty (Mind counts w.workDays).
 *  WOULD-BE BOSSES: a man of high standing with an aggressive or assertive streak,
 *  in a band whose custom is that everyone is equal (C_HIER low), sometimes tries
 *  to give orders or take more. Where rank is custom this is just what chiefs do.
 *
 *  SANCTIONS (monthly, escalating) [src~ Boehm 1999 ch. 3]:
 *    repute <= -2500   criticised and mocked: prestige falls; they work harder
 *                      for a while (Mind.foodUrge reads w.sanction)
 *    repute <= -5000   after 3 months of criticism, shunned: little of the meat
 *                      or the pot reaches their hearth, nobody gives when they ask
 *    repute <= -8000   after 6 months shunned, driven out, unless enough kin and
 *                      friends stand by them; a would-be boss who has killed is
 *                      put to death by common consent where everyone is equal
 *    A leader whose name sinks below -4000 in an equal band is no longer
 *    listened to: the band follows someone else.
 *  A name back above -1500 lifts the sanction.
 *
 *  GIFT PARTNERS [src~ Wiessner 1982, 2002: !Kung hxaro, gift partners spread
 *  across bands, called on in bad years]: each adult keeps one partner in the band
 *  (a friend who is not close kin) and one in a neighbouring band (where they came
 *  from, or a band we trade with). Small gifts each month keep the tie warm; in a
 *  hungry time Hearths asks the partner first.
 *
 *  Random numbers: w.hhRng.
 */
public final class Repute {
    private Repute() {}

    public static final int S_NONE = 0, S_CRITICISED = 1, S_SHUNNED = 2;
    public static final int K_NONE = 0, K_STINGY = 1, K_SHIRK = 2, K_THEFT = 3, K_BOSSY = 4;
    public static final String[] K_NAME = {"", "stinginess", "laziness", "theft", "bossing others"};

    static final int MAX = 10000;
    static final int SHIRK_DAYS = 6;          // [tune] days of work in a month below which a fit adult is a shirker
    static final int CRITICISE = -2500, SHUN = -5000, EXPEL = -8000, LIFT = -1500, DEPOSE = -4000;

    /** p did something the band will judge: d added now (public) or after gossip (hidden). */
    public static void deed(World w, int p, int d, boolean hidden) {
        if (Hearths.OFF || p == NOBODY || !w.alive[p]) return;
        if (hidden) w.deeds[p] += d;
        else w.repute[p] = (short) Math.max(-MAX, Math.min(MAX, w.repute[p] + d));
        if (d < 0 && w.badFor[p] == K_NONE) w.badFor[p] = K_STINGY;
    }

    /** What the band holds against p now. */
    public static void blame(World w, int p, int kind) { w.badFor[p] = (byte) kind; }

    /** % of a fair share of meat or the pot keeper k's hearth gets: shunned 20, criticised 70, a good name up to 115. */
    public static int shareFactor(World w, int k) {
        int s = Bonds.spouseOf(w, k);
        int worst = w.sanction[k], rep = w.repute[k];
        if (s != NOBODY) { worst = Math.max(worst, w.sanction[s]); rep = Math.min(rep, w.repute[s]); }
        if (worst == S_SHUNNED) return 20;
        if (worst == S_CRITICISED) return 70;
        if (rep > 3000) return 100 + Math.min(15, (rep - 3000) / 400);
        if (rep < -1500) return 85;
        return 100;
    }

    /** A thief p was caught taking kcal from victim's hearth: where a chief rules he fines them. */
    public static void punishThief(World w, int p, int victim, long kcal) {
        int hier = Culture.us(w, Culture.C_HIER), lead = Status.leader(w);
        if (lead != NOBODY && lead != p && hier > 150) {
            int k = w.hearth[p];
            long fine = Math.min(w.larder[k], kcal);
            if (fine > 0) {
                w.larder[k] -= fine;
                w.larder[victim] += fine;
                w.fines++;
            }
            w.prestige[p] = (char) Math.max(0, w.prestige[p] - 800);
            if (w.caught[p] >= 4 && w.hhRng.below(2) == 0) {
                Society.history(w, Society.H_LAW, p, Society.who(w, lead) + " drove out " + Society.who(w, p) + " for stealing again and again");
                w.expelled++;
                Conflict.exile(w, p);
            }
        }
    }

    // =====================================================================================
    //  MONTHLY (Society.day)
    // =====================================================================================
    public static void monthly(World w) {
        if (Hearths.OFF) return;
        gossip(w);
        shirkers(w);
        bosses(w);
        sanctions(w);
        partners(w);
        for (int p = 0; p < w.popHi; p++) w.workDays[p] = 0;
    }

    /** Monthly: what people did gets about (more of it in a small band), and old reputations fade. */
    static void gossip(World w) {
        int pct = Math.max(25, Math.min(100, 150 * 100 / Math.max(1, w.popCount)));
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            int heard = w.deeds[p] * pct / 100;
            w.deeds[p] -= heard;
            int v = w.repute[p] + heard;
            v -= v / 24;                                       // forgotten over a couple of years
            w.repute[p] = (short) Math.max(-MAX, Math.min(MAX, v));
            if (w.repute[p] >= 0 && w.sanction[p] == S_NONE) w.badFor[p] = K_NONE;
        }
    }

    /** When food is short, those who eat from the pot without working lose repute (less in sharing bands). */
    static void shirkers(World w) {
        if (meatbox.mind.Mind.OFF) return;                     // no mind: nobody counts work days
        long days = Hearths.pot(w) + w.larderSum;
        if (days / Math.max(1, (long) w.popCount * RATION) > STORE_DAYS) return;   // plenty: nobody minds
        int share = Culture.us(w, Culture.C_SHARE);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.station[p] != Society.ST_FREE) continue;
            int y = years(w.age[p]);
            if (y < 18 || y > 55 || w.preg[p] != 0 || w.bed[p]) continue;
            if (w.func[p * NFN + FN_WORK] < 7000 || w.blood[p * BLOOD_N + B_PAIN] >= PAIN_WORK) continue;
            int wd = w.workDays[p];
            if (wd >= SHIRK_DAYS) continue;
            w.shirkers++;
            deed(w, p, -(SHIRK_DAYS - wd) * (60 + share / 4), true);   // free riders matter most where food is shared
            if (w.badFor[p] == K_NONE || w.badFor[p] == K_STINGY) blame(w, p, K_SHIRK);
        }
    }

    /**
     * Would-be bosses: high-prestige men who order others about; in an egalitarian band they are mocked and lose
     * repute, in a hierarchical one it works.
     */
    static void bosses(World w) {
        int hier = Culture.us(w, Culture.C_HIER);
        Rng r = w.hhRng;
        int lead = Status.leader(w);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.sex[p] != SEX_M || w.station[p] != Society.ST_FREE || w.age[p] < 20 * 365) continue;
            if (w.prestige[p] < 4000 && p != lead) continue;
            int drive = w.psy[p * NPSY + PSY_AGGRESSION] / 40;                       // 0..250
            if (!Personality.OFF && Personality.assertive(w, p)) drive += 60;
            if (!Personality.OFF && Personality.high(w, p, Personality.AX_T)) drive += 30;
            if (p == lead) drive += 40;
            if (r.below(1000) >= drive / 4) continue;                                // a few % a month for the pushy
            if (w.bossy[p] < 30000) w.bossy[p]++;
            if (hier >= 140) {                                                       // where rank is custom it works
                w.prestige[p] = (char) Math.min(HP_MAX, w.prestige[p] + 100);
                continue;
            }
            deed(w, p, -(140 - hier) * 8, true);                                     // [src~ Boehm 1999] "he thinks he is a big man"
            blame(w, p, K_BOSSY);
        }
        if (lead != NOBODY && hier < 140 && w.repute[lead] < DEPOSE && w.badFor[lead] == K_BOSSY) {
            Society.history(w, Society.H_LEADER, lead, "the band stopped listening to " + Society.who(w, lead) + ", who had tried to give orders");
            w.bossesStopped++;
            w.prestige[lead] = (char) Math.max(0, w.prestige[lead] - 2500);
            w.lastLeaderSer = 0;                                                     // no heir: they choose again
            w.leader = NOBODY;
        }
    }

    /** Sanctions for bad reputations, from mockery to shunning to expulsion; lifted when repute recovers. */
    static void sanctions(World w) {
        Rng r = w.hhRng;
        int hier = Culture.us(w, Culture.C_HIER);
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 14 * 365) continue;
            int rep = w.repute[p], s = w.sanction[p];
            int months = (w.day - w.sanctionDay[p]) / 30;
            if (s != S_NONE && rep > LIFT) {
                w.sanction[p] = S_NONE;
                Society.note(w, p, "was no longer talked about for " + K_NAME[Math.max(1, w.badFor[p])]);
                continue;
            }
            if (s == S_NONE && rep <= CRITICISE) {
                w.sanction[p] = S_CRITICISED; w.sanctionDay[p] = w.day; w.criticised++;
                w.prestige[p] = (char) Math.max(0, w.prestige[p] - 600);
                w.psy[p * NPSY + PSY_MOOD] = (short) Math.max(-10000, w.psy[p * NPSY + PSY_MOOD] - 1500);
                Society.note(w, p, "was mocked and criticised for " + K_NAME[Math.max(1, w.badFor[p])]);
                continue;
            }
            if (s == S_CRITICISED && rep <= SHUN && months >= 3) {
                w.sanction[p] = S_SHUNNED; w.sanctionDay[p] = w.day; w.shunned++;
                w.prestige[p] = (char) Math.max(0, w.prestige[p] - 1500);
                for (int i = 0; i < 6; i++) {                                        // people turn their backs
                    int q = r.below(Math.max(1, w.popHi));
                    if (q != p && w.alive[q] && w.age[q] >= 14 * 365) Ties.add(w, q, p, -15);
                }
                Society.history(w, Society.H_LAW, p, Society.who(w, p) + " was shunned by the band for " + K_NAME[Math.max(1, w.badFor[p])]);
                continue;
            }
            if (s == S_SHUNNED && rep <= EXPEL && months >= 6) {
                int support = 0;
                for (int q = 0; q < w.popHi; q++) {
                    if (!w.alive[q] || q == p || w.age[q] < 15 * 365) continue;
                    int t = Ties.get(w, q, p);
                    if (Hearths.closeness(w, q, p) >= 250) t += 60;
                    if (t > 60) support++;
                }
                if (support >= 4) continue;                                          // their kin stand by them
                if (w.badFor[p] == K_BOSSY && w.slain[p] > 0 && hier < 128) {
                    w.bossesStopped++;
                    Conflict.execute(w, p, NOBODY, "by common consent: a killer who would rule the band");
                } else {
                    w.expelled++;
                    Conflict.exile(w, p);
                }
            }
        }
    }

    /** Gift partners: adults keep (or find) someone to swap gifts with, which builds ties on both sides. */
    static void partners(World w) {
        Rng r = w.hhRng;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 16 * 365 || w.station[p] != Society.ST_FREE) continue;
            int g = w.giftP[p];
            boolean has = g != NOBODY && w.alive[g] && w.serial[g] == w.giftSer[p];
            if (has) {
                Ties.add(w, p, g, 2);                                                // beads, arrows, a skin bag
            } else if (r.below(8) == 0) {
                int best = NOBODY, bv = 29;
                int base = p * Ties.N;
                for (int t = 0; t < Ties.N; t++) {
                    int x = w.tieWho[base + t], v = w.tieVal[base + t];
                    if (x == NOBODY || v <= bv || !w.alive[x] || w.serial[x] != w.tieSer[base + t]) continue;
                    if (w.hearth[x] == w.hearth[p] || Hearths.closeness(w, p, x) - v * 2 >= 250 || Bonds.married(w, p, x)) continue;
                    best = x; bv = v;
                }
                if (best != NOBODY) {
                    w.giftP[p] = (char) best; w.giftSer[p] = w.serial[best];
                    int bg = w.giftP[best];
                    if (bg == NOBODY || !w.alive[bg] || w.serial[bg] != w.giftSer[best]) { w.giftP[best] = (char) p; w.giftSer[best] = w.serial[p]; }
                }
            }
            int b = w.giftBand[p];
            if (b >= 0 && (b >= w.nBands || !w.bandAlive[b])) { w.giftBand[p] = -1; b = -1; }
            if (b < 0) {
                if (w.origin[p] > 0 && w.bandAlive[w.origin[p] - 1]) w.giftBand[p] = (short) (w.origin[p] - 1);
                else if (r.below(20) == 0 && w.nBands > 0) {
                    int c = r.below(w.nBands);
                    if (w.bandAlive[c] && w.usAtt[c] > 0 && Bands.distKm(w, c, -1) <= 80) w.giftBand[p] = (short) c;
                }
            }
        }
    }

    /** Whole years in d days. */
    static int years(int d) { return meatbox.core.Config.years(d); }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    public static String report(World w) {
        int good = 0, bad = 0, crit = 0, shun = 0, partners = 0, bandP = 0, adults = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.age[p] < 16 * 365) continue;
            adults++;
            if (w.repute[p] > 2000) good++;
            if (w.repute[p] < -2000) bad++;
            if (w.sanction[p] == S_CRITICISED) crit++;
            if (w.sanction[p] == S_SHUNNED) shun++;
            int g = w.giftP[p];
            if (g != NOBODY && w.alive[g] && w.serial[g] == w.giftSer[p]) partners++;
            if (w.giftBand[p] >= 0) bandP++;
        }
        return String.format("thefts: %d (%d caught, %d fined by the chief), %dk person-days of food taken and kept%n", w.thefts, w.theftsCaught, w.fines, w.stolenKcal / RATION / 1000)
             + String.format("repute: of %d adults now %d well spoken of, %d badly; %d criticised, %d shunned. In the run: %d shirker-months, %d times criticised, %d shunned, %d driven out, %d would-be bosses stopped%n",
                adults, good, bad, crit, shun, w.shirkers, w.criticised, w.shunned, w.expelled, w.bossesStopped)
             + String.format("gift partners: %d adults have one in the band, %d in another band%n", partners, bandP);
    }

    /** One person's household and name, for the browser. */
    public static String person(World w, int p) {
        if (Hearths.OFF || !w.alive[p]) return "";
        int k = w.hearth[p];
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("household: %s (%d people), %d days of food in the larder",
                k == p ? "keeps their own hearth" : "eats at " + Society.who(w, k) + "'s hearth", w.hhSize[k], Hearths.days(w, p)));
        if (w.land[p] > 0) sb.append(String.format("; owns %.1f ha of field", w.land[p] / 100.0));
        if (w.herdSh[p] >= 1000) sb.append(String.format("; owns %d head of stock", w.herdSh[p] / 1000));
        sb.append(String.format("; %s third by wealth%n", w.tier[p] == 0 ? "poorest" : w.tier[p] == 1 ? "middle" : "richest"));
        String name = w.repute[p] > 4000 ? "known as open-handed" : w.repute[p] > 1500 ? "well spoken of"
                : w.repute[p] < -5000 ? "known as a cheat" : w.repute[p] < -1500 ? "badly spoken of" : "nothing much said of them";
        sb.append("name: ").append(name);
        if (w.sanction[p] != S_NONE) sb.append(w.sanction[p] == S_SHUNNED ? ", shunned" : ", criticised").append(" for ").append(K_NAME[Math.max(1, w.badFor[p])]);
        if (w.caught[p] > 0) sb.append(", caught stealing ").append(w.caught[p]).append(w.caught[p] == 1 ? " time" : " times");
        int g = w.giftP[p];
        if (g != NOBODY && w.alive[g] && w.serial[g] == w.giftSer[p]) sb.append("; gift partner ").append(Society.who(w, g));
        if (w.giftBand[p] >= 0) sb.append("; a gift partner in ").append(Bands.name(w, w.giftBand[p]));
        return sb.append('\n').toString();
    }
}
