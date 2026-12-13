package meatbox.tech;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  ITEMS  -  tools, weapons, armour, clothing, containers, devices, medicine.
 * =============================================================================
 *  One line per thing:
 *      i(key, name, CATEGORY, tech that makes it possible, "made of", "what it is for")
 *
 *  THE KIT: a few lines also carry .kit(...). Those are the things the sim
 *  actually crafts (Crafting.java): the tribe keeps a stock of each KIT class,
 *  they wear out, and crafters replace them with the best version they know.
 *      .kit(class, effect, "recipe", labour in tenths of a day, life in days)
 *  effect: axes = felling %, vessels = litres carried and stored, diggers and
 *  hunting gear = wild food %, clothes = warmth in hundredths of a degree C.
 *  Recipes use the 7 gathered materials (Materials.SIM): wood, stone, fibre,
 *  hide, bone, clay, ore. Kit numbers are [guess] unless marked.
 */
public final class Items {
    private Items() {}

    public static final int TOOL = 0, WEAPON = 1, ARMOUR = 2, CLOTHING = 3, CONTAINER = 4, DEVICE = 5,
                            MEDICAL = 6, TRANSPORT = 7, NCAT = 8;
    public static final String[] CAT_NAME = {"Tools", "Weapons", "Armour", "Clothing and footwear", "Containers",
                                             "Devices and instruments", "Medicine and hygiene", "Transport"};

    // ---- the kit the sim crafts ------------------------------------------------------
    public static final int K_AXE = 0, K_VESSEL = 1, K_DIGGER = 2, K_HUNT = 3, K_CLOTHES = 4, NKIT = 5;
    public static final String[] KIT_NAME = {"axes", "water vessels", "digging and reaping tools", "hunting gear", "clothes"};
    public static final String[] KIT_EFFECT = {"felling %", "litres each", "wild food %", "wild food %", "warmth (C x100)"};

    public static final class Item {
        public final int id, cat;
        public final String key, name, tech, made, use;
        public int kit = -1, effect, labour, life;
        public final int[] recipe = new int[Materials.NSIM];
        Item(int id, String key, String name, int cat, String tech, String made, String use) {
            this.id = id; this.key = key; this.name = name; this.cat = cat; this.tech = tech; this.made = made; this.use = use;
        }
        /**
         * Makes this item part of the crafted kit: class k, its effect (100 = the class's baseline), recipe as
         * "material count ...", labour in tenths of a day, and how many days it lasts.
         */
        Item kit(int k, int effect, String recipe, int labourTenths, int lifeDays) {
            this.kit = k; this.effect = effect; this.labour = labourTenths; this.life = lifeDays;
            String[] s = recipe.trim().split("\\s+");
            for (int j = 0; j < s.length; j += 2) this.recipe[Materials.simId(s[j])] += Integer.parseInt(s[j + 1]);
            return this;
        }
        /** First year its tech is known. */
        public int year() { return Techs.get(tech).year; }
        private int techId = -1;
        /** Techs.get(tech).id, looked up once (hot: Crafting.best runs for every plan). */
        public int techId() { int t = techId; if (t < 0) techId = t = Techs.get(tech).id; return t; }
    }

    public static final List<Item> ALL = new ArrayList<>();
    /**
     * Adds an item to the catalogue: key, name, category, the tech that makes it possible, what it is made of, its use.
     */
    static Item i(String key, String name, int cat, String tech, String made, String use) {
        Item it = new Item(ALL.size(), key, name, cat, tech, made, use);
        ALL.add(it);
        return it;
    }

