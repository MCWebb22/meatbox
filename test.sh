#!/bin/sh
# All tests: the fixed-seed regression test and the 6-seed fingerprint, then shortage,
# coverage and journal. Pass --update to accept new numbers as the baseline and fingerprints.
set -e
cd "$(dirname "$0")"
rm -rf out-test
find src test -name '*.java' > sources-test.txt
javac --release 17 -d out-test @sources-test.txt
rm sources-test.txt
java -cp out-test meatbox.RegressionTest "$@"
java -cp out-test meatbox.FingerprintTest "$@"
if [ "$1" != "--update" ]; then java -cp out-test meatbox.ShortageTest; java -cp out-test meatbox.CoverageTest; java -cp out-test meatbox.JournalTest; fi
