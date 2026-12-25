package meatbox.people;

import java.util.ArrayList;
import java.util.List;

/**
 * =============================================================================
 *  CULTURES  -  naming traditions grouped into families, each with its dates.
 * =============================================================================
 *  A FAMILY is a line of related peoples whose naming changes over time, for
 *  example the Norse: Germanic names, then Old Norse, then medieval Scandinavian,
 *  then modern Danish, Swedish, Norwegian, Icelandic and Faroese. Each member is
 *  one tradition from NameLists (a Behind the Name "usage" or a hand-added one)
 *  with the calendar years it was in use:
 *
 *      "ancient-scandinavian@750:1100"   used from 750 to 1100
 *      "danish@1500"                     used from 1500 on
 *
 *  At a given year a family names its children from every member in use then.
 *  Before its oldest member's first year nobody wrote names down, so the oldest
 *  member stands in (marked "stand-in" in the browser and the catalogue). That
 *  is the honest best we can do for a band at -20,000: the oldest recorded names
 *  of the people who later lived there, not invented ones.
 *
 *  Dates are where the names are attested in writing [src~]: e.g. Sumerian king
 *  lists from about -2900, Linear B tablets about -1450, Old Norse runestones
 *  about 750, Old Irish ogham about 400. "Modern" usages start about 1500.
 *
 *  REGION decides which families make sensible neighbours, and which ones a
 *  world can start with (the map's animals are European, so by default the
 *  tribe is drawn from Europe and the Near East: see Names.pickTribe).
 *
 *  BYNAME is how a second name is made: from the father ("Helgi Ketilsson",
 *  "Ali ibn Musa", "Aled ap Rhys"), or none. The mother stands in when the
 *  father is unknown. A byname only appears once the family is in a period that
 *  used one (bynameFrom).
 */
public final class Cultures {
    private Cultures() {}

    public static final int EUROPE = 0, NEAR_EAST = 1, AFRICA = 2, SOUTH_ASIA = 3, EAST_ASIA = 4,
                            AMERICAS = 5, OCEANIA = 6, NREGION = 7;
    public static final String[] REGION = {"Europe", "Near East and North Africa", "Africa south of the Sahara",
            "South and Central Asia", "East and Southeast Asia", "The Americas", "Oceania"};

    /** How a second name is formed. */
    public enum Byname {
        NONE("", "", "", ""),
        NORSE("", "sson", "", "sd\u00f3ttir"),            // Helgi Ketilsson, Ingunn Ketilsd\u00f3ttir
        GAELIC("mac ", "", "nic ", ""),             // Cathal mac N\u00e9ill
        BRITTONIC("ap ", "", "ferch ", ""),          // Aled ap Rhys
        ENGLISH("", "son", "", "son"),              // Robert Johnson
        ARABIC("ibn ", "", "bint ", ""),            // Ali ibn Musa
        HEBREW("ben ", "", "bat ", ""),             // Shmuel ben Yaakov
        SLAVIC("", "ovich", "", "ovna"),            // Ivan Petrovich
        TURKIC("", " o\u011flu", "", " q\u0131z\u0131"),           // Ali Musa o\u011flu
        GREEK("son of ", "", "daughter of ", ""),   // Solon son of Exekestides
        MESOPOTAMIAN("m\u0101r ", "", "m\u0101rat ", ""),     // Akkadian "son of"
        EGYPTIAN("sa ", "", "sat ", ""),            // Egyptian "son of"
        ROMAN("", "", "", ""),                      // (filiation is not shown)
        ETHIOPIAN("", "", "", ""),                  // Haile Selassie: the father's given name follows
        PATRONYM_PLAIN("", "", "", "");             // the father's given name follows, unchanged

        public final String preM, sufM, preF, sufF;
        Byname(String preM, String sufM, String preF, String sufF) { this.preM = preM; this.sufM = sufM; this.preF = preF; this.sufF = sufF; }
        /** The byname formed from a parent's name ("" where none is shown). */
        public String of(String parent, boolean female) {
            if (this == NONE || this == ROMAN) return "";
            if (this == ETHIOPIAN || this == PATRONYM_PLAIN) return parent;
            return female ? preF + parent + sufF : preM + parent + sufM;
        }
    }

    /** One tradition in a family: NameLists key and the years it was used. */
    public record Member(String key, int from, int to) {}

