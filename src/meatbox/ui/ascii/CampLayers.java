package meatbox.ui.ascii;

import meatbox.build.Research;
import meatbox.core.Config;
import meatbox.core.World;
import meatbox.land.Game;
import meatbox.land.Places;
import meatbox.tech.Animals;
import meatbox.tech.Animals.Animal;
import meatbox.tech.Items;
import meatbox.tech.Materials;
import meatbox.tech.Structures;
import meatbox.tech.Structures.Structure;

import static meatbox.core.Config.*;
import static meatbox.core.World.*;
import static meatbox.body.Body.*;
import static meatbox.ui.ascii.CampMap.*;
import static meatbox.ui.ascii.Glyphs.*;

/**
 * =============================================================================
 *  CAMP LAYERS  -  the six standard layers of the camp map, in drawing order.
 * =============================================================================
 *  10 ground     the land (CampGround), copied in
 *  20 buildings  every building on this tile: walls in the colour of their
 *                main material, a doorway, a hearth in each home, a sign
 *                letter in each workplace or public building, a well or
 *                cistern. Unfinished ones show as a building site, run-down
 *                ones (repair under 25 %) as falling walls.
 *  30 pens       one fenced pen per kind of kept herd animal, filled with them
 *  40 stores     round the camp fire: food, firewood and materials, tools,
 *                vessels, clothes and trade goods, more piles for more stock
 *  50 wildlife   the wild animals of this place (a share of its head count),
 *                and the mice, rats, sparrows, dogs and cats of the camp
 *  60 people     everyone on this tile, placed by what they are doing today
 */
final class CampLayers {
    private CampLayers() {}

    /** Registers the built-in drawing layers in order (ground, buildings, pens, stores, people...). */
    static void registerAll() {
        CampMap.addLayer(10, "ground", CampLayers::ground);
        CampMap.addLayer(20, "buildings", CampLayers::buildings);
        CampMap.addLayer(30, "pens", CampLayers::pens);
        CampMap.addLayer(40, "stores", CampLayers::stores);
        CampMap.addLayer(50, "wildlife", CampLayers::wildlife);
        CampMap.addLayer(60, "people", CampLayers::people);
    }

    // =====================================================================================
    //  10 GROUND
    // =====================================================================================
    static void ground(CampMap m) {
        m.ground.build(m.w, m.tx, m.ty);
        System.arraycopy(m.ground.base, 0, m.kind, 0, m.kind.length);
    }

    // =====================================================================================
    //  20 BUILDINGS
    // =====================================================================================
    static void buildings(CampMap m) {
        World w = m.w;
        boolean lit = w.wood > 0 || w.fireQ > 0;
        if (m.isHome() && w.popCount > 0) {                  // the camp fire and its plaza
            if (!m.placed.containsKey(-1)) {
                m.claim(CX - PLAZA, CY - PLAZA, 2 * PLAZA + 1, 2 * PLAZA + 1, -1);
                m.placed.put(-1, new int[]{CX - PLAZA, CY - PLAZA, 2 * PLAZA + 1, 2 * PLAZA + 1, -1});
            }
            for (int y = CY - PLAZA + 1; y < CY + PLAZA; y++)
                for (int x = CX - PLAZA + 1; x < CX + PLAZA; x++)
                    if (m.at(x, y) != K_SHALLOW && m.at(x, y) != K_DEEP) m.set(x, y, K_EARTH);
            m.set(CX, CY, lit ? K_HEARTH : K_COLD);
        }
        // forget buildings that are gone or became something else
        m.placed.entrySet().removeIf(e -> {
            int b = e.getKey();
            if (b < 0) return false;
            if (b >= w.bHi || w.bType[b] != e.getValue()[4] || !onTile(m, b)) { m.release(b + 1, e.getValue()); return true; }
            return false;
        });
        for (int b = 0; b < w.bHi; b++) {
            if (w.bType[b] < 0 || !onTile(m, b)) continue;
            int[] r = m.placed.get(b);
            Structure s = Structures.ALL.get(w.bType[b]);
            if (r == null) {
                int bw = Math.max(3, Math.min(120, (int) Math.round(s.l)));
                int bh = Math.max(3, Math.min(60, (int) Math.round(s.w)));
                int[] got = m.findLot(b + 1, bw, bh, 1, PLAZA + 3, hash(w.seed, b, w.bType[b]));
                if (got == null) continue;
                r = new int[]{got[0], got[1], got[2], got[3], w.bType[b]};
                m.placed.put(b, r);
            }
            drawBuilding(m, b, s, r, lit);
        }
    }

