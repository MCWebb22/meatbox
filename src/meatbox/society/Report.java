package meatbox.society;

import meatbox.core.World;

import java.util.List;

import static meatbox.core.Config.*;
import static meatbox.core.World.NOBODY;

/**
 * =============================================================================
 *  REPORT  -  society as text: for the headless report and the browser.
 * =============================================================================
 *  Reads only. Rates are per 100,000 person-years so runs of different sizes
 *  compare with ethnographic figures: forager homicide ~10-50 per 100,000 a year
 *  [src~ Knauft 1987; Lee 1979 (!Kung) ~29], violent deaths in small-scale
 *  societies a few % to ~15 % of all deaths [src~ Bowles 2009; Fry & Söderberg 2013].
 */
public final class Report {
    private Report() {}

    /**
     * The society report: who is married, slaves and captives, leaders, customs, faiths, feuds, wars and the
     * last historyLines lines of the history.
     */
    public static String text(World w, int historyLines) {
        StringBuilder sb = new StringBuilder();
        double py = Math.max(1, w.personDays / 365.0);
        int adults = 0, married = 0, slaves = 0, captives = 0;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            if (w.station[p] == Society.ST_SLAVE) slaves++;
            if (w.station[p] == Society.ST_CAPTIVE) captives++;
            if (w.age[p] < 15 * 365) continue;
            adults++;
            if (Bonds.spouseOf(w, p) != NOBODY) married++;
        }
        sb.append(String.format("%nSOCIETY%n"));
        sb.append(String.format("couples: %d marriages (%d to a second or later wife), %d divorces; %d of %d adults married now; %d captives, %d slaves%n",
                w.marriages, w.polygynous, w.divorces, married, adults, captives, slaves));
        int violent = w.homicides + w.warDead + w.massacred;
        sb.append(String.format("violence: %d assaults, %d homicides (%.0f per 100,000 a year), %d killers put to death, %d driven out, %d feuds%n",
                w.assaults, w.homicides, w.homicides * 100000.0 / py, w.executions, w.exiles, w.feuds));
        sb.append(String.format("war: %d raids, %d battles, %d wars, %d of ours killed by enemies; %d massacres; %d peoples destroyed; %d captives taken; %d of ours carried off; %d forced marriages; %d rebellions%n",
                w.raids, w.battles, w.wars, w.warDead, w.massacres, w.genocides, w.captivesTaken, w.carriedOff, w.forcedMarriages, w.rebellions));
        sb.append(String.format("violent deaths among us: %.1f %% of all deaths; sacrifices %d%n",
                w.deaths == 0 ? 0 : (w.homicides + w.warDead + w.sacrifices + w.executions) * 100.0 / w.deaths, w.sacrifices));
        int l = Status.leader(w);
        String realm = Polity.realm(w, -1);
        sb.append(String.format("rule: %s%s; %d leaders so far%s%n", l == NOBODY ? "no leader" : Society.who(w, l) + ", " + Polity.title(w, -1),
                l == NOBODY ? "" : " for " + (w.day - w.leaderSince) / 365 + " years", w.leaders, realm == null ? "" : "; " + realm));
        sb.append("our customs:");
        for (int t = 0; t < Culture.C_MARK0; t++) sb.append(String.format(" %s %d", Culture.NAME[t], w.usCult[t]));
        sb.append(String.format("%nwe are %s; %d peoples have existed; %d of our band split off to found new bands%n",
                Culture.peopleName(w, w.usEth), w.nEth, w.splits));
        // faiths
        sb.append(String.format("faiths: %d founded (%d prophets among us), %d conversions; held now:%n", w.nFaith, w.prophets, w.conversions));
        for (int f = 0; f < w.nFaith; f++) {
            int bands = 0;
            for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b] && w.bandFaith[b] == f) bands++;
            if (w.faithFollowers[f] == 0 && bands == 0) continue;
            sb.append(String.format("  %-34s %4d of us, %2d bands: %s%s%n", w.faithName[f], w.faithFollowers[f], bands, Faith.teaching(w, f),
                    w.faithFounder[f].isEmpty() ? "" : " (" + w.faithFounder[f] + ", year " + w.faithBorn[f] / 365 + ")"));
        }
        sb.append(bands(w));
        if (historyLines > 0) {
            sb.append(String.format("history (%d events; the last %d):%n", w.history.size(), Math.min(historyLines, w.history.size())));
            List<Society.Event> ev = w.history;
            for (int i = Math.max(0, ev.size() - historyLines); i < ev.size(); i++)
                sb.append(String.format("  Y%-4d %-10s %s%n", ev.get(i).day() / 365, Society.H_NAME[ev.get(i).kind()], ev.get(i).text()));
        }
        return sb.toString();
    }

    /** One line per living band. */
    public static String bands(World w) {
        StringBuilder sb = new StringBuilder("bands:   map name                         people   km  land                    feel(us->them / them->us)  people of / faith / status\n");
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            String status = w.bandWarSince[b] != 0 ? "AT WAR with us" : w.bandOver[b] == -2 ? "pays us tribute"
                    : w.bandOver[b] >= 0 ? "pays tribute to " + Bands.name(w, w.bandOver[b]) : w.usOver == b ? "we pay them tribute" : "";
            String realm = Polity.realm(w, b);
            sb.append(String.format("  %c  %-34s %5d %4d  %-22s %6d / %6d   %s / %s%s%s%n", meatbox.land.Region.bandChar(b), Bands.name(w, b),
                    w.bandPop[b], Bands.distKm(w, b, -1), meatbox.land.Region.groundAt(w, w.bandX[b], w.bandY[b]),
                    w.usAtt[b], w.bandAtt[b], Culture.peopleName(w, w.bandEth[b]), Faith.name(w, w.bandFaith[b]),
                    status.isEmpty() ? "" : " / " + status, realm == null ? "" : " / " + realm));
        }
        return sb.toString();
    }

    /** One person's place in society, for the Health tab. */
    public static String person(World w, int p) {
        if (Society.OFF) return "";
        StringBuilder sb = new StringBuilder();
        int s = Bonds.spouseOf(w, p);
        sb.append("Spouse: ").append(s == NOBODY ? "-" : Society.who(w, s));
        if (w.wives[p] > 1) sb.append(" (").append(w.wives[p]).append(" wives)");
        sb.append("   Standing: ").append(w.prestige[p] / 100).append("/100");
        if (p == Status.leader(w)) sb.append(" (").append(Polity.title(w, -1)).append(')');
        if (w.station[p] != Society.ST_FREE) sb.append("   ").append(Society.STATION[w.station[p]].toUpperCase());
        sb.append('\n');
        sb.append("Faith: ").append(Faith.name(w, w.faith[p])).append(" (devotion ").append(w.piety[p] * 100 / 127).append("%)");
        if (w.prophetOf[p] != NOBODY && w.prophetSer[p] == w.serial[p]) sb.append(", its prophet");
        sb.append('\n');
        StringBuilder friends = new StringBuilder(), foes = new StringBuilder();
        int base = p * Ties.N;
        for (int k = 0; k < Ties.N; k++) {
            int who = w.tieWho[base + k], v = w.tieVal[base + k];
            if (who == NOBODY || !w.alive[who] || w.serial[who] != w.tieSer[base + k] || Math.abs(v) < 25) continue;
            String kin = Kin.word(w, p, who);
            String e = Society.who(w, who) + (kin.isEmpty() ? "" : " (" + kin + ")");
            if (v > 0) friends.append(friends.length() > 0 ? ", " : "").append(e);
            else foes.append(foes.length() > 0 ? ", " : "").append(e).append(v <= -100 ? " - hatred" : "");
        }
        sb.append("Friends: ").append(friends.length() == 0 ? "-" : friends).append('\n');
        if (foes.length() > 0) sb.append("Enemies: ").append(foes).append('\n');
        if (w.slain[p] > 0) sb.append("Has killed ").append(w.slain[p]).append(w.slain[p] == 1 ? " person\n" : " people\n");
        String hh = Repute.person(w, p);
        if (!hh.isEmpty()) sb.append(Character.toUpperCase(hh.charAt(0))).append(hh.substring(1).replace("\nname: ", "\nName: "));
        sb.append(meatbox.hardship.Hardship.person(w, p)).append(meatbox.market.Market.person(w, p)).append(meatbox.education.Money.person(w, p)).append(meatbox.education.University.person(w, p));
        sb.append("Holds: ");
        boolean any = false;
        for (int t = 0; t < Culture.C_MARK0; t++) {
            int v = Culture.of(w, p, t);
            if (v >= 160 || v <= 96) { sb.append(any ? "; " : "").append(Culture.describe(t, v)); any = true; }
        }
        sb.append(any ? "\n" : "middling views\n");
        return sb.toString();
    }
}
