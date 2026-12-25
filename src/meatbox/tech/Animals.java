package meatbox.tech;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  ANIMALS  -  wild and domestic species of a cool temperate land.
 * =============================================================================
 *  One line per species:
 *      a(name, plural, latin, GROUP, adult kg,
 *        head per km2 in forest, in open land, in water (rivers and lakes),
 *        growth per year r, young per litter, life years, DIET, DANGER, shy,
 *        first year here, last year here, "products and notes")
 *  then .dom(year, per person) for animals people keep.
 *
 *  Densities are typical for central and northern Europe where the species is
 *  common [src~]: field guides, the Mammal Society and European red lists,
 *  Pulliainen, Jedrzejewska and Jedrzejewski on Bialowieza. Wolves and bears
 *  range so widely that a few per 100 km2 is a lot. Fish counts are per km2 of
 *  water (fry not counted). r = how fast a population can grow from low
 *  numbers when food is plentiful (~ max yearly increase) [src~ / guess].
 *
 *  shy: how strongly people scare the species off (Wildlife.capacity).
 *  from / until: a calendar year range for this land (extinct mega-fauna end
 *  ~12,000 BCE; rabbits arrive with the Normans; the aurochs dies out in 1627).
 *  Map scale: one tile is 0.25 km2 (Config FORAGE_YIELD), so a place of
 *  8 x 8 tiles is 16 km2.
 */
public final class Animals {
    private Animals() {}

    public static final int MAMMAL = 0, BIRD = 1, FISH = 2, REPTILE = 3, AMPHIBIAN = 4, INSECT = 5, NGROUP = 6;
    public static final String[] GROUP_NAME = {"Mammals", "Birds", "Fish", "Reptiles", "Amphibians", "Insects"};
    public static final int GRAZER = 0, BROWSER = 1, OMNIVORE = 2, CARNIVORE = 3, INSECTIVORE = 4, SEEDS = 5, FISHER = 6;
    public static final String[] DIET_NAME = {"grazer", "browser", "omnivore", "carnivore", "insects", "seeds and fruit", "fish"};
    public static final int HARMLESS = 0, BITES = 1, DANGEROUS = 2, DEADLY = 3;
    public static final String[] DANGER_NAME = {"harmless", "bites if handled", "dangerous", "can kill"};
    public static final int ALWAYS = Integer.MIN_VALUE, STILL = Integer.MAX_VALUE;

    public static final class Animal {
        public final int id, group, diet, danger, litter, from, until;
        public final String one, many, latin, notes;
        public final double kg, forest, open, water, r, life, shy;
        public int domYear = STILL;           // STILL = never kept
        public double perPerson;              // head kept per person once domesticated
        Animal(int id, String one, String many, String latin, int group, double kg, double forest, double open, double water,
               double r, int litter, double life, int diet, int danger, double shy, int from, int until, String notes) {
            this.id = id; this.one = one; this.many = many; this.latin = latin; this.group = group; this.kg = kg;
            this.forest = forest; this.open = open; this.water = water; this.r = r; this.litter = litter; this.life = life;
            this.diet = diet; this.danger = danger; this.shy = shy; this.from = from; this.until = until; this.notes = notes;
        }
        public double withPeople;             // lives only around people: head per person (mice, rats, sparrows)
        public double milk;                   // kcal of milk a milking female gives a day, kept and after "dairy"
        public boolean mountain;              // lives only in mountains, which this map does not have
        /** Kept from `year` on, perPerson head per person. */
        Animal dom(int year, double perPerson) { this.domYear = year; this.perPerson = perPerson; return this; }
        /** Lives only around people: perPerson head per person (mice, rats, sparrows). */
        Animal withPeople(double perPerson) { this.withPeople = perPerson; return this; }
        /** Lives only in mountains (not on this map). */
        Animal mountain() { this.mountain = true; return this; }
        /** Milked once dairying is known: kcal a milking female gives a day. */
        Animal milk(double kcalPerDay) { this.milk = kcalPerDay; return this; }
        /** Does it live wild anywhere on the map? */
        public boolean wild() { return forest + open + water > 0; }
        /** Lives here (wild) in this calendar year? */
        public boolean presentIn(int year) { return wild() && year >= from && year < until; }
        /** Is it kept (domesticated) by this year? */
        public boolean keptIn(int year) { return domYear != STILL && year >= domYear; }
    }

