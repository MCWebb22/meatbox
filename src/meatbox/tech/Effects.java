package meatbox.tech;

import meatbox.industry.Goods;
import meatbox.industry.Plants;
import meatbox.knowledge.Ages;
import meatbox.medicine.Treatments;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * =============================================================================
 *  EFFECTS  -  everything a technology does in the sim, in words.
 * =============================================================================
 *  Gathers it from the tables that act on it: the direct effects (Techs.fx),
 *  kit (Items), homes and workplaces (Structures), mines and works
 *  (industry/Plants), medicine (Treatments). ELSEWHERE lists the few that are
 *  read by name in the code. TechCatalogue prints this and refuses a tech from
 *  FROM on that does nothing, so no later tech is only a name.
 */
public final class Effects {
    private Effects() {}

    /** From this year on every tech must do something. Older ones may be steps toward others. */
    public static final int FROM = -5_000;

    static final Map<String, String> ELSEWHERE = Map.ofEntries(
        Map.entry("dairy", "milk from the herds"),
        Map.entry("soap", "cleaner camp"),
        Map.entry("sewers", "cleaner water in a town of 200 or more"),
        Map.entry("flush_toilet", "cleaner water"),
        Map.entry("chlorination", "tap and well water made safe"),
        Map.entry("germ_theory", "boiled water, clean hands"),
        Map.entry("pesticides", "fewer rats and mice"),
        Map.entry("chimney", "less smoke indoors"),
        Map.entry("musket", "wounds from fights are gunshots"),
        Map.entry("car", "road accidents"),
        Map.entry("ev", "less fuel burnt"),
        Map.entry("li_ion", "solar farms give half as much again"),
        Map.entry("fission", "neighbours dare not raid"),
        Map.entry("pill", "women with two living children have fewer more"));

    /** What tech t does, one phrase each. Empty = nothing. */
    public static List<String> of(Techs.Tech t) {
        List<String> l = new ArrayList<>();
        for (int f = 0; f < Techs.NFX; f++) if (t.fx[f] != 0) l.add(Techs.FX_NAME[f] + " " + t.fx[f]);
        String med = Treatments.describe(t.id);
        if (!med.isEmpty()) l.add(med);
        if (ELSEWHERE.containsKey(t.key)) l.add(ELSEWHERE.get(t.key));
        for (Items.Item i : Items.ALL) if (i.kit >= 0 && i.tech.equals(t.key)) l.add("make " + i.name.toLowerCase());
        for (Structures.Structure s : Structures.ALL) {
            if (!s.tech.equals(t.key)) continue;
            Plants.Plant x = Plants.of(s.id);
            if (x != null) l.add("build " + s.name.toLowerCase() + " (" + (x.good() < 0 ? Materials.SIM[x.mat()] : Goods.NAME[x.good()]) + ")");
            else if (s.kind == Structures.HOME || s.kind == Structures.WATER || s.effect != Structures.W_NONE) l.add("build " + s.name.toLowerCase());
        }
        for (Animals.Animal a : Animals.ALL) if (a.perPerson > 0 && !a.wild() && a.domYear == t.year) l.add("herds of " + a.many);
        return l;
    }

    /** One cell of the catalogue: the effects, what it runs on, and whether its age hangs on it. */
    static String cell(Techs.Tech t) {
        String s = String.join("; ", of(t));
        if (t.runsOn >= 0) s += " (only while supplied with " + Goods.NAME[t.runsOn] + ")";
        for (int e : Ages.ESSENTIAL[t.era().id()]) if (e == t.id) s = "**essential**" + (s.isEmpty() ? "" : "; " + s);
        return s;
    }

    /** Problems for TechCatalogue.check: later techs with no effect, tables out of order, bad essentials. */
    static void check(List<String> bad) {
        for (Techs.Tech t : Techs.ALL) {
            if (t.year >= FROM && of(t).isEmpty()) bad.add("tech " + t.key + ": does nothing in the sim");
            for (int n : t.needIds) if (n > t.id) bad.add("tech " + t.key + ": listed before " + Techs.ALL.get(n).key + ", which it needs");
        }
        for (int e = 0; e < Eras.ALL.length; e++) {
            if (Eras.ESSENTIAL[e].length == 0) bad.add("era " + Eras.ALL[e].name() + ": no essential techs");
            for (String k : Eras.ESSENTIAL[e]) {
                Techs.Tech t = Techs.BY_KEY.get(k);
                if (t == null) { bad.add("era " + Eras.ALL[e].name() + ": unknown essential " + k); continue; }
                if (t.era().id() != e) bad.add("era " + Eras.ALL[e].name() + ": essential " + k + " is from another age");
            }
        }
    }
}
