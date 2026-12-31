package meatbox.core;

/**
 * =============================================================================
 *  CONFIG  -  every tuning number in one place.
 * =============================================================================
 *  Started as section 1 of meatbox.asm; from v0.2 on it has grown past it.
 *  Labels: [src] sourced, [src~] loosely sourced, [tune] chosen to make it
 *  behave, [guess] no source yet.
 *
 *  Units used everywhere in Meatbox:
 *    - HP and most blood values: 0..10000 = 0..100.00 %   (1 unit = 0.01 %)
 *    - Temperature: hundredths of a degree C  (3700 = 37.00 C)
 *    - Chances ending in _P32: out of 2^32 (4,294,967,296), so they can be
 *      compared directly with one 32-bit random number. 2^32 / 40 = "1 in 40".
 *
 *  "static final" = a constant: Java pastes the value in wherever it's used,
 *  exactly like NASM's "equ". It costs nothing at run time.
 */
public final class Config {
    private Config() {}                     // nobody makes a Config object

    // --- population & world ------------------------------------------------
    public static final int MAX_POP    = 4096;     // hard cap (arrays are fixed-size)
    public static final int MAP_W      = 64;       // tile index = y * 64 + x
    public static final int MAP_H      = 24;
    public static final int MAP_SIZE   = MAP_W * MAP_H;
    public static final int START_POP  = 40;
    public static final int HP_MAX     = 10000;    // 100.00 %
    public static final int NSLOTS = 20;       // conditions carried at once (chronic ones pile up with age); at most 32 (Health uses an int bit mask)
    public static final int USABLE_HP  = 2500;     // a part under 25 % can't be used

    // --- ageing --------------------------------------------------------------
    // Ageing organs lose (years - onset)^2 >> SEN_SHIFT HP per day.
    public static final int SEN_ONSET  = 55;       // +- 8 by personal constitution
    public static final int SEN_SHIFT  = 4;        // >> 4 = divide by 16

    // --- bloodstream ------------------------------------------------------------
    public static final int VOL_REGEN      = 120;  // blood rebuilt per day (1.2 %)
    public static final int VOL_DEATH      = 5000; // under 50 % volume = death
    public static final int PERF_OK        = 5500; // O2 delivery under 55 % hurts organs
    public static final int PATH_GROWTH_SH = 4;    // infection grows by load/16 per day
    public static final int IMMUNE_CLEAR   = 350;  // infection cleared per day (adult)
    public static final int SEPSIS_T       = 3000; // infection above this hurts organs
    public static final int WASTE_GEN      = 150;  // toxins made per day
    public static final int UREMIA_T       = 4000; // toxins above this hurt organs
    public static final int HEAT_T         = 4100; // above 41.00 C the brain cooks

    // --- pain & behaviour -------------------------------------------------------
    public static final int PAIN_SHIFT     = 6;    // pain = sum(missing HP * weight) >> 6
    public static final int PAIN_AFF_SCALE = 40;   // each affliction's pain value x 40
    public static final int PAIN_WORK      = 5000; // 50 % pain+: won't chop
    public static final int PAIN_BED       = 8000; // 80 % pain+: bedridden
    public static final int BED_PERF       = 6000; // O2 delivery under 60 %: bedridden
    public static final int BED_TEMP       = 3950; // 39.5 C+: bedridden
    public static final int OLD_AGE_YEARS  = 50;   // unexplained organ failure = "Old age"
    public static final int SERIOUS_SEV    = 30;   // dot+bleed+sepsis needed to be blamed

    // --- reproduction --------------------------------------------------------------
    public static final int  FERTILE_MIN     = 16;
    public static final int  FERTILE_MAX     = 44;
    public static final long CONCEIVE_P32    = 4294967296L / 250;  // daily chance: ~6 months to conceive once fertile [src~ fecundability ~0.15/cycle, Wood 1994]
    public static final int  GESTATION_DAYS  = 270;
    public static final int  POSTPARTUM_DAYS = 730;                // breastfeeding pause

    // --- behaviour -------------------------------------------------------------------
    public static final int  CHOP_AGE    = 14;
    public static final long CHOP_P32    = 4294967296L / 3;      // [tune] while wood is needed: 1 day in 3
    public static final int  FOLLOW_AGE  = 4;      // toddlers stay with mother
    public static final int  CHILD_AGE   = 10;     // under this, KIDS multipliers apply
    public static final int  SPREAD_DIST = 2;      // contagion reach in tiles

    // --- trees (land/Trees) ---------------------------------------------------------------
    // A tile ticks about 7.6 times a year (32 random tiles a day out of 1536) for seeding
    // and for stumps; the wood itself grows every month (WOOD_ in the LAND section).
    public static final int  TREE_TICKS    = 32;                   // random tiles per day
    public static final long SEED_P32      = 4294967296L / 8;
    public static final long ROT_P32       = 4294967296L / 8;      // stump decides in ~1 yr
    public static final int  COPPICE_PCT   = 75;                   // [tune] stumps that resprout (most hardwoods do)
    public static final long RAIN_P32      = 4294967296L / 300;    // [tune] long-distance seed: ~2.5 %/yr per open tile

