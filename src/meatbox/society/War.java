package meatbox.society;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.CatalogueGbd;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  WAR  -  how groups feel about each other, raids, wars, captives, massacres,
 *          conquest and tribute, rebellion, and the destruction of peoples.
 * =============================================================================
 *  Groups are us (g = -1) and each living band. Nothing is decided in advance:
 *
 *  FEELING (monthly): each group's feeling toward each other group in reach
 *  drifts toward what their situation says, over a couple of years:
 *    + same people, a common origin, the same faith
 *    - how foreign they look and behave, weighted by suspicion of strangers (C_XENO)
 *    - faiths that call each other false (Faith.hostility), weighted by piety
 *    - competing for the same land when food is short
 *    - paying tribute to them
 *  Events jump it at once: marriages and trade up (Neighbours); every raid,
 *  killing and captive down, by a lot. Grudges heal slowly.
 *
 *  RAIDS: a group that hates another, where custom praises violence, is hungry,
 *  and thinks itself strong enough, sends its young men at dawn. Most raids
 *  kill a few [src~ Keeley 1996; Gat 2006; Glowacki & Wrangham 2015 (Nyangatom)].
 *  If the raiders overwhelm the camp, what happens to the women, children and
 *  old depends on the raiders' customs and hatred: spared, carried off as
 *  captives (wives, adopted children or, in ranked farming societies, slaves),
 *  or killed. Trophies are taken where custom allows. Food and herds are looted.
 *
 *  WAR: repeated raids or deep hatred become open war: raids every few months
 *  and, between ranked societies that can field armies, pitched battles. War
 *  ends in exhaustion (too many dead), in submission (the weaker pays tribute:
 *  a realm is born, see Polity), or, where the stronger side hates the weaker,
 *  has no mercy in its customs and wants the land, in the destruction of the
 *  weaker people [src~ Chirot & McCauley 2006 on the motives for mass killing].
 *
 *  OUR PEOPLE take part in person: our raiders and defenders are real people,
 *  their wounds go through the body model (stab, beating, gunshot), and our
 *  dead, captives and the people we carry off are individuals with names.
 */
public final class War {
    private War() {}

    static final int RAID_P = 100;               // [tune] per 10,000 a month at full hatred, custom and hunger
    static final int WAR_RAIDS = 2;              // raids within 2 years that make it a war
    static final int EXHAUST_PCT = 20;           // [tune] a year's war dead as % of warriors that ends a war
    static final int SUBMIT_RATIO = 3;           // the stronger side must be this many times stronger to take tribute
    static final int TRIBUTE_PCT = 8;            // [src~] share of a tributary's food
    static final int ATT_DRIFT = 24;             // months for feelings to move most of the way

    // =====================================================================================
    //  GROUP HELPERS (g = -1 is us)
    // =====================================================================================
    static boolean alive(World w, int g) { return g < 0 ? w.popCount > 0 : w.bandAlive[g]; }
    /** People in group g (-1 = us, else band g). */
    static int pop(World w, int g) { return g < 0 ? w.popCount : w.bandPop[g]; }
    /** Group g's name in a sentence ("us" for our band). */
    static String name(World w, int g) { return g < 0 ? "us" : Bands.name(w, g); }
    /** Group g's name at the start of a sentence ("we" for our band). */
    static String Name(World w, int g) { return g < 0 ? "we" : Bands.name(w, g); }
    /** Group g's faith (for us, the majority faith). */
    static int faith(World w, int g) { return g < 0 ? Math.max(0, w.faithMajor) : w.bandFaith[g]; }

    /** How g feels about h. */
    public static int att(World w, int g, int h) {
        if (g < 0) return w.usAtt[h];
        if (h < 0) return w.bandAtt[g];
        return w.bandRel[g * MAX_BANDS + h];
    }
    /** Sets how g feels about h, -10000..10000. */
    static void setAtt(World w, int g, int h, int v) {
        v = Math.max(-10000, Math.min(10000, v));
        if (g < 0) w.usAtt[h] = (short) v;
        else if (h < 0) w.bandAtt[g] = (short) v;
        else w.bandRel[g * MAX_BANDS + h] = (short) v;
    }
    /** A wrong done to g by h: feeling drops now, and a grudge stays that fades over decades. */
    static void hurtAtt(World w, int g, int h, int d) {
        setAtt(w, g, h, att(w, g, h) - d);
        int i = (g + 1) * (MAX_BANDS + 1) + (h + 1);
        w.grief[i] = Math.min(20000, w.grief[i] + d);
    }
    /** Group g's grudge against h for past killings (fades over decades). */
    static int grief(World w, int g, int h) { return w.grief[(g + 1) * (MAX_BANDS + 1) + (h + 1)]; }

