package meatbox.tech;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  CROPS  -  every plant people have domesticated, when, where, and what it gives
 * =============================================================================
 *  One line per crop:
 *      c(name, latin, KIND, REGION where first domesticated,
 *        first year domesticated (negative = BCE),
 *        first year grown on THIS land (cool temperate, like central Europe
 *          or Britain), or NEVER if it will not ripen outdoors here,
 *        traditional yield in kg a hectare (before modern breeding and
 *          fertiliser: ~1800 CE farm yields or ethnographic yields),
 *        kcal per kg of the harvested product (0 = not eaten),
 *        growing days (sowing, planting out or flowering to harvest),
 *        "uses and notes")
 *
 *  Nut yields are kernels (shelled). Where the numbers come from [src~]: Zohary, Hopf and Weiss, "Domestication
 *  of Plants in the Old World" (4th ed. 2012); Meyer, DuVal and Jensen 2012
 *  "Patterns and processes in crop domestication" (New Phytologist; a
 *  database of 203 food crops); Larson et al. 2014 (PNAS) for the centres of
 *  domestication; Fuller's archaeobotany (Africa, India, China); Piperno
 *  (the Americas); Denham (New Guinea); FAO crop profiles and USDA food
 *  composition tables for kcal; yields from historical farm records. Dates
 *  are the earliest good evidence of the domesticated form, often argued;
 *  "here" dates follow the first finds in central and northern Europe.
 *
 *  In the sim (land/Farming): the field crops (grain, pulses, staple roots)
 *  that could ripen here and are within reach by the tribe's tech year make up
 *  the fields (Crop.grownIn: West Eurasian crops from their domestication,
 *  since the tech clock runs on world-first dates; the rest from `here`). The year's rotation is the three
 *  best staples by kcal a hectare plus the best pulse; the harvest is their
 *  average. So einkorn, emmer and barley with peas feed the first farmers,
 *  bread wheat, then faba beans, millets, spelt and rye join, and potatoes change everything ~1600.
 *  Beside the fields: a kitchen garden (garden(): the six best vegetables and
 *  garden roots, with herbs), orchards (orchard(): the three best fruit and nut
 *  trees, bearing after some years), a fibre plot (fibre(): flax, later hemp)
 *  and trade crops (goods(): the best dye, oil and medicine crop), sold to the
 *  neighbours. Crops that will not ripen here stay catalogue.
 *
 *  The Columbian exchange: nothing from the Americas grows here before 1492,
 *  and nothing from the Old World grows in the Americas before then either.
 */
public final class Crops {
    private Crops() {}

    // ---- what kind of crop -------------------------------------------------------
    public static final int CEREAL = 0, PSEUDO = 1, PULSE = 2, ROOT = 3, VEG = 4, FRUIT = 5, NUT = 6, OIL = 7,
            SUGAR = 8, SPICE = 9, DRUG = 10, FIBRE = 11, DYE = 12, FODDER = 13, NKIND = 14;
    public static final String[] KIND_NAME = {"Cereals", "Pseudocereals", "Pulses", "Roots and tubers", "Vegetables",
            "Fruit", "Nuts", "Oil crops", "Sugar and starch crops", "Herbs and spices", "Stimulants and medicines",
            "Fibre crops", "Dyes, resins and other uses", "Fodder and green manure"};
    /** Roots grown as a field staple (the rest are garden roots or fodder). */
    public static final java.util.Set<String> FIELD_ROOTS = java.util.Set.of("potato", "sweet potato", "cassava", "taro",
            "greater yam", "white Guinea yam", "oca", "ulluco", "enset");
    /** Kinds that go in the fields of the sim. */
    public static final boolean[] FIELD_KINDS = {true, true, true, true, false, false, false, false, false, false, false, false, false, false};

    // ---- where it was first domesticated (Larson et al. 2014 centres, and others) ----
    public static final int FERTILE = 0, MEDIT = 1, EUROPE = 2, CASIA = 3, SASIA = 4, CHINA = 5, SEASIA = 6, NGUINEA = 7,
            WAFRICA = 8, EAFRICA = 9, MESO = 10, ANDES = 11, AMAZON = 12, NAMERICA = 13, NREGION = 14;
    public static final String[] REGION_NAME = {"Fertile Crescent and Near East", "Mediterranean", "Europe",
            "Central Asia and Caucasus", "South Asia", "China and East Asia", "Southeast Asia and islands",
            "New Guinea and Oceania", "West Africa and Sahel", "Ethiopia and East Africa", "Mexico and Central America",
            "Andes", "Amazonia and lowland South America", "Eastern North America"};

    public static final int NEVER = Integer.MAX_VALUE;
    public static final int COLUMBUS = 1_493;            // the first crops cross the Atlantic

    public record Crop(int id, String name, String latin, int kind, int region, int year, int here,
                       int kgHa, int kcalKg, int days, String notes) {
        /** Could the tribe sow it in year y? The sim's tech clock runs on world-first
         *  dates, so crops of this land's own West Eurasian package count from their
         *  domestication; crops from farther centres from when they first reached a
         *  land like this one (`here`): millets in the Bronze Age, buckwheat with the
         *  Mongols, potatoes and maize after Columbus. */
        public boolean grownIn(int y) { return here != NEVER && y >= simYear(); }
        /**
         * The year the sim can grow it: its domestication for this land's own package, else when it reached here.
         */
        public int simYear() { return region <= CASIA ? year : here; }
        /** kcal a hectare in a traditional year. */
        public long kcalHa() { return (long) kgHa * kcalKg; }
        /** A field crop in the sim: grain, pseudocereal, pulse, or a staple root (not garden roots). */
        public boolean field() { return FIELD_KINDS[kind] && kcalKg > 0 && (kind != ROOT || FIELD_ROOTS.contains(name)); }
    }

    public static final List<Crop> ALL = new ArrayList<>();
    /**
     * Adds a crop: name, Latin name, kind, home region, year domesticated, year it reaches this land (NEVER if
     * never), kg a hectare, kcal a kg, days to ripen, and notes.
     */
    static void c(String name, String latin, int kind, int region, int year, int here, int kgHa, int kcalKg, int days, String notes) {
        ALL.add(new Crop(ALL.size(), name, latin, kind, region, year, here, kgHa, kcalKg, days, notes));
    }

    // =================================================================================
    //  CEREALS
    // =================================================================================
    static {
        c("einkorn wheat", "Triticum monococcum", CEREAL, FERTILE, -9_500, -5_500, 600, 3300, 130,
          "hulled; sown from the wild stands of the Karacadag hills, SE Turkey, from ~9,500 BCE, domestic ears by ~8,500 BCE; "
          + "Oetzi's last meal; dropped by the Iron Age");
        c("emmer wheat", "Triticum dicoccum", CEREAL, FERTILE, -9_500, -5_500, 800, 3300, 130,
          "hulled; cultivated at Tell Aswad, Syria, from ~9,300 BCE; the main wheat of the Neolithic and of Egypt (bread and beer)");
        c("barley", "Hordeum vulgare", CEREAL, FERTILE, -9_500, -5_500, 900, 3350, 100,
          "cultivated in the Jordan valley (Gilgal, Netiv Hagdud) from ~9,500 BCE; hulled and naked forms; beer, porridge, fodder; hardiest of the founder crops");
        c("rye", "Secale cereale", CEREAL, FERTILE, -4_000, -500, 800, 3350, 300,
          "began as a weed in wheat fields of Anatolia (Abu Hureyra rye ~11,000 BCE is debated); "
          + "the bread grain of northern Europe; ergot in wet years");
        c("free-threshing durum wheat", "Triticum durum", CEREAL, FERTILE, -7_000, NEVER, 800, 3400, 140,
          "pasta and couscous wheat; wants a dry Mediterranean summer");
        c("bread wheat", "Triticum aestivum", CEREAL, CASIA, -7_000, -4_000, 800, 3400, 300,
          "hybrid of emmer and a wild goatgrass (Aegilops tauschii) south of the Caspian; free-threshing; "
          + "minor in prehistoric Europe, the main wheat from Roman times");
        c("spelt", "Triticum spelta", CEREAL, CASIA, -4_000, -2_500, 800, 3350, 300,
          "hulled bread-wheat cousin; Bronze and Iron Age Europe; Swabian staple until 1900");
        c("club wheat", "Triticum compactum", CEREAL, FERTILE, -6_000, -4_000, 700, 3400, 280,
          "short dense ears; Alpine lake villages");
        c("timopheev's wheat", "Triticum timopheevii", CEREAL, CASIA, -6_000, NEVER, 600, 3300, 140,
          "Georgia only; the 'new glume wheat' of Neolithic Europe may be a relative");
        c("broomcorn millet", "Panicum miliaceum", CEREAL, CHINA, -6_000, -1_500, 800, 3600, 75,
          "northern China (Cishan); spread west across the steppe; fast, drought-hardy; porridge");
        c("foxtail millet", "Setaria italica", CEREAL, CHINA, -6_000, -1_200, 800, 3500, 90,
          "Yellow River staple of the Yangshao; reached Europe in the Bronze Age");
        c("Japanese barnyard millet", "Echinochloa esculenta", CEREAL, CHINA, -2_500, NEVER, 700, 3300, 80,
          "Jomon Japan; cold-tolerant but rarely grown in Europe");
        c("Asian rice", "Oryza sativa", CEREAL, CHINA, -7_000, NEVER, 1500, 3600, 140,
          "japonica on the lower Yangtze (Shangshan, Hemudu); indica in the Ganges by hybridisation; "
          + "needs paddies and heat; feeds more people than any other crop");
        c("African rice", "Oryza glaberrima", CEREAL, WAFRICA, -1_000, NEVER, 1000, 3600, 130,
          "inland Niger delta; brought with enslaved growers to the Carolinas");
        c("maize", "Zea mays", CEREAL, MESO, -7_000, 1_600, 1200, 3600, 130,
          "from teosinte in the Balsas valley, Mexico (Guila Naquitz cobs ~4,300 BCE); "
          + "the Americas' grain; in Europe for fodder and polenta, marginal this far north before hybrids");
        c("sorghum", "Sorghum bicolor", CEREAL, EAFRICA, -3_000, NEVER, 800, 3400, 110,
          "eastern Sudan (Butana); India by ~2,000 BCE; porridge, beer, sweet stalks");
        c("pearl millet", "Pennisetum glaucum", CEREAL, WAFRICA, -2_500, NEVER, 600, 3600, 85,
          "Tilemsi valley, Mali; the driest-land cereal; India by ~1,700 BCE");
        c("finger millet", "Eleusine coracana", CEREAL, EAFRICA, -2_500, NEVER, 700, 3300, 120,
          "Ethiopian-Ugandan highlands; stores for years; ragi of south India");
        c("teff", "Eragrostis tef", CEREAL, EAFRICA, -1_000, NEVER, 600, 3650, 100,
          "Ethiopia; tiny grains, injera flatbread");
        c("fonio", "Digitaria exilis", CEREAL, WAFRICA, -500, NEVER, 500, 3600, 70,
          "Sahel; ripens in 70 days on poor sand");
        c("black fonio", "Digitaria iburua", CEREAL, WAFRICA, -500, NEVER, 400, 3500, 80, "Nigeria and Togo");
        c("oats", "Avena sativa", CEREAL, EUROPE, -1_500, -800, 900, 3100, 120,
          "a weed of emmer and barley fields that became a crop in Bronze Age Europe; "
          + "porridge, horse feed; thrives in cool wet country");
        c("Ethiopian oat", "Avena abyssinica", CEREAL, EAFRICA, -500, NEVER, 600, 3100, 120, "weed-crop in Ethiopian barley");
        c("kodo millet", "Paspalum scrobiculatum", CEREAL, SASIA, -1_500, NEVER, 500, 3300, 110, "India");
        c("little millet", "Panicum sumatrense", CEREAL, SASIA, -2_500, NEVER, 500, 3300, 80, "Harappan and south India");
        c("browntop millet", "Urochloa ramosa", CEREAL, SASIA, -2_500, NEVER, 500, 3300, 70, "Neolithic south India");
        c("sawa millet", "Echinochloa frumentacea", CEREAL, SASIA, -2_000, NEVER, 600, 3300, 70, "Indian barnyard millet");
        c("Job's tears", "Coix lacryma-jobi", CEREAL, SEASIA, -2_000, NEVER, 700, 3500, 140, "grain and bead plant of Southeast Asia");
        c("triticale", "x Triticosecale", CEREAL, EUROPE, 1_875, 1_970, 1500, 3400, 300,
          "the first man-made cereal: wheat x rye, Scotland 1875; a field crop from the 1970s");
        c("wild rice", "Zizania palustris", CEREAL, NAMERICA, 1_950, NEVER, 300, 3600, 110,
          "gathered by the Ojibwe for millennia; paddy-grown in Minnesota from the 1950s");
        c("little barley", "Hordeum pusillum", CEREAL, NAMERICA, -1_000, NEVER, 400, 3300, 90,
          "Eastern Agricultural Complex; lost crop");
        c("maygrass", "Phalaris caroliniana", CEREAL, NAMERICA, -1_000, NEVER, 400, 3300, 80, "Eastern Agricultural Complex; lost crop");
        c("sumpweed", "Iva annua", CEREAL, NAMERICA, -2_000, NEVER, 300, 5000, 120,
          "Eastern Agricultural Complex; oily seed; abandoned before 1500");
        c("erect knotweed", "Polygonum erectum", CEREAL, NAMERICA, -1_000, NEVER, 300, 3300, 120, "Eastern Agricultural Complex; lost crop");
    }