    // --- climate (all temperatures in hundredths of a degree C) --------------------------
    // A cool temperate climate: mean 8 C, coldest around 20 Jan (-5 C), warmest ~21 C.
    public static final int CLIM_MEAN      = 800;   // [tune] roughly central Europe / New England
    public static final int CLIM_AMP       = 1300;  // [tune]
    public static final int CLIM_COLD_DAY  = 20;    // day of year of the coldest mean
    public static final int WEATHER_KEEP   = 7;     // weather anomaly keeps 7/8 of itself per day
    public static final int WEATHER_KICK   = 400;   // +-4 C daily kick -> anomaly sd ~ 4.8 C  [tune]
    public static final int GDD_BASE       = 500;   // [src] plants grow above ~5 C (growing degree days)

    // --- food (kcal) -------------------------------------------------------------------------
    // One tile ~ 0.25 km2 (map ~ 32 x 12 km). Yields are what foragers can harvest per tile
    // per year; tuned so the whole map feeds a few hundred people (~1-1.5 per km2, the
    // rich end of recorded forager densities).
    public static final int[] FORAGE_YIELD = {      // [tune] kcal per tile per year, by tile state
        200_000,   // grass: roots, seeds, grazing game
        220_000,   // seed (new growth)
        260_000,   // sapling: berries, browse game (forest edge is richest)
        260_000,   // young trees
        150_000,   // mature forest: nuts, game; little understorey
        220_000,   // stump / clearing
        120_000,   // river: fish, eels, waterfowl, cattail roots  [guess]
        0,         // field: no wild food; the crop is counted apart (land/Farming)
        0,         // orchard: the fruit is counted apart (land/Farming)
    };
    public static final int FORAGE_FLOOR_PCT = 15;  // [tune] share of yield spread over the year (hunting)
    public static final int FORAGE_CAP_PCT   = 30;  // [tune] most standing food a tile holds (% of yield)
    public static final int FORAGE_DECAY_SH  = 8;   // standing food rots 1/256 per day
    public static final int HARVEST_MIN = 75, HARVEST_RNG = 50;  // [tune] yearly luck: 75..125 %
    public static final int FAMINE_YEAR_IN   = 12;  // [tune] 1 year in 12 is a bad one...
    public static final int FAMINE_PCT       = 55;  // ...at 55 % of normal

    public static final int GATHER_AGE    = 5;      // [src] Hadza children forage from ~4-5 (Blurton Jones et al. 1989; Crittenden et al. 2013)
    public static final int CAMP_AGE      = 5;      // [src~] children help about camp from ~5 (Kramer 2005)
    public static final int CAMP_GATHER   = 400;    // [guess] kcal of greens and roots a camp-work day picks near camp
    public static final int CAMP_KEEP_MAX_PCT = 50; // [guess] food processing at camp makes the store keep up to 50 % longer
    public static final int GATHER_ADULT  = 8000;   // [tune] kcal a healthy adult brings in per day
    public static final int STORE_DAYS    = 120;    // gather while the store holds less than this
    public static final int STORE_SPOIL   = 800;    // stores lose 1/800 per day (dried, smoked) [tune]
    public static final int START_STORE_DAYS = 150; // the sim starts on 1 Jan, so give a winter's worth
    public static final int RATION_DAYS   = 30;     // [tune] under 30 days left, rations shrink to stretch it
    public static final int RATION        = 2400;   // "one person-day" for store bookkeeping

    // daily need, kcal  [src] roughly FAO/WHO 2004 energy requirements, active lifestyle
    public static final int NEED_INFANT = 700, NEED_1_3 = 1100, NEED_4_8 = 1500, NEED_9_13 = 2000,
                     NEED_TEEN = 2500, NEED_F = 2300, NEED_M = 2800;
    public static final int NEED_PREG   = 300;      // [src] 3rd-trimester-ish average
    public static final int NEED_NURSE  = 500;      // [src] lactation ~500 kcal/day
    public static final int NEED_COLD_PCT = 2;      // [tune] +2 % need per degree of cold (shivering)
    public static final int NEED_THRIFT_PCT = 20;   // [src~] starving bodies burn up to 20 % less
                                             //   (Minnesota Starvation Experiment)
    // Short rations are not shared equally: each person has a random "standing" r in 0..1
    // (kin, status, luck), and gets  clamp(2 * share - r)  of their need. Hard times hit the
    // low-standing first, which leaves enough for the rest to live through it.  [tune]
    public static final int ORPHAN_MILK_PCT = 50;   // [tune] motherless infants get half the good of food