    /** The day war between g and h began, 0 if at peace. */
    static int warDay(World w, int g, int h) {
        if (g < 0) return w.bandWarSince[h];
        if (h < 0) return w.bandWarSince[g];
        return w.bandWarB[Math.min(g, h) * MAX_BANDS + Math.max(g, h)];
    }
    /** Starts (day > 0) or ends (0) war between g and h. */
    static void setWar(World w, int g, int h, int day) {
        if (g < 0) w.bandWarSince[h] = day;
        else if (h < 0) w.bandWarSince[g] = day;
        else w.bandWarB[Math.min(g, h) * MAX_BANDS + Math.max(g, h)] = day;
    }

    /** Does g pay tribute to h? */
    static boolean tributary(World w, int g, int h) {
        if (g < 0) return w.usOver == h && h >= 0;
        int o = w.bandOver[g];
        return h < 0 ? o == -2 : o == h;
    }

    /** Fighters g can put in the field. */
    static int fighters(World w, int g) {
        if (g >= 0) return Bands.warriors(w, g);
        int n = 0;
        for (int p = 0; p < w.popHi; p++) if (canFight(w, p)) n++;
        return n;
    }
    /** Can p fight: a free, healthy man of 15 to 50, up and able to work. */
    static boolean canFight(World w, int p) {
        if (!w.alive[p] || w.bed[p] || w.station[p] != Society.ST_FREE) return false;
        int y = years(w.age[p]);
        if (y < 15 || y > 50) return false;
        if (w.sex[p] != SEX_M) return false;
        return w.func[p * NFN + FN_WORK] > 5000;
    }

    /** % a fighter of g is worth against one with stone weapons (Techs.FX_ARMS): bronze, guns, tanks. */
    static int arms(World w, int g) {
        if (g < 0) return Math.max(100, w.fx[meatbox.tech.Techs.FX_ARMS]);
        int best = 100;
        for (meatbox.tech.Techs.Tech t : meatbox.tech.Techs.ALL)
            if (t.fx[meatbox.tech.Techs.FX_ARMS] > best && w.bandKnow[g * meatbox.tech.Techs.N + t.id]) best = t.fx[meatbox.tech.Techs.FX_ARMS];
        return best;
    }
    static final int DETERRENT = 2000;               // arms at which nobody dares attack (nuclear weapons)

    /** Strength in the field: fighters, plus tributaries' levies, times organisation (hierarchy) and arms. */
    static int strength(World w, int g) {
        int s = fighters(w, g) * 100;
        for (int c = 0; c < w.nBands; c++) {
            if (!w.bandAlive[c] || c == g) continue;
            int over = w.bandOver[c];
            if ((g < 0 && over == -2) || (g >= 0 && over == g)) s += Bands.warriors(w, c) * 40;
        }
        return (int) Math.min(Integer.MAX_VALUE, (long) s * (80 + Culture.group(w, g, Culture.C_HIER) / 4) / 100 * arms(w, g) / 100);
    }

    // =====================================================================================
    //  MONTHLY
    // =====================================================================================
    static void monthly(World w) {
        int reach = Bands.reachKm(w);
        for (int g = -1; g < w.nBands; g++) {
            if (!alive(w, g)) continue;
            for (int h = -1; h < w.nBands; h++) {
                if (h == g || !alive(w, h)) continue;
                if (Bands.distKm(w, g, h) > reach) continue;
                feel(w, g, h);
            }
        }
        tribute(w);
        incidents(w);
        for (int g = -1; g < w.nBands; g++) {
            if (!alive(w, g)) continue;
            for (int h = -1; h < w.nBands; h++) {
                if (h == g || !alive(w, h) || !alive(w, g)) continue;
                if (Bands.distKm(w, g, h) > Bands.strikeKm(w)) continue;
                maybeRaid(w, g, h);
            }
        }
    }

