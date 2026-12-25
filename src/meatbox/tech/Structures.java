package meatbox.tech;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * =============================================================================
 *  STRUCTURES  -  houses, stores, wells and profession buildings.
 * =============================================================================
 *  One line per kind of building:
 *      s(key, name, KIND, tech, length, width, height in metres,
 *        "recipe", labour in person-days, life in years, "what it is")
 *  then .home(people, warmth) for a dwelling, or .work(profession, effect, %, min pop)
 *  for a workplace. .until(year) = nobody builds new ones after that year.
 *
 *  Sizes are typical excavated or surviving examples (round buildings give the
 *  diameter twice). Text form: Units.size  ->  "10 x 10 x 5 m (33 x 33 x 16 ft)".
 *
 *  WARMTH: how many degrees (x100) warmer than outdoors the house keeps people
 *  before the fire, at full repair. Clothes add their own (Items K_CLOTHES).
 *  The old v0.2 rule was "+8 C for hut and clothes"; a hide tent (4 C) plus
 *  sewn furs (4 C) gives the same. All warmth, labour and life numbers [guess],
 *  scaled from experimental archaeology where it exists (Butser, Lejre, Ohalo).
 *
 *  minPop is for a farming tribe with hand tools. Better farming frees hands
 *  for trades, so the sim asks for fewer people (Settlement.minPop).
 *
 *  RECIPES are in the 7 gathered materials (Materials.SIM), in loads.
 */
public final class Structures {
    private Structures() {}

    public static final int HOME = 0, WORK = 1, STORE = 2, WATER = 3, CIVIC = 4, NKIND = 5;
    public static final String[] KIND_NAME = {"Dwellings", "Workplaces", "Storage", "Water supply", "Public buildings"};

    // ---- what a staffed workplace does in the sim (+pct to that number) --------------
    public static final int W_NONE = 0, W_CHOP = 1, W_FORAGE = 2, W_BUILD = 3, W_CRAFT = 4, W_WATER = 5,
                            W_SPOIL = 6, W_WARM = 7, W_PACE = 8, W_PIPED = 9,
                            W_CARE = 10, W_CLEAN = 11, W_CHEER = 12, W_TRADE = 13, W_SAFE = 14, W_PLANT = 15, NW = 16;
    public static final String[] W_NAME = {"-", "felling", "wild food", "building speed", "craft speed",
        "water carried", "store keeping", "warmth of clothes", "research speed", "piped water to every house",
        "of the sick get a doctor", "less dirt in the water", "stress eased", "trade loads", "fewer burns and assaults",
        "makes goods (industry/Goods)"};

    public static final class Structure {
        public final int id, kind;
        public final String key, name, tech, what;
        public final double l, w, h;
        public final int[] recipe = new int[Materials.NSIM];
        public final int labour, life;
        public int people, warmth, until = Integer.MAX_VALUE;
        public String prof = "";
        public int effect = W_NONE, pct, minPop;
        Structure(int id, String key, String name, int kind, String tech, double l, double w, double h,
                  String recipe, int labour, int life, String what) {
            this.id = id; this.key = key; this.name = name; this.kind = kind; this.tech = tech;
            this.l = l; this.w = w; this.h = h; this.labour = labour; this.life = life; this.what = what;
            String[] s = recipe.trim().split("\\s+");
            for (int j = 0; j + 1 < s.length; j += 2) this.recipe[Materials.simId(s[j])] += Integer.parseInt(s[j + 1]);
        }
        /** A dwelling for `people`, keeping warmth (hundredths C) above outdoors. */
        Structure home(int people, int warmth) { this.people = people; this.warmth = warmth; return this; }
        /**
         * A workplace for one person of trade prof: effect (W_ index) of pct %, built once the band has minPop people.
         */
        Structure work(String prof, int effect, int pct, int minPop) {
            this.prof = prof; this.effect = effect; this.pct = pct; this.minPop = minPop; this.people = 1; return this;
        }
        /** No longer built after this year. */
        Structure until(int year) { this.until = year; return this; }
        /** Its size in metres and feet ("4 x 3 x 2.5 m (...)"). */
        public String size() { return Units.size(l, w, h); }
        private int techId = -1;
        /** Techs.get(tech).id, looked up once (hot: Settlement.available). */
        public int techId() { int t = techId; if (t < 0) techId = t = Techs.get(tech).id; return t; }
        /** First year its tech is known. */
        public int year() { return Techs.get(tech).year; }
        /** "Hide tent, 4 x 4 x 3 m (13 x 13 x 10 ft)" */
        public String label() { return name + ", " + size(); }
    }