    // --- energy reserve ("fat"), 0..10000 = 0..100 % of a healthy reserve ----------------------
    public static final int FAT_START   = 8000;
    public static final int FAT_NEWBORN = 6000;
    public static final int RES_ADULT = 35, RES_CHILD = 20, RES_TODDLER = 12, RES_INFANT = 8;  // [src~] days
        // a healthy adult survives ~45-70 days of no food (reserve, then ~30 days of wasting)
    public static final int REFEED_PCT  = 25;       // below a full reserve, eat 25 % extra to rebuild...
    public static final int REFEED_EFF  = 70;       // ...at 70 % efficiency
    public static final int FAT_IMMUNE  = 5000;     // under 50 %: immune clearing falls (to 40 % at zero)
    public static final int FAT_HEAL    = 3000;     // under 30 %: healing slows (to 25 % at zero)
    public static final int FAT_FERTILE_HI = 5000, FAT_FERTILE_LO = 2000;  // [src~] famine amenorrhoea
    public static final int STORE_FERTILE_PCT = 50; // [tune] store under 50 % of target: fewer conceptions
    public static final int RETURN_LEAN_HI = 90, RETURN_LEAN_LO = 65;  // [tune] foraging return %:
        // lean times start when gatherers find under 90 % of what they look for, and are at their worst at 65 %.
        // They no longer hold back conception (that made births ~7 years apart; real foragers' are 3-4):
        // they weaken children under LEAN_CHILD_YEARS, whose immune strength falls by up to LEAN_CHILD_IMMUNE_PCT.
        // Stands in for the mild underfeeding of weanlings that makes common infections deadly:
        // most child deaths that malnutrition adds come from mild-to-moderate cases [src~ Pelletier 1995, Bull WHO 73:443].
    public static final int LEAN_CHILD_YEARS = 10;       // [tune] weanlings and young children; Pelletier's data are under 5, older children share in it
    public static final int LEAN_CHILD_IMMUNE_PCT = 60;  // [tune] chosen so ~55 % of forager children reach 15 (real 45-66, Gurven & Kaplan 2007)
    public static final int LEAN_NURSE_PCT = 25;         // [tune] at the leanest, the nursing pause stands still on up to 25 % of days: hard-working,
        // thinly fed mothers take longer to conceive again [src~ Ellison 2001; Valeggia & Ellison 2009]
    public static final int FAT_WASTING = 1000;     // under 10 %: the body eats its own organs
    public static final int FAT_BED     = 500;      // under 5 %: too weak to get up
    public static final int FAT_MILK    = 2000;     // mother under 20 %: milk dries up in proportion
    public static final int FAT_HUNGER_PAIN = 3000; // hunger pain under 30 %

    // --- cold & firewood ---------------------------------------------------------------------
    // (v0.5: the old SHELTER_BONUS of +8 C is now the house's warmth plus the clothes', see WATER, SHELTER below)
    public static final int COLD_COMFORT  = 1200;   // [tune] below 12 C (sheltered, clothed) the body cools
    public static final int COLD_K_ADULT  = 25;     // [tune] core drops 0.25 C per degree of cold
    public static final int HYPO_T        = 3500;   // [src] hypothermia below 35 C
    public static final int HYPO_BED_T    = 3200;   // [src] moderate hypothermia: confused, can't work
    public static final int HYPO_HEART_T  = 3000;   // [src] below ~30 C the heart goes into arrhythmia
    public static final int BURN_COOK     = 3;      // [tune] hundredths of a load per person per day
    public static final int BURN_HEAT     = 1;      // [tune] ... plus this per degree C of cold
    public static final int CHOP_YIELD    = 12;     // [tune] loads of firewood from one day of chopping
    public static final int WOOD_TARGET   = 8;      // chop while stock < 8 loads per person (~half a year)

    // =====================================================================================
    //  MIND: needs -> goal -> action  (Mind.java)   [guess] = first-pass tuning, not sourced
    // =====================================================================================
    public static final int  HOME_R        = 8;    // idle people drift back inside this range
    // urges are 0..255. Forage vs chop is a lottery weighted by urge squared; the
    // goal already in hand gets a bonus so people finish what they started.
    public static final int  URGE_MIN      = 24;   // [guess] below this nothing is pressing: idle
    public static final int  STICKY        = 24;   // [guess] bonus for the goal already in hand
    public static final int  PASTIME_MIN   = 24;   // [tune] urge (0..255) at which a free day goes to socialising or exploring instead of idling
    public static final int  FAT_OK        = 7000; // [guess] own reserve under this sharpens the food urge
    public static final int  WARM_OK       = 8000; // [guess] own warmth under this sharpens the wood urge
    // tiredness (mind slot M_TIRED, 0..255)
    public static final int  TIRED_DAY     = 6;    // [guess] being up and about
    public static final int  TIRED_STEP    = 2;    // [guess] per tile walked
    public static final int  TIRED_WORK    = 16;   // [guess] a day of chopping or gathering
    public static final int  SLEEP_RECOVER = 12;   // [guess] a normal night
    public static final int  REST_RECOVER  = 48;   // [guess] a whole day off (or in bed)
    public static final int  SEEK_REST     = 150;  // [guess] tired enough to want a day off
    public static final int  EXHAUSTED     = 230;  // must rest, whatever else is going on
    public static final int  REST_DONE     = 40;
    public static final int  LOW_ENERGY    = 5000; // [guess] PSY_ENERGY under this: tiredness builds faster...
    public static final int  LOW_ENERGY_DIV = 500; // [guess] ...by up to 5000/500 = +10 a day at zero energy
    public static final int  EXHAUST_STRESS = 20;  // [guess] w.stress added per exhausted day
    public static final int  WALK_STEPS    = 6;    // [guess] tiles a day when heading somewhere (~3 km)

