#!/bin/sh
# All tests: the fixed-seed regression test and the 6-seed fingerprint, then shortage,
# coverage, journal, making (catalogue + needs order), industry (later techs, ages, scientists), education (family money, college), people (names, personalities, thought log), knowledge (know-how in people), society (couples, kin, bands, faith, war), households (larders, sharing, property, theft, repute), land (terrain, soil, woods, moving camp), region (the 320 km map, bands on it, the farming frontier), weather (sky and disasters), arts (songs and tales), law (laws, trials, granary), market (prices, wares, merchants), hardship (reserves, debt, service), wild (animals' behaviour), boats (fishing, wrecks), faults (what stress testing found stays fixed: windows, odd arguments, a full and an empty world), rearing (diet quality, growth, birth spacing, orphans, camp work), language (made-up languages, descent, names), biology (genes, immunity, healers), glyph (camp map) and calibration (the demography report measures right). Pass --update to accept new numbers as the baseline and fingerprints.
# Pass --quick for a ~10 second check while tidying: fingerprint, coverage, journal, making, industry, education, people, knowledge, society, land, weather, arts, law, market, hardship, wild, boats, play, faults, language, glyph, calibration.
# The test classes share nothing, so they run side by side on every core (MEATBOX_JOBS=1 runs them one at a time).
# Each one's output is printed whole, in the order below; the script fails if any of them fails.
set -e
cd "$(dirname "$0")"
rm -rf out-test
find src test -name '*.java' > sources-test.txt
javac --release 17 -d out-test @sources-test.txt
rm sources-test.txt
JOBS=${MEATBOX_JOBS:-$(getconf _NPROCESSORS_ONLN 2>/dev/null || echo 2)}
JAVA_OPTS=${MEATBOX_JAVA_OPTS:--XX:+UseSerialGC -Xmx512m}   # live data is ~20 MB a world: a small heap and the simplest collector

# run_tests CLASS...: run them $JOBS at a time, longest first, then print each log in the order given
run_tests() {
    mkdir -p out-test/logs
    for t in SocietyTest RegionTest ShortageTest HouseholdTest RegressionTest GlyphTest LanguageTest PeopleTest FingerprintTest \
             WeatherTest ArtsTest LawTest MarketTest HardshipTest WildTest BoatTest PlayTest FaultsTest \
             JournalTest BiologyTest LandTest EducationTest IndustryTest MakingTest RearingTest CalibrationTest KnowledgeTest CoverageTest; do
        case " $* " in *" $t "*) echo "$t";; esac
    done | xargs -P "$JOBS" -I{} sh -c "java $JAVA_OPTS -cp out-test meatbox.{} > out-test/logs/{}.log 2>&1; echo \$? > out-test/logs/{}.rc"
    failed=""
    for t in "$@"; do
        echo "== $t"
        cat "out-test/logs/$t.log"
        [ "$(cat "out-test/logs/$t.rc")" = 0 ] || failed="$failed $t"
    done
    if [ -n "$failed" ]; then echo "FAILED:$failed"; exit 1; fi
    echo "ALL PASSED ($# test classes)"
}

if [ "$1" = "--quick" ]; then
    run_tests FingerprintTest CoverageTest JournalTest MakingTest IndustryTest EducationTest PeopleTest KnowledgeTest SocietyTest LandTest WeatherTest ArtsTest LawTest MarketTest HardshipTest WildTest BoatTest PlayTest FaultsTest LanguageTest GlyphTest CalibrationTest
    exit 0
fi
if [ "$1" = "--update" ]; then
    java $JAVA_OPTS -cp out-test meatbox.RegressionTest "$@"
    java $JAVA_OPTS -cp out-test meatbox.FingerprintTest "$@"
    exit 0
fi
run_tests RegressionTest FingerprintTest ShortageTest CoverageTest JournalTest MakingTest IndustryTest EducationTest PeopleTest KnowledgeTest SocietyTest HouseholdTest LandTest RegionTest WeatherTest ArtsTest LawTest MarketTest HardshipTest WildTest BoatTest PlayTest FaultsTest RearingTest LanguageTest BiologyTest GlyphTest CalibrationTest