    // =================================================================================
    //  THE KIT (crafted in the sim)
    // =================================================================================
    static {
        // axes: felling %  (stone vs steel: experiments find steel axes 3-4x faster, Saraydar & Shimada 1971 [src~])
        i("hand_axe", "Acheulean hand axe", TOOL, "acheulean", "flint or quartzite", "chopping, butchery, digging")
            .kit(K_AXE, 100, "stone 1", 5, 200);
        i("hafted_axe", "Hafted flaked stone axe", TOOL, "hafting", "flint head, wooden haft, sinew or cord, tar", "felling small trees")
            .kit(K_AXE, 125, "stone 1 wood 1 fibre 1", 10, 300);
        i("polished_axe", "Polished stone axe", TOOL, "polished_axe", "ground greenstone, flint or jadeite in an ash haft", "forest clearance, carpentry")
            .kit(K_AXE, 160, "stone 2 wood 1", 40, 1000);
        i("copper_axe", "Copper flat axe", TOOL, "smelting", "cast copper in a wooden haft", "felling; also wealth (Oetzi's axe)")
            .kit(K_AXE, 180, "ore 3 wood 2", 30, 800);
        i("bronze_axe", "Bronze socketed axe", TOOL, "bronze", "tin bronze, ~10% tin", "felling and carpentry")
            .kit(K_AXE, 210, "ore 3 wood 2", 20, 1500);
        i("iron_axe", "Iron axe", TOOL, "iron", "bloomery iron, wooden haft", "felling, hewing beams")
            .kit(K_AXE, 260, "ore 4 wood 2", 20, 2000);
        i("steel_axe", "Steel-bitted felling axe", TOOL, "steel", "iron body with a welded steel edge", "felling")
            .kit(K_AXE, 300, "ore 4 wood 2", 20, 3000);
        i("crosscut", "Two-man crosscut saw", TOOL, "crosscut_saw", "hardened steel blade, wooden handles", "felling and bucking big trees")
            .kit(K_AXE, 380, "ore 5 wood 1", 30, 4000);
        i("chainsaw", "Petrol chainsaw", TOOL, "chainsaw", "steel, aluminium, two-stroke engine", "felling ~10x faster than a crosscut saw")
            .kit(K_AXE, 900, "ore 8", 20, 3000);

        // water vessels: litres carried per trip and kept in camp per vessel
        i("eggshell", "Eggshell or gourd canteen, skin bag", CONTAINER, "water_vessel", "ostrich eggshell, gourd, sewn hide", "carrying water")
            .kit(K_VESSEL, 8, "hide 1", 10, 365);
        i("water_jar", "Pottery water jar", CONTAINER, "pottery", "fired clay", "carrying on the head or hip; storing water")
            .kit(K_VESSEL, 12, "clay 2 wood 1", 20, 700);
        i("bucket", "Coopered wooden bucket", CONTAINER, "cooperage", "oak staves, iron or withy hoops", "with a yoke, two at once")
            .kit(K_VESSEL, 20, "wood 2 ore 1", 20, 1500);
        i("tin_bucket", "Galvanised iron bucket", CONTAINER, "puddling", "zinc-coated sheet iron", "carrying and storing water")
            .kit(K_VESSEL, 25, "ore 2", 10, 5000);
        i("jerrycan", "Plastic jerrycan", CONTAINER, "plastic", "high-density polyethylene", "20 litres; still how water is carried where taps are far")
            .kit(K_VESSEL, 20, "ore 1", 5, 4000);

        // digging and reaping: wild food %
        i("digging_stick", "Fire-hardened digging stick", TOOL, "fire", "hardwood, point charred", "roots, tubers, small burrowing game")
            .kit(K_DIGGER, 100, "wood 1", 2, 200);
        i("antler_pick", "Antler pick and bone digger", TOOL, "bone_tools", "red deer antler", "digging, quarrying chalk and flint")
            .kit(K_DIGGER, 105, "bone 1", 5, 400);
        i("flint_sickle", "Flint-bladed sickle", TOOL, "sickle", "flint blades set in a bone or wooden haft with tar", "reaping wild and farmed cereal")
            .kit(K_DIGGER, 115, "stone 1 wood 1", 10, 400);
        i("stone_hoe", "Stone hoe and quern", TOOL, "farming", "polished stone blade, wooden handle; saddle quern", "tilling, grinding grain")
            .kit(K_DIGGER, 120, "stone 2 wood 1", 15, 800);
        i("bronze_sickle", "Bronze sickle", TOOL, "bronze", "cast bronze", "reaping")
            .kit(K_DIGGER, 130, "ore 2 wood 1", 10, 1500);
        i("iron_scythe", "Iron sickle and scythe", TOOL, "iron", "forged iron, ash snath", "reaping and haymaking")
            .kit(K_DIGGER, 145, "ore 3 wood 1", 15, 2500);
        i("steel_scythe", "Steel scythe and spade", TOOL, "bessemer", "rolled steel", "mowing, digging")
            .kit(K_DIGGER, 160, "ore 3 wood 1", 10, 5000);

        // hunting and fishing: wild food %
        i("spear", "Fire-hardened wooden spear", WEAPON, "wood_spear", "spruce or yew", "thrusting and throwing at game")
            .kit(K_HUNT, 100, "wood 1", 5, 200);
        i("tipped_spear", "Stone-tipped spear", WEAPON, "hafting", "Levallois point, shaft, sinew, tar", "hunting large game")
            .kit(K_HUNT, 104, "wood 1 stone 1 fibre 1", 10, 300);
        i("bow_arrows", "Self bow and stone-tipped arrows", WEAPON, "bow", "elm or yew stave, sinew string, reed or wood shafts", "hunting from a distance")
            .kit(K_HUNT, 112, "wood 2 stone 1 fibre 1", 30, 500);
        i("atlatl_darts", "Spear-thrower and darts", WEAPON, "atlatl", "antler or wood thrower, feathered darts", "faster, longer throws")
            .kit(K_HUNT, 110, "wood 2 bone 1 stone 1", 20, 500);
        i("fish_gear", "Fish hooks, nets and harpoons", TOOL, "fishing", "bone, shell, fibre nets, stone sinkers", "fishing")
            .kit(K_HUNT, 114, "bone 1 fibre 2", 20, 400);
        i("iron_arrows", "Iron-tipped arrows and hunting spear", WEAPON, "iron", "iron heads, ash shafts, goose fletching", "hunting")
            .kit(K_HUNT, 120, "wood 2 ore 1 fibre 1", 20, 800);
        i("hunting_rifle", "Hunting rifle", WEAPON, "rifle", "steel barrel, walnut stock", "hunting")
            .kit(K_HUNT, 130, "ore 3 wood 1", 30, 5000);

        // clothes: warmth in hundredths of a degree C (clo values: fur parka ~3-4 clo, wool suit ~1.5 clo) [src~]
        i("hide_wrap", "Scraped-hide wrap and cloak", CLOTHING, "hide_clothes", "deer or bison hide, fat-dressed", "warmth")
            .kit(K_CLOTHES, 250, "hide 2", 20, 365);
        i("sewn_furs", "Sewn fitted furs and boots", CLOTHING, "needle", "fox, hare and reindeer fur, sinew thread", "close-fitting layers: much warmer")
            .kit(K_CLOTHES, 400, "hide 3 fibre 1 bone 1", 40, 730);
        i("linen_leather", "Linen tunic, leather and fur", CLOTHING, "weaving", "flax linen, tanned hide, fur cloak", "Oetzi wore leggings, coat, cap and grass cape")
            .kit(K_CLOTHES, 420, "fibre 3 hide 2", 50, 900);
        i("wool_clothes", "Woollen tunic, cloak and leg wraps", CLOTHING, "wool", "spun and woven wool", "warm even when wet")
            .kit(K_CLOTHES, 470, "fibre 4 hide 1", 60, 1200);
        i("knit_wool", "Knitted wool layers and leather shoes", CLOTHING, "spinning_wheel", "spun wool, knitted; turnshoes", "layered winter wear")
            .kit(K_CLOTHES, 500, "fibre 4 hide 1", 50, 1500);
        i("mill_cloth", "Mill-woven wool and cotton, boots", CLOTHING, "spinning_jenny", "factory cloth, hobnailed boots", "cheap enough for spare sets")
            .kit(K_CLOTHES, 520, "fibre 3 hide 1", 20, 1800);
        i("synthetics", "Insulated synthetic coat and fleece", CLOTHING, "plastic", "polyester fleece, nylon shell, synthetic fill", "light, warm, quick to dry")
            .kit(K_CLOTHES, 600, "ore 1 fibre 2", 10, 2500);
    }