    // tile states
    public static final byte T_GRASS = 0, T_SEED = 1, T_SAPLING = 2, T_YOUNG = 3,
                      T_TREE = 4, T_STUMP = 5, T_WATER = 6, T_FIELD = 7, T_ORCHARD = 8;
    public static final int NTILE = 9;

    // =====================================================================================
    //  WATER, SHELTER, CRAFTING, TECHNOLOGY  (build/: Water, Settlement, Crafting, Research)
    // =====================================================================================
    // --- needs come in order: water first, then food, then shelter (Mind.choose) ---------
    public static final int  WATER_MET_DAYS = 1;    // [guess] camp water for a day: water is "met"
    public static final int  FOOD_MET_DAYS  = 30;   // [guess] a month of food in store: food is "met", shelter work can start
    public static final int  TIER_WATER = 4, TIER_FOOD = 2;   // [guess] lottery weight x4 / x2 over shelter jobs
    // --- water ---------------------------------------------------------------------------
    // Drinking water a day, mL [src] IOM 2004 adequate intake from drinks (food gives ~20 % more)
    public static final int DRINK_1_3 = 900, DRINK_4_8 = 1200, DRINK_9_13 = 1800, DRINK_TEEN = 2300,
                            DRINK_F = 2200, DRINK_M = 3000;
    public static final int DRINK_PREG = 300, DRINK_NURSE = 700;  // [src] IOM 2004
    public static final int DRINK_HOT_PCT = 5;      // [src~] +5 % per degree over 25 C
    public static final int DRINK_WORK_PCT = 25;    // [src~] a day of heavy work
    public static final int DRY_DAYS_ADULT = 4, DRY_DAYS_CHILD = 2;  // [src~] no water at all: death in ~3-5 days (sooner in heat, children)
    public static final int HYD_THIRST = 9000;      // [src~] ~1-2 % body water lost: thirst, worse work
    public static final int HYD_BED    = 4000;      // [src~] ~6-8 %: too weak and dizzy to work
    public static final int HYD_DAMAGE = 2000;      // [src~] ~10 %+: kidneys and brain start to fail
    public static final int WATER_AGE  = 7;         // [src~] children fetch water young (UNICEF/WHO JMP)
    public static final int WATER_TRIPS_TILES = 24; // [guess] walking budget for water trips in a day, tiles there and back (~12 km)
    public static final int WATER_STORE_DAYS = 3;   // fetch while the camp holds less than this
    // --- shelter -----------------------------------------------------------------------
    public static final int HOMELESS_WARMTH = 150;  // [guess] a windbreak and the fire: +1.5 C
    public static final int BUILD_AGE = 12, CRAFT_AGE = 10;   // [src~] children help build and craft
    public static final int SITE_MAX = 60;          // buildings on one tile (a tile is 500 x 500 m) before the next
    public static final int MAX_BUILD = 1024;       // buildings standing at once
    public static final int WORKPLACE_SERVES = 200;  // [src~] people one tradesman's shop serves (medieval towns: a smith or
                                                     // baker per ~100-500); a growing town builds another of the same kind
    // --- materials ----------------------------------------------------------------------
    public static final int HIDE_KCAL = 200_000;    // [src~] a red deer gives ~75,000 kcal; ~40 % of wild food is game
    public static final int BONE_KCAL = 100_000;
    public static final int[] GATHER_MAT = {0, 4, 8, 0, 0, 6, 1};   // [guess] loads a day: -, stone, fibre, -, -, clay, ore
    // --- technology --------------------------------------------------------------------
    public static final int START_YEAR = Integer.getInteger("meatbox.start", -20_000);  // calendar year the world starts in
    // Know-how lives in people (meatbox.knowledge). There is no clock: a tech is known while
    // someone alive here can do it, found by trying, taught to others, lost with its last holder.
    public static final int INVENT_PCT = Integer.getInteger("meatbox.invent", 100);   // % of the invention rate below (all runs)
    public static final double INVENT_RATE = 0.002; // [tune] inventions per curious adult-year, for a tech of difficulty 1
                                                     // (difficulty = Know.HARD; every age is Scholars.GROWTH times faster than the last)
    public static final int NEED_GAIN_PCT = 300;     // [guess] dire need (no food, no water, freezing) multiplies tinkering by up to 4
    public static final int KNOW_MIN = 15;           // [guess] skill (0..100) below which they cannot do it yet
    public static final int LEARN_KID_PCT10 = 40, LEARN_YOUNG_PCT10 = 10, LEARN_OLD_PCT10 = 3;   // [guess] tenths of % a day:
                                                     // children 3-14, people 15-29, 30+ pick up something from someone
    public static final int COPY_MIN_PCT = 60, COPY_MAX_PCT = 105;   // [src~ Henrich 2004] a copy is mostly worse than the model, now and then better
    public static final int PRACTICE = 4;            // [guess] skill gained a year by an adult who can already do it
    public static final int VISIT_PCT = 15;          // [guess] chance a trading visit passes on each thing one side knows and the other does not
    public static final int BAND_SHARE_PCT = 3;      // [guess] same, between two neighbouring bands, each month
    public static final int SHARE_NEAR_KM = 30;      // [guess] bands this close on foot share at the full rate; farther, less, to nothing at Bands.reachKm
    public static final int FARM_TAKEUP_PCT = 10;    // [tune] % of that rate at which foragers take up farming from neighbours (slow: Zvelebil 1986), tuned so farming spreads ~1 km/yr

