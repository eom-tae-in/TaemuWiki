# PART 30에서 함께 쓰는 상자. 24-01의 상자(netlab-t:1)에 JDK 25를 더해요
FROM netlab-t:1
COPY --from=eclipse-temurin:25-jdk /opt/java/openjdk /opt/java
ENV JAVA_HOME=/opt/java PATH=/opt/java/bin:/field:$PATH
