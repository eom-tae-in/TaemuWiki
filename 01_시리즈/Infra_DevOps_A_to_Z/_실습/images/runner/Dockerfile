# 워크플로를 내 컴퓨터에서 흉내 낼 때 쓰는 러너예요. GitHub의 진짜 러너(ubuntu-latest)가 아니에요
FROM node:24-slim AS node
FROM docker:29-cli AS docker
FROM maven:3.9.11-eclipse-temurin-21
COPY --from=node /usr/local/bin/node /usr/local/bin/node
COPY --from=docker /usr/local/bin/docker /usr/local/bin/docker
COPY --from=docker /usr/local/libexec/docker/cli-plugins/docker-buildx /usr/local/libexec/docker/cli-plugins/docker-buildx
# setup-java는 도구함에 있는 자바를 먼저 찾아요. 있으면 내려받지 않아요
ENV RUNNER_TOOL_CACHE=/opt/hostedtoolcache
RUN v=$(sed -n 's/^JAVA_RUNTIME_VERSION="\(.*\)-LTS"$/\1/p' /opt/java/openjdk/release | tr + -) \
 && d=$RUNNER_TOOL_CACHE/Java_Temurin-Hotspot_jdk/$v && mkdir -p $d && ln -s /opt/java/openjdk $d/x64 && touch $d/x64.complete && ls $RUNNER_TOOL_CACHE/*
