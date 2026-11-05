#!/bin/bash
# sealed는 실행 중에도 지켜져요 + 나중에 추가된 자식이 옛 switch를 만나면?
J=${JAVA_HOME:+$JAVA_HOME/bin/}
rm -rf out && mkdir -p out/app out/evil
${J}javac -d out/app v1/*.java                                 # ① v1 전체 컴파일
${J}javac -d out/evil evil/*.java                              # ② 열린 Shape에 대고 Evil 컴파일
cp out/evil/Evil.class out/app/                                 #    Evil.class만 슬쩍 끼워 넣음
echo "== ① 정상 실행";              ${J}java -cp out/app Main
echo "== ② 허락받지 않은 Evil";     ${J}java -cp out/app Main Evil 2>&1 | grep -m1 -E "Error|Exception"
${J}javac -d out/app -cp out/app v2/*.java                     # ③ Shape·Triangle만 다시 컴파일 (Main은 그대로)
echo "== ③ 새 자식 Triangle + 옛 Main"; ${J}java -cp out/app Main Triangle 2>&1 | grep -v "^\s*at " | head -3
