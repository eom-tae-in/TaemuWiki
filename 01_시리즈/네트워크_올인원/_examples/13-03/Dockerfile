# TLS를 들여다보는 도구 모음: 새 OpenSSL과 tshark(글자판 Wireshark)
FROM ubuntu:26.04
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    openssl curl tshark tcpdump ca-certificates iproute2 socat \
 && rm -rf /var/lib/apt/lists/*
CMD ["sleep", "infinity"]
