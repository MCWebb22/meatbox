package meatbox.tech;

/**
 * =============================================================================
 *  ERAS  -  the ages of technology, and how fast the sim moves through each.
 * =============================================================================
 *  Dates follow where things happened FIRST (mostly south-west Asia, then the
 *  Mediterranean, China and Europe), because Techs uses first-known dates.
 *  Real regions entered each era at very different times: Britain's Neolithic
 *  starts ~4000 BCE, 5,000 years after the Levant's.
 *
 *  ESSENTIAL: the techs that must be known before anything of the next age can
 *  be found (knowledge/Ages). Each is one the next age was built on. [guess]
 *
 *  PACE: history-years per sim-year that the old tech clock ran at in each era.
 *  The sim no longer uses it (know-how is found and taught by people, see
 *  meatbox.knowledge); it stays in the catalogue for reference. All [tune].
 */
public final class Eras {
    private Eras() {}

    /**
     * One era: id, name, first and last year, pace (history-years per sim-year for a band of 100), what is new.
     */
    public record Era(int id, String name, int from, int to, int pace, String note) {}

    public static final Era[] ALL = {
        new Era(0,  "Lower Palaeolithic",   -3_300_000, -300_000, 4000, "first stone tools, Homo erectus, fire, hand axes"),
        new Era(1,  "Middle Palaeolithic",    -300_000,  -50_000, 1000, "prepared cores, hafted spears, Neanderthals and early Homo sapiens"),
        new Era(2,  "Upper Palaeolithic",      -50_000,  -12_500,  100, "blades, bone needles, sewn clothes, art, the bow, dogs"),
        new Era(3,  "Epipalaeolithic / Mesolithic", -12_500, -9_600, 50, "microliths, sickles, wild grain, first villages (Natufian)"),
        new Era(4,  "Neolithic",                -9_600,   -5_000,   30, "farming, herding, pottery, mudbrick, wells, weaving"),
        new Era(5,  "Chalcolithic (Copper Age)", -5_000,  -3_300,   15, "copper smelting, the plough, the wheel, the first cities"),
        new Era(6,  "Bronze Age",               -3_300,   -1_200,   15, "tin bronze, writing, chariots, glass, palaces"),
        new Era(7,  "Iron Age",                 -1_200,     -500,    8, "bloomery iron, steel, coins, the alphabet"),
        new Era(8,  "Classical Antiquity",        -500,      500,    8, "concrete, aqueducts, water mills, paper, Roman and Han empires"),
        new Era(9,  "Early Middle Ages",           500,     1000,    4, "heavy plough, horse collar, windmill, gunpowder in China"),
        new Era(10, "High and Late Middle Ages",  1000,     1450,    4, "compass, mechanical clock, spectacles, plate armour, cannon"),
        new Era(11, "Early Modern",               1450,     1760,    2, "printing press, muskets, telescopes, coke iron, the first steam engines"),
        new Era(12, "Industrial Revolution",      1760,     1870,    1, "Watt engine, textile mills, railways, telegraph, vaccination"),
        new Era(13, "Second Industrial Revolution", 1870,   1914,    1, "electricity, steel, telephone, car, aeroplane, chlorinated water"),
        new Era(14, "Early 20th century",         1914,     1945,    1, "tanks, radio, plastics, antibiotics, the supermarket"),
        new Era(15, "Atomic and Space Age",       1945,     1970,    1, "transistor, nuclear power, satellites, the Green Revolution"),
        new Era(16, "Information Age",            1970,     2000,    1, "microprocessor, personal computer, mobile phone, internet"),
        new Era(17, "Contemporary",               2000,     2100,    1, "smartphone, renewables, electric cars, mRNA vaccines"),
    };

    /** The essential techs of each era, by tech key. They must belong to that era (TechCatalogue.check). */
    public static final String[][] ESSENTIAL = {
        {"fire", "acheulean", "wood_spear"},
        {"levallois", "hafting", "hide_clothes"},
        {"cordage", "blades", "needle", "basketry", "grinding"},
        {"sickle"},
        {"storage_pit", "farming", "goat_sheep", "mudbrick", "polished_axe", "weaving"},
        {"smelting", "plough", "wheel", "fired_brick"},
        {"writing", "bronze", "iron_early"},
        {"iron", "alphabet", "steel", "coinage"},
        {"cast_iron", "water_mill", "concrete", "glassblowing", "paper"},
        {"heavy_plough", "pharmacy", "horse_collar", "windmill"},
        {"university", "compass", "coal_mining", "clock", "spectacles", "printing"},
        {"telescope", "microscope", "seed_drill", "coke_iron", "steam_atmos"},
        {"watt_engine", "puddling", "vaccine", "railway", "telegraph", "bessemer", "germ_theory"},
        {"ic_engine", "power_grid", "telephone", "radio", "car", "haber"},
        {"penicillin", "television", "radar", "jet", "fission"},
        {"computer", "transistor", "polio_vaccine", "satellite", "ic_chip", "green_revolution"},
        {"microprocessor", "pc", "mobile_phone", "internet", "li_ion"},
        {"led_light", "smartphone", "mrna"},
    };

    /** The era a calendar year falls in. */
    public static Era of(int year) {
        for (int i = ALL.length - 1; i >= 0; i--) if (year >= ALL[i].from) return ALL[i];
        return ALL[0];
    }
}
