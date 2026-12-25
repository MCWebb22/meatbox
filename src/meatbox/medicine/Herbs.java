package meatbox.medicine;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  HERBS  -  the plants (and a few other things) people treat the sick with.
 * =============================================================================
 *  Each remedy has a TRUE effect for each use, 0..100 (% of the harm or the
 *  symptom it takes away at a full dose), from pharmacology and trials where
 *  they exist [src~], else [guess]. Nobody in the sim can read this table:
 *  people only have BELIEFS (w.herbBelief), learned by trying remedies on the
 *  sick and watching what happens, and passed on with copying errors (Healers).
 *  So a band's medicine is a mix of real drugs, harmless placebos and poisons,
 *  much as real folk medicine was.
 *
 *  Uses (U_*) are the complaints a healer can tell apart:
 *    pain, fever, wound (open or infected skin), bowel (diarrhoea), cough,
 *    sleep (anxiety, sleeplessness), mood (melancholy), heart (dropsy),
 *    worms, birth (bleeding after childbirth), skin (itch, mites), scurvy.
 *
 *  tox: harm per dose, 0..100 (organ damage; a chance of a fatal overdose that
 *       grows with tox squared). abort: brings on miscarriage in pregnancy.
 *  Where and when: habitat (tile kind), months it can be gathered, and the
 *  calendar year it is around (cultivated plants arrive with farming).
 */
public final class Herbs {
    private Herbs() {}

    public static final int U_PAIN = 0, U_FEVER = 1, U_WOUND = 2, U_BOWEL = 3, U_COUGH = 4, U_SLEEP = 5, U_MOOD = 6,
        U_HEART = 7, U_WORMS = 8, U_BIRTH = 9, U_SKIN = 10, U_SCURVY = 11, NUSE = 12;
    public static final String[] USE_NAME = {"pain", "fever", "wounds", "the flux", "coughs", "sleeplessness", "melancholy",
        "dropsy", "worms", "bleeding after birth", "itch", "scurvy"};
    /** How plainly a use's effect shows in the patient (pain relief is felt at once; mood barely shows) [guess]. */
    static final double[] CLARITY = {1.0, 0.6, 0.5, 0.5, 0.4, 0.8, 0.3, 0.6, 0.9, 0.7, 0.6, 0.7};

    public static final int FOREST = 0, MEADOW = 1, WET = 2, FARM = 3, CAMP = 4;
    public static final String[] HABITAT = {"woods", "meadows", "wet ground", "fields and waste ground", "made in camp"};
    public static final int ORG_NONE = -1, ORG_LIVER = 0, ORG_KIDNEY = 1, ORG_HEART = 2, ORG_BRAIN = 3, ORG_GUT = 4;

    public static final class Herb {
        public final String name, latin, note;
        public final int habitat, fromMonth, toMonth, fromYear, tox, organ;
        public final boolean abort;
        public final int[] effect = new int[NUSE];
        public int id;
        Herb(String name, String latin, int habitat, int fromMonth, int toMonth, int fromYear, int tox, int organ, boolean abort, String note) {
            this.name = name; this.latin = latin; this.habitat = habitat; this.fromMonth = fromMonth; this.toMonth = toMonth;
            this.fromYear = fromYear; this.tox = tox; this.organ = organ; this.abort = abort; this.note = note;
        }
        /** What it really does for one use, % (the truth, which people only learn by trying). */
        Herb does(int use, int pct) { effect[use] = pct; return this; }
        /** Can it be picked in this month (0 = January)? The season may run over the new year. */
        public boolean inSeason(int month) { return fromMonth <= toMonth ? month >= fromMonth && month <= toMonth : month >= fromMonth || month <= toMonth; }
        /** The use it works best for. */
        public int best() { int b = 0; for (int u = 1; u < NUSE; u++) if (effect[u] > effect[b]) b = u; return b; }
    }

    public static final List<Herb> ALL = new ArrayList<>();
    static final int ALWAYS = Integer.MIN_VALUE;
    /**
     * Adds a remedy plant to the catalogue (name, Latin name, habitat, months it can be picked, first year it is
     * known, toxicity, the organ it harms, whether it can cause abortion, and a note).
     */
    static Herb h(String name, String latin, int habitat, int from, int to, int year, int tox, int organ, boolean abort, String note) {
        Herb x = new Herb(name, latin, habitat, from, to, year, tox, organ, abort, note);
        x.id = ALL.size();
        ALL.add(x);
        return x;
    }