    public static final List<Structure> ALL = new ArrayList<>();
    public static final Map<String, Structure> BY_KEY = new HashMap<>();
    static Structure s(String key, String name, int kind, String tech, double l, double w, double h,
                       String recipe, int labour, int life, String what) {
        Structure st = new Structure(ALL.size(), key, name, kind, tech, l, w, h, recipe, labour, life, what);
        if (BY_KEY.put(key, st) != null) throw new IllegalStateException("structure twice: " + key);
        ALL.add(st);
        return st;
    }
    /** The structure with this key; fails loudly on a typo. */
    public static Structure get(String key) {
        Structure st = BY_KEY.get(key);
        if (st == null) throw new IllegalArgumentException("no structure " + key);
        return st;
    }

    // =================================================================================
    //  DWELLINGS, from the first windbreak to the passive house
    // =================================================================================
    static {
        s("windbreak", "Brush windbreak", HOME, "fire", 3, 1, 1.5, "wood 1 fibre 1", 1, 1,
          "a crescent of branches and hide on the windward side of a hearth").home(4, 150).until(-300_000);
        s("branch_hut", "Oval branch hut", HOME, "branch_hut", 8, 4, 2.5, "wood 4 fibre 2 stone 2", 8, 2,
          "saplings bent over a ring of stones, hearth inside (Terra Amata)").home(10, 300).until(-40_000);
        s("hide_tent", "Hide tent", HOME, "tent", 4, 4, 3, "wood 2 hide 6 bone 1", 4, 3,
          "conical frame of poles under sewn hides, central hearth, smoke hole").home(6, 400).until(-3_000);
        s("bone_hut", "Mammoth-bone hut", HOME, "bone_hut", 5, 5, 2.5, "bone 30 hide 8 wood 2", 30, 20,
          "jaws and long bones stacked in a dome, roofed with hide and turf (Mezhyrich)").home(8, 550).until(-12_000);
        s("brush_hut", "Brush hut", HOME, "brush_hut", 4, 3, 2, "wood 2 fibre 4", 3, 2,
          "branches and grass over a shallow scoop, grass bedding (Ohalo II)").home(6, 300).until(-8_000);
        s("round_hut", "Timber round house", HOME, "timber_round", 6, 6, 3, "wood 8 fibre 6", 40, 10,
          "ring of posts with a reed or turf roof, sunken floor (Howick, Star Carr)").home(8, 500).until(-4_000);
        s("pit_house", "Semi-sunken pit house", HOME, "storage_pit", 6, 5, 2.5, "wood 6 fibre 4 clay 4", 50, 12,
          "floor dug 1 m down for warmth, timber and thatch roof to the ground (Natufian, Jomon)").home(7, 600).until(1000);
        s("mudbrick_house", "Mudbrick house", HOME, "mudbrick", 5, 4, 3, "clay 20 wood 3 fibre 2", 60, 30,
          "rectangular rooms, flat roof of beams and mud, entry by ladder (Catalhoeyuek)").home(6, 500).until(1900);
        s("longhouse", "Neolithic longhouse", HOME, "longhouse", 30, 7, 5, "wood 40 fibre 20 clay 15", 400, 25,
          "five rows of oak posts, wattle and daub walls, thatch; family and animals (LBK)").home(25, 550).until(-2_000);
        s("roundhouse", "Wattle-and-daub roundhouse", HOME, "wattle_daub", 10, 10, 6, "wood 20 fibre 15 clay 12", 150, 30,
          "post ring, woven hazel walls daubed with clay, conical thatch (Butser, Little Woodbury)").home(12, 600).until(100);
        s("courtyard_house", "Mudbrick courtyard house", HOME, "fired_brick", 12, 10, 4, "clay 50 wood 6 stone 4", 200, 60,
          "rooms round an open courtyard, baked-brick drains (Ur, Mohenjo-daro)").home(10, 600).until(1950);
        s("domus", "Stone and brick town house (domus)", HOME, "concrete", 20, 15, 6, "stone 60 clay 40 wood 15 ore 2", 600, 100,
          "atrium with rain pool, tiled roof, painted plaster, sometimes a hypocaust").home(15, 650).until(600);
        s("insula", "Apartment block (insula)", HOME, "concrete", 15, 15, 15, "stone 120 clay 80 wood 40 ore 4", 1500, 60,
          "five storeys of rented rooms over shops; fires and collapses were common").home(60, 600).until(600);
        s("norse_longhouse", "Timber and turf longhouse", HOME, "iron", 25, 6, 5, "wood 30 fibre 10 stone 10", 300, 40,
          "curved walls of timber and turf, central long hearth, byre at one end").home(20, 650).until(1300);
        s("cruck_house", "Cruck-framed peasant house", HOME, "heavy_plough", 12, 5, 5, "wood 20 fibre 15 clay 10", 120, 50,
          "pairs of curved oak blades carry the roof; wattle and daub, thatch, open hearth").home(8, 600).until(1700);
        s("timber_frame", "Timber-framed town house", HOME, "chimney", 8, 6, 9, "wood 40 clay 20 stone 10 ore 2", 300, 200,
          "three jettied storeys, oak frame filled with wattle and daub, brick chimney").home(10, 650).until(1800);
        s("stone_cottage", "Stone cottage with chimney", HOME, "chimney", 10, 6, 5, "stone 60 wood 10 fibre 10", 250, 200,
          "rubble walls 60 cm thick, slate or thatch roof, fireplace at the gable").home(7, 700).until(1950);
        s("brick_terrace", "Brick terrace house", HOME, "coke_iron", 6, 10, 10, "clay 70 wood 15 stone 10 ore 3", 400, 150,
          "Georgian row house: three storeys, sash windows, coal fireplaces").home(9, 750).until(1950);
        s("back_to_back", "Back-to-back worker's house", HOME, "spinning_jenny", 4.5, 4.5, 6, "clay 30 wood 6 ore 1", 120, 80,
          "one room up and one down, shared privy and pump in the court").home(7, 700).until(1910);
        s("victorian_terrace", "Terrace house with piped water", HOME, "sand_filter", 5, 12, 9, "clay 70 wood 15 stone 8 ore 6", 400, 150,
          "two-up two-down with a scullery, cold tap, later a WC and gas light").home(7, 800).until(1960);
        s("balloon_frame", "Balloon-frame farmhouse", HOME, "railway", 10, 8, 8, "wood 40 ore 4 stone 4", 200, 80,
          "light sawn studs and cheap machine nails: built in weeks (Chicago 1830s)").home(8, 750).until(1950);
        s("bungalow", "Kit bungalow", HOME, "power_grid", 9, 12, 5, "wood 35 clay 10 ore 8", 250, 80,
          "mail-order kit house with electric light and bathroom (1908-1940)").home(6, 850).until(1950);
        s("tract_house", "Suburban tract house", HOME, "transistor", 9, 7.6, 4.5, "wood 30 clay 15 ore 10 stone 8", 220, 70,
          "mass-built on a concrete slab, central heating, fridge (Levittown 1947)").home(5, 1100).until(2000);
        s("panel_flats", "Prefabricated panel apartment block", HOME, "reinforced", 60, 12, 15, "stone 300 ore 80 clay 40", 3000, 60,
          "five storeys of precast concrete panels, district heating (Khrushchyovka 1950s)").home(150, 1000).until(1990);
        s("modern_house", "Insulated modern house", HOME, "microprocessor", 12, 10, 7, "wood 25 clay 30 stone 20 ore 15", 300, 100,
          "cavity walls with insulation, double glazing, gas or heat-pump heating").home(5, 1400);
        s("tower", "High-rise apartment tower", HOME, "computer", 30, 30, 100, "stone 2000 ore 600 clay 200", 20000, 80,
          "thirty storeys of reinforced concrete, lifts, curtain-wall glazing").home(600, 1300);
        s("passive_house", "Passive house", HOME, "passive_house", 11, 9, 7, "wood 30 stone 20 ore 15 fibre 10", 350, 100,
          "30 cm insulation, triple glazing, heat-recovery ventilation: needs almost no heating").home(5, 1800);
    }

