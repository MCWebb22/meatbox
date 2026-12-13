package meatbox.tech;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * =============================================================================
 *  TECHS  -  what people can know, with the first known date for each.
 * =============================================================================
 *  One line per technology:
 *      t(key, name, first year, "needs other keys", "what and where first")
 *  Years are calendar years, negative = BCE, and mean "earliest good evidence
 *  anywhere". Many are debated; the note says where. All dates are [src~]
 *  (recalled from the archaeology and history literature, not looked up line by
 *  line) unless marked otherwise.
 *
 *  .fx(FX_x, value) = what the technology does in the sim on its own. The tribe
 *  always uses the BEST value among the techs it knows (Research.best). Tools
 *  and clothes do their work through Items (the kit), houses through Structures.
 *
 *  How the sim learns: nothing follows these dates. People find, teach and lose
 *  techs (meatbox.knowledge); the dates only set how hard each step is
 *  (Know.DIFF) and the "lives like" year (Research.year).
 */
public final class Techs {
    private Techs() {}

    // ---- what a tech can do directly (best value wins) -------------------------------
    public static final int FX_FORAGE = 0;   // % of wild food yield (100 = foraging only). Farming stand-in until fields exist
    public static final int FX_SPOIL  = 1;   // the store loses 1/value a day (Config.STORE_SPOIL = 800 baseline)
    public static final int FX_BUILD  = 2;   // % building speed (cranes, saws, power tools)
    public static final int FX_PACE   = 3;   // % research speed (writing, printing, universities)
    public static final int NFX = 4;
    public static final String[] FX_NAME = {"wild food %", "store keeps (1/x per day)", "building speed %", "research speed %"};

    public static final class Tech {
        public final int id;
        public final String key, name, what;
        public final int year;
        public final String[] needs;
        public final int[] fx = new int[NFX];
        public int[] needIds = new int[0];
        Tech(int id, String key, String name, int year, String needs, String what) {
            this.id = id; this.key = key; this.name = name; this.year = year; this.what = what;
            this.needs = needs.isBlank() ? new String[0] : needs.trim().split("\\s+");
        }
        /** Gives the tech a direct effect in the sim (FX_ index and value). */
        public Tech fx(int which, int value) { fx[which] = value; return this; }
        /** The era the tech belongs to. */
        public Eras.Era era() { return Eras.of(year); }
    }

    public static final List<Tech> ALL = new ArrayList<>();
    public static final Map<String, Tech> BY_KEY = new HashMap<>();

    /** Adds a tech: key, name, first known year, the keys it builds on (space-separated) and what it is. */
    static Tech t(String key, String name, int year, String needs, String what) {
        Tech t = new Tech(ALL.size(), key, name, year, needs, what);
        if (BY_KEY.put(key, t) != null) throw new IllegalStateException("tech twice: " + key);
        ALL.add(t);
        return t;
    }

    /** The tech with this key; fails loudly on a typo. */
    public static Tech get(String key) {
        Tech t = BY_KEY.get(key);
        if (t == null) throw new IllegalArgumentException("no tech " + key);
        return t;
    }