    // =================================================================================
    //  TOOLS (not crafted in the sim yet)
    // =================================================================================
    static {
        i("hammerstone", "Hammerstone", TOOL, "lomekwi", "river cobble", "knapping, cracking nuts and bones");
        i("chopper", "Oldowan chopper", TOOL, "oldowan", "basalt or quartz cobble", "cutting meat, breaking bone");
        i("scraper", "End scraper", TOOL, "blades", "flint blade", "cleaning hides");
        i("burin", "Burin", TOOL, "blades", "flint", "engraving and grooving antler and bone");
        i("awl", "Bone awl", TOOL, "bone_tools", "splinter of bone", "piercing hide for sewing");
        i("needle", "Eyed bone needle", TOOL, "needle", "bird or hare bone", "sewing fitted clothes");
        i("fire_drill", "Fire drill and bow drill", TOOL, "fire", "wooden spindle, hearth board, tinder", "making fire");
        i("strike_a_light", "Flint and pyrite strike-a-light", TOOL, "fire", "flint, iron pyrite, fungus tinder", "making fire (Oetzi carried one)");
        i("adze", "Stone adze", TOOL, "polished_axe", "polished stone blade set across the haft", "shaping timber, hollowing canoes");
        i("quern", "Saddle quern", TOOL, "grinding", "sandstone slab and rubber", "grinding grain to flour");
        i("rotary_quern_t", "Rotary quern", TOOL, "rotary_quern", "two round stones", "grinding grain faster");
        i("mortar", "Mortar and pestle", TOOL, "grinding", "stone or wood", "pounding grain, herbs, pigment");
        i("spindle", "Drop spindle and whorl", TOOL, "basketry", "stick and clay or stone whorl", "spinning thread");
        i("loom", "Warp-weighted loom", TOOL, "weaving", "wooden frame, clay loom weights", "weaving cloth");
        i("ard", "Ard (scratch plough)", TOOL, "plough", "wooden beam and share, drawn by oxen", "breaking soil");
        i("mouldboard", "Heavy mouldboard plough", TOOL, "heavy_plough", "iron coulter and share, wooden mouldboard, wheels", "turning heavy clay soils");
        i("bronze_chisel", "Bronze chisel and saw", TOOL, "bronze", "bronze", "joinery, stone dressing");
        i("tongs", "Smith's tongs, hammer and anvil", TOOL, "iron", "iron", "forging");
        i("bellows", "Bellows", TOOL, "smelting", "goat skin bag or wooden box, clay nozzle", "furnace air");
        i("crucible", "Crucible", TOOL, "smelting", "refractory clay", "melting metal");
        i("potters_wheel_t", "Potter's wheel", TOOL, "potters_wheel", "stone or wood wheel on a pivot", "throwing pots");
        i("plane", "Woodworking plane", TOOL, "iron", "iron blade in a wooden or iron body", "smoothing boards (Roman)");
        i("auger", "Auger and brace", TOOL, "iron", "iron bit, wooden brace", "boring holes");
        i("lathe", "Pole lathe", TOOL, "iron", "spring pole, treadle, iron chisels", "turning bowls and chair legs");
        i("spade", "Iron-shod wooden spade", TOOL, "iron", "oak blade, iron edge", "digging");
        i("pickaxe", "Iron pickaxe", TOOL, "iron", "iron head", "mining, ditching");
        i("shears", "Spring shears", TOOL, "iron", "one bent steel strip", "shearing sheep, cutting cloth");
        i("plumb_level", "Plumb bob, square and level", TOOL, "bronze", "lead weight, wooden frames", "true walls and floors");
        i("pulley", "Block and tackle", TOOL, "crane", "wooden blocks, rope", "lifting heavy loads");
        i("wheelbarrow", "Wheelbarrow", TOOL, "iron", "wood, iron tyre", "China ~100 CE; Europe ~1200");
        i("hourglass", "Hourglass", DEVICE, "glassblowing", "glass, sand", "timing (records from ~1300)");
        i("spinning_wheel_t", "Spinning wheel", TOOL, "spinning_wheel", "wood, leather drive band", "spinning much faster than a spindle");
        i("printing_press_t", "Printing press", DEVICE, "printing", "wooden screw press, metal type", "printing books");
        i("lathe_metal", "Screw-cutting metal lathe", TOOL, "watt_engine", "cast iron bed", "Maudslay 1800: precise parts");
        i("steam_hammer", "Steam hammer", TOOL, "watt_engine", "iron", "forging big parts (Nasmyth 1839)");
        i("sewing_machine_t", "Sewing machine", DEVICE, "sewing_machine", "cast iron, steel", "machine stitching");
        i("power_drill", "Electric drill", TOOL, "power_grid", "motor, steel bits", "Wilhelm Fein 1895");
        i("jackhammer", "Pneumatic drill", TOOL, "watt_engine", "compressed air", "tunnelling, breaking concrete");
        i("welder", "Arc welder", TOOL, "power_grid", "transformer, electrodes", "joining steel");
        i("cordless_drill", "Cordless drill", TOOL, "li_ion", "motor, battery", "building and repair");
        i("printer_3d", "3D printer", DEVICE, "microprocessor", "plastic filament, stepper motors", "making parts from a file (1984 onwards)");
    }

