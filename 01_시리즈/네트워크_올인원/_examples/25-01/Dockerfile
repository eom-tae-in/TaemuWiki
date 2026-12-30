# PART 25에서 함께 쓰는 상자. 안에 Docker를 하나 더 넣어서 서버 한 대처럼 써요(내 컴퓨터의 Docker 설정은 안 바뀌어요)
FROM docker:29-dind AS docker
FROM ubuntu:24.04
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    iproute2 iputils-ping tcpdump dnsutils dnsmasq-base curl ca-certificates netcat-openbsd \
    nftables iptables ipset conntrack ethtool iperf3 python3 procps jq less \
 && rm -rf /var/lib/apt/lists/*
COPY --from=docker /usr/local/bin/ /usr/local/bin/
COPY --from=docker /usr/local/libexec/docker/ /usr/local/libexec/docker/
VOLUME /var/lib/docker
ENV LANG=C.UTF-8 PATH=/ex/25-01:$PATH
CMD ["sleep", "infinity"]