    // =================================================================================
    //  LOWER AND MIDDLE PALAEOLITHIC
    // =================================================================================
    static {
        t("lomekwi", "Struck stone flakes (Lomekwian)", -3_300_000, "", "Lomekwi 3, Kenya: big anvil-struck flakes, before Homo");
        t("oldowan", "Oldowan choppers and flakes", -2_600_000, "lomekwi", "Gona and Ledi-Geraru, Ethiopia; butchery cut marks");
        t("acheulean", "Acheulean hand axe", -1_760_000, "oldowan", "Kokiselei, Kenya; the same tear-drop design for 1.5 million years");
        t("fire", "Controlled fire", -1_000_000, "oldowan", "Wonderwerk Cave, South Africa ~1 Mya; habitual hearths by ~400,000 years ago (Qesem, Beeches Pit)");
        t("wood_spear", "Sharpened wooden spear", -400_000, "acheulean", "Clacton spear tip ~400 kya; Schoeningen spears ~300 kya, Germany");
        t("branch_hut", "Branch hut on a stone ring", -380_000, "fire", "Terra Amata, Nice (debated); windbreaks long before");
        t("levallois", "Prepared-core (Levallois) flaking", -300_000, "acheulean", "Africa and Eurasia; planned flakes of set shape");
        t("hafting", "Hafting stone points onto shafts", -300_000, "levallois wood_spear", "Kathu Pan 1 points may be ~500 kya; common by ~300 kya");
        t("birch_tar", "Birch-bark tar glue", -200_000, "fire hafting", "Campitello, Italy; Koenigsaue; made by dry distillation");
        t("heat_treat", "Heat-treating stone", -164_000, "fire", "Pinnacle Point, South Africa: silcrete baked to flake better");
        t("hide_clothes", "Scraped-hide clothing", -120_000, "hafting", "Contrebandiers Cave bone tools for hide and fur; lice genetics ~83-170 kya");
        t("ochre", "Ochre pigment processing", -100_000, "fire", "Blombos Cave ochre-mixing kits in abalone shells");
        t("water_vessel", "Water containers (eggshell, gourd, skin)", -60_000, "hide_clothes", "Diepkloof ostrich-eggshell canteens ~60 kya; skin bags rot and leave no trace");
        t("bow", "Bow and arrow", -64_000, "hafting", "Sibudu Cave points with poison residue ~64 kya; Grotte Mandrin ~54 kya");
        t("cordage", "Twisted plant-fibre cord", -50_000, "hafting", "Abri du Maras, France: three-ply cord made by Neanderthals");
    }

    // =================================================================================
    //  UPPER PALAEOLITHIC
    // =================================================================================
    static {
        t("blades", "Blade and burin toolkits", -50_000, "levallois", "long parallel blades; burins for carving bone and antler");
        t("bone_tools", "Bone, antler and ivory tools", -45_000, "blades", "awls, points, Katanda harpoons (~90 kya, debated)");
        t("needle", "Eyed bone needle (fitted, sewn clothes)", -45_000, "bone_tools cordage", "Denisova Cave ~50-45 kya; Europe ~26 kya");
        t("lamp", "Stone fat lamp", -40_000, "fire", "hollowed stone burning animal fat; Lascaux has ~100");
        t("fishing", "Fishing gear (gorge, hook, harpoon)", -42_000, "bone_tools cordage", "Jerimalai, Timor: deep-sea fish ~42 kya; shell hooks Okinawa ~23 kya");
        t("tent", "Hide tent on a pole frame", -30_000, "needle", "indirect: hearth and post patterns; Pincevent Magdalenian ~12,000 BCE");
        t("fired_clay", "Fired clay figures", -29_000, "fire", "Dolni Vestonice, Czechia: the Venus figure and kiln-like hearths");
        t("grinding", "Grinding stones for seed flour", -30_000, "blades", "Pavlov / Bilancino / Kostenki grindstones with starch");
        t("basketry", "Basketry, netting and weaving of plant fibre", -26_000, "cordage", "Dolni Vestonice and Pavlov clay impressions of nets and textiles");
        t("bone_hut", "Mammoth-bone dwelling", -25_000, "tent", "Kostenki 11 ~25 kya; Mezhyrich, Ukraine ~15 kya");
        t("brush_hut", "Brush hut of branches and grass", -21_000, "basketry", "Ohalo II, Sea of Galilee: six huts with grass bedding");
        t("atlatl", "Spear-thrower (atlatl)", -20_000, "hafting bone_tools", "Combe Sauniere, France ~17.5 kya; maybe earlier in Australia");
        t("microliths", "Microliths (small blades set in rows)", -20_000, "blades", "Africa ~70 kya, widespread in Eurasia 20-10 kya");
        t("pottery", "Pottery vessels", -18_000, "fired_clay", "Xianrendong Cave, China ~20,000 years ago; Japan Jomon ~16 kya");
        t("dog", "Domestic dog", -13_000, "bow", "Bonn-Oberkassel burial ~14,200 years ago; genetic estimates 15-30 kya");
    }