    /** A family of naming traditions. grandPct: how often a child is named after a grandparent (%). */
    public record Family(int id, String name, int region, Byname byname, int bynameFrom, int grandPct, List<Member> members) {
        /** The earliest year any of its traditions was in use. */
        public int oldest() { int y = Integer.MAX_VALUE; for (Member m : members) y = Math.min(y, m.from); return y; }
    }

    public static final List<Family> ALL = new ArrayList<>();

    /**
     * Adds a naming family: name, source region, how bynames are formed and from when, % of children named
     * after a grandparent, and its member traditions as "key@from[:to]" (years they were in use).
     */
    private static void f(String name, int region, Byname by, int byFrom, int grandPct, String members) {
        List<Member> ms = new ArrayList<>();
        for (String s : members.trim().split("\\s+")) {
            int at = s.indexOf('@'), colon = s.indexOf(':', at);
            String key = s.substring(0, at);
            int from = Integer.parseInt(colon < 0 ? s.substring(at + 1) : s.substring(at + 1, colon));
            int to = colon < 0 ? Integer.MAX_VALUE : Integer.parseInt(s.substring(colon + 1));
            ms.add(new Member(key, from, to));
        }
        ALL.add(new Family(ALL.size(), name, region, by, byFrom, grandPct, ms));
    }

