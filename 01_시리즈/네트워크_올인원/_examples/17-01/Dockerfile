# PART 17에서 함께 쓰는 상자: C 컴파일러, JDK 25, 앱이 커널에 무엇을 부탁하는지 보는 strace
FROM ubuntu:24.04
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    gcc libc6-dev liburing-dev strace iproute2 procps python3 curl netcat-openbsd tcpdump ethtool \
 && rm -rf /var/lib/apt/lists/*
COPY --from=eclipse-temurin:25-jdk /opt/java/openjdk /opt/java
ENV PATH=/opt/java/bin:$PATH LANG=C.UTF-8
CMD ["sleep", "infinity"]