    // =================================================================================
    //  EPIPALAEOLITHIC, MESOLITHIC, NEOLITHIC
    // =================================================================================
    static {
        t("sickle", "Flint sickle for wild grain", -12_500, "microliths", "Natufian Levant: glossy sickle blades in bone hafts");
        t("storage_pit", "Storage pits and granaries", -9_500, "sickle", "Dhra', Jordan: raised-floor granaries ~9,500 BCE")
            .fx(FX_SPOIL, 1400);
        t("timber_round", "Timber-post round house", -9_000, "brush_hut", "Star Carr, England ~9,000 BCE; Howick, England ~7,600 BCE");
        t("farming", "Cereal farming (wheat, barley, lentils)", -9_500, "sickle grinding", "Fertile Crescent: einkorn, emmer, barley; also rice China ~7,000 BCE")
            .fx(FX_FORAGE, 150);
        t("temple", "Monumental shrine", -9_500, "farming", "Goebekli Tepe, Turkey: carved T-pillars ~9,500 BCE");
        t("goat_sheep", "Domestic goats and sheep", -8_800, "farming", "Zagros and Taurus mountains");
        t("mudbrick", "Sun-dried mudbrick", -8_800, "farming", "Jericho PPNA; Tell Aswad; Catalhoeyuek");
        t("copper_cold", "Cold-hammered native copper", -8_700, "fire", "Shanidar Cave pendant; Cayonu, Turkey");
        t("cattle", "Domestic cattle", -8_500, "goat_sheep", "from aurochs, upper Euphrates; zebu separately in the Indus");
        t("pig", "Domestic pig", -8_500, "farming", "eastern Anatolia; separately in China");
        t("well", "Water wells", -8_400, "farming", "Kissonerga-Mylouthkia, Cyprus ~8,400 BCE; Atlit-Yam well ~6,500 BCE");
        t("polished_axe", "Ground and polished stone axe", -8_500, "farming", "very old in Australia (~45 kya); standard with Neolithic forest clearing")
            .fx(FX_BUILD, 110);
        t("plaster", "Lime plaster", -8_000, "mudbrick", "PPNB plastered floors and skulls, Jericho, Ain Ghazal");
        t("canoe", "Dugout canoe", -8_000, "polished_axe", "Pesse canoe, Netherlands ~8,000 BCE");
        t("fermenting", "Fermented drinks (beer, mead, wine)", -7_000, "pottery farming", "Jiahu, China: rice-honey-fruit drink ~7,000 BCE; wine Georgia ~6,000 BCE");
        t("weaving", "Loom weaving (linen)", -7_000, "basketry farming", "Nahal Hemar linen ~7,000 BCE; Catalhoeyuek; warp-weighted loom later");
        t("dairy", "Milking, cheese and butter", -6_500, "cattle goat_sheep", "milk fats in Anatolian pots ~6,500 BCE; Polish cheese strainers ~5,500 BCE");
        t("wattle_daub", "Wattle and daub walls", -6_000, "basketry polished_axe", "woven hazel panels plastered with clay, dung and straw");
        t("irrigation", "Irrigation canals", -6_000, "farming", "Choga Mami, Iraq; Samarran culture")
            .fx(FX_FORAGE, 170);
        t("longhouse", "Timber longhouse", -5_500, "polished_axe timber_round", "Linear Pottery (LBK) culture, central Europe");
    }