    // =================================================================================
    //  WEAPONS
    // =================================================================================
    static {
        i("club", "Club", WEAPON, "oldowan", "hardwood or bone", "striking");
        i("throwing_stick", "Throwing stick and boomerang", WEAPON, "wood_spear", "bent hardwood", "birds and small game (Oblazowa Cave ~30 kya)");
        i("sling", "Sling", WEAPON, "cordage", "plaited fibre or leather, stone shot", "hunting, war");
        i("harpoon", "Barbed harpoon", WEAPON, "bone_tools", "antler", "fishing and seal hunting");
        i("bolas", "Bolas", WEAPON, "cordage", "stones on cords", "tangling the legs of running game");
        i("blowpipe", "Blowpipe and darts", WEAPON, "fishing", "cane, poisoned darts", "tropical forest hunting");
        i("flint_dagger", "Flint dagger", WEAPON, "polished_axe", "pressure-flaked flint", "status and fighting");
        i("mace", "Stone mace", WEAPON, "polished_axe", "pear-shaped stone head", "war, the first weapon made only for people");
        i("copper_dagger", "Copper dagger", WEAPON, "smelting", "copper", "fighting");
        i("bronze_sword", "Bronze sword", WEAPON, "bronze", "cast bronze", "the first weapon long enough to need fencing");
        i("khopesh", "Sickle sword (khopesh)", WEAPON, "bronze", "bronze", "Egypt and Canaan");
        i("composite_bow", "Composite bow", WEAPON, "chariot", "horn, wood, sinew, hide glue", "short, powerful, for chariots and horse archers");
        i("chariot_w", "War chariot", WEAPON, "chariot", "wood, leather, bronze fittings, horses", "mobile archery platform");
        i("iron_sword", "Iron sword", WEAPON, "iron", "wrought iron", "fighting");
        i("gladius", "Gladius", WEAPON, "steel", "steel", "Roman short sword");
        i("pilum", "Pilum", WEAPON, "iron", "iron shank, wooden shaft", "heavy Roman javelin");
        i("sarissa", "Pike (sarissa)", WEAPON, "iron", "4-6 m ash shaft, iron head", "Macedonian phalanx");
        i("crossbow_w", "Crossbow", WEAPON, "crossbow", "wood or steel prod, trigger", "easy to learn, armour-piercing");
        i("ballista", "Ballista and catapult", WEAPON, "crane", "timber, sinew torsion springs", "siege");
        i("trebuchet", "Counterweight trebuchet", WEAPON, "crane", "timber, counterweight", "siege (12th c.)");
        i("longbow", "Longbow", WEAPON, "steel", "yew stave", "English and Welsh archers (Agincourt 1415)");
        i("lance", "Couched lance", WEAPON, "stirrup", "ash shaft, steel head", "mounted shock charge");
        i("longsword", "Longsword", WEAPON, "plate_armour", "steel", "two-handed knightly sword");
        i("halberd", "Halberd", WEAPON, "steel", "axe, spike and hook on a pole", "infantry against cavalry");
        i("fire_lance", "Fire lance", WEAPON, "gunpowder", "bamboo tube of gunpowder on a spear", "China ~950");
        i("hand_cannon", "Hand cannon", WEAPON, "cannon", "bronze or iron tube", "first firearms");
        i("bombard", "Bombard", WEAPON, "cannon", "wrought iron hoops or cast bronze", "breaking castle walls");
        i("arquebus", "Matchlock arquebus", WEAPON, "musket", "iron barrel, slow match", "infantry firearm");
        i("rapier", "Rapier", WEAPON, "musket", "slender steel", "civilian duelling sword");
        i("flintlock_musket", "Flintlock musket and bayonet", WEAPON, "flintlock", "smoothbore, plug then socket bayonet", "line infantry");
        i("rifle_w", "Rifled musket", WEAPON, "rifle", "rifled barrel, Minie ball", "accurate to ~300 m");
        i("revolver", "Revolver", WEAPON, "rifle", "steel", "Colt 1836");
        i("breech_rifle", "Breech-loading rifle", WEAPON, "bessemer", "steel, metallic cartridges", "Dreyse 1841; bolt actions 1880s");
        i("maxim", "Machine gun", WEAPON, "machine_gun", "water-cooled, belt-fed", "Maxim 1884");
        i("artillery", "Rifled breech-loading artillery", WEAPON, "bessemer", "steel", "Armstrong, Krupp");
        i("tank_w", "Tank", WEAPON, "tank", "armour plate, tracks, engine", "1916 onwards");
        i("assault_rifle", "Assault rifle", WEAPON, "transistor", "steel, plastic", "StG 44 1944; AK-47 1947");
        i("guided_missile", "Guided missile", WEAPON, "ic_chip", "rocket motor, guidance", "after 1945");
        i("drone", "Armed drone", WEAPON, "gps", "airframe, GPS, camera", "1990s-2020s");
    }

