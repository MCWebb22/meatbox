package meatbox.tech;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  TECH CATALOGUE  -  writes docs/tech-catalogue.md, and checks the tables.
 * =============================================================================
 *      java -cp out meatbox.tech.TechCatalogue > docs/tech-catalogue.md
 *  check() returns every problem it finds (TechCatalogueTest runs it):
 *  unknown keys, a tech needing something invented later, a workplace whose
 *  trade is missing, a kit class with nothing to make at the start, sizes or
 *  dates that make no sense.
 */
public final class TechCatalogue {
    private TechCatalogue() {}

    // =====================================================================================
    //  CHECKS
    // =====================================================================================
    public static List<String> check() {
        List<String> bad = new ArrayList<>();
        for (Techs.Tech t : Techs.ALL)
            for (String n : t.needs) {
                Techs.Tech need = Techs.BY_KEY.get(n);
                if (need == null) bad.add("tech " + t.key + " needs unknown " + n);
                else if (need.year > t.year) bad.add("tech " + t.key + " (" + t.year + ") needs " + n + " from later (" + need.year + ")");
            }
        Effects.check(bad);
        for (Items.Item i : Items.ALL) if (!Techs.BY_KEY.containsKey(i.tech)) bad.add("item " + i.key + ": unknown tech " + i.tech);
        for (Materials.Material m : Materials.ALL) if (!Techs.BY_KEY.containsKey(m.tech())) bad.add("material " + m.name() + ": unknown tech " + m.tech());
        for (Professions.Profession p : Professions.ALL) {
            if (!Techs.BY_KEY.containsKey(p.tech())) bad.add("profession " + p.name() + ": unknown tech " + p.tech());
            if (!p.building().isEmpty() && !Structures.BY_KEY.containsKey(p.building()))
                bad.add("profession " + p.name() + ": unknown building " + p.building());
        }
        for (Structures.Structure s : Structures.ALL) {
            if (!Techs.BY_KEY.containsKey(s.tech)) { bad.add("structure " + s.key + ": unknown tech " + s.tech); continue; }
            if (s.l <= 0 || s.w <= 0 || s.h < 0) bad.add("structure " + s.key + ": bad size");
            if (s.labour <= 0 || s.life <= 0) bad.add("structure " + s.key + ": needs labour and a life");
            if (s.kind == Structures.HOME && (s.people <= 0 || s.warmth <= 0)) bad.add("home " + s.key + ": needs people and warmth");
            if (!s.prof.isEmpty() && Professions.get(s.prof) == null) bad.add("structure " + s.key + ": unknown profession " + s.prof);
            if (s.until <= s.year()) bad.add("structure " + s.key + ": stops being built before it is invented");
        }
        for (int k = 0; k < Items.NKIT; k++) {
            boolean any = false;
            for (Items.Item i : Items.ALL) if (i.kit == k && i.year() <= -100_000) any = true;
            if (!any && k != Items.K_VESSEL) bad.add("kit " + Items.KIT_NAME[k] + ": nothing to make before 100,000 years ago");
        }
        for (Animals.Animal a : Animals.ALL) {
            if (a.from >= a.until) bad.add("animal " + a.one + ": leaves before it arrives");
            if (!a.wild() && a.domYear == Animals.STILL && a.withPeople == 0 && !a.mountain) bad.add("animal " + a.one + ": neither wild here nor kept");
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Crops.Crop c : Crops.ALL) {
            if (!seen.add(c.name())) bad.add("crop " + c.name() + ": listed twice");
            if (c.latin().isEmpty() || c.notes().isEmpty()) bad.add("crop " + c.name() + ": needs a Latin name and notes");
            if (c.here() != Crops.NEVER && c.here() < c.year()) bad.add("crop " + c.name() + ": grown here before it was domesticated");
            if (c.region() >= Crops.MESO && c.here() < Crops.COLUMBUS) bad.add("crop " + c.name() + ": crossed the Atlantic before 1493");
            if (c.days() <= 0 || c.kgHa() < 0 || c.kcalKg() < 0) bad.add("crop " + c.name() + ": bad days, yield or kcal");
            if (Crops.FIELD_KINDS[c.kind()] && c.kcalKg() > 0 && c.kgHa() <= 0) bad.add("crop " + c.name() + ": a field crop with no yield");
        }
        if (Crops.kcalHa(Techs.get("farming").year) <= 0) bad.add("crops: nothing to sow when farming begins");
        for (java.util.Set<String> set : List.of(Crops.FIELD_ROOTS, Crops.TEXTILE, Crops.DYES, Crops.DRUGS))
            for (String n : set) if (!seen.contains(n)) bad.add("crops: unknown crop " + n + " in a named set");
        return bad;
    }