    // =====================================================================================
    //  NEIGHBOURS  (society/Neighbours: marriage, families joining, trade, shared know-how)
    // =====================================================================================
    // Foragers live in bands of ~25-50 inside a "tribe" of ~500 that marry between bands
    // [src~ Marlowe 2005; Hill et al. 2011: most band-mates are not kin]. The sim keeps
    // bodies only for our band; the neighbours are a head count each.
    public static final int NEIGHBOURS = 3;          // [guess] bands within a few days' walk (at the start)
    public static final int MAX_BANDS = 64;          // band slots: new bands split off, old ones die out (society/Bands)
    public static final int BAND_MIN = 20, BAND_MAX = 60;   // [src~] forager band sizes (start between these)
    public static final int BAND_GROWTH_PCT = 2;     // [guess] a neighbour band's yearly drift toward BAND_MAX/2..BAND_MAX
    public static final int MARRY_PER_100 = 1;       // [src~] ~2 people in 100 marry a year (crude rate ~1 %), about half to another band
    public static final int MARRY_MIN = 16, MARRY_MAX = 30;   // ages that marry out or in
    public static final int FUSE_POP = 30;           // [src~] a band under this asks to join kin elsewhere...
    public static final int FUSE_MONTH_PCT = 15;     // [guess] ...and a family arrives in a given month with this chance
    public static final int FORGET_POP = 40, FORGET_PCT = 30;   // [guess] under 40 minds in contact, a 30 % yearly chance to lose the newest skill
    public static final int CONTACT_PCT = 25;        // [src~ Henrich 2004] neighbours count this much toward the tech clock
    public static final int TRADE_MONTH_PCT = 50;    // [guess] a trading visit in a given month
    public static final int TRADE_LOADS = 20;        // [guess] most loads of one material a visit brings
    public static final int TRADE_KCAL = 5_000;      // [guess] food paid per load when there are no hides or bones to spare

    // =====================================================================================
    //  HUNTING  (land/Game: wild animals per place; Mind goal G_HUNT)
    // =====================================================================================
    public static final int HUNT_AGE = 14;           // [src~] boys join hunts in their teens (Hadza, !Kung)
    public static final int HUNT_SHARE_M = 100, HUNT_SHARE_F = 35;   // [src~] % of the food urge that turns to hunting:
        // most large game is hunted by men, but women hunt too (Agta, Martu; Anderson et al. 2023)
    public static final double HUNT_MIN_KG = 1;      // [guess] smaller animals are snared with the gathering (forage floor)
    public static final int HUNT_PCT = 30;           // [tune] chance a hunter-day kills, at full density with stone spears
    public static final int HUNT_FULL_KG = 6_000;    // [tune] kg of quarry in a place (16 km2) for full success and a full urge
    public static final double HUNT_SMALL_KG = 6;    // [guess] a day's catch of small animals (several hares or birds)
    public static final int MEAT_PCT = 50;           // [src~] edible share of live weight (deer ~50-55 %)
    public static final int KCAL_PER_KG = 1500;      // [src~] lean wild meat and fat, USDA venison 1,200-1,600
    public static final double HIDE_MIN_KG = 10;     // [guess] a hide worth tanning
    public static final int BONE_KG = 50;            // [guess] one load of bone per 50 kg of animal
    public static final int HURT_DANGEROUS_PCT = 2, HURT_DEADLY_PCT = 5;   // [guess] a kill of a boar, aurochs or bear hurts the hunter

