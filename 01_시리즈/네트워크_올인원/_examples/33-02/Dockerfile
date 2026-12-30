# 33-02의 상자. eBPF 프로그램을 만들고(clang) 커널에 넣고(bpftool) 들여다보는(bpftrace) 도구예요
FROM ubuntu:24.04
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends clang llvm libbpf-dev linux-libc-dev linux-tools-generic bpftrace \
      iproute2 iputils-ping tcpdump iperf3 python3 procps nftables ethtool curl socat \
 && ln -sf "$(ls /usr/lib/linux-tools-*/bpftool | head -1)" /usr/local/bin/bpftool && rm -rf /var/lib/apt/lists/*
CMD ["sleep", "infinity"]
