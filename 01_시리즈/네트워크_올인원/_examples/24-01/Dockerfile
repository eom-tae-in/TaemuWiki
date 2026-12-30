# PART 24에서 함께 쓰는 상자. 네트워크 명령을 모두 담고, 안에 작은 인터넷(town.sh)을 만들어요
FROM ubuntu:24.04
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    iproute2 iputils-ping iputils-tracepath iputils-arping traceroute mtr-tiny tcpdump tshark \
    dnsutils bind9-host dnsmasq-base curl wget openssl ca-certificates nginx-light \
    netcat-openbsd net-tools lsof iperf3 socat nftables iptables conntrack ethtool \
    python3 procps strace jq less \
 && rm -rf /var/lib/apt/lists/*
ENV LANG=C.UTF-8 PATH=/town:$PATH
CMD ["sleep", "infinity"]
