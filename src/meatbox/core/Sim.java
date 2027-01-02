package meatbox.core;

import meatbox.body.Genes;
import meatbox.build.Crafting;
import meatbox.build.Research;
import meatbox.build.Settlement;
import meatbox.build.Water;
import meatbox.body.Health;
import meatbox.land.Climate;
import meatbox.land.Fire;
import meatbox.land.Food;
import meatbox.land.Trees;
import meatbox.mind.Mind;
import meatbox.mind.Psych;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;
import static meatbox.illness.Afflictions.*;
import static meatbox.illness.Catalogue.*;

/**
 * =============================================================================
 *  SIM  -  the rules. One call of day() = one day for the whole world.
 * =============================================================================
 *  day(), in order:
 *    1 weather        Climate.today: this year's harvest luck, today's temperature
 *    2 land           Trees.tick (woods grow), Soil.day (1 Jan), Food.growDay (wild food grows)
 *    3 making         Research.day (tech year), Crafting.day (kit), Settlement.day (buildings)
 *    4 maps           Mind.dayStart: distance maps to food, trees and water
 *    5 fire + stores  Fire.burnToday, Food.openStore (ration, fertility), Water.openStore
 *    6 people         PersonDay.run for each living person (the 9 steps are there)
 *
 *  Births are here too (giveBirth, pickFather), because a birth makes a new
 *  person in the middle of the people loop.
 *
 *  RANDOM NUMBERS: every step draws from the one world Rng in a fixed order.
 *  Same seed + same order = the same world, which is what the regression test
 *  checks. Moving a step changes the world.
 *
 *  History: up to v0.1 this matched meatbox.asm draw for draw. v0.2 (food,
 *  seasons) changed the rules, so the Java is now the master copy.
 */
public final class Sim {
    public final World w;
    public final Rng rng;

    public final Health h;
    public final Mind mind;
    final PersonDay person;

    /**
     * Sets up the daily loop for world w: its Health engine, Mind, and the per-person day runner, all sharing w's RNG.
     */
    public Sim(World w) {
        this.w = w;
        this.rng = w.rng;
        this.h = new Health(w);
        w.sim = this;
        this.mind = new Mind(w);
        this.person = new PersonDay(this);
    }

    // =====================================================================================
    //  ONE DAY
    // =====================================================================================
    public void day() {
        w.day++;
        Climate.today(w);
        meatbox.weather.Weather.day(w);  // rain, snow, wind, the soil's water, the river; disasters (own random numbers)
        Food.foldReturn(w);
        Trees.tick(w);
        meatbox.land.Soil.day(w);        // 1 Jan: the year's rain; soil rests, erodes, gets silt
        Food.growDay(w);
        meatbox.land.Game.day(w);        // monthly: the wild animals breed, wander, and feel the hunting
        meatbox.wild.Beasts.day(w);      // weekly: raids on the herds, man-eaters (own random numbers)
        meatbox.boats.Boats.day(w);      // the fleet, fish stocks, wrecks, voyages (own random numbers)
        meatbox.land.Farming.day(w);     // 1 Jan: plan fields; harvest day; monthly: herds
        Research.day(w);                 // the tech year moves on; new techs learned
        Crafting.day(w);                 // kit wears out; what to make next
        Settlement.day(w);               // monthly: decay, plans, homes, jobs; daily: workplace bonuses
        meatbox.industry.Industry.day(w);    // mines, works and power stations run; the town uses what they make (no random numbers)
        meatbox.medicine.Treatments.day(w);  // monthly: what medicine can do, vaccinations (no random numbers)
        meatbox.knowledge.Scholars.day(w);   // monthly: who studies which essential tech (no random numbers)
        meatbox.education.Money.day(w);      // monthly: incomes and savings; yearly: how well people handle money (no random numbers)
        meatbox.education.University.day(w); // monthly: lectures; 1 September: who goes to college, goes on, graduates
        meatbox.market.Market.day(w);        // weekly: food and wares change hands; monthly: treasures from far away (own random numbers)
        meatbox.society.Neighbours.day(w);   // monthly: marriages, families joining, trade
        meatbox.society.Society.day(w);      // monthly: couples, ties, leaders, faith, feuds, bands, war
        meatbox.arts.Arts.day(w);        // evenings by the fire, new songs and tales, feasts (own random numbers)
        meatbox.play.Play.day(w);        // monthly: what children learn in play; the summer match or the league (own random numbers)
        meatbox.law.Laws.day(w);         // yearly: laws made, kept and dropped; daily: the common granary (own random numbers)
        meatbox.hardship.Hardship.day(w);    // debts, service, riots, famine (own random numbers)
        meatbox.land.Camp.day(w);        // monthly: move camp if the land around has run out
        meatbox.land.Dirt.day(w);        // monthly: how fouled the water is, rats and mice (no random numbers)
        meatbox.lang.Speech.day(w);      // yearly: each group's speech may shift (no random numbers)
        mind.dayStart();                 // distance maps to food, trees and water
        Fire.burnToday(w);
        Food.openStore(w);
        meatbox.household.Hearths.morning(w);   // who eats where; larders spoil; the pot shared out; asking, theft; rations
        Water.openStore(w);              // what the vessels hold; today's drinking share
        meatbox.pathogen.Contagion.dayStart(w);   // who shares a home or a place today; strains drift; spillovers
        meatbox.medicine.Care.day(w);    // carers for the sick, remedies given, yesterday's doses judged
        if (w.day % 365 == 200) meatbox.body.Genome.yearly(w, w.nBands);   // the bands' gene pools drift
        menOfYesterday();

        int hi = w.popHi, oldest = w.lastSerial;   // babies born today start tomorrow,
        for (int i = 0; i < hi; i++) {               // even in a reused (lower) number
            if (!w.alive[i] || w.serial[i] > oldest) continue;
            person.run(i);
            w.personDays++;
        }
    }

