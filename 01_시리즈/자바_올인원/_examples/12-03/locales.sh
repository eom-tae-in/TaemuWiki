#!/bin/sh
# ④를 세 가지 환경에서 돌려 봐요 (리눅스). 먼저 javac -d out CharDemo.java
echo "== 로캘 없음(LANG·LC_ALL 비움) — 많은 컨테이너의 기본"
env -u LANG -u LC_ALL -u LC_CTYPE java -cp out CharDemo 4
echo "== 로캘 없음 + -Dfile.encoding=COMPAT (자바 17까지의 동작)"
env -u LANG -u LC_ALL -u LC_CTYPE java -Dfile.encoding=COMPAT -cp out CharDemo 4
echo "== LANG=C.UTF-8"
env -u LC_ALL LANG=C.UTF-8 java -cp out CharDemo 4
