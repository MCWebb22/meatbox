package meatbox.core;

import meatbox.people.Personality;

import meatbox.body.Body;
import meatbox.body.Bones;
import meatbox.body.Genes;
import meatbox.body.Health;
import meatbox.body.Skeleton;
import meatbox.illness.Afflictions;
import meatbox.illness.Catalogue;
import meatbox.land.Climate;
import meatbox.mind.Psych;
import meatbox.tech.Items;
import meatbox.tech.Materials;
import meatbox.tech.Structures;
import meatbox.tech.Techs;

import static meatbox.core.Config.*;
import static meatbox.body.Body.*;

/**
 * =============================================================================
 *  WORLD  -  all the state: the map, every person, the counters, the log.
 * =============================================================================
 *  KEY IDEA: STRUCTURE OF ARRAYS (SoA)
 *  -----------------------------------
 *  The obvious Java design is   class Person { int age; short[] hp; ... }
 *  and a list of 4096 Person objects. Each object lives somewhere random on
 *  the heap, so walking the list jumps all over memory (slow cache misses).
 *
 *  Instead, ONE array per field, indexed by person number:
 *
 *      age[ 0 ] age[ 1 ] age[ 2 ] ...      <- all ages side by side
 *      hp [ person*16 + part ]             <- 16 organs per person, packed
 *
 *  This is exactly the memory layout of the assembly version, and it is why
 *  the Java port stays fast: the daily loop streams through memory in order.
 *
 *  KEY IDEA: "char" AS AN UNSIGNED 16-BIT NUMBER
 *  ---------------------------------------------
 *  Java has no unsigned types... except char: 16 bits, 0..65535. The asm stores
 *  HP, age, names, masks as unsigned 16-bit words, so char[] is the exact match.
 *  (We never print these as letters; they are just numbers.)
 */
public final class World {

    // ---- the map: one byte per tile (T_GRASS .. T_STUMP) ----------------------
    public final byte[] map  = new byte[MAP_SIZE];
    public final byte[] map2 = new byte[MAP_SIZE];      // scratch for smoothing
    public final int[]  forage = new int[MAP_SIZE];     // standing wild food on each tile, kcal
    public boolean treesMoved = true;                   // a mature tree grew or was felled since Mind last looked
    public boolean waterMoved = true;                   // a well was dug or filled in since Mind last looked

    // ---- people (index 0 .. MAX_POP-1) ---------------------------------------------
    public final char[]  hp      = new char[MAX_POP * NPARTS];  // 52 organs, muscles, joints each
    public final long[]  hurtMask = new long[MAX_POP];          // bit k: part k is between 0 and full (can heal)
    public final char[]  affId   = new char[MAX_POP * NSLOTS];  // condition id (0 = empty slot)
    public final char[]  affPart = new char[MAX_POP * NSLOTS];  // body part, or bone number if ON_BONE
    public final char[]  affDays = new char[MAX_POP * NSLOTS];  // days left (acute) / so far (chronic)
    public final char[]  affSev  = new char[MAX_POP * NSLOTS];  // severity 0..10000; bit 15 = dormant phase
    public final byte[]  affN    = new byte[MAX_POP];           // slots in use
    public final char[]  blood   = new char[MAX_POP * BLOOD_N]; // B_* below (stride 8 kept from v0.1)
    public final char[]  blood2  = new char[MAX_POP * BLOOD2_N]; // B2_* below: haemoglobin, glucose, BP, metabolism
    public final byte[]  mind    = new byte[MAX_POP * MIND_N];  // needs + goal: mind[p*MIND_N + M_xxx] (Mind.java)
    public final long[]  immune  = new long[MAX_POP];           // bit n = immune to the n-th IMMUNE condition
    public final char[]  age     = new char[MAX_POP];           // days
    public final short[] preg    = new short[MAX_POP];          // >0 pregnant, <0 postpartum
    public final char[]  name    = new char[MAX_POP];           // name seed (drawn from rng; people.Names hashes it)
    // ---- who they are (people/): name, naming tradition, personality --------------------
    public final char[]  given   = new char[MAX_POP];           // given name: index into Names.NAME
    public final char[]  byGiven = new char[MAX_POP];           // parent the second name comes from (Names.NAME), NONE
    public final byte[]  fam     = new byte[MAX_POP];           // their family of naming traditions (Cultures.ALL)
    public final byte[]  pers    = new byte[MAX_POP * Personality.NAX];   // personality scales, 128 = the dividing line
    public final char[]  mother  = new char[MAX_POP];           // NOBODY = none
    public final char[]  father  = new char[MAX_POP];           // NOBODY = unknown
    // Numbers are reused after a death, so mother[]/father[] alone can point at a
    // stranger. serial[] is unique for ever; a link is real only while the serials
    // match. Use livingMother(), isChildOf() and sameMother() rather than mother[].
    public final int[]   serial  = new int[MAX_POP];            // 1, 2, 3... never reused
    public final int[]   momSerial = new int[MAX_POP];          // mother's serial, 0 = none
    public final int[]   dadSerial = new int[MAX_POP];          // father's serial, 0 = unknown
    public final long[]  lame    = new long[MAX_POP];           // parts disabled for good (bit = part)
    public final char[]  cap     = new char[MAX_POP];           // legacy usable-parts bits (Body.EYES, LARM...)
    public final boolean[] alive = new boolean[MAX_POP];        // false = a dead (free) number
    public final byte[]  sex     = new byte[MAX_POP];           // SEX_F / SEX_M
    public final byte[]  x       = new byte[MAX_POP];           // map column, read with & 0xFF
    public final byte[]  y       = new byte[MAX_POP];           // map row, read with & 0xFF
    public final byte[]  konst   = new byte[MAX_POP];           // constitution 0..16
    public final char[]  cause   = new char[MAX_POP];           // what zeroed a vital organ
    public final char[]  bleeder = new char[MAX_POP];           // last thing that bled
    public final boolean[] bed   = new boolean[MAX_POP];        // bedridden today
    public final char[]  recent  = new char[MAX_POP];           // last serious affliction
    public final char[]  fat     = new char[MAX_POP];           // energy reserve 0..10000 (10000 = well fed)
    public final byte[]  rank    = new byte[MAX_POP];           // standing 0..255: low = fed first when short
    public final char[]  warmth  = new char[MAX_POP];           // 10000 = comfortable, 0 = core cooled 7 C+
    public final char[]  hydr    = new char[MAX_POP];           // body water 10000 = fine, 0 = dying of thirst (Water)
    public final char[]  home    = new char[MAX_POP];           // building they live in, NOBODY = none (Settlement)
    public final char[]  job     = new char[MAX_POP];           // workplace they work at, NOBODY = none