    // =================================================================================
    //  CHALCOLITHIC AND BRONZE AGE
    // =================================================================================
    static {
        t("smelting", "Copper smelting", -5_000, "copper_cold pottery", "Belovode, Serbia ~5,000 BCE; Tal-i Iblis, Iran");
        t("wool", "Woolly sheep and wool cloth", -4_000, "goat_sheep weaving", "selected fleece by ~4,000 BCE in Mesopotamia");
        t("plough", "Ard (scratch plough)", -4_000, "cattle farming", "plough marks under barrows; Mesopotamian seals")
            .fx(FX_FORAGE, 190);
        t("donkey", "Domestic donkey", -4_000, "farming", "north-east Africa, from the African wild ass");
        t("tanning", "Vegetable tanning of leather", -4_000, "hide_clothes pottery", "oak and sumac bark tannins; Egyptian and Mesopotamian leather");
        t("sail", "Sail boats", -4_000, "canoe weaving", "Ubaid boat model ~5,000 BCE; Egyptian Nile sails ~3,500 BCE");
        t("lost_wax", "Lost-wax casting", -3_700, "smelting", "Nahal Mishmar hoard; Mehrgarh amulet ~4,000 BCE");
        t("wheel", "Wheel and wagon", -3_500, "polished_axe cattle", "Bronocice pot, Poland; Ljubljana Marshes wheel ~3,150 BCE; Uruk pictograms");
        t("potters_wheel", "Potter's wheel", -3_500, "pottery wheel", "slow tournette ~4,500 BCE, fast wheel Uruk ~3,500 BCE");
        t("horse", "Domestic horse", -3_500, "cattle", "Botai, Kazakhstan ~3,500 BCE (debated); modern horses from the Don-Volga ~2,200 BCE");
        t("fired_brick", "Kiln-fired brick", -3_500, "mudbrick pottery", "Mesopotamia; Indus cities ~2,600 BCE");
        t("writing", "Writing", -3_200, "potters_wheel", "Uruk proto-cuneiform; Egyptian hieroglyphs ~3,200 BCE")
            .fx(FX_PACE, 120);
        t("bronze", "Tin bronze", -3_300, "smelting", "arsenical bronze earlier; tin bronze Near East ~3,300 BCE")
            .fx(FX_BUILD, 120);
        t("soap", "Soap from fat and ashes", -2_800, "pottery", "Babylonian clay cylinder recipe");
        t("sewers", "Drains, sewers and bathrooms", -2_600, "fired_brick", "Mohenjo-daro and Harappa, Indus valley");
        t("glass", "Glass", -2_300, "smelting", "Mesopotamian beads; Egyptian core-formed vessels ~1,500 BCE");
        t("shadoof", "Shadoof (well sweep)", -2_300, "irrigation", "counterweighted lever for lifting water; Akkadian seals");
        t("chariot", "Spoke-wheeled chariot", -2_000, "wheel horse bronze", "Sintashta, Russian steppe");
        t("cooperage", "Coopered buckets and barrels", -2_500, "bronze", "Egyptian stave buckets; Celtic barrels ~350 BCE");
        t("medicine_texts", "Written medicine", -2_600, "writing", "Imhotep, Egypt; Edwin Smith and Ebers papyri ~1,600-1,500 BCE");
        t("iron_early", "Meteoric and early smelted iron", -1_400, "bronze", "Tutankhamun's meteoric dagger; Hittite smelting");
    }

    // =================================================================================
    //  IRON AGE AND CLASSICAL ANTIQUITY
    // =================================================================================
    static {
        t("iron", "Bloomery iron", -1_200, "iron_early", "spread across the Near East and Mediterranean after the Bronze Age collapse")
            .fx(FX_FORAGE, 200).fx(FX_BUILD, 140);
        t("alphabet", "Alphabet", -1_050, "writing", "Phoenician 22-letter script; Proto-Sinaitic ~1,800 BCE")
            .fx(FX_PACE, 130);
        t("steel", "Quenched steel", -900, "iron", "carburised, quenched and tempered blades");
        t("aqueduct", "Aqueducts and qanats", -700, "irrigation fired_brick", "Persian qanats; Sennacherib's aqueduct at Jerwan ~690 BCE");
        t("coinage", "Coinage", -630, "smelting writing", "Lydia: electrum coins");
        t("crane", "Pulley crane", -515, "iron", "Greek temples; Roman treadwheel crane (polyspastos)")
            .fx(FX_BUILD, 160);
        t("crossbow", "Crossbow", -500, "bronze", "Warring States China");
        t("cast_iron", "Cast iron (blast furnace)", -500, "iron", "China; Europe only from ~1150 CE (Lapphyttan, Sweden)");
        t("rotary_quern", "Rotary quern", -500, "iron", "Iberia and the Mediterranean");
        t("water_mill", "Water wheel and mill", -250, "rotary_quern", "Philo of Byzantium; Roman Barbegal mills ~100 CE");
        t("concrete", "Roman concrete", -200, "plaster", "opus caementicium with volcanic pozzolana");
        t("hypocaust", "Hypocaust underfloor heating", -100, "fired_brick concrete", "Roman baths and villas");
        t("glassblowing", "Glassblowing", -50, "glass iron", "Syro-Palestinian coast; window glass in Rome");
        t("paper", "Paper", 105, "writing", "Cai Lun's report to the Han court; earlier hemp paper ~150 BCE")
            .fx(FX_PACE, 140);
        t("stirrup", "Stirrup", 322, "horse iron", "pair of stirrups on a Jin dynasty figure, China");
    }

