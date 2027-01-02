package meatbox.medicine;

import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.illness.Afflictions.Aff;
import meatbox.industry.Industry;
import meatbox.pathogen.Profiles;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static meatbox.core.World.*;

/**
 * =============================================================================
 *  TREATMENTS  -  what medical technology does, disease by disease.
 * =============================================================================
 *  One line per use of a tech:
 *      r(tech, KIND, percent, DOCTOR?, "conditions, or a whole category")
 *
 *    PREVENT   cuts new cases by that percent (and how easily they spread)
 *    HEAL      cuts the daily harm and the deaths by that percent
 *    VACCINE   protects that percent of those vaccinated, for life
 *
 *  A row works while someone here can do the tech and it has what it runs on
 *  (Industry.works). DOCTOR rows reach only the share of people that
 *  physicians, hospitals and pharmacies serve (Structures.W_CARE, 0..100 %).
 *  For each condition the best row counts, they do not add up. The percents
 *  are round figures from trial and mortality literature, recalled, not looked
 *  up one by one [src~]; the reach of doctors is [tune].
 *
 *  Vaccination is once a month: every child over two months, and anyone else
 *  not yet done, up to the share the town reaches. Who refuses is fixed by
 *  their serial number, so nothing here draws random numbers and a world with
 *  no medical techs runs exactly as before.
 *
 *  Herbal remedies are apart: see Herbs, Healers and Care.
 */
public final class Treatments {
    private Treatments() {}

    public static final int PREVENT = 0, HEAL = 1, VACCINE = 2;
    static final String[] KIND = {"prevents", "treats", "vaccinates against"};

    public record Row(int tech, int kind, int pct, boolean doctor, String what, int[] conds) {}
    public static final List<Row> ALL = new ArrayList<>();

    private static void r(String tech, int kind, int pct, boolean doctor, String what) {
        List<Integer> ids = new ArrayList<>();
        for (String s : what.split(", ")) {
            if (s.startsWith("all ")) {
                int cat = Arrays.asList(Afflictions.CAT_NAME).indexOf(s.substring(4));
                if (cat < 0) throw new IllegalStateException("Treatments: no category " + s);
                for (Aff a : Afflictions.TABLE) if (a != null && a.cat == cat) ids.add(a.id);
            } else {
                Aff a = Afflictions.BY_NAME.get(s);
                if (a == null) throw new IllegalStateException("Treatments: no condition " + s);
                ids.add(a.id);
            }
        }
        ALL.add(new Row(Techs.get(tech).id, kind, pct, doctor, what, ids.stream().mapToInt(i -> i).toArray()));
    }

    private static final String BACTERIAL = "Pneumonia, Strep throat, Rheumatic fever, Cellulitis, Wound infection, Childbed fever, Newborn sepsis, "
        + "Meningitis, Syphilis, Latent syphilis, Congenital syphilis, Gonorrhoea, Osteomyelitis, Ear infection, Tooth abscess, Yaws, Anthrax, Diphtheria";
    private static final String BOWEL = "Gastroenteritis, Dysentery, Cholera, Typhoid fever, Paratyphoid fever, Hepatitis A, Giardiasis, Amoebic dysentery";