    public static final List<Animal> ALL = new ArrayList<>();
    static Animal a(String one, String many, String latin, int group, double kg, double forest, double open, double water,
                    double r, int litter, double life, int diet, int danger, double shy, int from, int until, String notes) {
        Animal x = new Animal(ALL.size(), one, many, latin, group, kg, forest, open, water, r, litter, life, diet, danger, shy, from, until, notes);
        ALL.add(x);
        return x;
    }

    // =================================================================================
    //  MAMMALS: big game
    // =================================================================================
    static {
        a("woolly mammoth", "woolly mammoths", "Mammuthus primigenius", MAMMAL, 6000, 0, 0.05, 0, 0.04, 1, 60, GRAZER, DEADLY, 2,
          ALWAYS, -12_000, "meat, ivory, bones for huts; last mainland herds ~12,000 BCE, Wrangel Island until ~2,000 BCE");
        a("woolly rhinoceros", "woolly rhinos", "Coelodonta antiquitatis", MAMMAL, 2000, 0, 0.03, 0, 0.05, 1, 40, GRAZER, DEADLY, 2,
          ALWAYS, -12_000, "painted at Chauvet; gone by ~12,000 BCE");
        a("giant deer", "giant deer", "Megaloceros giganteus", MAMMAL, 600, 0.05, 0.15, 0, 0.15, 1, 20, GRAZER, DANGEROUS, 1,
          ALWAYS, -5_700, "antlers 3.6 m across; last in western Siberia ~5,700 BCE");
        a("reindeer", "reindeer", "Rangifer tarandus", MAMMAL, 120, 0.2, 2, 0, 0.25, 1, 15, GRAZER, HARMLESS, 1,
          ALWAYS, -9_000, "the Magdalenian staple: meat, hide, antler, sinew; left temperate Europe as forest returned")
          .dom(-1_000, 0);
        a("aurochs", "aurochs", "Bos primigenius", MAMMAL, 700, 0.3, 0.8, 0, 0.15, 1, 20, GRAZER, DANGEROUS, 1,
          ALWAYS, 1627, "wild ancestor of cattle; the last cow died at Jaktorow, Poland, in 1627");
        a("European bison", "European bison", "Bison bonasus", MAMMAL, 600, 0.4, 0.3, 0, 0.15, 1, 20, BROWSER, DANGEROUS, 1,
          ALWAYS, 1927, "wisent; extinct in the wild 1927, bred back from zoo animals");
        a("wild horse", "wild horses", "Equus ferus", MAMMAL, 300, 0.1, 1.0, 0, 0.15, 1, 25, GRAZER, BITES, 1,
          ALWAYS, 1909, "hunted at Solutre; the last tarpan died in 1909");
        a("elk", "elk", "Alces alces", MAMMAL, 450, 0.3, 0.05, 0.2, 0.2, 2, 18, BROWSER, DANGEROUS, 1,
          ALWAYS, STILL, "moose in America; browses willow by water; bulls are dangerous in the rut");
        a("red deer", "red deer", "Cervus elaphus", MAMMAL, 150, 3, 1, 0, 0.25, 1, 15, BROWSER, BITES, 0.5,
          ALWAYS, STILL, "venison, hide, antler for picks and harpoons, sinew, bone");
        a("roe deer", "roe deer", "Capreolus capreolus", MAMMAL, 25, 5, 4, 0, 0.35, 2, 10, BROWSER, HARMLESS, 0.5,
          ALWAYS, STILL, "small deer of woodland edges, often twins");
        a("fallow deer", "fallow deer", "Dama dama", MAMMAL, 60, 4, 2, 0, 0.3, 1, 12, GRAZER, HARMLESS, 0.3,
          100, STILL, "brought from Anatolia to Roman Britain; kept in medieval deer parks");
        a("wild boar", "wild boar", "Sus scrofa", MAMMAL, 80, 2, 0.5, 0, 0.6, 5, 10, OMNIVORE, DANGEROUS, 0.5,
          ALWAYS, STILL, "pork, bristles, tusks; sows defend piglets, boars charge");
        a("chamois", "chamois", "Rupicapra rupicapra", MAMMAL, 35, 0, 0, 0, 0.2, 1, 15, GRAZER, HARMLESS, 1,
          ALWAYS, STILL, "mountains only (not on this map)").mountain();
        a("Alpine ibex", "Alpine ibex", "Capra ibex", MAMMAL, 80, 0, 0, 0, 0.15, 1, 16, GRAZER, HARMLESS, 1,
          ALWAYS, STILL, "mountains only; down to ~100 animals in 1820").mountain();
    }

