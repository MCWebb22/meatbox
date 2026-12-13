package meatbox;

import meatbox.core.Sim;
import meatbox.core.World;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * =============================================================================
 *  FINGERPRINT TEST  -  several seeds give exactly the same worlds as before
 * =============================================================================
 *  The regression test checks one seed's printed statistics. A small slip can
 *  hide there for a long time: in one refactor a random draw moved, and the
 *  fixed seed's numbers only changed after year 75. Two of these six seeds
 *  showed it within 40 years.
 *
 *  This test runs 6 seeds for 40 years each and folds EVERY array and number
 *  in World (every person's every organ, bone, condition, thought...) into one
 *  hash per seed, then compares with  test/fingerprints.txt .
 *
 *  Use it while tidying code: it should never move. If you change a rule on
 *  purpose (or add a field to World), accept the new hashes with
 *      ./test.sh --update     (or  test.bat --update )
 *  Exit code 0 = pass, 1 = fail.
 */
public final class FingerprintTest {
    static final Path FILE = Path.of("test", "fingerprints.txt");
    static final long[] SEEDS = {Main.FIXED_SEED, 1, 12345, 777, 31337, 0xC0FFEE};
    static final int YEARS = 40;

    public static void main(String[] args) throws Exception {
        boolean update = args.length > 0 && args[0].equals("--update");
        ExecutorService pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        List<Future<String>> runs = new ArrayList<>();
        for (long seed : SEEDS) runs.add(pool.submit(() -> line(seed)));
        List<String> actual = new ArrayList<>();
        for (Future<String> f : runs) actual.add(f.get());
        pool.shutdown();

        if (update) {
            Files.writeString(FILE, String.join("\n", actual) + "\n", StandardCharsets.UTF_8);
            System.out.println("Fingerprints updated: " + FILE);
            return;
        }
        List<String> expected = Files.readAllLines(FILE, StandardCharsets.UTF_8);
        if (expected.equals(actual)) {
            System.out.println("PASS: " + SEEDS.length + " seeds x " + YEARS + " years match " + FILE);
            return;
        }
        System.out.println("FAIL: world fingerprints differ from " + FILE);
        for (int i = 0; i < actual.size(); i++) {
            String e = i < expected.size() ? expected.get(i) : "<missing>";
            if (!e.equals(actual.get(i))) System.out.println("  expected " + e + "\n  actual   " + actual.get(i));
        }
        System.out.println("If this change was on purpose, accept it with: test.bat --update");
        System.exit(1);
    }

    static String line(long seed) throws Exception {
        World w = Main.newWorld(seed);
        Sim sim = new Sim(w);
        for (int d = 0; d < YEARS * 365; d++) sim.day();
        return String.format("seed %016x  years %d  pop %d  hash %016x", seed, YEARS, w.popCount, hash(w));
    }

    /** Every non-static, non-transient array and number field of World, in name order. */
    static long hash(World w) throws IllegalAccessException {
        Field[] fs = World.class.getDeclaredFields();
        Arrays.sort(fs, Comparator.comparing(Field::getName));
        long h = 1;
        for (Field f : fs) {
            if (Modifier.isStatic(f.getModifiers()) || Modifier.isTransient(f.getModifiers())) continue;   // transient = a cache, not state
            Object v = f.get(w);
            long fh;
            if (v == null) fh = 0;
            else if (v.getClass().isArray()) fh = Arrays.deepHashCode(new Object[] {v});
            else if (v instanceof Number || v instanceof Boolean || v instanceof Character) fh = v.hashCode();
            else continue;                     // links to other objects (Rng, Sim, Health, the log)
            h = h * 1000003 + fh;
        }
        return h;
    }
}