    // =================================================================================
    //  ARMOUR
    // =================================================================================
    static {
        i("hide_shield", "Hide or wicker shield", ARMOUR, "basketry", "rawhide on a wicker frame", "blocking blows and arrows");
        i("leather_armour", "Hardened leather armour", ARMOUR, "tanning", "boiled or layered leather", "light protection");
        i("linen_armour", "Layered linen armour (linothorax)", ARMOUR, "weaving", "glued linen layers", "Greek and Egyptian");
        i("bronze_helmet", "Bronze helmet", ARMOUR, "bronze", "hammered bronze", "Mycenaean boar's tusk and bronze helmets");
        i("scale_armour", "Scale armour", ARMOUR, "bronze", "bronze scales sewn on cloth", "Nuzi ~1,500 BCE");
        i("dendra", "Bronze plate cuirass (Dendra)", ARMOUR, "bronze", "bronze plates", "Mycenaean Greece ~1,400 BCE");
        i("hoplite", "Hoplite panoply", ARMOUR, "iron", "bronze cuirass, greaves, Corinthian helmet, aspis shield", "Greek heavy infantry");
        i("mail", "Mail (chain mail)", ARMOUR, "iron", "riveted iron rings", "Celtic invention ~300 BCE");
        i("lorica", "Lorica segmentata", ARMOUR, "steel", "iron bands on leather straps", "Roman legionary armour");
        i("lamellar", "Lamellar armour", ARMOUR, "iron", "laced iron or leather plates", "steppe and East Asian");
        i("gambeson", "Gambeson", ARMOUR, "weaving", "quilted linen or wool", "padding under mail, or alone");
        i("great_helm", "Great helm", ARMOUR, "steel", "riveted steel plates", "13th c. knights");
        i("brigandine", "Brigandine and coat of plates", ARMOUR, "steel", "steel plates riveted inside cloth", "14th c.");
        i("plate", "Full plate harness", ARMOUR, "plate_armour", "hardened steel", "15th c. Milanese and Gothic");
        i("cuirass", "Pikeman's and cuirassier's armour", ARMOUR, "musket", "steel breastplate and helmet", "until ~1700");
        i("brodie", "Steel helmet", ARMOUR, "bessemer", "manganese steel", "WWI Brodie and Stahlhelm");
        i("flak", "Flak jacket", ARMOUR, "plastic", "nylon and steel plates", "WWII aircrew; Korea");
        i("kevlar", "Kevlar body armour", ARMOUR, "transistor", "aramid fibre", "1970s police vests");
        i("ceramic_plates", "Ceramic armour plates", ARMOUR, "microprocessor", "boron carbide, polyethylene", "rifle protection");
    }

