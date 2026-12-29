#!/bin/bash
# 컨테이너에 준 자원과 JDK 버전에 따라 JVM이 고르는 기본 GC가 달라지는지 봐요
for v in 25 27; do for r in "--cpus=1 --memory=1g" "--cpus=2 --memory=1g" "--cpus=2 --memory=2g"; do
  docker run --rm $r eclipse-temurin:$v-jdk java -XX:+PrintFlagsFinal -version 2>/dev/null |
    awk -v v=$v -v r="$r" '/Use(Serial|G1)GC / && $4=="true" {g=$2} $2=="MaxHeapSize" {h=$4/1048576} END {printf "JDK %s  %s  →  %-11s 최대 힙 %d MB\n", v, r, g, h}'
done; done
