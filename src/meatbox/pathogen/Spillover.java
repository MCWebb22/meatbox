package meatbox.pathogen;

import meatbox.core.Config;
import meatbox.core.Rng;
import meatbox.core.World;
import meatbox.illness.Afflictions;
import meatbox.tech.Animals;

/**
 * =============================================================================
 *  SPILLOVER  -  brand-new diseases jumping from animals to people.
 * =============================================================================
 *  Most human crowd diseases began in animals: measles from cattle plague,
 *  flu from birds and pigs, smallpox from rodent pox [src~ Wolfe 2007].
 *  Each month, every animal kept (w.herd) and every kill (w.hunted) is a small
 *  chance that a germ makes the jump into someone who handled it.
 *
 *  The newcomer takes one of three shapes (catalogue templates "New
 *  respiratory fever", "New bowel fever", "New pox") but its strain draws its
 *  own virulence and spread (log-normal: most jumps are mild dead ends; a few
 *  are deadly, a few spread well). It is named for its animal ("cattle pox").
 *  If it can pass between people (r > 1) it may become a disease of the band,
 *  and then it evolves like any other (Strains).
 */
public final class Spillover {
    private Spillover() {}

    public static final String RESP = "New respiratory fever", BOWEL = "New bowel fever", POX = "New pox";
    static final double PER_HEAD_YEAR = 3e-5;     // [tune] chance per kept animal per year
    static final double PER_KILL = 1e-4;          // [tune] chance per animal killed and butchered

    /**
     * Monthly: the chance of a new disease jumping from animals grows with head of livestock and animals
     * butchered. On a jump, a new strain of a new respiratory, bowel or pox fever is made, named for the
     * animal, with log-normal virulence and spread, and someone who handles animals catches it.
     */
    public static void monthly(World w) {
        Rng r = w.rng;
        long heads = 0;
        int biggest = -1;
        for (int i = 0; i < Animals.N; i++) {
            heads += w.herd[i] / 100;
            if (w.herd[i] > 0 && (biggest < 0 || w.herd[i] > w.herd[biggest])) biggest = i;
        }
        int kills = w.hunted - w.huntedSeen;
        w.huntedSeen = w.hunted;
        double chance = heads * PER_HEAD_YEAR / 12 + Math.max(0, kills) * PER_KILL;
        if (r.next32() >= (long) (Math.min(1, chance) * 4294967296.0)) return;
        int animal = biggest >= 0 && (kills <= 0 || r.below(2) == 0) ? biggest : lastKillSpecies(w, r);
        if (animal < 0) return;
        String shape = switch (r.below(5)) { case 0, 1 -> RESP; case 2, 3 -> BOWEL; default -> POX; };
        Profiles.Prof f = Profiles.of(Afflictions.BY_NAME.get(shape).id);
        int vir = (int) Math.round(1000 * Math.exp(0.8 * Strains.gauss(r)));
        int trans = (int) Math.round(800 * Math.exp(0.5 * Strains.gauss(r)));
        int s = Strains.create(w, f.condId, 0, (int) r.next32(), vir, trans, animal);
        if (s == 0) return;
        int p = patientZero(w, r);
        if (p < 0) return;
        if (w.health.giveCase(p, f.condId, s)) {
            w.spillovers++;
            w.log(w.personName(p) + " caught " + Strains.name(w, s) + " from " + Animals.ALL.get(animal).many);
        }
    }

    /** The species of a recent kill: tries up to 30 random people for one who has made one; -1 if none. */
    static int lastKillSpecies(World w, Rng r) {
        for (int k = 0; k < 30; k++) {
            int p = r.below(Math.max(1, w.popHi));
            if (w.alive[p] && w.lastKill[p] >= 0) return meatbox.land.Game.SPECIES[w.lastKill[p]].id;
        }
        return -1;
    }

    /** Someone who handles animals: a living person of 12 to 60. */
    static int patientZero(World w, Rng r) {
        for (int k = 0; k < 40; k++) {
            int p = r.below(Math.max(1, w.popHi));
            int y = Config.years(w.age[p]);
            if (w.alive[p] && y >= 12 && y <= 60) return p;
        }
        return -1;
    }

    /** "cattle pox", "red deer fever", "wild boar flux". */
    public static String name(World w, int s) {
        int a = w.stOrigin[s];
        String animal = a >= 0 && a < Animals.N ? Animals.ALL.get(a).one : "beast";
        String cond = Afflictions.TABLE[w.stCond[s]].name;
        return animal + (cond.equals(POX) ? " pox" : cond.equals(BOWEL) ? " flux" : " fever");
    }
}
