#!/usr/bin/env bash
# 04-08 🔬 — 접근 제어는 실행 중에 JVM도 검사한다
set -e
javac -d out Lib.java App.java && java -cp out App          # limit = 10
sed 's/public static int limit/private static int limit/' Lib.java > /tmp/Lib.java
javac -d out /tmp/Lib.java                                    # Lib만 다시 컴파일 (App은 그대로)
java -cp out App || true                                      # IllegalAccessError
