#!/bin/sh
# Compile all sources into out/ and pack meatbox.jar (Linux/macOS twin of build.bat)
set -e
cd "$(dirname "$0")"
rm -rf out
javac --release 17 -d out src/meatbox/*.java
jar --create --file meatbox.jar --main-class meatbox.Main -C out .
echo Built meatbox.jar