    // =================================================================================
    //  MAMMALS: carnivores
    // =================================================================================
    static {
        a("cave lion", "cave lions", "Panthera spelaea", MAMMAL, 200, 0, 0.01, 0, 0.1, 3, 15, CARNIVORE, DEADLY, 2,
          ALWAYS, -12_000, "bigger than an African lion; painted at Chauvet");
        a("cave hyena", "cave hyenas", "Crocuta spelaea", MAMMAL, 80, 0, 0.02, 0, 0.2, 2, 20, CARNIVORE, DEADLY, 2,
          ALWAYS, -28_000, "den sites full of gnawed bones");
        a("cave bear", "cave bears", "Ursus spelaeus", MAMMAL, 400, 0.02, 0, 0, 0.1, 2, 20, OMNIVORE, DEADLY, 2,
          ALWAYS, -24_000, "mostly plant-eating; died out ~24,000 BCE");
        a("wolf", "wolves", "Canis lupus", MAMMAL, 40, 0.02, 0.01, 0, 0.3, 5, 10, CARNIVORE, DANGEROUS, 1,
          ALWAYS, STILL, "packs of 5-10 hold 100-300 km2; ancestor of the dog");
        a("brown bear", "brown bears", "Ursus arctos", MAMMAL, 250, 0.01, 0.002, 0, 0.12, 2, 25, OMNIVORE, DEADLY, 1,
          ALWAYS, STILL, "fur, fat, meat; dangerous with cubs or when surprised");
        a("Eurasian lynx", "lynx", "Lynx lynx", MAMMAL, 20, 0.015, 0, 0, 0.2, 2, 15, CARNIVORE, BITES, 1,
          ALWAYS, STILL, "hunts roe deer; fur");
        a("red fox", "foxes", "Vulpes vulpes", MAMMAL, 6, 1, 1, 0, 0.5, 5, 5, OMNIVORE, BITES, 0.1,
          ALWAYS, STILL, "fur; a rabies carrier");
        a("wildcat", "wildcats", "Felis silvestris", MAMMAL, 5, 0.3, 0.05, 0, 0.3, 4, 10, CARNIVORE, BITES, 0.5,
          ALWAYS, STILL, "fur; its Near Eastern cousin became the house cat");
        a("badger", "badgers", "Meles meles", MAMMAL, 12, 2, 1, 0, 0.3, 3, 12, OMNIVORE, BITES, 0.1,
          ALWAYS, STILL, "setts used for centuries; hair for brushes; fat");
        a("otter", "otters", "Lutra lutra", MAMMAL, 8, 0, 0, 1, 0.25, 2, 10, FISHER, BITES, 0.5,
          ALWAYS, STILL, "dense fur; hunted for it into the 20th c.");
        a("pine marten", "pine martens", "Martes martes", MAMMAL, 1.5, 0.5, 0, 0, 0.3, 3, 10, CARNIVORE, BITES, 0.3,
          ALWAYS, STILL, "fine fur");
        a("stoat", "stoats", "Mustela erminea", MAMMAL, 0.3, 1, 2, 0, 0.8, 8, 4, CARNIVORE, BITES, 0,
          ALWAYS, STILL, "ermine: white winter fur for royal robes");
        a("weasel", "weasels", "Mustela nivalis", MAMMAL, 0.1, 5, 5, 0, 1.0, 6, 3, CARNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "hunts voles");
        a("polecat", "polecats", "Mustela putorius", MAMMAL, 1, 0.5, 0.5, 0, 0.5, 6, 5, CARNIVORE, BITES, 0.2,
          ALWAYS, STILL, "ancestor of the ferret")
          .dom(-400, 0);
        a("wolverine", "wolverines", "Gulo gulo", MAMMAL, 15, 0.002, 0, 0, 0.1, 2, 10, CARNIVORE, DANGEROUS, 1,
          ALWAYS, -8_000, "boreal; left with the ice");
    }

