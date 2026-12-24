# source 해서 써요. build: 컴파일하고 오류만 짧게. s 클래스 [-D…]: 실행하고 60줄까지만.
. /home/user/te/env.sh
cd /home/user/te/Testing_Engineering_A_to_Z/_실습/unit/study-lab; export SHOW_BUILT=1
build() { ./gradlew -q showPath > /tmp/build.log 2>&1 || { grep -E "error:|^e: |wrong|Unresolved|^  *symbol" /tmp/build.log | cut -c1-220 | head -${1:-20}; return 1; }; }
s() { ./show "$@" 2>&1 | grep -v "Picked\|^WARNING\|Mockito is currently\|OpenJDK" | cut -c1-230 | head -${N:-60}; }
