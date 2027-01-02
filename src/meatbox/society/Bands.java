package meatbox.society;

import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.knowledge.Know;
import meatbox.land.Region;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  BANDS  -  the neighbouring groups as living societies, and our own band splitting.
 * =============================================================================
 *  Each neighbouring band has a place (km from our camp), a head count, a
 *  culture, a faith, a people, feelings toward us and every other band, and an
 *  overlord if it pays tribute. Their people are counted, not simulated one by
 *  one; ours are. (A band that splits off from us takes real people with it.)
 *
 *  GROWTH: each band grows toward what its land carries, which rises with how
 *  food is got (the tribe's FX_FORAGE: farming carries many more) and falls
 *  when others crowd the same land. Hungry bands shrink; now and then an
 *  epidemic cuts one down [src~ forager growth ~0.1-0.5 %/yr long-run, but
 *  boom and bust: Hill & Hurtado 1996, Page et al. 2016].
 *
 *  FISSION: a group bigger than its customs can hold splits [src~ Dunbar's ~150;
 *  Bandy 2004: villages without leaders split at ~100-300]. More hierarchy (C_HIER)
 *  and more food per hectare let a group grow bigger before it splits. Our own
 *  band splits along its quarrels: a man of standing who is at odds with the
 *  leader leads his household, his close kin and his friends away to found a
 *  new band. Old quarrels go with them, so daughter bands are often enemies.
 *
 *  ENDING: a band under 6 people joins a friendly neighbour or scatters; war can
 *  end one sooner (War).
 *
 *  THE LAND (land/Region): every band lives somewhere on the 320 km regional
 *  map. What its range feeds depends on the ground there (rivers, coasts and
 *  floodplain feed most; uplands and mountains little) and on how the band
 *  itself gets food: a band that farms (its own know-how, not ours) gets more
 *  from ground that takes crops. Bands settle, split and move toward land that
 *  feeds more and is less crowded, never into the sea or a lake. Distances
 *  between groups are walking distances: mountains, marsh and water lie
 *  between some neighbours, so they meet, marry and fight less.
 */
public final class Bands {
    private Bands() {}

    static final int CARRY = 45;                 // [src~] people one band's range feeds by foraging
    static final int SPLIT_US = 150;             // [src~ Dunbar] our band splits above this ...
    static final int SPLIT_BAND = 120;           // ... a neighbour band above this ...
    static final int SPLIT_HIER_FROM = 100;      // hierarchy above this (headmen, then chiefs) ...
    static final int SPLIT_HIER_PER = 80;        // ... adds 100 % to the split size per this many points [src~ Johnson 1982 scalar stress]
    static final int MIN_FACTION = 15;           // a faction smaller than this stays
    static final int EPIDEMIC_PCT = 3;           // [tune] a band's yearly chance of a deadly epidemic

    /** km on foot between groups (g or h = -1 is us, at 0,0): longer over hills, marsh, water and mountains (Region.travelKm). */
    public static int distKm(World w, int g, int h) {
        int gx = g < 0 ? 0 : w.bandX[g], gy = g < 0 ? 0 : w.bandY[g];
        int hx = h < 0 ? 0 : w.bandX[h], hy = h < 0 ? 0 : w.bandY[h];
        return Region.travelKm(w, gx, gy, hx, hy);
    }

    /** km between groups as the crow flies (for how much land they share). */
    public static int crowKm(World w, int g, int h) {
        int gx = g < 0 ? 0 : w.bandX[g], gy = g < 0 ? 0 : w.bandY[g];
        int hx = h < 0 ? 0 : w.bandX[h], hy = h < 0 ? 0 : w.bandY[h];
        return (int) Math.hypot(gx - hx, gy - hy);
    }

    static final int FARMING = Techs.BY_KEY.get("farming").id;

    /** Band b learns tech t and whatever it builds on (from newcomers who already do it). */
    static void takeUp(World w, int b, int t) {
        if (t < 0 || w.bandKnow[b * Know.N + t]) return;
        for (int n : Techs.ALL.get(t).needIds) takeUp(w, b, n);
        w.bandKnow[b * Know.N + t] = true;
    }

    /** How band b gets food: the best Techs.FX_FORAGE it knows (100 = foraging; farming 150 and up). */
    public static int foodFx(World w, int b) {
        int fx = 100;
        for (Techs.Tech t : Techs.ALL)
            if (t.fx[Techs.FX_FORAGE] > fx && w.bandKnow[b * Know.N + t.id]) fx = t.fx[Techs.FX_FORAGE];
        return fx;
    }

    /** How far people travel to meet, fight or trade: farther with horses, boats, roads. */
    public static int reachKm(World w) {
        int r = 60;
        r = r * Math.max(100, w.fx[Techs.FX_TRAVEL]) / 100;   // boats, horses, railways, cars
        return Math.min(400, r);
    }

    /** Band b's name: its own label if it has one, else the made-up one. */
    public static String name(World w, int b) { return w.bandLabel[b] != null ? w.bandLabel[b] : Neighbours.bandName(w, b); }

    /** How far a war party walks to strike: a day or two on foot, farther with horses and roads. */
    public static int strikeKm(World w) { return Math.min(150, 40 * Math.max(100, w.fx[Techs.FX_TRAVEL]) / 100); }

    static final int REGION_KM = 150;           // the region the sim follows: bands stay within this of our camp

    /** Clamps a km offset to the regional map. */
    static int clampKm(int v) { return Math.max(-REGION_KM, Math.min(REGION_KM, v)); }

    /** People of fighting age in a band (men 15-45, about a quarter of the band). */
    public static int warriors(World w, int b) { return w.bandPop[b] * 24 / 100; }

    // =====================================================================================
    //  START
    // =====================================================================================
    static void start(World w) {
        Rng r = w.socRng;
        w.nBands = NEIGHBOURS;
        for (int b = 0; b < NEIGHBOURS; b++) {
            w.bandAlive[b] = true;
            w.bandParent[b] = -1;
            int[] at = site(w, b, 0, 0, 15, 45, 100, r, 8);              // the best of a few spots 15-45 km off
            w.bandX[b] = (short) at[0];
            w.bandY[b] = (short) at[1];
            w.bandOver[b] = -1;
            w.bandFoodQ[b] = 100;
            w.bandAtt[b] = (short) (1500 + r.below(2000));
            w.usAtt[b] = (short) (1500 + r.below(2000));
            w.bandLabel[b] = Neighbours.bandName(w, b);
        }
        for (int a = 0; a < NEIGHBOURS; a++) for (int b = 0; b < NEIGHBOURS; b++)
            if (a != b) w.bandRel[a * MAX_BANDS + b] = (short) (500 + r.below(2000));
    }

    // =====================================================================================
    //  MONTHLY: growth, hunger
    // =====================================================================================
    static void monthly(World w) {
        Rng r = w.socRng;
        int[] fx = new int[w.nBands];
        for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b]) fx[b] = foodFx(w, b);
        Region.monthly(w, fx, w.fx[Techs.FX_FORAGE]);
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int k = carry(w, b, fx[b]), n = w.bandPop[b];
            w.bandFoodQ[b] = n == 0 ? 100 : Math.min(130, k * 100 / n);
            // a month of births and deaths: ~+0.3 %/month with room, shrinking when short
            int pctx100 = (w.bandFoodQ[b] - 100) * 2 + 4;                // hundredths of a percent a month
            pctx100 = Math.max(-200, Math.min(12, pctx100));             // [src~] at most ~1.5 % a year
            long change = (long) n * pctx100;
            int whole = (int) (change / 10000);
            if (r.below(10000) < Math.abs(change % 10000)) whole += Long.signum(change);
            w.bandPop[b] = Math.max(0, n + whole);
            if (w.bandPop[b] < 6) end(w, b, "dwindled away");
        }
    }

    /** What band b's land feeds now, living as fx says (foodFx). */
    static int carry(World w, int b, int fx) {
        return score(w, b, w.bandX[b], w.bandY[b], fx);
    }

    /**
     * What a band (self) would be fed at (x, y): its range's food (Region.carry),
     * less for every group whose range overlaps it (within 30 km as the crow flies).
     */
    static int score(World w, int self, int x, int y, int fx) {
        int k = Region.carry(w, x, y, fx);
        int crowd = 0;
        for (int c = -1; c < w.nBands; c++) {
            if (c == self || (c >= 0 && !w.bandAlive[c])) continue;
            int cx = c < 0 ? 0 : w.bandX[c], cy = c < 0 ? 0 : w.bandY[c];
            int d = (int) Math.hypot(cx - x, cy - y);
            if (d < 30) crowd += (30 - d) * Math.max(1, War.pop(w, c) / 60);
        }
        return Math.max(10, k * 40 / (40 + crowd));
    }

    /**
     * Where a band (self) settles: the best of a few spots lo..hi km from (x, y),
     * on land and inside the region, by what it would be fed there (score).
     * Falls back to (x, y) itself if no spot tried is land.
     */
    static int[] site(World w, int self, int x, int y, int lo, int hi, int fx, Rng r, int tries) {
        int bx = clampKm(x), by = clampKm(y), best = Integer.MIN_VALUE;
        boolean found = false;
        for (int k = 0; k < tries; k++) {
            double a = r.below(360) * Math.PI / 180;
            int km = lo + r.below(hi - lo + 1);
            int nx = clampKm(x + (int) Math.round(Math.cos(a) * km)), ny = clampKm(y + (int) Math.round(Math.sin(a) * km));
            if (!Region.landAt(w, nx, ny)) continue;
            int s = score(w, self, nx, ny, fx);
            if (s > best) { best = s; bx = nx; by = ny; found = true; }
        }
        if (!found && !Region.landAt(w, bx, by)) { bx = 0; by = 0; }   // nowhere dry: by our camp
        return new int[] {bx, by};
    }

    // =====================================================================================
    //  YEARLY: epidemics, splitting, moving, leaders
    // =====================================================================================
    static void yearly(World w) {
        Rng r = w.socRng;
        Region.yearly(w);
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            if (r.below(100) < EPIDEMIC_PCT) {
                int lost = w.bandPop[b] * (5 + r.below(25)) / 100;
                w.bandPop[b] -= lost;
                if (lost >= 10 && lost * 8 >= w.bandPop[b]) Society.history(w, Society.H_BAND, -1, "sickness swept " + name(w, b) + ": about " + lost + " died");
            }
            int fx = foodFx(w, b);
            if (fx < Region.FARM_FX && Region.farmShareAt(w, w.bandX[b], w.bandY[b]) >= 0.5) {   // the farmers' frontier reached them
                takeUp(w, b, FARMING);
                fx = foodFx(w, b);
                Society.history(w, Society.H_BAND, -1, "farmers had come to the land of " + name(w, b) + "; they took up farming");
            }
            if (w.bandFoodQ[b] < 80 && r.below(3) == 0) move(w, b, fx, 110);
            else if (fx < Region.FARM_FX && r.below(8) == 0) move(w, b, fx, 125);   // foragers drift to richer land
            int split = splitSize(w, SPLIT_BAND, Culture.band(w, b, Culture.C_HIER), fx);
            if (w.bandPop[b] > split && r.below(100) < 30) splitBand(w, b, r);
            w.bandLoss[b] = 0;
            if (r.below(20) == 0) { w.bandName[b] = (char) r.next32(); w.bandLeaderSince[b] = w.day; }
        }
        splitUs(w, r);
        w.usLoss = 0;
    }

    /**
     * Band b moves 10 or 20 km in one of 8 directions to the land that would feed
     * it best (score), if that beats staying by more than gainPct %. Never onto
     * sea or a lake.
     */
    static void move(World w, int b, int fx, int gainPct) {
        int bx = w.bandX[b], by = w.bandY[b], bestX = bx, bestY = by;
        long here = score(w, b, bx, by, fx), best = here * gainPct / 100;
        for (int step = 10; step <= 20; step += 10)
            for (int d = 0; d < 8; d++) {
                int nx = clampKm(bx + DIR_DX[d] * step), ny = clampKm(by + DIR_DY[d] * step);
                if (!Region.landAt(w, nx, ny)) continue;
                int s = score(w, b, nx, ny, fx);
                if (s > best) { best = s; bestX = nx; bestY = ny; }
            }
        w.bandX[b] = (short) bestX; w.bandY[b] = (short) bestY;
    }

    /** A new band slot, or -1 if the table is full. */
    static int newBand(World w, int parent, int x, int y, int pop, String label) {
        if (w.nBands >= MAX_BANDS) return -1;
        int b = w.nBands++;
        w.bandAlive[b] = true;
        w.bandParent[b] = (short) parent;
        w.bandBorn[b] = w.day;
        w.bandX[b] = (short) clampKm(x); w.bandY[b] = (short) clampKm(y);
        w.bandPop[b] = pop;
        w.bandOver[b] = -1;
        w.bandFoodQ[b] = 100;
        w.bandName[b] = (char) w.socRng.next32();
        w.bandLabel[b] = label;
        for (int c = 0; c < MAX_BANDS; c++) { w.bandRel[b * MAX_BANDS + c] = 0; w.bandRel[c * MAX_BANDS + b] = 0; }
        meatbox.lang.Speech.bandFounded(w, b, parent);              // they speak as their mother group does
        return b;
    }

    /**
     * Band b splits: a daughter band moves to a site nearby (a village on the next good land for farmers,
     * farther for foragers) and takes part of the people.
     */
    static void splitBand(World w, int b, Rng r) {
        int fx = foodFx(w, b);
        int[] at = fx >= Region.FARM_FX ? site(w, -3, w.bandX[b], w.bandY[b], 5, 15, fx, r, 6)   // a daughter village on the next good land
                                        : site(w, -3, w.bandX[b], w.bandY[b], 12, 32, fx, r, 6);
        int km = (int) Math.hypot(at[0] - w.bandX[b], at[1] - w.bandY[b]);
        int moving = w.bandPop[b] * (30 + r.below(20)) / 100;
        if (w.nBands >= MAX_BANDS) return;
        w.bandFam[w.nBands] = w.bandFam[b];
        int seed = r.below(65536);
        String label = "the band of " + Society.nameOf(w, b, seed, false);
        int nb = newBand(w, b, at[0], at[1], moving, label);
        if (nb < 0) return;
        w.bandPop[b] -= moving;
        for (int t = 0; t < Culture.N; t++) w.bandCult[nb * Culture.N + t] = (byte) Culture.clamp(Culture.band(w, b, t) + r.below(9) - 4);
        w.bandFaith[nb] = w.bandFaith[b];
        w.bandEth[nb] = w.bandEth[b];
        w.bandOver[nb] = w.bandOver[b];
        int feel = r.below(6000) - 2500;                              // some leave in friendship, some in anger
        w.bandRel[nb * MAX_BANDS + b] = (short) feel;
        w.bandRel[b * MAX_BANDS + nb] = (short) feel;
        for (int c = 0; c < w.nBands; c++) if (c != nb && c != b) {
            w.bandRel[nb * MAX_BANDS + c] = w.bandRel[b * MAX_BANDS + c];
            w.bandRel[c * MAX_BANDS + nb] = w.bandRel[c * MAX_BANDS + b];
        }
        w.bandAtt[nb] = w.bandAtt[b]; w.usAtt[nb] = w.usAtt[b];
        Bridge.bandFounded(w, nb, b);
        Society.history(w, Society.H_BAND, -1, "about " + moving + " people left " + name(w, b) + (feel < 0 ? " in anger" : "")
                + " and founded " + label + ", " + km + " km away");
    }

    /**
     * How many people a group holds before it splits. Without leaders a village
     * splits at ~150-300 [src~ Bandy 2004; Kosse 1990 ~150 / ~500 thresholds];
     * more food per hectare lets it run a little bigger (square root of the
     * forage effect), and each step of rank (headman, chief) lets one leader
     * settle more quarrels, so ranked villages and chiefs' towns hold
     * 400-1,000 [src~ Johnson 1982 scalar stress; Carneiro 1967].
     */
    public static int splitSize(World w, int base, int hier) { return splitSize(w, base, hier, w.fx[Techs.FX_FORAGE]); }

    /** The same for a group that gets its food as fx says (a band's own foodFx). */
    public static int splitSize(World w, int base, int hier, int fx) {
        double food = Math.sqrt(Math.max(100, fx) / 100.0);
        double rank = 1 + Math.max(0, hier - SPLIT_HIER_FROM) / (double) SPLIT_HIER_PER;
        double carried = Math.max(1, w.fx[Techs.FX_TRAVEL] / 200.0);         // steam and motor transport feed bigger towns [tune]
        return (int) (base * food * rank * carried);
    }

    /** Our band splits along its quarrels when it is too big for its customs. */
    static void splitUs(World w, Rng r) {
        int limit = splitSize(w, SPLIT_US, Culture.us(w, Culture.C_HIER));
        if (w.popCount <= limit) return;
        int pct = 20 + (w.popCount - limit) * 100 / limit;
        if (r.below(100) >= pct) return;
        int lead = Status.leader(w);
        // the head of the faction: a free man of standing, not the leader's close kin, least fond of him
        int head = NOBODY, best = Integer.MIN_VALUE;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || p == lead || w.sex[p] != SEX_M || w.station[p] != Society.ST_FREE || years(w.age[p]) < 25) continue;
            if (lead != NOBODY && Kin.r(w, p, lead) >= Kin.HALF) continue;
            int s = w.prestige[p] - (lead == NOBODY ? 0 : Ties.get(w, p, lead) * 40);
            if (s > best) { best = s; head = p; }
        }
        if (head == NOBODY) return;
        boolean[] go = new boolean[w.popHi];
        int n = gather(w, head, go, w.popCount / 2, lead);
        if (n < MIN_FACTION) return;
        int fx = w.fx[Techs.FX_FORAGE];
        boolean farmers = fx >= Region.FARM_FX;                       // a daughter village on the next good land
        int[] at = farmers ? site(w, -3, 0, 0, 5, 15, fx, r, 6) : site(w, -3, 0, 0, 12, 30, fx, r, 6);
        int km = (int) Math.hypot(at[0], at[1]);
        String label = "the band of " + meatbox.people.Names.given(w, head);
        if (w.nBands >= MAX_BANDS) return;
        w.bandFam[w.nBands] = (byte) w.tribeFam;
        int nb = newBand(w, -2, at[0], at[1], 0, label);
        // their culture and faith: the mean of those who go
        long[] sum = new long[Culture.N];
        int[] fc = new int[Faith.MAX_FAITH];
        for (int p = 0; p < w.popHi; p++) if (go[p]) {
            for (int t = 0; t < Culture.N; t++) sum[t] += Culture.of(w, p, t);
            fc[w.faith[p]]++;
        }
        for (int t = 0; t < Culture.N; t++) w.bandCult[nb * Culture.N + t] = (byte) (sum[t] / n);
        int topF = 0; for (int f = 1; f < Faith.MAX_FAITH; f++) if (fc[f] > fc[topF]) topF = f;
        w.bandFaith[nb] = (char) topF;
        w.bandEth[nb] = (char) w.usEth;
        int feel = lead == NOBODY ? 0 : (Ties.get(w, head, lead) * 60);
        w.bandAtt[nb] = (short) Math.max(-10000, Math.min(10000, feel - 500));
        w.usAtt[nb] = (short) Math.max(-10000, Math.min(10000, (lead == NOBODY ? 0 : Ties.get(w, lead, head) * 60) - 500));
        for (int c = 0; c < w.nBands; c++) if (c != nb) {
            w.bandRel[nb * MAX_BANDS + c] = w.usAtt[c];
            w.bandRel[c * MAX_BANDS + nb] = w.bandAtt[c];
        }
        Bridge.bandFounded(w, nb, -1);
        String headName = Society.who(w, head);
        String why = lead == NOBODY ? "" : Ties.get(w, head, lead) < -30 ? " after quarrelling with " + Society.who(w, lead)
                : " because the camp had grown too big";
        int kept = w.popCount - n;
        for (int p = 0; p < w.popHi; p++) if (go[p] && w.alive[p]) {
            w.leavingTo = nb;
            w.bandPop[nb]++;
            w.leave(p);
        }
        w.leavingTo = -1;
        w.splits++;
        Society.history(w, Society.H_BAND, -1, headName + " led " + n + " of us away" + why + ", founding " + label
                + " " + km + " km off; " + kept + " stayed");
    }

    /** Mark the faction around head (household, close kin, friends, and their households). Returns how many. */
    static int gather(World w, int head, boolean[] go, int cap, int lead) {
        int[] queue = new int[w.popHi];
        int qh = 0, qt = 0, n = 0;
        queue[qt++] = head; go[head] = true; n++;
        while (qh < qt && n < cap) {
            int p = queue[qh++];
            for (int q = 0; q < w.popHi && n < cap; q++) {
                if (go[q] || !w.alive[q] || q == lead) continue;
                boolean join;
                if (Bonds.married(w, p, q)) join = true;
                else if (w.momSerial[q] == w.serial[p] || w.dadSerial[q] == w.serial[p]) join = w.age[q] < 15 * 365 || Ties.get(w, q, lead == NOBODY ? q : lead) < 30;
                else if (w.age[p] >= 15 * 365 && Kin.r(w, p, q) >= Kin.HALF) join = lead == NOBODY || Ties.get(w, q, lead) < 40 && Kin.r(w, q, lead) < Kin.HALF;
                else if (w.age[p] >= 15 * 365 && Ties.get(w, q, p) >= 40) join = lead == NOBODY || Ties.get(w, q, lead) < Ties.get(w, q, p);
                else continue;
                if (!join) continue;
                if (lead != NOBODY && Bonds.married(w, q, lead)) continue;
                go[q] = true; n++;
                queue[qt++] = q;
            }
        }
        return n;
    }

    /** A band ends: absorbed by its overlord or a friendly neighbour, or scattered. */
    public static void end(World w, int b, String how) {
        if (!w.bandAlive[b]) return;
        w.bandAlive[b] = false;
        w.bandEnded[b] = w.day;
        int left = w.bandPop[b];
        w.bandPop[b] = 0;
        w.bandWarSince[b] = 0;
        for (int c = 0; c < w.nBands; c++) if (w.bandOver[c] == b) w.bandOver[c] = -1;
        if (w.usOver == b) w.usOver = -1;
        // the survivors go to whoever likes them best
        int to = -2, best = 0;
        for (int c = -1; c < w.nBands; c++) {
            if (c == b || (c >= 0 && !w.bandAlive[c])) continue;
            int att = c < 0 ? w.bandAtt[b] : w.bandRel[b * MAX_BANDS + c];
            if (distKm(w, b, c) > reachKm(w)) continue;
            if (att > best) { best = att; to = c; }
        }
        if (left > 0 && to >= 0) { w.bandPop[to] += left; Bridge.bandMerged(w, to, b, 10000); }
        else if (left > 0 && to == -1) Neighbours.refugees(w, b, left);
        Society.history(w, Society.H_BAND, -1, name(w, b) + " " + how + (left > 0 && to != -2 ? "; the last " + left + " went to "
                + (to < 0 ? "us" : name(w, to)) : ""));
    }

    /** Yearly: a band may take up a neighbour's faith (missionaries, prestige, intermarriage). */
    static void faiths(World w, Rng r) {
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int cur = w.bandFaith[b];
            for (int c = -1; c < w.nBands; c++) {
                if (c == b || (c >= 0 && !w.bandAlive[c])) continue;
                int f = c < 0 ? w.faithMajor : w.bandFaith[c];
                if (f < 0 || f == cur || distKm(w, b, c) > reachKm(w)) continue;
                int att = c < 0 ? w.bandAtt[b] : w.bandRel[b * MAX_BANDS + c];
                int over = (c < 0 && w.bandOver[b] == -2) || w.bandOver[b] == c ? 1 : 0;
                int zeal = Faith.doc(w, f, Faith.D_ZEAL);
                long chance = (long) Math.max(0, att) * zeal / 2550 + over * zeal * 4;   // per 10,000
                if (Faith.doc(w, cur, Faith.D_EXCL) > 180) chance /= 3;
                chance = chance * meatbox.lang.Talk.faithPct(w, b, c) / 100;   // preaching needs a shared tongue
                if (r.below(10000) >= chance) continue;
                boolean forced = over == 1 && zeal > 180 && att < 0;
                w.bandFaith[b] = (char) f;
                Society.history(w, forced ? Society.H_ATROCITY : Society.H_FAITH, -1, name(w, b) + (forced ? " were forced to take up " : " took up ")
                        + Faith.name(w, f) + " from " + (c < 0 ? "us" : name(w, c)) + ", leaving " + Faith.name(w, cur));
                break;
            }
            // a band's own prophet in hard times
            if (w.nFaith < Faith.MAX_FAITH && (w.bandFoodQ[b] < 80 || w.bandLoss[b] > 0) && r.below(400) == 0) {
                int nf = w.nFaith++;
                for (int d = 0; d < Faith.ND; d++) Faith.setDoc(w, nf, d, Faith.doc(w, cur, d) + r.below(81) - 40);
                w.faithParent[nf] = (short) cur;
                w.faithBorn[nf] = w.day;
                String prophet = Society.nameOf(w, b, r.below(65536), r.below(4) == 0);
                w.faithFounder[nf] = prophet + " of " + name(w, b);
                w.faithEth[nf] = (short) w.bandEth[b];
                w.faithName[nf] = "the way of " + prophet;
                w.bandFaith[b] = (char) nf;
                Society.history(w, Society.H_FAITH, -1, "a prophet, " + prophet + ", rose among " + name(w, b) + " and they took up "
                        + w.faithName[nf] + " (" + Faith.teaching(w, nf) + ")");
            }
        }
    }

    /** Whole years in `days` days. */
    static int years(int days) { return meatbox.core.Config.years(days); }
}