    /**
     * Incidents: where groups crowd each other, people meet in the bush over game, water, a
     * stolen wife or a trespass, and now and then someone is killed. Most wars start this way
     * [src~ Keeley 1996; Fry 2006: many forager killings are personal disputes that escalate].
     */
    static void incidents(World w) {
        Rng r = w.socRng;
        for (int g = -1; g < w.nBands; g++) {
            if (!alive(w, g)) continue;
            for (int h = g + 1; h < w.nBands; h++) {
                if (!alive(w, h)) continue;
                int d = Bands.distKm(w, g, h);
                if (d > 40) continue;
                int crowd = (40 - d) * (pop(w, g) + pop(w, h)) / 100;      // more people closer: more meetings
                int odds = crowd * (Culture.group(w, g, Culture.C_VIOL) + Culture.group(w, h, Culture.C_VIOL)) / 256;
                if (r.below(30000) >= odds) continue;
                int killer = r.below(2) == 0 ? g : h, victim = killer == g ? h : g;
                if (victim < 0) {
                    int p = anyMan(w, r);
                    if (p == NOBODY) continue;
                    Conflict.slay(w, p, NOBODY, killer, Conflict.weapon(w));
                    Society.history(w, Society.H_CRIME, p, Society.who(w, p) + " was killed by men of " + name(w, killer) + " while out hunting");
                } else {
                    if (w.bandPop[victim] > 0) w.bandPop[victim]--;
                    Society.history(w, Society.H_CRIME, -1, (killer < 0 ? "one of our men" : "a man of " + name(w, killer)) + " killed a man of "
                            + name(w, victim) + " in a quarrel over " + (r.below(3) == 0 ? "a woman" : r.below(2) == 0 ? "game" : "water"));
                }
                hurtAtt(w, victim, killer, 2500);
                hurtAtt(w, killer, victim, 500);
                w.incidents++;
            }
        }
    }

    /** A random man of ours fit to fight (up to 40 tries), or NOBODY. */
    static int anyMan(World w, Rng r) {
        for (int k = 0; k < 40; k++) {
            int p = r.below(Math.max(1, w.popHi));
            if (canFight(w, p)) return p;
        }
        return NOBODY;
    }

    /** Drift g's feeling toward h toward what the situation says. */
    static void feel(World w, int g, int h) {
        int target = 1000;
        int eg = g < 0 ? w.usEth : w.bandEth[g], eh = h < 0 ? w.usEth : w.bandEth[h];
        if (eg == eh) target += 2000;
        int xeno = Culture.group(w, g, Culture.C_XENO);
        int foreign = Culture.distance(w, g, h) * 30 + Bridge.groupLookDistance(w, g, h) / 3
                + meatbox.lang.Talk.foreign(w, g, h);              // a tongue we cannot follow
        target -= foreign * xeno / 255;
        int fh = Faith.hostility(w, faith(w, g), faith(w, h));
        target -= fh * (g < 0 ? 60 : 50) / 100;
        int food = g < 0 ? w.foodQ * 100 / 65536 : w.bandFoodQ[g];
        int dist = Bands.distKm(w, g, h);
        if (food < 100 && dist < 30) target -= (100 - food) * 60;
        if (dist < 30) target -= (30 - dist) * pop(w, h) / 3;          // their people on our land
        if (g >= 0 && (w.bandOver[g] == h || (h < 0 && w.bandOver[g] == -2))) target -= 2500;
        if (g < 0 && w.usOver == h) target -= 2500;
        if (g < 0) {                                       // our leader's temper sets our mood
            int l = Status.leader(w);
            if (l != NOBODY) target -= w.psy[l * NPSY + PSY_AGGRESSION] / 3;
        }
        target -= grief(w, g, h) * 2 / 3;                    // old wrongs, remembered
        int cur = att(w, g, h);
        int step = (target - cur) / ATT_DRIFT;
        if (step == 0 && target != cur) step = Integer.signum(target - cur);
        setAtt(w, g, h, cur + step);
    }