    // ---- skeleton (Bones / Skeleton) ---------------------------------------------------
    public final char[]  bone     = new char[MAX_POP * Bones.NBONES]; // integrity per bone, 10000 = whole
    public final char[]  bmd      = new char[MAX_POP];          // bone mineral density, 10000 = young peak
    public final byte[]  boneStr  = new byte[MAX_POP];          // personal bone strength %, 100 normal (OI: 40)
    public final char[]  boneHurt = new char[MAX_POP];          // bones currently below 10000
    public final char[]  regInt   = new char[MAX_POP * Bones.NREG]; // worst-bone integrity per region (cached)
    public final byte[]  regCap   = new byte[MAX_POP * Bones.NREG]; // % a region can ever reach (malunion, deformity)
    public final char[]  bonePain = new char[MAX_POP];          // pain from damaged bones, added to B_PAIN
    public final byte[]  cordLvl  = new byte[MAX_POP];          // highest spinal cord injury: 1=C1 .. 24=L5, 0 = none
    public final boolean[] boneBed = new boolean[MAX_POP];      // a broken weight-bearing bone keeps them in bed

    // ---- what the body can do, and the state of mind (read by behaviour) -----------------
    public final char[]  func    = new char[MAX_POP * NFN];     // FN_* 0..10000
    public final short[] psy     = new short[MAX_POP * NPSY];   // PSY_* (mood -10000..10000, rest 0..10000)
    public final char[]  stress  = new char[MAX_POP];           // chronic stress load 0..10000
    public final char[]  immun   = new char[MAX_POP];           // immune strength today, 10000 = healthy adult
    public final byte[]  ace     = new byte[MAX_POP];           // adverse childhood experiences (bereavement < 15)
    public final byte[]  headInj = new byte[MAX_POP];           // count of brain injuries
    public final char[]  labour  = new char[MAX_POP];           // recent heavy work (chopping) 0..10000
    public final byte[]  pregFlags = new byte[MAX_POP];         // infections caught while pregnant (PF_*)
    public final byte[]  bedDays = new byte[MAX_POP];           // days in bed this month (bone loss)
    public final boolean[] doomed = new boolean[MAX_POP];       // sudden death today (cause already set)

    // ---- genes (Genes) ------------------------------------------------------------------
    public final byte[]  liab    = new byte[MAX_POP * Genes.NFAM];  // heritable liability per family, 128 = average
    public final int[]   alleles = new int[MAX_POP];            // 2 bits per Mendelian gene