    static {
        // months 0 = January .. 11 = December
        h("willow bark", "Salix alba", WET, 0, 11, ALWAYS, 5, ORG_GUT, false, "[src~] salicin; modest relief of pain and fever (Vlachojannis 2009)")
            .does(U_PAIN, 30).does(U_FEVER, 25);
        h("meadowsweet", "Filipendula ulmaria", WET, 5, 7, ALWAYS, 2, ORG_GUT, false, "[src~] salicylates, weaker than willow")
            .does(U_PAIN, 15).does(U_FEVER, 15).does(U_BOWEL, 5);
        h("opium poppy", "Papaver somniferum", FARM, 6, 8, -5500, 35, ORG_BRAIN, false, "[src] morphine; cultivated in Neolithic Europe by ~5500 BCE (La Marmotta)")
            .does(U_PAIN, 80).does(U_COUGH, 40).does(U_BOWEL, 40).does(U_SLEEP, 50);
        h("yarrow", "Achillea millefolium", MEADOW, 5, 8, ALWAYS, 1, ORG_NONE, false, "[src~] stops bleeding; in Neanderthal tooth tartar at El Sidron")
            .does(U_WOUND, 25).does(U_FEVER, 5);
        h("honey", "from wild bees", FOREST, 5, 8, ALWAYS, 0, ORG_NONE, false, "[src] Cochrane: heals burns and wounds faster; eases children's cough")
            .does(U_WOUND, 40).does(U_COUGH, 20);
        h("ramsons", "Allium ursinum", FOREST, 2, 4, ALWAYS, 0, ORG_NONE, false, "[src~] wild garlic: weakly antibacterial")
            .does(U_WOUND, 10).does(U_COUGH, 5).does(U_BOWEL, 5).does(U_SCURVY, 20);
        h("plantain", "Plantago major", MEADOW, 3, 9, ALWAYS, 0, ORG_NONE, false, "[src~] leaves on wounds; mild")
            .does(U_WOUND, 10).does(U_COUGH, 5);
        h("comfrey", "Symphytum officinale", WET, 3, 8, ALWAYS, 15, ORG_LIVER, false, "[src] allantoin helps wounds; its alkaloids scar the liver when eaten")
            .does(U_WOUND, 15).does(U_PAIN, 10);
        h("foxglove", "Digitalis purpurea", FOREST, 5, 7, ALWAYS, 60, ORG_HEART, false, "[src] Withering 1785: digitalis for dropsy; the dose that helps is near the dose that kills")
            .does(U_HEART, 60);
        h("valerian", "Valeriana officinalis", WET, 8, 9, ALWAYS, 1, ORG_NONE, false, "[src~] weak evidence for sleep")
            .does(U_SLEEP, 15);
        h("St John's wort", "Hypericum perforatum", MEADOW, 5, 7, ALWAYS, 2, ORG_NONE, false, "[src] Cochrane (Linde 2008): helps mild to moderate depression")
            .does(U_MOOD, 25);
        h("wild thyme", "Thymus serpyllum", MEADOW, 5, 7, ALWAYS, 0, ORG_NONE, false, "[src~] thymol: eases coughs, mild antiseptic")
            .does(U_COUGH, 15).does(U_WOUND, 10);
        h("chamomile", "Matricaria chamomilla", MEADOW, 5, 7, ALWAYS, 0, ORG_NONE, false, "[src~] mild; mostly comfort")
            .does(U_SLEEP, 5).does(U_BOWEL, 5);
        h("water mint", "Mentha aquatica", WET, 5, 8, ALWAYS, 0, ORG_NONE, false, "[src~] menthol: settles the gut a little")
            .does(U_BOWEL, 5).does(U_PAIN, 5);
        h("wormwood", "Artemisia absinthium", MEADOW, 6, 8, ALWAYS, 15, ORG_BRAIN, false, "[src~] expels some worms; thujone causes fits")
            .does(U_WORMS, 20);
        h("male fern", "Dryopteris filix-mas", FOREST, 0, 11, ALWAYS, 25, ORG_BRAIN, false, "[src] the standard tapeworm cure into the 20th century; can blind or kill")
            .does(U_WORMS, 50);
        h("tansy", "Tanacetum vulgare", MEADOW, 6, 8, ALWAYS, 25, ORG_LIVER, true, "[src~] expels worms; brings on miscarriage; poisonous")
            .does(U_WORMS, 20);
        h("pennyroyal", "Mentha pulegium", WET, 6, 8, ALWAYS, 40, ORG_LIVER, true, "[src] taken to end pregnancies; pulegone destroys the liver")
            .does(U_BOWEL, 0);
        h("henbane", "Hyoscyamus niger", FARM, 5, 7, ALWAYS, 50, ORG_BRAIN, false, "[src] scopolamine: dulls pain, brings sleep, then delirium and death")
            .does(U_PAIN, 30).does(U_SLEEP, 30).does(U_COUGH, 10);
        h("deadly nightshade", "Atropa belladonna", FOREST, 6, 8, ALWAYS, 70, ORG_BRAIN, false, "[src] atropine: eases cramps; a few berries kill a child")
            .does(U_BOWEL, 15).does(U_PAIN, 10);
        h("monkshood", "Aconitum napellus", WET, 6, 8, ALWAYS, 90, ORG_HEART, false, "[src] aconitine: numbs, then stops the heart")
            .does(U_PAIN, 20);
        h("hemlock", "Conium maculatum", WET, 5, 7, ALWAYS, 90, ORG_BRAIN, false, "[src] coniine: paralysis (Socrates)")
            .does(U_PAIN, 10);
        h("ergot", "Claviceps purpurea on grasses", MEADOW, 7, 8, ALWAYS, 40, ORG_HEART, true, "[src] ergometrine stops bleeding after birth; ergotism burns limbs")
            .does(U_BIRTH, 60);
        h("shepherd's purse", "Capsella bursa-pastoris", FARM, 2, 9, ALWAYS, 1, ORG_NONE, false, "[guess] old haemostatic for women; weak")
            .does(U_BIRTH, 10);
        h("birch polypore", "Fomitopsis betulina", FOREST, 0, 11, ALWAYS, 2, ORG_NONE, false, "[src~] Otzi carried it; antibacterial")
            .does(U_WOUND, 10).does(U_WORMS, 10);
        h("sphagnum moss", "Sphagnum", WET, 0, 11, ALWAYS, 0, ORG_NONE, false, "[src~] absorbent, acid dressing (used in World War I)")
            .does(U_WOUND, 20);
        h("rosehips", "Rosa canina", MEADOW, 8, 10, ALWAYS, 0, ORG_NONE, false, "[src] rich in vitamin C")
            .does(U_SCURVY, 70);
        h("pine needle tea", "Pinus sylvestris", FOREST, 0, 11, ALWAYS, 2, ORG_NONE, false, "[src] Cartier's men cured of scurvy by annedda, 1536")
            .does(U_SCURVY, 50).does(U_COUGH, 5);
        h("elder", "Sambucus nigra", FOREST, 5, 8, ALWAYS, 10, ORG_GUT, false, "[src~] weak trials for flu symptoms; raw parts are poisonous")
            .does(U_FEVER, 5).does(U_COUGH, 10);
        h("mistletoe", "Viscum album", FOREST, 0, 11, ALWAYS, 20, ORG_HEART, false, "[guess] revered, no proven use; poisonous")
            .does(U_HEART, 0);
        h("salted gruel", "salt and grain water", CAMP, 0, 11, ALWAYS, 0, ORG_NONE, false, "[src] oral rehydration: cuts deaths from the flux by most of the way (WHO)")
            .does(U_BOWEL, 70);
        h("stavesacre", "Delphinium staphisagria", MEADOW, 6, 8, ALWAYS, 40, ORG_HEART, false, "[src~] kills lice and itch mites; poisonous")
            .does(U_SKIN, 40);
    }

    public static final int N = 32;
    public static final int NKNOW = N * NUSE;
    static { if (ALL.size() != N) throw new IllegalStateException("Herbs: N must be " + ALL.size()); }

    /** The remedy with this id. */
    public static Herb get(int id) { return ALL.get(id); }
    /** Index of (herb, use) in a person's per-remedy belief arrays. */
    public static int know(int herb, int use) { return herb * NUSE + use; }
}
