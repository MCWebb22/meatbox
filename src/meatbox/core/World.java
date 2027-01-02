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
    public final byte[] map2 = new byte[MAP_SIZE];      // scratch for smoothing (Terrain)
    public final int[]  forage = new int[MAP_SIZE];     // standing wild food on each tile, kcal
    public boolean treesMoved = true;                   // a mature tree grew or was felled since Mind last looked
    public boolean waterMoved = true;                   // a well was dug or filled in since Mind last looked

    // ---- the lie of the land (land/Terrain, Soil, Trees, Camp). Fixed at the start unless noted ----
    public final short[] elev     = new short[MAP_SIZE];   // height above sea level, metres
    public final byte[]  ground   = new byte[MAP_SIZE];    // Terrain.G_xxx: river, lake, marsh, floodplain, lowland, hillside, upland, crag
    public final byte[]  slope    = new byte[MAP_SIZE];    // steepest grade to a neighbour, %
    public final byte[]  downhill = new byte[MAP_SIZE];    // direction (DIR_DX/DIR_DY index) water runs off to, -1 = off the map
    public final int[]   flow     = new int[MAP_SIZE];     // tiles that drain through this one (how big the river is)
    public final byte[]  moist    = new byte[MAP_SIZE];    // 0 parched .. 100 waterlogged, in a normal year
    public final short[] tempOff  = new short[MAP_SIZE];   // hundredths C warmer (+) or colder (-) than the first camp
    public final short[] growQ    = new short[MAP_SIZE];   // this year's wild growth, % of the tile type's FORAGE_YIELD (Soil.year)
    public final char[]  soil     = new char[MAP_SIZE];    // fertility now, SOIL_FULL = deep virgin loam (changes)
    public final char[]  soilMax  = new char[MAP_SIZE];    // what rest brings it back to; erosion lowers it (changes)
    public final int[]   woodStock = new int[MAP_SIZE];    // standing wood, loads (100 kg) (changes)
    public final int[]   woodCap  = new int[MAP_SIZE];     // standing wood of old forest here, loads
    public final boolean[] stools = new boolean[MAP_SIZE]; // cut stumps alive: regrows as coppice (changes)
    public final Rng landRng;                              // the land's own random numbers: terrain, rain
    public int homeX, homeY;                               // the camp's tile (Camp moves it)
    public meatbox.land.Region region;                     // the wider land, 320 km across, where the bands live (land/Region)
    public int rain = 100;                                 // this year's rain, % of normal (Soil.year)
    public int growNorm = 100;                             // scales growQ so the average land grows what FORAGE_YIELD says (Soil)
    public boolean woodManaged;                            // coppice rotation: cut young poles, keep the stools (Trees)
    public int campMoves, campSince, campKm10;             // moves, day of the last move, tenths of km moved (statistics)
    public int fieldsRested, fieldsCleared;                // worn fields left to fallow, woodland cleared for fields (statistics)
    public long woodCut;                                   // loads felled (statistics)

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
    public final char[]  given   = new char[MAX_POP];           // given name: index into Names.NAME (made-up languages: a name seed)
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

    // ---- diet quality and rearing (diet/Diet, people/Rearing) ------------------------------
    public final char[]  nutr    = new char[MAX_POP * meatbox.diet.Diet.NNUT];   // nutrient status 0..10000 (Diet.N_*)
    public final long[]  storeSrc = new long[meatbox.diet.Diet.NSRC];   // kcal in the store by where it came from
    public long storeVitC, vitCEaten;                           // mg of vitamin C in the store (it fades in storage); eaten today
    public final int[]   dens    = new int[meatbox.diet.Diet.NNUT];     // today's store: each nutrient per 1000 kcal
    public final char[]  foster  = new char[MAX_POP];           // who raises an orphan, NOBODY = no one
    public final int[]   fosterSer = new int[MAX_POP];          // their serial (real only while it matches)
    public final char[]  gma     = new char[MAX_POP];           // maternal grandmother, NOBODY = unknown
    public final int[]   gmaSer  = new int[MAX_POP];
    public final int[]   lastBirth = new int[MAX_POP];          // day of her last live birth, -1 = none
    public int campWork, campWorkPrev;                          // camp-work days today / yesterday (Mind G_CAMP)
    public long fostered, wetNursed;                            // orphans taken in; of them, babies given to a nursing woman
    public final char[]  homeQ   = new char[meatbox.body.Genome.NLOC];              // our founders' allele frequencies /65535
    public final char[]  homeHla = new char[meatbox.body.Genome.NHLA];
    public final char[]  bandQ   = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.NLOC];   // each band's frequencies
    public final char[]  bandHla = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.NHLA];
    public final byte[]  bandAnc = new byte[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.NANC];
    public final char[]  bandMt  = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.HAP_POOL];
    public final char[]  bandYHap = new char[meatbox.body.Genome.MAX_BANDS * meatbox.body.Genome.HAP_POOL];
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
    public final boolean[] known = new boolean[Techs.N];   // someone alive here can do it (meatbox.knowledge)
    public int learned;                   // techs new to the band during the run (invented or borrowed)
    public int forgotten;                 // techs lost when the last person who could do them died or left
    public final int[] fx = new int[Techs.NFX];             // best known value of each Techs.FX_*
    // ---- industry (meatbox.industry): goods in kg, by Goods.* ----
    public final int[] ind = new int[meatbox.industry.Goods.N], indMade = new int[meatbox.industry.Goods.N];   // in store; made today
    public final long[] indNeed = new long[meatbox.industry.Goods.N], indGot = new long[meatbox.industry.Goods.N];   // this month's use: wanted, had
    public final long[] indTotal = new long[meatbox.industry.Goods.N], indBought = new long[meatbox.industry.Goods.N];   // kg, statistics
    public final boolean[] supply = new boolean[meatbox.industry.Goods.N];   // the town is supplied with it (what runs on it works)
    public int powerServed;               // people the power stations serve today
    public long coalBurnt;                // kg today, for the smoke
    public int smokeNow = Config.INDOOR_SMOKE;   // how smoky homes are, 0..10000 (Risk.CH_SMOKE)
    // ---- medicine (medicine/Treatments) ----
    public transient int[] tHarm, tPrevent;      // % of harm and of new cases left, by condition; null = no such medicine
    public final long[] vacc = new long[MAX_POP];   // vaccinated against: a bit for each Profiles.idx
    public int vaccinated;                // vaccinations that took (statistics)
    // ---- scholars and books (knowledge/Scholars, Teach.books) ----
    public final short[] sciTech = new short[MAX_POP];   // tech id + 1 they study (0 = none)
    public final int[] sciPpm = new int[MAX_POP];      // ... on this many days in a million
    public final byte[] studied = new byte[MAX_POP];   // study days since Invent last counted
    public boolean studySafe;             // food, water and fuel allow study today
    public long studyDays;                // statistics
    public final boolean[] written = new boolean[Techs.N];   // someone here wrote it down
    // ---- money and college (education/Money, University); money in thousandths of a labourer's day's pay ----
    public final long[] income = new long[MAX_POP], savings = new long[MAX_POP];   // a running year's earnings; put by
    public final long[] loan = new long[MAX_POP], fee = new long[MAX_POP];         // owed for college; this year's bill on the family's income
    public final short[] earnDays = new short[MAX_POP];     // days worked since last paid (Mind)
    public final byte[] moneySkill = new byte[MAX_POP], moneyHome = new byte[MAX_POP];   // how well they handle money, 0..100; what they saw at home
    public final byte[] degree = new byte[MAX_POP], eduYear = new byte[MAX_POP];   // 1 = has a degree; year at college (0 = not a student)
    public final byte[] eduFrom = new byte[MAX_POP], eduHome = new byte[MAX_POP];  // 0 not looked at, 1 never went, 2 went; family at 18 (University.census)
    public final double[] eduPlaces = new double[2];        // college places open to each sex, with fractions carried over
    public final int[] eduCohort = new int[6], eduWent = new int[6];   // by family (third x 2 + good with money): grown up, went (statistics)
    public int eduStarted, eduGraduates, eduFailed, eduBroke;   // statistics
    public long feesPaid, grantsGiven, collegeLent, collegeRepaid;
    public Rng eduRng;                    // college's own random numbers
    public int relearned;                 // skills found again in books (statistics)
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
    public final int[]  bandPop  = new int[MAX_BANDS];      // people in each neighbouring band (no bodies)
    public final char[] bandName = new char[MAX_BANDS];     // name seed of each band (its leader's name)
    public final byte[] origin   = new byte[MAX_POP];       // 0 = born here; b+1 = came from band b
    public int marriedIn, marriedOut, familiesJoined, tradeVisits, tradeLoads;   // statistics
    public int leavingTo = -1;            // band the person being removed by leave() is going to

    // ---- society (meatbox.society): couples, kin, ties, standing, culture, faith, bands, war ----
    //  Bands are b = 0 .. nBands-1. A band that dies out or is absorbed keeps its slot
    //  (bandAlive false) so history and origin[] stay valid; new bands are appended.
    public int nBands = NEIGHBOURS;                         // band slots used so far
    public final boolean[] bandAlive = new boolean[MAX_BANDS];
    public final short[] bandParent = new short[MAX_BANDS]; // band it split from; -1 = a founding band, -2 = split from us
    public final int[]   bandBorn   = new int[MAX_BANDS];   // day it was founded (0 = there at the start)
    public final int[]   bandEnded  = new int[MAX_BANDS];   // day it ended (0 = still going)
    public final short[] bandX = new short[MAX_BANDS], bandY = new short[MAX_BANDS];   // km from our camp
    public final byte[]  bandCult  = new byte[MAX_BANDS * meatbox.society.Culture.N];   // culture traits (Culture.C_*), 128 = middling
    public final char[]  bandFaith = new char[MAX_BANDS];   // most of them hold this faith (Faith table)
    public final char[]  bandEth   = new char[MAX_BANDS];   // their people (Culture's ethnic table)
    public final short[] bandAtt   = new short[MAX_BANDS];  // how they feel about us, -10000 .. 10000
    public final short[] usAtt     = new short[MAX_BANDS];  // how we feel about them
    public final short[] bandRel   = new short[MAX_BANDS * MAX_BANDS];   // how band a feels about band b
    public final short[] bandOver  = new short[MAX_BANDS];  // who they pay tribute to: -1 nobody, -2 us, else a band
    public int usOver = -1;                                 // who WE pay tribute to: -1 nobody, else a band
    public final int[]   bandWarSince = new int[MAX_BANDS]; // day our war with them began, 0 = at peace
    public final int[]   bandWarB = new int[MAX_BANDS * MAX_BANDS];   // day a war between bands a and b began (a < b), 0 = peace
    public final int[]   bandLoss = new int[MAX_BANDS];     // their dead in war this year (exhaustion)
    public int usLoss;                                      // ours
    public final int[]   bandFoodQ = new int[MAX_BANDS];    // their food security, % of need
    public final int[]   bandLeaderSince = new int[MAX_BANDS];

    public final char[]  spouse    = new char[MAX_POP];     // husband or wife, NOBODY = none (a man with several wives: the first)
    public final int[]   spouseSer = new int[MAX_POP];      // their serial (the link is real only while it matches)
    public final int[]   marriedDay = new int[MAX_POP];     // day of the current marriage
    public final byte[]  wives     = new byte[MAX_POP];     // a man's living wives
    public final int[]   gpSer     = new int[MAX_POP * 4];  // grandparents' serials: mother's mother, mother's father, father's mother, father's father
    public final char[]  tieWho    = new char[MAX_POP * meatbox.society.Ties.N];   // friends and rivals
    public final int[]   tieSer    = new int[MAX_POP * meatbox.society.Ties.N];
    public final byte[]  tieVal    = new byte[MAX_POP * meatbox.society.Ties.N];   // -127 hate .. +127 love
    public final char[]  prestige  = new char[MAX_POP];     // standing in the band 0..10000
    public final byte[]  cult      = new byte[MAX_POP * meatbox.society.Culture.N]; // what they hold right (Culture.C_*)
    public final char[]  faith     = new char[MAX_POP];     // their faith (Faith table)
    public final byte[]  piety     = new byte[MAX_POP];     // 0..127 how much it rules them
    public final byte[]  station   = new byte[MAX_POP];     // Society.ST_*: free, captive, slave
    public final char[]  assailant = new char[MAX_POP];     // who last wounded them on purpose, NOBODY = no one
    public final int[]   assailSer = new int[MAX_POP];      // their serial (0 = a stranger from another band)
    public final int[]   assailDay = new int[MAX_POP];
    public final short[] assailBand = new short[MAX_POP];   // band of a stranger assailant, -1 = one of us
    public final byte[]  slain     = new byte[MAX_POP];     // people they have killed
    public int leader = NOBODY, leaderSer, leaderSince;     // the band's headman / chief / king
    public final meatbox.core.Rng socRng;                   // society's own random numbers
    public final char[]  prophetOf = new char[MAX_POP];     // the faith they founded, NOBODY = none
    public final int[]   prophetSer = new int[MAX_POP];
    public final int[]   widowDay  = new int[MAX_POP];      // day their spouse died (mourning)
    public final int[]   feudOf    = new int[MAX_POP];      // day the band left their killing to the victim's kin (0 = never)
    public final int[]   cuckoldBy = new int[MAX_POP];      // serial of the man who lay with their wife
    public final boolean[] executed = new boolean[MAX_POP]; // being put to death (not a murder)
    public String leaderName = "";
    public int lastLeaderSer, lastLeaderDad, leaders;
    public final String[] bandLabel = new String[MAX_BANDS];   // "the band of Ketill" (fixed at founding)
    public final String[] bandRealm = new String[MAX_BANDS], bandRealmKind = new String[MAX_BANDS];
    public final int[] bandRealmBorn = new int[MAX_BANDS];
    public String usRealm, usRealmKind;
    public int usRealmBorn;
    // culture and peoples (society/Culture)
    public final int[] usCult = new int[meatbox.society.Culture.N], usCultBase = new int[meatbox.society.Culture.N];   // now, and at the start
    public int usEth, nEth;
    public final byte[]  ethCult = new byte[meatbox.society.Culture.MAX_ETH * meatbox.society.Culture.N];
    public final short[] ethParent = new short[meatbox.society.Culture.MAX_ETH];
    public final int[]   ethBorn = new int[meatbox.society.Culture.MAX_ETH];
    public final byte[]  ethFam = new byte[meatbox.society.Culture.MAX_ETH];
    public final char[]  ethName = new char[meatbox.society.Culture.MAX_ETH];
    // faiths (society/Faith)
    public int nFaith, faithMajor;
    public final byte[]  faithDoc = new byte[meatbox.society.Faith.MAX_FAITH * meatbox.society.Faith.ND];
    public final short[] faithParent = new short[meatbox.society.Faith.MAX_FAITH];
    public final int[]   faithBorn = new int[meatbox.society.Faith.MAX_FAITH], faithEnded = new int[meatbox.society.Faith.MAX_FAITH];
    public final String[] faithFounder = new String[meatbox.society.Faith.MAX_FAITH], faithName = new String[meatbox.society.Faith.MAX_FAITH];
    public final short[] faithEth = new short[meatbox.society.Faith.MAX_FAITH];
    public final int[]   faithFollowers = new int[meatbox.society.Faith.MAX_FAITH], faithPeak = new int[meatbox.society.Faith.MAX_FAITH];
    // hard times (Society.crisis)
    public final int[] monthDeaths = new int[12];
    public int deathsAtMonth, crisis, lastDefeat = -99999;
    // history
    public final java.util.List<meatbox.society.Society.Event> history = new java.util.ArrayList<>();
    public final int[] histCount = new int[meatbox.society.Society.NH];
    public java.util.function.BiConsumer<Integer, String> onNote;   // optional watcher: a line for one person's journal
    public final java.util.HashMap<Integer, Integer> lastRaid = new java.util.HashMap<>();
    public final int[] grief = new int[(MAX_BANDS + 1) * (MAX_BANDS + 1)];   // grudges between groups (War), index (g+1)*(MAX_BANDS+1)+(h+1)
    // statistics
    public int marriages, polygynous, divorces, conversions, prophets, sacrifices, homicides, assaults, feuds,
               executions, exiles, warDead, raids, battles, wars, massacres, massacred, captivesTaken, carriedOff,
               forcedMarriages, genocides, rebellions, splits, incidents;
    // ---- households (meatbox.household): hearths, larders, land, herds, inheritance ------
    //  Food lives in household larders; w.food stays the band's TOTAL (larders + the
    //  common pot), so every older reader of w.food still sees all the food there is.
    public final char[]  hearth    = new char[MAX_POP];     // the keeper of the hearth p eats at (household.Hearths)
    public final long[]  larder    = new long[MAX_POP];     // kcal in keeper p's larder (a non-keeper's pours into theirs next morning)
    public long larderSum;                                  // sum of larder[]; w.food - larderSum = the common pot
    public final short[] hhSize    = new short[MAX_POP];    // eaters at keeper p's hearth today
    public final int[]   hhNeed    = new int[MAX_POP];      // kcal a day keeper p's hearth needs (yesterday's demand, or a guess)
    public final int[]   hhDemand  = new int[MAX_POP];      // kcal wanted there today (PersonDay.eat adds)
    public final int[]   hhQ       = new int[MAX_POP];      // today's ration at keeper p's hearth, out of 65536
    public final int[]   hhFert    = new int[MAX_POP];      // conception multiplier from the hearth's food security, out of 65536
    public final int[]   land      = new int[MAX_POP];      // hundredths of a hectare of field p owns (household.Estate)
    public final long[]  herdSh    = new long[MAX_POP];     // p's herd, thousandths of a sheep-sized head
    public final short[] workDays  = new short[MAX_POP];    // days p worked this month (Mind), for shirkers
    public final short[] farmDays  = new short[MAX_POP];    // days p worked the fields or herds this year (a labourer's share)
    public final byte[]  tier      = new byte[MAX_POP];     // 0 poor, 1 middling, 2 rich: their household's wealth third (yearly)
    public meatbox.core.Rng hhRng;                          // households' and reputation's own random numbers
    // reputation and its sanctions (society/Repute)
    public final short[] repute    = new short[MAX_POP];    // what the band says of them: -10000 a cheat .. +10000 open-handed
    public final int[]   deeds     = new int[MAX_POP];      // what they did that the band has not yet talked over
    public final byte[]  sanction  = new byte[MAX_POP];     // Repute.S_*: none, criticised, shunned
    public final int[]   sanctionDay = new int[MAX_POP];
    public final byte[]  caught    = new byte[MAX_POP];     // thefts they were caught at
    public final byte[]  badFor    = new byte[MAX_POP];     // Repute.K_*: what the band last held against them
    public final short[] bossy     = new short[MAX_POP];    // times they tried to order others about (Repute)
    public final char[]  giftP     = new char[MAX_POP];     // gift partner in the band (hxaro), NOBODY = none
    public final int[]   giftSer   = new int[MAX_POP];
    public final short[] giftBand  = new short[MAX_POP];    // gift partner in a neighbouring band, -1 = none
    public final int[]   giftDay   = new int[MAX_POP];
    public final int[]   feastDay  = new int[MAX_POP];      // last day keeper p's hearth gave a feast      // last day they went to that partner for food
    public final short[] hhLink    = new short[MAX_POP * 6];   // hearths of a keeper's grown children (Hearths.links)
    public final byte[]  hhLinkN   = new byte[MAX_POP];
    // household statistics
    public long sharedMeat, keptMeat, sharedPlant, potShared, askedKcal, gaveKcal, bandGiftKcal, stolenKcal, bridePriceKcal;
    public int asks, gifts, refusals, bandGifts, thefts, theftsCaught, fines, bridePrices, dowries, inheritances, landClaims,
               criticised, shunned, expelled, bossesStopped, shirkers, feasts;
    public long feastKcal, rotKcal;
    public final long[] tierYears = new long[3];            // person-days lived in each wealth third
    public final int[] tierHunger = new int[3], tierDeaths = new int[3];   // deaths from hunger, and all deaths, by third
    public int giniWealth, giniLand, landlessPct;           // x1000, x1000, % (Estate.yearly)

    // ---- know-how held by people (meatbox.knowledge; build/Research drives it) ----------
    public final byte[]  skill = new byte[MAX_POP * Techs.N];   // skill[p*Techs.N + t]: 0 = never learned .. 100 = master
    public final int[]   knowSerial = new int[MAX_POP];   // serial[] of the person skill[] belongs to (0 = nobody yet)
    public final short[] knowN = new short[MAX_POP];      // techs each person can do (skill >= KNOW_MIN)
    public final int[]   holders = new int[Techs.N];      // living people here who can do each tech
    public final boolean[] bandKnow = new boolean[bandPop.length * Techs.N];   // what each neighbouring band can do
    public int techYear;                  // first-known date of the newest thing the band can do (Research.year)
    public int startYear;                 // calendar year the world started in (Research.calendar)
    public int invented, borrowed;        // techs found here / picked up from other bands (statistics)
    public int knowVisits;                // w.tradeVisits already shared know-how (Teach)
    public Rng knowRng;                   // know-how's own random numbers (set by Research.start)

    // ---- wild animals and hunting (land/Game) ---------------------------------------------
    public int contam = WATER_CONTAM;   // how fouled the camp's water is, 0..10000 (land/Dirt, monthly)
    public int rodents;                 // house mice and rats at the camp, 0..10000 (land/Dirt)
    public final int[] gameWild = new int[meatbox.land.Game.NS];     // each species in the wider region, 0..10000 of what it could be (Game)
    public final int[] gameKills = new int[meatbox.land.Game.NS];    // head killed this month (Game)
    public final int[] gameGoneYear = new int[meatbox.land.Game.NS]; // calendar year hunting ended it in the region (0 = not)
    public int gameExtinct;                                            // species hunted out of the region (statistics)
    public final int[] predators = new int[meatbox.land.Places.N];   // each place's danger from wolves, bears, big cats, 0..10000 (Hazards)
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
    // ---- the long climate (land/Climate.year, each 1 January) --------------------------------
    public final Rng climRng;         // the climate's own random numbers (volcanoes), so they move no other draw
    public int  climYear = Integer.MIN_VALUE;   // the calendar year the numbers below are for
    public int  climAnom;             // the region's mean temperature against today, hundredths C
    public int  co2 = 280;            // ppm
    public int  seaLevelM;            // metres against today (for the regional map)
    public int  climRain = 100;       // % of today's rain (glacial Europe was dry)
    public int  climGrow = 100;       // % plant growth from CO2
    public int  volcNow, volcPrev, volcCool;    // this year's and last year's eruption, this summer's cooling (hundredths C)
    public long scrapBurned;          // hundredths of a load of brush, bone and dung burned when the pile was out (Fire)
    public int  fuelPct = 100;        // % of today's winter firewood a winter now takes (Mind's woodpile target)
    public int  cropClim = 100;       // % of a normal crop from the summer's warmth (Farming)
    public int  eruptions, coldSummers;          // statistics
    public long food;                 // the shared store, kcal
    public long demand, demandPrev;   // kcal everyone wanted today / yesterday
    public int  foodQ = 65536;        // today's ration: share of need eaten, out of 65536
    public int  fertQ = 65536;        // today's conception multiplier from food security, out of 65536
    public transient long herdNeedCache = -1;   // Farming.herdNeed, until the herds next change (transient: a cache, not in the fingerprint)
    public long dispersed;            // people who left for other bands in hungry times (Neighbours.disperse)
    public int  leanQ = 65536;        // how well foraging pays (65536 = fully, 0 = lean times): children's immunity, nursing pause, families leaving (Food.openStore)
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
                     G_TRADE = 11, G_HUNT = 12, G_FARM = 13, G_SOCIAL = 14, G_EXPLORE = 15, G_NURSE = 16, G_CAMP = 17, G_STUDY = 18, NGOALS = 19;
    public static final String[] GOAL_NAME =
        {"-", "forage", "chop wood", "rest", "idle", "with mother", "in bed", "fetch water", "build",
         "craft", "gather materials", "work at trade", "hunt", "farm", "socialise", "explore", "nurse the sick", "camp work", "study"};
    public final long seed;            // the world's seed (names and personalities hash it)
    public final Rng persRng;          // personalities' own random numbers (so adding them did not move w.rng)
    public int tribeFam;               // the tribe's family of naming traditions (Names.pickTribe)
    public final byte[] bandFam = new byte[MAX_BANDS];    // each neighbouring band's family
    // ---- languages (meatbox.lang): every language ever spoken; who speaks which ----
    public final java.util.ArrayList<meatbox.lang.Language> langs = new java.util.ArrayList<>();
    public int usLang;                                       // our speech (index into langs)
    public final short[] bandLang = new short[MAX_BANDS];    // each band's speech
    public final short[] speaks = new short[MAX_POP];        // the language each person was named in
    public final short[] ethLang = new short[meatbox.society.Culture.MAX_ETH];   // the speech a people was named in
    public int langChanges;                                  // sound laws, new words, grammar shifts so far
    public final java.util.ArrayList<int[]> langLog = new java.util.ArrayList<>();   // {day, language} our speech's changes
    // ---- who can talk to whom (meatbox.lang.Talk); set the same whatever names are used ----
    public final short[] tongue = new short[MAX_POP];        // mother tongue (a language id)
    public final short[] tongue2 = new short[MAX_POP];       // second language, -1 none
    public final byte[] fluent2 = new byte[MAX_POP];         // how well they speak it, 0..100
    public final int[] langContact = new int[MAX_BANDS];     // contact with each band lately (marriages, trade, newcomers)
    public final java.util.HashMap<Long, Integer> intelCache = new java.util.HashMap<>();
    public int loansTaken, loansGiven, langShifts;           // loanword batches we took / bands took from us; peoples who changed tongue
    public int talkMonth = -1;                               // Talk's monthly cache
    public final byte[] bridgeQ = new byte[MAX_BANDS];       // how well we can talk with each band this month, 0..100
    public final short[] bridgers = new short[MAX_BANDS];    // our people who can talk with them (go-betweens)

    // ---- the sky and disasters (meatbox.weather) ------------------------------------------
    public final Rng skyRng;           // the weather's own random numbers
    public boolean skyWet;             // it rained or snowed today
    public int sky;                    // Weather.DRY, RAIN ... STORM
    public int skyRain, skyGust;       // today: tenths of mm, strongest gust in km/h
    public int snowPack;               // snow lying, tenths of mm of water
    public int soilWater = meatbox.weather.Weather.SOIL_CAP;   // water in the root zone, tenths of mm
    public int river;                  // the river's level (Weather.water; Disasters.FLOOD = over its banks)
    public int outdoorPct = 100;       // % of a normal day's outdoor work today's weather allows
    public int droughtDays;            // days the growing season's soil has been parched
    public int wetDays, snowDays, thunderDays, galeDays, burnedTiles, disWrecked;   // statistics
    public long rainTotal;
    public final int[] disCount = new int[meatbox.weather.Disasters.NK], disHurt = new int[meatbox.weather.Disasters.NK];
    public final int[] disDay = new int[meatbox.weather.Disasters.NK];   // day of the last disaster of each kind, 0 = never
    public int disLast = -1;           // the latest kind

    // ---- art (meatbox.arts) -----------------------------------------------------------------
    public final Rng artRng;           // art's own random numbers
    public final byte[]  artGift = new byte[MAX_POP], artSkill = new byte[MAX_POP], artWins = new byte[MAX_POP];   // 0..100, 0..100, contests won
    public final int[]   artSer = new int[MAX_POP];           // serial[] these belong to
    public final char[]  artRep = new char[MAX_POP * meatbox.arts.Arts.REP];   // pieces they carry (a work's slot), Works.NONE
    public final byte[]  artKnow = new byte[MAX_POP * meatbox.arts.Arts.REP];  // ...how well, 0..100
    public int nWorks, artMoves;       // slots used; camp moves already seen
    public final byte[]  wkForm = new byte[meatbox.arts.Works.MAX], wkTheme = new byte[meatbox.arts.Works.MAX], wkGood = new byte[meatbox.arts.Works.MAX];
    public final byte[]  wkTrait = new byte[meatbox.arts.Works.MAX], wkLean = new byte[meatbox.arts.Works.MAX], wkDis = new byte[meatbox.arts.Works.MAX];   // its lesson; the disaster it tells of, -1 none
    public final int[]   wkBorn = new int[meatbox.arts.Works.MAX], wkEnd = new int[meatbox.arts.Works.MAX];   // days; 0 = still alive
    public final int[]   wkLast = new int[meatbox.arts.Works.MAX];            // day it was last performed
    public final int[]   wkHolders = new int[meatbox.arts.Works.MAX], wkHeard = new int[meatbox.arts.Works.MAX], wkMakerSer = new int[meatbox.arts.Works.MAX];
    public final short[] wkBand = new short[meatbox.arts.Works.MAX];           // the band it came from, -1 ours
    public final boolean[] wkWritten = new boolean[meatbox.arts.Works.MAX];
    public final String[] wkTitle = new String[meatbox.arts.Works.MAX], wkMaker = new String[meatbox.arts.Works.MAX];
    public int worksMade, worksBrought, worksLost, worksWritten, artNights, artShows, artFeasts, artGames;   // statistics

    // ---- law (meatbox.law) ------------------------------------------------------------------
    public final Rng lawRng;           // the law's own random numbers
    public final int[]   lawSince = new int[meatbox.law.Laws.N];       // day each law was made, 0 = not in force
    public final int[]   lawTimes = new int[meatbox.law.Laws.N];       // times it has been made
    public final int[]   lawForce = new int[meatbox.law.Laws.N];       // how far people keep it, 0..100
    public final int[]   lawNeed = new int[meatbox.law.Laws.N];        // how badly it is wanted this year, 0..100
    public final int[]   lawBase = new int[9];                          // last year's counters (Laws.measure)
    public int lawForm, lawVotes, lawRefused, lawRepealed;             // form of government; assemblies' votes, laws voted down, laws dropped
    public int trials, convicted, wrongly;                             // thefts tried; judged guilty; of those, innocent
    public int reserveDay = -9999;                                     // the granary was last open
    public long reserve, reserveIn, reserveOut;                        // the common granary, kcal; paid in; given out

    // ---- hard times (meatbox.hardship) --------------------------------------------------------
    public final Rng hardRng;          // its own random numbers
    public final long[] owes = new long[MAX_POP];              // grain a head of household owes, kcal
    public final char[] owesTo = new char[MAX_POP];            // to whom; their serial; harvests it was not paid
    public final int[]  owesSer = new int[MAX_POP];
    public final byte[] owesYears = new byte[MAX_POP];
    public final char[] master = new char[MAX_POP];            // keeper of the household they serve in, NOBODY = none
    public final int[]  masterSer = new int[MAX_POP];
    public long otherFood, otherBase, hardYield;               // herds, gardens and orchards last year, kcal; a hectare's usual harvest
    public int taleShare, leanDays, riotDay = -9999;           // % who know a tale of famine; days of empty stores; last riot
    public int loans, loansPaid, loansVoid, noLoan, landTaken, landLost, bondedEver, served, riots, fled;   // statistics
    public long lentKcal, repaidKcal, workedOff;

    // ---- what wild animals do (meatbox.wild) ---------------------------------------------------
    public final Rng wildRng;          // its own random numbers
    public final byte[] wary = new byte[meatbox.land.Places.N * meatbox.land.Game.NS];   // how well each kind in each place knows hunters, 0..100
    public final int[]  wildAway = new int[meatbox.land.Game.NS];     // head x100 gone for the season
    public short beast = -1;                                         // species of the man-eater about, -1 none
    public int beastDay, beastHurt, beastsKilled, packHunger, cropEaten;   // since when; its victims; killed so far; predators' want, %; last harvest eaten, %
    public int herdRaids, raidHead, wolvesShot, hardWinters, winterKilled;     // statistics
    public int snowMost, snowUsual;                                  // deepest snow this winter; in a usual one
    public long preyEaten, easeSum, easeN;

    // ---- boats and fishing (meatbox.boats) ------------------------------------------------------
    public final Rng boatRng;          // its own random numbers
    public final int[] boats = new int[meatbox.boats.Boats.N];       // boats of each kind
    public final long[] fishRoom = new long[2];                      // kg of fish the inland water and the sea in reach carry
    public final int[] fishPct = new int[2];                         // the stock, hundredths of a % of that
    public final int[] boatDay = new int[MAX_POP];                   // the last day each person was out in a boat
    public final boolean[] boatSea = new boolean[MAX_POP];           // ...was that at sea?
    public final int[] seatsToday = new int[2], seatsUsed = new int[2];   // per water: seats fit to go out; taken
    public int boatMoves = -1, seaKm = 9999;                         // camp moves already seen; km to the sea
    public final double[] fishOwed = new double[2];                  // part of a step of fishPct caught but not yet taken off
    public int boatsBuilt, boatDays, wrecks, drowned, voyages, voyageFar;   // statistics
    public long fishKcal;

    // ---- play and sport (meatbox.play) ------------------------------------------------------------
    public final Rng playRng;          // its own random numbers
    public final byte[]  playSkill = new byte[MAX_POP * meatbox.play.Play.N];   // learnt in play (Play.RUN, AIM, HANDS), 0..100; -1 not known yet
    public final byte[]  playTime = new byte[MAX_POP];               // quarter days played this month
    public final short[] caps = new short[MAX_POP], capsWon = new short[MAX_POP];   // matches played for the band; won
    public final byte[]  form = new byte[MAX_BANDS];                 // how good each band is at sport now, -30..30
    public final short[] met = new short[MAX_BANDS], beat = new short[MAX_BANDS];   // matches against each band; won
    public final int[]   points = new int[MAX_BANDS + 1];            // this season's table; the last is ours
    public int matches, matchesWon, matchesDrawn, sportHurt, brawls, feudsPlayed, seasons, titles, champion = -2;   // statistics; champion: -1 us, -2 none
    public long playMonths, playAlone, playSum;

    // ---- the market (meatbox.market); money as in education/Money ----------------------------
    public final Rng mktRng;           // the market's own random numbers
    public int foodPrice, outsideFood = 100;                           // a person's food for a day; the region's price, % of usual
    public final short[] wares = new short[MAX_POP * meatbox.market.Wares.N];   // things owned, kept with the hearth's keeper
    public final byte[]  exo = new byte[MAX_POP * meatbox.market.Exotics.N];    // treasures from far away
    public final int[]   wareStock = new int[meatbox.market.Wares.N], warePct = new int[meatbox.market.Wares.N];   // on the stalls; price, % of cost
    public final long[]  wareWork = new long[meatbox.market.Wares.N];           // work put in that is not yet a whole thing
    public final int[]   wareMaker = new int[meatbox.market.Wares.N], wareMakerSer = new int[meatbox.market.Wares.N];   // who made the last of them
    public final boolean[] wareMade = new boolean[meatbox.market.Wares.N];      // made here this week
    public final int[]   exoCame = new int[meatbox.market.Exotics.N];           // statistics, to the end of this block
    public int marketDays, priceHigh, dearDay = -9999, exoLost;
    public long priceSum, foodSold, foodIn, foodOut, foodWanted, tooPoor, coinSpent, coinIn, coinOut, waresSold, waresIn, waresMade;

    /**
     * An empty world for `seed`: every array allocated, and the separate random streams (main,
     * personality, society, land, genes, households, climate) seeded from it, so one part drawing
     * more numbers never shifts another. worldInit() and the founders fill it in.
     */
    public World(long seed) {
        rng = new Rng(seed);
        this.seed = seed;
        persRng = new Rng(seed ^ 0x5EED0F5E1FL);
        socRng = new Rng(seed ^ 0x50C1E7FL);
        landRng = new Rng(seed ^ 0x1A2D5CA9EL);
        geneRng = new Rng(seed ^ 0x6E6E6F6D65L);
        hhRng = new Rng(seed ^ 0x4E4A27411L);
        eduRng = new Rng(seed ^ 0xED0C011E6EL);
        climRng = new Rng(seed ^ 0xC11A7E5L);
        skyRng = new Rng(seed ^ 0x5C1E5700DL);
        artRng = new Rng(seed ^ 0xA27F12E5L);
        lawRng = new Rng(seed ^ 0x1A3C0DE5L);
        mktRng = new Rng(seed ^ 0x3A2CE7L);
        hardRng = new Rng(seed ^ 0xDEB7L);
        wildRng = new Rng(seed ^ 0xB3A57L);
        boatRng = new Rng(seed ^ 0xB0A7L);
        playRng = new Rng(seed ^ 0x91A7L);
        java.util.Arrays.fill(fishPct, meatbox.boats.Boats.FULL);
        java.util.Arrays.fill(warePct, 100);
        java.util.Arrays.fill(stOrigin, (short) -1);
        java.util.Arrays.fill(bType, (short) -1);
        java.util.Arrays.fill(bWorker, (char) NOBODY);
    }

    // =====================================================================================
    //  WORLD START
    // =====================================================================================
    public static final int[] DIR_DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    public static final int[] DIR_DY = {-1, -1, -1, 0, 0, 1, 1, 1};

    /** The land (hills, rivers, soil, forest), its wild food, and where the band first camps. */
    public void worldInit() {
        meatbox.land.Terrain.generate(this);              // own random numbers (landRng)
        meatbox.land.Camp.chooseFirst(this);
        region = meatbox.land.Region.generate(this);      // own random numbers (from the seed)
        meatbox.land.Terrain.climate(this);               // heights now count from the first camp
        meatbox.land.Soil.normalise(this);
        for (int i = 0; i < MAP_SIZE; i++)                  // start half-full
            forage[i] = (int) ((long) FORAGE_YIELD[map[i]] * growQ[i] / 100 * FORAGE_CAP_PCT / 200);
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

    /** START_POP adults and children, scattered around the camp. */
    public void popInit() {
        techYear = START_YEAR;                               // so the founders are named for their era
        meatbox.people.Names.pickTribe(this);                // the tribe's naming tradition and its neighbours'
        meatbox.lang.Speech.start(this);                     // their languages (hashes only, no random numbers)
        meatbox.body.Genome.start(this);                      // our founders' and the bands' gene pools (own random numbers)
        meatbox.pathogen.Strains.start(this);                 // the strains going round the wider world
        for (int k = 0; k < START_POP; k++) {
            int p = newPerson();
            if (p == -1) break;
            age[p] = (char) rng.below(40 * 365);
            x[p] = (byte) Math.max(0, Math.min(MAP_W - 1, rng.below(20) + homeX - 10));
            y[p] = (byte) Math.max(0, Math.min(MAP_H - 1, rng.below(10) + homeY - 5));
            fat[p] = FAT_START;
            meatbox.medicine.Healers.folk(this, p, 0);        // their people's folk remedies (own random numbers)
        }
        food = (long) popCount * RATION * START_STORE_DAYS;
        meatbox.build.Research.start(this, START_YEAR);       // everything known by the start year
        meatbox.build.Crafting.startKit(this);                // the tribe arrives with its tools and clothes
        meatbox.build.Settlement.startCamp(this);             // ...and its tents
        meatbox.society.Neighbours.start(this);               // the bands around us
        meatbox.society.Society.start(this);                  // couples, culture, faith, the bands as peoples (own random numbers)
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
        immune[p] = 0; vacc[p] = 0; sciTech[p] = 0; sciPpm[p] = 0; studied[p] = 0;
        carer[p] = (char) NOBODY; nursing[p] = (char) NOBODY; nurseAllDay[p] = false; dose[p] = -1; healSkill[p] = 0;
        for (int k = 0; k < meatbox.pathogen.Contagion.MEM; k++) { memCond[p * meatbox.pathogen.Contagion.MEM + k] = 0; memAnti[p * meatbox.pathogen.Contagion.MEM + k] = 0; memDay[p * meatbox.pathogen.Contagion.MEM + k] = 0; }
        java.util.Arrays.fill(herbBelief, p * meatbox.medicine.Herbs.NKNOW, (p + 1) * meatbox.medicine.Herbs.NKNOW, (byte) 0);
        java.util.Arrays.fill(herbTries, p * meatbox.medicine.Herbs.NKNOW, (p + 1) * meatbox.medicine.Herbs.NKNOW, (byte) 0);
        mother[p] = NOBODY;
        foster[p] = (char) NOBODY; fosterSer[p] = 0; gma[p] = (char) NOBODY; gmaSer[p] = 0; lastBirth[p] = -1;
        meatbox.diet.Diet.clear(this, p);                   // well nourished (no random numbers)
        cap[p] = 0xFFFF;
        name[p] = (char) rng.next32();                       // low 16 bits
        given[p] = meatbox.people.Names.NONE; byGiven[p] = meatbox.people.Names.NONE; fam[p] = 0; speaks[p] = (short) usLang;
        tongue[p] = (short) usLang; tongue2[p] = -1; fluent2[p] = 0;
        konst[p] = (byte) rng.below(17);
        meatbox.society.Society.clear(this, p);   // no spouse, ties, faith yet (no random numbers)
        boatDay[p] = -1;
        meatbox.play.Play.clear(this, p);         // nothing learnt in play yet (no random numbers)
        meatbox.hardship.Hardship.clear(this, p); // no debt, no master (no random numbers)
        meatbox.market.Market.clear(this, p);     // no belongings yet (no random numbers)
        meatbox.education.Money.clear(this, p);   // no money, debt or degree yet (no random numbers)
        meatbox.household.Hearths.clear(this, p); // no larder, land, herd or name yet (no random numbers)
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

    /** Who looks after child p: the living mother, else a living foster parent, else NOBODY. */
    public int carerOf(int p) {
        int m = livingMother(p);
        if (m != NOBODY) return m;
        int f = foster[p];
        return f != NOBODY && alive[f] && serial[f] == fosterSer[p] ? f : NOBODY;
    }

    /** p's mother's mother if she is alive, else NOBODY. */
    public int livingGrandmother(int p) {
        int g = gma[p];
        return g != NOBODY && alive[g] && serial[g] == gmaSer[p] ? g : NOBODY;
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
        meatbox.household.Estate.died(this, p);      // larder, land and herd to the heirs (before the widow is unmarried)
        meatbox.people.Rearing.died(this, p, true);  // orphans fostered; a lost baby ends the nursing pause
        meatbox.society.Society.died(this, p);       // widows, killings, revenge, the leader's heir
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
        meatbox.household.Estate.left(this, p);      // what they leave behind goes to their kin
        meatbox.people.Rearing.died(this, p, false);         // children left behind are taken in
        meatbox.society.Society.left(this, p);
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

    /**
     * Adds a line, stamped with the year, to the event log the windows show (oldest line drops off; long lines are cut).
     */
    public void log(String text) {
        String line = "Y" + (day / 365) + " " + text;
        if (line.length() > LOG_MAX) line = line.substring(0, LOG_MAX);
        System.arraycopy(logLines, 1, logLines, 0, LOG_N - 1);   // scroll up
        logLines[LOG_N - 1] = line;
    }

    /** 16 two-letter syllables. A name = 2 or 3 of them, chosen by bits of the seed. */
    public static final String SYLLABLES = "karitominasuhakoraniyutakemosaji";

    /**
     * A short made-up name built from two-letter syllables picked by the bits of s (used where no language is set up yet).
     */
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

    /** Whole years in `days` days (Config.years), for callers that only hold the world. */
    public int years(int days) { return Config.years(days); }
}