    // ---- genome, looks, ancestry (body/Genome) --------------------------------------------
    public final long[]  geno    = new long[MAX_POP * meatbox.body.Genome.GENO_W];   // 128 loci x 2 copies (Genome)
    public final char[]  hla     = new char[MAX_POP];           // two HLA class-I types (low byte, high byte), 0..31
    public final byte[]  anc     = new byte[MAX_POP * meatbox.body.Genome.NANC];  // ancestry share per founding population, /255
    public final char[]  mtHap   = new char[MAX_POP];           // mitochondrial lineage (Genome.hapName)
    public final char[]  yHap    = new char[MAX_POP];           // Y lineage (men), 0 = none
    public final byte[]  stunt   = new byte[MAX_POP];           // mm of adult height lost to hungry childhood months
    public final char[]  homeQ   = new char[meatbox.body.Genome.NLOC];              // our founders' allele frequencies /65535
    public final char[]  homeHla = new char[meatbox.body.Genome.NHLA];
    public final char[]  bandQ   = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.NLOC];   // each band's frequencies
    public final char[]  bandHla = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.NHLA];
    public final byte[]  bandAnc = new byte[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.NANC];
    public final char[]  bandMt  = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.HAP_POOL];
    public final char[]  bandY   = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.HAP_POOL];
    public final Rng geneRng;          // the genome's own random numbers (so adding it did not move w.rng)

    // ---- strains, immunity, contacts (meatbox.pathogen) ----------------------------------
    public final char[]  affStrain = new char[MAX_POP * NSLOTS];   // strain of the case in each condition slot, 0 = none
    public final char[]  memCond = new char[MAX_POP * meatbox.pathogen.Contagion.MEM];   // remembered strains: profile+1
    public final int[]   memAnti = new int[MAX_POP * meatbox.pathogen.Contagion.MEM];    // ...their coat
    public final int[]   memDay  = new int[MAX_POP * meatbox.pathogen.Contagion.MEM];    // ...day recovered
    public final char[]  stCond  = new char[meatbox.pathogen.Strains.MAX];   // strain table (Strains)
    public final char[]  stParent = new char[meatbox.pathogen.Strains.MAX];
    public final int[]   stAnti  = new int[meatbox.pathogen.Strains.MAX];
    public final short[] stVir   = new short[meatbox.pathogen.Strains.MAX];
    public final short[] stTrans = new short[meatbox.pathogen.Strains.MAX];
    public final int[]   stBorn  = new int[meatbox.pathogen.Strains.MAX];
    public final int[]   stCases = new int[meatbox.pathogen.Strains.MAX];
    public final int[]   stLive  = new int[meatbox.pathogen.Strains.MAX];
    public final int[]   stDeaths = new int[meatbox.pathogen.Strains.MAX];
    public final int[]   stSerial = new int[meatbox.pathogen.Strains.MAX];
    public final short[] stOrigin = new short[meatbox.pathogen.Strains.MAX];   // animal it jumped from (Spillover), -1 none
    public final char[]  resStrain = new char[64];              // the wider world's strain of each profile
    public int stNext, strainSerial, strainsMade, mutations, transmissions, blocked, spillovers, huntedSeen;
    public meatbox.pathogen.Contagion.Index ctIndex;            // today's people by place and home (rebuilt daily)
    /** Optional: the sexual partner of p (the society code can plug in spouses), else NOBODY. */
    public java.util.function.IntUnaryOperator partnerOf;

    // ---- care and medicine (meatbox.medicine) --------------------------------------------
    public final char[]  carer   = new char[MAX_POP];           // who nurses p today, NOBODY = no one
    public final char[]  nursing = new char[MAX_POP];           // whom p nurses today, NOBODY = no one
    public final boolean[] nurseAllDay = new boolean[MAX_POP];  // p spends today at the sickbed (Mind G_NURSE)
    public final byte[]  herbBelief = new byte[MAX_POP * meatbox.medicine.Herbs.NKNOW];  // what p thinks herb h does for use u, -127..127; 0 = no idea
    public final byte[]  herbTries  = new byte[MAX_POP * meatbox.medicine.Herbs.NKNOW];  // times p has seen it tried (0..127)
    public final char[]  healSkill  = new char[MAX_POP];        // nursing and diagnosis skill 0..10000, grows with practice
    public final short[] dose   = new short[MAX_POP];           // herb given today (Herbs id), -1 none
    public final int[]   herbStock = new int[meatbox.medicine.Herbs.N];   // doses of each herb dried and stored
    public int healer = NOBODY;                                  // the band's recognised healer, NOBODY = none
    public long nurseDays, herbDoses, herbHarm, herbsGathered;  // statistics
    public int remediesFound, remediesLost, apprentice = NOBODY, healerSerial, healersSeen, milkPct;
    public final long[] knownMask = new long[(meatbox.medicine.Herbs.NKNOW + 63) / 64];   // useful remedies someone alive believes in
    public final byte[]  doseUse = new byte[MAX_POP];           // the complaint today's dose was for (Herbs.U_*)
    public final char[]  doseBy  = new char[MAX_POP];           // who gave it
    public final int[]   doseSerial = new int[MAX_POP];         // ...their serial (numbers are reused)

    // ---- water, materials, kit, technology, buildings (meatbox.build) -------------------
    public long water;                    // camp water store, mL (Water)
    public long waterCap;                 // what the vessels and cisterns can hold, mL
    public long waterDemand, waterDemandPrev;   // mL everyone wanted from the store today / yesterday
    public int  waterQ = 65536;           // today's share of drinking water, out of 65536
    public long fetched, drunk;           // mL totals (statistics)
    public int  dehydrated;               // person-days under HYD_THIRST (statistics)
    public final int[] mat = new int[Materials.NSIM];       // gathered stocks (wood lives in w.wood)
    public final int[] needMat = new int[Materials.NSIM];   // what today's projects and crafts are short of
    public long hideAcc, boneAcc;         // kcal foraged toward the next hide / bone
    public final int[] kitN = new int[Items.N];             // items in use, by item
    public final int[] kitWear = new int[Items.N];          // wear toward the next one breaking, /1000
    public final int[] kitEff = new int[Items.NKIT];        // today's effect per kit class (Items.KIT_EFFECT)
    public final int[] kitHave = new int[Items.NKIT], kitNeed = new int[Items.NKIT];
    public int craftItem = -1, craftDone; // the item being made, labour done (tenths of a day)
    public int crafted;                   // items made (statistics)
    public long techTicks;                // the tribe's technology level as a calendar year x10000 (Research)
    public final boolean[] known = new boolean[Techs.N];
    public int nextTech;                  // index into Techs.BY_DATE of the next thing to learn
    public int learned;                   // techs learned during the run
    public int forgotten;                 // techs lost when too few were left to keep them
    public final int[] fx = new int[Techs.NFX];             // best known value of each Techs.FX_*
    public final short[] bType  = new short[MAX_BUILD];     // Structures id; -1 = free slot
    public final byte[]  bX     = new byte[MAX_BUILD], bY = new byte[MAX_BUILD];
    public final int[]   bWork  = new int[MAX_BUILD];       // labour done, tenths of person-days
    public final char[]  bCond  = new char[MAX_BUILD];      // repair 0..10000
    public final short[] bOcc   = new short[MAX_BUILD];     // people living there
    public final char[]  bWorker = new char[MAX_BUILD];     // who works there, NOBODY = no one
    public final int[]   bWorkerSerial = new int[MAX_BUILD];
    public final int[]   bBuilt = new int[MAX_BUILD];       // day it was finished (0 = not yet)
    public int bHi;                       // slots used so far (loop bound)
    public int houseProject = -1, workProject = -1;         // buildings under construction (slot), -1 = none
    public int housePlan = -1, workPlan = -1;               // Structures id waiting for materials, -1 = none
    public int housesBuilt, workplacesBuilt, collapsed;     // statistics
    public final int[] wBonus = new int[Structures.NW];     // % from staffed workplaces, by Structures.W_*

    // ---- neighbouring bands: marriage, families joining, trade (meatbox.society) -------
    public final int[]  bandPop  = new int[NEIGHBOURS];     // people in each neighbouring band (no bodies)
    public final char[] bandName = new char[NEIGHBOURS];    // name seed of each band
    public final byte[] origin   = new byte[MAX_POP];       // 0 = born here; 1..NEIGHBOURS = came from that band
    public int marriedIn, marriedOut, familiesJoined, tradeVisits, tradeLoads;   // statistics
    public int leavingTo = -1;            // band the person being removed by leave() is going to

    // ---- wild animals and hunting (land/Game) ---------------------------------------------
    public final int[] game = new int[meatbox.land.Places.N * meatbox.land.Game.NS];   // head x100 per place and species
    public int gameMonth;
    public final short[] lastKill = new short[MAX_POP];     // species (Game.SPECIES) of their last kill, -1 none
    public final int[]   killDay  = new int[MAX_POP];       // day of it
    public int hunts, hunted, huntInjuries;                 // hunter-days, kills, hunters hurt (statistics)
    public long huntedKg;

    // ---- fields and herds (land/Farming) -----------------------------------------------
    public int fields;                    // T_FIELD tiles
    public long fieldWork, herdWork;      // tenths of person-days: this season's field work, this month's herding
    public final int[] herd = new int[meatbox.tech.Animals.N];   // kept animals, by Animals id
    public long harvested, herdKcal, lastHarvest;   // kcal (statistics)
    public int lastHarvestHa;
    // gardens, orchards, fibre and trade plots (hundredths of a hectare unless named)
    public long gardenKcal, orchardKcal, lastGardenKcal, lastOrchardKcal;   // kcal (statistics)
    public int orchardHa;                 // hectares of orchard bearing fruit
    public final int[] orchardYoung = new int[meatbox.core.Config.ORCHARD_YEARS];   // ha planted 0, 1, .. years ago
    public int orchardTiles;              // T_ORCHARD tiles
    public long orchardWork;              // tenths of person-days toward the next hectare of trees
    public int goods;                     // loads of dye, oil and herbs to trade
    public int fibreGrown, goodsGrown;    // loads (statistics)

    // ---- strides: how many slots each person has in the packed arrays --------------
    public static final int BLOOD_N = 8, BLOOD2_N = 4, MIND_N = 16;
    /** "No such person" in mother[] / father[] (and any other person-number field). */
    public static final int NOBODY = 0xFFFF;

    // ---- bloodstream slots: blood[person*BLOOD_N + B_xxx] ---------------------------
    public static final int B_VOL = 0, B_O2 = 1, B_PERF = 2, B_PATH = 3,
                     B_WASTE = 4, B_TEMP = 5, B_HR = 6, B_PAIN = 7;
    // blood2[person*4 + B2_xxx]
    public static final int B2_HB = 0,    // haemoglobin, 10000 = normal (14 g/dL)
                     B2_GLU = 1,   // glucose, hundredths of mmol/L (500 = 5.0)
                     B2_BP = 2,    // systolic blood pressure, mmHg
                     B2_META = 3;  // metabolic rate (thyroid), 10000 = normal

    // ---- function scores: func[person*NFN + FN_xxx] (0..10000) ------------------------
    public static final int FN_MOBILITY = 0, FN_MANIP_L = 1, FN_MANIP_R = 2, FN_VISION = 3, FN_HEARING = 4,
                     FN_STAMINA = 5, FN_COGNITION = 6, FN_SPEECH = 7, FN_WORK = 8, NFN = 9;
    public static final int FN_MANIP = 99;   // catalogue shorthand: both hands
    // ---- psych: psy[person*NPSY + PSY_xxx] ----------------------------------------------
    public static final int PSY_MOOD = 0,       // -10000 despair .. 0 neutral .. +10000 elation
                     PSY_ANXIETY = 1,    // 0..10000
                     PSY_ENERGY = 2,     // motivation / fatigue, 0..10000 (8000 typical)
                     PSY_COGNITION = 3,  // clarity right now, 0..10000
                     PSY_IMPULSE = 4,    // 0..10000
                     PSY_AGGRESSION = 5, // 0..10000
                     PSY_SOCIAL = 6,     // -10000 withdrawn .. +10000 seeking company
                     PSY_REALITY = 7,    // 0 = sound .. 10000 = fully psychotic
                     NPSY = 8;
    public static final String[] PSY_NAME = {"mood", "anxiety", "energy", "clarity", "impulse", "aggression",
                                      "social", "psychosis"};
    public static final String[] FN_NAME = {"walk", "L hand", "R hand", "sight", "hearing", "stamina",
                                     "brain", "speech", "work"};
    public static final int PF_RUBELLA = 1, PF_SYPHILIS = 2, PF_ZIKA = 4;
    public static final int NBAND = 21;      // 5-year age bands for disease rates (0-4 .. 100+)

    // ---- free list: dead people's numbers get reused ----------------------------------
    public final char[] freeStack = new char[MAX_POP];
    public int freeTop;
    public int popHi;          // highest number ever used + 1 (loop bound)
    public int popCount;       // people alive now
    public int lastSerial;     // the last serial[] handed out

    // ---- counters -------------------------------------------------------------------------
    public long menFertSum; public int menFertPrev = 100;   // men's mean fertility %, yesterday (random mating)
    public int menCount, menPrev;     // fertile men today / yesterday
    public int day;                   // days since the start (day % 365 = day of year)
    public int births, deaths, disabledN;   // run totals (disabledN = parts disabled for good)
    public int wood, burnAcc;         // woodpile in loads, plus hundredths of a load in hand (Fire)
    public final int[] causeCount = new int[4096];  // deaths, by condition id
    public final int[] caseCount  = new int[4096];  // new cases started, by condition
    public final int[] causeAgeSum = new int[4096], causeKids = new int[4096];   // by cause: sum of ages, deaths under 15
    public final int[] fracCount  = new int[Bones.NBONES];
    public int fractures, stillbirths, suicides, miscarriages;
    public final int[] ageBucket  = new int[5];     // <1, 1-14, 15-49, 50-69, 70+
    public int adultAgeSum, adultDeaths, allAgeSum;
    public long personDays;

    // ---- seasons, food, fire ----------------------------------------------------------------
    public int  outT;                 // today's outdoor temperature (hundredths C)
    public int  anomaly;              // weather: today's departure from the seasonal mean
    public int  harvestPct = 100;     // this year's luck for wild food
    public long food;                 // the shared store, kcal
    public long demand, demandPrev;   // kcal everyone wanted today / yesterday
    public int  foodQ = 65536;        // today's ration: share of need eaten, out of 65536
    public int  fertQ = 65536;        // today's conception multiplier from food security, out of 65536
    public int  fireQ = 65536;        // today's fire: share of heating demand met, out of 65536
    public long gathered, eaten;      // kcal totals (statistics)
    public long gatherTry, gatherGot; // today's foraging: kcal sought vs found
    public int  returnQ = 65536;      // foraging return (found / sought), ~1-year running average, /65536
    public final int[] seasonDeaths = new int[4];

    public int slotFull;              // conditions not given because all slots were taken
    public Health health;             // set by Sim

    public final Rng rng;
    public Sim sim;                     // set by Sim's constructor (Mind needs rollTrigger)
    public java.util.function.IntConsumer onDeath;   // optional watcher, told just before a death is recorded
    public java.util.function.IntConsumer onLeave;   // optional watcher, told just before someone moves away

    // ---- mind slots: mind[person*16 + M_xxx], read as unsigned (& 0xFF) --------------------
    //   goal  : G_xxx, what they are doing      gdays : days on that goal
    //   tired : 0 fresh .. 255 spent            lean  : temperament, fixed at birth
    //   food/work/rest : today's urge for each goal (0..255), kept for the screen
    //   slots 7..15 are free (mood, family, remembered places ...)
    public static final int M_GOAL = 0, M_TIRED = 1, M_U_FOOD = 2, M_U_WORK = 3, M_U_REST = 4, M_GDAYS = 5,
                     M_LEAN = 6,      // >128 prefers felling, <128 gathering (never set: reads as 0)
                     // personal needs (mind/Needs): 0 = met, 255 = badly missed
                     M_SOCIAL = 7,    // company: rises fastest in extraverts
                     M_NOVEL = 8,     // something new: rises with routine, fastest in intuitive and prospecting types
                     M_ACHIEVE = 9,   // doing something worthwhile: rises on idle days, fastest in judging and turbulent types
                     M_QUIET = 10,    // time alone: rises at the busy camp, fastest in introverts
                     M_GRIP = 11,     // days "in the grip" of their inferior function (0 = not)
                     M_WHY = 12;      // why today's goal was chosen (Needs.WHY_*), for the thought log
    public static final int G_NONE = 0, G_FORAGE = 1, G_CHOP = 2, G_REST = 3, G_IDLE = 4,
                     G_FOLLOW = 5, G_BED = 6, G_WATER = 7, G_BUILD = 8, G_CRAFT = 9, G_GATHER = 10,
                     G_TRADE = 11, G_HUNT = 12, G_FARM = 13, G_SOCIAL = 14, G_EXPLORE = 15, G_NURSE = 16, NGOALS = 17;
    public static final String[] GOAL_NAME =
        {"-", "forage", "chop wood", "rest", "idle", "with mother", "in bed", "fetch water", "build",
         "craft", "gather materials", "work at trade", "hunt", "farm", "socialise", "explore", "nurse the sick"};
    public final long seed;            // the world's seed (names and personalities hash it)
    public final Rng persRng;          // personalities' own random numbers (so adding them did not move w.rng)
    public int tribeFam;               // the tribe's family of naming traditions (Names.pickTribe)
    public final byte[] bandFam = new byte[NEIGHBOURS];   // each neighbouring band's family

    public World(long seed) {
        rng = new Rng(seed);
        this.seed = seed;
        persRng = new Rng(seed ^ 0x5EED0F5E1FL);
        geneRng = new Rng(seed ^ 0x6E6E6F6D65L);
        java.util.Arrays.fill(stOrigin, (short) -1);
        java.util.Arrays.fill(bType, (short) -1);
        java.util.Arrays.fill(bWorker, (char) NOBODY);
    }

    // =====================================================================================
    //  WORLD START
    // =====================================================================================
    public static final int[] DIR_DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    public static final int[] DIR_DY = {-1, -1, -1, 0, 0, 1, 1, 1};

    /** Random forest, then 4 passes of "cellular automaton" smoothing into clumps. */
    public void worldInit() {
        for (int i = 0; i < MAP_SIZE; i++)
            map[i] = rng.next32() < TREE_INIT_P32 ? T_TREE : T_GRASS;
        for (int pass = 0; pass < 4; pass++) {
            for (int i = 0; i < MAP_SIZE; i++) {
                int n = countTrees(i & (MAP_W - 1), i >>> 6);
                boolean tree = n >= 5 || (n >= 4 && map[i] == T_TREE);
                map2[i] = tree ? T_TREE : T_GRASS;
            }
            System.arraycopy(map2, 0, map, 0, MAP_SIZE);
        }
        meatbox.build.Water.carveRiver(this);               // a river past the camp (draws random numbers)
        for (int i = 0; i < MAP_SIZE; i++)                  // start half-full
            forage[i] = FORAGE_YIELD[map[i]] * FORAGE_CAP_PCT / 200;
    }

    /** Mature trees among the 8 neighbours of (x, y). */
    public int countTrees(int cx, int cy) {
        int n = 0;
        for (int d = 0; d < 8; d++) {
            int nx = cx + DIR_DX[d], ny = cy + DIR_DY[d];
            // Integer.compareUnsigned trick from the asm: a negative number seen as
            // unsigned is huge, so ONE compare rejects both  < 0  and  >= MAP_W.
            if (Integer.compareUnsigned(nx, MAP_W) >= 0) continue;
            if (Integer.compareUnsigned(ny, MAP_H) >= 0) continue;
            if (map[ny * MAP_W + nx] == T_TREE) n++;
        }
        return n;
    }

    /** START_POP adults and children, scattered in the middle of the map. */
    public void popInit() {
        techTicks = (long) START_YEAR * meatbox.build.Research.TICKS;   // so the founders are named for their era
        meatbox.people.Names.pickTribe(this);                // the tribe's naming tradition and its neighbours'
        meatbox.body.Genome.start(this);                      // our founders' and the bands' gene pools (own random numbers)
        meatbox.pathogen.Strains.start(this);                 // the strains going round the wider world
        for (int k = 0; k < START_POP; k++) {
            int p = newPerson();
            if (p == -1) break;
            age[p] = (char) rng.below(40 * 365);
            x[p] = (byte) (rng.below(20) + MAP_W / 2 - 10);
            y[p] = (byte) (rng.below(10) + MAP_H / 2 - 5);
            fat[p] = FAT_START;
            meatbox.medicine.Healers.folk(this, p, 0);        // their people's folk remedies (own random numbers)
        }
        food = (long) popCount * RATION * START_STORE_DAYS;
        meatbox.build.Research.start(this, START_YEAR);       // everything known by the start year
        meatbox.build.Crafting.startKit(this);                // the tribe arrives with its tools and clothes
        meatbox.build.Settlement.startCamp(this);             // ...and its tents
        meatbox.society.Neighbours.start(this);               // the bands around us
        water = waterCap;                                    // and full water bags
        meatbox.land.Game.start(this);                        // the animals around
    }

    // =====================================================================================
    //  BIRTH OF A RECORD  /  DEATH OF A RECORD
    // =====================================================================================
    /**
     * A healthy newborn record. Returns its number, or -1 if the world is full.
     * Random draws, in this order: sex, rank, name, constitution (identity), then
     * Genes.founder. Everything else is reset to a healthy baby.
     */
    public int newPerson() { return newPerson(-1); }

    /** The same, but of a chosen sex (SEX_F / SEX_M; -1 = by chance). The sex draw still happens,
     *  so the order of draws is the same either way. Used for spouses from other bands. */
    public int newPerson(int forceSex) {
        int p;
        if (freeTop > 0) p = freeStack[--freeTop];          // reuse a dead slot
        else if (popHi < MAX_POP) p = popHi++;               // or take a fresh one
        else return -1;
        identity(p);
        if (forceSex >= 0) sex[p] = (byte) forceSex;
        healthyBody(p);
        Genes.founder(this, p);
        healthyBlood(p);
        popCount++;
        Personality.founder(this, p);   // own random numbers (persRng); birth replaces it with an inherited one
        meatbox.people.Names.give(this, p);   // no random numbers; callers that set parents or origin name again
        return p;                    // NOTE: x, y are NOT reset - the caller sets them
    }

    /** Who they are: sex, rank, name, constitution (4 draws), and the cleared person fields. */
    private void identity(int p) {
        alive[p] = true;
        sex[p] = (byte) (rng.next32() & 1);
        age[p] = 0; preg[p] = 0; lame[p] = 0;
        cause[p] = 0; bleeder[p] = 0; bed[p] = false; recent[p] = 0;
        father[p] = NOBODY; doomed[p] = false;
        serial[p] = ++lastSerial; momSerial[p] = 0; dadSerial[p] = 0;
        fat[p] = FAT_NEWBORN; warmth[p] = HP_MAX; hydr[p] = HP_MAX;
        home[p] = NOBODY; job[p] = NOBODY; origin[p] = 0; lastKill[p] = -1; killDay[p] = -1;
        rank[p] = (byte) rng.below(256);
        immune[p] = 0;
        carer[p] = (char) NOBODY; nursing[p] = (char) NOBODY; nurseAllDay[p] = false; dose[p] = -1; healSkill[p] = 0;
        for (int k = 0; k < meatbox.pathogen.Contagion.MEM; k++) { memCond[p * meatbox.pathogen.Contagion.MEM + k] = 0; memAnti[p * meatbox.pathogen.Contagion.MEM + k] = 0; memDay[p * meatbox.pathogen.Contagion.MEM + k] = 0; }
        java.util.Arrays.fill(herbBelief, p * meatbox.medicine.Herbs.NKNOW, (p + 1) * meatbox.medicine.Herbs.NKNOW, (byte) 0);
        java.util.Arrays.fill(herbTries, p * meatbox.medicine.Herbs.NKNOW, (p + 1) * meatbox.medicine.Herbs.NKNOW, (byte) 0);
        mother[p] = NOBODY;
        cap[p] = 0xFFFF;
        name[p] = (char) rng.next32();                       // low 16 bits
        given[p] = meatbox.people.Names.NONE; byGiven[p] = meatbox.people.Names.NONE; fam[p] = 0;
        konst[p] = (byte) rng.below(17);
    }

    /** Every part whole (the other sex's parts absent), no conditions, a fresh mind and skeleton. */
    private void healthyBody(int p) {
        long absent = sex[p] == SEX_M ? Body.femaleOnly : Body.maleOnly;
        for (int i = 0; i < NPARTS; i++) hp[p * NPARTS + i] = ((absent >>> i) & 1) != 0 ? 0 : (char) HP_MAX;
        hurtMask[p] = 0;
        for (int i = 0; i < NSLOTS; i++) {
            affId[p * NSLOTS + i] = 0; affPart[p * NSLOTS + i] = 0;
            affDays[p * NSLOTS + i] = 0; affSev[p * NSLOTS + i] = 0; affStrain[p * NSLOTS + i] = 0;
        }
        affN[p] = 0;
        for (int i = 0; i < MIND_N; i++) mind[p * MIND_N + i] = 0;
        Skeleton.reset(this, p);
        int b2 = p * BLOOD2_N;
        blood2[b2 + B2_HB] = HP_MAX; blood2[b2 + B2_GLU] = 500; blood2[b2 + B2_BP] = 120; blood2[b2 + B2_META] = HP_MAX;
        for (int i = 0; i < NFN; i++) func[p * NFN + i] = HP_MAX;
        for (int i = 0; i < NPSY; i++) psy[p * NPSY + i] = 0;
        stress[p] = 0; ace[p] = 0; headInj[p] = 0; labour[p] = 0; pregFlags[p] = 0; bedDays[p] = 0;
    }

    /** Normal blood: full volume and oxygen, 37 C, heart rate 75, no infection, toxins or pain. */
    private void healthyBlood(int p) {
        int b = p * BLOOD_N;
        blood[b + B_VOL] = HP_MAX;  blood[b + B_O2] = HP_MAX;  blood[b + B_PERF] = HP_MAX;
        blood[b + B_PATH] = 0;      blood[b + B_WASTE] = 0;    blood[b + B_TEMP] = 3700;
        blood[b + B_HR] = 75;       blood[b + B_PAIN] = 0;
    }

    // =====================================================================================
    //  FAMILY LINKS (safe against reused numbers)
    // =====================================================================================
    /** p's mother if she is alive (and really is p's mother), else NOBODY. */
    public int livingMother(int p) {
        int m = mother[p];
        return m != NOBODY && alive[m] && serial[m] == momSerial[p] ? m : NOBODY;
    }

    /** p's father if he is alive (and really is p's father), else NOBODY. */
    public int livingFather(int p) {
        int f = father[p];
        return f != NOBODY && alive[f] && serial[f] == dadSerial[p] ? f : NOBODY;
    }

    /** Is i a child of parent (who may have just died: the number is not reused yet)? */
    public boolean isChildOf(int i, int parent) {
        int s = serial[parent];
        return (mother[i] == parent && momSerial[i] == s) || (father[i] == parent && dadSerial[i] == s);
    }

    /** Do i and j have the same (known) mother, alive or dead? */
    public boolean sameMother(int i, int j) { return momSerial[i] != 0 && momSerial[i] == momSerial[j]; }

    /** Death: statistics, then the number goes back on the free stack. */
    public void kill(int p) {
        if (onDeath != null) onDeath.accept(p);     // the text browser's journal (reads only)
        meatbox.medicine.Care.died(this, p);        // a dose they died on is blamed; carers freed
        meatbox.pathogen.Contagion.died(this, p);   // strain deaths, live cases, carers
        meatbox.medicine.Healers.died(this, p);     // a healer's knowledge dies with them
        meatbox.build.Settlement.leave(this, p);    // out of their house and workplace
        alive[p] = false;
        popCount--;
        deaths++;
        causeCount[cause[p]]++;
        int yrs = years(age[p]);
        causeAgeSum[cause[p]] += yrs;
        if (yrs < 15) causeKids[cause[p]]++;
        allAgeSum += yrs;
        int bucket;
        if (yrs < 1) bucket = 0;
        else if (yrs < 15) bucket = 1;
        else {
            adultAgeSum += yrs;            // "those who reached 15"
            adultDeaths++;
            bucket = yrs < 50 ? 2 : yrs < 70 ? 3 : 4;
        }
        ageBucket[bucket]++;
        seasonDeaths[Climate.season(day % 365)]++;
        freeStack[freeTop++] = (char) p;
        if (cause[p] == Catalogue.SUICIDE.id) suicides++;
        log(personName(p) + " died: " + Afflictions.TABLE[cause[p]].name + " (age " + yrs + ")");
        Psych.bereave(this, p);
    }

    /** Moving away to another band (not a death): out of house and job, the number goes back on the free stack. */
    public void leave(int p) {
        if (onLeave != null) onLeave.accept(p);
        meatbox.pathogen.Contagion.gone(this, p);
        if (leavingTo >= 0) meatbox.body.Genome.emigrant(this, p, leavingTo);   // their genes join that band's pool
        meatbox.medicine.Healers.died(this, p);
        meatbox.build.Settlement.leave(this, p);
        alive[p] = false;
        popCount--;
        freeStack[freeTop++] = (char) p;
    }

    // =====================================================================================
    //  EVENT LOG (last 4 lines) and NAMES
    // =====================================================================================
    public static final int LOG_N = 4, LOG_MAX = 79;
    public final String[] logLines = {"", "", "", ""};

    public void log(String text) {
        String line = "Y" + (day / 365) + " " + text;
        if (line.length() > LOG_MAX) line = line.substring(0, LOG_MAX);
        System.arraycopy(logLines, 1, logLines, 0, LOG_N - 1);   // scroll up
        logLines[LOG_N - 1] = line;
    }

    /** 16 two-letter syllables. A name = 2 or 3 of them, chosen by bits of the seed. */
    public static final String SYLLABLES = "karitominasuhakoraniyutakemosaji";

    public static String nameFromSeed(int s) {
        StringBuilder sb = new StringBuilder(6);
        int a = (s & 15) * 2;
        sb.append(Character.toUpperCase(SYLLABLES.charAt(a))).append(SYLLABLES.charAt(a + 1));
        int b = ((s >>> 4) & 15) * 2;
        sb.append(SYLLABLES, b, b + 2);
        if ((s & 0x1000) != 0) {                     // bit 12 set: third syllable
            int c = ((s >>> 8) & 15) * 2;
            sb.append(SYLLABLES, c, c + 2);
        }
        return sb.toString();
    }

    /** Their given name (people.Names; the old syllable name only if they have none). */
    public String personName(int p) { return meatbox.people.Names.given(this, p); }

    public int years(int days) { return Config.years(days); }
}