    // =================================================================================
    //  PSEUDOCEREALS (seeds used like grain, not grasses)
    // =================================================================================
    static {
        c("quinoa", "Chenopodium quinoa", PSEUDO, ANDES, -5_000, 1_980, 800, 3700, 150,
          "Lake Titicaca basin; saponins washed off; grown in England and the Netherlands since the 1980s");
        c("kaniwa", "Chenopodium pallidicaule", PSEUDO, ANDES, -1_000, NEVER, 600, 3700, 140, "the highest Altiplano, frost-hardy");
        c("pitseed goosefoot", "Chenopodium berlandieri", PSEUDO, NAMERICA, -1_800, NEVER, 400, 3600, 100,
          "Eastern Agricultural Complex; also huauzontle in Mexico");
        c("grain amaranth", "Amaranthus caudatus", PSEUDO, ANDES, -2_000, NEVER, 800, 3700, 120, "kiwicha of the Inca");
        c("Mexican grain amaranth", "Amaranthus hypochondriacus", PSEUDO, MESO, -2_000, NEVER, 800, 3700, 120,
          "huauhtli, an Aztec tribute grain; banned by the Spanish for its use in rites");
        c("chia", "Salvia hispanica", PSEUDO, MESO, -2_500, NEVER, 500, 4900, 120, "Aztec oil and drink seed");
        c("buckwheat", "Fagopyrum esculentum", PSEUDO, CHINA, -4_000, 1_400, 700, 3400, 80,
          "Yunnan, SW China; reached Europe with the Mongols; groats (kasha), galettes; good on sour sand");
        c("tartary buckwheat", "Fagopyrum tataricum", PSEUDO, CHINA, -2_000, 1_500, 600, 3300, 80, "bitter buckwheat of the Himalaya");
    }

    // =================================================================================
    //  PULSES (dry seeds of the bean family; they also feed the soil)
    // =================================================================================
    static {
        c("pea", "Pisum sativum", PULSE, FERTILE, -8_500, -5_500, 600, 3400, 100,
          "founder crop; dried for pease pottage; green peas eaten fresh only from the 1600s");
        c("lentil", "Lens culinaris", PULSE, FERTILE, -8_500, -5_500, 500, 3500, 110, "founder crop; dals, Esau's pottage");
        c("chickpea", "Cicer arietinum", PULSE, FERTILE, -8_000, NEVER, 600, 3600, 110,
          "founder crop from SE Turkey; hummus; needs a warm dry summer");
        c("bitter vetch", "Vicia ervilia", PULSE, FERTILE, -8_500, -5_500, 600, 3400, 110,
          "founder crop; mostly fodder now; must be soaked to be eaten");
        c("faba bean", "Vicia faba", PULSE, FERTILE, -8_000, -1_000, 900, 3400, 120,
          "broad bean; 10,000-year-old seeds at el-Wad and Ahihud, Israel; Bronze Age Europe; "
          + "favism in people lacking G6PD");
        c("grass pea", "Lathyrus sativus", PULSE, FERTILE, -6_000, NEVER, 600, 3500, 110,
          "the famine food of drought; too much brings lathyrism (lame legs)");
        c("common vetch", "Vicia sativa", PULSE, FERTILE, -6_000, 100, 700, 3400, 110, "fodder and green manure; seeds eaten in famine");
        c("fenugreek", "Trigonella foenum-graecum", PULSE, FERTILE, -4_000, NEVER, 600, 3200, 110, "Tell Halal, Iraq; seed spice and pulse");
        c("lupin (white)", "Lupinus albus", PULSE, MEDIT, -2_000, 1_900, 800, 3700, 140, "Greek and Egyptian; bitter until soaked");
        c("narrow-leaved lupin", "Lupinus angustifolius", PULSE, EUROPE, 1_900, 1_930, 900, 3700, 140, "sweet lupins bred in Germany 1920s-30s");
        c("tarwi", "Lupinus mutabilis", PULSE, ANDES, -1_000, NEVER, 700, 3700, 160, "Andean lupin");
        c("common bean", "Phaseolus vulgaris", PULSE, MESO, -5_000, 1_550, 600, 3400, 100,
          "domesticated twice, in Mexico and the Andes; kidney, haricot, pinto, French beans");
        c("runner bean", "Phaseolus coccineus", PULSE, MESO, -2_000, 1_633, 700, 3400, 120,
          "highland Mexico; first grown in England for its red flowers");
        c("lima bean", "Phaseolus lunatus", PULSE, ANDES, -5_000, NEVER, 600, 3400, 120, "Andes and separately in Mesoamerica");
        c("tepary bean", "Phaseolus acutifolius", PULSE, MESO, -3_000, NEVER, 500, 3400, 90, "Sonoran desert farmers");
        c("year bean", "Phaseolus dumosus", PULSE, MESO, -1_000, NEVER, 500, 3400, 150, "Guatemalan highlands");
        c("soybean", "Glycine max", PULSE, CHINA, -5_000, 1_950, 700, 4460, 120,
          "north China and Korea; tofu, soy sauce, oil; a European field crop only since the 1950s");
        c("adzuki bean", "Vigna angularis", PULSE, CHINA, -5_000, NEVER, 500, 3300, 110, "Korea and Japan; sweet red bean paste");
        c("mung bean", "Vigna radiata", PULSE, SASIA, -2_500, NEVER, 500, 3500, 80, "Indian green gram; bean sprouts");
        c("urad bean", "Vigna mungo", PULSE, SASIA, -2_500, NEVER, 500, 3400, 90, "black gram; idli and dosa");
        c("moth bean", "Vigna aconitifolia", PULSE, SASIA, -2_000, NEVER, 400, 3400, 80, "Rajasthan desert");
        c("rice bean", "Vigna umbellata", PULSE, SEASIA, -1_000, NEVER, 500, 3400, 120, "hill farms of the eastern Himalaya");
        c("horse gram", "Macrotyloma uniflorum", PULSE, SASIA, -2_000, NEVER, 400, 3200, 120, "Neolithic south India");
        c("pigeon pea", "Cajanus cajan", PULSE, SASIA, -2_000, NEVER, 600, 3400, 180, "Odisha; toor dal; a shrub");
        c("cowpea", "Vigna unguiculata", PULSE, WAFRICA, -2_000, NEVER, 500, 3400, 90, "black-eyed pea; Ghana; in India early");
        c("Bambara groundnut", "Vigna subterranea", PULSE, WAFRICA, -1_000, NEVER, 600, 3700, 130, "pods ripen underground");
        c("hyacinth bean", "Lablab purpureus", PULSE, EAFRICA, -2_000, NEVER, 600, 3400, 150, "lablab; India early");
        c("guar", "Cyamopsis tetragonoloba", PULSE, SASIA, -500, NEVER, 500, 3300, 100, "cluster bean; gum for industry");
        c("winged bean", "Psophocarpus tetragonolobus", PULSE, NGUINEA, -1_000, NEVER, 500, 4000, 150, "every part eaten");
        c("jack bean", "Canavalia ensiformis", PULSE, MESO, -3_000, NEVER, 800, 3500, 150, "Tamaulipas caves");
        c("peanut", "Arachis hypogaea", PULSE, AMAZON, -5_500, NEVER, 800, 5670, 130,
          "from a hybrid of two wild species in Bolivia and Paraguay; oil, nuts");
    }