    // =================================================================================
    //  MIDDLE AGES
    // =================================================================================
    static {
        t("heavy_plough", "Heavy mouldboard plough", 600, "iron plough", "Slavic lands and northern Europe")
            .fx(FX_FORAGE, 230);
        t("pharmacy", "Apothecary shop", 754, "medicine_texts paper", "Baghdad: the first licensed pharmacies");
        t("horse_collar", "Padded horse collar", 800, "horse heavy_plough", "China ~5th c.; Europe ~9th c.");
        t("three_field", "Three-field rotation", 800, "heavy_plough", "Carolingian Europe")
            .fx(FX_FORAGE, 260);
        t("windmill", "Windmill", 850, "water_mill", "vertical-axle mills of Sistan, Persia; European post mill ~1185");
        t("gunpowder", "Gunpowder", 850, "pharmacy", "Chinese alchemists; military use ~1000");
        t("spinning_wheel", "Spinning wheel", 1000, "weaving", "India or China; Europe 13th c.");
        t("compass", "Magnetic compass", 1040, "iron", "China (Song dynasty); Europe ~1190");
        t("chimney", "Chimney and fireplace", 1185, "fired_brick", "European castles and houses from the 12th c.");
        t("distilling", "Distilled alcohol", 1150, "pharmacy", "Salerno school; aqua vitae");
        t("university", "University", 1088, "paper", "Bologna; al-Qarawiyyin (859) and Nalanda were earlier schools")
            .fx(FX_PACE, 160);
        t("clock", "Mechanical clock", 1280, "water_mill", "verge-and-foliot escapement, English and Italian towers");
        t("spectacles", "Spectacles", 1286, "glassblowing", "Pisa, Italy");
        t("cannon", "Cannon", 1288, "gunpowder cast_iron", "Heilongjiang hand cannon, China; Europe ~1326");
        t("plate_armour", "Full plate armour", 1380, "steel", "Italian and German armourers");
        t("printing", "Movable-type printing press", 1440, "paper clock", "Gutenberg, Mainz; Bi Sheng's clay type ~1040, Korean metal type 1377")
            .fx(FX_PACE, 200);
    }

    // =================================================================================
    //  EARLY MODERN
    // =================================================================================
    static {
        t("musket", "Matchlock musket", 1450, "cannon", "arquebus in Europe and the Ottoman empire");
        t("crosscut_saw", "Two-man crosscut felling saw", 1500, "steel", "felling saws spread in Europe 15th-16th c.")
            .fx(FX_BUILD, 170);
        t("telescope", "Telescope", 1608, "spectacles", "Lippershey, Netherlands");
        t("flintlock", "Flintlock", 1610, "musket", "Marin le Bourgeoys, France");
        t("microscope", "Microscope", 1620, "telescope", "compound microscope ~1590-1620; Leeuwenhoek's bacteria 1676");
        t("seed_drill", "Seed drill and new husbandry", 1701, "heavy_plough", "Jethro Tull, England")
            .fx(FX_FORAGE, 300);
        t("coke_iron", "Coke-smelted iron", 1709, "cast_iron", "Abraham Darby, Coalbrookdale");
        t("steam_atmos", "Atmospheric steam engine", 1712, "coke_iron", "Newcomen, pumping mines");
        t("variolation", "Smallpox inoculation", 1721, "pharmacy", "Lady Mary Wortley Montagu brought Ottoman practice to Britain; older in China and India");
        t("flying_shuttle", "Flying shuttle", 1733, "spinning_wheel", "John Kay");
    }

