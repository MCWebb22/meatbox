package meatbox.tech;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  PROFESSIONS  -  historical trades: when they appear, where they work.
 * =============================================================================
 *  One line per trade:
 *      p(name, tech it needs, last year it was common (0 = still), building key or "", "what they do")
 *  The building key points into Structures. A trade with no building works in
 *  the open, at home, or wherever the work is (hunters, herders, midwives).
 *
 *  In the sim (stage 1) a trade appears when its workplace is built: one
 *  person is taken on there and the workplace's effect applies while they live.
 *  Dates [src~].
 */
public final class Professions {
    private Professions() {}

    /**
     * A trade: name, the tech it needs, the year it stops being common (0 = never), its workplace, what it does.
     */
    public record Profession(String name, String tech, int until, String building, String does) {
        /** First year its tech is known. */
        public int year() { return Techs.get(tech).year; }
    }

    public static final List<Profession> ALL = new ArrayList<>();
    /** Adds a trade to the catalogue. */
    static void p(String name, String tech, int until, String building, String does) {
        ALL.add(new Profession(name, tech, until, building, does));
    }

    static {
        // ---- the oldest work: everyone did it, some did it best ----
        p("gatherer", "oldowan", 0, "", "plants, nuts, roots, shellfish, honey, insects");
        p("hunter", "wood_spear", 0, "", "stalking, ambush and drives of game");
        p("fisher", "fishing", 0, "", "hooks, weirs, nets, spears");
        p("flintknapper", "blades", 1900, "knapping_floor", "blades, points, scrapers; later gunflints (Brandon until the 1900s)");
        p("hide worker", "hide_clothes", 0, "hide_frame", "scraping, smoking and softening hides");
        p("shaman", "ochre", 0, "shrine", "healing, ritual, keeping stories");
        p("midwife", "fire", 0, "", "birth attendant, one of the oldest specialisms");
        p("toolmaker", "hafting", 0, "", "hafting, glue, cord");
        p("tailor", "needle", 0, "", "cutting and sewing fitted clothes");
        p("basket maker", "basketry", 0, "", "baskets, mats, fish traps");
        p("trapper", "cordage", 0, "", "snares and deadfalls for fur");
        p("potter", "pottery", 0, "potters_workshop", "pots, jars, lamps, tiles");
        p("dog handler", "dog", 0, "", "breeding and training hunting and herding dogs");
        // ---- farming villages ----
        p("farmer", "farming", 0, "", "sowing, weeding, reaping, threshing");
        p("herder", "goat_sheep", 0, "", "flocks and herds, moving them to pasture");
        p("shepherd", "goat_sheep", 0, "", "sheep and goats, lambing, shearing");
        p("swineherd", "pig", 1900, "", "pigs in the woods (pannage)");
        p("cowherd", "cattle", 0, "", "cattle, milking");
        p("dairymaid", "dairy", 1950, "", "milking, butter and cheese");
        p("storekeeper", "farming", 0, "granary", "keeping and rationing the grain");
        p("miner", "polished_axe", 0, "flint_mine", "flint, then copper, tin, salt, coal");
        p("weaver", "weaving", 0, "weaving_house", "cloth on the loom");
        p("spinner", "weaving", 1900, "", "thread on the spindle and wheel");
        p("boatbuilder", "canoe", 0, "boat_shed", "dugouts, skin boats, plank boats");
        p("brewer", "fermenting", 0, "brewhouse", "beer, mead, wine");
        p("priest", "temple", 0, "temple_city", "temple rites, calendars, stores");
        p("well digger", "well", 1950, "", "digging and lining wells");
        p("salt maker", "pottery", 1900, "", "boiling brine in clay troughs (briquetage)");
        // ---- copper, bronze, cities ----
        p("smelter", "smelting", 0, "smelter", "ore to metal");
        p("bronzesmith", "bronze", 500, "bronzesmith", "casting tools, weapons, ornaments");
        p("goldsmith", "smelting", 0, "", "jewellery, gilding");
        p("tanner", "tanning", 0, "tannery", "hide to leather");
        p("carpenter", "bronze", 0, "carpenter", "framing, joinery, furniture");
        p("stonemason", "bronze", 0, "masons_yard", "cutting and laying stone");
        p("bricklayer", "fired_brick", 0, "", "brick walls and vaults");
        p("scribe", "writing", 1500, "scribe_school", "accounts, letters, laws, contracts");
        p("physician", "medicine_texts", 0, "physician_house", "diagnosis, drugs, surgery");
        p("barber-surgeon", "medicine_texts", 1745, "", "shaving, bloodletting, tooth pulling, amputations (barbers and surgeons split in London 1745)");
        p("merchant", "coinage", 0, "market", "buying, carrying and selling goods");
        p("innkeeper", "fermenting", 0, "tavern", "drink, food, beds, stabling");
        p("baker", "potters_wheel", 0, "bakery", "bread");
        p("glassmaker", "glass", 0, "glassworks", "beads, vessels, windows");
        p("charioteer", "chariot", -500, "", "driving war chariots");
        p("wheelwright", "chariot", 1950, "wheelwright", "wheels for carts, wagons, chariots");
        p("soldier", "bronze", 0, "", "standing armies from the Sumerian city-states");
        p("sailor", "sail", 0, "", "crewing boats and ships");
        p("musician", "bone_tools", 0, "", "flutes from ~40 kya; lyres, drums");
        p("perfumer", "distilling", 0, "", "scented oils and waters (Tapputi, Mesopotamia ~1,200 BCE)");
        // ---- iron age and antiquity ----
        p("iron smelter", "iron", 1850, "bloomery", "bloomery iron from bog ore");
        p("blacksmith", "iron", 0, "forge", "tools, nails, horseshoes, locks, repairs");
        p("fletcher", "iron", 1700, "fletcher", "arrows: shafts, fletching, heads");
        p("bowyer", "iron", 1700, "fletcher", "bows: yew, elm, ash staves");
        p("cooper", "cooperage", 0, "cooper", "barrels, buckets, tubs");
        p("moneyer", "coinage", 0, "mint", "striking coins");
        p("fuller", "wool", 1900, "fullonica", "cleaning, thickening and dyeing cloth");
        p("dyer", "wool", 0, "fullonica", "dyeing cloth and yarn");
        p("miller", "water_mill", 0, "watermill", "grinding grain");
        p("bath keeper", "hypocaust", 1800, "bathhouse", "furnaces and pools of the public baths");
        p("librarian", "paper", 0, "library", "collecting and copying books");
        p("shipwright", "sail", 0, "shipyard", "building ships");
        p("butcher", "iron", 0, "butcher", "slaughter and meat");
        p("shoemaker", "tanning", 0, "cobbler", "shoes and boots; a cobbler mends them");
        p("ropemaker", "sail", 1950, "ropewalk", "rope and cordage for ships");
        p("teacher", "writing", 0, "school", "reading, writing, sums");
        p("lawyer", "alphabet", 0, "", "advocates and jurists (Roman law)");
        p("architect", "crane", 0, "", "designing buildings (Vitruvius)");
        p("gladiator", "iron", 404, "", "arena fighting");
        p("charcoal burner", "smelting", 1900, "", "wood to charcoal in turf clamps");
        p("potash maker", "soap", 1900, "", "leaching wood ash");
        p("lime burner", "plaster", 1950, "", "lime kilns");
        p("quarryman", "bronze", 0, "quarry", "quarrying stone");
        p("thatcher", "timber_round", 0, "", "reed and straw roofs");
        // ---- middle ages ----
        p("apothecary", "pharmacy", 1900, "apothecary", "preparing and selling medicines");
        p("copyist", "paper", 1500, "scriptorium", "copying books by hand");
        p("armourer", "plate_armour", 1700, "armourer", "mail and plate");
        p("guild master", "university", 1850, "guild_hall", "training apprentices, keeping standards");
        p("chandler", "chimney", 1900, "chandler", "candles and soap");
        p("clockmaker", "clock", 0, "clockmaker", "clocks and watches");
        p("master mason", "clock", 1600, "cathedral", "designing and building great churches");
        p("scholar", "university", 0, "university_hall", "teaching and study");
        p("printer", "printing", 0, "printing_house", "setting type and printing");
        p("gunsmith", "musket", 0, "gunsmith", "firearms");
        p("distiller", "distilling", 0, "distillery", "spirits");
        p("reeve", "heavy_plough", 1500, "tithe_barn", "running a manor's land and barn");
        p("knight", "stirrup", 1500, "", "armoured mounted warrior");
        p("archer", "bow", 1600, "", "bowmen in war");
        p("falconer", "dog", 1700, "", "hunting with hawks");
        p("tinker", "smelting", 1950, "", "travelling mender of pots");
        p("weaver of tapestry", "spinning_wheel", 1700, "", "pictorial wall hangings");
        p("spectacle maker", "spectacles", 0, "", "grinding lenses");
        p("alchemist", "distilling", 1750, "", "transmutation, distillation, early chemistry");
        // ---- early modern and industrial ----
        p("coffee house keeper", "printing", 0, "coffee_house", "coffee, newspapers, talk");
        p("banker", "printing", 0, "bank", "loans, deposits, bills of exchange");
        p("ironmaster", "coke_iron", 1900, "blast_furnace", "running an ironworks");
        p("mill hand", "spinning_jenny", 1980, "textile_mill", "minding spinning and weaving machines");
        p("engineer", "watt_engine", 0, "foundry", "designing and building engines");
        p("druggist", "anaesthesia", 1950, "drugstore", "dispensing and selling medicines and sundries");
        p("photographer", "photography", 0, "photo_studio", "portraits and pictures");
        p("telegraphist", "telegraph", 1970, "telegraph_office", "sending and receiving messages");
        p("station master", "railway", 0, "railway_station", "running a railway station");
        p("gas maker", "gas_light", 1970, "gasworks", "town gas from coal");
        p("surgeon", "germ_theory", 0, "hospital", "surgery under anaesthesia and antisepsis");
        p("nurse", "germ_theory", 0, "hospital", "trained nursing (Nightingale school 1860)");
        p("firefighter", "watt_engine", 0, "fire_station", "fighting fires");
        p("police officer", "railway", 0, "police_station", "keeping order");
        p("waterworks engineer", "sand_filter", 0, "waterworks", "clean piped water");
        p("navvy", "railway", 1930, "", "digging canals and railways by hand");
        p("coal miner", "coal_mining", 0, "colliery", "cutting and hauling coal");
        p("stoker", "watt_engine", 1960, "", "shovelling coal into boilers");
        p("lamplighter", "gas_light", 1950, "", "lighting street lamps");
        p("chimney sweep", "chimney", 1950, "", "sweeping flues");
        p("seamstress", "sewing_machine", 0, "", "sewing clothes by machine");
        p("general storekeeper", "railway", 0, "general_store", "selling everything over the counter");
        // ---- electric, modern, information ----
        p("electrician", "power_grid", 0, "power_station", "wiring and power");
        p("mechanic", "car", 0, "garage", "repairing engines and cars");
        p("telephone operator", "telephone", 1980, "", "connecting calls by hand");
        p("typist", "telephone", 1990, "", "typing letters");
        p("projectionist", "television", 2010, "cinema", "showing films");
        p("supermarket clerk", "supermarket", 0, "supermarket", "stocking shelves and running the checkout");
        p("pharmacist", "penicillin", 0, "pharmacy", "dispensing prescription drugs");
        p("broadcaster", "radio", 0, "radio_station", "radio and television");
        p("factory worker", "car", 0, "factory", "assembly lines");
        p("pilot", "aeroplane", 0, "", "flying aircraft");
        p("scientist", "computer", 0, "laboratory", "experiments and research");
        p("programmer", "computer", 0, "", "writing software");
        p("retail worker", "container_ship", 0, "shopping_mall", "selling in shops");
        p("systems engineer", "internet", 0, "data_centre", "keeping servers running");
        p("phone repairer", "smartphone", 0, "phone_shop", "fixing phones");
        p("warehouse picker", "smartphone", 0, "fulfilment", "picking online orders");
        p("solar technician", "solar_cell", 0, "solar_farm", "installing and keeping solar panels");
        p("cement worker", "portland_cement", 0, "cement_works", "burning and grinding cement");
        p("steelworker", "bessemer", 0, "steelworks", "blowing and rolling steel");
        p("oil worker", "oil_drilling", 0, "oil_field", "drilling, pumping and refining oil");
        p("chemist", "haber", 0, "chemical_works", "fertiliser, medicines, plastics");
        p("reactor operator", "fission", 0, "nuclear_plant", "running a nuclear power station");
        p("chip maker", "ic_chip", 0, "chip_fab", "making integrated circuits");
        p("wind turbine technician", "wind_turbine", 0, "wind_farm", "keeping wind turbines turning");
        p("delivery driver", "car", 0, "", "bringing goods to the door");
    }

    public static final int N = ALL.size();

    /** The profession called name, or null. */
    public static Profession get(String name) {
        for (Profession p : ALL) if (p.name.equals(name)) return p;
        return null;
    }
}