    /**
     * Monthly for each pair: g may raid h when it feels badly enough or they are at war, unless one pays the
     * other tribute or g's faith forbids it; the raid's chance and the fight follow.
     */
    static void maybeRaid(World w, int g, int h) {
        Rng r = w.socRng;
        if (tributary(w, g, h) || tributary(w, h, g)) return;             // overlord and tributary: rebellion is Polity's business
        int a = att(w, g, h);
        boolean atWar = warDay(w, g, h) != 0;
        if (a > -2500 && !atWar) return;
        if (Faith.doc(w, faith(w, g), Faith.D_PEACE) > 220) return;          // a faith that forbids killing
        long chance = (long) RAID_P * Math.min(7500, -a - 2500 + (atWar ? 4000 : 0)) / 7500;
        int viol = Culture.group(w, g, Culture.C_VIOL);
        chance = chance * viol / 128;
        int food = g < 0 ? w.foodQ * 100 / 65536 : w.bandFoodQ[g];
        if (food < 100) chance = chance * (200 - food) / 100;
        int sg = strength(w, g), sh = strength(w, h);
        if (sg == 0) return;
        if (arms(w, h) >= DETERRENT) chance /= 20;
        if (sg < sh / 2) chance /= 4;                                         // they're too strong for us
        if (r.below(10000) >= chance) return;
        raid(w, g, h);
    }

    // =====================================================================================
    //  A RAID
    // =====================================================================================
    static void raid(World w, int g, int h) {
        Rng r = w.socRng;
        boolean atWar = warDay(w, g, h) != 0;
        int fg = fighters(w, g), fh = fighters(w, h);
        if (fg == 0) return;
        int raiders = Math.max(1, fg * (30 + r.below(40)) / 100);
        boolean surprise = r.below(100) < 60;
        int defenders = Math.max(0, fh * (surprise ? 40 + r.below(30) : 80 + r.below(20)) / 100);
        // pitched battle between ranked societies at war: everyone, both sides
        boolean battle = atWar && Culture.group(w, g, Culture.C_HIER) > 140 && Culture.group(w, h, Culture.C_HIER) > 110 && r.below(3) == 0;
        if (battle) { raiders = fg; defenders = fh; surprise = false; }
        // losses: each side kills a share of the other, more when they surprise them [tune]
        double ratio = (double) raiders / Math.max(1, defenders);
        double killH = defenders * (surprise ? 0.10 : 0.06) * Math.min(3.0, Math.sqrt(ratio)) * (battle ? 2.0 : 1.0);
        double killG = raiders * (surprise ? 0.02 : 0.06) * Math.min(3.0, Math.sqrt(1 / ratio)) * (battle ? 2.0 : 1.0);
        double edge = arms(w, g) / (double) arms(w, h);                       // better weapons kill more and lose fewer
        killH *= Math.min(3, Math.sqrt(edge)); killG *= Math.min(3, Math.sqrt(1 / edge));
        ratio *= edge;
        int deadH = roll(r, killH), deadG = roll(r, killG);
        deadH = Math.min(deadH, defenders); deadG = Math.min(deadG, raiders);
        boolean overrun = ratio > 1.5 && r.below(100) < (int) Math.min(90, 30 * ratio);
        // carry it out on each side
        int[] ourDead = {0};
        if (g < 0) fightAsUs(w, h, raiders, deadG, true, ourDead);
        else if (h < 0) fightAsUs(w, g, defenders, deadH, false, ourDead);
        if (g >= 0) { w.bandPop[g] = Math.max(0, w.bandPop[g] - deadG); w.bandLoss[g] += deadG; }
        if (h >= 0) { w.bandPop[h] = Math.max(0, w.bandPop[h] - deadH); w.bandLoss[h] += deadH; }
        if (g < 0 || h < 0) w.usLoss += ourDead[0];
        int realDeadG = g < 0 ? ourDead[0] : deadG, realDeadH = h < 0 ? ourDead[0] : deadH;
        String what = battle ? "battle" : "raid";
        StringBuilder sb = new StringBuilder();
        if (battle) sb.append(Name(w, g)).append(" fought ").append(name(w, h)).append(" in open battle: ");
        else sb.append(Name(w, g)).append(" raided ").append(name(w, h)).append(surprise ? " at dawn: " : ": ");
        boolean usIn = g < 0 || h < 0;
        sb.append(dead(realDeadH, h < 0 ? "ours" : usIn ? "theirs" : "the raided")).append(", ")
          .append(dead(realDeadG, g < 0 ? "ours" : usIn ? "theirs" : "the raiders"));
        int massacred = 0, captives = 0;
        if (overrun) {
            int[] res = overrun(w, g, h, r);
            massacred = res[0]; captives = res[1];
            if (massacred > 0) sb.append("; the raiders killed ").append(massacred).append(massacred == 1 ? " who could not fight" : " women, children and old people");
            if (captives > 0) sb.append("; ").append(captives).append(" carried off");
            if (res[2] > 0) sb.append("; took ").append(h < 0 ? "a quarter of our stores" : "their stores");
            if (res[3] != 0) sb.append("; took the heads of the dead as trophies");
        }
        w.raids++;
        if (battle) w.battles++;
        Society.history(w, massacred > 0 ? Society.H_ATROCITY : battle ? Society.H_WAR : Society.H_RAID, -1, sb.toString());
        // grievances: the raided hate the raiders, the raiders' dead count too
        hurtAtt(w, h, g, 800 + 400 * (realDeadH + massacred * 2 + captives));
        hurtAtt(w, g, h, 200 * realDeadG);
        // war exposure hardens customs [src~ Bauer et al. 2016]
        harden(w, h, realDeadH + massacred);
        harden(w, g, realDeadG);
        noteRaid(w, g, h);
        if (!alive(w, h) || pop(w, h) < 6) { if (h >= 0) Bands.end(w, h, "were wiped out"); return; }
    }