    // =====================================================================================
    //  THE DOCUMENT
    // =====================================================================================
    public static void main(String[] args) {
        List<String> bad = check();
        if (!bad.isEmpty()) { for (String b : bad) System.err.println(b); System.exit(1); }
        PrintStream o = System.out;
        o.println("# Technology catalogue: eras, buildings, trades, things, materials, animals, crops");
        o.println();
        o.println("Generated by `java -cp out meatbox.tech.TechCatalogue` from `src/meatbox/tech/`. Do not edit by hand.");
        o.println();
        o.printf("%d eras, %d technologies, %d buildings, %d professions, %d items, %d materials, %d animals, %d crops.%n",
                Eras.ALL.length, Techs.N, Structures.N, Professions.N, Items.N, Materials.N, Animals.N, Crops.N);
        o.println();
        o.println("Dates are the earliest good evidence anywhere in the world (negative = BCE), recalled from the archaeology"
                + " and history literature [src~]; many are debated and the notes say where. Sizes are typical excavated or"
                + " surviving examples, length x width x height (diameter twice for round buildings). Warmth, labour and"
                + " building life are first guesses scaled from experimental archaeology.");
        o.println();
        o.println("**In the sim** marks what the simulation uses today: what each technology does (from 5000 BCE on every one does something), the kit people craft, the houses and"
                + " workplaces they build, and the wild animals shown in each place. Other entries are there to read.");
        o.println();
        o.println("Contents: [Eras](#eras) - [Technologies](#technologies) - [Dwellings](#dwellings) - [Workplaces and public buildings](#workplaces-and-public-buildings)"
                + " - [Professions](#professions) - [The crafted kit](#the-crafted-kit) - [Items](#items) - [Materials](#materials) - [Animals](#animals)"
                + " - [Crops](#crops) - [Crops by period](#crops-by-period) - [What the fields grow](#what-the-fields-grow)");
        eras(o);
        techs(o);
        dwellings(o);
        workplaces(o);
        professions(o);
        kit(o);
        items(o);
        materials(o);
        animals(o);
        crops(o);
        cropsByPeriod(o);
        rotations(o);
    }

    /** Makes text safe inside a Markdown table cell. */
    static String md(String s) { return s.replace("|", "/"); }

    /** The eras table. */
    static void eras(PrintStream o) {
        o.println("\n## Eras\n");
        o.println("Pace = history-years that pass per sim-year for a tribe of 100 (more people go faster). [tune]\n");
        o.println("Essential = the techs that must all be known before anything of the next era can be found or taken up"
                + " (knowledge/Ages). Scientists = per million people, from real counts where there are any."
                + " Research = how fast things are found, against the Upper Palaeolithic (knowledge/Scholars).\n");
        o.println("| Era | From | To | Pace | What is new | Essential | Scientists | Research |");
        o.println("|---|---|---|---|---|---|---|---|");
        for (Eras.Era e : Eras.ALL)
            o.printf("| %s | %s | %s | %d | %s | %s | %s | x%.1f |%n", e.name(), Units.year(e.from()), e.to() >= 2100 ? "now" : Units.year(e.to()), e.pace(), e.note(),
                    String.join(", ", java.util.Arrays.stream(Eras.ESSENTIAL[e.id()]).map(k -> Techs.get(k).name).toList()),
                    meatbox.knowledge.Scholars.PER_MILLION[e.id()] == 0 ? "-" : String.format("%,d", meatbox.knowledge.Scholars.PER_MILLION[e.id()]),
                    meatbox.knowledge.Scholars.speed(e.id()));
    }

    /** The technologies table, grouped by era, with each one's effect in the sim. */
    static void techs(PrintStream o) {
        o.println("\n## Technologies\n");
        o.println("In first-known-date order. *Does in the sim* lists everything it changes"
                + " (tech/Effects). **Essential** techs must all be known before anything of the next age can be found.\n");
        Eras.Era last = null;
        for (Techs.Tech t : Techs.BY_DATE) {
            if (t.era() != last) {
                last = t.era();
                o.printf("%n### %s%n%n| First known | Technology | Needs | Where and evidence | Does in the sim |%n|---|---|---|---|---|%n", last.name());
            }
            StringBuilder needs = new StringBuilder(), fx = new StringBuilder();
            for (String n : t.needs) needs.append(needs.length() == 0 ? "" : ", ").append(Techs.get(n).name);
            fx.append(md(Effects.cell(t)));
            o.printf("| %s | %s | %s | %s | %s |%n", Units.year(t.year), t.name, md(needs.toString()), md(t.what), fx);
        }
    }

