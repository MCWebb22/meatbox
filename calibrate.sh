#!/bin/sh
# Compare the sim's demography with real forager and early-farmer data (see docs/calibration.md).
# Rewrites docs/calibration-results.md. Options go to meatbox.report.Calibration:
#   --seeds N (8)  --years N (300)  --warmup N (50)  --strict (exit 1 if anything is outside its range)
# Takes a few minutes: 8 runs of 300 years, on all cores.
set -e
cd "$(dirname "$0")"
rm -rf out-cal
find src -name '*.java' > sources-cal.txt
javac --release 17 -d out-cal @sources-cal.txt
rm sources-cal.txt
java -XX:+UseSerialGC -Xmx1g -cp out-cal meatbox.report.Calibration "$@" > docs/calibration-results.md.tmp && status=0 || status=$?
mv docs/calibration-results.md.tmp docs/calibration-results.md
cat docs/calibration-results.md
exit $status