    /** Is building b on the tile being shown? */
    static boolean onTile(CampMap m, int b) { return (m.w.bX[b] & 0xFF) == m.tx && (m.w.bY[b] & 0xFF) == m.ty; }

    /** The material a building's walls show: the biggest share of its recipe (ore never: it is nails and fittings). */
    static int wallMaterial(Structure s) {
        int best = Materials.S_WOOD, n = -1;
        for (int i = 0; i < Materials.NSIM; i++)
            if (i != Materials.S_ORE && s.recipe[i] > n) { n = s.recipe[i]; best = i; }
        return best;
    }

    /**
     * Draws building b of type s in lot r: walls of its main material, door, floor, a fire if lit; half built
     * or ruined as it is.
     */
    static void drawBuilding(CampMap m, int b, Structure s, int[] r, boolean lit) {
        World w = m.w;
        int x0 = r[0], y0 = r[1], bw = r[2], bh = r[3];
        boolean done = w.bBuilt[b] > 0;
        boolean ruin = done && w.bCond[b] < 2500;
        int wall = !done ? K_SITE : ruin ? K_RUIN : WALL[wallMaterial(s)];
        if (s.key.equals("well") || s.key.equals("cistern")) {
            ring(m, x0, y0, bw, bh, done ? WALL[Materials.S_STONE] : K_SITE, -1);
            m.set(x0 + bw / 2, y0 + bh / 2, done ? (s.key.equals("well") ? K_WELL : K_CISTERN) : K_FLOOR);
            return;
        }
        boolean open = s.h <= 0;                                  // a yard: knapping floor, market, mine
        long h = hash(w.seed, b);
        int doorSide = below(h, 4);
        if (open) {
            for (int y = y0; y < y0 + bh; y++) for (int x = x0; x < x0 + bw; x++) m.set(x, y, K_YARD);
        } else {
            for (int y = y0 + 1; y < y0 + bh - 1; y++) for (int x = x0 + 1; x < x0 + bw - 1; x++) m.set(x, y, K_FLOOR);
            ring(m, x0, y0, bw, bh, wall, done ? doorSide : -1);
        }
        int mx = x0 + bw / 2, my = y0 + bh / 2;
        if (s.kind == Structures.HOME) {
            if (done) m.set(mx, my, lit ? K_HEARTH : K_COLD);
            if (s.l >= 20 && done) {                              // longhouses: a hearth every ~8 m
                for (int x = x0 + 4; x < x0 + bw - 3; x += 8) m.set(x, my, lit ? K_HEARTH : K_COLD);
            }
        } else if (SIGN[s.id] >= 0 && done) {
            m.set(mx, my, SIGN[s.id]);
        }
    }

    /** The outline of a rectangle in kind k, with a doorway in the middle of side door (0 N, 1 E, 2 S, 3 W; -1 none). */
    static void ring(CampMap m, int x0, int y0, int bw, int bh, int k, int door) {
        for (int x = x0; x < x0 + bw; x++) { m.set(x, y0, k); m.set(x, y0 + bh - 1, k); }
        for (int y = y0; y < y0 + bh; y++) { m.set(x0, y, k); m.set(x0 + bw - 1, y, k); }
        switch (door) {
            case 0 -> m.set(x0 + bw / 2, y0, K_DOOR);
            case 1 -> m.set(x0 + bw - 1, y0 + bh / 2, K_DOOR);
            case 2 -> m.set(x0 + bw / 2, y0 + bh - 1, K_DOOR);
            case 3 -> m.set(x0, y0 + bh / 2, K_DOOR);
            default -> { }
        }
    }

