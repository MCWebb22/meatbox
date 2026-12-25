package meatbox.illness;

import meatbox.body.Genes;
import meatbox.body.Health;
import meatbox.core.Config;
import meatbox.core.World;
import meatbox.industry.Industry;
import meatbox.land.Hazards;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;
import static meatbox.core.World.*;

/**
 * =============================================================================
 *  RISK  -  the risk channels: how exposed a person is to each cause of illness.
 * =============================================================================
 *  A condition in the catalogue names the channels that raise or lower its
 *  risk, for example  .risk(CH_STRESS, 6)  or  .needs(CH_MOSQUITO).
 *  channel() answers "how much of this does person p have right now?" as
 *  0..10000. Health.mult turns those answers into the person's real risk.
 *
 *  Channels are read only when a roll needs them, so a long list costs
 *  nothing on days when nobody falls ill.
 *
 *  CH_ENV + E_xxx channels are the world switches in Config.ENV (mosquitoes,
 *  HIV, firearms...): 0 = absent from this world.
 *
 *  To add a channel: give it the next number below CH_ENV, add its case to
 *  channel(), and use it in a catalogue entry.
 */
public final class Risk {
    private Risk() {}

    public static final int CH_STRESS = 0, CH_ACE = 1, CH_MALNUT = 2, CH_COLD = 3, CH_IMMOBILE = 4, CH_BP = 5,
        CH_GLU = 6, CH_ATHERO = 7, CH_IMMUNO = 8, CH_PAIN = 9, CH_POSTPARTUM = 10, CH_PREGNANT = 11,
        CH_EARLYPREG = 12, CH_LATEPREG = 13, CH_SMOKE = 14, CH_TOBACCO = 15, CH_ALCOHOL = 16,
        CH_HEADINJ = 17, CH_M_AGE = 18, CH_M_AGE_DS = 19, CH_M_MALNUT = 20, CH_M_ALCOHOL = 21,
        CH_M_RUBELLA = 22, CH_M_SYPHILIS = 23, CH_M_HEPB = 24, CH_LABOUR = 25, CH_SEXACTIVE = 26,
        CH_LOWBMD = 27, CH_WATER = 28, CH_MOSQUITO = 29, CH_RODENTS = 30, CH_ANIMALS = 31,
        CH_VITD_DEF = 32, CH_IODINE_DEF = 33, CH_SALT = 34, CH_OBESE = 35, CH_FRAIL = 36,
        CH_LOWVISION = 37, CH_SUN = 38, CH_SICKLE_TRAIT = 39, CH_GENO_HD = 40, CH_OPIATES = 41,
        CH_G6PD = 42, CH_THAL_TRAIT = 43, CH_CROWDING = 44, CH_M_HIV = 45, CH_M_ZIKA = 46,
        CH_PROT_DEF = 47, CH_VITC_DEF = 48, CH_IRON_DEF = 49, CH_SUGAR = 50,   // 47-50: diet/Diet
        CH_PREDATORS = 51, CH_HEARTH = 52, CH_STEEP = 53, CH_ENV = 64;          // 51-53: land/Hazards
    // environment exposures from Config.ENV (0 = absent from this world)
    public static final int CH_AEDES = CH_ENV + E_AEDES, CH_SANDFLY = CH_ENV + E_SANDFLY, CH_TSETSE = CH_ENV + E_TSETSE,
        CH_TRIATOMINE = CH_ENV + E_TRIATOMINE, CH_SNAILS = CH_ENV + E_SNAILS, CH_PIGS = CH_ENV + E_PIGS,
        CH_DOGS_SHEEP = CH_ENV + E_DOGS_SHEEP, CH_BLACKFLY = CH_ENV + E_BLACKFLY, CH_CULEX = CH_ENV + E_CULEX,
        CH_RAW_FISH = CH_ENV + E_RAW_FISH, CH_COPEPODS = CH_ENV + E_COPEPODS, CH_SNAKES = CH_ENV + E_SNAKES,
        CH_DEEP_WATER = CH_ENV + E_DEEP_WATER, CH_SILICA = CH_ENV + E_SILICA, CH_COAL_DUST = CH_ENV + E_COAL_DUST,
        CH_ASBESTOS = CH_ENV + E_ASBESTOS, CH_COCAINE = CH_ENV + E_COCAINE, CH_AMPHETAMINE = CH_ENV + E_AMPHETAMINE,
        CH_CANNABIS = CH_ENV + E_CANNABIS, CH_HALLUCINOGENS = CH_ENV + E_HALLUCINOGENS,
        CH_SEDATIVES = CH_ENV + E_SEDATIVES, CH_INHALANTS = CH_ENV + E_INHALANTS, CH_CAFFEINE = CH_ENV + E_CAFFEINE,
        CH_GAMBLING = CH_ENV + E_GAMBLING, CH_HIV = CH_ENV + E_HIV, CH_EBOLA = CH_ENV + E_EBOLA,
        CH_SARS_COV_2 = CH_ENV + E_SARS_COV_2, CH_BLOOD_BORNE = CH_ENV + E_BLOOD_BORNE, CH_TICKS = CH_ENV + E_TICKS,
        CH_LIVESTOCK = CH_ENV + E_LIVESTOCK, CH_VEHICLES = CH_ENV + E_VEHICLES, CH_FIREARMS = CH_ENV + E_FIREARMS,
        CH_ELECTRICITY = CH_ENV + E_ELECTRICITY, CH_MEDICINE = CH_ENV + E_MEDICINE,
        CH_FILARIA = CH_ENV + E_FILARIA, CH_YAWS = CH_ENV + E_YAWS;