    /** "3 of theirs killed", "none of ours killed" */
    static String dead(int n, String whose) {
        return (n == 0 ? "none" : String.valueOf(n)) + " of " + whose + " killed";
    }

    /** Rounds x up or down at random so the expected value stays x (2.3 gives 3 three times in ten). */
    static int roll(Rng r, double x) {
        int n = (int) x;
        if (r.below(1000) < (int) ((x - n) * 1000)) n++;
        return n;
    }

    /** Our part of a fight against band b: our fighters (raiding or defending), wounds and deaths. */
    static void fightAsUs(World w, int b, int ours, int dead, boolean attacking, int[] outDead) {
        Rng r = w.socRng;
        int n = 0;
        int[] men = new int[w.popHi];
        for (int p = 0; p < w.popHi; p++) if (canFight(w, p)) men[n++] = p;
        if (n == 0) return;
        ours = Math.min(ours, n);
        // pick who goes: the young and the honoured first
        for (int i = 0; i < ours; i++) { int j = i + r.below(n - i); int t = men[i]; men[i] = men[j]; men[j] = t; }
        int weapon = Conflict.weapon(w);
        int killedTheirs = 0;
        for (int i = 0; i < ours; i++) {
            int p = men[i];
            if (i < dead) {
                Conflict.mark(w, p, NOBODY, b);
                w.health.giveAff(p, weapon, meatbox.illness.Afflictions.SAME, 6000 + r.below(4000));
                if (r.below(100) < 70) { w.doomed[p] = true; w.cause[p] = (char) weapon; }
                outDead[0]++;
                Society.note(w, p, (attacking ? "fell raiding " : "fell defending the camp against ") + Bands.name(w, b));
            } else if (r.below(100) < 15) {
                Conflict.mark(w, p, NOBODY, b);
                w.health.giveAff(p, r.below(2) == 0 ? weapon : CatalogueGbd.BEATING.id, meatbox.illness.Afflictions.SAME, 1500 + r.below(4000));
                Society.note(w, p, "was wounded fighting " + Bands.name(w, b));
            } else if (r.below(100) < 20) {
                killedTheirs++;
                if (w.slain[p] < 100) w.slain[p]++;
                Society.note(w, p, "killed a man of " + Bands.name(w, b));
            }
        }
    }

    /** The raiders g overwhelm h's camp. Returns {massacred, captives, food taken, trophies}. */
    static int[] overrun(World w, int g, int h, Rng r) {
        int mercy = Culture.group(w, g, Culture.C_MERCY);
        int hate = -att(w, g, h);
        int fh = Faith.hostility(w, faith(w, g), faith(w, h));
        int foreign = Culture.distance(w, g, h) * 30 + Bridge.groupLookDistance(w, g, h) / 2 + meatbox.lang.Talk.foreign(w, g, h);
        // share of the non-fighters killed, in %: no mercy x hatred x how alien they seem
        int killPct = Math.max(0, (180 - mercy)) * Math.max(0, hate - 2000) / 8000 * (100 + foreign / 50 + fh / 100) / 300;
        killPct = Math.min(80, killPct);
        int capPct = Math.min(40, (Culture.group(w, g, Culture.C_POLYG) - 60) / 8 + (Culture.group(w, g, Culture.C_HIER) > 150 ? 10 : 0) + 5);
        capPct = Math.max(0, capPct);
        int noncomb = pop(w, h) * 70 / 100;
        int killed = noncomb * killPct / 100 * (20 + r.below(30)) / 100;
        int taken = noncomb * capPct / 100 * (10 + r.below(20)) / 100;
        int trophies = mercy < 70 && Culture.group(w, g, Culture.C_VIOL) > 170 ? 1 : 0;
        long food = 0;
        if (h < 0) {
            killed = massacreUs(w, g, killed, r);
            taken = carryOff(w, g, taken, r);
            food = w.food / 4;
            w.food -= food;
            w.lastDefeat = w.day;
        } else {
            w.bandPop[h] = Math.max(0, w.bandPop[h] - killed - taken);
            w.bandLoss[h] += killed;
            if (g < 0) takeCaptives(w, h, taken, r);
            else w.bandPop[g] += taken;
            if (g < 0) { food = (long) w.bandPop[h] * RATION * 20; w.food += food; }
        }
        if (killed > 0) w.massacres++;
        w.massacred += killed;
        w.captivesTaken += taken;
        return new int[]{killed, taken, (int) Math.min(Integer.MAX_VALUE, food), trophies};
    }