    // =================================================================================
    //  MAMMALS: small
    // =================================================================================
    static {
        a("brown hare", "hares", "Lepus europaeus", MAMMAL, 3.5, 2, 15, 0, 1.0, 3, 5, GRAZER, HARMLESS, 0,
          ALWAYS, STILL, "meat, fur; open fields");
        a("rabbit", "rabbits", "Oryctolagus cuniculus", MAMMAL, 1.8, 5, 40, 0, 2.0, 5, 4, GRAZER, HARMLESS, 0,
          1100, STILL, "native to Iberia; farmed in warrens after the Normans; meat and fur")
          .dom(600, 0);
        a("red squirrel", "red squirrels", "Sciurus vulgaris", MAMMAL, 0.3, 50, 0, 0, 0.8, 3, 6, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "squirrel pelts (vair) were a medieval fur trade");
        a("beaver", "beavers", "Castor fiber", MAMMAL, 20, 0, 0, 4, 0.3, 3, 15, BROWSER, BITES, 0.5,
          ALWAYS, 1900, "fur, castoreum; dams make wetlands; hunted out of most of Europe by 1900");
        a("hedgehog", "hedgehogs", "Erinaceus europaeus", MAMMAL, 0.8, 2, 5, 0, 0.5, 4, 4, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "eaten in hard times");
        a("mole", "moles", "Talpa europaea", MAMMAL, 0.1, 50, 200, 0, 0.8, 4, 3, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "moleskin");
        a("wood mouse", "wood mice", "Apodemus sylvaticus", MAMMAL, 0.02, 1500, 500, 0, 3.0, 5, 1, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "the commonest woodland mammal");
        a("bank vole", "bank voles", "Myodes glareolus", MAMMAL, 0.02, 2000, 200, 0, 3.0, 4, 1, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "carries hantavirus (Puumala)");
        a("field vole", "field voles", "Microtus agrestis", MAMMAL, 0.03, 100, 3000, 0, 3.0, 5, 1, GRAZER, HARMLESS, 0,
          ALWAYS, STILL, "boom years feed owls and kestrels");
        a("common shrew", "shrews", "Sorex araneus", MAMMAL, 0.01, 1500, 1500, 0, 2.0, 6, 1, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "eats its weight every day");
        a("dormouse", "dormice", "Muscardinus avellanarius", MAMMAL, 0.03, 300, 0, 0, 0.5, 4, 4, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "hazel dormouse; its cousin the edible dormouse was fattened by Romans");
        a("house mouse", "house mice", "Mus musculus", MAMMAL, 0.02, 0, 0, 0, 3.0, 6, 1, SEEDS, HARMLESS, 0,
          -10_000, STILL, "came with the first grain stores; lives only with people (counted in the camp)").withPeople(5);
        a("black rat", "black rats", "Rattus rattus", MAMMAL, 0.2, 0, 0, 0, 3.0, 7, 1, OMNIVORE, BITES, 0,
          100, STILL, "reached Europe in Roman times; carries the fleas of plague (lives with people)").withPeople(1);
        a("brown rat", "brown rats", "Rattus norvegicus", MAMMAL, 0.3, 0, 0, 0, 3.0, 8, 2, OMNIVORE, BITES, 0,
          1720, STILL, "reached western Europe in the 1700s and displaced the black rat").withPeople(1);
        a("pipistrelle bat", "pipistrelles", "Pipistrellus pipistrellus", MAMMAL, 0.005, 50, 30, 20, 0.3, 1, 5, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "eats thousands of midges a night");
    }