    static {
        // ---- EUROPE --------------------------------------------------------------------
        f("Norse", EUROPE, Byname.NORSE, 750, 35,
          "germanic@100:750 gothic@200:600 ancient-scandinavian@750:1100 old-danish@900:1300 medieval-scandinavian@1100:1500 "
        + "old-swedish@1200:1500 danish@1500 swedish@1500 norwegian@1500 icelandic@1500 faroese@1500");
        f("Gaelic", EUROPE, Byname.GAELIC, 400, 25,
          "ancient-celtic@-400:500 ancient-irish@400:1000 pictish@300:900 medieval-irish@1000:1500 medieval-scottish@1000:1500 "
        + "irish@1500 scottish-gaelic@1500 manx@1500 scottish@1700");
        f("Brittonic", EUROPE, Byname.BRITTONIC, 500, 25,
          "brythonic@-100:600 ancient-welsh@500:1100 medieval-welsh@1100:1500 medieval-breton@600:1500 welsh@1500 cornish@1500 breton@1500");
        f("English", EUROPE, Byname.ENGLISH, 1300, 20,
          "anglo-saxon@450:1100 medieval-english@1066:1500 medieval@1000:1500 english@1500 scots@1500 british@1800 english-american@1700 "
        + "australian@1850 new-zealand@1850");
        f("French and Occitan", EUROPE, Byname.NONE, 0, 20,
          "gaulish@-400:500 frankish@450:900 medieval-french@900:1500 old-norman@900:1200 medieval-occitan@1000:1400 french@1500 "
        + "occitan@1200 norman@1500 picard@1500 walloon@1500 french-belgian@1830 quebecois@1700 corsican@1500");
        f("German and Dutch", EUROPE, Byname.NONE, 0, 20,
          "germanic@100:1000 vandalic@400:550 lombardic@568:800 medieval-german@1000:1500 medieval-low-german@1000:1500 german@1500 "
        + "low-german@1500 upper-german@1500 german-austrian@1700 german-swiss@1600 dutch@1500 flemish@1500 frisian@1300 limburgish@1600");
        f("Iberian", EUROPE, Byname.NONE, 0, 30,
          "ancient-roman@-200:450 gothic@450:711 medieval-spanish@800:1500 medieval-portuguese@1000:1500 spanish@1500 catalan@1200 "
        + "catalan-valencian@1500 galician@1300 asturian@1500 portuguese@1500 spanish-canarian@1500");
        f("Basque", EUROPE, Byname.NONE, 0, 25, "basque@1000");
        f("Italic", EUROPE, Byname.ROMAN, 0, 30,
          "etruscan@-700:-50 ancient-roman@-500:400 late-roman@300:700 biblical-latin@400:1000 medieval-italian@700:1500 italian@1500 "
        + "sardinian@1300 maltese@1500");
        f("Greek", EUROPE, Byname.GREEK, -800, 50,
          "mycenaean@-1450:-1100 ancient-greek@-800:300 biblical-greek@0:400 late-greek@300:1500 greek@1500");
        f("East Slavic", EUROPE, Byname.SLAVIC, 1500, 20,
          "medieval-slavic@600:1300 old-church-slavic@860:1300 russian@1300 ukrainian@1300 belarusian@1300");
        f("West Slavic", EUROPE, Byname.NONE, 0, 20,
          "medieval-slavic@600:1100 medieval-polish@1000:1400 medieval-czech@900:1400 polish@1400 czech@1400 slovak@1400 sorbian@1400");
        f("South Slavic", EUROPE, Byname.NONE, 0, 25,
          "medieval-slavic@600:1200 old-church-slavic@860:1300 south-slavic@1300 serbian@1300 croatian@1300 bulgarian@1300 slovene@1300 "
        + "macedonian@1300 bosnian@1500");
        f("Baltic", EUROPE, Byname.NONE, 0, 20, "lithuanian@1300 latvian@1300");
        f("Finnic and Sami", EUROPE, Byname.NONE, 0, 20, "finnish@1500 estonian@1500 sami@1600");
        f("Hungarian", EUROPE, Byname.NONE, 0, 20, "hungarian@900");
        f("Romanian", EUROPE, Byname.NONE, 0, 20, "romanian@1500 moldovan@1500");
        f("Albanian", EUROPE, Byname.NONE, 0, 25, "albanian@1400");
        // ---- NEAR EAST AND NORTH AFRICA ------------------------------------------------
        f("Mesopotamian", NEAR_EAST, Byname.MESOPOTAMIAN, -2350, 20,
          "sumerian@-2900:-1800 akkadian@-2350:-1500 babylonian@-1900:-500 ancient-assyrian@-2000:-600 ancient-aramaic@-900:700 arabic@650");
        f("Levantine and Hebrew", NEAR_EAST, Byname.HEBREW, -1000, 30,
          "phoenician@-1200:-100 biblical-hebrew@-1000:-200 biblical@-1000:100 early-jewish@-300:500 jewish@900 yiddish@1100 hebrew@1900");
        f("Egyptian", NEAR_EAST, Byname.EGYPTIAN, -2600, 25,
          "ancient-egyptian@-3100:300 old-coptic@200:700 coptic@700 arabic-egyptian@800");
        f("Arabian", NEAR_EAST, Byname.ARABIC, 400, 30, "arabic@400");
        f("Iranian", NEAR_EAST, Byname.PATRONYM_PLAIN, 1500, 20,
          "elamite@-2700:-500 avestan@-1000:-300 ancient-persian@-550:-330 parthian@-250:230 middle-persian@224:900 persian@900 "
        + "dari-persian@1000 tajik@1000 kurdish@1000 pashto@1500 indian-parsi@900");
        f("Anatolian and Turkic", NEAR_EAST, Byname.TURKIC, 1300, 25,
          "hittite@-1750:-1180 medieval-turkic@500:1300 ottoman-turkish@1300:1923 turkish@1923 azerbaijani@1500 turkmen@1500");
        f("Caucasian", NEAR_EAST, Byname.NONE, 0, 30,
          "ancient-armenian@-500:400 armenian@400 armenian-western@1700 georgian@400 chechen@1500 ingush@1500 avar@1500 dagestani@1500 "
        + "dargin@1500 circassian@1500 ossetian@1500");
        f("Berber and Maghrebi", NEAR_EAST, Byname.ARABIC, 700, 20,
          "ancient-berber@-300:700 berber@700 tuareg@1000 arabic-maghrebi@700");
        // ---- AFRICA SOUTH OF THE SAHARA -------------------------------------------------
        f("Horn of Africa", AFRICA, Byname.ETHIOPIAN, 1300, 20,
          "amharic@1300 ethiopian@1300 tigrinya@1300 oromo@1500 somali@1300 eastern-african@1900");
        f("West African", AFRICA, Byname.NONE, 0, 15,
          "akan@1500 ewe@1500 ga@1500 yoruba@1500 igbo@1500 hausa@1500 fula@1500 ibibio@1500 urhobo@1500 western-african@1900");
        f("Central and East African", AFRICA, Byname.NONE, 0, 15,
          "kongo@1500 mbundu@1500 central-african@1900 ganda@1500 kiga@1500 tooro@1500 kikuyu@1500 luhya@1500 luo@1500 swahili@1300 "
        + "mwera@1500 yao@1500 chewa@1500 tumbuka@1500 bemba@1500 tonga@1500 shona@1500 comorian@1500");
        f("Southern African", AFRICA, Byname.NONE, 0, 15,
          "zulu@1500 xhosa@1500 ndebele@1500 swazi@1500 sotho@1500 tswana@1500 southern-african@1900 afrikaans@1700 african-english@1900 "
        + "african-french@1900");
        // ---- SOUTH AND CENTRAL ASIA ------------------------------------------------------
        f("Indo-Aryan", SOUTH_ASIA, Byname.NONE, 0, 20,
          "sanskrit@-1500:1000 hindi@1000 bengali@1000 gujarati@1000 marathi@1000 punjabi@1000 nepali@1000 assamese@1000 odia@1000 "
        + "indian-sikh@1500 indian-muslim@1200 indian-christian@1500 urdu@1600");
        f("Dravidian and Sinhalese", SOUTH_ASIA, Byname.PATRONYM_PLAIN, 1000, 20,
          "tamil@-300 kannada@500 telugu@600 malayalam@800 sinhalese@400 dhivehi@1200");
        f("Steppe Turkic and Mongolic", SOUTH_ASIA, Byname.NONE, 0, 20,
          "medieval-turkic@500:1300 medieval-mongolian@1150:1400 mongolian@1400 kazakh@1500 kyrgyz@1500 uzbek@1500 uyghur@1000 tatar@1400 "
        + "bashkir@1500");
        f("Tibetan and Himalayan", SOUTH_ASIA, Byname.NONE, 0, 10, "tibetan@700 bhutanese@1600");
        // ---- EAST AND SOUTHEAST ASIA -------------------------------------------------
        f("Chinese", EAST_ASIA, Byname.NONE, 0, 5, "old-chinese@-1250:-200 chinese@-200");
        f("Japanese", EAST_ASIA, Byname.NONE, 0, 5, "japanese@700");
        f("Korean", EAST_ASIA, Byname.NONE, 0, 5, "korean@500");
        f("Mainland Southeast Asian", EAST_ASIA, Byname.NONE, 0, 10,
          "vietnamese@1000 thai@1300 lao@1300 khmer@800 burmese@1000 hmong@1500");
        f("Island Southeast Asian", EAST_ASIA, Byname.NONE, 0, 10,
          "javanese@800 sundanese@1000 balinese@1000 malay@1300 indonesian@1945 filipino@1500 tagalog@1500 spanish-philippines@1600 "
        + "maguindanao@1500 tausug@1500 chamorro@1500");
        // ---- THE AMERICAS ------------------------------------------------------------
        f("Mesoamerican", AMERICAS, Byname.NONE, 0, 15,
          "zapotec@-500 mayan@-300 nahuatl@1300 spanish-mexican@1600 central-american@1600");
        f("Andean and South American", AMERICAS, Byname.NONE, 0, 15,
          "quechua@1400 aymara@1400 mapuche@1500 guarani@1500 tupi@1500 spanish-latin-american@1600 portuguese-brazilian@1600 "
        + "spanish-caribbean@1600 american-hispanic@1900");
        f("North American Nations", AMERICAS, Byname.NONE, 0, 10,
          "algonquin@1600 apache@1600 cherokee@1600 cheyenne@1600 choctaw@1600 comanche@1600 cree@1600 iroquois@1600 mohawk@1600 "
        + "navajo@1600 ojibwe@1600 oneida@1600 powhatan@1600 seneca@1600 shawnee@1600 siksika@1600 sioux@1600 nuu-chah-nulth@1700");
        f("Arctic", AMERICAS, Byname.NONE, 0, 30, "inuit@1600 greenlandic@1700");
        f("African American and Caribbean", AMERICAS, Byname.NONE, 0, 15, "african-american@1900 english-caribbean@1800");
        // ---- OCEANIA ----------------------------------------------------------------
        f("Polynesian and Fijian", OCEANIA, Byname.NONE, 0, 30,
          "hawaiian@1000 samoan@1000 tongan@1000 tahitian@1000 cook-islands-maori@1000 maori@1300 fijian@1000");
        f("Aboriginal Australian", OCEANIA, Byname.NONE, 0, 10, "indigenous-australian@1800 pintupi@1800 yolngu@1800");
    }

    /** The family whose name matches (case and spaces ignored), or -1. */
    public static int byName(String s) {
        String k = s.toLowerCase().replaceAll("[^a-z]", "");
        for (Family f : ALL) if (f.name.toLowerCase().replaceAll("[^a-z]", "").startsWith(k)) return f.id;
        return -1;
    }
}