    static {
        if (meatbox.illness.Catalogue.SCURVY == null) throw new IllegalStateException();   // the catalogue of illnesses loads first
        // ---- hygiene ----
        r("soap",             PREVENT, 15, false, "Gastroenteritis, Dysentery, Childbed fever, Scabies, Impetigo, Wound infection, Conjunctivitis");
        r("germ_theory",      PREVENT, 40, false, BOWEL + ", Childbed fever, Neonatal tetanus, Wound infection, Newborn sepsis, Tuberculosis");
        r("refrigeration",    PREVENT, 15, false, "Gastroenteritis, Stomach cancer, Invasive salmonella");
        r("pesticides",       PREVENT, 70, false, "Malaria, Epidemic typhus, Plague, Dengue, Yellow fever, Zika, Visceral leishmaniasis, Sleeping sickness");
        // ---- the physician's craft before germs were known ----
        r("medicine_texts",   HEAL, 10, true,  "all Injury, Birth haemorrhage, Obstructed labour");
        r("pharmacy",         HEAL, 12, true,  "all Infectious, all Digestive");
        r("distilling",       PREVENT, 15, true, "Wound infection, Childbed fever, Tetanus");
        r("spectacles",       HEAL, 90, false, "Short sight, Presbyopia");
        // ---- surgery ----
        r("anaesthesia",      HEAL, 45, true,  "Appendicitis, Strangulated hernia, Obstructed labour, Bowel obstruction, Perforated ulcer, Uterine rupture");
        r("germ_theory",      HEAL, 60, true,  "Appendicitis, Strangulated hernia, Obstructed labour, Wound infection, Childbed fever, Crushed by tree, Buried by a falling house, Axe cut, Stab wound, Gunshot wound");
        r("xray",             HEAL, 45, true,  "Tuberculosis, Fall, Collapsed lung, Dislocated shoulder, Road injury, Fall from a tree");
        r("transfusion",      HEAL, 65, true,  "Birth haemorrhage, Bleeding ulcer, Axe cut, Crushed by tree, Buried by a falling house, Road injury, Gunshot wound, Stab wound, Mauled by a predator, Haemophilia, Uterine rupture");
        r("transfusion",      HEAL, 75, true,  BOWEL + ", Dehydration");       // the same drip gives salt water to those a bowel infection dries out [src~]
        r("incubator",        HEAL, 45, true,  "Premature birth, Birth asphyxia");
        r("mri",              HEAL, 50, true,  "Traumatic brain injury, Brain tumour, Ischaemic stroke, Multiple sclerosis, Subarachnoid haemorrhage");
        r("laser",            HEAL, 75, true,  "Glaucoma, Cataract, Macular degeneration, Kidney stone, Short sight");
        // ---- medicines ----
        r("aspirin",          HEAL, 25, false, "Heart attack, Ischaemic stroke, Rheumatic fever, Migraine, Tension-type headache, Influenza, Rheumatoid arthritis");
        r("insulin",          HEAL, 90, true,  "Type 1 diabetes, Type 2 diabetes, Gestational diabetes, Diabetic coma");
        r("sulfa",            HEAL, 55, true,  BACTERIAL + ", Dysentery, Urinary tract infection, Pyelonephritis");
        r("penicillin",       HEAL, 85, true,  BACTERIAL + ", Endocarditis, Gangrene, Leptospirosis, Lyme disease");
        r("streptomycin",     HEAL, 85, true,  "Tuberculosis, Plague, Typhoid fever, Paratyphoid fever, Epidemic typhus, Urinary tract infection, Pyelonephritis, "
                                             + "Chlamydia, Trachoma, Brucellosis, Whooping cough, Leprosy, Dysentery, Newborn sepsis, Pneumonia, Stomach ulcer");
        r("chemotherapy",     HEAL, 50, true,  "all Cancer, Acute lymphoid leukaemia, Acute myeloid leukaemia, Non-Hodgkin lymphoma, Myeloma");
        r("psychiatric_drugs", HEAL, 50, true, "Schizophrenia, Psychotic episode, Major depressive disorder, Bipolar disorder, Manic episode, Bipolar depression, "
                                             + "Generalised anxiety disorder, Panic disorder, Postpartum depression, Postpartum psychosis, Obsessive-compulsive disorder, Epilepsy");
        r("rehydration",      HEAL, 90, false, BOWEL + ", Dehydration");
        r("statins",          HEAL, 35, true,  "High blood pressure, Heart failure, Hypertensive heart disease, Angina, Peripheral artery disease");
        r("statins",          PREVENT, 35, true, "Heart attack, Ischaemic stroke, Intracerebral haemorrhage, Vascular dementia");
        // ---- inoculation and vaccines ----
        r("variolation",      VACCINE, 90, false, "Smallpox");
        r("vaccine",          VACCINE, 95, false, "Smallpox");
        r("toxoids",          VACCINE, 90, true,  "Diphtheria, Whooping cough");
        r("toxoids",          PREVENT, 90, true,  "Tetanus, Neonatal tetanus");
        r("polio_vaccine",    VACCINE, 95, true,  "Polio");
        r("mmr_vaccine",      VACCINE, 96, true,  "Measles, Mumps, Rubella");
        r("mrna",             VACCINE, 80, true,  "COVID-19, Influenza");
    }

