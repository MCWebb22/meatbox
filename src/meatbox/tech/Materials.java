package meatbox.tech;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  MATERIALS  -  what things are made of, and the reagents that work on them.
 * =============================================================================
 *  The catalogue: one line per material,
 *      m(name, KIND, tech when people first used it, "where it comes from", "what it is used for")
 *
 *  THE 7 GATHERED MATERIALS (SIM): the sim only tracks seven stocks. Wood is the
 *  woodpile (World.wood, shared with the fire); the rest are World.mat[]. Each
 *  stands for a family of the catalogue: "stone" is flint, quartzite, granite;
 *  "ore" is bog iron and any metal ore; "fibre" is grass, reed, bast, flax, wool.
 */
public final class Materials {
    private Materials() {}

    // ---- the gathered stocks ---------------------------------------------------------
    public static final int S_WOOD = 0, S_STONE = 1, S_FIBRE = 2, S_HIDE = 3, S_BONE = 4, S_CLAY = 5, S_ORE = 6, NSIM = 7;
    public static final String[] SIM = {"wood", "stone", "fibre", "hide", "bone", "clay", "ore"};
    public static final String[] SIM_WHERE = {
        "felled trees (the woodpile)", "river gravel and banks", "grass, reeds and saplings anywhere open",
        "a by-product of foraging (game)", "a by-product of foraging (game)", "river banks", "bog iron and gravels by the river"};

    /** Index of a gathered stock by its name; fails loudly if there is none. */
    public static int simId(String name) {
        for (int i = 0; i < NSIM; i++) if (SIM[i].equals(name)) return i;
        throw new IllegalArgumentException("no gathered material " + name);
    }

    public static final int STONE = 0, WOOD = 1, FIBRE = 2, ANIMAL = 3, EARTH = 4, MINERAL = 5, METAL = 6,
                            REAGENT = 7, DYE = 8, MEDICINE = 9, FUEL = 10, SYNTHETIC = 11, NKIND = 12;
    public static final String[] KIND_NAME = {"Stone", "Wood and plant", "Fibre", "Animal", "Earth and clay",
        "Minerals and ores", "Metals and alloys", "Reagents and chemicals", "Dyes and pigments", "Medicines and drugs",
        "Fuels", "Synthetic materials"};

    /**
     * A material: name, kind (STONE, WOOD...), the tech that brings it into use, where it comes from, its uses.
     */
    public record Material(String name, int kind, String tech, String from, String use) {
        /** First year its tech is known. */
        public int year() { return Techs.get(tech).year; }
    }

    public static final List<Material> ALL = new ArrayList<>();
    /** Adds a material to the catalogue. */
    static void m(String name, int kind, String tech, String from, String use) { ALL.add(new Material(name, kind, tech, from, use)); }

