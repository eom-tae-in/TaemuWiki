# PART 22의 상자. 17-01의 상자(JDK 25, curl, tcpdump)에 방화벽 도구 nft를 더해요
FROM netlab-c:1
RUN apt-get update && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends nftables iputils-ping && rm -rf /var/lib/apt/lists/*