    /** Raiders of band b kill n of our non-fighters. Returns how many died. */
    static int massacreUs(World w, int b, int n, Rng r) {
        int done = 0;
        for (int tries = 0; tries < n * 6 && done < n; tries++) {
            int p = r.below(w.popHi);
            if (!w.alive[p] || w.doomed[p] || canFight(w, p)) continue;
            Conflict.slay(w, p, NOBODY, b, r.below(2) == 0 ? CatalogueGbd.STAB.id : CatalogueGbd.BEATING.id);
            Society.note(w, p, "was killed when " + Bands.name(w, b) + " overran the camp");
            done++;
        }
        return done;
    }

    /** Raiders of band b carry off n of our women and children. */
    static int carryOff(World w, int b, int n, Rng r) {
        int done = 0;
        for (int tries = 0; tries < n * 6 && done < n; tries++) {
            int p = r.below(w.popHi);
            if (!w.alive[p] || w.doomed[p]) continue;
            int y = years(w.age[p]);
            if (!(y < 13 || (w.sex[p] == SEX_F && y < 35))) continue;
            Society.note(w, p, "was carried off by " + Bands.name(w, b));
            w.leavingTo = b;
            w.bandPop[b]++;
            w.carriedOff++;
            w.leave(p);
            done++;
        }
        w.leavingTo = -1;
        return done;
    }

    /** We bring home n captives from band b: women and children, as wives, adoptees or slaves. */
    static void takeCaptives(World w, int b, int n, Rng r) {
        int hier = Culture.us(w, Culture.C_HIER);
        boolean slaves = hier > 150 && w.fx[meatbox.tech.Techs.FX_FORAGE] > 150;   // ranked farmers keep slaves
        int stay = w.bandPop[b];                             // the raid already took the captives off this count; newcomer() would take them off again
        for (int k = 0; k < n; k++) {
            boolean child = r.below(100) < 45;
            int p = Neighbours.newcomer(w, b, child ? r.below(2) : SEX_F, child ? 2 + r.below(10) : 14 + r.below(16), null);
            w.bandPop[b] = stay;
            if (p == NOBODY) { w.bandPop[b] += n - k; break; }   // no room here: the rest are let go home
            w.station[p] = (byte) (slaves ? Society.ST_SLAVE : Society.ST_CAPTIVE);
            w.prestige[p] = 0;
            if (!child && !slaves) {                         // taken as a wife by a raider
                int best = NOBODY, bp = -1;
                for (int q = 0; q < w.popHi; q++) {
                    if (!canFight(w, q) || w.slain[q] == 0) continue;
                    int pr = w.prestige[q] + (Bonds.spouseOf(w, q) == NOBODY ? 3000 : 0);
                    if (pr > bp) { bp = pr; best = q; }
                }
                if (best != NOBODY && (Bonds.spouseOf(w, best) == NOBODY || Culture.us(w, Culture.C_POLYG) > 120)) {
                    Bonds.marry(w, p, best);
                    Ties.add(w, p, best, -80);
                    w.forcedMarriages++;
                    Society.note(w, p, "was taken as a wife by " + Society.who(w, best));
                }
            }
            Society.note(w, p, "was carried off from " + Bands.name(w, b) + (slaves ? " and made a slave" : ""));
        }
    }