    static {
        // ---- stone ----
        m("Flint and chert", STONE, "oldowan", "nodules in chalk and limestone", "knapped blades, scrapers, strike-a-lights");
        m("Obsidian", STONE, "blades", "volcanic glass (Anatolia, Melos, Lipari)", "the sharpest edges; traded hundreds of km");
        m("Quartzite", STONE, "oldowan", "river cobbles", "hand axes, hammerstones");
        m("Basalt", STONE, "oldowan", "lava flows", "choppers, querns, grinding stones");
        m("Greenstone and jadeite", STONE, "polished_axe", "Alpine and Cornish outcrops (Monte Viso jadeite)", "polished axes, prestige");
        m("Sandstone", STONE, "grinding", "sedimentary beds", "querns, whetstones, building");
        m("Limestone", STONE, "plaster", "sedimentary beds", "building, burnt for lime");
        m("Granite", STONE, "bronze", "intrusive igneous rock", "monuments, millstones");
        m("Marble", STONE, "iron", "metamorphosed limestone (Paros, Carrara)", "sculpture, temples");
        m("Slate", STONE, "iron", "metamorphic", "roofing, writing tablets");
        m("Soapstone", STONE, "grinding", "talc schist", "carved bowls, lamps, moulds");
        // ---- wood and plant ----
        m("Oak", WOOD, "polished_axe", "deciduous forest", "posts, beams, ships, barrels, tannin bark");
        m("Ash", WOOD, "hafting", "deciduous forest", "tool handles, spear shafts, wheels");
        m("Yew", WOOD, "wood_spear", "forest understorey", "bows (heart- and sapwood), spears (Clacton)");
        m("Hazel", WOOD, "basketry", "coppiced woodland", "wattle, hurdles, nuts");
        m("Willow and osier", WOOD, "basketry", "river banks", "baskets, wattle; bark has salicin");
        m("Birch and its bark", WOOD, "birch_tar", "boreal forest", "tar, containers, canoes, tinder");
        m("Pine and spruce", WOOD, "wood_spear", "conifer forest", "Schoeningen spears, resin, pitch, masts");
        m("Elm", WOOD, "bow", "deciduous forest", "bows (Holmegaard), hubs, water pipes");
        m("Reed and rush", WOOD, "basketry", "marshes", "thatch, mats, arrow shafts, rushlights");
        m("Straw", WOOD, "farming", "cereal stalks", "thatch, daub, bedding, baskets");
        m("Bamboo", WOOD, "fishing", "tropical and East Asian", "scaffolds, pipes, fire lances");
        m("Papyrus", WOOD, "writing", "Nile marshes", "writing sheets, boats, rope");
        m("Cork", WOOD, "iron", "cork oak bark", "stoppers, floats");
        // ---- fibre ----
        m("Plant bast (lime, nettle, willow)", FIBRE, "cordage", "inner bark and stems", "cord, nets, cloth");
        m("Sinew", FIBRE, "hide_clothes", "tendons of game", "thread, bow backing, hafting binding");
        m("Flax and linen", FIBRE, "weaving", "Linum usitatissimum (wild flax fibres at Dzudzuana ~30 kya)", "linen cloth, thread, sails");
        m("Hemp", FIBRE, "weaving", "Cannabis sativa", "rope, sailcloth, early paper");
        m("Wool", FIBRE, "wool", "sheep (also goat, camelid)", "cloth, felt");
        m("Cotton", FIBRE, "weaving", "Mehrgarh ~5,000 BCE; Americas separately", "cloth");
        m("Silk", FIBRE, "weaving", "Bombyx mori cocoons, China", "luxury cloth, strings, paper");
        m("Jute and sisal", FIBRE, "spinning_jenny", "Bengal jute; Agave sisalana", "sacks, twine");
        // ---- animal ----
        m("Hide and fur", ANIMAL, "hide_clothes", "hunted and herded animals", "clothes, tents, bags, shields");
        m("Leather", ANIMAL, "tanning", "hide tanned with bark tannins", "shoes, straps, armour, buckets");
        m("Rawhide and parchment", ANIMAL, "tanning", "scraped, stretched, dried hide", "lashings, drums, writing (vellum)");
        m("Bone", ANIMAL, "bone_tools", "butchered animals", "needles, awls, points, flutes, glue");
        m("Antler", ANIMAL, "bone_tools", "deer, shed each year", "picks, harpoons, combs, handles");
        m("Ivory", ANIMAL, "bone_tools", "mammoth, elephant, walrus tusk", "carvings, beads");
        m("Horn", ANIMAL, "tanning", "cattle, goats, sheep", "composite bows, lantern panes, cups");
        m("Gut", ANIMAL, "hide_clothes", "intestine", "bow strings, waterproof parkas, sausage");
        m("Feathers", ANIMAL, "bow", "birds", "fletching, insulation, quills for writing");
        m("Shell", ANIMAL, "ochre", "molluscs", "beads, scrapers, lime, Tyrian purple");
        m("Animal fat and tallow", ANIMAL, "lamp", "rendered fat", "lamps, candles, soap, waterproofing");
        m("Beeswax", ANIMAL, "pottery", "wild then kept bees (pots ~7,000 BCE)", "lost-wax casting, candles, sealing");
        m("Hide glue", ANIMAL, "hide_clothes", "boiled hide and bone", "composite bows, joinery");
        m("Milk", ANIMAL, "dairy", "cattle, sheep, goats", "cheese, butter; casein glue and paint");
        // ---- earth and clay ----
        m("Clay", EARTH, "fired_clay", "river banks, weathered rock", "pottery, daub, bricks, loom weights, moulds");
        m("Daub (clay, dung, straw)", EARTH, "wattle_daub", "mixed on site", "wall rendering");
        m("Mud and mudbrick", EARTH, "mudbrick", "alluvial soils", "walls (Jericho, Catalhoeyuek, Uruk)");
        m("Fired brick", EARTH, "fired_brick", "clay fired at ~900-1100 C", "walls, drains, kilns");
        m("Lime", EARTH, "plaster", "limestone burnt at ~900 C", "plaster, mortar, whitewash, tanning");
        m("Volcanic ash (pozzolana)", EARTH, "concrete", "Pozzuoli, Italy", "Roman concrete that sets underwater");
        m("Portland cement", EARTH, "portland_cement", "limestone and clay burnt at ~1450 C", "concrete");
        m("Concrete", EARTH, "concrete", "cement, sand, gravel, water", "foundations, domes (Pantheon), everything modern");
        m("Turf and sod", EARTH, "timber_round", "grassland", "roofs and walls (Iceland, Scotland)");
        m("Glass", EARTH, "glass", "sand, soda or potash, lime", "beads, vessels, windows, lenses");
        m("Porcelain", EARTH, "potters_wheel", "kaolin fired at ~1300 C (China, Tang-Song)", "fine ware");
        // ---- minerals and ores ----
        m("Native copper", MINERAL, "copper_cold", "Anatolia, Great Lakes (Old Copper Complex)", "hammered beads and awls");
        m("Malachite and azurite", MINERAL, "smelting", "copper carbonates", "copper ore, green and blue pigment");
        m("Chalcopyrite", MINERAL, "bronze", "copper iron sulphide", "most copper after ~3,000 BCE");
        m("Cassiterite", MINERAL, "bronze", "tin oxide (Cornwall, Erzgebirge, Afghanistan)", "tin for bronze");
        m("Galena", MINERAL, "smelting", "lead sulphide", "lead, silver by cupellation, kohl");
        m("Bog iron and haematite", MINERAL, "iron", "bogs, river gravels; red iron oxide", "bloomery iron");
        m("Magnetite and lodestone", MINERAL, "compass", "iron oxide", "ore, compass needles");
        m("Cinnabar", MINERAL, "ochre", "mercury sulphide", "vermilion pigment, mercury");
        m("Salt", MINERAL, "pottery", "brine springs, sea, rock salt (Hallstatt mines)", "preserving meat and fish, tanning");
        m("Natron", MINERAL, "glass", "Wadi Natrun soda lakes", "glass flux, mummification, soap");
        m("Alum", MINERAL, "tanning", "alunite, Anatolian and Italian mines", "mordant for dyes, tawing leather");
        m("Sulphur", MINERAL, "gunpowder", "volcanic deposits", "gunpowder, fumigation, vulcanising rubber");
        m("Saltpetre", MINERAL, "gunpowder", "nitre beds, cave and dung deposits", "gunpowder (75%), food curing");
        m("Gold", MINERAL, "copper_cold", "river placers (Varna ~4,500 BCE)", "ornament, coin");
        m("Silver", MINERAL, "smelting", "cupelled from lead ore", "coin, ornament");
        m("Coal", MINERAL, "coke_iron", "seams (used in China from ~1000 BCE)", "fuel, coke, gas");
        m("Petroleum and bitumen", MINERAL, "mudbrick", "seeps (Mesopotamian bitumen), wells from 1859", "mortar, waterproofing, fuel, plastics");
        m("Bauxite", MINERAL, "power_grid", "aluminium ore", "aluminium (Hall-Heroult 1886)");
        m("Uranium ore", MINERAL, "fission", "pitchblende", "nuclear fuel");
        m("Quartz sand and silicon", MINERAL, "glass", "sand", "glass; silicon chips");
        m("Lithium", MINERAL, "li_ion", "brines and spodumene", "batteries");
        // ---- metals and alloys ----
        m("Copper", METAL, "smelting", "smelted at ~1085 C", "tools, wire, pipes");
        m("Arsenical bronze", METAL, "smelting", "copper with arsenic ores", "harder than copper (before tin)");
        m("Tin bronze", METAL, "bronze", "copper with ~10% tin", "tools, weapons, bells, statues");
        m("Lead", METAL, "smelting", "galena", "pipes (Latin plumbum), sling shot, roofing, type metal");
        m("Wrought iron", METAL, "iron", "bloom hammered free of slag", "tools, nails, chain");
        m("Steel", METAL, "steel", "iron with 0.2-1.5% carbon", "edges, springs, everything after Bessemer");
        m("Wootz and crucible steel", METAL, "steel", "South India and Sri Lanka ~300 BCE", "Damascus blades");
        m("Cast iron", METAL, "cast_iron", "iron with ~3-4% carbon, from a blast furnace", "pots, cannon, bridges, pipes");
        m("Brass", METAL, "iron", "copper and zinc (calamine)", "coins (Roman sestertius), instruments");
        m("Pewter", METAL, "iron", "tin with lead or antimony", "tableware");
        m("Mercury", METAL, "pharmacy", "roasted cinnabar", "gold extraction, mirrors, thermometers, medicine (toxic)");
        m("Zinc", METAL, "puddling", "distilled (India ~1300; Europe 1738)", "brass, galvanising");
        m("Aluminium", METAL, "power_grid", "electrolysis of alumina", "aircraft, cans");
        m("Stainless steel", METAL, "haber", "steel with chromium (1913)", "cutlery, surgery, plants");
        m("Titanium", METAL, "jet", "Kroll process 1940", "jets, implants");
        // ---- reagents and chemicals ----
        m("Potash and lye", REAGENT, "soap", "wood ash leached in water", "soap, glass, bleaching");
        m("Soda ash", REAGENT, "glass", "plant ash (barilla), natron; Leblanc 1791, Solvay 1861", "glass, soap");
        m("Vinegar", REAGENT, "fermenting", "soured wine or beer", "pickling, cleaning, acid for verdigris and white lead");
        m("Tannin (oak, sumac, chestnut bark)", REAGENT, "tanning", "bark, galls", "tanning leather, ink, mordant");
        m("Birch tar and pine pitch", REAGENT, "birch_tar", "dry distillation of bark and resinous wood", "glue, caulking ships");
        m("Charcoal", REAGENT, "smelting", "wood burnt in a clamp with little air", "the reducing fuel of all smelting until coke");
        m("Flux (limestone, borax)", REAGENT, "iron", "minerals", "slag making in furnaces, soldering");
        m("Iron gall ink", REAGENT, "paper", "oak galls with iron sulphate", "writing (medieval to 1900s)");
        m("Vitriol (sulphuric acid)", REAGENT, "distilling", "roasted iron or copper sulphate; lead chamber 1746", "dyeing, metal pickling, fertiliser");
        m("Aqua fortis (nitric acid)", REAGENT, "distilling", "saltpetre with vitriol", "parting gold and silver, etching");
        m("Aqua regia", REAGENT, "distilling", "nitric and hydrochloric acid", "dissolving gold");
        m("Alcohol (distilled ethanol)", REAGENT, "distilling", "fermented then distilled", "solvent, antiseptic, drink");
        m("Gum arabic", REAGENT, "writing", "acacia sap", "binder for ink and paint");
        m("Mordants (alum, iron, tin salts)", REAGENT, "tanning", "minerals", "fixing dyes to cloth");
        m("Chlorine and bleach", REAGENT, "chlorination", "electrolysis of brine", "disinfecting water, bleaching");
        m("Ammonia", REAGENT, "haber", "Haber-Bosch from air and hydrogen", "fertiliser, explosives");
        m("Nitroglycerine", REAGENT, "dynamite", "glycerol with nitric and sulphuric acid", "dynamite, heart medicine");
        // ---- dyes and pigments ----
        m("Red and yellow ochre", DYE, "ochre", "iron oxide earths", "body paint, cave art, burials");
        m("Charcoal and manganese black", DYE, "ochre", "charcoal, manganese oxide", "cave paintings");
        m("Woad and indigo", DYE, "weaving", "Isatis tinctoria, Indigofera", "blue");
        m("Madder", DYE, "weaving", "Rubia tinctorum root", "red (Mohenjo-daro cotton)");
        m("Weld and saffron", DYE, "weaving", "Reseda luteola, Crocus sativus", "yellow");
        m("Kermes and cochineal", DYE, "wool", "scale insects", "crimson and scarlet");
        m("Tyrian purple", DYE, "wool", "Murex sea snails (~10,000 snails per gram)", "royal purple");
        m("Egyptian blue", DYE, "glass", "calcium copper silicate", "the first synthetic pigment (~2,500 BCE)");
        m("Lead white", DYE, "smelting", "lead corroded in vinegar fumes", "paint (toxic)");
        m("Mauveine and aniline dyes", DYE, "bessemer", "coal tar (Perkin 1856)", "the first synthetic dyes");
        // ---- medicines and drugs ----
        m("Willow bark", MEDICINE, "fire", "Salix (salicin)", "pain and fever; led to aspirin");
        m("Yarrow and chamomile", MEDICINE, "fire", "El Sidron Neanderthal dental calculus", "wounds, digestion");
        m("Honey", MEDICINE, "fire", "wild bees (Cueva de la Arana painting)", "wound dressing, food");
        m("Opium poppy", MEDICINE, "farming", "Papaver somniferum (Neolithic Europe)", "pain relief, sleep, addiction");
        m("Ephedra", MEDICINE, "fermenting", "Ephedra sinica", "asthma, stimulant (soma?)");
        m("Cannabis", MEDICINE, "fermenting", "Cannabis sativa", "pain, ritual (Jirzankal ~500 BCE)");
        m("Henbane, mandrake, belladonna", MEDICINE, "medicine_texts", "Solanaceae", "anaesthesia, poison");
        m("Garlic", MEDICINE, "medicine_texts", "Allium sativum", "Ebers papyrus remedy");
        m("Cinchona bark", MEDICINE, "musket", "Andes", "quinine against malaria");
        m("Foxglove (digitalis)", MEDICINE, "vaccine", "Digitalis purpurea (Withering 1785)", "heart failure");
        m("Ether and chloroform", MEDICINE, "anaesthesia", "alcohol and acid; chloroform 1847", "surgical anaesthesia");
        m("Carbolic acid", MEDICINE, "germ_theory", "coal tar phenol", "antiseptic");
        m("Morphine", MEDICINE, "anaesthesia", "isolated from opium 1804", "pain");
        m("Aspirin", MEDICINE, "aspirin", "acetylsalicylic acid", "pain, fever, clotting");
        m("Salvarsan", MEDICINE, "haber", "arsenic compound (Ehrlich 1910)", "syphilis: the first chemotherapy");
        m("Sulfonamides", MEDICINE, "penicillin", "Prontosil 1935", "bacterial infections");
        m("Penicillin and later antibiotics", MEDICINE, "penicillin", "Penicillium mould, then streptomycin 1943", "infections");
        m("Insulin", MEDICINE, "insulin", "pancreas, later recombinant (1978)", "diabetes");
        // ---- fuels ----
        m("Firewood", FUEL, "fire", "forest", "heat and cooking");
        m("Dung", FUEL, "cattle", "dried cattle dung", "fuel where trees are scarce");
        m("Peat", FUEL, "iron", "bogs", "fuel");
        m("Olive and seed oil", FUEL, "farming", "pressed fruit and seeds", "lamps, food, soap");
        m("Whale oil", FUEL, "rifle", "rendered blubber", "lamps (18th-19th c.)");
        m("Coke", FUEL, "coke_iron", "coal baked without air", "iron smelting");
        m("Town gas", FUEL, "gas_light", "coal heated in retorts", "street and house lighting");
        m("Kerosene", FUEL, "rifle", "refined petroleum (1850s)", "lamps");
        m("Petrol and diesel", FUEL, "ic_engine", "refined petroleum", "engines");
        m("Electricity", FUEL, "power_grid", "generators: coal, water, nuclear, wind, sun", "light, motors, heat");
        // ---- synthetic ----
        m("Vulcanised rubber", SYNTHETIC, "puddling", "latex with sulphur (Goodyear 1839)", "tyres, hoses, seals");
        m("Celluloid", SYNTHETIC, "germ_theory", "cellulose nitrate (1870)", "film, combs");
        m("Bakelite", SYNTHETIC, "plastic", "phenol and formaldehyde", "radios, telephones, switches");
        m("Nylon", SYNTHETIC, "plastic", "polyamide (Carothers 1935)", "stockings, rope, parachutes");
        m("Polyethylene", SYNTHETIC, "plastic", "ICI 1933", "bags, bottles, cable insulation");
        m("PVC", SYNTHETIC, "plastic", "polyvinyl chloride", "pipes, window frames");
        m("Kevlar", SYNTHETIC, "transistor", "aramid (Kwolek 1965)", "armour, ropes");
        m("Carbon fibre", SYNTHETIC, "ic_chip", "baked polyacrylonitrile", "aircraft, bicycles");
    }

    public static final int N = ALL.size();
}
