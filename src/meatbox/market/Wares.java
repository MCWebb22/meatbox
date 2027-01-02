package meatbox.market;

import meatbox.tech.Structures;
import meatbox.tech.Techs;

/**
 * =============================================================================
 *  WARES  -  what households buy: one line per thing.
 * =============================================================================
 *  w(name, tech that makes it possible, last year it is wanted (0 = still),
 *    price in tenths of a labourer's day, years it lasts, how many a household
 *    of 5 wants, class, workplaces that make it)
 *
 *  A ware is made in town if one of its workplaces stands here with someone at
 *  work in it, and brought by merchants otherwise. Prices are before 1800, or of the
 *  first years of a later thing; machines make them cheaper from then on (Market.cheaper). All prices, lives and numbers wanted
 *  are [guess] unless marked, in proportion to the work that goes into the thing.
 *
 *  Classes: NEED (bought first), COMFORT, LUXURY (bought last, and shown off).
 */
public final class Wares {
    private Wares() {}

    public static final int NEED = 0, COMFORT = 1, LUXURY = 2;

    /** One kind of thing: see the list above. makers = Structures ids. */
    public record Ware(int id, String name, int tech, int until, int price10, int life, int want5, int cls, int[] makers) {
        /** The year its tech is from. */
        public int year() { return Techs.ALL.get(tech).year; }
    }

    private static final java.util.List<Ware> LIST = new java.util.ArrayList<>();

    /** Adds one ware. */
    private static int w(String name, String tech, int until, int price10, int life, int want5, int cls, String... makers) {
        int[] m = new int[makers.length];
        for (int i = 0; i < m.length; i++) m[i] = Structures.get(makers[i]).id;
        LIST.add(new Ware(LIST.size(), name, Techs.get(tech).id, until, price10, life, want5, cls, m));
        return LIST.size() - 1;
    }

    public static final int SALT = w("salt", "pottery", 0, 10, 1, 1, NEED);
    public static final int POTS = w("pots and dishes", "pottery", 0, 3, 3, 8, NEED, "potters_workshop", "factory");
    public static final int BLANKET = w("woollen blankets", "wool", 0, 60, 12, 5, NEED, "fullonica", "textile_mill");
    public static final int SHOES = w("shoes", "tanning", 0, 15, 2, 5, NEED, "cobbler", "factory");
    public static final int SOAP = w("soap", "soap", 0, 8, 1, 2, NEED, "chandler", "chemical_works");
    public static final int LAMP = w("lamps and candles", "pottery", 1920, 5, 1, 2, NEED, "chandler", "potters_workshop");
    public static final int KNIFE = w("iron pots and knives", "iron", 0, 40, 20, 2, NEED, "forge", "foundry", "factory");
    public static final int BED = w("beds, tables and chests", "bronze", 0, 100, 40, 3, COMFORT, "carpenter", "factory");
    public static final int WINE = w("wine and beer", "fermenting", 0, 5, 1, 5, COMFORT);
    public static final int GLASS = w("glassware", "glassblowing", 0, 15, 6, 3, COMFORT, "glassworks");
    public static final int BOOK = w("books", "printing", 0, 20, 40, 5, COMFORT, "printing_house");
    public static final int SPICE = w("spices, tea and sugar", "sail", 0, 25, 1, 1, LUXURY);
    public static final int JEWEL = w("jewellery", "smelting", 0, 200, 80, 1, LUXURY, "bronzesmith");
    public static final int CLOCK = w("a clock", "clock", 0, 300, 50, 1, LUXURY, "clockmaker", "factory");
    public static final int STOVE = w("an iron stove", "puddling", 0, 250, 30, 1, COMFORT, "foundry", "factory");
    public static final int BICYCLE = w("bicycles", "bessemer", 0, 300, 15, 2, COMFORT, "factory");
    public static final int RADIO = w("a radio", "radio", 0, 250, 12, 1, COMFORT, "factory");
    public static final int FRIDGE = w("a refrigerator", "electric_fridge", 0, 600, 18, 1, COMFORT, "factory");
    public static final int TV = w("a television", "television", 0, 600, 12, 1, COMFORT, "factory");
    public static final int CAR = w("a car", "car", 0, 4000, 14, 1, COMFORT, "factory");

    public static final Ware[] ALL = LIST.toArray(new Ware[0]);
    public static final int N = 20;            // = ALL.length (World sizes its arrays by it; checked by MarketTest)
}