    // =================================================================================
    //  BIRDS
    // =================================================================================
    static {
        a("capercaillie", "capercaillie", "Tetrao urogallus", BIRD, 4, 3, 0, 0, 0.4, 7, 9, BROWSER, HARMLESS, 0.2,
          ALWAYS, STILL, "wood grouse of old pine forest");
        a("black grouse", "black grouse", "Lyrurus tetrix", BIRD, 1.2, 1, 2, 0, 0.5, 8, 8, SEEDS, HARMLESS, 0.2,
          ALWAYS, STILL, "heath and forest edge; spring leks");
        a("grey partridge", "partridges", "Perdix perdix", BIRD, 0.4, 0, 10, 0, 1.0, 15, 4, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "grows with farmland");
        a("pheasant", "pheasants", "Phasianus colchicus", BIRD, 1.2, 3, 10, 0, 1.0, 10, 4, SEEDS, HARMLESS, 0,
          1060, STILL, "from the Caucasus; spread by Romans and Normans as game");
        a("woodcock", "woodcock", "Scolopax rusticola", BIRD, 0.3, 5, 0, 0, 0.6, 4, 6, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "game bird of damp woods");
        a("wood pigeon", "wood pigeons", "Columba palumbus", BIRD, 0.5, 50, 50, 0, 0.8, 2, 6, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "eats crops and buds");
        a("rock dove", "pigeons", "Columba livia", BIRD, 0.3, 0, 0, 0, 1.0, 2, 6, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "kept in dovecotes for meat and dung (saltpetre, tanning)")
          .dom(-3_000, 0.2);
        a("mallard", "mallards", "Anas platyrhynchos", BIRD, 1.1, 0, 0, 30, 0.8, 10, 5, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "ancestor of the farm duck")
          .dom(-500, 0.3);
        a("greylag goose", "greylag geese", "Anser anser", BIRD, 3.3, 0, 2, 10, 0.4, 5, 15, GRAZER, BITES, 0.2,
          ALWAYS, STILL, "ancestor of the farm goose; feathers, down, fat")
          .dom(-1_500, 0.3);
        a("mute swan", "swans", "Cygnus olor", BIRD, 11, 0, 0, 2, 0.2, 6, 20, GRAZER, BITES, 0.3,
          ALWAYS, STILL, "royal bird in medieval England");
        a("grey heron", "herons", "Ardea cinerea", BIRD, 1.5, 0, 0, 2, 0.3, 4, 15, FISHER, HARMLESS, 0.3,
          ALWAYS, STILL, "fishes the shallows; hunted with falcons");
        a("white stork", "storks", "Ciconia ciconia", BIRD, 3.5, 0, 0.2, 0.5, 0.2, 4, 20, CARNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "nests on roofs once there are roofs");
        a("common crane", "cranes", "Grus grus", BIRD, 5, 0, 0.2, 0.5, 0.15, 2, 25, OMNIVORE, HARMLESS, 0.5,
          ALWAYS, STILL, "a medieval feast bird; gone from Britain by ~1600");
        a("golden eagle", "golden eagles", "Aquila chrysaetos", BIRD, 5, 0, 0.01, 0, 0.1, 2, 25, CARNIVORE, BITES, 1,
          ALWAYS, STILL, "used in falconry on the steppe");
        a("white-tailed eagle", "sea eagles", "Haliaeetus albicilla", BIRD, 5, 0, 0, 0.05, 0.1, 2, 25, FISHER, BITES, 1,
          ALWAYS, STILL, "fishes rivers and lakes");
        a("common buzzard", "buzzards", "Buteo buteo", BIRD, 0.9, 0.3, 0.3, 0, 0.3, 3, 15, CARNIVORE, HARMLESS, 0.2,
          ALWAYS, STILL, "hunts voles and rabbits");
        a("goshawk", "goshawks", "Accipiter gentilis", BIRD, 1.1, 0.1, 0, 0, 0.3, 3, 12, CARNIVORE, BITES, 0.5,
          ALWAYS, STILL, "the falconer's hawk");
        a("peregrine falcon", "peregrines", "Falco peregrinus", BIRD, 0.9, 0, 0.01, 0, 0.3, 3, 15, CARNIVORE, BITES, 0.5,
          ALWAYS, STILL, "the fastest animal; noble falconry");
        a("kestrel", "kestrels", "Falco tinnunculus", BIRD, 0.2, 0, 0.5, 0, 0.5, 5, 8, CARNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "hovers over fields for voles");
        a("tawny owl", "tawny owls", "Strix aluco", BIRD, 0.5, 2, 0, 0, 0.3, 3, 10, CARNIVORE, BITES, 0,
          ALWAYS, STILL, "the woodland owl");
        a("barn owl", "barn owls", "Tyto alba", BIRD, 0.3, 0, 0.3, 0, 0.5, 5, 8, CARNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "nests in barns once there are barns");
        a("raven", "ravens", "Corvus corax", BIRD, 1.2, 0.1, 0.1, 0, 0.2, 4, 20, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "follows hunters and wolves to carcasses");
        a("carrion crow", "crows", "Corvus corone", BIRD, 0.5, 5, 5, 0, 0.4, 4, 10, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "scavenger");
        a("rook", "rooks", "Corvus frugilegus", BIRD, 0.45, 0, 10, 0, 0.4, 4, 10, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "rookeries beside fields");
        a("jay", "jays", "Garrulus glandarius", BIRD, 0.17, 5, 0, 0, 0.5, 5, 8, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "plants oaks by burying acorns");
        a("great spotted woodpecker", "woodpeckers", "Dendrocopos major", BIRD, 0.08, 10, 0, 0, 0.5, 5, 8, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "drums on dead wood");
        a("blackbird", "blackbirds", "Turdus merula", BIRD, 0.1, 100, 50, 0, 0.8, 4, 4, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "song at dusk");
        a("robin", "robins", "Erithacus rubecula", BIRD, 0.02, 100, 30, 0, 0.8, 5, 2, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "follows diggers for worms");
        a("wren", "wrens", "Troglodytes troglodytes", BIRD, 0.01, 150, 50, 0, 1.0, 6, 2, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "tiny and loud");
        a("chaffinch", "chaffinches", "Fringilla coelebs", BIRD, 0.02, 200, 50, 0, 0.8, 4, 3, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "the commonest woodland bird");
        a("skylark", "skylarks", "Alauda arvensis", BIRD, 0.04, 0, 50, 0, 0.8, 4, 3, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "sings high over open land");
        a("house sparrow", "sparrows", "Passer domesticus", BIRD, 0.03, 0, 0, 0, 1.0, 5, 3, SEEDS, HARMLESS, 0,
          -8_000, STILL, "followed farming out of the Near East; lives with people (counted in the camp)").withPeople(0.5);
        a("barn swallow", "swallows", "Hirundo rustica", BIRD, 0.02, 0, 20, 10, 0.8, 5, 4, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "summer visitor from Africa");
        a("cuckoo", "cuckoos", "Cuculus canorus", BIRD, 0.12, 1, 1, 0, 0.3, 10, 5, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "lays its eggs in other birds' nests");
        a("red junglefowl", "chickens", "Gallus gallus", BIRD, 1.5, 0, 0, 0, 1.0, 8, 6, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "wild in South-east Asia only; domesticated there ~1,650 BCE (Ban Non Wat)")
          .dom(-1_650, 3);
    }