    /** A recipe as "3 wood, 2 stone". */
    static String recipe(int[] r) {
        StringBuilder sb = new StringBuilder();
        for (int m = 0; m < Materials.NSIM; m++) if (r[m] > 0) sb.append(sb.length() == 0 ? "" : ", ").append(r[m]).append(' ').append(Materials.SIM[m]);
        return sb.toString();
    }

    /** The dwellings table: warmth, size, labour, materials. */
    static void dwellings(PrintStream o) {
        o.println("\n## Dwellings\n");
        o.println("Warmth = degrees C kept above the outdoors before the fire, at full repair. Labour in person-days. All are built in the sim"
                + " once their tech is known; people build the newest kind they know and can find materials for.\n");
        o.println("| Dwelling | Size | From | Built until | People | Warmth | Labour | Lasts | Materials | Description |");
        o.println("|---|---|---|---|---|---|---|---|---|---|");
        for (Structures.Structure s : Structures.ALL) {
            if (s.kind != Structures.HOME) continue;
            o.printf("| %s | %s | %s | %s | %d | +%.1f C | %d | %d yr | %s | %s |%n", s.name, s.size(), Units.year(s.year()),
                    s.until == Integer.MAX_VALUE ? "-" : Units.year(s.until), s.people, s.warmth / 100.0, s.labour, s.life, recipe(s.recipe), md(s.what));
        }
    }

    /** The workplaces and public buildings table. */
    static void workplaces(PrintStream o) {
        o.println("\n## Workplaces and public buildings\n");
        o.println("Built in the sim when the tech is known and the population reaches *min pop*; one person is taken on there and the"
                + " effect applies while they live and the building stands. The newest workshop for each kind of work is built again"
                + " for every 200 people (Config.WORKPLACE_SERVES), and its full effect needs all of them staffed.\n");
        o.println("| Building | Kind | Size | From | Trade | Effect | Min pop | Labour | Materials | Description |");
        o.println("|---|---|---|---|---|---|---|---|---|---|");
        for (Structures.Structure s : Structures.ALL) {
            if (s.kind == Structures.HOME) continue;
            String eff = s.effect == Structures.W_NONE ? "-" : s.effect == Structures.W_PIPED ? Structures.W_NAME[s.effect]
                       : "+" + s.pct + "% " + Structures.W_NAME[s.effect];
            o.printf("| %s | %s | %s | %s | %s | %s | %d | %d | %s | %s |%n", s.name, Structures.KIND_NAME[s.kind], s.size(),
                    Units.year(s.year()), s.prof.isEmpty() ? "-" : s.prof, eff, s.minPop, s.labour, recipe(s.recipe), md(s.what));
        }
    }

    /** The professions table. */
    static void professions(PrintStream o) {
        o.println("\n## Professions\n");
        o.println("| Trade | From | Common until | Works at | What they do |");
        o.println("|---|---|---|---|---|");
        List<Professions.Profession> ps = new ArrayList<>(Professions.ALL);
        ps.sort((a, b) -> Integer.compare(a.year(), b.year()));
        for (Professions.Profession p : ps)
            o.printf("| %s | %s | %s | %s | %s |%n", p.name(), Units.year(p.year()), p.until() == 0 ? "still" : Units.year(p.until()),
                    p.building().isEmpty() ? "-" : Structures.get(p.building()).name, md(p.does()));
    }

    /** The crafted kit table, by kit class, best first. */
    static void kit(PrintStream o) {
        o.println("\n## The crafted kit\n");
        o.println("What people make in the sim. The tribe keeps a stock of each class; items wear out; crafters replace them with the"
                + " best version they know. Labour in days. [guess]\n");
        for (int k = 0; k < Items.NKIT; k++) {
            o.printf("%n### %s (%s)%n%n| Item | From | Effect | Labour | Lasts | Recipe |%n|---|---|---|---|---|---|%n",
                    Items.KIT_NAME[k], Items.KIT_EFFECT[k]);
            for (Items.Item i : Items.ALL)
                if (i.kit == k) o.printf("| %s | %s | %d | %.1f | %d days | %s |%n", i.name, Units.year(i.year()), i.effect, i.labour / 10.0, i.life, recipe(i.recipe));
        }
    }