    // =================================================================================
    //  ROOTS AND TUBERS
    // =================================================================================
    static {
        c("potato", "Solanum tuberosum", ROOT, ANDES, -6_000, 1_600, 8000, 770, 110,
          "Lake Titicaca; chuno freeze-dried; to Spain ~1570, a field crop of northern Europe from the 1700s; "
          + "Ireland's Great Hunger after the blight of 1845");
        c("oca", "Oxalis tuberosa", ROOT, ANDES, -2_000, NEVER, 5000, 610, 220, "Andean tuber; New Zealand yam");
        c("ulluco", "Ullucus tuberosus", ROOT, ANDES, -2_000, NEVER, 4000, 620, 180, "papa lisa");
        c("mashua", "Tropaeolum tuberosum", ROOT, ANDES, -2_000, NEVER, 5000, 500, 200, "a nasturtium with tubers");
        c("maca", "Lepidium meyenii", ROOT, ANDES, -1_000, NEVER, 3000, 3250, 240, "dried roots of the puna, 4,000 m up");
        c("yacon", "Smallanthus sonchifolius", ROOT, ANDES, -1_000, NEVER, 10000, 200, 200, "sweet watery root");
        c("arracacha", "Arracacia xanthorrhiza", ROOT, ANDES, -1_000, NEVER, 6000, 1000, 300, "a carrot relative");
        c("achira", "Canna edulis", ROOT, ANDES, -2_500, NEVER, 8000, 1000, 300, "edible canna; starch");
        c("sweet potato", "Ipomoea batatas", ROOT, AMAZON, -3_000, NEVER, 7000, 860, 130,
          "tropical America; reached Polynesia before Columbus, the riddle of early contact");
        c("cassava", "Manihot esculenta", ROOT, AMAZON, -7_000, NEVER, 8000, 1600, 300,
          "SW Amazon; bitter forms need cyanide washed out; farinha and tapioca; Africa's staple now");
        c("yautia", "Xanthosoma sagittifolium", ROOT, AMAZON, -1_000, NEVER, 6000, 1300, 300, "tannia, cocoyam");
        c("arrowroot", "Maranta arundinacea", ROOT, AMAZON, -6_000, NEVER, 6000, 650, 300, "starch; ~8,000 BCE starch grains in Panama");
        c("leren", "Calathea allouia", ROOT, AMAZON, -5_000, NEVER, 3000, 900, 300, "Caribbean root");
        c("taro", "Colocasia esculenta", ROOT, NGUINEA, -5_000, NEVER, 6000, 1120, 250,
          "Kuk Swamp, New Guinea; Hawaiian poi; wetland or dryland");
        c("greater yam", "Dioscorea alata", ROOT, NGUINEA, -4_000, NEVER, 8000, 1180, 270, "water yam; Southeast Asia and Melanesia");
        c("white Guinea yam", "Dioscorea rotundata", ROOT, WAFRICA, -3_000, NEVER, 8000, 1180, 270, "the yam belt of West Africa; yam festivals");
        c("lesser yam", "Dioscorea esculenta", ROOT, SEASIA, -2_000, NEVER, 6000, 1100, 250, "Chinese yam of the tropics");
        c("Chinese yam", "Dioscorea polystachya", ROOT, CHINA, -2_000, NEVER, 6000, 1000, 200, "nagaimo; also cold-hardy");
        c("giant swamp taro", "Cyrtosperma merkusii", ROOT, NGUINEA, -1_000, NEVER, 5000, 1200, 700, "pits on coral atolls");
        c("enset", "Ensete ventricosum", ROOT, EAFRICA, -3_000, NEVER, 10000, 1500, 1500,
          "false banana; stem pulp fermented into kocho; feeds 20 million Ethiopians");
        c("konjac", "Amorphophallus konjac", ROOT, CHINA, -500, NEVER, 4000, 100, 500, "jelly; glucomannan");
        c("elephant foot yam", "Amorphophallus paeoniifolius", ROOT, SASIA, -1_000, NEVER, 8000, 1000, 270, "suran");
        c("Jerusalem artichoke", "Helianthus tuberosus", ROOT, NAMERICA, -1_000, 1_610, 8000, 730, 180,
          "sunchoke; Native American root sent to France in 1605");
        c("groundnut (Apios)", "Apios americana", ROOT, NAMERICA, 1_000, NEVER, 2000, 1200, 200, "hopniss; tended, barely domesticated");
        c("turnip", "Brassica rapa subsp. rapa", ROOT, EUROPE, -2_000, -100, 6000, 280, 80,
          "Bronze Age Europe; field turnips fed cattle through winter from the 1700s (Turnip Townshend)");
        c("swede", "Brassica napus subsp. rapifera", ROOT, EUROPE, 1_600, 1_700, 8000, 370, 150, "rutabaga; turnip x cabbage cross, Bohemia or Sweden");
        c("carrot", "Daucus carota subsp. sativus", ROOT, CASIA, 900, 1_000, 6000, 410, 100,
          "purple and yellow carrots in Afghanistan ~900 CE; orange Dutch carrots ~1600");
        c("parsnip", "Pastinaca sativa", ROOT, EUROPE, 0, 100, 5000, 750, 150, "the sweet root of Europe before sugar");
        c("beet (root)", "Beta vulgaris", ROOT, MEDIT, -1_000, 100, 7000, 430, 90,
          "leaf beet first (Mesopotamia); red root beets in medieval Europe");
        c("radish", "Raphanus sativus", ROOT, MEDIT, -2_500, 100, 5000, 160, 40, "Egyptian pyramid builders; daikon in Japan");
        c("salsify", "Tragopogon porrifolius", ROOT, MEDIT, 1_500, 1_600, 3000, 820, 150, "oyster plant");
        c("scorzonera", "Scorzonera hispanica", ROOT, MEDIT, 1_500, 1_600, 3000, 820, 180, "black salsify");
        c("celeriac", "Apium graveolens var. rapaceum", ROOT, MEDIT, 1_600, 1_700, 5000, 420, 180, "root celery");
        c("skirret", "Sium sisarum", ROOT, CASIA, 1_000, 1_500, 2000, 700, 180, "a Tudor root, now forgotten");
        c("horseradish", "Armoracia rusticana", ROOT, EUROPE, 1_000, 1_200, 3000, 480, 240, "a sauce and a medicine");
        c("lotus root", "Nelumbo nucifera", ROOT, CHINA, -5_000, NEVER, 4000, 740, 180, "ponds; seeds too");
        c("water chestnut", "Eleocharis dulcis", ROOT, CHINA, -500, NEVER, 4000, 970, 200, "Chinese paddy corm");
        c("ginseng", "Panax ginseng", ROOT, CHINA, 1_500, NEVER, 500, 0, 1500, "medicine; cultivated after wild roots ran out");
    }

    // =================================================================================
    //  VEGETABLES
    // =================================================================================
    static {
        c("onion", "Allium cepa", VEG, CASIA, -3_500, 100, 8000, 400, 140, "Central Asia; Egypt's workers' ration; Roman Britain");
        c("garlic", "Allium sativum", VEG, CASIA, -3_000, 100, 4000, 1490, 200, "Central Asia; medicine and charm");
        c("leek", "Allium ampeloprasum var. porrum", VEG, MEDIT, -2_000, 100, 8000, 610, 150, "Egypt; Nero ate them for his voice; Wales' badge");
        c("shallot", "Allium cepa var. aggregatum", VEG, CASIA, -500, 1_100, 6000, 720, 120, "Crusaders brought them back (story)");
        c("chives", "Allium schoenoprasum", VEG, EUROPE, 1_000, 1_300, 2000, 300, 90, "native wild across the north");
        c("Welsh onion", "Allium fistulosum", VEG, CHINA, -500, 1_600, 5000, 320, 100, "scallion of East Asia");
        c("cabbage", "Brassica oleracea var. capitata", VEG, EUROPE, -500, 100, 15000, 250, 120,
          "from wild sea-cabbage of the Atlantic cliffs; headed cabbages medieval; sauerkraut");
        c("kale", "Brassica oleracea var. acephala", VEG, MEDIT, -500, 100, 8000, 490, 90, "the leaf cabbage of Greeks and Romans; borecole");
        c("cauliflower", "Brassica oleracea var. botrytis", VEG, MEDIT, 1_100, 1_600, 8000, 250, 100, "Arab gardens of the Levant and Spain");
        c("broccoli", "Brassica oleracea var. italica", VEG, MEDIT, 1_500, 1_720, 6000, 340, 90, "Italian; England by 1720");
        c("Brussels sprouts", "Brassica oleracea var. gemmifera", VEG, EUROPE, 1_600, 1_800, 6000, 430, 150, "Flanders");
        c("kohlrabi", "Brassica oleracea var. gongylodes", VEG, EUROPE, 1_500, 1_550, 8000, 270, 70, "German turnip-cabbage");
        c("Chinese cabbage", "Brassica rapa subsp. pekinensis", VEG, CHINA, 1_400, 1_900, 15000, 160, 70, "napa; kimchi");
        c("bok choy", "Brassica rapa subsp. chinensis", VEG, CHINA, 500, 1_900, 10000, 130, 50, "pak choi");
        c("leaf mustard", "Brassica juncea", VEG, CASIA, -500, 1_800, 6000, 270, 60, "greens and seed");
        c("lettuce", "Lactuca sativa", VEG, FERTILE, -2_500, 100, 10000, 150, 60, "Egyptian tomb paintings; a fertility plant of Min");
        c("endive", "Cichorium endivia", VEG, MEDIT, -500, 1_300, 10000, 170, 90, "escarole and frisee");
        c("chicory", "Cichorium intybus", VEG, EUROPE, 0, 1_600, 10000, 230, 150, "radicchio, witloof; roasted root as coffee");
        c("spinach", "Spinacia oleracea", VEG, CASIA, 500, 1_100, 8000, 230, 50, "Persia; to Spain with the Moors");
        c("orache", "Atriplex hortensis", VEG, EUROPE, 0, 500, 6000, 300, 60, "mountain spinach");
        c("Good King Henry", "Blitum bonus-henricus", VEG, EUROPE, 1_000, 1_000, 4000, 300, 60, "a goosefoot pot-herb of medieval Europe");
        c("Swiss chard", "Beta vulgaris var. cicla", VEG, FERTILE, -2_000, 100, 10000, 190, 60, "leaf beet");
        c("celery", "Apium graveolens var. dulce", VEG, MEDIT, 1_600, 1_700, 20000, 140, 130, "wild smallage tamed in Italy");
        c("asparagus", "Asparagus officinalis", VEG, MEDIT, -500, 100, 3000, 200, 700, "Roman delicacy; three years to first cut");
        c("globe artichoke", "Cynara cardunculus var. scolymus", VEG, MEDIT, 1_000, 1_550, 6000, 470, 300, "from the cardoon, Sicily or Maghreb");
        c("cardoon", "Cynara cardunculus", VEG, MEDIT, -300, 1_600, 10000, 170, 200, "eaten for its stalks");
        c("rhubarb", "Rheum rhabarbarum", VEG, CHINA, -2_700, 1_750, 15000, 210, 365, "a Chinese purgative; eaten as pudding in England from ~1800");
        c("sea kale", "Crambe maritima", VEG, EUROPE, 1_700, 1_750, 3000, 200, 365, "forced on English beaches");
        c("watercress", "Nasturtium officinale", VEG, EUROPE, 1_000, 1_800, 8000, 110, 60, "cress beds fed London");
        c("garden cress", "Lepidium sativum", VEG, FERTILE, -500, 100, 4000, 320, 15, "quick salad");
        c("rocket", "Eruca vesicaria", VEG, MEDIT, -500, 1_500, 5000, 250, 40, "arugula");
        c("purslane", "Portulaca oleracea", VEG, SASIA, -500, 1_500, 5000, 200, 50, "a weed of every garden, eaten everywhere");
        c("New Zealand spinach", "Tetragonia tetragonoides", VEG, NGUINEA, 1_770, 1_800, 8000, 120, 70, "Captain Cook's anti-scurvy greens");
        c("amaranth greens", "Amaranthus tricolor", VEG, SASIA, -500, NEVER, 8000, 230, 40, "callaloo, chaulai");
        c("water spinach", "Ipomoea aquatica", VEG, SEASIA, 300, NEVER, 10000, 190, 40, "kangkong");
        c("okra", "Abelmoschus esculentus", VEG, EAFRICA, -500, NEVER, 6000, 330, 60, "gumbo; Ethiopia or West Africa");
        c("jute mallow", "Corchorus olitorius", VEG, EAFRICA, -500, NEVER, 6000, 340, 50, "molokhia");
        c("roselle", "Hibiscus sabdariffa", VEG, WAFRICA, -500, NEVER, 4000, 490, 150, "bissap and sorrel drink");
        c("eggplant", "Solanum melongena", VEG, SASIA, -100, NEVER, 10000, 250, 120, "aubergine; India and China");
        c("tomato", "Solanum lycopersicum", VEG, ANDES, -500, 1_700, 15000, 180, 120,
          "wild in Peru and Ecuador, domesticated in Mexico; feared as poison, then the Italian sauce");
        c("tomatillo", "Physalis philadelphica", VEG, MESO, -800, NEVER, 10000, 320, 90, "salsa verde");
        c("chili pepper", "Capsicum annuum", VEG, MESO, -6_000, NEVER, 3000, 400, 120, "Mexico; paprika in Hungary; the world's spice from 1500");
        c("bell pepper", "Capsicum annuum (sweet)", VEG, MESO, 1_500, 1_950, 15000, 200, 120, "sweet forms; greenhouse crop here");
        c("aji", "Capsicum baccatum", VEG, ANDES, -2_500, NEVER, 3000, 400, 140, "Peruvian chili");
        c("rocoto", "Capsicum pubescens", VEG, ANDES, -2_500, NEVER, 3000, 400, 150, "hairy-leafed chili of the cool Andes");
        c("cucumber", "Cucumis sativus", VEG, SASIA, -1_500, 1_300, 10000, 150, 60, "Himalayan foothills; frames and glasshouses here");
        c("melon", "Cucumis melo", FRUIT, SASIA, -2_500, 1_600, 10000, 340, 90, "Harappan seeds; grown under glass here");
        c("watermelon", "Citrullus lanatus", FRUIT, EAFRICA, -2_500, NEVER, 15000, 300, 90, "Sudan; leaves in a Libyan tomb ~3,500 BCE");
        c("bottle gourd", "Lagenaria siceraria", VEG, WAFRICA, -8_000, NEVER, 8000, 140, 120,
          "the first container crop; reached the Americas by ~8,000 BCE, floating or with hunters");
        c("squash (pepo)", "Cucurbita pepo", VEG, MESO, -8_000, 1_550, 10000, 260, 100,
          "Guila Naquitz, Oaxaca: among the oldest crops of the Americas; courgettes, pumpkins");
        c("winter squash", "Cucurbita maxima", VEG, ANDES, -2_000, 1_600, 15000, 340, 110, "Argentina; giant pumpkins");
        c("butternut squash", "Cucurbita moschata", VEG, MESO, -5_000, NEVER, 12000, 450, 110, "lowland tropical squash");
        c("cushaw", "Cucurbita argyrosperma", VEG, MESO, -5_000, NEVER, 8000, 400, 110, "seeds");
        c("chayote", "Sechium edule", VEG, MESO, -1_000, NEVER, 20000, 190, 150, "mirliton");
        c("luffa", "Luffa aegyptiaca", VEG, SASIA, -500, NEVER, 8000, 200, 100, "eaten young, sponge when old");
        c("bitter melon", "Momordica charantia", VEG, SASIA, -500, NEVER, 6000, 170, 80, "karela");
        c("wax gourd", "Benincasa hispida", VEG, SEASIA, -1_000, NEVER, 15000, 130, 120, "winter melon");
        c("taro leaves", "Colocasia esculenta (leaves)", VEG, NGUINEA, -5_000, NEVER, 4000, 420, 60, "laulau, callaloo");
        c("bamboo shoots", "Phyllostachys edulis", VEG, CHINA, -1_000, NEVER, 5000, 270, 365, "moso bamboo groves");
        c("mushroom (shiitake)", "Lentinula edodes", VEG, CHINA, 1_100, 1_980, 0, 340, 120, "logs in Song China; a fungus, not a plant");
        c("button mushroom", "Agaricus bisporus", VEG, EUROPE, 1_650, 1_700, 0, 220, 60, "Paris catacombs and horse dung");
        c("sweet corn", "Zea mays var. saccharata", VEG, NAMERICA, 1_770, 1_900, 6000, 860, 80, "Iroquois sugary maize");
        c("green bean", "Phaseolus vulgaris (pods)", VEG, MESO, 1_500, 1_600, 8000, 310, 60, "French beans eaten in the pod");
        c("snow pea", "Pisum sativum var. saccharatum", VEG, EUROPE, 1_600, 1_650, 5000, 420, 70, "mangetout");
        c("lamb's lettuce", "Valerianella locusta", VEG, EUROPE, 1_500, 1_600, 4000, 210, 60, "corn salad, mache");
        c("samphire", "Salicornia europaea", VEG, EUROPE, 1_900, NEVER, 3000, 200, 100, "glasswort of salt marshes; ash made glass");
    }

