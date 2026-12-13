package meatbox.society;

import meatbox.core.Rng;
import meatbox.core.World;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  POLITY  -  realms: a group with others paying it tribute, and what it is called.
 * =============================================================================
 *  A realm is not declared; it is what conquest leaves behind. Any group (us or a
 *  band) that takes tribute from at least one other heads a realm, made of it and
 *  everyone below it (tributaries of tributaries count). Its name comes from the
 *  ruler at the time it formed. Its rank follows its size and how many peoples it
 *  rules [src~ Service 1962; Carneiro 1970 on circumscription and conquest]:
 *
 *      one group, big or ranked      chiefdom ("chief")
 *      tribute from others           paramount chiefdom
 *      2,000+ people, 4+ groups      kingdom ("king")
 *      3+ peoples, 10,000+ people    empire ("emperor")
 *
 *  REBELLION: a tributary that hates its overlord and has grown strong enough
 *  (60 % of the overlord's field strength) throws it off, which means war.
 *  ABSORPTION: a small tributary of the same people that has paid for a century
 *  merges into its overlord. COLLAPSE: a realm with no tributaries left is no
 *  more, and history says so.
 */
public final class Polity {
    private Polity() {}

    /** The ruler's title for group g (-1 us). */
    public static String title(World w, int g) {
        int[] s = size(w, g);
        int pop = s[0], groups = s[1], peoples = s[2];
        int hier = Culture.group(w, g, Culture.C_HIER);
        if (peoples >= 3 && pop >= 10000) return "emperor";
        if (pop >= 2000 && groups >= 4) return "king";
        if (groups >= 2) return "paramount chief";
        if (hier > 150 || pop > 300) return "chief";
        return "headman";
    }

    /**
     * What g's realm is called by its ruler's title: band, chiefdom, paramount chiefdom, kingdom or empire.
     */
    public static String kind(World w, int g) {
        String t = title(w, g);
        return switch (t) { case "emperor" -> "empire"; case "king" -> "kingdom"; case "paramount chief" -> "paramount chiefdom";
            case "chief" -> "chiefdom"; default -> "band"; };
    }

    /** {people, groups, peoples} in g's realm (g and everyone paying it tribute, at any depth). */
    public static int[] size(World w, int g) {
        int pop = War.pop(w, g), groups = 1;
        boolean[] eth = new boolean[Culture.MAX_ETH];
        eth[g < 0 ? w.usEth : w.bandEth[g]] = true;
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || b == g) continue;
            if (overlordRoot(w, b) == g) { pop += w.bandPop[b]; groups++; eth[w.bandEth[b]] = true; }
        }
        int peoples = 0;
        for (boolean e : eth) if (e) peoples++;
        return new int[]{pop, groups, peoples};
    }

    /** Who b ultimately pays tribute to: a band, -1 us, or -9 nobody. */
    static int overlordRoot(World w, int b) {
        int cur = b, root = -9;
        for (int k = 0; k < MAX_BANDS; k++) {
            int o = w.bandOver[cur];
            if (o == -1) return root;
            if (o == -2) return w.usOver >= 0 ? w.usOver : -1;
            root = o;
            cur = o;
        }
        return root;
    }

    /** g now takes tribute: name its realm if it has none. */
    static void formed(World w, int g) {
        if (g < 0) {
            if (w.usRealm == null) {
                int l = Status.leader(w);
                w.usRealm = "realm of " + (l == NOBODY ? Culture.peopleName(w, w.usEth) : meatbox.people.Names.given(w, l));
                w.usRealmBorn = w.day;
                Society.history(w, Society.H_STATE, -1, "the " + w.usRealm + " begins: our " + title(w, -1) + " takes tribute from others");
            }
        } else if (w.bandRealm[g] == null) {
            w.bandRealm[g] = "realm of " + Society.nameOf(w, g, w.bandName[g], false);
            w.bandRealmBorn[g] = w.day;
            Society.history(w, Society.H_STATE, -1, "the " + w.bandRealm[g] + " begins: " + Bands.name(w, g) + " take tribute from others");
        }
    }

    /** "the Kingdom of ..." style name of g's realm, or null if it has none. */
    public static String realm(World w, int g) {
        String n = g < 0 ? w.usRealm : w.bandRealm[g];
        return n == null ? null : "the " + n.replace("realm", kind(w, g));
    }

    /** Yearly: tributaries that hate a weakened overlord rebel; realms are named and renamed as they grow. */
    static void yearly(World w) {
        Rng r = w.socRng;
        // rebellion
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b] || w.bandOver[b] == -1) continue;
            int o = w.bandOver[b] == -2 ? -1 : w.bandOver[b];
            if (o >= 0 && !w.bandAlive[o]) { w.bandOver[b] = -1; continue; }
            if (War.att(w, b, o) < -6000 && War.strength(w, b) * 10 > War.strength(w, o) * 6 && r.below(100) < 40) {
                w.bandOver[b] = -1;
                War.setWar(w, b, o, w.day);
                w.wars++;
                w.rebellions++;
                Society.history(w, Society.H_STATE, -1, Bands.name(w, b) + " rose up against " + War.name(w, o) + " and stopped paying tribute");
            } else if (w.bandEth[b] == (o < 0 ? w.usEth : w.bandEth[o]) && o >= 0 && w.bandPop[b] < w.bandPop[o] / 3
                    && w.day - w.bandBorn[b] > 36500 && r.below(100) < 5) {
                w.bandPop[o] += w.bandPop[b];
                Bridge.bandMerged(w, o, b, 10000);
                Bands.end(w, b, "merged into " + Bands.name(w, o) + " after generations of paying tribute");
            }
        }
        if (w.usOver >= 0 && w.bandAlive[w.usOver] && War.att(w, -1, w.usOver) < -6000
                && War.strength(w, -1) * 10 > War.strength(w, w.usOver) * 6 && r.below(100) < 40) {
            int o = w.usOver;
            w.usOver = -1;
            War.setWar(w, -1, o, w.day);
            w.wars++;
            w.rebellions++;
            Society.history(w, Society.H_STATE, -1, "we rose up against " + Bands.name(w, o) + " and stopped paying tribute");
        }
        // collapse and promotion
        for (int g = -1; g < w.nBands; g++) {
            if (g >= 0 && !w.bandAlive[g]) continue;
            String nm = g < 0 ? w.usRealm : w.bandRealm[g];
            if (nm == null) continue;
            int[] s = size(w, g);
            String k = kind(w, g);
            String was = g < 0 ? w.usRealmKind : w.bandRealmKind[g];
            if (s[1] == 1) {
                Society.history(w, Society.H_STATE, -1, "the " + nm + " is no more: " + War.name(w, g) + " rule only " + (g < 0 ? "ourselves" : "themselves"));
                if (g < 0) { w.usRealm = null; w.usRealmKind = null; } else { w.bandRealm[g] = null; w.bandRealmKind[g] = null; }
                continue;
            }
            if (!k.equals(was)) {
                if (was != null) Society.history(w, Society.H_STATE, -1, "the " + nm + " is now a " + k + ": " + s[0] + " people in " + s[1] + " groups of " + s[2] + " peoples");
                if (g < 0) w.usRealmKind = k; else w.bandRealmKind[g] = k;
            }
        }
        for (int b = 0; b < w.nBands; b++) if (!w.bandAlive[b] && w.bandRealm[b] != null) {
            Society.history(w, Society.H_STATE, -1, "the " + w.bandRealm[b] + " fell with " + Bands.name(w, b));
            w.bandRealm[b] = null;
        }
    }
}