    // =================================================================================
    //  CLOTHING AND FOOTWEAR
    // =================================================================================
    static {
        i("fur_cape", "Fur cape", CLOTHING, "hide_clothes", "fur", "warmth");
        i("moccasins", "Hide moccasins", CLOTHING, "needle", "hide, sinew", "footwear; toe bones show shoes by ~40 kya");
        i("parka", "Hooded fur parka", CLOTHING, "needle", "reindeer or seal, double layer", "Arctic warmth");
        i("bead_ornament", "Shell and tooth bead ornaments", CLOTHING, "ochre", "perforated shells, teeth", "identity and status");
        i("grass_cape", "Plaited grass cape", CLOTHING, "basketry", "grass", "rain and cold (Oetzi)");
        i("sandals", "Woven sandals", CLOTHING, "basketry", "sagebrush bark", "Fort Rock sandals ~8,000 BCE");
        i("linen_tunic", "Linen tunic and kilt", CLOTHING, "weaving", "flax linen", "Egypt");
        i("wool_dress", "Wool peplos and chiton", CLOTHING, "wool", "wool, linen", "Greek dress");
        i("toga", "Toga", CLOTHING, "wool", "~6 m of white wool", "Roman citizen's dress");
        i("trousers", "Trousers", CLOTHING, "wool", "wool", "steppe horse riders; Yanghai trousers ~1,200 BCE");
        i("silk_robe", "Silk robe", CLOTHING, "weaving", "silk", "China; silk from ~3,600 BCE");
        i("tablet_woven", "Tablet-woven bands", CLOTHING, "weaving", "wool, linen", "belts and borders");
        i("turnshoe", "Turnshoe", CLOTHING, "tanning", "leather sewn inside out", "medieval shoe");
        i("felt_hat", "Felt hat and cloak", CLOTHING, "wool", "pressed wool", "rain-shedding");
        i("chainse", "Linen undershirt (chemise)", CLOTHING, "spinning_wheel", "linen", "washable layer");
        i("doublet", "Doublet and hose", CLOTHING, "spinning_wheel", "wool, linen, silk", "14th-17th c.");
        i("buttons", "Button and buttonhole fastening", CLOTHING, "spinning_wheel", "bone, metal", "fitted clothes (13th c.)");
        i("knit_stockings", "Knitted stockings", CLOTHING, "spinning_wheel", "wool or silk", "the stocking frame 1589");
        i("cotton_print", "Printed cotton (calico)", CLOTHING, "spinning_jenny", "cotton", "cheap washable clothes");
        i("macintosh", "Rubberised raincoat", CLOTHING, "puddling", "cotton with rubber", "Charles Macintosh 1824");
        i("jeans", "Riveted denim jeans", CLOTHING, "sewing_machine", "cotton denim, copper rivets", "1873 work trousers");
        i("zip", "Zip fastener", CLOTHING, "bessemer", "steel or brass teeth", "1913-1917");
        i("nylon_stockings", "Nylon stockings", CLOTHING, "plastic", "nylon", "1939");
        i("gore_tex", "Waterproof breathable shell", CLOTHING, "transistor", "PTFE membrane", "1976");
        i("trainers", "Rubber-soled trainers", CLOTHING, "plastic", "vulcanised rubber, canvas, foam", "1917 Keds; modern running shoes 1970s");
    }

    // =================================================================================
    //  CONTAINERS
    // =================================================================================
    static {
        i("skin_bag", "Skin bag", CONTAINER, "water_vessel", "goat or deer hide", "water, milk, grain");
        i("basket", "Coiled and twined basket", CONTAINER, "basketry", "willow, grass, bark", "gathering and storage");
        i("bark_box", "Birch-bark container", CONTAINER, "birch_tar", "birch bark sewn with root", "cooking with hot stones, storage");
        i("cooking_pot", "Pottery cooking pot", CONTAINER, "pottery", "coarse fired clay", "boiling and stewing");
        i("storage_jar", "Storage jar (pithos)", CONTAINER, "potters_wheel", "fired clay", "grain, oil, wine");
        i("amphora", "Amphora", CONTAINER, "potters_wheel", "fired clay", "shipping wine and oil");
        i("bronze_cauldron", "Bronze cauldron", CONTAINER, "bronze", "hammered bronze", "feasting, brewing");
        i("barrel", "Barrel", CONTAINER, "cooperage", "oak staves", "wine, beer, salt fish");
        i("glass_bottle", "Glass bottle", CONTAINER, "glassblowing", "blown glass", "wine, medicine");
        i("chest", "Wooden chest", CONTAINER, "iron", "boards, iron straps", "clothes and valuables");
        i("tin_can", "Tin can", CONTAINER, "canning", "tin-plated iron", "keeping food for years");
        i("glass_jar", "Mason jar", CONTAINER, "canning", "glass, screw lid", "home preserving (1858)");
        i("cardboard", "Corrugated cardboard box", CONTAINER, "bessemer", "paper", "1890s packaging");
        i("plastic_bottle", "PET bottle", CONTAINER, "plastic", "polyethylene terephthalate", "1973");
        i("shipping_container", "Shipping container", CONTAINER, "container_ship", "steel", "ISO standard 1968");
    }