    // =================================================================================
    //  FRUIT
    // =================================================================================
    static {
        c("fig", "Ficus carica", FRUIT, FERTILE, -9_400, NEVER, 5000, 740, 120,
          "parthenocarpic figs at Gilgal, Jordan valley: maybe the first tree domesticated; ripens on warm walls only here");
        c("date palm", "Phoenix dactylifera", FRUIT, FERTILE, -5_000, NEVER, 6000, 2800, 180, "Gulf and Mesopotamia; hand-pollinated");
        c("olive", "Olea europaea", FRUIT, FERTILE, -5_000, NEVER, 2000, 1150, 200,
          "Levant; oil for lamps, food, soap and anointing; the Mediterranean's tree");
        c("grape", "Vitis vinifera", FRUIT, CASIA, -6_000, 300, 4000, 690, 150,
          "Georgia's qvevri wine ~6,000 BCE; vineyards on the Mosel and in Roman Britain");
        c("pomegranate", "Punica granatum", FRUIT, CASIA, -3_000, NEVER, 8000, 830, 180, "Persia; Persephone's seeds");
        c("apple", "Malus domestica", FRUIT, CASIA, -1_000, 100, 8000, 520, 150,
          "from the wild apples of the Tien Shan, Kazakhstan, crossed with crab apples; grafted orchards spread with the Romans");
        c("pear", "Pyrus communis", FRUIT, CASIA, -1_000, 100, 8000, 570, 150, "Caucasus and Anatolia; perry");
        c("quince", "Cydonia oblonga", FRUIT, CASIA, -2_000, 900, 6000, 570, 170, "Caucasus; marmalade first meant quince paste");
        c("medlar", "Mespilus germanica", FRUIT, CASIA, -700, 100, 3000, 450, 180, "eaten bletted; Chaucer's open-arse");
        c("plum", "Prunus domestica", FRUIT, CASIA, -500, 100, 6000, 460, 140, "Caucasus hybrid; prunes");
        c("damson", "Prunus insititia", FRUIT, CASIA, -500, 100, 5000, 460, 140, "bullace; from Damascus (story)");
        c("sour cherry", "Prunus cerasus", FRUIT, CASIA, -500, 100, 5000, 500, 100, "Morello; kept by Romans");
        c("sweet cherry", "Prunus avium", FRUIT, EUROPE, -300, 100, 5000, 630, 90, "wild gean of the forest edge; grafted by Romans");
        c("apricot", "Prunus armeniaca", FRUIT, CHINA, -2_000, 1_600, 6000, 480, 120, "north China, via Armenia; warm walls here");
        c("peach", "Prunus persica", FRUIT, CHINA, -5_500, 1_600, 6000, 390, 120, "Yangtze stones ~5,500 BCE; fan-trained on walls here");
        c("almond", "Prunus dulcis", NUT, FERTILE, -3_000, NEVER, 500, 5790, 200, "bitter wild almonds hold cyanide; sweet ones are a mutant");
        c("pistachio", "Pistacia vera", NUT, CASIA, -1_000, NEVER, 500, 5600, 200, "Central Asian deserts");
        c("walnut", "Juglans regia", NUT, CASIA, -1_000, 100, 800, 6540, 180, "Persian walnut; Roman nux");
        c("sweet chestnut", "Castanea sativa", NUT, MEDIT, -500, 100, 2000, 2130, 180, "the bread tree of mountain villages");
        c("hazelnut", "Corylus avellana", NUT, EUROPE, 500, 1_000, 700, 6280, 180, "wild hazel fed the Mesolithic; cobnuts and filberts grafted later");
        c("strawberry (garden)", "Fragaria x ananassa", FRUIT, EUROPE, 1_750, 1_800, 8000, 320, 60,
          "Chilean x Virginian strawberries crossed by chance in Brittany ~1750");
        c("woodland strawberry", "Fragaria vesca", FRUIT, EUROPE, 1_300, 1_300, 1000, 320, 60, "alpine strawberry, the medieval garden berry");
        c("raspberry", "Rubus idaeus", FRUIT, EUROPE, 1_500, 1_500, 5000, 520, 60, "garden canes from the 1500s");
        c("blackberry (cultivated)", "Rubus fruticosus", FRUIT, NAMERICA, 1_800, 1_850, 6000, 430, 60, "thornless and trailing forms");
        c("gooseberry", "Ribes uva-crispa", FRUIT, EUROPE, 1_500, 1_500, 5000, 440, 70, "England's gooseberry clubs grew giants");
        c("redcurrant", "Ribes rubrum", FRUIT, EUROPE, 1_400, 1_400, 5000, 560, 70, "Low Countries");
        c("blackcurrant", "Ribes nigrum", FRUIT, EUROPE, 1_600, 1_600, 5000, 630, 70, "vitamin C syrup in the Second World War");
        c("highbush blueberry", "Vaccinium corymbosum", FRUIT, NAMERICA, 1_908, 1_930, 6000, 570, 80, "tamed by Frederick Coville and Elizabeth White, New Jersey 1908-1916");
        c("cranberry", "Vaccinium macrocarpon", FRUIT, NAMERICA, 1_816, NEVER, 15000, 460, 120, "bogs of Cape Cod from 1816");
        c("elderberry", "Sambucus nigra", FRUIT, EUROPE, 1_900, 1_950, 4000, 730, 90, "hedgerow; orchards are new");
        c("sea buckthorn", "Hippophae rhamnoides", FRUIT, CASIA, 1_930, 1_980, 4000, 820, 100, "Russian and Chinese breeding");
        c("citron", "Citrus medica", FRUIT, SASIA, -1_200, NEVER, 8000, 300, 270, "the first citrus to reach the Mediterranean (Jewish etrog)");
        c("lemon", "Citrus limon", FRUIT, SASIA, 100, NEVER, 20000, 290, 270, "citron x bitter orange; cured scurvy at sea");
        c("sweet orange", "Citrus sinensis", FRUIT, CHINA, -2_500, NEVER, 20000, 470, 300, "south China; Portugal brought it west ~1500 (portokali)");
        c("bitter orange", "Citrus aurantium", FRUIT, CHINA, 0, NEVER, 15000, 370, 300, "Seville marmalade");
        c("mandarin", "Citrus reticulata", FRUIT, CHINA, -1_000, NEVER, 20000, 530, 300, "the ancestor of most citrus");
        c("pomelo", "Citrus maxima", FRUIT, SEASIA, -1_000, NEVER, 15000, 380, 300, "largest citrus");
        c("grapefruit", "Citrus x paradisi", FRUIT, MESO, 1_750, NEVER, 30000, 420, 300, "chance cross on Barbados, 1750");
        c("lime", "Citrus aurantiifolia", FRUIT, SEASIA, 0, NEVER, 15000, 300, 270, "limeys of the Royal Navy");
        c("yuzu", "Citrus junos", FRUIT, CHINA, 500, NEVER, 8000, 210, 270, "cold-hardy citrus of Japan");
        c("kumquat", "Fortunella japonica", FRUIT, CHINA, 1_000, NEVER, 8000, 710, 270, "eaten whole");
        c("banana", "Musa acuminata", FRUIT, NGUINEA, -5_000, NEVER, 15000, 890, 300,
          "Kuk Swamp ~5,000 BCE; seedless hybrids with Musa balbisiana; Africa by ~500 BCE");
        c("plantain", "Musa x paradisiaca (AAB)", FRUIT, SEASIA, -2_000, NEVER, 12000, 1220, 330, "cooking banana; a staple in Uganda and West Africa");
        c("Fe'i banana", "Musa troglodytarum", FRUIT, NGUINEA, -2_000, NEVER, 8000, 1000, 330, "upright bunches; Tahiti");
        c("mango", "Mangifera indica", FRUIT, SASIA, -2_000, NEVER, 8000, 600, 120, "India and Myanmar");
        c("jackfruit", "Artocarpus heterophyllus", FRUIT, SASIA, -1_000, NEVER, 20000, 950, 150, "the largest tree fruit");
        c("breadfruit", "Artocarpus altilis", FRUIT, NGUINEA, -1_000, NEVER, 15000, 1030, 120,
          "seedless breadfruit spread across Polynesia; the Bounty's cargo");
        c("lychee", "Litchi chinensis", FRUIT, CHINA, -100, NEVER, 5000, 660, 100, "carried by relay riders to the Tang court");
        c("longan", "Dimocarpus longan", FRUIT, CHINA, -100, NEVER, 5000, 600, 120, "dragon eye");
        c("rambutan", "Nephelium lappaceum", FRUIT, SEASIA, 0, NEVER, 6000, 820, 110, "hairy lychee");
        c("durian", "Durio zibethinus", FRUIT, SEASIA, 0, NEVER, 6000, 1470, 120, "smells like that");
        c("mangosteen", "Garcinia mangostana", FRUIT, SEASIA, 0, NEVER, 4000, 730, 150, "queen of fruits");
        c("persimmon", "Diospyros kaki", FRUIT, CHINA, -500, 1_800, 8000, 700, 180, "kaki; dried hoshigaki");
        c("jujube", "Ziziphus jujuba", FRUIT, CHINA, -5_000, NEVER, 6000, 790, 150, "Chinese date");
        c("loquat", "Eriobotrya japonica", FRUIT, CHINA, 0, NEVER, 8000, 470, 150, "flowers in winter");
        c("Chinese bayberry", "Morella rubra", FRUIT, CHINA, 0, NEVER, 6000, 300, 90, "yangmei");
        c("kiwifruit", "Actinidia deliciosa", FRUIT, CHINA, 1_904, 1_980, 20000, 610, 180,
          "Chinese gooseberry seeds taken to New Zealand in 1904 by Isabel Fraser");
        c("white mulberry", "Morus alba", FRUIT, CHINA, -3_000, 1_600, 4000, 430, 60, "grown for silkworm leaves; James I's failed English silk");
        c("black mulberry", "Morus nigra", FRUIT, CASIA, -500, 100, 4000, 430, 60, "Persia");
        c("carob", "Ceratonia siliqua", FRUIT, MEDIT, -1_000, NEVER, 3000, 2220, 300, "carat comes from its seeds");
        c("pineapple", "Ananas comosus", FRUIT, AMAZON, -2_000, NEVER, 25000, 500, 540, "Parana-Paraguay; pineries of English stately homes");
        c("papaya", "Carica papaya", FRUIT, MESO, -1_000, NEVER, 30000, 430, 270, "papain");
        c("avocado", "Persea americana", FRUIT, MESO, -5_000, NEVER, 8000, 1600, 300, "Tehuacan valley; Aztec ahuacatl");
        c("guava", "Psidium guajava", FRUIT, AMAZON, -2_500, NEVER, 15000, 680, 120, "Peru tombs");
        c("cherimoya", "Annona cherimola", FRUIT, ANDES, -1_000, NEVER, 8000, 750, 180, "custard apple");
        c("soursop", "Annona muricata", FRUIT, AMAZON, -1_000, NEVER, 8000, 660, 180, "graviola");
        c("passion fruit", "Passiflora edulis", FRUIT, AMAZON, 1_000, NEVER, 10000, 970, 80, "Brazil");
        c("lucuma", "Pouteria lucuma", FRUIT, ANDES, -2_000, NEVER, 6000, 990, 180, "Moche pottery fruit");
        c("pepino", "Solanum muricatum", FRUIT, ANDES, -500, NEVER, 15000, 220, 120, "melon pear");
        c("naranjilla", "Solanum quitoense", FRUIT, ANDES, 1_500, NEVER, 8000, 250, 180, "lulo");
        c("tamarillo", "Solanum betaceum", FRUIT, ANDES, 1_000, NEVER, 10000, 310, 180, "tree tomato");
        c("prickly pear", "Opuntia ficus-indica", FRUIT, MESO, -1_000, NEVER, 10000, 410, 120, "cactus pads and fruit; host of the cochineal insect");
        c("sapodilla", "Manilkara zapota", FRUIT, MESO, -500, NEVER, 10000, 830, 200, "its latex is chicle, the first chewing gum");
        c("mamey sapote", "Pouteria sapota", FRUIT, MESO, -500, NEVER, 8000, 1240, 300, "Maya fruit");
        c("acai", "Euterpe oleracea", FRUIT, AMAZON, 1_000, NEVER, 8000, 700, 180, "palm berries of the Para estuary");
        c("peach palm", "Bactris gasipaes", FRUIT, AMAZON, -3_000, NEVER, 10000, 1960, 200, "pejibaye; cooked fruit and palm hearts");
        c("baobab", "Adansonia digitata", FRUIT, WAFRICA, 0, NEVER, 2000, 2500, 200, "fruit pulp, leaves; barely domesticated");
        c("African plum", "Dacryodes edulis", FRUIT, WAFRICA, 0, NEVER, 5000, 2000, 150, "safou");
        c("tamarind", "Tamarindus indica", FRUIT, EAFRICA, -500, NEVER, 5000, 2390, 240, "Africa first, India's tart pulp");
        c("cranberry bean", "Phaseolus vulgaris (borlotti)", PULSE, ANDES, 1_000, 1_600, 600, 3400, 100, "borlotti; a common bean form");
    }