    // =================================================================================
    //  FISH (per km2 of river and lake)
    // =================================================================================
    static {
        a("Atlantic salmon", "salmon", "Salmo salar", FISH, 5, 0, 0, 30, 0.5, 5000, 6, FISHER, HARMLESS, 0,
          ALWAYS, STILL, "runs upriver to spawn: a seasonal glut, smoked and dried");
        a("brown trout", "trout", "Salmo trutta", FISH, 1, 0, 0, 200, 0.6, 2000, 8, FISHER, HARMLESS, 0,
          ALWAYS, STILL, "cold clear streams");
        a("pike", "pike", "Esox lucius", FISH, 4, 0, 0, 20, 0.4, 20000, 15, FISHER, BITES, 0,
          ALWAYS, STILL, "ambush hunter of slow water");
        a("perch", "perch", "Perca fluviatilis", FISH, 0.3, 0, 0, 300, 0.8, 20000, 10, FISHER, HARMLESS, 0,
          ALWAYS, STILL, "lakes and slow rivers");
        a("European eel", "eels", "Anguilla anguilla", FISH, 1, 0, 0, 500, 0.3, 0, 20, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "breeds in the Sargasso Sea; caught in traps and weirs by the thousand");
        a("sturgeon", "sturgeon", "Acipenser sturio", FISH, 100, 0, 0, 1, 0.05, 100000, 60, OMNIVORE, HARMLESS, 0,
          ALWAYS, 1950, "caviar; isinglass glue; nearly gone from western Europe");
        a("common bream", "bream", "Abramis brama", FISH, 2, 0, 0, 100, 0.5, 100000, 15, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "slow lowland rivers");
        a("roach", "roach", "Rutilus rutilus", FISH, 0.2, 0, 0, 500, 0.8, 10000, 10, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "the commonest river fish");
        a("grayling", "grayling", "Thymallus thymallus", FISH, 0.5, 0, 0, 100, 0.6, 5000, 8, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "fast gravelly rivers");
        a("tench", "tench", "Tinca tinca", FISH, 1, 0, 0, 50, 0.5, 100000, 15, OMNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "kept in monastery fish ponds");
        a("common carp", "carp", "Cyprinus carpio", FISH, 3, 0, 0, 50, 0.6, 300000, 20, OMNIVORE, HARMLESS, 0,
          1200, STILL, "from the Danube; spread across Europe in medieval fish ponds")
          .dom(1_200, 0);
        a("burbot", "burbot", "Lota lota", FISH, 1, 0, 0, 20, 0.4, 500000, 15, FISHER, HARMLESS, 0,
          ALWAYS, STILL, "freshwater cod; liver oil");
    }