    // =================================================================================
    //  INDUSTRIAL
    // =================================================================================
    static {
        t("spinning_jenny", "Spinning jenny and water frame", 1765, "flying_shuttle", "Hargreaves 1765; Arkwright's water frame 1769");
        t("watt_engine", "Watt steam engine", 1776, "steam_atmos", "separate condenser")
            .fx(FX_BUILD, 200);
        t("flush_toilet", "Flush toilet with S-trap", 1775, "cast_iron", "Alexander Cumming; Harington's 1596 design");
        t("puddling", "Puddled wrought iron", 1784, "coke_iron", "Henry Cort");
        t("vaccine", "Vaccination", 1796, "variolation", "Edward Jenner: cowpox against smallpox");
        t("gas_light", "Gas lighting", 1807, "coke_iron", "Pall Mall, London");
        t("canning", "Canned food", 1810, "cast_iron", "Appert's bottling 1809; Durand's tin can 1810")
            .fx(FX_SPOIL, 4000);
        t("portland_cement", "Portland cement", 1824, "concrete coke_iron", "Joseph Aspdin");
        t("railway", "Steam railway", 1825, "watt_engine puddling", "Stockton and Darlington");
        t("sand_filter", "Filtered piped water", 1829, "cast_iron aqueduct", "James Simpson's slow sand filters, Chelsea Waterworks");
        t("telegraph", "Electric telegraph", 1837, "railway", "Cooke and Wheatstone; Morse");
        t("photography", "Photography", 1839, "glassblowing", "daguerreotype");
        t("anaesthesia", "Surgical anaesthesia", 1846, "distilling", "ether at Massachusetts General Hospital");
        t("sewing_machine", "Sewing machine", 1846, "puddling", "Elias Howe; Singer 1851");
        t("rifle", "Rifled musket (Minie ball)", 1849, "flintlock", "Claude-Etienne Minie");
        t("refrigeration", "Mechanical refrigeration", 1855, "watt_engine", "James Harrison's ice machine")
            .fx(FX_SPOIL, 6000);
        t("bessemer", "Bessemer steel", 1856, "puddling", "cheap mass steel");
        t("germ_theory", "Germ theory and pasteurisation", 1864, "microscope", "Pasteur; Lister's antiseptic surgery 1867");
        t("dynamite", "Dynamite", 1867, "germ_theory", "Alfred Nobel");
        t("reinforced", "Reinforced concrete", 1867, "portland_cement bessemer", "Joseph Monier");
    }

    // =================================================================================
    //  SECOND INDUSTRIAL AND THE 20TH CENTURY
    // =================================================================================
    static {
        t("telephone", "Telephone", 1876, "telegraph", "Bell");
        t("ic_engine", "Four-stroke engine", 1876, "bessemer", "Nikolaus Otto");
        t("light_bulb", "Incandescent light bulb", 1879, "telegraph", "Swan and Edison");
        t("power_grid", "Electric power station", 1882, "light_bulb", "Edison's Pearl Street, New York")
            .fx(FX_BUILD, 230);
        t("machine_gun", "Machine gun", 1884, "rifle", "Maxim");
        t("skyscraper", "Steel-frame skyscraper", 1885, "bessemer", "Home Insurance Building, Chicago");
        t("car", "Motor car", 1886, "ic_engine", "Benz Patent-Motorwagen");
        t("radio", "Radio", 1895, "telephone", "Marconi");
        t("xray", "X-ray imaging", 1895, "power_grid", "Roentgen");
        t("aspirin", "Aspirin", 1899, "germ_theory", "Bayer (salicylic acid from willow bark known since antiquity)");
        t("aeroplane", "Powered aeroplane", 1903, "ic_engine", "Wright brothers");
        t("plastic", "Synthetic plastic (Bakelite)", 1907, "power_grid", "Leo Baekeland");
        t("chlorination", "Chlorinated drinking water", 1908, "sand_filter germ_theory", "Jersey City; Lincoln, England 1905");
        t("haber", "Synthetic fertiliser (Haber-Bosch)", 1909, "power_grid", "Haber; Bosch scaled it in 1913")
            .fx(FX_FORAGE, 400);
        t("chainsaw", "Chainsaw", 1927, "ic_engine", "Andreas Stihl's electric 1926 and petrol 1929 saws")
            .fx(FX_BUILD, 260);
        t("electric_fridge", "Home electric refrigerator", 1913, "refrigeration power_grid", "Domelre, Chicago")
            .fx(FX_SPOIL, 9000);
        t("tank", "Tank", 1916, "car machine_gun", "Mark I at the Somme");
        t("insulin", "Insulin", 1922, "germ_theory", "Banting and Best");
        t("television", "Television", 1927, "radio", "Farnsworth; Baird");
        t("penicillin", "Penicillin", 1928, "germ_theory", "Fleming; mass produced 1942-44");
        t("supermarket", "Self-service supermarket", 1930, "car electric_fridge", "Piggly Wiggly self-service 1916; King Kullen supermarket 1930");
        t("radar", "Radar", 1935, "radio", "Watson-Watt");
        t("jet", "Jet engine", 1939, "aeroplane", "Heinkel He 178");
        t("fission", "Nuclear fission reactor", 1942, "radio", "Chicago Pile-1");
        t("computer", "Electronic computer", 1945, "radio", "ENIAC; Colossus 1943")
            .fx(FX_PACE, 250);
    }