    // =================================================================================
    //  NUTS (tree and palm nuts)
    // =================================================================================
    static {
        c("coconut", "Cocos nucifera", NUT, SEASIA, -1_000, NEVER, 4000, 3540, 365,
          "two domestications, Pacific and Indian Ocean; copra, coir, toddy");
        c("Brazil nut", "Bertholletia excelsa", NUT, AMAZON, -1_000, NEVER, 300, 6560, 400, "gathered from wild groves tended for millennia");
        c("cashew", "Anacardium occidentale", NUT, AMAZON, 1_000, NEVER, 800, 5530, 90, "NE Brazil; the Portuguese took it to India and Africa");
        c("macadamia", "Macadamia integrifolia", NUT, NGUINEA, 1_880, NEVER, 800, 7180, 200, "Australian bush nut, grown in Hawaii from the 1880s");
        c("pecan", "Carya illinoinensis", NUT, NAMERICA, 1_846, NEVER, 600, 6910, 200, "grafted by Antoine, an enslaved gardener, in Louisiana 1846");
        c("Chinese chestnut", "Castanea mollissima", NUT, CHINA, -2_000, 1_900, 2000, 2240, 180, "blight-resistant");
        c("pine nut", "Pinus pinea", NUT, MEDIT, -500, NEVER, 300, 6730, 1000, "stone pine; Roman pesto");
        c("candlenut", "Aleurites moluccanus", NUT, SEASIA, -1_000, NEVER, 2000, 6200, 200, "kukui; burned as candles");
        c("canarium nut", "Canarium indicum", NUT, NGUINEA, -3_000, NEVER, 2000, 6000, 200, "galip nut of Melanesia");
        c("pili nut", "Canarium ovatum", NUT, SEASIA, 0, NEVER, 2000, 7190, 200, "Philippines");
        c("kola nut", "Cola nitida", DRUG, WAFRICA, 500, NEVER, 1000, 0, 150, "caffeine; gift of hospitality; the original cola");
        c("betel nut", "Areca catechu", DRUG, SEASIA, -1_000, NEVER, 2000, 0, 365, "areca palm; chewed with betel leaf and lime");
        c("shea", "Vitellaria paradoxa", OIL, WAFRICA, 100, NEVER, 500, 8840, 150, "shea butter; parkland trees spared by farmers for a millennium");
        c("oil palm", "Elaeis guineensis", OIL, WAFRICA, -1_000, NEVER, 3000, 8840, 180, "West African palm wine and oil; now the world's top oil");
    }

