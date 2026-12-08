#!/bin/sh
# All tests: the fixed-seed regression test and the 6-seed fingerprint, then shortage,
# coverage, journal, making (catalogue + needs order), people (names, personalities, thought log), knowledge (know-how in people), society (couples, kin, bands, faith, war), households (larders, sharing, property, theft, repute), land (terrain, soil, woods, moving camp), region (the 320 km map, bands on it, the farming frontier), rearing (diet quality, growth, birth spacing, orphans, camp work), language (made-up languages, descent, names), biology (genes, immunity, healers), glyph (camp map) and calibration (the demography report measures right). Pass --update to accept new numbers as the baseline and fingerprints.
# Pass --quick for a ~10 second check while tidying: fingerprint, coverage, journal, making, people, knowledge, society, land, language, glyph, calibration.
set -e
cd "$(dirname "$0")"
rm -rf out-test
find src test -name '*.java' > sources-test.txt
javac --release 17 -d out-test @sources-test.txt
rm sources-test.txt
if [ "$1" = "--quick" ]; then
    java -cp out-test meatbox.FingerprintTest
    java -cp out-test meatbox.CoverageTest
    java -cp out-test meatbox.JournalTest
    java -cp out-test meatbox.MakingTest
    java -cp out-test meatbox.PeopleTest
    java -cp out-test meatbox.KnowledgeTest
    java -cp out-test meatbox.SocietyTest
    java -cp out-test meatbox.LandTest
    java -cp out-test meatbox.RearingTest
    java -cp out-test meatbox.LanguageTest
    java -cp out-test meatbox.GlyphTest
    java -cp out-test meatbox.CalibrationTest
    exit 0
fi
java -cp out-test meatbox.RegressionTest "$@"
java -cp out-test meatbox.FingerprintTest "$@"
if [ "$1" != "--update" ]; then java -cp out-test meatbox.ShortageTest; java -cp out-test meatbox.CoverageTest; java -cp out-test meatbox.JournalTest; java -cp out-test meatbox.MakingTest; java -cp out-test meatbox.PeopleTest; java -cp out-test meatbox.KnowledgeTest; java -cp out-test meatbox.SocietyTest; java -cp out-test meatbox.HouseholdTest; java -cp out-test meatbox.LandTest; java -cp out-test meatbox.RegionTest; java -cp out-test meatbox.RearingTest; java -cp out-test meatbox.LanguageTest; java -cp out-test meatbox.BiologyTest; java -cp out-test meatbox.GlyphTest; java -cp out-test meatbox.CalibrationTest; fi
