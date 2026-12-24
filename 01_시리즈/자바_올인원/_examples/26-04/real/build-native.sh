#!/bin/sh
# 네이티브 실행 파일 만들기(도커 필요, CPU 4개에서 3분 안팎). mvn -q package와 extract를 먼저 해 두세요.
# GraalVM을 설치했다면 도커 없이 mvn -Pnative native:compile 로도 돼요.
mkdir -p build/native
docker run --rm --name native-build -v "$PWD/build:/b" --entrypoint native-image \
  bellsoft/liberica-native-image-kit-container:jdk-25-nik-25-glibc \
  -cp "/b/classes:/b/spring-aot/main/classes:/b/spring-aot/main/resources:/b/extracted/lib/*" -o /b/native/app-native