    /** Losing people to strangers makes survivors more violent and more suspicious. */
    static void harden(World w, int g, int dead) {
        if (dead <= 0) return;
        if (w.socRng.below(3) != 0) return;                     // a lasting mark only sometimes
        int d = Math.min(3, 1 + dead / 5);
        if (g >= 0) { Culture.shiftBand(w, g, Culture.C_VIOL, d); Culture.shiftBand(w, g, Culture.C_XENO, d); Culture.shiftBand(w, g, Culture.C_MERCY, -d / 2); return; }
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) {
            Culture.shift(w, p, Culture.C_VIOL, d);
            Culture.shift(w, p, Culture.C_XENO, d);
            Culture.shift(w, p, Culture.C_MERCY, -d / 2);
        }
    }

    /** Count raids between the pair; enough of them, or deep enough hatred, and it is war. */
    static void noteRaid(World w, int g, int h) {
        int key = (g + 1) * (MAX_BANDS + 1) + (h + 1), key2 = (h + 1) * (MAX_BANDS + 1) + (g + 1);
        int last = w.lastRaid.getOrDefault(key2, -99999);
        w.lastRaid.put(key, w.day);
        if (warDay(w, g, h) != 0) return;
        if (w.day - last < 730 || att(w, h, g) < -7000) {
            setWar(w, g, h, w.day);
            w.wars++;
            Society.history(w, Society.H_WAR, -1, "war between " + name(w, g) + " and " + name(w, h)
                    + why(w, g, h));
        }
    }

    /** Why g and h fight, for the log: faith, people, or nothing said. */
    static String why(World w, int g, int h) {
        int fh = Faith.hostility(w, faith(w, g), faith(w, h));
        if (fh > 6000) return " (" + Faith.name(w, faith(w, g)) + " against " + Faith.name(w, faith(w, h)) + ")";
        int eg = g < 0 ? w.usEth : w.bandEth[g], eh = h < 0 ? w.usEth : w.bandEth[h];
        if (eg != eh) return " (" + Culture.peopleName(w, eg) + " against " + Culture.peopleName(w, eh) + ")";
        int food = g < 0 ? w.foodQ * 100 / 65536 : w.bandFoodQ[g];
        if (food < 90) return " (over land and food)";
        return " (blood feud)";
    }

    // =====================================================================================
    //  TRIBUTE
    // =====================================================================================
    static void tribute(World w) {
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || w.bandOver[b] == -1) continue;
            int o = w.bandOver[b];
            if (o >= 0 && !w.bandAlive[o]) { w.bandOver[b] = -1; continue; }
            int paid = w.bandPop[b] * TRIBUTE_PCT / 100;               // people-months of food
            if (o == -2) w.food += (long) paid * RATION * 30 / 4;
            w.bandFoodQ[b] = Math.max(0, w.bandFoodQ[b] - TRIBUTE_PCT);
        }
        if (w.usOver >= 0) {
            if (!w.bandAlive[w.usOver]) w.usOver = -1;
            else w.food -= w.food * TRIBUTE_PCT / 100 / 12;
        }
    }

    // =====================================================================================
    //  YEARLY: exhaustion, peace, submission, rebellion, destruction
    // =====================================================================================
    static void yearly(World w) {
        Rng r = w.socRng;
        for (int i = 0; i < w.grief.length; i++) w.grief[i] -= w.grief[i] / 25 + (w.grief[i] > 0 ? 1 : 0);   // ~4 %/yr: a grudge outlives a generation
        for (int g = -1; g < w.nBands; g++) {
            for (int h = g + 1; h < w.nBands; h++) {
                if (h < 0 || warDay(w, g, h) == 0) continue;
                if (!alive(w, g) || !alive(w, h)) { setWar(w, g, h, 0); continue; }
                endOrGoOn(w, g, h, r);
            }
        }
        Polity.yearly(w);
    }

    /**
     * During a war: by strength and losses, the weaker side may sue for peace, submit and pay tribute, or fight on.
     */
    static void endOrGoOn(World w, int g, int h, Rng r) {
        int sg = strength(w, g), sh = strength(w, h);
        int lossG = g < 0 ? w.usLoss : w.bandLoss[g], lossH = w.bandLoss[h];
        int fg = Math.max(1, fighters(w, g)), fh = Math.max(1, fighters(w, h));
        int strong = sg >= sh ? g : h, weak = strong == g ? h : g;
        int ss = Math.max(sg, sh), sw = Math.max(1, Math.min(sg, sh));
        // destruction: overwhelming strength, hatred, no mercy, alien enemy, land hunger
        int hate = -att(w, strong, weak);
        int mercy = Culture.group(w, strong, Culture.C_MERCY);
        int alien = Culture.distance(w, strong, weak) * 30 + Faith.hostility(w, faith(w, strong), faith(w, weak));
        int food = strong < 0 ? w.foodQ * 100 / 65536 : w.bandFoodQ[strong];
        if (ss > sw * 4 && hate > 7000 && mercy < 100 && alien > 2000 && (food < 105 || Culture.group(w, strong, Culture.C_XENO) > 190)
                && r.below(100) < 30) {
            destroy(w, strong, weak, r);
            return;
        }
        // submission: much stronger and ranked enough to rule others
        if (ss > sw * SUBMIT_RATIO && Culture.group(w, strong, Culture.C_HIER) > 120 && r.below(100) < 50) {
            submit(w, weak, strong);
            return;
        }
        // exhaustion, or no one has the stomach for it any more
        int began = warDay(w, g, h);
        if (lossG * 100 / fg > EXHAUST_PCT || lossH * 100 / fh > EXHAUST_PCT || r.below(100) < 15) {
            setWar(w, g, h, 0);
            setAtt(w, g, h, Math.max(att(w, g, h), -2000) + 1500);
            setAtt(w, h, g, Math.max(att(w, h, g), -2000) + 1500);
            Society.history(w, Society.H_WAR, -1, Name(w, g) + (g < 0 ? " made peace with " : " and ") + name(w, h)
                    + (g < 0 ? "" : " made peace") + " after " + years(w.day - began, "year") + " of war");
        }
    }
    /** "3 years" style text for a number of days, at least 1. */
    static String years(int days, String unit) {
        int y = Math.max(1, days / 365);
        return y + " " + unit + (y == 1 ? "" : "s");
    }

    /** weak becomes strong's tributary: the war ends, and it is written into the history. */
    static void submit(World w, int weak, int strong) {
        setWar(w, weak, strong, 0);
        if (weak < 0) w.usOver = strong;
        else w.bandOver[weak] = (short) (strong < 0 ? -2 : strong);
        // our people under a foreign overlord: humiliation
        Society.history(w, Society.H_STATE, -1, Name(w, weak) + (weak < 0 ? " submitted to " : " submitted to ") + name(w, strong)
                + " and " + (weak < 0 ? "pay" : "pays") + " tribute");
        Polity.formed(w, strong);
    }

    /** The stronger side sets out to destroy the weaker as a people. */
    static void destroy(World w, int strong, int weak, Rng r) {
        int before = pop(w, weak);
        int killed, taken;
        if (weak < 0) {
            killed = massacreUs(w, strong, w.popCount * (60 + r.below(30)) / 100, r);
            for (int p = 0; p < w.popHi; p++) if (w.alive[p] && canFight(w, p) && !w.doomed[p] && r.below(100) < 70) {
                Conflict.slay(w, p, NOBODY, strong, Conflict.weapon(w)); killed++;
            }
            taken = carryOff(w, strong, w.popCount / 4, r);
            w.lastDefeat = w.day;
        } else {
            killed = w.bandPop[weak] * (60 + r.below(35)) / 100;
            taken = (w.bandPop[weak] - killed) / 2;
            w.bandPop[weak] -= killed + taken;
            if (strong < 0) takeCaptives(w, weak, taken, r); else w.bandPop[strong] += taken;
        }
        w.genocides++;
        w.massacred += killed;
        w.captivesTaken += taken;
        setWar(w, strong, weak, 0);
        String sn = Name(w, strong), wn = name(w, weak);
        int eth = weak < 0 ? w.usEth : w.bandEth[weak];
        Society.history(w, Society.H_ATROCITY, -1, sn + " set out to destroy " + wn + ", of " + Culture.peopleName(w, eth)
                + ": of about " + before + " people, " + killed + " were killed, men, women and children, and " + taken + " carried off");
        if (weak >= 0) Bands.end(w, weak, w.bandPop[weak] > 0 ? "were destroyed as a band" : "were destroyed");
        harden(w, strong, 1);
    }

    /** Whole years in d days. */
    static int years(int d) { return meatbox.core.Config.years(d); }
}