    // =================================================================================
    //  STORAGE AND WATER
    // =================================================================================
    static {
        s("cache_pit", "Lined storage pit", STORE, "storage_pit", 1.5, 1.5, 1.5, "stone 2 fibre 2", 5, 10,
          "pit lined with stone and clay, sealed lid: grain keeps for months").work("", W_SPOIL, 10, 30);
        s("granary", "Raised granary", STORE, "farming", 3, 3, 3, "wood 8 stone 4 clay 6", 60, 30,
          "floor on stone sleepers to keep out damp and mice (Dhra')").work("storekeeper", W_SPOIL, 30, 80);
        s("tithe_barn", "Tithe barn", STORE, "heavy_plough", 40, 12, 12, "wood 120 stone 200 fibre 40", 2000, 300,
          "aisled stone barn for a manor's grain").work("reeve", W_SPOIL, 40, 400).until(1850);
        s("well", "Dug well", WATER, "well", 1.5, 1.5, 8, "stone 6 wood 2", 40, 50,
          "shaft dug to the water table, lined with stone; bucket and rope");
        s("cistern", "Plastered cistern", WATER, "plaster", 4, 4, 3, "stone 20 clay 10", 120, 100,
          "rain from the roofs, lime plaster to seal it").work("", W_WATER, 20, 100);
        s("waterworks", "Waterworks with sand filters", WATER, "sand_filter", 40, 30, 8, "stone 300 ore 120 clay 80", 6000, 100,
          "slow sand filter beds, steam pumps, cast-iron mains to every house").work("waterworks engineer", W_PIPED, 100, 1000);
    }