    // =================================================================================
    //  REPTILES, AMPHIBIANS, INSECTS
    // =================================================================================
    static {
        a("adder", "adders", "Vipera berus", REPTILE, 0.1, 2, 5, 0, 0.3, 8, 15, CARNIVORE, DANGEROUS, 0,
          ALWAYS, STILL, "the only venomous snake this far north; bites rarely kill");
        a("grass snake", "grass snakes", "Natrix natrix", REPTILE, 0.2, 1, 2, 5, 0.3, 20, 15, CARNIVORE, HARMLESS, 0,
          ALWAYS, STILL, "eats frogs; plays dead");
        a("slow worm", "slow worms", "Anguis fragilis", REPTILE, 0.03, 20, 20, 0, 0.3, 8, 20, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "a legless lizard");
        a("common lizard", "lizards", "Zootoca vivipara", REPTILE, 0.005, 20, 50, 0, 0.5, 6, 6, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "gives birth to live young");
        a("common frog", "frogs", "Rana temporaria", AMPHIBIAN, 0.03, 50, 100, 200, 1.0, 1500, 8, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "spawns in spring pools");
        a("common toad", "toads", "Bufo bufo", AMPHIBIAN, 0.06, 50, 50, 100, 0.8, 4000, 12, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "toxic skin");
        a("great crested newt", "newts", "Triturus cristatus", AMPHIBIAN, 0.01, 5, 10, 20, 0.5, 200, 15, INSECTIVORE, HARMLESS, 0,
          ALWAYS, STILL, "ponds");
        a("honey bee", "honey bee colonies", "Apis mellifera", INSECT, 0, 1, 0.5, 0, 0.5, 1, 5, SEEDS, BITES, 0,
          ALWAYS, STILL, "honey and wax; wild nests robbed for 8,000+ years, kept in hives in Egypt ~2,400 BCE")
          .dom(-2_400, 0.1);
        a("silk moth", "silk moths", "Bombyx mori", INSECT, 0, 0, 0, 0, 1.0, 400, 0.2, BROWSER, HARMLESS, 0,
          ALWAYS, STILL, "kept only, in China from ~3,600 BCE; eats mulberry leaves")
          .dom(-3_600, 0);
    }