    /** The items tables, one per category. */
    static void items(PrintStream o) {
        o.println("\n## Items\n");
        for (int c = 0; c < Items.NCAT; c++) {
            o.printf("%n### %s%n%n| Item | From | Made of | For |%n|---|---|---|---|%n", Items.CAT_NAME[c]);
            List<Items.Item> is = new ArrayList<>();
            for (Items.Item i : Items.ALL) if (i.cat == c) is.add(i);
            is.sort((a, b) -> Integer.compare(a.year(), b.year()));
            for (Items.Item i : is) o.printf("| %s%s | %s | %s | %s |%n", i.name, i.kit >= 0 ? " (in the sim)" : "", Units.year(i.year()), md(i.made), md(i.use));
        }
    }

    /** The materials tables: the seven gathered stocks, then every material. */
    static void materials(PrintStream o) {
        o.println("\n## Materials\n");
        o.println("The sim tracks seven gathered stocks: " + String.join(", ", Materials.SIM) + ".\n");
        o.println("| Stock | Where it comes from |\n|---|---|");
        for (int m = 0; m < Materials.NSIM; m++) o.printf("| %s | %s |%n", Materials.SIM[m], Materials.SIM_WHERE[m]);
        for (int k = 0; k < Materials.NKIND; k++) {
            o.printf("%n### %s%n%n| Material | From | Source | Used for |%n|---|---|---|---|%n", Materials.KIND_NAME[k]);
            for (Materials.Material m : Materials.ALL)
                if (m.kind() == k) o.printf("| %s | %s | %s | %s |%n", m.name(), Units.year(m.year()), md(m.from()), md(m.use()));
        }
    }

    /** An animal density for the table: whole numbers from 10 up, 2 significant figures below. */
    static String density(double d) { return d == 0 ? "-" : d >= 10 ? String.format("%.0f", d) : String.format("%.2g", d); }

    /** The animals table: densities by habitat, growth rate, size. */
    static void animals(PrintStream o) {
        o.println("\n## Animals\n");
        o.println("Head per km2 in forest / open land / water; r = fastest yearly growth. The browser shows the wild ones in each place"
                + " (one place = 16 km2) and the kept ones in the camp. Nobody hunts or herds them yet. [src~]\n");
        for (int g = 0; g < Animals.NGROUP; g++) {
            o.printf("%n### %s%n%n| Species | Latin | kg | Forest | Open | Water | r | Young | Lives | Diet | Danger | Here | Kept from | Notes |%n"
                    + "|---|---|---|---|---|---|---|---|---|---|---|---|---|---|%n", Animals.GROUP_NAME[g]);
            for (Animals.Animal a : Animals.ALL) {
                if (a.group != g) continue;
                String here = a.mountain ? "mountains (not on this map)" : a.withPeople > 0 ? "with people" : !a.wild() ? "kept only" : (a.from == Animals.ALWAYS ? "always" : "from " + Units.year(a.from))
                        + (a.until == Animals.STILL ? "" : " until " + Units.year(a.until));
                o.printf("| %s | *%s* | %s | %s | %s | %s | %.2f | %d | %.0f | %s | %s | %s | %s | %s |%n", a.one, a.latin,
                        a.kg == 0 ? "-" : a.kg < 1 ? String.format("%.2g", a.kg) : String.format("%.0f", a.kg),
                        density(a.forest), density(a.open), density(a.water), a.r, a.litter, a.life,
                        Animals.DIET_NAME[a.diet], Animals.DANGER_NAME[a.danger], here,
                        a.domYear == Animals.STILL ? "-" : Units.year(a.domYear), md(a.notes));
            }
        }
    }

    /** "-" for an empty string. */
    static String or(String s) { return s.isEmpty() ? "-" : s; }

    /** When crop c reaches this land, in words. */
    static String here(Crops.Crop c) { return c.here() == Crops.NEVER ? "never (too cold)" : Units.year(c.here()); }

