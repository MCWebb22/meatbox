@echo off
rem 300 years, fixed seed, no window. Same numbers as meatbox_bench.exe.
java -XX:+UseSerialGC -Xmx256m -jar meatbox.jar --headless %1
pause