    // =====================================================================================
    //  30 PENS
    // =====================================================================================
    static void pens(CampMap m) {
        World w = m.w;
        if (!m.isHome()) return;
        for (Animal a : Animals.ALL) {
            int key = PEN_LOT - a.id;
            int n = w.herd[a.id] / 100;
            if (KEPT_K[a.id] < 0 || a.diet == Animals.CARNIVORE) continue;    // dogs and cats roam (wildlife layer)
            int[] r = m.placed.get(key);
            if (n <= 0) { if (r != null) { m.release(key, r); m.placed.remove(key); } continue; }
            int side = Math.max(5, Math.min(40, (int) Math.ceil(Math.sqrt(n * (a.kg >= 100 ? 8.0 : 3.0))) + 2));
            if (r != null && Math.abs(r[2] - side) > Math.max(2, side / 4)) { m.release(key, r); m.placed.remove(key); r = null; }
            if (r == null) {
                int[] got = m.findLot(key, side, side, 2, PLAZA + 30, hash(w.seed, key));
                if (got == null) continue;
                r = new int[]{got[0], got[1], got[2], got[3], key};
                m.placed.put(key, r);
            }
            fence(m, r[0], r[1], r[2], r[3]);
            int inside = (r[2] - 2) * (r[3] - 2);
            int show = Math.min(n, Math.max(1, inside / 2));
            for (int i = 0; i < show; i++) {
                long h = hash(w.seed, key, i * 1000L + w.day / 2);
                m.place(r[0] + 1 + below(h, r[2] - 2), r[1] + 1 + below(h >>> 20, r[3] - 2), KEPT_K[a.id], -1);
            }
        }
    }

    /** A fence around the bw x bh lot at (x0, y0). */
    static void fence(CampMap m, int x0, int y0, int bw, int bh) {
        for (int x = x0; x < x0 + bw; x++) { m.set(x, y0, K_FENCE); m.set(x, y0 + bh - 1, K_FENCE); }
        for (int y = y0 + 1; y < y0 + bh - 1; y++) { m.set(x0, y, K_FENCE_V); m.set(x0 + bw - 1, y, K_FENCE_V); }
        m.set(x0 + bw / 2, y0 + bh - 1, K_DOOR);                               // the gate
        for (int y = y0 + 1; y < y0 + bh - 1; y++)
            for (int x = x0 + 1; x < x0 + bw - 1; x++) if (m.at(x, y) != K_TILLED) m.set(x, y, K_EARTH);
    }

