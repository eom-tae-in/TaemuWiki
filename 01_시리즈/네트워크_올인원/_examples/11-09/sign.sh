#!/bin/sh
# 구역 네 개를 만들어요. 서명된 것, 서명 뒤에 내용을 바꾼 것, 서명이 끝난 것, 서명이 없는 것
mkdir -p made && rm -f made/*
docker run --rm -v "$PWD:/w" -w /w/made --entrypoint sh internetsystemsconsortium/bind9:9.20 -c '
  for z in good forged expired plain; do
    printf "\$TTL 300\n@ IN SOA ns admin 1 3600 900 604800 60\n@ IN NS ns\nns IN A 172.28.63.10\nwww IN A 198.51.100.10\n" > $z.test
  done
  printf "@ IN TXT \"%s\"\n" "$(printf "a%.0s" $(seq 250))" >> good.test
  for z in good forged expired; do
    dnssec-keygen -q -a ECDSAP256SHA256 -f KSK $z.test > ksk     # 열쇠를 서명하는 열쇠
    dnssec-keygen -q -a ECDSAP256SHA256 $z.test > zsk            # 레코드를 서명하는 열쇠
    when=""      # expired만 12월 1일에 끝난 서명으로 만들어요. -P: 끝난 서명이어도 만들기
    [ $z = expired ] && when="-P -s 20261101000000 -e 20261201000000"
    dnssec-signzone -q -S -K . $when -o $z.test $z.test > /dev/null 2>&1
    # 리졸버에게 "이 열쇠를 믿어요"라고 알려 줄 줄
    awk -v z=$z.test "/IN DNSKEY 257/ { k=\"\"; for (i = 7; i <= NF; i++) k = k \$i;
      print \"    \" z \". static-key 257 3 13 \\\"\" k \"\\\";\" }" "$(cat ksk).key" >> anchors
  done
  # 서명한 뒤에 주소만 바꿔요. 중간에서 답을 바꿔치기한 것과 같은 상태예요
  sed -i "s/198.51.100.10/203.0.113.66/" forged.test.signed
  { echo "trust-anchors {"; cat anchors; echo "};"; } > anchors.conf
  rm -f ksk zsk anchors dsset-*; chmod -R a+r .'
ls made/*.signed made/anchors.conf
