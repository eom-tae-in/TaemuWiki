# 00-04에서 만든 netlab:1에 주소 변환 도구를 더해요. 07-01부터 07-08까지 함께 써요.
#   nftables : 주소 변환과 방화벽 규칙을 넣는 도구
#   conntrack: 커널의 연결 추적 표를 보는 도구
FROM netlab:1
RUN apt-get update -qq \
 && apt-get install -y -qq --no-install-recommends nftables conntrack > /dev/null \
 && rm -rf /var/lib/apt/lists/*
