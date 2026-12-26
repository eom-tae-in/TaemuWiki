# 리눅스 연습용: systemd가 첫 프로세스로 켜지는 우분투. 02~05장에서 써요
FROM ubuntu:24.04
RUN apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends \
      systemd systemd-sysv dbus iproute2 procps curl python3 openjdk-21-jre-headless \
      iptables conntrack iputils-ping bind9-dnsutils unbound openssl tcpdump > /dev/null \
 && systemctl mask systemd-networkd-wait-online.service systemd-logind.service getty.target console-getty.service > /dev/null 2>&1; \
    rm -rf /var/lib/apt/lists/*
STOPSIGNAL SIGRTMIN+3
CMD ["/sbin/init"]
