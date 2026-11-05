#!/bin/sh
# 실습 ② — 클래스를 고친 뒤 옛 바이트를 읽으면? (v1~v5는 같은 이름 Member의 다섯 버전)
set -e
for v in v1 v2 v3 v4 v5; do mkdir -p out/$v; javac -d out/$v $v/Member.java Store.java; done
mkdir -p data
run() { java -Dstdout.encoding=UTF-8 -cp out/$1 Store $2 $3 2>&1 | grep -v "Picked up"; }
echo "기본 UID: v1 $(run v1 uid) · v2(메서드 하나 추가) $(run v2 uid)"
run v1 write data/m1.ser >/dev/null
echo "v1로 쓰고 v1로 읽기: $(run v1 read data/m1.ser)"
echo "v1로 쓰고 v2로 읽기: $(run v2 read data/m1.ser)"
run v3 write data/m3.ser >/dev/null
echo "v3(UID 1)로 쓰고 v4(UID 1 + email 필드)로 읽기: $(run v4 read data/m3.ser)"
run v4 write data/m4.ser >/dev/null
echo "v4로 쓰고 v3로 읽기: $(run v3 read data/m4.ser)"
echo "v3로 쓰고 v5(UID 1, age를 long으로)로 읽기: $(run v5 read data/m3.ser)"