    /** Does tech t do anything here? */
    public static boolean uses(int t) { for (Row r : ALL) if (r.tech == t) return true; return false; }

    /** "treats Tuberculosis, Plague (85 %)" for the catalogue. */
    public static String describe(int t) {
        StringBuilder sb = new StringBuilder();
        for (Row r : ALL) if (r.tech == t) sb.append(sb.length() == 0 ? "" : "; ").append(KIND[r.kind]).append(' ').append(r.what).append(" (").append(r.pct).append(" %)");
        return sb.toString();
    }

    /** % of the people that doctors and pharmacies reach. */
    public static int care(World w) { return Math.min(100, w.wBonus[Structures.W_CARE]); }

    /** Once a day; works monthly: what today's medicine does for each condition, then the vaccinations. */
    public static void day(World w) {
        if (w.day % 30 != 12) return;
        update(w);
        vaccinate(w);
    }

    /** World.tHarm / tPrevent: % of harm and of new cases left, by condition; null while nothing works. */
    static void update(World w) {
        w.tHarm = w.tPrevent = null;
        int care = care(w);
        for (Row r : ALL) {
            if (r.kind == VACCINE || !Industry.works(w, r.tech)) continue;
            int left = 100 - r.pct * (r.doctor ? care : 100) / 100;
            if (left >= 100) continue;
            if (w.tHarm == null) {
                w.tHarm = new int[Afflictions.COUNT]; w.tPrevent = new int[Afflictions.COUNT];
                Arrays.fill(w.tHarm, 100); Arrays.fill(w.tPrevent, 100);
            }
            int[] a = r.kind == HEAL ? w.tHarm : w.tPrevent;
            for (int c : r.conds) a[c] = Math.min(a[c], left);
        }
    }

    /** % of condition c's harm and deaths left under today's medicine (100 = no medicine for it). */
    public static int harm(World w, int c) { return w.tHarm == null ? 100 : w.tHarm[c]; }
    /** % of new cases of c left (100 = nothing prevents it). */
    public static int prevent(World w, int c) { return w.tPrevent == null ? 100 : w.tPrevent[c]; }

    /** The month's vaccinations. w.vacc[p] has a bit for each catching disease (Profiles.idx) p is protected from. */
    static void vaccinate(World w) {
        for (Row r : ALL) {
            if (r.kind != VACCINE || !Industry.works(w, r.tech)) continue;
            int reach = r.doctor ? 30 + care(w) * 65 / 100 : 60;             // [tune] % of people who get it
            for (int c : r.conds) {
                Profiles.Prof f = Profiles.of(c);
                if (f == null) continue;
                long bit = 1L << f.idx;
                for (int p = 0; p < w.popHi; p++) {
                    if (!w.alive[p] || (w.vacc[p] & bit) != 0 || w.age[p] < 60) continue;
                    int h = hash(w.serial[p], f.idx);
                    if (h % 100 < reach && h / 100 % 100 < r.pct) { w.vacc[p] |= bit; w.vaccinated++; }   // reached, and it took
                }
            }
        }
    }

    /** Is p protected from catching disease f by a vaccine? */
    public static boolean immune(World w, int p, Profiles.Prof f) { return (w.vacc[p] >>> f.idx & 1) != 0; }

    /** A fixed number 0..9999 for this person and disease. */
    private static int hash(int serial, int k) {
        int h = serial * 0x9E3779B1 ^ k * 0x85EBCA6B;
        h ^= h >>> 15; h *= 0xC2B2AE35; h ^= h >>> 13;
        return (h & 0x7FFFFFFF) % 10_000;
    }
}