    // =====================================================================================
    //  40 STORES: piles in a ring round the camp fire
    // =====================================================================================
    static void stores(CampMap m) {
        World w = m.w;
        if (!m.isHome() || w.popCount == 0) return;
        int pop = Math.max(1, w.popCount);
        int[] kinds = new int[16], counts = new int[16];
        int n = 0;
        long foodDays = w.food / RATION / pop;
        kinds[n] = K_FOOD; counts[n++] = (int) Math.min(8, (foodDays + 29) / 30);
        kinds[n] = PILE[Materials.S_WOOD]; counts[n++] = Math.min(8, (w.wood + 9) / 10);
        for (int i = 1; i < Materials.NSIM; i++) { kinds[n] = PILE[i]; counts[n++] = Math.min(4, (w.mat[i] + 9) / 10); }
        int[] kit = new int[Items.NKIT];
        for (int i = 0; i < Items.N; i++) { int k = Items.ALL.get(i).kit; if (k >= 0) kit[k] += w.kitN[i]; }
        for (int k = 0; k < Items.NKIT; k++) { kinds[n] = KIT_KIND[k]; counts[n++] = Math.min(4, (kit[k] + 4) / 5); }
        kinds[n] = K_GOODS; counts[n++] = Math.min(4, (w.goods + 4) / 5);
        // the cells of the plaza 3..6 cells out, walked round in order; each kind gets a run of them
        int c = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < counts[i]; j++) {
                int[] p = plazaCell(c++);
                if (p == null) return;
                if (m.at(p[0], p[1]) == K_EARTH) m.set(p[0], p[1], kinds[i]);
            }
            if (counts[i] > 0) c++;                                          // a gap between kinds
        }
    }

    /** The c-th cell of the store ring: radius 4, then 6, clockwise from the north. */
    static int[] plazaCell(int c) {
        int[] radii = {4, 6};
        for (int rad : radii) {
            int ring = 8 * rad;
            if (c < ring) {
                int s = c / (2 * rad), o = c % (2 * rad);
                return switch (s) {
                    case 0 -> new int[]{CX - rad + o, CY - rad};
                    case 1 -> new int[]{CX + rad, CY - rad + o};
                    case 2 -> new int[]{CX + rad - o, CY + rad};
                    default -> new int[]{CX - rad, CY + rad - o};
                };
            }
            c -= ring;
        }
        return null;
    }

    // =====================================================================================
    //  50 WILDLIFE
    // =====================================================================================
    static final int TILES_PER_PLACE = Places.BW * Places.BH;
    static final double SHOWN_KG = 0.3;                // smaller creatures are left off the map
    static final int MAX_EACH = 25;

    /** The wild animals of the shown place, placed by hash (they move every 3 days). */
    static void wildlife(CampMap m) {
        World w = m.w;
        int place = Places.of(m.tx, m.ty);
        int stay = w.day / 3;                          // animals move every 3 days
        for (int s = 0; s < Game.NS; s++) {
            Animal a = Game.SPECIES[s];
            int k = WILD_K[a.id];
            if (k < 0 || a.kg < SHOWN_KG || a.group >= Animals.AMPHIBIAN) continue;
            double head = w.game[place * Game.NS + s] / (double) Game.H / TILES_PER_PLACE;
            long h = hash(w.seed, a.id, stay);
            int n = (int) head + (unit(h) < head - (int) head ? 1 : 0);
            n = Math.min(n, MAX_EACH);
            boolean fish = a.group == Animals.FISH, waterOnly = fish || (a.water > 0 && a.forest + a.open == 0);
            for (int i = 0; i < n; i++) {
                long hi = hash(h, i);
                for (int tries = 0; tries < 20; tries++, hi = hash(hi, tries)) {
                    int x = below(hi, SIZE), y = below(hi >>> 24, SIZE);
                    int g = m.at(x, y);
                    boolean wet = g == K_DEEP || g == K_SHALLOW;
                    if (fish ? g != K_DEEP : waterOnly ? !wet : wet) continue;
                    if (m.isHome() && a.shy > 0.3 && Math.hypot(x - CX, y - CY) < 120) continue;
                    if (fish) { m.set(x, y, k); break; }
                    if (m.place(x, y, k, -1)) break;
                }
            }
        }
        if (!m.isHome() || w.popCount == 0) return;
        // camp followers: mice, rats, sparrows near the buildings; dogs and cats about the fire
        int year = Research.year(w);
        for (Animal a : Animals.ALL) {
            double per = a.withPeople > 0 && year >= a.from && year < a.until && a.kg >= 0.02 ? a.withPeople / 20
                       : a.keptIn(year) && a.diet == Animals.CARNIVORE ? a.perPerson : 0;
            int k = a.withPeople > 0 ? WILD_K[a.id] : KEPT_K[a.id];
            if (per <= 0 || k < 0) continue;
            int n = Math.min(MAX_EACH, (int) Math.round(per * w.popCount));
            for (int i = 0; i < n; i++) {
                long hi = hash(w.seed, a.id * 7919L + i, stay);
                double ang = unit(hi) * Math.PI * 2, dist = PLAZA + unit(hi >>> 7) * 60;
                m.place(CX + (int) (Math.cos(ang) * dist), CY + (int) (Math.sin(ang) * dist), k, -1);
            }
        }
    }

    // =====================================================================================
    //  60 PEOPLE
    // =====================================================================================
    static void people(CampMap m) {
        World w = m.w;
        if (m.evening) { evening(m); return; }
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p] || (w.x[p] & 0xFF) != m.tx || (w.y[p] & 0xFF) != m.ty) continue;
            int[] at = spot(m, p);
            m.place(at[0], at[1], personKind(w, p), p);
        }
    }

    /**
     * Evening: everyone at home. The sim leaves people wherever their day's work
     * took them (it has no walk home at night yet), so this view puts each
     * person in their home if it is on this tile, and anyone without one round
     * the camp fire on the home tile.
     */
    static void evening(CampMap m) {
        World w = m.w;
        for (int p = 0; p < w.popHi; p++) {
            if (!w.alive[p]) continue;
            long h = hash(w.serial[p], w.day, 7);
            int[] home = w.home[p] != NOBODY ? m.placed.get((int) w.home[p]) : null;
            int[] at;
            if (home != null) at = inside(home, h);
            else if (m.isHome() && (w.home[p] == NOBODY || !m.placed.containsKey((int) w.home[p]) && onTileOrGone(m, w.home[p]))) {
                double a = unit(h) * Math.PI * 2, d = 2 + unit(h >>> 9) * 5;
                at = new int[]{CX + (int) Math.round(Math.cos(a) * d), CY + (int) Math.round(Math.sin(a) * d)};
            } else continue;
            m.place(at[0], at[1], personKind(w, p), p);
        }
    }
    /** A home that is on this tile (but not placed) or isn't a building now. */
    static boolean onTileOrGone(CampMap m, int b) { return b >= m.w.bHi || m.w.bType[b] < 0 || onTile(m, b); }

    /** Where person p stands today on the shown tile. */
    static int[] spot(CampMap m, int p) {
        World w = m.w;
        long h = hash(w.serial[p], w.day);
        int goal = w.mind[p * MIND_N + M_GOAL] & 0xFF;
        if (m.isHome()) {
            int[] home = w.home[p] != NOBODY ? m.placed.get((int) w.home[p]) : null;
            int[] job = w.job[p] != NOBODY ? m.placed.get((int) w.job[p]) : null;
            int proj = w.houseProject >= 0 ? w.houseProject : w.workProject;
            int[] build = proj >= 0 ? m.placed.get(proj) : null;
            switch (goal) {
                case G_BED, G_REST, G_NONE, G_FOLLOW, G_STUDY:
                    if (home != null) return inside(home, h);
                    break;
                case G_TRADE, G_CRAFT:
                    if (job != null) return inside(job, h);
                    break;
                case G_BUILD:
                    if (build != null) return beside(build, h);
                    break;
                case G_SOCIAL, G_IDLE, G_CAMP: {
                    double a = unit(h) * Math.PI * 2, d = 2 + unit(h >>> 9) * 5;
                    return new int[]{CX + (int) Math.round(Math.cos(a) * d), CY + (int) Math.round(Math.sin(a) * d)};
                }
                default: break;
            }
            double a = unit(h) * Math.PI * 2, d = PLAZA + 3 + unit(h >>> 9) * 140;
            return new int[]{CX + (int) (Math.cos(a) * d), CY + (int) (Math.sin(a) * d)};
        }
        return new int[]{below(h, SIZE), below(h >>> 24, SIZE)};
    }

    /** A cell inside lot r (away from its walls), from a hash. */
    static int[] inside(int[] r, long h) {
        int iw = Math.max(1, r[2] - 2), ih = Math.max(1, r[3] - 2);
        return new int[]{r[0] + 1 + below(h, iw), r[1] + 1 + below(h >>> 20, ih)};
    }
    /** A cell just outside one side of lot r, from a hash. */
    static int[] beside(int[] r, long h) {
        int side = below(h, 4), along = below(h >>> 8, Math.max(1, side % 2 == 0 ? r[2] : r[3]));
        return switch (side) {
            case 0 -> new int[]{r[0] + along, r[1] - 1};
            case 1 -> new int[]{r[0] + r[2], r[1] + along};
            case 2 -> new int[]{r[0] + along, r[1] + r[3]};
            default -> new int[]{r[0] - 1, r[1] + along};
        };
    }

    /** Hurt or sick: in bed, in real pain, fighting an infection, or with a broken bone. */
    public static boolean hurtOrSick(World w, int p) {
        int bb = p * BLOOD_N;
        return w.bed[p] || w.blood[bb + B_PAIN] >= 3000 || w.blood[bb + B_PATH] >= 2000 || w.boneHurt[p] > 0;
    }

    /** The person's kind: by age and sex, red when hurt or sick. */
    public static int personKind(World w, int p) {
        int yrs = Config.years(w.age[p]);
        boolean old = yrs >= 60;
        if (hurtOrSick(w, p)) return old ? K_OLD_SICK : K_SICK;
        boolean male = w.sex[p] == SEX_M;
        if (old) return male ? K_OLD_MAN : K_OLD_WOMAN;
        if (yrs < 16) return male ? K_BOY : K_GIRL;
        return male ? K_MAN : K_WOMAN;
    }
}
