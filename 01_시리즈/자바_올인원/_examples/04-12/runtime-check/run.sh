#!/usr/bin/env bash
# 04-12 🔬 — 추상 클래스로 바뀐 걸 모르는 옛 코드가 new를 하면: InstantiationError
set -e
javac -d out Lib.java App.java && java -cp out App            # 1.0
sed 's/public class Lib { public double area() { return 1; } }/public abstract class Lib { public abstract double area(); }/' Lib.java > /tmp/Lib.java
javac -d out /tmp/Lib.java                                     # Lib만 다시 컴파일
java -cp out App || true                                       # InstantiationError
