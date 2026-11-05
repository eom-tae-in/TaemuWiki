#!/bin/bash
# Preview로 컴파일한 클래스 파일은 "그 버전 + --enable-preview"에서만 실행돼요
J=${JAVA_HOME:+$JAVA_HOME/bin/}
rm -rf out && mkdir out
${J}javac --enable-preview --release 25 -d out PrimitivePatterns.java
${J}javap -v -cp out PrimitivePatterns | grep -E "minor version|major version"
echo "== --enable-preview 없이 실행"
${J}java -cp out PrimitivePatterns 2>&1 | grep -m1 UnsupportedClassVersionError
echo "== --enable-preview 켜고 실행"
${J}java --enable-preview -cp out PrimitivePatterns | head -2
