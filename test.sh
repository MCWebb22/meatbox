#!/bin/sh
# All tests: the fixed-seed regression test, then shortage, coverage and journal.
# Pass --update to accept new numbers as the regression baseline.
set -e
cd "$(dirname "$0")"
rm -rf out-test
find src test -name '*.java' > sources-test.txt
javac --release 17 -d out-test @sources-test.txt
rm sources-test.txt
java -cp out-test meatbox.RegressionTest "$@"
if [ "$1" != "--update" ]; then java -cp out-test meatbox.ShortageTest; java -cp out-test meatbox.CoverageTest; java -cp out-test meatbox.JournalTest; fi
