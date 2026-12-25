# G04, G05: 임시 사본에서 300점을 350점으로 바꾸고, 시험이 무엇이라고 말하는지와 달라진 것의 크기를 봐요
here=$PWD/lab09; work=$(mktemp -d); trap 'rm -rf "$work"' EXIT; cp -r "$here/pom.xml" "$here/src" "$work"; cd "$work" || exit 2
sed -i.bak 's/new Quote("v2", 300)/new Quote("v2", 350)/' src/main/java/ride/rewards/domain/ReturnPolicy.java; rm -f src/main/java/ride/rewards/domain/*.bak
echo "[1. 산식만 바꿈]"
mvn ${OFFLINE:+-o} -q -B -ntp verify > log.txt 2>&1; grep -E 'FlowTest\.[A-Za-z]+:[0-9]+' log.txt | grep -v 'at proof' | sed -E 's/^\[ERROR\] *//; s/^FlowTest\.([A-Za-z]+):[0-9]+/\1/' | sort -u
echo; echo "[2. 새 단가가 승인됐다고 가정하고 기대값 두 곳을 고침]"
sed -i.bak 's/assertEquals(1300, balance(/assertEquals(1350, balance(/' src/test/java/proof/FlowTest.java; rm -f src/test/java/proof/*.bak
mvn ${OFFLINE:+-o} -B -ntp verify > log.txt 2>&1; echo "종료 $?"; grep -E 'Tests run:.*Skipped: 0$' log.txt | tail -1 | sed 's/^\[[A-Z]*\] //'
echo; echo "[3. 원본과 달라진 파일]"; diff -rq "$here/src" src | sed -E 's/.* and (src[^ ]*) differ/\1/' | sed 's/src\/main\/java\///; s/src\/test\/java\///'
echo; echo "[4. 배포할 산출물]"; ls target/*.jar | wc -l | sed 's/ //g; s/$/개: ride-boundaries-1.0.0.jar/'
unzip -l target/ride-boundaries-1.0.0.jar 2>/dev/null | grep -oE 'ride/[a-z]+/' | sort | uniq -c | awk '{print "   " $2 " 클래스 " $1 "개"}'