    // =================================================================================
    //  DEVICES AND INSTRUMENTS
    // =================================================================================
    static {
        i("bone_flute", "Bone flute", DEVICE, "bone_tools", "griffon vulture wing bone", "Hohle Fels ~40 kya");
        i("fat_lamp", "Fat lamp", DEVICE, "lamp", "hollowed stone, juniper wick", "light in caves and huts");
        i("oil_lamp", "Pottery oil lamp", DEVICE, "pottery", "clay, olive oil, flax wick", "light");
        i("candle", "Tallow and beeswax candle", DEVICE, "iron", "tallow, beeswax", "light (Roman and Chinese)");
        i("balance", "Balance scale and weights", DEVICE, "writing", "bronze, stone weights", "trade");
        i("sundial", "Sundial and shadow clock", DEVICE, "writing", "stone", "Egypt ~1,500 BCE");
        i("water_clock", "Water clock", DEVICE, "writing", "pottery", "Egypt and Babylon");
        i("abacus", "Abacus", DEVICE, "writing", "wood, beads", "counting");
        i("astrolabe", "Astrolabe", DEVICE, "paper", "brass", "astronomy and navigation");
        i("compass_d", "Magnetic compass", DEVICE, "compass", "lodestone or magnetised needle", "navigation");
        i("clock_d", "Mechanical clock", DEVICE, "clock", "iron gears, weights", "public time");
        i("spectacles_d", "Spectacles", DEVICE, "spectacles", "glass lenses, bone or metal frame", "reading in old age");
        i("telescope_d", "Telescope", DEVICE, "telescope", "glass lenses, tube", "astronomy");
        i("microscope_d", "Microscope", DEVICE, "microscope", "glass lenses, brass", "seeing cells and microbes");
        i("barometer", "Barometer and thermometer", DEVICE, "telescope", "glass tube, mercury", "Torricelli 1643; Fahrenheit 1714");
        i("pendulum_clock", "Pendulum clock", DEVICE, "telescope", "brass, iron", "Huygens 1656: seconds-accurate");
        i("steam_engine_d", "Steam engine", DEVICE, "watt_engine", "cast iron, brass, coal", "pumping and power");
        i("locomotive", "Steam locomotive", TRANSPORT, "railway", "iron, steel, coal", "trains");
        i("telegraph_d", "Telegraph key and sounder", DEVICE, "telegraph", "copper wire, battery", "messages over wires");
        i("camera", "Camera", DEVICE, "photography", "wood, brass, glass", "photographs");
        i("telephone_d", "Telephone", DEVICE, "telephone", "carbon microphone, earpiece", "voice over wires");
        i("light_bulb_d", "Light bulb", DEVICE, "light_bulb", "glass, carbon or tungsten filament", "electric light");
        i("phonograph", "Phonograph", DEVICE, "telephone", "wax cylinder or shellac disc", "recorded sound (1877)");
        i("radio_d", "Radio receiver", DEVICE, "radio", "valves, later transistors", "broadcasts");
        i("fridge", "Electric refrigerator", DEVICE, "electric_fridge", "steel, refrigerant, compressor", "cold food at home");
        i("washing_machine", "Electric washing machine", DEVICE, "power_grid", "steel tub, motor", "1908");
        i("tv", "Television set", DEVICE, "television", "cathode-ray tube", "moving pictures at home");
        i("computer_d", "Computer", DEVICE, "computer", "valves, later chips", "calculation");
        i("pc_d", "Personal computer", DEVICE, "pc", "microprocessor, screen, keyboard", "home and office");
        i("mobile_d", "Mobile phone", DEVICE, "mobile_phone", "radio, battery, chips", "calls anywhere");
        i("smartphone_d", "Smartphone", DEVICE, "smartphone", "touchscreen, GPS, chips, battery", "phone, map, camera, library in a pocket");
        i("solar_panel", "Solar panel", DEVICE, "ic_chip", "silicon cells", "electricity from sunlight");
    }

