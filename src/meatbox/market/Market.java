package meatbox.market;

import meatbox.build.Research;
import meatbox.build.Settlement;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.education.Money;
import meatbox.household.Hearths;
import meatbox.knowledge.Ages;
import meatbox.land.Farming;
import meatbox.society.Bonds;
import meatbox.society.Society;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  MARKET  -  prices, market days, and merchants.
 * =============================================================================
 *  From coinage on (education/Money.on), every seventh day is market day. The
 *  unit is Money's: thousandths of a labourer's day's pay. Every coin a buyer
 *  spends is one a seller gets, or it leaves town with a merchant.
 *
 *  THE PRICE OF FOOD (w.foodPrice, for one grown person's day's food):
 *    usual price   FOOD_PCT of a day's pay by age, dear for most of history
 *    today's       the usual one times scarcity(): how far the town's stores
 *                  fall short of what it needs until the next harvest
 *                  [src: King and Davenant 1699: a harvest 10, 20, 30, 40, 50 %
 *                  short raised the price of corn 30, 80, 160, 280, 450 %]
 *    It moves a quarter of the way each market day.
 *
 *  FOOD
 *    households with more than they need until the harvest offer the rest;
 *    those with under BUY_DAYS of food buy up to TO_DAYS, with the week's food
 *    money (WAGE_PCT of their income) and then their savings.
 *    merchants from outside sell when the town's price is over the region's plus
 *    the carriage, and buy up what is left over when it is well under it. How
 *    much they can move, and how dear carriage is, follows Techs.FX_TRADE:
 *    pack animals bring little, a railway ends local famine for those who can pay
 *    [src~ Burgess and Donaldson 2010 on India's railways and famines].
 *
 *  WARES (Wares.ALL): each workplace with someone at work in it makes one ware
 *  that is wanted most for its price; merchants bring what nobody here makes. A
 *  household spends up to SPEND_PCT % of its savings, needs first. Things wear
 *  out, burn with the house (Disasters), and pass to the heirs.
 *    a price goes up when a ware sells out and down when it is left standing.
 *
 *  WHAT THEY DO: blankets keep people warm; soap makes a household catch less by
 *  dirty hands [src~ handwashing cuts diarrhoea by about 30 %, Ejemot-Nwadiaro et
 *  al., Cochrane review]; comforts ease the mind a little; luxuries bring standing.
 *
 *  Random numbers: w.mktRng only. -Dmeatbox.market=off : no market or Exotics.
 */
public final class Market {
    private Market() {}

    public static final boolean OFF = "off".equals(System.getProperty("meatbox.market")) || Hearths.OFF;

    static final int UNIT = 1000;                     // a labourer's day's pay (Money.UNIT)
    static final int DAY = 7;                         // days between market days
    /** Usual price of a person's food for a day, % of a day's pay, by age (Eras). [guess] from real wages: a family's food took most of a labourer's pay before 1800 [src~ Allen 2001], about a tenth now. */
    static final int[] FOOD_PCT = {25, 25, 25, 25, 25, 25, 25, 22, 20, 22, 18, 20, 18, 12, 9, 6, 4, 4};
    static final int[] KING = {100, 130, 180, 260, 380, 550};   // [src] price, % of usual, at 0, 10 .. 50 % short
    static final int CHEAPEST = 60;                   // [guess] a glut never takes it lower than this % of usual
    static final int BUY_DAYS = 25, TO_DAYS = 40;     // [tune] a household buys when it has under 25 days of food, up to 40
    static final int WAGE_PCT = 50;                   // [guess] of a family's income it can spend on food; Money.month has already taken it as living costs
    static final int SPEND_PCT = 12;                  // [guess] of savings on wares, a market day
    static final int[] PUT_BY = {0, 40, 250};         // [tune] days' pay a head a family keeps in hand before it buys needs, comforts, luxuries
    static final int CARRY_DAYS = 3;                  // [tune] days of the town's food merchants can bring on a market day, at FX_TRADE 100
    static final int CARRIAGE = 80;                   // [guess] % added to the price by carriage, at FX_TRADE 100
    static final int MARKUP = 60;                     // [guess] % on wares brought from outside, at FX_TRADE 100

    /** Is there a market here? */
    public static boolean on(World w) { return !OFF && Money.on(w) && w.day > 365; }   // a town started late first needs a year to earn

    /** Daily: Exotics once a month; on market day, prices, food, wares; monthly, what things do. */
    public static void day(World w) {
        if (OFF || w.popCount == 0) return;
        if (w.day % 30 == 21 && !Money.on(w)) Exotics.month(w);                    // with coin, such things are merchants' wares
        if (!on(w)) return;
        if (w.day % 30 == 22) wear(w);
        if (w.day % DAY != 3) return;
        w.marketDays++;
        price(w);
        food(w);
        make(w);
        shop(w);
    }

    // =====================================================================================
    //  THE PRICE OF FOOD
    // =====================================================================================
    /** The usual price of one person's food for a day. */
    public static int usual(World w) { return UNIT * FOOD_PCT[Ages.us(w)] / 100; }

    /** Price as % of usual when stores cover `havePct` % of what is needed until the harvest. */
    public static int scarcity(int havePct) {
        if (havePct >= 100) return Math.max(CHEAPEST, 100 - (havePct - 100) / 4);
        int s = 100 - Math.max(0, havePct), i = s / 10;
        if (i >= 5) return KING[5] + (s - 50) * 10;                            // beyond King's table: on at the same slope [guess]
        return KING[i] + (KING[i + 1] - KING[i]) * (s % 10) / 10;
    }

    /** Days of food people here want in hand today: until the next harvest and the reserve they mean to keep (Hardship); foragers 20. */
    static int wantDays(World w) {
        if (!Farming.farms(w)) return 20;
        return (HARVEST_DAY - w.day % 365 + 365) % 365 + (meatbox.hardship.Hardship.OFF ? 30 : meatbox.hardship.Hardship.reserveDays(w));
    }

    /** What a person's food costs outside, merchants' carriage left out: the usual price in good and bad years. */
    static int outside(World w) { return Math.max(1, usual(w) * w.outsideFood / 100); }

    /** Merchants' reach: 100 on foot, more with carts, ships, railways, lorries and a market place. */
    static int reach(World w) {
        int r = Math.max(100, w.fx[Techs.FX_TRADE]);
        return r * (100 + w.wBonus[Structures.W_TRADE]) / 100;
    }

    /** Moves today's price a quarter of the way to what stores and the season call for. */
    static void price(World w) {
        int days = !Farming.farms(w) || meatbox.hardship.Hardship.OFF ? wantDays(w) : meatbox.hardship.Hardship.toHarvest(w) + 30;
        long need = (long) w.popCount * RATION * days;
        int have = (int) Math.min(400, w.food * 100 / Math.max(1, need));
        int want = usual(w) * scarcity(have) / 100;
        if (meatbox.law.Laws.made(w, meatbox.law.Laws.PRICE)) want = Math.min(want, usual(w) * (150 + 4 * (100 - meatbox.law.Laws.effect(w, meatbox.law.Laws.PRICE))) / 100);   // the fair price, as far as it is kept
        w.foodPrice = w.foodPrice == 0 ? want : Math.max(1, w.foodPrice + (want - w.foodPrice) / 4);
        if (w.day % 365 < DAY) w.outsideFood = 75 + w.mktRng.below(31) + w.mktRng.below(31);      // the region's own year: 75 .. 135 % [guess]
        w.priceSum += (long) w.foodPrice * 100 / usual(w);
        w.priceHigh = Math.max(w.priceHigh, w.foodPrice * 100 / usual(w));
        if (w.foodPrice > usual(w) * 3 && w.day - w.dearDay > 365) {
            w.dearDay = w.day;
            w.log("food costs " + w.foodPrice * 10 / usual(w) / 10.0 + " times its usual price");
        }
    }

    // =====================================================================================
    //  FOOD
    // =====================================================================================
    /** Savings by hearth. */
    static long[] savings(World w) {
        long[] v = new long[w.popHi];
        for (int p = 0; p < w.popHi; p++) if (w.alive[p]) v[w.hearth[p]] += w.savings[p];
        return v;
    }

    /** Hungry households buy from those with plenty, then from merchants; merchants buy what nobody wants. */
    static void food(World w) {
        int hi = w.popHi, want = wantDays(w);
        long[] offer = new long[hi], sav = savings(w), wage = new long[hi];
        for (int p = 0; p < hi; p++) if (w.alive[p]) wage[w.hearth[p]] += w.income[p] * WAGE_PCT / 100 * DAY / 365;
        long offered = 0;
        for (int k = 0; k < hi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            offer[k] = Math.max(0, w.larder[k] - (long) Hearths.need(w, k) * Math.max(want, TO_DAYS));
            if (w.foodPrice > usual(w) * 13 / 10) offer[k] = offer[k] * (100 - meatbox.law.Laws.effect(w, meatbox.law.Laws.PRICE) / 2) / 100;   // held back from a market with a price ceiling
            offered += offer[k];
        }
        long cart = (long) w.popCount * RATION * CARRY_DAYS * reach(w) / 100;     // room on the merchants' carts
        int inPrice = outside(w) * (100 + CARRIAGE * 100 / reach(w)) / 100, outPrice = outside(w) * 100 / (100 + CARRIAGE * 100 / reach(w));
        int from = w.mktRng.below(Math.max(1, hi)), seller = from;
        for (int i = 0; i < hi; i++) {
            int k = (from + i) % hi;
            if (!w.alive[k] || w.hearth[k] != k) continue;
            long need = Hearths.need(w, k);
            if (w.larder[k] >= need * BUY_DAYS) continue;
            long gap = need * TO_DAYS - w.larder[k];
            w.foodWanted += gap;
            // neighbours first, unless the merchant is cheaper
            for (int turn = 0; turn < 2 && gap >= RATION; turn++) {
                boolean merchant = (turn == 0) == (inPrice < w.foodPrice);
                int price = merchant ? inPrice : w.foodPrice;
                long can = Math.min(gap, (sav[k] + wage[k]) / Math.max(1, price) * RATION);
                if (can < RATION) { w.tooPoor += gap; break; }
                if (merchant) {
                    long got = Math.min(can, cart);
                    if (got < RATION) continue;
                    long cost = got * price / RATION;
                    pay(w, k, cost, sav, wage);
                    cart -= got; gap -= got;
                    w.food += got;
                    Hearths.give(w, k, got);
                    w.foodIn += got; w.coinOut += cost;
                } else {
                    for (int n = 0; n < hi && can >= RATION && offered > 0; n++) {
                        int s = (seller + n) % hi;
                        if (offer[s] < RATION || s == k) continue;
                        long got = Math.min(can, offer[s]), cost = got * price / RATION;
                        pay(w, k, cost, sav, wage);
                        sav[s] += cost;
                        w.savings[s] += cost;
                        Hearths.move(w, s, k, got);
                        offer[s] -= got; offered -= got; can -= got; gap -= got;
                        w.foodSold += got; w.coinSpent += cost;
                        if (offer[s] < RATION) seller = (s + 1) % hi;
                    }
                }
            }
        }
        if (outPrice <= w.foodPrice || cart <= 0) return;                            // is it worth carting away?
        for (int n = 0; n < hi && cart >= RATION; n++) {
            int s = (seller + n) % hi;
            if (offer[s] < RATION) continue;
            long got = Math.min(cart, offer[s] / 4);                                 // people sell their surplus over weeks, not at once
            if (got < RATION) continue;
            long pay = got * outPrice / RATION;
            w.larder[s] -= got; w.larderSum -= got; w.food -= got;
            w.savings[s] += pay;
            cart -= got;
            w.foodOut += got; w.coinIn += pay;
        }
    }

    /** The household at k pays for food: from the week's food money, then from savings. */
    static void pay(World w, int k, long cost, long[] sav, long[] wage) {
        long now = Math.min(cost, wage[k]);
        wage[k] -= now;
        if (cost > now) { Money.take(w, k, cost - now); sav[k] -= cost - now; }
    }

    // =====================================================================================
    //  WARES
    // =====================================================================================
    /** % of the pre-1800 work a thing takes in age a: machines make them cheap. [guess] from cloth and iron prices */
    static int cheaper(int a) {
        return a < 12 ? 100 : a == 12 ? 60 : a == 13 ? 35 : a == 14 ? 22 : a == 15 ? 14 : 10;
    }

    /** What ware g costs when it is made here and sells as fast as it is made. */
    static int cost(World w, int g) {
        int then = Ages.AGE_OF[Wares.ALL[g].tech()];                             // a modern thing's price is that of its first years
        return Math.max(1, (int) ((long) Wares.ALL[g].price10() * UNIT / 10 * cheaper(Math.max(then, Ages.us(w))) / cheaper(then)));
    }

    /** Can ware g be had today at all: known, and not gone out of use? */
    public static boolean sold(World w, int g) {
        Wares.Ware x = Wares.ALL[g];
        return w.known[x.tech()] && (x.until() == 0 || Research.year(w) < x.until());
    }

    /** How many of ware g the household at k still wants. */
    static int wants(World w, int k, int g) {
        int n = Math.max(1, (Wares.ALL[g].want5() * w.hhSize[k] + 4) / 5);
        return n - own(w, k, g);
    }

    /** How many of ware g the people at hearth k own (kept with the keeper, see settle). */
    public static int own(World w, int k, int g) { return w.wares[k * Wares.N + g]; }

    /** Workplaces fill the stalls: a week's work at what is wanted most and can be made there. */
    static void make(World w) {
        java.util.Arrays.fill(w.wareMade, false);
        for (int b = 0; b < w.bHi; b++) {
            if (!Settlement.standing(w, b) || w.bWorker[b] == NOBODY || w.bed[w.bWorker[b]]) continue;
            int best = -1;
            long bestV = 0;
            for (Wares.Ware x : Wares.ALL) {
                boolean here = false;
                for (int m : x.makers()) here |= m == w.bType[b];
                if (!here || !sold(w, x.id())) continue;
                w.wareMade[x.id()] = true;
                long v = (long) w.warePct[x.id()] * 100 / (100 + w.wareStock[x.id()] * 100L / Math.max(1, w.popCount / 5));   // dear and scarce first
                if (v > bestV) { bestV = v; best = x.id(); }
            }
            if (best < 0) continue;
            int p = w.bWorker[b];
            w.wareWork[best] += 5L * UNIT * (100 + w.wBonus[Structures.W_CRAFT]) / 100;            // five days at the bench
            int n = (int) Math.min(200, w.wareWork[best] / cost(w, best));
            w.wareWork[best] -= (long) n * cost(w, best);
            w.wareStock[best] += n;
            w.wareMaker[best] = p; w.wareMakerSer[best] = w.serial[p];
            w.waresMade += n;
        }
    }

    /** Today's price of ware g: made here at its going price, or brought from outside with carriage on top. */
    public static int warePrice(World w, int g) {
        int c = cost(w, g);
        return w.wareStock[g] > 0 || w.wareMade[g] ? Math.max(1, c * w.warePct[g] / 100) : c * (100 + MARKUP * 100 / reach(w)) / 100;
    }

    /** Households go round the stalls, needs first; the prices of what is made here follow what sold. */
    static void shop(World w) {
        settle(w);
        int hi = w.popHi;
        int[] soldN = new int[Wares.N], missed = new int[Wares.N];
        long[] sav = savings(w), left = new long[hi];
        int from = w.mktRng.below(Math.max(1, hi));
        long carts = (long) w.popCount * UNIT * reach(w) / 100;                      // worth of wares merchants bring: a day's pay a head
        for (int k = 0; k < hi; k++) left[k] = sav[k] * SPEND_PCT / 100;
        for (int cls = 0; cls < 3; cls++)
            for (int i = 0; i < hi; i++) {
                int k = (from + i) % hi;
                if (!w.alive[k] || w.hearth[k] != k || left[k] <= 0 || sav[k] < (long) PUT_BY[cls] * UNIT * w.hhSize[k]) continue;
                for (Wares.Ware x : Wares.ALL) {
                    int g = x.id();
                    if (x.cls() != cls || !sold(w, g) || x.price10() >= 1000 && sav[k] < 2L * warePrice(w, g)) continue;
                    int n = wants(w, k, g), price = warePrice(w, g);
                    if (price > left[k] && sav[k] >= 3L * price) left[k] = price;     // a big thing is saved up for
                    n = (int) Math.min(n, left[k] / price);
                    if (n <= 0) continue;
                    boolean local = w.wareStock[g] > 0 || w.wareMade[g];
                    if (local && w.wareStock[g] < n) { missed[g] += n - w.wareStock[g]; n = w.wareStock[g]; }
                    if (!local) n = (int) Math.min(n, carts / price);
                    if (n <= 0) continue;
                    long pay = Money.take(w, k, (long) n * price);
                    left[k] -= pay; sav[k] -= pay;
                    w.wares[k * Wares.N + g] = (short) Math.min(999, w.wares[k * Wares.N + g] + n);
                    w.waresSold += n;
                    if (local) {
                        w.wareStock[g] -= n; soldN[g] += n;
                        int m = w.wareMaker[g];
                        if (w.alive[m] && w.serial[m] == w.wareMakerSer[g]) { w.savings[m] += pay; w.coinSpent += pay; }
                        else w.coinOut += pay;                                       // the maker is gone: their buyer pays the estate, elsewhere
                    } else { carts -= pay; w.coinOut += pay; w.waresIn += n; }
                    if (cls == Wares.LUXURY && !Society.OFF) show(w, k, pay);
                }
            }
        for (int g = 0; g < Wares.N; g++) {
            if (missed[g] > 0) w.warePct[g] = Math.min(300, w.warePct[g] + 5);
            else if (w.wareStock[g] > soldN[g] * 4 + 4) w.warePct[g] = Math.max(50, w.warePct[g] - 4);
        }
    }

    /** A luxury is talked about: the head of the house gains a little standing. */
    static void show(World w, int k, long pay) {
        int s = Bonds.spouseOf(w, k), h = s == NOBODY ? k : s;
        w.prestige[h] = (char) Math.min(HP_MAX, w.prestige[h] + Math.min(60, pay / UNIT));
    }

    /** Everyone's things are kept at the hearth they eat at. */
    static void settle(World w) {
        for (int p = 0; p < w.popHi; p++) {
            int k = w.hearth[p];
            if (!w.alive[p] || k == p) continue;
            for (int g = 0; g < Wares.N; g++) {
                int n = w.wares[p * Wares.N + g];
                if (n == 0) continue;
                w.wares[k * Wares.N + g] = (short) Math.min(999, w.wares[k * Wares.N + g] + n);
                w.wares[p * Wares.N + g] = 0;
            }
        }
    }

    /** Monthly: things wear out; a home with comforts is easier on the mind. */
    static void wear(World w) {
        settle(w);
        Rng r = w.mktRng;
        for (int k = 0; k < w.popHi; k++) {
            if (!w.alive[k] || w.hearth[k] != k) continue;
            for (Wares.Ware x : Wares.ALL) {
                int at = k * Wares.N + x.id(), n = w.wares[at];
                if (n == 0) continue;
                int per = x.life() * 12;
                n -= n / per + (r.below(per) < n % per ? 1 : 0);
                w.wares[at] = (short) Math.max(0, n);
            }
        }
        for (int p = 0; p < w.popHi; p++)
            if (w.alive[p]) w.stress[p] -= w.stress[p] * comfort(w, p) / 2000;         // [guess] up to 5 % a month
    }

    // =====================================================================================
    //  WHAT THINGS DO (read elsewhere)
    // =====================================================================================
    /** 0..100: how much of what is on sale today p's household has. */
    public static int comfort(World w, int p) {
        if (!on(w)) return 0;
        int k = w.hearth[p], have = 0, all = 0;
        for (Wares.Ware x : Wares.ALL) {
            if (!sold(w, x.id())) continue;
            all++;
            if (own(w, k, x.id()) > 0) have++;
        }
        return all == 0 ? 0 : have * 100 / all;
    }

    /** Extra warmth of p's bed and stove, hundredths of a degree (PersonDay). */
    public static int warmth(World w, int p) {
        if (OFF) return 0;
        int k = w.hearth[p];
        return (own(w, k, Wares.BLANKET) * 5 >= Wares.ALL[Wares.BLANKET].want5() * Math.max(1, w.hhSize[k]) ? 100 : 0)   // [guess] a blanket each: 1 C over the day
                + (own(w, k, Wares.STOVE) > 0 ? 100 : 0);
    }

    /** % of the usual chance that q catches a dirty-hands infection. */
    public static int hands(World w, int q) { return !OFF && own(w, w.hearth[q], Wares.SOAP) > 0 ? 80 : 100; }   // [src~] less than the review's 30 %, as few washed every time

    // =====================================================================================
    //  THINGS CHANGE HANDS
    // =====================================================================================
    /** A new person owns nothing. */
    public static void clear(World w, int p) {
        java.util.Arrays.fill(w.wares, p * Wares.N, (p + 1) * Wares.N, (short) 0);
        java.util.Arrays.fill(w.exo, p * Exotics.N, (p + 1) * Exotics.N, (byte) 0);
    }

    /** p died or left: their things go to `heir` (NOBODY = lost). */
    public static void pass(World w, int p, int heir) {
        for (int g = 0; g < Wares.N; g++) {
            int n = w.wares[p * Wares.N + g];
            if (n > 0 && heir != NOBODY) w.wares[heir * Wares.N + g] = (short) Math.min(999, w.wares[heir * Wares.N + g] + n);
            w.wares[p * Wares.N + g] = 0;
        }
        Exotics.pass(w, p, heir);
    }

    /** p's house burned down: half of what the household owned is lost. */
    public static void burned(World w, int p) {
        int k = w.hearth[p];
        for (int g = 0; g < Wares.N; g++) w.wares[k * Wares.N + g] /= 2;
    }

    // =====================================================================================
    //  REPORT
    // =====================================================================================
    /** The market section of the report: "" while there is none. */
    public static String report(World w) {
        if (OFF) return "";
        StringBuilder sb = new StringBuilder(Exotics.report(w));
        if (!on(w) || w.marketDays == 0) return sb.toString();
        double meals = 1.0 / RATION;
        sb.append(String.format("%nMARKET (prices in days of a labourer's pay)%na person's food for a day costs %.2f, %d %% of the usual price (on average %d %%, at its highest %d %%)%n",
                w.foodPrice / (double) UNIT, w.foodPrice * 100L / usual(w), w.priceSum / w.marketDays, w.priceHigh));
        sb.append(String.format("  person-days of food: %,.0f sold between households, %,.0f brought by merchants, %,.0f sold to them; %d %% of what the hungry wanted was beyond their purse%n",
                w.foodSold * meals, w.foodIn * meals, w.foodOut * meals, w.foodWanted == 0 ? 0 : w.tooPoor * 100 / w.foodWanted));
        sb.append(String.format("  %,d wares bought, %,d of them from outside; %,d made here%n  ", w.waresSold, w.waresIn, w.waresMade));
        int hh = 0;
        for (int k = 0; k < w.popHi; k++) if (w.alive[k] && w.hearth[k] == k) hh++;
        String sep = "";
        for (Wares.Ware x : Wares.ALL) {
            if (!sold(w, x.id())) continue;
            int n = 0;
            for (int k = 0; k < w.popHi; k++) if (w.alive[k] && w.hearth[k] == k && own(w, k, x.id()) > 0) n++;
            sb.append(sep).append(x.name()).append(String.format(" %.1f (%d %% of homes)", warePrice(w, x.id()) / (double) UNIT, n * 100 / Math.max(1, hh)));
            sep = ", ";
        }
        return sb.append('\n').toString();
    }

    /** What p's household owns, for their page: "" if nothing. */
    public static String person(World w, int p) {
        if (OFF || !w.alive[p]) return "";
        StringBuilder sb = new StringBuilder(Exotics.person(w, p));
        int k = w.hearth[p];
        String sep = "Owns at home: ";
        for (Wares.Ware x : Wares.ALL) {
            int n = own(w, k, x.id());
            if (n == 0) continue;
            sb.append(sep).append(x.name()).append(n > 1 ? " x" + n : "");
            sep = ", ";
        }
        return sep.equals(", ") ? sb.append('\n').toString() : sb.toString();
    }
}
