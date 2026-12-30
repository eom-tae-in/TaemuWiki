# 네트워크 실습용 이미지: 확인 도구만 모아 둔 Linux
FROM ubuntu:24.04
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    iproute2 iputils-ping iputils-tracepath traceroute mtr-tiny tcpdump \
    dnsutils curl openssl ca-certificates netcat-openbsd iperf3 socat lsof \
 && rm -rf /var/lib/apt/lists/*
CMD ["sleep", "infinity"]
