package meatbox.industry;

/**
 * =============================================================================
 *  GOODS  -  what mines, works and power stations make.
 * =============================================================================
 *  The seven gathered materials (tech/Materials) are counted in loads a person
 *  can carry. These come out of the ground or a furnace by the tonne, so they
 *  are counted in kg (World.ind[good]). Electricity cannot be stored: its
 *  amount is the number of people the power stations serve today.
 *
 *  DAILY_G: what a town whose techs run on the good uses, in grams per person
 *  a day (Techs.runsOn). Real use grew a hundredfold over the industrial age;
 *  these are for its first decades, scaled to what one staffed plant can feed.
 *  All [tune].
 */
public final class Goods {
    private Goods() {}

    public static final int COAL = 0, IRON = 1, STEEL = 2, CEMENT = 3, FUEL = 4, CHEM = 5, CHIPS = 6, POWER = 7, N = 8;
    public static final String[] NAME = {"coal", "iron", "steel", "cement", "oil fuel", "chemicals", "chips", "electricity"};

    /** Grams a person a day once something the town knows runs on the good (0 = only used in making things). */
    public static final int[] DAILY_G = {500, 0, 100, 0, 1000, 500, 2, 0};

    /** The most kept in store, kg a person: a plant with a full yard stops. [guess] */
    public static final int[] STORE_KG = {150, 30, 30, 30, 90, 45, 1, 0};

    /** kg in one load of a gathered material. [guess] */
    public static final int LOAD_KG = 100;
}