    /** The crops tables, by kind. */
    static void crops(PrintStream o) {
        o.println("\n## Crops\n");
        o.println("Every plant people are known to have domesticated, by kind. *Domesticated* is the first good evidence of the"
                + " domestic form (or of sowing, for the founder cereals); *where* is the centre it came from; *here* is when it"
                + " was first grown in a cool temperate land like central Europe or Britain, or *never* if it will not ripen"
                + " outdoors there. Yield is a traditional harvest before modern breeding and fertiliser, in kg of the crop a"
                + " hectare; kcal per kg of what is harvested (0 = not eaten). Days = sowing or flowering to harvest. [src~]\n");
        o.println("Sources: Zohary, Hopf and Weiss, *Domestication of Plants in the Old World* (4th ed. 2012); Meyer, DuVal and"
                + " Jensen 2012, *Patterns and processes in crop domestication* (New Phytologist, 203 food crops); Larson et al."
                + " 2014 (PNAS) for the centres; Fuller (Africa, India, China), Piperno (the Americas) and Denham (New Guinea) for"
                + " the archaeobotany; FAO crop profiles and USDA food tables for yields and kcal.\n");
        int[] perKind = new int[Crops.NKIND], perRegion = new int[Crops.NREGION];
        for (Crops.Crop c : Crops.ALL) { perKind[c.kind()]++; perRegion[c.region()]++; }
        o.println("| Centre of domestication | Crops |\n|---|---|");
        for (int r = 0; r < Crops.NREGION; r++) o.printf("| %s | %d |%n", Crops.REGION_NAME[r], perRegion[r]);
        for (int k = 0; k < Crops.NKIND; k++) {
            o.printf("%n### %s (%d)%n%n| Crop | Latin | Domesticated | Where | Here | Yield kg/ha | kcal/kg | Days | Notes |%n"
                    + "|---|---|---|---|---|---|---|---|---|%n", Crops.KIND_NAME[k], perKind[k]);
            List<Crops.Crop> cs = new ArrayList<>();
            for (Crops.Crop c : Crops.ALL) if (c.kind() == k) cs.add(c);
            cs.sort((a, b) -> Integer.compare(a.year(), b.year()));
            for (Crops.Crop c : cs)
                o.printf("| %s | *%s* | %s | %s | %s | %s | %s | %d | %s |%n", c.name(), c.latin(), Units.year(c.year()),
                        Crops.REGION_NAME[c.region()], here(c), c.kgHa() == 0 ? "-" : String.format("%,d", c.kgHa()),
                        c.kcalKg() == 0 ? "-" : String.format("%,d", c.kcalKg()), c.days(), md(c.notes()));
        }
    }

    /** What was first domesticated, and first grown here, in each era. */
    static void cropsByPeriod(PrintStream o) {
        o.println("\n## Crops by period\n");
        o.println("What was first domesticated in each era, anywhere in the world, and what reached this land in it.\n");
        o.println("| Era | Newly domesticated | Newly grown here |\n|---|---|---|");
        for (Eras.Era e : Eras.ALL) {
            List<String> dom = new ArrayList<>(), here = new ArrayList<>();
            for (Crops.Crop c : Crops.ALL) {
                if (c.year() >= e.from() && c.year() < e.to()) dom.add(c.name());
                if (c.here() != Crops.NEVER && c.here() >= e.from() && c.here() < e.to()) here.add(c.name());
            }
            if (dom.isEmpty() && here.isEmpty()) continue;
            o.printf("| %s | %s | %s |%n", e.name(), dom.isEmpty() ? "-" : String.join(", ", dom), here.isEmpty() ? "-" : String.join(", ", here));
        }
    }

    /** What the fields, gardens and orchards grow, year by year. */
    static void rotations(PrintStream o) {
        o.println("\n## What the fields grow\n");
        o.println("**In the sim**: once the tribe knows farming, its fields grow the year's rotation: the three best staples"
                + " (cereals, pseudocereals, roots) that exist by the tech year and ripen here, plus the best pulse. A hectare"
                + " gives their average kcal, times the farming tech and the year's luck. Crops of the Near East, Mediterranean,"
                + " Europe and Central Asia count from their domestication (the sim's tech clock is world-first); crops from"
                + " farther away from when they first reached a land like this one.\n");
        o.println("Beside the fields: a **kitchen garden** of the six best vegetables and garden roots (about 200 m2 a person, with"
                + " herbs), **orchards** of the three best fruit and nut trees (planted in winter, bearing after 5 years), a **fibre"
                + " plot** of flax or hemp for the fibre stock, and a **trade plot** of the best cloth dye, oil seed and drug or"
                + " brewing herb, which the neighbours take in trade.\n");
        o.println("| From | Field rotation | kcal a hectare | Garden | Orchard | Fibre | Trade crops |\n|---|---|---|---|---|---|---|");
        String last = "";
        java.util.TreeSet<Integer> years = new java.util.TreeSet<>();
        for (Crops.Crop c : Crops.ALL) if (c.here() != Crops.NEVER && c.simYear() >= Techs.get("farming").year) years.add(c.simYear());
        years.add(Techs.get("farming").year);
        for (int y : years) {
            String row = String.format("%s | %,d | %s | %s | %s | %s", Crops.names(Crops.rotation(y)), Crops.kcalHa(y),
                    or(Crops.names(Crops.garden(y))), or(Crops.names(Crops.orchard(y))), or(Crops.names(Crops.fibre(y))), or(Crops.names(Crops.goods(y))));
            if (row.equals(last)) continue;
            last = row;
            o.printf("| %s | %s |%n", Units.year(y), row);
        }
    }
}
