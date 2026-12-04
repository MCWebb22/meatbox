#!/bin/sh
# All tests: the fixed-seed regression test and the 6-seed fingerprint, then shortage,
# coverage, journal, making (catalogue + needs order) and people (names, personalities, thought log), calibration (the demography report measures right). Pass --update to accept new numbers as the baseline and fingerprints.
# Pass --quick for a ~10 second check while tidying: fingerprint, coverage, journal, making, people.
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
    java -cp out-test meatbox.CalibrationTest
    exit 0
fi
java -cp out-test meatbox.RegressionTest "$@"
java -cp out-test meatbox.FingerprintTest "$@"
if [ "$1" != "--update" ]; then java -cp out-test meatbox.ShortageTest; java -cp out-test meatbox.CoverageTest; java -cp out-test meatbox.JournalTest; java -cp out-test meatbox.MakingTest; java -cp out-test meatbox.PeopleTest; java -cp out-test meatbox.CalibrationTest; fi
