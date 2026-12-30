# IPv6만 있는 통신망을 만들 도구. tayga는 NAT64, named는 DNS64를 맡아요
FROM ubuntu:24.04
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    iproute2 iputils-ping curl tcpdump nftables tayga bind9 dnsutils python3 procps ethtool \
 && rm -rf /var/lib/apt/lists/*
ENV LANG=C.UTF-8 PYTHONDONTWRITEBYTECODE=1
CMD ["sleep", "infinity"]