    // =================================================================================
    //  OIL CROPS
    // =================================================================================
    static {
        c("flax (linseed)", "Linum usitatissimum", OIL, FERTILE, -8_500, -5_500, 500, 5340, 100,
          "founder crop: oil seed first, then linen fibre; linseed oil for paint");
        c("opium poppy (seed)", "Papaver somniferum", OIL, EUROPE, -5_500, -5_300, 600, 5250, 120,
          "domesticated in western Europe (Bandkeramik); oil, seed cakes and the drug");
        c("gold-of-pleasure", "Camelina sativa", OIL, EUROPE, -2_000, -1_000, 700, 5000, 90,
          "false flax; Bronze Age oil seed of the north; now jet fuel trials");
        c("sesame", "Sesamum indicum", OIL, SASIA, -2_500, NEVER, 400, 5730, 100, "Harappa; the oldest oil seed of the tropics");
        c("rapeseed", "Brassica napus", OIL, EUROPE, 1_300, 1_400, 1200, 5000, 300,
          "lamp oil of medieval Low Countries; canola bred in Canada in the 1970s");
        c("turnip rape", "Brassica rapa subsp. oleifera", OIL, EUROPE, -500, 1_300, 1000, 5000, 200, "colza and the older oil brassica");
        c("brown mustard", "Brassica juncea (seed)", SPICE, SASIA, -2_000, 1_700, 800, 5080, 100, "Indian mustard oil");
        c("white mustard", "Sinapis alba", SPICE, MEDIT, -500, 100, 900, 5080, 90, "English mustard");
        c("black mustard", "Brassica nigra", SPICE, FERTILE, -500, 100, 700, 5080, 90, "the mustard seed of the parables");
        c("safflower", "Carthamus tinctorius", OIL, FERTILE, -2_000, NEVER, 600, 5170, 130, "dye in Tutankhamun's garlands, then oil");
        c("sunflower", "Helianthus annuus", OIL, NAMERICA, -2_000, 1_600, 1000, 5840, 120,
          "domesticated in eastern North America (also Mexico); Russian Orthodox Lent allowed its oil, so Russia bred it");
        c("castor bean", "Ricinus communis", OIL, EAFRICA, -4_000, NEVER, 800, 0, 150, "lamp oil in Egypt; seeds hold ricin");
        c("niger seed", "Guizotia abyssinica", OIL, EAFRICA, -1_000, NEVER, 400, 5150, 120, "Ethiopia; now bird seed");
        c("perilla", "Perilla frutescens", OIL, CHINA, -1_000, NEVER, 600, 5000, 120, "Korean leaf and oil");
        c("tung tree", "Vernicia fordii", OIL, CHINA, 500, NEVER, 2000, 0, 200, "drying oil for varnish and caulking");
        c("jojoba", "Simmondsia chinensis", OIL, MESO, 1_970, NEVER, 1000, 0, 200, "Sonoran desert wax, a whale-oil replacement");
        c("cotton (seed oil)", "Gossypium hirsutum (seed)", OIL, MESO, 1_860, NEVER, 600, 8840, 160, "a by-product of ginning");
    }

    // =================================================================================
    //  SUGAR AND STARCH CROPS
    // =================================================================================
    static {
        c("sugarcane", "Saccharum officinarum", SUGAR, NGUINEA, -6_000, NEVER, 30000, 300, 365,
          "New Guinea; crystal sugar in India ~350 CE; Caribbean slave plantations from the 1500s");
        c("sugar beet", "Beta vulgaris (Altissima)", SUGAR, EUROPE, 1_747, 1_802, 20000, 430, 180,
          "Marggraf found beet sugar in 1747; Achard's first factory, Silesia 1802; Napoleon's answer to the blockade");
        c("sago palm", "Metroxylon sagu", SUGAR, NGUINEA, -5_000, NEVER, 6000, 3500, 4000, "pith starch, one tree feeds a family for months");
        c("sweet sorghum", "Sorghum bicolor (sweet)", SUGAR, EAFRICA, 1_000, NEVER, 20000, 300, 120, "sorghum molasses");
        c("sugar maple", "Acer saccharum", SUGAR, NAMERICA, 1_500, NEVER, 50, 2600, 30, "tapped by the Haudenosaunee; not a crop, a stand");
        c("palmyra palm", "Borassus flabellifer", SUGAR, SASIA, -500, NEVER, 3000, 2000, 365, "jaggery and toddy");
        c("agave (mezcal)", "Agave americana", SUGAR, MESO, -1_000, NEVER, 20000, 400, 3000, "roasted hearts, pulque, mezcal; sisal fibre from a cousin");
        c("stevia", "Stevia rebaudiana", SUGAR, AMAZON, 1_970, NEVER, 2000, 0, 150, "Guarani sweet herb; farmed since the 1970s");
        c("licorice", "Glycyrrhiza glabra", SUGAR, FERTILE, 1_000, 1_500, 3000, 0, 1000, "Pontefract cakes; a medicine first");
    }

    // =================================================================================
    //  HERBS AND SPICES
    // =================================================================================
    static {
        c("coriander", "Coriandrum sativum", SPICE, FERTILE, -7_000, 100, 800, 2980, 100, "Nahal Hemar cave ~7,000 BCE; cilantro leaf");
        c("cumin", "Cuminum cyminum", SPICE, FERTILE, -2_000, NEVER, 500, 3750, 110, "Egyptian mummies");
        c("dill", "Anethum graveolens", SPICE, FERTILE, -1_500, 100, 800, 3050, 90, "Amenhotep II's tomb");
        c("fennel", "Foeniculum vulgare", SPICE, MEDIT, -500, 100, 1000, 3450, 150, "Romans; Charlemagne's garden list");
        c("anise", "Pimpinella anisum", SPICE, FERTILE, -1_500, 1_500, 600, 3370, 120, "ouzo, pastis");
        c("caraway", "Carum carvi", SPICE, EUROPE, -3_000, -3_000, 1000, 3330, 300, "seeds in Swiss lake villages; rye bread");
        c("parsley", "Petroselinum crispum", SPICE, MEDIT, -500, 100, 8000, 360, 80, "garland of Greek victors");
        c("mint", "Mentha spp.", SPICE, MEDIT, -1_000, 100, 10000, 700, 100, "peppermint is a 1690s English hybrid");
        c("sage", "Salvia officinalis", SPICE, MEDIT, -500, 100, 3000, 3150, 365, "the herb of health in monastery gardens");
        c("rosemary", "Salvia rosmarinus", SPICE, MEDIT, -500, 1_340, 3000, 1310, 365, "for remembrance");
        c("thyme", "Thymus vulgaris", SPICE, MEDIT, -500, 1_000, 3000, 1010, 365, "Egyptian embalming");
        c("oregano", "Origanum vulgare", SPICE, MEDIT, -500, 1_000, 3000, 2650, 365, "marjoram's cousin");
        c("marjoram", "Origanum majorana", SPICE, MEDIT, -500, 1_000, 3000, 2710, 120, "sweet marjoram");
        c("basil", "Ocimum basilicum", SPICE, SASIA, -500, 1_500, 5000, 230, 90, "tulsi is its holy cousin");
        c("bay laurel", "Laurus nobilis", SPICE, MEDIT, -500, 1_500, 1000, 3130, 365, "wreaths of poets");
        c("tarragon", "Artemisia dracunculus", SPICE, CASIA, 1_200, 1_550, 3000, 2950, 365, "French cooking");
        c("lovage", "Levisticum officinale", SPICE, CASIA, 0, 800, 5000, 200, 365, "Benedictine gardens");
        c("borage", "Borago officinalis", SPICE, MEDIT, 1_000, 1_200, 3000, 210, 60, "starflower; Pimm's");
        c("chervil", "Anthriscus cerefolium", SPICE, CASIA, -500, 100, 4000, 2370, 60, "fines herbes");
        c("savory", "Satureja hortensis", SPICE, MEDIT, -500, 800, 3000, 2720, 90, "bean herb");
        c("hyssop", "Hyssopus officinalis", SPICE, MEDIT, -500, 1_000, 3000, 2800, 365, "a purging herb of the Psalms");
        c("saffron", "Crocus sativus", SPICE, MEDIT, -1_600, 1_350, 8, 3100, 60,
          "Minoan frescoes; a sterile triploid; Saffron Walden, England grew it from the 1300s; 150,000 flowers a kilo");
        c("black pepper", "Piper nigrum", SPICE, SASIA, -1_200, NEVER, 1000, 2510, 240,
          "Malabar coast; peppercorns in Ramesses II's nostrils; the trade that drove the age of sail");
        c("long pepper", "Piper longum", SPICE, SASIA, -500, NEVER, 800, 2500, 240, "the Romans' favourite pepper");
        c("betel leaf", "Piper betle", DRUG, SEASIA, -1_000, NEVER, 4000, 0, 365, "chewed with areca nut");
        c("cardamom", "Elettaria cardamomum", SPICE, SASIA, -500, NEVER, 200, 3110, 365, "Western Ghats");
        c("black cardamom", "Amomum subulatum", SPICE, SASIA, 500, NEVER, 300, 3000, 365, "Sikkim smoke-dried");
        c("ginger", "Zingiber officinale", SPICE, SEASIA, -1_000, NEVER, 15000, 800, 240, "never found wild; Confucius ate it at every meal");
        c("turmeric", "Curcuma longa", SPICE, SASIA, -2_000, NEVER, 20000, 3120, 270, "Harappan pots; a dye too");
        c("galangal", "Alpinia galanga", SPICE, SEASIA, 0, NEVER, 15000, 700, 300, "Thai and Javanese cooking");
        c("cinnamon", "Cinnamomum verum", SPICE, SASIA, -1_500, NEVER, 300, 2470, 730, "Sri Lankan bark; Egyptian embalming spice");
        c("cassia", "Cinnamomum cassia", SPICE, CHINA, -500, NEVER, 400, 2470, 730, "Chinese cinnamon");
        c("clove", "Syzygium aromaticum", SPICE, SEASIA, -1_700, NEVER, 300, 2740, 365,
          "Moluccas; cloves at Terqa, Syria ~1,700 BCE; the Dutch burned trees to hold the price");
        c("nutmeg and mace", "Myristica fragrans", SPICE, SEASIA, -1_000, NEVER, 400, 5250, 365,
          "the Banda Islands; the Dutch massacre of 1621; Manhattan traded for Run island");
        c("star anise", "Illicium verum", SPICE, CHINA, 0, NEVER, 500, 3370, 365, "five-spice");
        c("Sichuan pepper", "Zanthoxylum simulans", SPICE, CHINA, -500, NEVER, 500, 3000, 365, "numbing spice");
        c("vanilla", "Vanilla planifolia", SPICE, MESO, 1_000, NEVER, 300, 2880, 270,
          "Totonac orchid; hand-pollinated after Edmond Albius, an enslaved boy of 12 on Reunion, found how in 1841");
        c("allspice", "Pimenta dioica", SPICE, MESO, 1_000, NEVER, 1000, 2630, 270, "Jamaica pepper");
        c("annatto", "Bixa orellana", DYE, AMAZON, -1_000, NEVER, 1000, 0, 270, "achiote; red body paint and cheese colour");
        c("sumac", "Rhus coriaria", SPICE, FERTILE, -500, NEVER, 1000, 2400, 200, "sour spice before lemons");
        c("nigella", "Nigella sativa", SPICE, FERTILE, -1_500, NEVER, 500, 3450, 130, "black seed in Tutankhamun's tomb");
        c("ajwain", "Trachyspermum ammi", SPICE, SASIA, -500, NEVER, 800, 3050, 130, "carom");
        c("asafoetida", "Ferula assa-foetida", SPICE, CASIA, -500, NEVER, 100, 2970, 1500, "devil's dung; stands in for onions");
        c("silphium", "Ferula (extinct)", SPICE, MEDIT, -600, NEVER, 50, 0, 365,
          "Cyrene's fortune; gone by the 1st century CE, the first plant people drove extinct (story)");
        c("hop", "Humulus lupulus", SPICE, EUROPE, 700, 800, 1500, 0, 150,
          "hop gardens in Carolingian Bavaria; keeps beer; England resisted until the 1500s");
        c("wasabi", "Eutrema japonicum", SPICE, CHINA, 1_600, NEVER, 5000, 1090, 600, "Shizuoka streams");
        c("lemongrass", "Cymbopogon citratus", SPICE, SEASIA, 0, NEVER, 20000, 990, 200, "citronella's cousin");
    }

