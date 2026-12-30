# 00-04에서 만든 netlab:1에 라우팅 프로그램 FRR과 방화벽 도구 nftables(06-09에서 씀)를 더해요. 06-03부터 06-12까지 함께 써요.
FROM netlab:1
RUN apt-get update -qq \
 && apt-get install -y -qq --no-install-recommends frr frr-rpki-rtrlib nftables > /dev/null \
 && rm -rf /var/lib/apt/lists/*
# 쓸 데몬을 켜요. zebra와 staticd는 언제나 켜져요
RUN sed -i 's/^\(ospfd\|ripd\|bgpd\|bfdd\)=no/\1=yes/; s/^bgpd_options="/&-M rpki /' /etc/frr/daemons
