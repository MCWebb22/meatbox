package meatbox.household;

import meatbox.core.World;
import meatbox.illness.Catalogue;
import meatbox.land.Farming;
import meatbox.society.Bonds;
import meatbox.society.Culture;
import meatbox.society.Society;
import meatbox.society.Status;
import meatbox.tech.Animals;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  ESTATE  -  what households own: fields, herds and grain; who inherits it;
 *             bride price; and how unequal it all becomes.
 * =============================================================================
 *  Foragers own little that lasts; farmers and herders own land and animals that
 *  pass down the generations. Where wealth can be handed on, inequality grows
 *  [src~ Borgerhoff Mulder et al. 2009 Science 326:682: wealth Gini ~0.25 for
 *  foragers, ~0.5 for farmers, ~0.4 for herders; Kohler et al. 2017 Nature
 *  551:619: house-size Gini rises after farming, most where plough animals are].
 *
 *  LAND (w.land, hundredths of a hectare, owned by a person): on 2 Jan each year
 *  every household head (a married man, else the hearth's keeper) whose family
 *  holds less than FIELD_HA_PER_PERSON a mouth claims unowned field, until none
 *  is left. Where rank is custom the chief claims more, and the high-standing
 *  claim first; where everyone is equal the neediest claim first. When the
 *  fields shrink, every holding shrinks with them. Once the good ground near the
 *  camp is taken, new households start with none: the landless.
 *
 *  HERDS (w.herdSh, thousandths of a sheep-sized head): the band's herd
 *  (land/Farming) belongs to households in shares. The first animals belong to
 *  those who tended them. Each month every owner's herd has its own luck (births,
 *  loss, theft by wolves) [src~ Mulder 2009: herd wealth varies a lot by chance],
 *  then shares are scaled to the real herd.
 *
 *  YIELDS: grain and orchard fruit go to landowners by their land; meat and milk
 *  to herd owners by their herd; a labourer's share (LABOUR_PCT of the grain,
 *  HERD_LABOUR_PCT of the herd) to whoever did the work this year (w.farmDays);
 *  kitchen gardens feed each hearth by its size.
 *
 *  INHERITANCE (a death, or someone leaving the band): the hearth's food goes to the
 *  surviving spouse or the household. Land and herd go to the children: where
 *  wives join their husbands' people (C_PATRI high) to the sons, else to all
 *  children; where rank is custom (C_HIER > 160) the eldest son takes the land
 *  and half the herd [src~ Goody 1976; Murdock's Ethnographic Atlas]. No children:
 *  the spouse, then brothers and sisters; else the land is free for anyone.
 *  When a son marries in a patrilineal, equal band, his father gives him a share
 *  of the land to start a household.
 *
 *  BRIDE PRICE: where wives join their husbands' people and there are herds or
 *  grain, the groom's family pays the bride's father: BRIDE_SHEEP sheep-sized head
 *  (or grain worth it), more for a younger bride [src~ Borgerhoff Mulder 1988,
 *  1995: Kipsigis bride wealth ~6 cows and 6 goats, higher for early-maturing
 *  brides]. Every bride's mother gives the new hearth a start of food.
 *
 *  Random numbers: w.hhRng (herd luck).
 */
public final class Estate {
    private Estate() {}

    static final int LABOUR_PCT = 40;        // [src~] sharecroppers kept a third to a half of the crop
    static final int HERD_LABOUR_PCT = 20;   // [tune] herders hired for a part of the increase
    static final int CHIEF_LAND_X = 4;       // [tune] at full rank a chief claims up to 4x a family's need more
    static final int BRIDE_SHEEP = 12;       // [src~ Mulder 1988: ~6 cattle + 6 goats; a cow ~ 6-8 sheep] scaled down: smaller herds here
    static final int HERD_LUCK_SD = 8;       // [tune] % spread of a household herd's monthly luck
    static final int START_FOOD_DAYS = 20;   // [tune] days of food a bride's mother gives the new hearth

    static final int SHEEP_KG = 50;
    static final long SHEEP_KCAL = (long) SHEEP_KG * MEAT_PCT / 100 * KCAL_PER_KG;   // what one sheep-sized head is worth in food

    // =====================================================================================
    //  VALUES
    // =====================================================================================
    /** Sheep-sized head in the band's herd, x1000. */
    public static long herdMilli(World w) {
        double sheep = 0;
        for (Animals.Animal a : Animals.ALL) if (w.herd[a.id] > 0 && a.diet != Animals.CARNIVORE) sheep += w.herd[a.id] / 100.0 * a.kg / SHEEP_KG;
        return (long) (sheep * 1000);
    }

    /** kcal a year one hundredth of a hectare of field gives now (0 before farming). */
    static long landKcal100(World w) {
        if (!Farming.farms(w)) return 0;
        return meatbox.tech.Crops.kcalHa(meatbox.build.Research.year(w)) * Farming.techPct(w) / 100 / 100;
    }

    /** What a hundredth of a hectare is worth beside a sheep: its year's crop, kcal (education/Money). */
    public static long landValue(World w) { return landKcal100(w); }

    /** p's land and herd, in kcal: what brings in rent (education/Money). */
    public static long property(World w, int p, long landV) { return w.land[p] * landV + w.herdSh[p] * SHEEP_KCAL / 1000; }

    /** What p owns, in kcal: land (a year's crop), herd, and (for a keeper) the larder. */
    public static long wealth(World w, int p, long landV) {
        long v = w.land[p] * landV + w.herdSh[p] * SHEEP_KCAL / 1000;
        if (w.hearth[p] == p) v += w.larder[p];
        return v;
    }

    // =====================================================================================
    //  YIELDS (Farming calls these after putting the kcal in w.food)
    // =====================================================================================
    /** Grain or orchard kcal just harvested: to landowners, and a share to the workers. */
    public static void harvest(World w, long kcal) {
        if (Hearths.OFF || kcal <= 0) return;
        long labour = kcal * LABOUR_PCT / 100;
        long owned = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) owned += w.land[p];
        if (owned == 0) labour = kcal;
        long paid = toWorkers(w, labour);
        long rest = kcal - labour;
        if (owned > 0 && rest > 0) {
            long given = 0;
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p] || w.land[p] == 0) continue;
                long g = rest * w.land[p] / owned;
                w.larder[p] += g;
                given += g;
            }
            w.larderSum += given;
        }
        if (paid == 0 && owned == 0) return;                   // nobody: it stays in the pot and is shared out
    }

    /** Kitchen gardens: each hearth eats from its own, by its size. */
    public static void garden(World w, long kcal) {
        if (Hearths.OFF || kcal <= 0) return;
        long given = 0;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            long g = kcal * w.hhSize[k] / Math.max(1, w.popCount);
            w.larder[k] += g;
            given += g;
        }
        w.larderSum += given;
    }

    /** The month's meat and milk from the herds (Farming.herds), after each owner's herd has had its luck. */
    public static void herds(World w, long kcal) {
        if (Hearths.OFF) return;
        long total = herdMilli(w);
        long sum = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) sum += w.herdSh[p];
        if (total > 0 && sum == 0) {                           // the first animals: theirs who tend them, else the leader's
            int n = 0;
            for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.farmDays[p] > 0 && w.age[p] >= 16 * 365) n++;
            if (n > 0) {
                for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.farmDays[p] > 0 && w.age[p] >= 16 * 365) w.herdSh[p] = total / n;
            } else {
                int l = Status.leader(w);
                if (l == NOBODY) return;
                w.herdSh[l] = total;
            }
        } else if (sum > 0) {
            var r = w.hhRng;
            double s2 = 0;
            double[] v = new double[w.popHi];
            for (int p = 0; p < w.popHi; p++) {
                if (!w.alive[p] || w.herdSh[p] == 0) continue;
                double luck = 1 + (r.below(2 * HERD_LUCK_SD * 10 + 1) - HERD_LUCK_SD * 10) / 1000.0
                                + (r.below(2 * HERD_LUCK_SD * 10 + 1) - HERD_LUCK_SD * 10) / 1000.0;
                v[p] = w.herdSh[p] * luck;
                s2 += v[p];
            }
            for (int p = 0; p < w.popHi; p++) {
                if (v[p] == 0) continue;
                long nv = (long) (v[p] * total / s2);
                w.herdSh[p] = nv < 300 ? 0 : nv;               // under a third of a sheep: the last animal is gone
            }
        }
        if (kcal <= 0) return;
        long labour = kcal * HERD_LABOUR_PCT / 100;
        toWorkers(w, labour);
        long rest = kcal - labour;
        sum = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) sum += w.herdSh[p];
        if (sum == 0) return;
        long given = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.herdSh[p] == 0) continue;
            long g = rest * w.herdSh[p] / sum;
            w.larder[p] += g;
            given += g;
        }
        w.larderSum += given;
    }

    /** kcal shared among this year's farm workers by days worked. Returns what was paid. */
    static long toWorkers(World w, long kcal) {
        long days = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) days += w.farmDays[p];
        if (days == 0 || kcal <= 0) return 0;
        long given = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || w.farmDays[p] == 0) continue;
            long g = kcal * w.farmDays[p] / days;
            int h = meatbox.hardship.Debt.worksFor(w, p);      // half of it goes to a lender, where a debt is worked off
            if (h != NOBODY) { long t = meatbox.hardship.Debt.workOff(w, h, g / 2); w.larder[w.owesTo[h]] += t; w.larder[p] -= t; }
            w.larder[p] += g;
            given += g;
        }
        w.larderSum += given;
        return given;
    }

    // =====================================================================================
    //  YEARLY (2 Jan): land claims, wealth thirds, inequality
    // =====================================================================================
    public static void yearly(World w) {
        claim(w);
        measure(w);
        for (int p = 0; p < w.popHi; p++) w.farmDays[p] = 0;
    }

    /** The household's head: her husband, else the keeper. */
    public static int head(World w, int k) {
        int s = Bonds.spouseOf(w, k);
        return s != NOBODY && w.sex[k] == SEX_F ? s : k;
    }

    /**
     * Yearly, once farming: shares out unclaimed field and orchard land among hearths that want more. With a
     * strong hierarchy the chief wants more and the most prestigious claim first; otherwise the neediest do.
     * When fields are given up, every holding shrinks to fit.
     */
    static void claim(World w) {
        if (!Farming.farms(w)) return;
        long total = (long) (w.fields + w.orchardTiles) * Farming.FIELD_HA * 100;
        long owned = 0;
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) owned += w.land[p];
        if (owned > total && owned > 0) {                      // fields given up: every holding shrinks
            for (int p = 0; p < w.popHi; p++) if (w.alive[p] && w.land[p] > 0) w.land[p] = (int) ((long) w.land[p] * total / owned);
            return;
        }
        long free = total - owned;
        if (free <= 0) return;
        int hier = Culture.us(w, Culture.C_HIER);
        int lead = Status.leader(w);
        int hi = w.popHi;
        long[] hold = new long[hi];
        for (int p = 0; p < hi; p++) if (w.alive[p]) hold[w.hearth[p]] += w.land[p];
        java.util.List<int[]> heads = new java.util.ArrayList<>();     // {keeper, sort key}
        for (int k = 0; k < hi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            long want = (long) w.hhSize[k] * FIELD_HA_PER_PERSON * 10;
            int h = head(w, k);
            if (h == lead && hier > 128) want += want * CHIEF_LAND_X * (hier - 128) / 127;
            if (hold[k] >= want) continue;
            int key = hier > 128 ? w.prestige[h] : (int) (10000 - hold[k] * 10000 / Math.max(1, want));
            heads.add(new int[] {k, key, (int) (want - hold[k])});
        }
        heads.sort((a, b) -> b[1] != a[1] ? Integer.compare(b[1], a[1]) : Integer.compare(a[0], b[0]));
        for (int[] e : heads) {
            if (free <= 0) break;
            int take = (int) Math.min(free, e[2]);
            w.land[head(w, e[0])] += take;
            free -= take;
            w.landClaims++;
        }
    }

    /** Wealth thirds of hearths (per mouth), wealth and land Gini over hearths, landless share. */
    public static void measure(World w) {
        long landV = landKcal100(w);
        int hi = w.popHi;
        long[] wl = new long[hi], ld = new long[hi];
        for (int p = 0; p < hi; p++) {
            if (!w.alive[p]) continue;
            int k = w.hearth[p];
            wl[k] += wealth(w, p, landV);
            ld[k] += w.land[p];
        }
        int n = 0, landless = 0;
        long[] a = new long[hi], b = new long[hi];
        int[] keepers = new int[hi];
        for (int k = 0; k < hi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            a[n] = wl[k]; b[n] = ld[k]; keepers[n] = k;
            if (ld[k] == 0) landless++;
            n++;
        }
        if (n == 0) return;
        w.giniWealth = gini(a, n);
        w.giniLand = Farming.farms(w) ? gini(b, n) : 0;
        w.landlessPct = Farming.farms(w) ? landless * 100 / n : 0;
        // thirds by wealth per mouth
        Integer[] idx = new Integer[n];
        double[] per = new double[n];
        for (int i = 0; i < n; i++) { idx[i] = i; per[i] = (double) a[i] / Math.max(1, w.hhSize[keepers[i]]); }
        java.util.Arrays.sort(idx, (x, y) -> per[x] != per[y] ? Double.compare(per[x], per[y]) : Integer.compare(x, y));
        byte[] tierOf = new byte[hi];
        long mouths = 0, seen = 0;
        for (int i = 0; i < n; i++) mouths += w.hhSize[keepers[i]];
        for (int i = 0; i < n; i++) {
            int k = keepers[idx[i]];
            tierOf[k] = (byte) Math.min(2, seen * 3 / Math.max(1, mouths));
            seen += w.hhSize[k];
        }
        for (int p = 0; p < hi; p++) if (w.alive[p]) w.tier[p] = tierOf[w.hearth[p]];
    }

    /** Gini x1000 of the first n values. */
    public static int gini(long[] v, int n) {
        long[] s = java.util.Arrays.copyOf(v, n);
        java.util.Arrays.sort(s);
        double sum = 0, cum = 0;
        for (int i = 0; i < n; i++) { sum += s[i]; cum += (double) (i + 1) * s[i]; }
        if (sum <= 0) return 0;
        return (int) Math.round(1000 * (2 * cum / (n * sum) - (n + 1.0) / n));
    }

    // =====================================================================================
    //  MARRIAGE (Bonds.marry): a start of food; bride price; a son's share of land
    // =====================================================================================
    public static void married(World w, int woman, int man) {
        if (Hearths.OFF) return;
        int old = w.hearth[woman];                             // this morning: her mother's (or her own)
        if (old != woman && w.alive[old]) {
            long start = Math.min(w.larder[old] / Math.max(2, w.hhSize[old]) * 2, (long) START_FOOD_DAYS * 2 * RATION);
            Hearths.move(w, old, woman, start);
            if (start > 0) w.dowries++;
        }
        boolean patri = Culture.us(w, Culture.C_PATRI) >= 128;
        if (!patri || !Farming.farms(w)) return;
        // bride price: the groom, else his father, pays the bride's father (else her mother)
        int to = w.livingFather(woman);
        if (to == NOBODY) to = w.livingMother(woman);
        if (to == NOBODY) to = old;
        int y = years(w.age[woman]);
        long sheep = (long) BRIDE_SHEEP * 1000 * (y <= 18 ? 100 : Math.max(50, 100 - (y - 18) * 8)) / 100;
        if (w.wives[man] > 1) sheep = sheep * 3 / 2;          // a second wife costs more
        int[] payers = {man, w.livingFather(man)};
        long left = sheep;
        for (int pay : payers) {
            if (pay == NOBODY || left <= 0) continue;
            long t = Math.min(left, w.herdSh[pay]);
            w.herdSh[pay] -= t; w.herdSh[to] += t; left -= t;
        }
        long kcal = left * SHEEP_KCAL / 1000;                   // the rest in grain
        for (int pay : payers) {
            if (pay == NOBODY || kcal <= 0) continue;
            int k = w.hearth[pay];
            long t = Math.min(kcal, w.larder[k] / 2);
            Hearths.move(w, k, to, t);
            kcal -= t;
        }
        long paid = sheep * SHEEP_KCAL / 1000 - kcal;
        if (paid > 0) { w.bridePrices++; w.bridePriceKcal += paid; }
        // a son setting up house gets his share of his father's land (where land is split among sons)
        int f = w.livingFather(man);
        if (f != NOBODY && w.land[f] > 0 && Culture.us(w, Culture.C_HIER) <= 160) {
            int sons = 1;
            for (int q = 0; q < w.popHi; q++) if (w.alive[q] && q != man && w.sex[q] == SEX_M && w.isChildOf(q, f) && w.land[q] == 0) sons++;
            int part = w.land[f] / (sons + 1);
            w.land[f] -= part; w.land[man] += part;
        }
    }

    // =====================================================================================
    //  DEATH AND LEAVING: who inherits
    // =====================================================================================
    public static void died(World w, int p) {
        if (Hearths.OFF) return;
        int t = w.tier[p];
        w.tierDeaths[t]++;
        if (w.cause[p] == Catalogue.STARVATION.id) w.tierHunger[t]++;
        pass(w, p);
    }

    /** p died or left: their larder, land and herd share pass on (pass()). */
    public static void left(World w, int p) {
        if (Hearths.OFF) return;
        pass(w, p);
    }

    /**
     * Inheritance: the larder goes to the spouse, else the hearth's oldest, else kin. Land and herd shares go to the
     * heirs (heirs()): under strong hierarchy the eldest son takes all the land and half the herd; otherwise
     * they share equally. With no heirs the land falls free.
     */
    static void pass(World w, int p) {
        boolean any = w.larder[p] > 0 || w.land[p] > 0 || w.herdSh[p] > 0;
        // the food: to the spouse, else the hearth's oldest member, else the kin
        if (w.larder[p] > 0) {
            int to = Bonds.spouseOf(w, p);
            if (to == NOBODY && w.hearth[p] == p) {
                for (int q = 0; q < w.popHi; q++)
                    if (w.alive[q] && q != p && w.hearth[q] == p && (to == NOBODY || w.age[q] > w.age[to])) to = q;
            }
            if (to == NOBODY) to = heirs(w, p, false)[0];
            if (to != NOBODY && to != p) { w.larder[to] += w.larder[p]; }
            else w.larderSum -= w.larder[p];                   // nobody: back into the common pot
            w.larder[p] = 0;
        }
        if (w.hearth[p] == p) {                                // the rest of today, the household eats at the heir's
            int to = Bonds.spouseOf(w, p);
            if (to == NOBODY) for (int q = 0; q < w.popHi; q++)
                if (w.alive[q] && q != p && w.hearth[q] == p && (to == NOBODY || w.age[q] > w.age[to])) to = q;
            if (to != NOBODY) {
                int t = w.hearth[to] != p && w.alive[w.hearth[to]] ? w.hearth[to] : to;   // a husband: his first wife's hearth
                if (t != to) { w.larder[t] += w.larder[to]; w.larder[to] = 0; }
                for (int q = 0; q < w.popHi; q++) if (w.alive[q] && q != p && w.hearth[q] == p) w.hearth[q] = (char) t;
                if (t == to) {
                    w.hearth[to] = (char) to;
                    w.hhQ[to] = w.hhQ[p]; w.hhFert[to] = w.hhFert[p]; w.hhSize[to] = w.hhSize[p]; w.hhNeed[to] = w.hhNeed[p];
                }
            }
        }
        if (!meatbox.market.Market.OFF) {                       // their things: to the spouse, else the first heir
            int to = Bonds.spouseOf(w, p);
            meatbox.market.Market.pass(w, p, to != NOBODY ? to : heirs(w, p, false)[0]);
        }
        if (!meatbox.hardship.Hardship.OFF) {
            int to = Bonds.spouseOf(w, p);
            meatbox.hardship.Debt.pass(w, p, to != NOBODY ? to : heirs(w, p, false)[0]);
        }
        if (w.savings[p] > 0 || w.loan[p] > 0 || w.fee[p] > 0) meatbox.education.Money.pass(w, p, heirs(w, p, false));
        if (w.land[p] == 0 && w.herdSh[p] == 0) return;
        int[] h = heirs(w, p, true);
        int n = 0;
        while (n < h.length && h[n] != NOBODY) n++;
        if (n == 0) { w.land[p] = 0; w.herdSh[p] = 0; return; }     // land falls free; the herd goes to the others' shares
        boolean primo = Culture.us(w, Culture.C_HIER) > 160 && w.sex[h[0]] == SEX_M && w.isChildOf(h[0], p);
        if (primo) {
            w.land[h[0]] += w.land[p];
            long half = w.herdSh[p] / 2;
            w.herdSh[h[0]] += half;
            long rest = w.herdSh[p] - half;
            for (int i = 0; i < n; i++) w.herdSh[h[i]] += rest / n;
        } else {
            for (int i = 0; i < n; i++) {
                w.land[h[i]] += w.land[p] / n + (i == 0 ? w.land[p] % n : 0);
                w.herdSh[h[i]] += w.herdSh[p] / n;
            }
        }
        w.land[p] = 0; w.herdSh[p] = 0;
        if (any) w.inheritances++;
    }

    /** p's heirs, eldest first (up to 8; NOBODY-padded). Estate: sons (or all children), spouse, siblings. */
    static int[] heirs(World w, int p, boolean estate) {
        int[] out = new int[8];
        java.util.Arrays.fill(out, NOBODY);
        boolean patri = Culture.us(w, Culture.C_PATRI) >= 128;
        java.util.List<Integer> kids = new java.util.ArrayList<>(), sibs = new java.util.ArrayList<>();
        for (int q = 0; q < w.popHi; q++) {
            if (!w.alive[q] || q == p) continue;
            if (w.isChildOf(q, p)) { if (!estate || !patri || w.sex[q] == SEX_M) kids.add(q); }
            else if (w.sameMother(p, q) || (w.dadSerial[p] != 0 && w.dadSerial[p] == w.dadSerial[q])) sibs.add(q);
        }
        java.util.List<Integer> pick = kids;
        if (pick.isEmpty()) {
            int s = Bonds.spouseOf(w, p);
            if (s != NOBODY) { out[0] = s; return out; }
            pick = sibs;
        }
        pick.sort((a, b) -> w.age[b] != w.age[a] ? Integer.compare(w.age[b], w.age[a]) : Integer.compare(a, b));
        for (int i = 0; i < Math.min(8, pick.size()); i++) out[i] = pick.get(i);
        return out;
    }

    /** Whole years in d days. */
    static int years(int d) { return meatbox.core.Config.years(d); }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    public static String report(World w) {
        if (Hearths.OFF) return "";
        measure(w);
        StringBuilder sb = new StringBuilder();
        int hearths = 0, biggest = 0;
        for (int k = 0; k < w.popHi; k++) if (w.alive[k] && w.hearth[k] == k) { hearths++; biggest = Math.max(biggest, w.hhSize[k]); }
        long pot = Hearths.pot(w);
        sb.append(String.format("%nHOUSEHOLDS%n"));
        sb.append(String.format("hearths: %d (%.1f people each, biggest %d); food in larders %d days a head, in the common pot %d%n",
                hearths, w.popCount / (double) Math.max(1, hearths), biggest,
                w.larderSum / RATION / Math.max(1, w.popCount), Math.max(0, pot) / RATION / Math.max(1, w.popCount)));
        long meat = w.sharedMeat + w.keptMeat;
        sb.append(String.format("sharing: meat %d %% shared beyond the hunter's hearth, %d %% of plant food; common pot shared out %dk person-days%n",
                meat == 0 ? 0 : w.sharedMeat * 100 / meat, w.gathered == 0 ? 0 : w.sharedPlant * 100 / Math.max(1, w.gathered), w.potShared / RATION / 1000));
        sb.append(String.format("feasts: %d, giving away %dk person-days of food; %dk person-days rotted in overfull larders%n", w.feasts, w.feastKcal / RATION / 1000, w.rotKcal / RATION / 1000));
        sb.append(String.format("asking: %d asks, %d answered with food (%dk person-days), %d refused; %d trips to gift partners in other bands (%dk person-days)%n",
                w.asks, w.gifts, w.gaveKcal / RATION / 1000, w.refusals, w.bandGifts, w.bandGiftKcal / RATION / 1000));
        sb.append(String.format("property: wealth Gini %.2f, land Gini %.2f, %d %% of households without land; %d land claims, %d inheritances, %d bride prices (%dk person-days), %d brides given food by their mothers%n",
                w.giniWealth / 1000.0, w.giniLand / 1000.0, w.landlessPct, w.landClaims, w.inheritances, w.bridePrices, w.bridePriceKcal / RATION / 1000, w.dowries));
        sb.append("by wealth third (poor / middling / rich): deaths per 1,000 a year ");
        for (int t = 0; t < 3; t++) sb.append(String.format("%s%.1f", t == 0 ? "" : " / ", w.tierDeaths[t] * 1000.0 / Math.max(1, w.tierYears[t] / 365.0)));
        sb.append("; hunger deaths ");
        for (int t = 0; t < 3; t++) sb.append(t == 0 ? "" : " / ").append(w.tierHunger[t]);
        sb.append('\n');
        sb.append(meatbox.society.Repute.report(w));
        return sb.toString();
    }
}