    private static final int COLLIERY = Structures.get("colliery").id, QUARRY = Structures.get("quarry").id, IRON_MINE = Structures.get("iron_mine").id,
        CAR = Techs.get("car").id, EV = Techs.get("ev").id;

    /** Is p the one who works at a building of this type? */
    private static boolean worksAt(World w, int p, int type) {
        int j = w.job[p];
        return j != NOBODY && w.bType[j] == type && w.bBuilt[j] > 0 && w.bWorker[j] == p;
    }

    /** Clamps v to 0..HP_MAX. */
    private static int clamp(long v) { return (int) Math.max(0, Math.min(HP_MAX, v)); }

    /** A person's exposure on one risk channel, 0..10000. Computed only when a roll needs it. */
    public static int channel(World w, Health h, int p, int ch) {
        int yrs = Config.years(w.age[p]);
        int mo = h.newbornCtx && w.livingMother(p) != NOBODY ? w.livingMother(p) : p;
        switch (ch) {
            case CH_STRESS:     return w.stress[p];
            case CH_ACE:        return Math.min(HP_MAX, w.ace[p] * 2500);
            case CH_MALNUT:     return clamp((5000L - Health.nutrition(w, p)) * 2);
            case CH_COLD:       return clamp((7000L - Health.exposure(w, p)) * 10000 / 7000);
            case CH_IMMOBILE:   return w.bed[p] ? (meatbox.medicine.Care.turned(w, p) ? 4000 : HP_MAX) : clamp((5000L - w.func[p * NFN + FN_MOBILITY]) * 2);
            case CH_BP:         return clamp((w.blood2[p * BLOOD2_N + B2_BP] - 120L) * 200);
            case CH_GLU:        return clamp((w.blood2[p * BLOOD2_N + B2_GLU] - 600L) * 5);
            case CH_ATHERO:     return HP_MAX - w.hp[p * NPARTS + VESSELS];
            case CH_IMMUNO:     return HP_MAX - Math.min(HP_MAX, w.immun[p]);
            case CH_PAIN:       return w.blood[p * BLOOD_N + B_PAIN];
            case CH_POSTPARTUM: return w.preg[p] < 0 && w.lastBirth[p] >= 0 && w.day - w.lastBirth[p] < 180 ? HP_MAX : 0;
            case CH_PREGNANT:   return w.preg[p] > 0 ? HP_MAX : 0;
            case CH_EARLYPREG:  return w.preg[p] > GESTATION_DAYS - 140 ? HP_MAX : 0;
            case CH_LATEPREG:   return w.preg[p] > 0 && w.preg[p] < 100 ? HP_MAX : 0;
            case CH_SMOKE:      return w.smokeNow;                               // industry/Industry: hearths, chimneys, coal smog
            case CH_TOBACCO:    return yrs >= 15 ? TOBACCO : 0;
            case CH_ALCOHOL:    return ALCOHOL;
            case CH_OPIATES:    return OPIATES;
            case CH_HEADINJ:    return w.headInj[p] > 0 ? HP_MAX : 0;
            case CH_M_AGE:      return clamp((Config.years(w.age[mo]) - 30L) * 1000);
            case CH_M_AGE_DS:   return clamp((long) (10000 * Math.pow(2, (Config.years(w.age[mo]) - 30) / 3.0) / 30));
            case CH_M_MALNUT:   return clamp((5000L - Health.nutrition(w, mo)) * 2);
            case CH_M_ALCOHOL:  return h.hasAff(mo, Catalogue.AUD.id) ? HP_MAX : 0;
            case CH_M_RUBELLA:  return (w.pregFlags[mo] & PF_RUBELLA) != 0 ? HP_MAX : 0;
            case CH_M_SYPHILIS: return (w.pregFlags[mo] & PF_SYPHILIS) != 0 || h.hasAff(mo, Catalogue.SYPH_L.id) ? HP_MAX : 0;
            case CH_M_HEPB:     return h.hasAff(mo, Catalogue.HEPB_C.id) ? HP_MAX : 0;
            case CH_LABOUR:     return w.labour[p];
            case CH_SEXACTIVE:  return yrs >= SEX_ACTIVE_MIN && yrs <= SEX_ACTIVE_MAX ? HP_MAX : 0;
            case CH_LOWBMD:     return HP_MAX - w.bmd[p];
            case CH_WATER:      return w.contam;                                 // land/Dirt: crowding, middens, herds, wells
            case CH_MOSQUITO:   return MOSQUITO;
            case CH_RODENTS:    return Math.max(RODENTS, w.rodents);           // land/Dirt: mice with grain, rats from Roman times
            case CH_ANIMALS:    return ANIMALS;
            case CH_VITD_DEF:   // little sun, or dark skin where the sun is weak (melanin slows vitamin D making) [src~ Jablonski 2010];
                                // liver, fat and milk in the diet make up part of it (diet/Diet)
                return Math.max(clamp(((HP_MAX - SUNLIGHT) + (long) Genes.skin(w, p) * (HP_MAX - UV) / HP_MAX / 3)
                                      * (HP_MAX - meatbox.diet.Diet.vitdDiet(w, p) / 2) / HP_MAX),
                                clamp((5000L - Health.nutrition(w, p))));
            case CH_PROT_DEF:   return meatbox.diet.Diet.protDef(w, p);
            case CH_VITC_DEF:   return meatbox.diet.Diet.vitcDef(w, p);
            case CH_IRON_DEF:   return meatbox.diet.Diet.ironDef(w, p);
            case CH_SUGAR:      return meatbox.diet.Diet.sugar(w, p);
            case CH_IODINE_DEF: return HP_MAX - IODINE;
            case CH_SALT:       return SALT;
            case CH_OBESE:      return OBESITY;
            case CH_FRAIL:      return clamp(7000L - w.func[p * NFN + FN_MOBILITY]);
            case CH_LOWVISION:  return clamp(7000L - w.func[p * NFN + FN_VISION]);
            case CH_SUN:        return (int) ((long) UV * (12000 - Genes.skin(w, p)) / 12000);   // dark skin shields [src~]
            case CH_SICKLE_TRAIT: return Genes.carrier(w, p, Genes.M_SICKLE) ? HP_MAX : 0;
            case CH_GENO_HD:    return Genes.affected(w, p, Genes.M_HD) ? HP_MAX : 0;
            case CH_G6PD:       return Genes.affected(w, p, Genes.M_G6PD) ? HP_MAX : 0;
            case CH_THAL_TRAIT: return Genes.carrier(w, p, Genes.M_THAL) ? HP_MAX : 0;
            case CH_M_HIV:      return h.hasAff(mo, CatalogueGbd.HIV.id) || h.hasAff(mo, CatalogueGbd.AIDS.id) ? HP_MAX : 0;
            case CH_M_ZIKA:     return (w.pregFlags[mo] & PF_ZIKA) != 0 ? HP_MAX : 0;
            case CH_CROWDING:   return clamp((w.popCount - 50L) * 50);          // 250 people = 10000 [tune]
            // accidents where the work is (land/Hazards)
            case CH_PREDATORS:  return Hazards.predators(w, p);
            case CH_HEARTH:     return Hazards.hearth(w, p);
            case CH_STEEP:      return Hazards.steep(w, p);
            case CH_DEEP_WATER: return Hazards.deepWater(w, p);
            case CH_SNAKES:     return Hazards.snakes(w, p);
            case CH_LIVESTOCK:  return Hazards.livestock(w, p);
            // what later techs bring with them (industry)
            case CH_COAL_DUST:  return Math.max(ENV[E_COAL_DUST], worksAt(w, p, COLLIERY) ? 8000 : 0);
            case CH_SILICA:     return Math.max(ENV[E_SILICA], worksAt(w, p, QUARRY) || worksAt(w, p, IRON_MINE) ? 5000 : 0);
            case CH_VEHICLES:   return Math.max(ENV[E_VEHICLES], Industry.works(w, CAR) || Industry.works(w, EV) ? 6000 : 0);
            case CH_ELECTRICITY: return Math.max(ENV[E_ELECTRICITY], w.supply[meatbox.industry.Goods.POWER] ? 3000 : 0);
            default: return ch >= CH_ENV && ch < CH_ENV + NENV ? Config.ENV[ch - CH_ENV] : 0;
        }
    }
}