    // =================================================================================
    //  STIMULANTS AND MEDICINES
    // =================================================================================
    static {
        c("opium poppy (latex)", "Papaver somniferum", DRUG, EUROPE, -5_500, -5_300, 20, 0, 120,
          "the oldest medicine crop; laudanum; morphine 1804; the Opium Wars");
        c("cannabis", "Cannabis sativa", DRUG, CHINA, -6_000, -500, 500, 0, 120,
          "East Asia for fibre and seed; burnt in braziers at Jirzankal, Pamirs, ~500 BCE");
        c("tea", "Camellia sinensis", DRUG, CHINA, -500, NEVER, 1000, 0, 365,
          "Yunnan; tea at the Han emperor Jing's tomb ~150 BCE; Assam tea in 1830s India");
        c("coffee (arabica)", "Coffea arabica", DRUG, EAFRICA, 1_400, NEVER, 500, 0, 270,
          "Ethiopian forest shrub; first brewed by Sufis in Yemen ~1450");
        c("coffee (robusta)", "Coffea canephora", DRUG, WAFRICA, 1_890, NEVER, 800, 0, 300, "Congo; most instant coffee");
        c("cacao", "Theobroma cacao", DRUG, AMAZON, -3_300, NEVER, 400, 2280, 160,
          "Santa Ana-La Florida, Ecuador ~3,300 BCE; Maya and Aztec chocolate drink; beans as money");
        c("tobacco", "Nicotiana tabacum", DRUG, ANDES, -1_000, 1_600, 1200, 0, 120,
          "Andean hybrid; smoked through the Americas; Virginia tobacco from 1612; grown in English fields until banned 1652");
        c("Aztec tobacco", "Nicotiana rustica", DRUG, ANDES, -1_000, 1_560, 1000, 0, 100, "strong, ritual tobacco; the first sent to Europe");
        c("coca", "Erythroxylum coca", DRUG, ANDES, -6_000, NEVER, 1500, 0, 365, "leaves chewed with lime for 8,000 years");
        c("yerba mate", "Ilex paraguariensis", DRUG, AMAZON, 1_650, NEVER, 5000, 0, 365, "Jesuit plantations of Paraguay");
        c("guarana", "Paullinia cupana", DRUG, AMAZON, 1_000, NEVER, 500, 0, 365, "Satere-Mawe vine");
        c("khat", "Catha edulis", DRUG, EAFRICA, 1_300, NEVER, 2000, 0, 365, "chewed in Yemen and Ethiopia");
        c("kava", "Piper methysticum", DRUG, NGUINEA, -1_000, NEVER, 3000, 0, 1000, "Vanuatu; the Pacific's ceremonial drink");
        c("cinchona", "Cinchona officinalis", DRUG, ANDES, 1_850, NEVER, 500, 0, 2500,
          "Jesuits' bark against malaria; seeds smuggled out in 1865 by Charles Ledger and Manuel Mamani, who died for it");
        c("foxglove", "Digitalis purpurea", DRUG, EUROPE, 1_785, 1_785, 1000, 0, 365, "William Withering's dropsy cure; digoxin");
        c("chamomile", "Matricaria chamomilla", DRUG, EUROPE, 1_000, 1_000, 500, 0, 70, "tea for fevers and sleep");
        c("marigold (pot)", "Calendula officinalis", DRUG, MEDIT, 1_000, 1_200, 1000, 0, 70, "salves; poor man's saffron");
        c("valerian", "Valeriana officinalis", DRUG, EUROPE, 1_000, 1_200, 2000, 0, 365, "sleep root");
        c("feverfew", "Tanacetum parthenium", DRUG, CASIA, 1_000, 1_200, 1000, 0, 120, "migraine herb");
        c("comfrey", "Symphytum officinale", DRUG, EUROPE, 1_000, 1_000, 10000, 0, 120, "knitbone poultices");
        c("lavender", "Lavandula angustifolia", DRUG, MEDIT, 500, 1_500, 1000, 0, 365, "Mitcham lavender fields of Surrey");
        c("aloe vera", "Aloe vera", DRUG, FERTILE, -1_500, NEVER, 10000, 0, 365, "burn gel since the Ebers papyrus");
        c("wormwood", "Artemisia absinthium", DRUG, EUROPE, 1_000, 1_000, 2000, 0, 365, "absinthe; worms");
        c("sweet wormwood", "Artemisia annua", DRUG, CHINA, 340, NEVER, 2000, 0, 150, "qinghao; Tu Youyou's artemisinin, 1972");
        c("henbane", "Hyoscyamus niger", DRUG, EUROPE, -500, -500, 500, 0, 120, "witches' herb; Bronze Age beer additive (debated)");
        c("deadly nightshade", "Atropa belladonna", DRUG, EUROPE, 1_500, 1_500, 500, 0, 365, "atropine; wide pupils of Venetian ladies");
        c("mandrake", "Mandragora officinarum", DRUG, MEDIT, -500, NEVER, 300, 0, 365, "surgical sleep sponge; the shrieking root");
        c("ephedra", "Ephedra sinica", DRUG, CHINA, -500, NEVER, 1000, 0, 365, "ma huang; ephedrine");
    }

    // =================================================================================
    //  FIBRE CROPS
    // =================================================================================
    static {
        c("flax (linen)", "Linum usitatissimum (fibre)", FIBRE, FERTILE, -7_000, -4_000, 500, 0, 100,
          "linen at Nahal Hemar ~7,000 BCE; wild flax twine at Dzudzuana, Georgia, 30,000 years ago");
        c("hemp", "Cannabis sativa (fibre)", FIBRE, CHINA, -4_000, -500, 1500, 0, 110,
          "rope, sailcloth and paper; the Royal Navy's sails and rigging");
        c("cotton (Old World)", "Gossypium arboreum", FIBRE, SASIA, -5_000, NEVER, 300, 0, 180, "Mehrgarh copper bead with cotton thread ~5,000 BCE");
        c("cotton (Levant)", "Gossypium herbaceum", FIBRE, EAFRICA, -3_000, NEVER, 300, 0, 180, "Nubia and Arabia");
        c("upland cotton", "Gossypium hirsutum", FIBRE, MESO, -3_400, NEVER, 400, 0, 160,
          "Yucatan; 90% of cotton today; the cotton gin of 1793 and the American South's slavery");
        c("sea island cotton", "Gossypium barbadense", FIBRE, ANDES, -4_500, NEVER, 300, 0, 180, "Peru coast fishing nets; Egyptian long staple");
        c("jute", "Corchorus capsularis", FIBRE, SASIA, 1_600, NEVER, 2000, 0, 120, "Bengal; sacks and hessian");
        c("ramie", "Boehmeria nivea", FIBRE, CHINA, -3_000, NEVER, 1500, 0, 90, "China grass; mummy cloth");
        c("kenaf", "Hibiscus cannabinus", FIBRE, WAFRICA, -500, NEVER, 2000, 0, 120, "rope and paper");
        c("sisal", "Agave sisalana", FIBRE, MESO, 1_000, NEVER, 1000, 0, 1000, "Yucatan twine; henequen boom 1880s");
        c("abaca", "Musa textilis", FIBRE, SEASIA, 1_000, NEVER, 1000, 0, 700, "Manila hemp; ship rope, tea bags");
        c("nettle (fibre)", "Urtica dioica", FIBRE, EUROPE, -800, -800, 300, 0, 100,
          "Bronze Age nettle cloth at Voldtofte, Denmark; German army shirts in 1915");
        c("paper mulberry", "Broussonetia papyrifera", FIBRE, CHINA, -1_000, NEVER, 1000, 0, 365, "tapa cloth, washi paper; tracks the Austronesian voyages");
        c("papyrus", "Cyperus papyrus", FIBRE, EAFRICA, -3_000, NEVER, 10000, 0, 365, "Nile marsh sedge; paper, boats, sandals");
        c("rush (for mats)", "Juncus effusus", FIBRE, CHINA, 500, NEVER, 5000, 0, 200, "tatami matting");
        c("willow (osier)", "Salix viminalis", FIBRE, EUROPE, -500, -500, 10000, 0, 365, "coppiced withies for baskets, hurdles and wattle");
        c("New Zealand flax", "Phormium tenax", FIBRE, NGUINEA, 1_300, NEVER, 2000, 0, 1000, "harakeke, woven by Maori");
        c("kapok", "Ceiba pentandra", FIBRE, AMAZON, 500, NEVER, 500, 0, 365, "life-jacket stuffing; Maya sacred tree");
    }

    // =================================================================================
    //  DYES, RESINS AND OTHER USES
    // =================================================================================
    static {
        c("woad", "Isatis tinctoria", DYE, CASIA, -3_000, -500, 1500, 0, 150, "blue of the Picts (story) and medieval cloth towns");
        c("indigo", "Indigofera tinctoria", DYE, SASIA, -2_500, NEVER, 800, 0, 120, "Indian blue; Bengal indigo revolt 1859; synthetic 1897");
        c("madder", "Rubia tinctorum", DYE, CASIA, -1_500, 800, 2000, 0, 900, "Turkey red; redcoats");
        c("weld", "Reseda luteola", DYE, MEDIT, -500, 100, 2000, 0, 300, "dyer's rocket, the brightest yellow; Lincoln green with woad");
        c("dyer's broom", "Genista tinctoria", DYE, EUROPE, 1_000, 1_000, 1000, 0, 365, "yellow");
        c("henna", "Lawsonia inermis", DYE, FERTILE, -1_500, NEVER, 2000, 0, 365, "hair and skin; mummies' nails");
        c("indigo (American)", "Indigofera suffruticosa", DYE, MESO, 0, NEVER, 800, 0, 120, "Maya blue");
        c("logwood", "Haematoxylum campechianum", DYE, MESO, 1_500, NEVER, 2000, 0, 3000, "black dye; Belize logging");
        c("teasel", "Dipsacus sativus", DYE, MEDIT, 1_000, 1_300, 1500, 0, 365, "fuller's teasel: heads raised the nap on wool cloth");
        c("rubber tree", "Hevea brasiliensis", DYE, AMAZON, 1_876, NEVER, 500, 0, 365,
          "Olmec balls from wild latex ~1,600 BCE; seeds taken by Henry Wickham in 1876 for Asian plantations");
        c("gutta-percha", "Palaquium gutta", DYE, SEASIA, 1_850, NEVER, 300, 0, 365, "insulated the first undersea telegraph cables");
        c("lacquer tree", "Toxicodendron vernicifluum", DYE, CHINA, -5_000, NEVER, 100, 0, 365, "Jomon red lacquer ~7,000 BCE (Kakinoshima)");
        c("frankincense", "Boswellia sacra", DYE, FERTILE, -2_000, NEVER, 10, 0, 365, "tapped in Dhofar and Somaliland; the incense road");
        c("myrrh", "Commiphora myrrha", DYE, EAFRICA, -2_000, NEVER, 10, 0, 365, "embalming and incense");
        c("bamboo", "Bambusa vulgaris", FIBRE, CHINA, -5_000, NEVER, 20000, 0, 365, "building, paper, scaffolds, pipes");
        c("bottle gourd (vessel)", "Lagenaria siceraria (shell)", DYE, WAFRICA, -8_000, NEVER, 4000, 0, 120, "water bottles, floats, rattles");
        c("tree tobacco", "Nicotiana glauca", DYE, ANDES, 1_800, NEVER, 0, 0, 365, "an ornamental weed of the world");
        c("pyrethrum", "Tanacetum cinerariifolium", DYE, EUROPE, 1_840, NEVER, 1000, 0, 365, "Dalmatian insect powder");
        c("cork oak", "Quercus suber", DYE, MEDIT, -500, NEVER, 300, 0, 3000, "bark stripped every nine years");
        c("tea tree (oil)", "Melaleuca alternifolia", DYE, NGUINEA, 1_925, NEVER, 200, 0, 365, "Bundjalung antiseptic");
        c("sweetgrass", "Hierochloe odorata", DYE, NAMERICA, 1_000, NEVER, 2000, 0, 365, "braided for smudging and baskets");
        c("soapwort", "Saponaria officinalis", DYE, EUROPE, 1_000, 1_000, 2000, 0, 365, "washed wool before soap was cheap");
        c("rush (for lights)", "Juncus effusus (pith)", DYE, EUROPE, 500, 500, 3000, 0, 200, "rushlights dipped in fat");
        c("flax (bast)", "Linum usitatissimum (tow)", DYE, EUROPE, -3_000, -3_000, 300, 0, 100, "tow and oakum for caulking");
    }