    // =================================================================================
    //  ATOMIC, INFORMATION AND CONTEMPORARY
    // =================================================================================
    static {
        t("transistor", "Transistor", 1947, "computer", "Bell Labs");
        t("container_ship", "Shipping container", 1956, "car", "Malcom McLean's Ideal X");
        t("polio_vaccine", "Polio vaccine", 1955, "penicillin", "Salk; Sabin oral vaccine 1961");
        t("satellite", "Artificial satellite", 1957, "jet", "Sputnik 1");
        t("ic_chip", "Integrated circuit", 1958, "transistor", "Kilby; Noyce 1959");
        t("laser", "Laser", 1960, "transistor", "Maiman");
        t("pill", "Oral contraceptive pill", 1960, "insulin", "Enovid");
        t("green_revolution", "Green Revolution crops", 1966, "haber", "IR8 rice; Borlaug's semi-dwarf wheat")
            .fx(FX_FORAGE, 500);
        t("microprocessor", "Microprocessor", 1971, "ic_chip", "Intel 4004")
            .fx(FX_PACE, 300);
        t("mobile_phone", "Mobile phone", 1973, "ic_chip", "Martin Cooper, Motorola; commercial 1983");
        t("pc", "Personal computer", 1977, "microprocessor", "Apple II, Commodore PET, TRS-80");
        t("mri", "MRI scanner", 1977, "computer", "Damadian; Lauterbur and Mansfield");
        t("internet", "Internet (TCP/IP)", 1983, "pc", "ARPANET switch to TCP/IP; World Wide Web 1991");
        t("li_ion", "Lithium-ion battery", 1991, "ic_chip", "Sony, from Goodenough and Yoshino's work");
        t("gps", "Satellite navigation", 1995, "satellite", "GPS fully operational");
        t("smartphone", "Smartphone", 2007, "internet li_ion", "iPhone; earlier BlackBerry and Simon (1994)");
        t("ev", "Mass electric car", 2008, "li_ion", "Tesla Roadster; Nissan Leaf 2010");
        t("led_light", "LED lighting", 2006, "laser", "white LED from blue GaN (Nakamura 1993)");
        t("mrna", "mRNA vaccine", 2020, "internet", "COVID-19 vaccines");
        t("passive_house", "Passive house standard", 1991, "plastic", "Darmstadt-Kranichstein, Germany");

        for (Tech t : ALL) {
            t.needIds = new int[t.needs.length];
            for (int i = 0; i < t.needs.length; i++) t.needIds[i] = get(t.needs[i]).id;
        }
    }

    public static final int N = ALL.size();

    /** Every tech in first-known-date order (ties keep table order). Research learns them in this order. */
    public static final Tech[] BY_DATE = ALL.stream()
            .sorted((a, b) -> Integer.compare(a.year, b.year)).toArray(Tech[]::new);
}