    // =================================================================================
    //  KEPT ONLY (no wild form on this land): domestic animals by date
    // =================================================================================
    static {
        a("dog", "dogs", "Canis familiaris", MAMMAL, 25, 0, 0, 0, 0.5, 5, 12, CARNIVORE, BITES, 0,
          ALWAYS, STILL, "hunting, guarding, herding, hauling sledges; from wolves").dom(-13_000, 0.3);
        a("goat", "goats", "Capra hircus", MAMMAL, 45, 0, 0, 0, 0.5, 2, 15, BROWSER, HARMLESS, 0,
          ALWAYS, STILL, "milk, meat, hair, hide; from the bezoar of the Zagros").dom(-8_800, 1).milk(400);   // [src~] ~0.6 L/day early goats
        a("sheep", "sheep", "Ovis aries", MAMMAL, 50, 0, 0, 0, 0.4, 1, 12, GRAZER, HARMLESS, 0,
          ALWAYS, STILL, "meat, milk; wool after ~4,000 BCE; from the mouflon").dom(-8_800, 2).milk(250);
        a("cattle", "cattle", "Bos taurus", MAMMAL, 500, 0, 0, 0, 0.2, 1, 20, GRAZER, DANGEROUS, 0,
          ALWAYS, STILL, "milk, meat, leather, dung, pulling ploughs; from the aurochs").dom(-8_500, 0.7).milk(1500);   // [src~] 2-3 L/day before breeding for milk
        a("pig", "pigs", "Sus domesticus", MAMMAL, 120, 0, 0, 0, 1.0, 8, 12, OMNIVORE, BITES, 0,
          ALWAYS, STILL, "meat, lard, leather; eats scraps and woodland mast").dom(-8_500, 0.7);
        a("cat", "cats", "Felis catus", MAMMAL, 4, 0, 0, 0, 1.0, 4, 14, CARNIVORE, BITES, 0,
          ALWAYS, STILL, "came to the grain stores for the mice (Shillourokambos, Cyprus ~7,500 BCE)").dom(-7_500, 0.1);
        a("donkey", "donkeys", "Equus asinus", MAMMAL, 250, 0, 0, 0, 0.15, 1, 30, GRAZER, BITES, 0,
          ALWAYS, STILL, "pack animal, ~70 kg loads").dom(-4_000, 0.05);
        a("horse", "horses", "Equus caballus", MAMMAL, 450, 0, 0, 0, 0.15, 1, 28, GRAZER, BITES, 0,
          ALWAYS, STILL, "riding, chariots, ploughing with a collar").dom(-3_500, 0.1);
        a("water buffalo", "water buffalo", "Bubalus bubalis", MAMMAL, 600, 0, 0, 0, 0.2, 1, 25, GRAZER, DANGEROUS, 0,
          ALWAYS, STILL, "rice paddies of South and East Asia (warmer climates)").dom(-3_000, 0);
        a("dromedary", "camels", "Camelus dromedarius", MAMMAL, 500, 0, 0, 0, 0.1, 1, 40, BROWSER, BITES, 0,
          ALWAYS, STILL, "deserts; caravans across Arabia and the Sahara").dom(-1_000, 0);
        a("llama", "llamas", "Lama glama", MAMMAL, 130, 0, 0, 0, 0.2, 1, 20, GRAZER, BITES, 0,
          ALWAYS, STILL, "Andes: pack animal, wool (alpaca)").dom(-4_000, 0);
        a("turkey", "turkeys", "Meleagris gallopavo", BIRD, 8, 0, 0, 0, 0.8, 10, 10, SEEDS, HARMLESS, 0,
          ALWAYS, STILL, "Mesoamerica ~300 BCE; reached Europe ~1520").dom(1_520, 0.1);
        a("guinea pig", "guinea pigs", "Cavia porcellus", MAMMAL, 1, 0, 0, 0, 2.0, 3, 6, GRAZER, HARMLESS, 0,
          ALWAYS, STILL, "Andean meat animal ~5,000 BCE; a European pet from the 1500s").dom(1_550, 0);
    }

    public static final int N = ALL.size();
}