    // =====================================================================================
    //  FARMING  (land/Farming: fields near the camp, herds; Mind goal G_FARM)
    // =====================================================================================
    public static final int FARM_AGE = 10;           // [src~] children weed, scare birds, herd goats
    public static final int FIELD_HA_PER_PERSON = 5; // [src~] tenths of a hectare: ~0.5 ha of grain per person (Neolithic)
    public static final int WORK_DAYS_HA = 40;       // [src~] hoe, sow, weed, reap, thresh: 30-60 person-days per ha
    // yields and kcal of each crop are in tech/Crops (the rotation of the year's best field crops)
    public static final int SOW_DAY = 75, HARVEST_DAY = 220;   // [src~] mid-March sowing, early-August harvest
    public static final int STRAW_LOADS_HA = 10;     // [guess] fuel loads of straw, chaff and dung a cropped hectare gives a year
    public static final int FIELD_RADIUS = 6;        // [src~] tiles (3 km): farmers rarely walk further to their fields (Chisholm 1968)
    public static final int HEAD_PER_HERDER = 100;   // [src~] one herder (often a child) minds ~30-150 sheep and goats (counted in 50 kg animals)
    public static final int HERD_START = 4;          // the first few animals of a newly kept species
    public static final int HERD_LOSS_PCT = 10;      // [guess] monthly loss of an untended herd (wolves, straying)
    // gardens, orchards, fibre and trade crops (hundredths of a hectare a person; land/Farming)
    public static final int GARDEN_HA100 = 2;        // [src~] ~200 m2 of kitchen garden a person (cottage gardens)
    public static final int GARDEN_WORK_X = 3;       // [src~] a garden takes ~3x the work of a field a hectare (digging, watering, weeding)
    public static final int FIBRE_HA100 = 1;         // [src~] ~100 m2 of flax a person: a shirt and some cord a year
    public static final int FIBRE_KG_LOAD = 20;      // [guess] kg of dressed fibre in one load of the fibre stock
    public static final int GOODS_HA100 = 1;         // [guess] dye, oil and medicine plots for trade
    public static final int GOODS_KG_LOAD = 20;      // [guess] kg of dye, oil or dried herbs in one trade load
    public static final int ORCHARD_HA100 = 2;       // [src~] ~200 m2 of orchard a person (a few trees a household)
    public static final int ORCHARD_PLANT_DAYS = 60; // [guess] person-days to dig, plant, stake and fence a hectare of trees
    public static final int ORCHARD_YEARS = 5;       // [src~] years before planted fruit trees bear (apple 3-8, walnut 10+)
    public static final int ORCHARD_DAY = 260;       // [src~] mid-September: apples, pears, grapes, nuts

    // =====================================================================================
    //  LAND  (land/Terrain, Soil, Trees, Camp): hills and rivers, soil, woodland, moving camp
    // =====================================================================================
    // terrain, made once from the world's seed (Terrain.generate)
    public static final int RELIEF_M      = 260;     // [guess] hills: tallest rise above the valleys, m (lowland Europe)
    public static final int BASE_M        = 60;      // [guess] lowest ground, m above the sea
    public static final int RIVER_PCT     = 4;       // [guess] share of tiles that are river (a 500 m tile with a stream in it)
    public static final int RIVER_MIN_FLOW = 12;     // [guess] a stream needs at least 12 tiles (3 km2) draining into it
    public static final int LAKE_M        = 4;       // [guess] a hollow at least 4 m deep holds a lake...
    public static final int LAKE_PCT      = 2;       // [guess] ...and lakes cover at most 2 % of the map (the rest were drained by their rivers)
    public static final int LAPSE         = 65;      // [src] air cools 0.65 C per 100 m of height (standard lapse rate)
    public static final int[] FOREST_PCT  = {0, 0, 30, 35, 45, 60, 40, 15};   // [guess] start as forest, by Terrain.G_
    public static final int[] SOIL_PCT    = {0, 0, 65, 100, 85, 60, 50, 25};  // [src~] fertility of the ground kinds (alluvium best, crags worst)
    public static final int[] WOOD_PCT    = {0, 0, 50, 90, 100, 90, 70, 30};  // [src~] old-forest wood each ground kind carries, % of WOOD_CAP
    // soil (Soil): fertility 0..SOIL_FULL; yields scale by soil / SOIL_REF
    public static final int SOIL_FULL     = 10000;
    public static final int SOIL_REF      = 8500;    // the soil the crop yields in tech/Crops were measured on (good lowland)
    public static final int SOIL_FLOOR_PCT = 35;     // [src~] cropping without manure runs soil down toward ~35 % (Rothamsted Broadbalk unmanured plots)
    public static final int FIELD_DRAIN_PCT = 12;    // [src~] each harvest takes 12 % of what is above that floor: yields halve in ~6 years (swidden plots are left after 2-5)
    public static final int SOIL_REST_PCT = 60;      // [src~] a field under 60 % of what the ground can hold is left to fallow, if better ground is near
    public static final int[] SOIL_BACK   = {6, 7, 8, 9, 10, 5, 0, 0, 3};   // [src~] % of the gap to soilMax restored a year under each tile state (bush fallow ~15-20 yr)
    public static final int ERODE_PCT     = 2;       // [src~] % of soilMax a tilled hillside or upland field loses a year (USLE-scale losses)
    public static final int SILT_PCT      = 2;       // [src~] % of SOIL_FULL a floodplain gains a year from silt; three times that in a flood year
    public static final int ASH_PCT       = 10;      // [src~] burning cleared woodland puts back 10 % of SOIL_FULL (slash and burn)
    // rain: a slow wobble from year to year (Soil.year)
    public static final int RAIN_KEEP     = 50;      // [guess] % of last year's departure from normal that carries over (dry spells run in years)
    public static final int RAIN_SD       = 18;      // [src~] year-to-year rainfall varies ~15-20 % in temperate Europe
    public static final int FLOOD_RAIN    = 125;     // a year this wet floods the floodplain
    // woodland (Trees): standing wood in loads (~40 kg, a head-load)
    public static final int WOOD_CAP      = 75_000;  // [src~] 25 ha x ~120 t/ha of burnable wood in old temperate forest
    public static final int WOOD_GROW_MIN = 8, WOOD_GROW_PEAK = 30;   // [src~] per mille of WOOD_CAP a year: young stands ~0.8 %, mid-age ~3.8 % (~3-5 t/ha/yr)
    public static final int COPPICE_START = 40;      // [src~] stools regrow as fast as a 40 %-stocked stand: poles in ~8-12 years
    public static final int FELL_FLOOR    = 15;      // a tile felled under 15 % of WOOD_CAP is cleared (a stump field)
    public static final int MANAGED_FLOOR = 30;      // with coppice rotation the cutters stop at 30 % and keep the stools
    // camp (Camp): carrying home costs walking, so the land near the camp counts most
    public static final int CARRY_FREE    = 4;       // [src~] tiles (2 km): food from closer comes home whole
    public static final int CARRY_FALL    = 5;       // % less per tile beyond that...
    public static final int CARRY_MIN     = 30;      // ...down to 30 % (a day mostly spent walking; ~10 km foraging radius, Kelly 1995)
    public static final int WOOD_CARRY_FREE = 2, WOOD_CARRY_FALL = 12, WOOD_CARRY_MIN = 20;   // [src~] wood is heavy: 1 km, then fast falling
    public static final int CAMP_R        = 10;      // tiles around a site that count when judging it
    public static final int MOVE_GAIN_PCT = 35;      // [guess] a mobile band moves when a site looks 35 % better...
    public static final int HOUSE_GAIN_PCT = 50;     // [guess] ...up to 50 % more when everyone lives in huts too heavy to carry...
    public static final int SETTLED_GAIN_PCT = 150;  // [guess] ...and a village with fields only when 150 % better
    public static final int MOVE_MIN_DAYS = 90;      // [src~] foragers in temperate lands move a few times a year (Binford 1980; Kelly 1995)
    public static final int PORTABLE_LABOUR = 8;     // homes that take at most 8 person-days to put up are carried or rebuilt; the rest are left