    // =================================================================================
    //  WORKPLACES  (one per profession; built when the tech is known and the
    //  population is big enough to feed a specialist)
    // =================================================================================
    static {
        // ---- stone age ----
        s("knapping_floor", "Knapping floor", WORK, "blades", 4, 4, 0, "stone 4", 2, 5,
          "a sheltered spot with anvil stones and heaps of debitage").work("flintknapper", W_CHOP, 10, 40).until(-1_000);
        s("hide_frame", "Hide-working area with racks", WORK, "hide_clothes", 5, 4, 2, "wood 4 bone 2", 4, 5,
          "stretching frames, scrapers, a smoke tent for curing").work("hide worker", W_WARM, 10, 40).until(1900);
        s("shrine", "Shrine and ritual enclosure", CIVIC, "temple", 20, 20, 5, "stone 80 wood 10", 1500, 500,
          "carved T-shaped pillars in a stone ring (Goebekli Tepe)").work("shaman", W_PACE, 10, 100).until(500);
        s("kiln_pit", "Pottery firing pit", WORK, "pottery", 3, 3, 1, "clay 4 stone 4 wood 4", 6, 10,
          "pots stacked in a pit under fuel and turf, fired to ~700 C").work("potter", W_WATER, 15, 60).until(-1_000);
        s("weaving_house", "Weaving house with loom", WORK, "weaving", 6, 5, 3, "wood 8 fibre 6 clay 4", 40, 25,
          "warp-weighted loom against the wall, clay loom weights").work("weaver", W_WARM, 15, 80);
        s("flint_mine", "Flint mine", WORK, "polished_axe", 10, 10, 0, "wood 4 bone 4", 300, 100,
          "shafts 10 m deep with galleries, worked with antler picks (Grimes Graves, Spiennes)").work("miner", W_CHOP, 15, 120).until(-1_000);
        s("boat_shed", "Boat shed", WORK, "canoe", 12, 4, 3, "wood 10 fibre 4", 30, 20,
          "where dugouts and later plank boats are built").work("boatbuilder", W_FORAGE, 5, 80);
        s("brewhouse", "Brewhouse", WORK, "fermenting", 8, 6, 4, "clay 20 wood 8", 80, 40,
          "mash vats and fermenting jars (Hierakonpolis brewery ~3,400 BCE)").work("brewer", W_CLEAN, 5, 120);
        // ---- copper and bronze ----
        s("smelter", "Copper smelting furnace", WORK, "smelting", 6, 6, 3, "clay 15 stone 10 wood 6", 60, 15,
          "bowl furnaces blown with bellows and blowpipes; slag heaps").work("smelter", W_CHOP, 15, 150).until(1700);
        s("tannery", "Tannery", WORK, "tanning", 15, 10, 3, "wood 10 clay 10 stone 8", 100, 40,
          "liming, bating and bark pits; downstream and downwind of everyone").work("tanner", W_WARM, 15, 150);
        s("bronzesmith", "Bronzesmith's workshop", WORK, "bronze", 8, 6, 4, "clay 20 stone 10 wood 10 ore 2", 120, 40,
          "crucibles, stone and clay moulds, a charcoal hearth").work("bronzesmith", W_CRAFT, 20, 200);
        s("potters_workshop", "Potter's workshop with wheel and kiln", WORK, "potters_wheel", 10, 8, 4, "clay 30 stone 10 wood 10", 120, 40,
          "kick wheel, drying racks, updraught kiln reaching ~1000 C").work("potter", W_WATER, 25, 150).until(1900);
        s("bakery", "Bakery with domed oven", WORK, "potters_wheel", 8, 6, 4, "clay 30 stone 10 wood 6", 80, 40,
          "querns, troughs and a clay oven (Egyptian and Mesopotamian bakeries)").work("baker", W_SPOIL, 10, 200);
        s("carpenter", "Carpenter's workshop", WORK, "bronze", 10, 6, 4, "wood 20 stone 6", 80, 40,
          "saws, adzes, bow drills; beds, chests, boats and roofs").work("carpenter", W_BUILD, 20, 150);
        s("masons_yard", "Stonemason's yard", WORK, "bronze", 15, 15, 0, "stone 20 wood 4", 40, 100,
          "blocks dressed with chisels, set out with cord and square").work("stonemason", W_BUILD, 15, 250);
        s("scribe_school", "Tablet house (scribal school)", CIVIC, "writing", 12, 10, 4, "clay 50 wood 8", 200, 80,
          "benches, clay tablets, bins of wet clay (Sumerian edubba)").work("scribe", W_PACE, 20, 300).until(500);
        s("temple_city", "Temple on a platform", CIVIC, "fired_brick", 40, 30, 15, "clay 400 stone 50 wood 40", 8000, 1000,
          "stepped brick terraces (ziggurat of Ur), stores and workshops round it").work("priest", W_PACE, 10, 600).until(400);
        s("market", "Market place", CIVIC, "coinage", 30, 30, 0, "stone 30 wood 10", 200, 200,
          "paved open square with stalls (agora, forum)").work("merchant", W_FORAGE, 10, 300);
        s("tavern", "Tavern and inn", WORK, "fermenting", 12, 8, 6, "clay 30 wood 20 stone 10", 200, 80,
          "beer house (regulated in Hammurabi's laws), later inns with stabling").work("innkeeper", W_CHEER, 10, 300);
        s("physician_house", "Physician's house", WORK, "medicine_texts", 10, 8, 4, "clay 30 wood 10 stone 6", 150, 80,
          "consulting room, store of herbs and salves, surgical kit").work("physician", W_CARE, 30, 300);
        s("glassworks", "Glassworks", WORK, "glass", 12, 10, 5, "clay 40 stone 30 wood 10", 200, 40,
          "melting furnace, annealing chamber, blowpipes after 50 BCE").work("glassmaker", W_BUILD, 5, 400);
        s("wheelwright", "Wheelwright's shop", WORK, "chariot", 12, 8, 4, "wood 20 stone 6 ore 2", 100, 50,
          "steam-bent felloes, spokes, iron tyres shrunk on hot").work("wheelwright", W_BUILD, 10, 300).until(1950);
        // ---- iron and classical ----
        s("bloomery", "Bloomery furnace", WORK, "iron", 3, 3, 2, "clay 12 stone 8", 30, 5,
          "clay shaft furnace, charcoal and bog ore, a spongy bloom at the bottom").work("iron smelter", W_CHOP, 20, 200).until(1750);
        s("forge", "Blacksmith's forge", WORK, "iron", 8, 6, 4, "stone 30 wood 15 clay 10 ore 4", 150, 80,
          "hearth with bellows, anvil, quench tub; tools, nails, horseshoes, locks").work("blacksmith", W_CRAFT, 30, 200);
        s("fletcher", "Fletcher's and bowyer's workshop", WORK, "iron", 6, 5, 4, "wood 15 stone 6", 80, 60,
          "seasoning racks for staves and shafts, feather bins, glue pot; arrows by the sheaf").work("fletcher", W_FORAGE, 10, 250).until(1700);
        s("cooper", "Cooper's shop", WORK, "cooperage", 8, 6, 4, "wood 20 stone 4", 80, 60,
          "riven oak staves, fire to bend them, iron hoops").work("cooper", W_WATER, 20, 250);
        s("mint", "Mint", CIVIC, "coinage", 10, 8, 5, "stone 40 wood 10 ore 6", 200, 100,
          "hammer-struck coins from engraved dies").work("moneyer", W_TRADE, 20, 500);
        s("fullonica", "Fuller's and dyer's works", WORK, "wool", 12, 10, 4, "stone 30 clay 20 wood 6", 150, 60,
          "treading vats of urine and fuller's earth, dye vats, drying yard").work("fuller", W_WARM, 15, 400).until(1850);
        s("watermill", "Water mill", WORK, "water_mill", 10, 8, 6, "stone 40 wood 30 ore 4", 400, 100,
          "undershot or overshot wheel turning millstones").work("miller", W_SPOIL, 15, 300).until(1900);
        s("bathhouse", "Public baths", CIVIC, "hypocaust", 40, 30, 10, "stone 200 clay 150 ore 10", 5000, 200,
          "cold, warm and hot rooms over a hypocaust, fed by an aqueduct").work("bath keeper", W_CLEAN, 20, 1000);
        s("library", "Library", CIVIC, "paper", 30, 20, 10, "stone 150 wood 40", 3000, 300,
          "shelves of scrolls and later codices (Alexandria, Ashurbanipal's Nineveh)").work("librarian", W_PACE, 25, 800);
        s("shipyard", "Shipyard", WORK, "sail", 60, 20, 10, "wood 80 stone 20 ore 10", 1500, 100,
          "slipways, sawpits, rope and sail lofts").work("shipwright", W_FORAGE, 10, 600);
        s("butcher", "Butcher's shop and slaughter yard", WORK, "iron", 8, 6, 4, "stone 20 wood 10", 80, 60,
          "killing floor, hanging rails, salting tubs").work("butcher", W_SPOIL, 10, 300);
        s("cobbler", "Shoemaker's shop", WORK, "tanning", 6, 5, 4, "wood 10 clay 10", 60, 60,
          "lasts, awls, waxed thread; shoes and boots to measure").work("shoemaker", W_WARM, 10, 300);
        s("ropewalk", "Ropewalk", WORK, "sail", 300, 5, 3, "wood 40 stone 10", 400, 100,
          "a covered lane hundreds of metres long for laying rope").work("ropemaker", W_TRADE, 10, 800).until(1950);
        // ---- medieval ----
        s("apothecary", "Apothecary", WORK, "pharmacy", 8, 6, 5, "stone 30 wood 15 clay 10", 150, 100,
          "jars of simples and compounds, mortars, a still; sells medicines on a physician's word").work("apothecary", W_CARE, 15, 300).until(1900);
        s("hospital_med", "Hospital (bimaristan)", CIVIC, "pharmacy", 40, 30, 8, "stone 250 wood 60 clay 80", 6000, 300,
          "wards by illness, pharmacy, teaching (Baghdad 805, Cairo, Damascus)").work("physician", W_CARE, 25, 1000);
        s("scriptorium", "Monastery and scriptorium", CIVIC, "paper", 30, 20, 10, "stone 200 wood 40", 4000, 400,
          "cloister, church, writing room where books are copied by hand").work("copyist", W_PACE, 15, 600).until(1550);
        s("windmill", "Post windmill", WORK, "windmill", 6, 6, 12, "wood 40 stone 10 ore 4", 300, 80,
          "the whole mill body turns on a post to face the wind").work("miller", W_SPOIL, 20, 400).until(1900);
        s("armourer", "Armourer's workshop", WORK, "plate_armour", 10, 8, 5, "stone 30 wood 15 ore 10", 200, 80,
          "forge, polishing wheels, shaped stakes for raising plate").work("armourer", W_CRAFT, 10, 800).until(1700);
        s("guild_hall", "Guild hall", CIVIC, "university", 25, 12, 10, "stone 150 wood 60 ore 4", 3000, 300,
          "where a craft's masters met, set prices and examined apprentices").work("guild master", W_CRAFT, 10, 1000);
        s("chandler", "Chandlery", WORK, "chimney", 8, 6, 4, "stone 20 wood 10", 80, 60,
          "tallow rendering vats, dipping frames; candles, soap, lamp oil").work("chandler", W_CRAFT, 5, 500).until(1900);
        s("clockmaker", "Clockmaker's shop", WORK, "clock", 6, 5, 4, "stone 20 wood 10 ore 4", 100, 80,
          "files, lathes, gear-cutting tools").work("clockmaker", W_CRAFT, 5, 1000);
        s("cathedral", "Cathedral", CIVIC, "clock", 120, 40, 40, "stone 5000 wood 500 ore 50", 200000, 1000,
          "stone vaults, flying buttresses, stained glass; a century to build").work("master mason", W_BUILD, 10, 2000).until(1700);
        s("university_hall", "University college", CIVIC, "university", 40, 30, 12, "stone 300 wood 80", 8000, 400,
          "hall, chapel, library and rooms round a quadrangle").work("scholar", W_PACE, 40, 1200);
        s("printing_house", "Printing house", WORK, "printing", 12, 8, 6, "stone 40 wood 30 ore 10", 300, 100,
          "presses, type cases, a foundry for casting type").work("printer", W_PACE, 40, 600);
        s("gunsmith", "Gunsmith's workshop", WORK, "musket", 8, 6, 4, "stone 30 wood 10 ore 10", 150, 80,
          "barrel forge, boring bench, lock filing").work("gunsmith", W_FORAGE, 5, 800);
        s("distillery", "Distillery", WORK, "distilling", 12, 8, 6, "stone 40 ore 10 wood 10", 200, 80,
          "copper pot stills, mash tuns, casks").work("distiller", W_CARE, 5, 800);
        // ---- early modern and industrial ----
        s("coffee_house", "Coffee house", WORK, "printing", 10, 8, 5, "stone 30 wood 20", 150, 100,
          "Istanbul 1550s, London 1652: newspapers, insurance, science talk").work("coffee house keeper", W_PACE, 10, 1000);
        s("bank", "Bank", CIVIC, "printing", 15, 12, 10, "stone 120 wood 30 ore 10", 2000, 200,
          "counting house with ledgers and a strong room (Monte dei Paschi 1472)").work("banker", W_TRADE, 30, 1500);
        s("blast_furnace", "Coke blast furnace and ironworks", WORK, "coke_iron", 30, 20, 15, "stone 300 clay 200 ore 50", 5000, 60,
          "stone stack, water-powered bellows, casting floor (Coalbrookdale)").work("ironmaster", W_CRAFT, 30, 1200);
        s("textile_mill", "Cotton mill", WORK, "spinning_jenny", 40, 10, 15, "stone 400 wood 100 ore 40", 8000, 150,
          "five storeys of water frames driven by one wheel (Cromford 1771)").work("mill hand", W_WARM, 20, 1200);
        s("foundry", "Iron foundry and engine works", WORK, "watt_engine", 30, 20, 10, "clay 300 stone 100 ore 80", 4000, 80,
          "cupola furnace, sand moulds, boring mills for cylinders").work("engineer", W_BUILD, 30, 1500);
        s("drugstore", "Chemist and druggist", WORK, "anaesthesia", 8, 6, 5, "clay 40 wood 15 ore 4", 150, 100,
          "dispensing counter, patent medicines, soda fountain later (US drugstores, Boots 1849)").work("druggist", W_CARE, 15, 1000).until(1950);
        s("general_store", "General store", WORK, "railway", 12, 8, 5, "wood 40 clay 10 ore 4", 150, 80,
          "flour, nails, cloth and post: everything by the counter").work("storekeeper", W_SPOIL, 10, 600);
        s("photo_studio", "Photographer's studio", WORK, "photography", 8, 6, 5, "clay 30 wood 15 ore 6", 150, 80,
          "glass roof for light, posing chair, darkroom").work("photographer", W_CHEER, 5, 1500);
        s("telegraph_office", "Telegraph office", CIVIC, "telegraph", 8, 6, 4, "clay 30 wood 10 ore 10", 150, 80,
          "keys and sounders on a counter; messages at the speed of light").work("telegraphist", W_PACE, 10, 1000).until(1970);
        s("railway_station", "Railway station", CIVIC, "railway", 60, 15, 10, "clay 400 stone 200 ore 150", 8000, 150,
          "platforms, booking hall, goods yard").work("station master", W_FORAGE, 10, 1500);
        s("gasworks", "Gasworks", WORK, "gas_light", 50, 40, 20, "clay 300 stone 200 ore 200", 8000, 80,
          "coal retorts, purifiers and gasholders; street lamps").work("gas maker", W_CRAFT, 10, 2000).until(1970);
        s("hospital", "General hospital", CIVIC, "germ_theory", 60, 20, 15, "clay 800 stone 200 ore 60", 15000, 150,
          "pavilion wards with cross-ventilation (Nightingale), operating theatre").work("surgeon", W_CARE, 45, 1500);
        s("fire_station", "Fire station", CIVIC, "watt_engine", 15, 10, 8, "clay 150 stone 40 ore 20", 1500, 100,
          "engine house and drill tower (Edinburgh 1824)").work("firefighter", W_SAFE, 30, 1500);
        s("police_station", "Police station", CIVIC, "railway", 15, 10, 8, "clay 150 stone 40 ore 10", 1500, 100,
          "front desk and cells (Metropolitan Police 1829)").work("police officer", W_SAFE, 30, 1500);
        s("school", "School", CIVIC, "printing", 20, 10, 6, "clay 150 wood 30 stone 20", 1500, 100,
          "classrooms and a yard; compulsory in Prussia 1763, England 1880").work("teacher", W_PACE, 20, 800);
        // ---- electric and modern ----
        s("power_station", "Power station", WORK, "power_grid", 60, 40, 30, "clay 500 stone 500 ore 500", 20000, 60,
          "coal boilers and steam dynamos (Pearl Street 1882), later turbines").work("electrician", W_BUILD, 20, 2000);
        s("garage", "Motor garage and petrol station", WORK, "car", 15, 10, 5, "clay 100 ore 30 stone 20", 800, 60,
          "pumps, inspection pit, spare tyres").work("mechanic", W_TRADE, 15, 2000);
        s("cinema", "Cinema", CIVIC, "television", 30, 20, 12, "clay 300 stone 100 ore 60", 4000, 80,
          "projection booth and hundreds of seats (nickelodeons 1905, picture palaces 1920s)").work("projectionist", W_CHEER, 15, 3000);
        s("supermarket", "Supermarket", WORK, "supermarket", 60, 40, 7, "stone 600 ore 300 clay 100", 10000, 50,
          "self-service aisles, refrigerated cases, checkouts, a car park").work("supermarket clerk", W_SPOIL, 40, 2000);
        s("pharmacy", "Pharmacy", WORK, "penicillin", 15, 10, 4, "clay 80 ore 20 stone 20", 600, 60,
          "dispensary for prescription antibiotics, vaccines and pills").work("pharmacist", W_CARE, 30, 2000);
        s("radio_station", "Radio station", CIVIC, "radio", 15, 10, 6, "clay 80 ore 60 stone 20", 1000, 60,
          "studios, transmitter, a mast 100 m tall").work("broadcaster", W_PACE, 10, 3000);
        s("factory", "Assembly-line factory", WORK, "car", 200, 100, 15, "stone 2000 ore 1500 clay 500", 40000, 60,
          "moving assembly line (Highland Park 1913)").work("factory worker", W_CRAFT, 40, 3000);
        s("laboratory", "Research laboratory", CIVIC, "computer", 40, 30, 12, "stone 400 ore 200 clay 100", 8000, 60,
          "benches, fume hoods, instruments, a computer room").work("scientist", W_PACE, 50, 2500);
        s("shopping_mall", "Shopping mall", CIVIC, "container_ship", 200, 150, 15, "stone 6000 ore 2000 clay 500", 80000, 50,
          "enclosed air-conditioned arcade of shops (Southdale 1956)").work("retail worker", W_TRADE, 20, 4000);
        s("data_centre", "Data centre", WORK, "internet", 100, 60, 10, "stone 2000 ore 3000", 40000, 25,
          "racks of servers, chillers, backup generators").work("systems engineer", W_PACE, 30, 4000);
        s("phone_shop", "Phone and electronics shop", WORK, "smartphone", 15, 10, 4, "stone 80 ore 40", 400, 40,
          "phones, chargers, repairs").work("phone repairer", W_CHEER, 5, 3000);
        s("fulfilment", "Fulfilment centre", WORK, "smartphone", 300, 150, 15, "stone 8000 ore 5000", 100000, 40,
          "robots and pickers sending online orders to the door").work("warehouse picker", W_SPOIL, 20, 4000);
        s("solar_farm", "Solar farm", WORK, "solar_cell", 200, 150, 3, "ore 400 stone 150", 4000, 30,
          "rows of photovoltaic panels on steel frames").work("solar technician", W_PLANT, 0, 2000);
    }