    // =================================================================================
    //  MEDICINE AND HYGIENE
    // =================================================================================
    static {
        i("splint", "Splint and binding", MEDICAL, "cordage", "wood, bark, cord", "setting broken limbs (healed fractures in Neanderthals)");
        i("trepan", "Trepanning tools", MEDICAL, "polished_axe", "flint or obsidian", "skull surgery: many patients survived");
        i("herbal", "Herbal remedies", MEDICAL, "fire", "yarrow, chamomile, poplar (El Sidron Neanderthal)", "pain, wounds");
        i("honey_dressing", "Honey and grease wound dressing", MEDICAL, "medicine_texts", "honey, lint", "Edwin Smith papyrus");
        i("surgical_kit", "Bronze surgical instruments", MEDICAL, "medicine_texts", "bronze scalpels, forceps, specula", "Roman doctor's kit (Pompeii)");
        i("soap_bar", "Soap", MEDICAL, "soap", "fat, lye", "washing");
        i("toothbrush", "Bristle toothbrush", MEDICAL, "iron", "boar bristle, bone handle", "China 1498; earlier chew sticks");
        i("theriac", "Theriac and compound drugs", MEDICAL, "pharmacy", "dozens of herbs, opium, honey", "medieval cure-all");
        i("quinine", "Cinchona bark (quinine)", MEDICAL, "musket", "Peruvian bark", "malaria (Europe 1630s)");
        i("lancet", "Variolation lancet", MEDICAL, "variolation", "steel", "smallpox inoculation");
        i("stethoscope", "Stethoscope", MEDICAL, "vaccine", "wood tube, later rubber", "Laennec 1816");
        i("ether_mask", "Ether inhaler", MEDICAL, "anaesthesia", "glass, sponge", "surgery without pain");
        i("syringe", "Hypodermic syringe", MEDICAL, "anaesthesia", "glass, steel needle", "1853");
        i("carbolic", "Carbolic spray", MEDICAL, "germ_theory", "phenol", "Lister's antisepsis");
        i("aspirin_d", "Aspirin tablets", MEDICAL, "aspirin", "acetylsalicylic acid", "pain and fever");
        i("xray_d", "X-ray machine", MEDICAL, "xray", "tube, photographic plate", "seeing bones");
        i("insulin_d", "Insulin injections", MEDICAL, "insulin", "insulin", "type 1 diabetes no longer fatal");
        i("penicillin_d", "Penicillin", MEDICAL, "penicillin", "mould extract", "bacterial infections");
        i("iron_lung", "Iron lung", MEDICAL, "power_grid", "steel cylinder, pump", "polio breathing support (1928)");
        i("pill_d", "Contraceptive pill", MEDICAL, "pill", "synthetic hormones", "birth control");
        i("mri_d", "MRI scanner", MEDICAL, "mri", "superconducting magnet", "soft tissue imaging");
        i("mrna_d", "mRNA vaccine", MEDICAL, "mrna", "lipid nanoparticles", "fast new vaccines");
    }

    // =================================================================================
    //  TRANSPORT
    // =================================================================================
    static {
        i("sledge", "Sledge and travois", TRANSPORT, "cordage", "wood, hide", "dragging loads");
        i("dugout", "Dugout canoe", TRANSPORT, "canoe", "one hollowed log", "rivers and coasts");
        i("skin_boat", "Skin boat (currach, umiak)", TRANSPORT, "needle", "hide on a wooden frame", "sea crossings");
        i("pack_donkey", "Pack donkey", TRANSPORT, "donkey", "donkey, panniers", "~70 kg loads");
        i("ox_cart", "Ox cart", TRANSPORT, "wheel", "solid wooden wheels, oxen", "farm loads");
        i("sailboat", "Sail boat", TRANSPORT, "sail", "reed or planks, linen or papyrus sail", "Nile and Gulf trade");
        i("chariot_t", "Chariot", TRANSPORT, "chariot", "spoked wheels, horses", "speed");
        i("galley", "Galley", TRANSPORT, "iron", "planks, oars, sail", "Mediterranean war and trade");
        i("saddle", "Saddle and stirrups", TRANSPORT, "stirrup", "wooden tree, leather, iron stirrups", "riding");
        i("longship", "Clinker-built longship", TRANSPORT, "iron", "oak planks, iron rivets, wool sail", "Viking voyages");
        i("cog", "Cog and carrack", TRANSPORT, "compass", "oak, sternpost rudder", "bulk trade by sea");
        i("coach", "Sprung coach", TRANSPORT, "steel", "leaf or C-springs", "road travel");
        i("bicycle", "Safety bicycle", TRANSPORT, "bessemer", "steel tube, chain drive, pneumatic tyres", "1885");
        i("steamship", "Steamship", TRANSPORT, "watt_engine", "iron hull, paddles then screw", "ocean crossings on schedule");
        i("car_t", "Motor car", TRANSPORT, "car", "steel, engine, rubber tyres", "personal transport");
        i("tractor", "Tractor", TRANSPORT, "car", "steel, diesel engine", "farm power (Fordson 1917)");
        i("lorry", "Lorry", TRANSPORT, "car", "steel, diesel", "road freight");
        i("aeroplane_t", "Aeroplane", TRANSPORT, "aeroplane", "aluminium, engines", "air travel");
        i("jetliner", "Jet airliner", TRANSPORT, "jet", "aluminium, jet engines", "Comet 1952; Boeing 707 1958");
        i("ev_t", "Electric car", TRANSPORT, "ev", "lithium-ion battery, motors", "quiet, no exhaust");
    }

    public static final int N = ALL.size();
}