    /** "Is there a man?" and men's mean fertility use YESTERDAY's count; reset today's. */
    void menOfYesterday() {
        w.menPrev = w.menCount;
        w.menFertPrev = w.menCount == 0 ? 100 : (int) (w.menFertSum / w.menCount);
        w.menFertSum = 0;
        w.menCount = 0;
    }

    /** What person p does today: see Mind.java. */
    public void act(int p, int years) { mind.act(p, years); }

    // =====================================================================================
    //  BIRTH
    // =====================================================================================
    public void giveBirth(int m) {
        w.lastBirth[m] = w.day;
        w.preg[m] = (short) -meatbox.people.Rearing.lamDays(w, m);   // nursing pause (people/Rearing)
        h.rollEvent(m, BIRTH, -1);                             // the mother's risks, stillbirth first
        if (h.hasAff(m, STILLBIRTH.id)) {
            meatbox.people.Rearing.stillborn(w, m);           // no baby to nurse: a short pause
            w.stillbirths++;
            w.pregFlags[m] = 0;
            w.log(w.personName(m) + ": stillbirth");
            Psych.grieve(w, h, m, 8000);
            return;
        }
        int c = w.newPerson();
        if (c != -1) {
            w.x[c] = w.x[m];
            w.y[c] = w.y[m];
            w.mother[c] = (char) m;
            int f = meatbox.society.Society.OFF ? pickFather(m) : meatbox.society.Bonds.father(w, m);
            w.father[c] = (char) (f < 0 ? NOBODY : f);
            w.momSerial[c] = w.serial[m];
            if (w.home[m] != NOBODY) { w.home[c] = w.home[m]; w.bOcc[w.home[m]]++; }   // born at home
            w.dadSerial[c] = f < 0 ? 0 : w.serial[f];
            meatbox.people.Rearing.born(w, c, m);              // grandmother, the mother's nursing pause
            meatbox.diet.Diet.born(w, c, m);                   // the mother's stores
            Genes.inherit(w, c, m, f);
            meatbox.people.Personality.inherit(w, c, m, f);   // own random numbers (w.persRng)
            meatbox.people.Names.give(w, c);                   // named in the family's tradition (no random numbers)
            meatbox.society.Society.born(w, c, m, f);         // kin, culture, faith (own random numbers)
            w.births++;
            w.log(w.personName(c) + " born to " + w.personName(m));
            h.rollEvent(c, NEWBORN, -1);                       // the baby's risks
            Genes.express(w, h, c);
        }
        w.pregFlags[m] = 0;
    }

    /** With -Dmeatbox.society=off: the father is a random living man of 16+ (society/Bonds.father otherwise). */
    public int pickFather(int m) {
        for (int k = 0; k < 24; k++) {
            int j = rng.below(w.popHi);
            if (j != m && w.alive[j] && w.sex[j] == SEX_M && Config.years(w.age[j]) >= FERTILE_MIN) return j;
        }
        return -1;
    }
}