    // =================================================================================
    //  FODDER AND GREEN MANURE
    // =================================================================================
    static {
        c("alfalfa", "Medicago sativa", FODDER, CASIA, -1_000, 1_700, 8000, 0, 365,
          "Persian horse fodder; Chinese envoys brought it east with the heavenly horses ~126 BCE");
        c("red clover", "Trifolium pratense", FODDER, EUROPE, 1_550, 1_620, 6000, 0, 365,
          "Flanders and Brabant; with turnips, the Norfolk four-course rotation that ended fallow");
        c("white clover", "Trifolium repens", FODDER, EUROPE, 1_700, 1_750, 4000, 0, 365, "grazing leys");
        c("sainfoin", "Onobrychis viciifolia", FODDER, EUROPE, 1_550, 1_650, 6000, 0, 365, "holy hay of chalk downs");
        c("lucerne (Spanish)", "Medicago sativa (Andalusia)", FODDER, MEDIT, 700, 1_650, 8000, 0, 365, "Moorish Spain");
        c("perennial ryegrass", "Lolium perenne", FODDER, EUROPE, 1_677, 1_700, 8000, 0, 365, "the first sown grass, England 1677");
        c("timothy grass", "Phleum pratense", FODDER, NAMERICA, 1_720, 1_760, 7000, 0, 365, "named for Timothy Hanson who spread it");
        c("fodder beet", "Beta vulgaris (Crassa)", FODDER, EUROPE, 1_750, 1_780, 50000, 0, 180, "mangel-wurzel");
        c("vetch (hairy)", "Vicia villosa", FODDER, EUROPE, 1_800, 1_850, 4000, 0, 200, "winter cover");
        c("fodder kale", "Brassica oleracea (fodder)", FODDER, EUROPE, 1_700, 1_750, 30000, 0, 200, "marrow-stem kale for cattle");
        c("berseem", "Trifolium alexandrinum", FODDER, FERTILE, -500, NEVER, 8000, 0, 180, "Egyptian clover");
        c("lablab (fodder)", "Lablab purpureus (fodder)", FODDER, EAFRICA, 1_900, NEVER, 5000, 0, 150, "tropical hay");
        c("sorghum-sudangrass", "Sorghum x drummondii", FODDER, EAFRICA, 1_909, NEVER, 15000, 0, 100, "summer forage");
        c("napier grass", "Pennisetum purpureum", FODDER, EAFRICA, 1_910, NEVER, 30000, 0, 365, "elephant grass");
        c("leucaena", "Leucaena leucocephala", FODDER, MESO, -1_000, NEVER, 10000, 0, 365, "a tree of browse and seeds");
        c("tagasaste", "Cytisus proliferus", FODDER, MEDIT, 1_880, NEVER, 8000, 0, 365, "tree lucerne of the Canaries");
        c("azolla", "Azolla pinnata", FODDER, CHINA, 1_000, NEVER, 10000, 0, 30, "a water fern that fixes nitrogen in rice paddies");
    }

    public static final int N = ALL.size();

    // =====================================================================================
    //  FOR THE SIM
    // =====================================================================================
    /** Field crops that grow here in calendar year y, best kcal a hectare first. */
    public static List<Crop> fieldCrops(int y) {
        List<Crop> out = new ArrayList<>();
        for (Crop c : ALL) if (c.field() && c.grownIn(y)) out.add(c);
        out.sort((a, b) -> Long.compare(b.kcalHa(), a.kcalHa()));
        return out;
    }

    /** The rotation for year y: the three best staples by kcal a hectare, and the best pulse. */
    static List<Crop> rotationOf(int y) {
        List<Crop> out = new ArrayList<>();
        Crop pulse = null;
        for (Crop c : fieldCrops(y)) {
            if (c.kind == PULSE) { if (pulse == null) pulse = c; }
            else if (out.size() < 3) out.add(c);
        }
        if (pulse != null) out.add(pulse);
        return out;
    }

    /** Average kcal a hectare of the rotation in year y (0 = nothing grows here yet). */
    static long kcalHaOf(int y) {
        List<Crop> r = rotationOf(y);
        if (r.isEmpty()) return 0;
        long s = 0;
        for (Crop c : r) s += c.kcalHa();
        return s / r.size();
    }

    /** The best `n` crops that pass `ok` and grow in year y, by `score`, best first. */
    static List<Crop> best(int y, int n, java.util.function.Predicate<Crop> ok, java.util.function.ToLongFunction<Crop> score) {
        List<Crop> out = new ArrayList<>();
        for (Crop c : ALL) if (ok.test(c) && c.grownIn(y)) out.add(c);
        out.sort((a, b) -> Long.compare(score.applyAsLong(b), score.applyAsLong(a)));
        return out.size() > n ? new ArrayList<>(out.subList(0, n)) : out;
    }

    /** What grows in one year, worked out once (the sim asks many times a day). */
    record Year(int y, List<Crop> rotation, long kcalHa, List<Crop> garden, List<Crop> herbs, List<Crop> orchard,
                List<Crop> fibre, List<Crop> goods) {}
    // one entry per calendar year asked for: worlds running side by side (tests, calibration)
    // are in different years, and a single shared slot made each of them rebuild it every call
    private static final java.util.concurrent.ConcurrentHashMap<Integer, Year> CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile Year cached;
    /** What grows in year y, built once per year and kept (the last one asked is checked first). */
    static Year at(int y) {
        Year c = cached;
        if (c != null && c.y == y) return c;
        c = CACHE.computeIfAbsent(y, k -> new Year(k, List.copyOf(rotationOf(k)), kcalHaOf(k), List.copyOf(gardenOf(k)),
                List.copyOf(herbsOf(k)), List.copyOf(orchardOf(k)), List.copyOf(fibreOf(k)), List.copyOf(goodsOf(k))));
        cached = c;
        return c;
    }
    /** The field rotation in year y. */
    public static List<Crop> rotation(int y) { return at(y).rotation; }
    /** Mean kcal a hectare of year y's rotation (0 = nothing to sow). */
    public static long kcalHa(int y) { return at(y).kcalHa; }
    /** The kitchen garden in year y. */
    public static List<Crop> garden(int y) { return at(y).garden; }
    /** Herbs grown in the garden in year y. */
    public static List<Crop> herbs(int y) { return at(y).herbs; }
    /** Orchard trees in year y. */
    public static List<Crop> orchard(int y) { return at(y).orchard; }
    /** Fibre crops in year y. */
    public static List<Crop> fibre(int y) { return at(y).fibre; }
    /** Trade crops (dyes, drugs) in year y. */
    public static List<Crop> goods(int y) { return at(y).goods; }

    /** Kitchen garden in year y: the six best vegetables and garden roots by kcal a hectare. */
    static List<Crop> gardenOf(int y) { return best(y, 6, c -> (c.kind == VEG || c.kind == ROOT && !c.field()) && c.kcalKg > 0 && c.kgHa > 0, Crop::kcalHa); }
    /** Herbs grown beside them (for flavour and the healer; no kcal counted). */
    static List<Crop> herbsOf(int y) { return best(y, 4, c -> c.kind == SPICE && c.kgHa > 0, c -> c.kgHa); }
    /** Orchard in year y: the three best fruit and nut trees by kcal a hectare. */
    static List<Crop> orchardOf(int y) { return best(y, 3, c -> (c.kind == FRUIT || c.kind == NUT) && c.kcalKg > 0 && c.kgHa > 0, Crop::kcalHa); }
    /** Fibres spun and woven into cloth (willow, bamboo and the like are not). */
    public static final java.util.Set<String> TEXTILE = java.util.Set.of("flax (linen)", "hemp", "nettle (fibre)");
    /** Crops grown to sell: cloth dyes, and drugs and brewing herbs. */
    public static final java.util.Set<String> DYES = java.util.Set.of("woad", "madder", "weld");
    public static final java.util.Set<String> DRUGS = java.util.Set.of("opium poppy (latex)", "cannabis", "hop", "tobacco", "Aztec tobacco");

    /** The fibre crop in year y (best yield of the textile fibres), or none. */
    static List<Crop> fibreOf(int y) { return best(y, 1, c -> TEXTILE.contains(c.name), c -> c.kgHa); }
    /** Trade crops in year y: the best cloth dye, oil seed, and drug or brewing herb that grow here. */
    static List<Crop> goodsOf(int y) {
        List<Crop> out = new ArrayList<>();
        out.addAll(best(y, 1, c -> DYES.contains(c.name), c -> c.kgHa));
        out.addAll(best(y, 1, c -> c.kind == OIL && c.kgHa > 0, c -> c.kgHa));
        out.addAll(best(y, 1, c -> DRUGS.contains(c.name), c -> c.kgHa));
        return out;
    }

    /** Average kcal a hectare of a list (0 if empty). */
    public static long avgKcalHa(List<Crop> cs) {
        long s = 0;
        for (Crop c : cs) s += c.kcalHa();
        return cs.isEmpty() ? 0 : s / cs.size();
    }

    /** Average kg a hectare of a list (0 if empty). */
    public static long avgKgHa(List<Crop> cs) {
        long s = 0;
        for (Crop c : cs) s += c.kgHa;
        return cs.isEmpty() ? 0 : s / cs.size();
    }

    /** "barley, emmer wheat, einkorn wheat and pea". */
    public static String names(List<Crop> cs) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cs.size(); i++)
            sb.append(i == 0 ? "" : i == cs.size() - 1 ? " and " : ", ").append(cs.get(i).name);
        return sb.toString();
    }
}
