# PART 28에서 함께 쓰는 상자. 방화벽, 웹 방화벽, 침입 탐지, VPN을 한 컨테이너 안의 작은 네트워크에서 시험해요
FROM ubuntu:24.04
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends \
    iproute2 iputils-ping iputils-arping traceroute tcpdump dnsutils nftables iptables conntrack \
    curl openssl ca-certificates netcat-openbsd iperf3 procps jq less python3 \
    nginx libnginx-mod-http-modsecurity modsecurity-crs suricata \
    openssh-server openssh-client wireguard-tools wireguard-go \
    strongswan strongswan-pki strongswan-swanctl charon-systemd libcharon-extra-plugins libstrongswan-extra-plugins \
    unbound unbound-anchor \
 && rm -rf /var/lib/apt/lists/* /etc/nginx/sites-enabled/default
ENV LANG=C.UTF-8 PYTHONDONTWRITEBYTECODE=1
CMD ["sleep", "infinity"]
