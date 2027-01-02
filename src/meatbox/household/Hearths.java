package meatbox.household;

import meatbox.core.World;
import meatbox.society.Bonds;
import meatbox.society.Culture;
import meatbox.society.Repute;
import meatbox.society.Society;
import meatbox.society.Status;
import meatbox.society.Ties;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  HEARTHS  -  households: who eats with whom, their larders, and sharing.
 * =============================================================================
 *  Before this there was one camp store and everyone ate from it. Real bands and
 *  villages are made of households, each with its own hearth and food, joined by
 *  rules about what must be shared [src~ Kaplan & Hill 1985; Gurven 2004 "To give
 *  and to give not"; Kaplan, Hill et al. 2000].
 *
 *  WHO EATS WHERE (w.hearth[p], recomputed each morning): every married woman keeps
 *  a hearth (co-wives each keep their own [src~ Murdock: polygynous wives usually
 *  have separate huts]); her husband eats at his first wife's. Children and the
 *  unmarried eat at their mother's hearth, else their father's, else with the kin
 *  who took them in (w.foster). Captives and slaves eat at the chief's. Anyone else
 *  (a widower, a lone adult) keeps a hearth of their own.
 *
 *  THE LARDERS: w.larder[k] holds keeper k's food. w.food is still the band's total,
 *  so w.food - w.larderSum is a common pot: whatever the older code adds to w.food
 *  (trade, plunder, tribute) lands there, and whatever it takes (spoiling, raids,
 *  payments) comes out of it, and from the larders by their size when the pot is
 *  empty. Each morning the pot is shared out to the hearths by size (the chief's
 *  hearth takes a bigger cut where rank is custom).
 *
 *  WHAT IS SHARED (foragers) [src~ Gurven 2004: large game is shared band-wide,
 *  the hunter's family keeping ~10-30 %; plant foods mostly stay in the family;
 *  sharing follows kinship and reciprocity; Hawkes 1991 on hunters' "show-off" meat]:
 *    - meat (Game.hunt): the hunter's hearth keeps a part (more where the custom
 *      is to keep food in the household, C_SHARE low); the rest goes to every
 *      hearth by size, weighted toward the hunter's kin, in-laws, friends and gift
 *      partner, and away from people with a bad name (Repute).
 *    - plant food (Food.forageAct): into the gatherer's own larder; where sharing
 *      is custom a little goes to the pot.
 *    - farm and herd yields: to the owners of the land and the herds, and a
 *      labourer's share to whoever worked them (household.Estate).
 *
 *  ASKING (each morning) [src~ Peterson 1993 "demand sharing"; Wiessner 2002
 *  hxaro]: a hearth down to ASK_DAYS of food asks its kin (parents, grown children,
 *  siblings, in-laws), friends and gift partner, then a few others in the band,
 *  the best-stocked first. A hearth with more than it needs
 *  until its next harvest (or SPARE_DAYS where there is no harvest) gives, as
 *  freely as closeness, custom and the asker's name allow. Refusing kin while
 *  sitting on plenty is stingy (Repute). When the whole band is short, a gift
 *  partner in another band (w.giftBand) can be visited for food.
 *
 *  FEASTS: a household with more than a year of food gives the excess away in a feast
 *  (once a year) and gains standing; beyond two years' food the rest rots (feasts()).
 *
 *  RATIONS: each hearth's ration (w.hhQ) is its own food over its need for
 *  HH_RATION_DAYS, so a rich household eats while a poor one goes short. Inside the
 *  household short rations still go by w.rank (Status.foodOrder), less steeply.
 *  Conception follows the hearth's own food security (w.hhFert), so poor families
 *  have fewer children [src~ Mulder 1987, 2009: wealth and reproductive success].
 *
 *  -Dmeatbox.households=off: the old single store, draw for draw.
 *  Random numbers: w.hhRng only.
 */
public final class Hearths {
    private Hearths() {}

    /** -Dmeatbox.households=off : one camp store as before (also off when society is off). */
    public static final boolean OFF = "off".equals(System.getProperty("meatbox.households")) || Society.OFF;

    static final int ASK_DAYS = 10;         // [tune] a hearth with under 10 days of food asks for help
    static final int ASK_TO_DAYS = 25;      // [tune] and asks for enough to reach 25
    static final int HH_RATION_DAYS = 10;   // [tune] under 10 days left, a household cuts its rations
    static final int SPARE_DAYS = 20;       // [tune] foragers give what is beyond 20 days of their own need
    static final int HARVEST_SPARE = 45;    // [tune] farmers keep enough to reach the next harvest plus 45 days
    static final int LINKS = 6;
    static final int STRANGERS = 4;
    static final int FEAST_DAYS = 365;      // [tune] a household with over a year's food in its larder holds a feast         // hearths beyond kin and friends a hungry hearth tries             // grown children's hearths kept per keeper

    // =====================================================================================
    //  PEOPLE COME AND GO
    // =====================================================================================
    /** A new person (World.identity): no food, land or herd. No random numbers. */
    public static void clear(World w, int p) {
        w.larderSum -= w.larder[p];
        w.larder[p] = 0;
        w.hearth[p] = (char) p;
        w.hhSize[p] = 0; w.hhNeed[p] = 0; w.hhDemand[p] = 0; w.hhQ[p] = 65536; w.hhFert[p] = 65536;
        w.foster[p] = (char) NOBODY; w.fosterSer[p] = 0;
        w.land[p] = 0; w.herdSh[p] = 0; w.workDays[p] = 0; w.farmDays[p] = 0; w.tier[p] = 1;
        w.repute[p] = 0; w.deeds[p] = 0; w.sanction[p] = 0; w.sanctionDay[p] = 0; w.caught[p] = 0; w.badFor[p] = 0; w.bossy[p] = 0;
        w.giftP[p] = (char) NOBODY; w.giftSer[p] = 0; w.giftBand[p] = -1; w.giftDay[p] = -9999; w.feastDay[p] = -9999;
        w.hhLinkN[p] = 0;
    }

    /** Put kcal into p's larder (it reaches the hearth they eat at by the next morning). */
    public static void give(World w, int p, long kcal) {
        w.larder[p] += kcal;
        w.larderSum += kcal;
    }

    /** Move kcal from larder a to larder b (no change to w.food). */
    public static void move(World w, int a, int b, long kcal) {
        kcal = Math.min(kcal, w.larder[a]);
        if (kcal <= 0) return;
        w.larder[a] -= kcal;
        w.larder[b] += kcal;
    }

    /** The common pot: food in the band's total that no larder holds. */
    public static long pot(World w) { return w.food - w.larderSum; }

    /** Days of food the hearth p eats at holds. */
    public static long days(World w, int p) {
        int k = w.hearth[p];
        return w.larder[k] / Math.max(1, need(w, k));
    }

    /** kcal a day keeper k's hearth needs. */
    public static int need(World w, int k) {
        int n = w.hhNeed[k];
        return n > 0 ? n : Math.max(RATION, w.hhSize[k] * RATION);
    }

    /** Is this a farming band (fields known)? */
    public static boolean farmers(World w) { return meatbox.land.Farming.farms(w); }

    // =====================================================================================
    //  WHO EATS WHERE
    // =====================================================================================
    /** The keeper of the hearth p eats at. */
    static int keeper(World w, int p, int depth) {
        if (w.station[p] != Society.ST_FREE) {
            int l = Status.leader(w);
            if (l != NOBODY && l != p && depth < 3) return keeper(w, l, depth + 1);
        }
        int s = Bonds.spouseOf(w, p);
        if (s != NOBODY) {
            if (w.sex[p] == SEX_F) return p;
            return s;                                          // his first wife's hearth (w.spouse holds her)
        }
        if (depth >= 4) return p;
        int boss = meatbox.hardship.Hardship.master(w, p);      // a servant eats where they serve
        if (boss != NOBODY && boss != p) return keeper(w, boss, depth + 1);
        int m = w.livingMother(p);
        if (m != NOBODY) return keeper(w, m, depth + 1);
        int f = w.livingFather(p);
        if (f != NOBODY) return keeper(w, f, depth + 1);
        if (w.age[p] < 15 * 365) {
            int fo = foster(w, p);
            if (fo != NOBODY) return keeper(w, fo, depth + 1);
        }
        return p;
    }

    /** An orphan's foster parent: the closest grown kin, women first (grandmothers, aunts, sisters). */
    static int foster(World w, int p) {
        int f = w.foster[p];
        if (f != NOBODY && w.alive[f] && w.serial[f] == w.fosterSer[p]) return f;
        int best = NOBODY, bestS = 0;
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q] || q == p || w.age[q] < 16 * 365) continue;
            int r = meatbox.society.Kin.r(w, p, q);
            if (r < meatbox.society.Kin.COUSIN) continue;
            int s = r + (w.sex[q] == SEX_F ? 1500 : 0);
            if (s > bestS) { bestS = s; best = q; }
        }
        if (best == NOBODY) best = Status.leader(w);           // no kin: the band takes them in
        if (best == p) best = NOBODY;
        w.foster[p] = (char) (best == NOBODY ? NOBODY : best);
        w.fosterSer[p] = best == NOBODY ? 0 : w.serial[best];
        return best;
    }

    /** Recompute w.hearth and hearth sizes; pour non-keepers' larders into their hearth; link grown children. */
    static void sort(World w) {
        int hi = w.popHi;
        for (int p = 0; p < hi; p++) { w.hhSize[p] = 0; w.hhLinkN[p] = 0; }
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            int k = keeper(w, p, 0);
            w.hearth[p] = (char) k;
            w.hhSize[k]++;
        }
        for (int p = 0; p < hi; p++) {
            if (w.larder[p] == 0) continue;
            if (!w.alive[p]) { w.larderSum -= w.larder[p]; w.larder[p] = 0; continue; }   // (Estate passes it on before a death; this is a guard)
            int k = w.hearth[p];
            if (k != p) { w.larder[k] += w.larder[p]; w.larder[p] = 0; }
        }
        for (int p = 0; p < hi; p++) {                         // parents' hearths know where their grown children eat
            if (!w.alive[p] || w.age[p] < 16 * 365) continue;
            link(w, w.livingMother(p), w.hearth[p]);
            link(w, w.livingFather(p), w.hearth[p]);
        }
    }

    /**
     * Records that child's hearth branched from parent's (for sharing between related households), at most LINKS.
     */
    static void link(World w, int parent, int child) {
        if (parent == NOBODY) return;
        int k = w.hearth[parent];
        if (k == child) return;
        int n = w.hhLinkN[k];
        for (int i = 0; i < n; i++) if (w.hhLink[k * LINKS + i] == child) return;
        if (n >= LINKS) return;
        w.hhLink[k * LINKS + n] = (short) child;
        w.hhLinkN[k] = (byte) (n + 1);
    }

    // =====================================================================================
    //  EACH MORNING (Sim, right after Food.openStore)
    // =====================================================================================
    public static void morning(World w) {
        if (OFF || w.popCount == 0) return;
        spoil(w);
        sort(w);
        settlePot(w);
        if (w.day % 365 == 2) Estate.yearly(w);
        else if (w.day % 30 == 2) Estate.measure(w);
        if (w.day % 30 == 10) feasts(w);
        ask(w);
        Theft.daily(w);
        rations(w);
    }

    /** The larders spoil at the same rate as the store (Food.openStore already took the total out of w.food). */
    static void spoil(World w) {
        int keep = Math.max(STORE_SPOIL, w.fx[Techs.FX_SPOIL]) * (100 + w.wBonus[Structures.W_SPOIL]) / 100;
        long sum = 0;
        for (int p = 0; p < w.popHi; p++) {
            long v = w.larder[p];
            if (v == 0) continue;
            v -= v / keep;
            w.larder[p] = v;
            sum += v;
        }
        w.larderSum = sum;
    }

    /** Share out the common pot, or take a shortfall from the larders by their size. */
    static void settlePot(World w) {
        long pot = pot(w);
        if (pot < 0) {
            long sum = w.larderSum, take = -pot, taken = 0;
            if (sum <= 0) { w.larderSum = w.food; return; }    // (cannot happen: w.food >= 0)
            for (int p = 0; p < w.popHi; p++) {
                if (w.larder[p] == 0) continue;
                long t = (long) ((double) w.larder[p] * take / sum);
                w.larder[p] -= t;
                taken += t;
            }
            w.larderSum -= taken;
            for (int p = 0; p < w.popHi && w.larderSum > w.food; p++) {   // rounding
                long t = Math.min(w.larder[p], w.larderSum - w.food);
                w.larder[p] -= t; w.larderSum -= t;
            }
            return;
        }
        if (pot < RATION) return;
        int hier = Culture.us(w, Culture.C_HIER), lead = Status.leader(w);
        int chief = lead == NOBODY ? -1 : w.hearth[lead];
        long wsum = 0;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            wsum += potWeight(w, k, chief, hier);
        }
        if (wsum == 0) return;
        long given = 0;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            long g = pot * potWeight(w, k, chief, hier) / wsum;
            w.larder[k] += g;
            given += g;
        }
        w.larderSum += given;
        w.potShared += given;
    }

    /**
     * A hearth's claim on the shared pot: its size, scaled by its repute for sharing; the chief takes more in a
     * hierarchical band.
     */
    static long potWeight(World w, int k, int chief, int hier) {
        long wt = w.hhSize[k] * 100L * Repute.shareFactor(w, k) / 100;
        if (k == chief && hier > 128) wt += wt * (hier - 128) / 16;   // the chief's cut: x9 at full rank [tune]
        return wt;
    }

    /**
     * A household with more than FEAST_DAYS of food gives a feast: what is over goes to
     * the pot (shared out tomorrow) and the host gains standing and a good name
     * [src~ Hayden 1996, 2014: competitive feasting where surpluses first appear;
     * Wiessner 2001 Enga]. Nobody can eat years of food before it rots.
     */
    static void feasts(World w) {
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            long keep = (long) need(w, k) * FEAST_DAYS;
            long over = w.larder[k] - keep;
            if (over <= (long) RATION * 30) continue;
            if (w.day - w.feastDay[k] < 365) {                  // one feast a year: beyond twice the need, it rots
                long rot = w.larder[k] - keep * 2;
                if (rot > 0) { w.larder[k] -= rot; w.larderSum -= rot; w.food -= rot; w.rotKcal += rot; }
                continue;
            }
            w.feastDay[k] = w.day;
            w.larder[k] -= over;
            w.larderSum -= over;                                // into the pot
            w.feasts++;
            w.feastKcal += over;
            int host = Estate.head(w, k);
            int fame = (int) Math.min(2000, over / RATION / 10);
            w.prestige[host] = (char) Math.min(HP_MAX, w.prestige[host] + fame);
            Repute.deed(w, host, Math.min(1500, fame), false);
            if (over >= (long) RATION * 2000) Society.note(w, host, "gave a great feast for the whole band");
        }
    }

    /** Today's ration and conception multiplier for every hearth; yesterday's demand becomes the need. */
    static void rations(World w) {
        int rpct = w.returnQ * 100 / 65536;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            w.tierYears[w.tier[k]] += w.hhSize[k];
            if (w.hhDemand[k] > 0) w.hhNeed[k] = w.hhDemand[k];
            w.hhDemand[k] = 0;
            long need = need(w, k);
            w.hhQ[k] = (int) Math.min(65536, w.larder[k] * 65536 / (need * HH_RATION_DAYS));
            long secure = (long) w.hhSize[k] * RATION * STORE_DAYS * STORE_FERTILE_PCT / 100;
            int fq = (int) Math.min(65536, w.larder[k] * 65536 / Math.max(1, secure));
            // a forager band's meat flows daily, so a hearth's own store says less than the band's: blend them
            int band = w.fertQ;
            int share = Culture.us(w, Culture.C_SHARE);
            int own = fq;
            w.hhFert[k] = (int) (((long) own * (255 - share) + (long) band * share) / 255);
        }
    }

    // =====================================================================================
    //  EATING (PersonDay.eat)
    // =====================================================================================
    /** p eats up to want kcal from their hearth's larder. Returns kcal eaten. */
    public static int eat(World w, int p, int want) {
        int k = w.hearth[p];
        if (!w.alive[k]) k = p;
        w.hhDemand[k] += want;
        int q = w.hhQ[k];
        if (q < 65536) q = Math.max(0, Math.min(65536, q + (int) ((long) q * (128 - meatbox.people.Rearing.rationRank(w, p, w.age[p] / 365)) / 256)));   // who eats first, gently
        int ate = (int) Math.min(w.larder[k], ((long) want * q) >>> 16);
        w.larder[k] -= ate;
        w.larderSum -= ate;
        w.food -= ate;
        return ate;
    }

    /** A breastfed baby's milk follows the mother's own hearth's ration. */
    public static int milkQ(World w, int mom) { return w.hhQ[w.alive[w.hearth[mom]] ? w.hearth[mom] : mom]; }

    /** Conception multiplier for woman p (out of 65536). */
    public static int fertQ(World w, int p) { int k = w.hearth[p]; return w.alive[k] ? w.hhFert[k] : w.fertQ; }

    // =====================================================================================
    //  BRINGING FOOD HOME
    // =====================================================================================
    /** Plant food gatherer p just put into the pot (Food.gather): it is their family's, mostly. */
    public static void plants(World w, int p, int kcal) {
        if (OFF || kcal <= 0) return;
        int share = Culture.us(w, Culture.C_SHARE);
        int out = Math.max(0, share * 35 / 255 - 5);           // [src~ Gurven 2004] 0..30 % of plant food leaves the family
        long keep = (long) kcal * (100 - out) / 100;
        give(w, w.hearth[p], keep);                             // from the pot into their own larder
        w.sharedPlant += kcal - keep;
    }

    /** Meat hunter p just brought in (Game.hunt put it in the pot): share it out now. */
    public static void meat(World w, int p, int kcal) {
        if (OFF || kcal <= 0) return;
        int share = Culture.us(w, Culture.C_SHARE);
        int keepPct = 10 + (255 - share) * 50 / 255;           // [src~ Gurven 2004: 10-30 % kept where sharing is the rule]
        int home = w.hearth[p];
        long keep = (long) kcal * keepPct / 100;
        give(w, home, keep);
        w.keptMeat += keep;
        long rest = kcal - keep;
        int hier = Culture.us(w, Culture.C_HIER), lead = Status.leader(w);
        int chief = lead == NOBODY ? -1 : w.hearth[lead];
        long wsum = 0;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k || k == home) continue;
            wsum += meatWeight(w, p, k, chief, hier);
        }
        if (wsum == 0) { give(w, home, rest); return; }
        long given = 0;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k || k == home) continue;
            long g = rest * meatWeight(w, p, k, chief, hier) / wsum;
            w.larder[k] += g;
            given += g;
        }
        w.larderSum += given;
        w.sharedMeat += given;
        if (rest > 0) Repute.deed(w, p, (int) Math.min(1000, rest * 4 / RATION), false);   // a generous hunter is well spoken of
    }

    /**
     * A hearth's share of a hunter's meat: size, plus how close it is to the hunter, scaled by its repute.
     */
    static long meatWeight(World w, int hunter, int k, int chief, int hier) {
        int close = Math.max(closeness(w, hunter, k), closeness(w, hunter, Bonds.spouseOf(w, k)));
        long wt = w.hhSize[k] * (100L + close) * Repute.shareFactor(w, k) / 100;
        if (k == chief && hier > 128) wt += wt * (hier - 128) / 32;
        return wt;
    }

    /** How close p feels to x for sharing: 0 (a stranger) .. ~400 (a parent or child). Cheap checks only. */
    public static int closeness(World w, int p, int x) {
        if (x == NOBODY || p == NOBODY || x == p || !w.alive[x]) return 0;
        int c = 0;
        if (w.isChildOf(p, x) || w.isChildOf(x, p)) c = 400;
        else if (w.sameMother(p, x) || (w.dadSerial[p] != 0 && w.dadSerial[p] == w.dadSerial[x])) c = 250;
        else {
            int s = Bonds.spouseOf(w, p);
            if (s != NOBODY && (w.isChildOf(s, x) || w.isChildOf(x, s))) c = 200;   // in-laws: a son-in-law's meat goes to his wife's parents
        }
        int t = Ties.get(w, p, x);
        if (t > 0) c += t * 2;
        if (w.giftP[p] == x && w.giftSer[p] == w.serial[x]) c += 250;
        return c;
    }

    // =====================================================================================
    //  ASKING FOR FOOD
    // =====================================================================================
    /** Days of its own need a giver hearth keeps back. */
    static int keepDays(World w) {
        if (!farmers(w)) return SPARE_DAYS;
        int d = w.day % 365;
        return (HARVEST_DAY - d + 365) % 365 + HARVEST_SPARE;
    }

    /**
     * Daily: hearths short of food ask kin, then anyone with plenty. Givers keep what they need; how much they
     * hand over depends on custom, ties and mood. A refusal from a full larder costs the giver repute and ties.
     */
    static void ask(World w) {
        int keepDays = keepDays(w), share = Culture.us(w, Culture.C_SHARE);
        boolean bandShort = w.foodQ < 65536;
        int[] c = new int[64];
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            long need = need(w, k);
            if (w.larder[k] >= need * ASK_DAYS) continue;
            boolean desperate = w.larder[k] < need * 2;        // the children are going hungry: people dig deeper
            int kd = desperate ? keepDays / 2 : keepDays;
            long gap = need * ASK_TO_DAYS - w.larder[k];
            w.askedKcal += gap;
            int n = candidates(w, k, c);
            n = strangers(w, k, c, n);                           // then anyone in the band who has plenty
            for (int i = 0; i < n && gap > 0; i++) {
                int g = c[i];
                long spare = w.larder[g] - (long) need(w, g) * kd;
                if (spare <= 0) continue;
                int will = willing(w, g, k, share) * (50 + w.hhRng.below(101)) / 100;   // a good day or a bad one
                long give = Math.min(gap, spare * will / 100);
                w.asks++;
                if (give < Math.min(gap, spare) / 4) {          // turned away with plenty in the larder
                    w.refusals++;
                    if (will < 30) {
                        Repute.deed(w, g, -250, true);
                        Ties.add(w, k, g, -8);
                    }
                    continue;
                }
                move(w, g, k, give);
                gap -= give;
                w.gifts++;
                w.gaveKcal += give;
                Repute.deed(w, g, (int) Math.min(250, 40 + give / (RATION * 2)), true);
                Ties.add(w, k, g, 6);
                Ties.add(w, g, k, 2);
            }
            if (gap > 0 && w.larder[k] < need && bandShort) bandGift(w, k, gap);
        }
    }

    /** Hearths keeper k may ask: members' parents and in-laws, grown children, friends, gift partners. */
    static int candidates(World w, int k, int[] c) {
        int n = 0;
        for (int i = 0; i < w.hhLinkN[k]; i++) n = add(w, c, n, k, w.hhLink[k * LINKS + i]);
        int[] who = {k, Bonds.spouseOf(w, k)};
        for (int m : who) {
            if (m == NOBODY) continue;
            n = add(w, c, n, k, hearthOf(w, w.livingMother(m)));
            n = add(w, c, n, k, hearthOf(w, w.livingFather(m)));
            if (w.giftP[m] != NOBODY && w.alive[w.giftP[m]] && w.serial[w.giftP[m]] == w.giftSer[m]) n = add(w, c, n, k, w.hearth[w.giftP[m]]);
            int base = m * Ties.N;
            for (int t = 0; t < Ties.N; t++) {
                int x = w.tieWho[base + t];
                if (x == NOBODY || w.tieVal[base + t] < 30 || !w.alive[x] || w.serial[x] != w.tieSer[base + t]) continue;
                n = add(w, c, n, k, w.hearth[x]);
            }
        }
        return n;
    }

    /** Up to STRANGERS more hearths drawn at random, fullest first: in a band you can ask anyone [src~ Peterson 1993]. */
    static int strangers(World w, int k, int[] c, int n) {
        int start = n;
        for (int i = 0; i < STRANGERS * 2 && n < c.length && n - start < STRANGERS; i++) {
            int q = w.hhRng.below(Math.max(1, w.popHi));
            if (!w.alive[q]) continue;
            n = add(w, c, n, k, w.hearth[q]);
        }
        for (int i = start + 1; i < n; i++) {                  // fullest larder first
            int v = c[i], j = i - 1;
            while (j >= start && w.larder[c[j]] < w.larder[v]) { c[j + 1] = c[j]; j--; }
            c[j + 1] = v;
        }
        return n;
    }

    /** The hearth p eats at, or NOBODY. */
    static int hearthOf(World w, int p) { return p == NOBODY ? NOBODY : w.hearth[p]; }

    /**
     * Adds hearth h to the candidate list c (n so far) if it is a live hearth other than k and not yet listed.
     */
    static int add(World w, int[] c, int n, int k, int h) {
        if (h == NOBODY || h == k || n >= c.length || !w.alive[h] || w.hearth[h] != h) return n;
        for (int i = 0; i < n; i++) if (c[i] == h) return n;
        c[n] = h;
        return n + 1;
    }

    /** % of its spare food giver hearth g will hand to asker hearth k. */
    static int willing(World w, int g, int k, int share) {
        int close = Math.max(Math.max(closeness(w, g, k), closeness(w, g, Bonds.spouseOf(w, k))),
                Math.max(closeness(w, Bonds.spouseOf(w, g), k), closeness(w, Bonds.spouseOf(w, g), Bonds.spouseOf(w, k))));
        int will = Math.min(100, close / 4 + share * 45 / 255 + 5);   // custom: share with all (~40 % to anyone), or keep it in the family
        will = will * Repute.shareFactor(w, k) / 100;            // a cheat's family gets less
        int agree = meatbox.people.Personality.OFF ? 128 : 255 - meatbox.people.Personality.eff(w, g, meatbox.people.Personality.AX_T);
        will = will * (80 + agree * 40 / 255) / 100;             // Feeling types give more freely
        return Math.max(0, Math.min(100, will));
    }

    /** The whole band is short: a member of hearth k with a gift partner in another band goes to them. */
    static void bandGift(World w, int k, long gap) {
        int[] who = {k, Bonds.spouseOf(w, k)};
        for (int m : who) {
            if (m == NOBODY) continue;
            int b = w.giftBand[m];
            if (b < 0 || b >= w.nBands || !w.bandAlive[b] || w.day - w.giftDay[m] < 90) continue;
            if (w.bandFoodQ[b] < 90 || w.usAtt[b] < -2000 || w.bandAtt[b] < -2000 || w.bandWarSince[b] != 0) continue;
            if (meatbox.society.Bands.distKm(w, b, -1) > 80) continue;
            long got = Math.min(gap, (long) need(w, k) * 20 * Math.min(100, w.bandFoodQ[b] - 80) / 20);
            if (got <= 0) continue;
            w.giftDay[m] = w.day;
            w.food += got;                                      // food from outside the band
            give(w, k, got);
            w.bandGifts++;
            w.bandGiftKcal += got;
            Society.note(w, m, "went to a gift partner in " + meatbox.society.Bands.name(w, b) + " in the hungry time and came back with food");
            return;
        }
    }
}
