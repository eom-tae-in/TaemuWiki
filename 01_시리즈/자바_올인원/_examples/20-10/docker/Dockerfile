# ── 1단계: 빌드 (JDK + Maven, 최종 이미지엔 안 들어감)
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY pom.xml .
# 의존성 층: pom.xml이 바뀔 때만 다시 (🔮)
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -o package -DskipTests

# ── 2단계: 맞춤 런타임 (20-05, 4절). 단계를 나눠 두면 앱을 고쳐도 다시 만들지 않는다
FROM maven:3.9-eclipse-temurin-25 AS runtime
# java.naming·java.xml은 Logback이 쓴다
RUN jlink --add-modules java.base,java.logging,java.naming,java.xml,jdk.unsupported,jdk.jcmd \
          --strip-debug --no-man-pages --no-header-files --compress=zip-6 --output /rt

# ── 3단계: 실행 이미지
FROM debian:stable-slim
# root로 돌리지 않기
RUN useradd --system --uid 10001 app
WORKDIR /app
# 런타임 층(거의 안 바뀜) → 의존성 층(가끔) → 앱 층(매번, 2절)
COPY --from=runtime /rt /opt/java
COPY --from=build /src/target/lib /app/lib
COPY --from=build /src/target/app.jar /app/app.jar
# AOT 캐시를 같은 JDK·같은 경로로 구워 넣기 (JDK 25, 17-07). 학습 실행은 끝나는 실행이어야 함
RUN /opt/java/bin/java -XX:AOTCacheOutput=/app/app.aot -cp "app.jar:lib/*" com.acme.Main --train
USER app
# slim 이미지는 로캘이 비어 있어(POSIX) System.out의 한글이 ?로 깨진다
ENV LANG=C.UTF-8
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+ExitOnOutOfMemoryError"
# exec 형식 (5절)
ENTRYPOINT ["/opt/java/bin/java", "-XX:AOTCache=/app/app.aot", "-cp", "app.jar:lib/*", "com.acme.Main"]
