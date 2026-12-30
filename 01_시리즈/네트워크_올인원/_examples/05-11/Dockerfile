# DHCP 실습용: 실습 이미지에 DHCP 서버(dnsmasq)와 클라이언트(udhcpc)를 더해요
FROM netlab:1
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends dnsmasq-base udhcpc \
 && rm -rf /var/lib/apt/lists/*