    public static final int SEX_F = 0, SEX_M = 1;

    // --- health: the world around the body ([hook] = knobs for experiments) -------------
    // Exposures a society or place sets, 0..10000. Several illnesses NEED one to exist
    // at all (no alcohol = no alcohol use disorder). Change these to model a different
    // place or era; the defaults are a pre-modern temperate village [guess].
    public static final int ALCOHOL       = 0;      // [hook] how available alcohol is
    public static final int OPIATES       = 0;      // [hook] opium / other addictive drugs
    public static final int TOBACCO       = 0;      // [hook] share of adults smoking tobacco
    public static final int INDOOR_SMOKE  = 4000;   // [guess] open hearths, no chimney
    public static final int SALT          = 3000;   // [hook] 5000 = modern salt intake (hypertension x1)
    public static final int OBESITY       = 0;      // [hook] until the food model tracks body fat type
    public static final int WATER_CONTAM  = 3000;   // [guess] stream water, no sewage system
    public static final int MOSQUITO      = 0;      // [hook] malaria vectors (0 = temperate)
    public static final int RODENTS       = 0;      // [hook] plague-carrying rats and fleas
    public static final int ANIMALS       = 300;    // [guess] rabid animal bites
    public static final int SUNLIGHT      = 9000;   // [guess] outdoor life: little vitamin D lack
    public static final int UV            = 4000;   // [guess] sun damage to skin and eyes
    public static final int IODINE        = 7000;   // [guess] inland soils are often iodine-poor
    // v0.4: more exposures, one per vector, pathogen or substance that some illness NEEDS.
    // 0 = absent from this world. They are read through Health.CH_* = CH_ENV + E_*.
    public static final int E_AEDES = 0, E_SANDFLY = 1, E_TSETSE = 2, E_TRIATOMINE = 3, E_SNAILS = 4, E_PIGS = 5,
        E_DOGS_SHEEP = 6, E_BLACKFLY = 7, E_CULEX = 8, E_RAW_FISH = 9, E_COPEPODS = 10, E_SNAKES = 11,
        E_DEEP_WATER = 12, E_SILICA = 13, E_COAL_DUST = 14, E_ASBESTOS = 15, E_COCAINE = 16,
        E_AMPHETAMINE = 17, E_CANNABIS = 18, E_HALLUCINOGENS = 19, E_SEDATIVES = 20, E_INHALANTS = 21,
        E_CAFFEINE = 22, E_GAMBLING = 23, E_HIV = 24, E_EBOLA = 25, E_SARS_COV_2 = 26, E_BLOOD_BORNE = 27,
        E_TICKS = 28, E_LIVESTOCK = 29, E_VEHICLES = 30, E_FIREARMS = 31, E_ELECTRICITY = 32, E_MEDICINE = 33,
        E_FILARIA = 34, E_YAWS = 35;
    public static final int NENV = 36;
    public static final int[] ENV = new int[NENV];
    public static final String[] ENV_NAME = new String[NENV];
    static {
        env(E_AEDES, 0, "Aedes mosquitoes: dengue, yellow fever, Zika (tropics)");
        env(E_SANDFLY, 0, "sandflies: leishmaniasis");
        env(E_TSETSE, 0, "tsetse flies: sleeping sickness (Africa)");
        env(E_TRIATOMINE, 0, "kissing bugs: Chagas disease (Americas)");
        env(E_SNAILS, 0, "freshwater snails: schistosomiasis");
        env(E_PIGS, 0, "free-roaming pigs: cysticercosis");
        env(E_DOGS_SHEEP, 2000, "dogs and sheep together: hydatid disease [guess]");
        env(E_BLACKFLY, 0, "blackflies by fast rivers: river blindness");
        env(E_CULEX, 1000, "Culex mosquitoes: filariasis, viral encephalitis [guess]");
        env(E_RAW_FISH, 0, "raw freshwater fish or plants: liver flukes");
        env(E_COPEPODS, 0, "stagnant drinking ponds with water fleas: guinea worm");
        env(E_SNAKES, 1000, "venomous snakes, scorpions, bees [guess]");
        env(E_DEEP_WATER, 2000, "rivers and lakes to drown in [guess]");
        env(E_SILICA, 0, "quarrying and stone dust");
        env(E_COAL_DUST, 0, "coal mining");
        env(E_ASBESTOS, 0, "asbestos");
        env(E_COCAINE, 0, "cocaine or coca");
        env(E_AMPHETAMINE, 0, "amphetamines");
        env(E_CANNABIS, 0, "cannabis");
        env(E_HALLUCINOGENS, 300, "hallucinogens (wild mushrooms) [guess]");
        env(E_SEDATIVES, 0, "sedatives and sleeping pills");
        env(E_INHALANTS, 0, "solvents, glue, petrol");
        env(E_CAFFEINE, 0, "coffee, tea");
        env(E_GAMBLING, 1000, "games of chance with stakes [guess]");
        env(E_HIV, 0, "HIV present in the population");
        env(E_EBOLA, 0, "Ebola in local wildlife");
        env(E_SARS_COV_2, 0, "COVID-19 virus circulating");
        env(E_BLOOD_BORNE, 300, "blood contact: scarification, shared blades, tattooing [guess]");
        env(E_TICKS, 1000, "ticks: tick-borne encephalitis and other infections [guess]");
        env(E_LIVESTOCK, 2000, "large animals to kick, gore or crush [guess]");
        env(E_VEHICLES, 0, "road vehicles");
        env(E_FIREARMS, 0, "firearms");
        env(E_ELECTRICITY, 0, "mains electricity");
        env(E_FILARIA, 0, "filarial worms carried by local mosquitoes (tropics)");
        env(E_YAWS, 0, "yaws bacterium (humid tropics)");
        env(E_MEDICINE, 0, "medical treatment (none yet: its side effects need it to exist)");
    }
    /** Sets environmental risk i (an E_ index read by Hazards/Risk) to v and names it for reports. */
    private static void env(int i, int v, String name) { ENV[i] = v; ENV_NAME[i] = name; }
    public static final int SEX_ACTIVE_MIN = 16, SEX_ACTIVE_MAX = 50;
    public static final int SICKLE_Q_PERMILLE = 0;  // [hook] HbS allele frequency; ~100+ where malaria is endemic
    public static final int G6PD_Q_PERMILLE = 5;    // [hook] [src~] ~0.5% of X chromosomes in Europe; 5-20% where malaria was endemic

