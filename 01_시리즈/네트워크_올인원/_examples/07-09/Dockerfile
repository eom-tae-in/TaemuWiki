# 07-02의 이미지에 IPv6 접두사 변환(NPTv6) 규칙을 넣는 도구를 더해요
#   iptables: ip6tables 명령과 SNPT, DNPT 규칙
#   ethtool : 체크섬을 랜카드 대신 커널이 계산하게 해서, 캡처에서 진짜 값을 봐요
FROM netlab-nat:1
RUN apt-get update -qq \
 && apt-get install -y -qq --no-install-recommends iptables ethtool > /dev/null \
 && rm -rf /var/lib/apt/lists/*