    // =================================================================================
    //  MINES, WORKS AND POWER PLANTS: what they make a day is in industry/Plants
    // =================================================================================
    static {
        s("quarry", "Stone quarry", WORK, "bronze", 60, 40, 0, "wood 10", 60, 100,
          "a face worked with wedges, later with black powder and steam drills").work("quarryman", W_PLANT, 0, 250);
        s("iron_mine", "Iron mine", WORK, "iron", 40, 30, 0, "wood 30 stone 5", 200, 80,
          "pits and adits on the ore, timbered, drained by a level (Lake District, Siegerland)").work("miner", W_PLANT, 0, 250);
        s("aqueduct", "Aqueduct", WATER, "aqueduct", 5000, 2, 10, "stone 300 clay 100", 3000, 300,
          "a covered channel on a steady slope from a spring to the town fountains").work("", W_WATER, 60, 300);
        s("colliery", "Colliery", WORK, "coal_mining", 50, 50, 20, "wood 60 stone 40 clay 20", 600, 60,
          "bell pits, then shafts with winding gear, pit props and a pump").work("coal miner", W_PLANT, 0, 300);
        s("cement_works", "Cement works", WORK, "portland_cement", 60, 30, 20, "clay 150 stone 80 ore 40", 1500, 60,
          "kilns burning limestone and clay at 1450 C, ball mills to grind the clinker").work("cement worker", W_PLANT, 0, 1200);
        s("steelworks", "Steelworks", WORK, "bessemer", 150, 60, 25, "clay 300 stone 150 ore 200", 5000, 60,
          "Bessemer converters, later open hearths, and a rolling mill").work("steelworker", W_PLANT, 0, 1500);
        s("oil_field", "Oil field and refinery", WORK, "oil_drilling", 200, 100, 25, "wood 60 ore 150 clay 60", 2500, 40,
          "derricks, pumping jacks, storage tanks and a still").work("oil worker", W_PLANT, 0, 1500);
        s("hydro_plant", "Hydroelectric dam", WORK, "hydro_power", 80, 15, 20, "stone 500 clay 150 ore 200", 9000, 120,
          "a dam across the river, penstocks, turbines and dynamos").work("electrician", W_PLANT, 0, 1500);
        s("chemical_works", "Chemical works", WORK, "haber", 120, 80, 20, "clay 200 stone 150 ore 250", 6000, 50,
          "high-pressure ammonia converters; fertiliser, then medicines and plastics").work("chemist", W_PLANT, 0, 2000);
        s("nuclear_plant", "Nuclear power station", WORK, "fission", 150, 100, 50, "stone 2500 ore 1200", 30000, 50,
          "reactor under a containment dome, turbines, cooling (Calder Hall 1956)").work("reactor operator", W_PLANT, 0, 4000);
        s("chip_fab", "Chip factory", WORK, "ic_chip", 120, 80, 15, "stone 600 ore 500 clay 100", 12000, 40,
          "clean rooms where circuits are printed on silicon wafers").work("chip maker", W_PLANT, 0, 3000);
        s("wind_farm", "Wind farm", WORK, "wind_turbine", 1000, 300, 80, "ore 300 stone 200", 3500, 25,
          "steel towers with three-bladed rotors").work("wind turbine technician", W_PLANT, 0, 2000);
    }

    public static final int N = ALL.size();
}