    // --- health: thresholds and rates [tune unless marked] -------------------------------
    public static final int STRESS_DECAY_SH  = 7;    // stress load falls by 1/128 a day (half-life ~3 months)
    public static final int SUICIDE_BASE     = 390; // per 100k per year at the worst mood [tune]
    public static final int SUICIDE_MOOD     = -4000;// below this mood, risk starts
    public static final int OSTEO_BMD        = 7000; // [src] WHO: T-score -2.5 ~ 25-30% below peak
    public static final int HB_ANAEMIA       = 7500; // Hb under 75% of normal (~10.5 g/dL)
    public static final int GLU_DAMAGE       = 800;  // [src~] above ~8 mmol/L glucose slowly damages vessels
    public static final int GLU_COMA         = 3000; // [src~] ~30 mmol/L: diabetic ketoacidosis
    public static final int BP_DAMAGE        = 140;  // [src] systolic 140+ = hypertension (WHO)

    // --- display -------------------------------------------------------------------------
    public static final int   FRAME_MS = 50;
    public static final int[] SPEEDS   = {1, 7, 30, 365};          // days per frame

    /** years = days * (2^22 / 365) >> 22  : a multiply instead of a divide. */
    public static int years(int days) {
        return (days * 11492) >>> 22;
    }
}
