# 28-07에서 더 쓰는 짧은 이름.  . _examples/28-01/lib.sh; . _examples/28-07/more.sh
site()   { docker exec net28 sh /ex/28-07/site.sh "$1"; }                                                  # site tls           가게를 HTTP(plain)나 HTTPS(tls)로 열어요
login()  { on office curl -sS -m 3 --cacert /run/pki/ca.crt -d 'user=mina&password=right-9' "$@"; }        # login https://api.example.com:443/login    뒤에 curl의 옵션을 더 붙일 수 있어요
cafe()   { docker exec -d net28 sh -c "timeout ${1:-3} ip netns exec inet tcpdump -l -nA -i people 'tcp port 443' > /tmp/cafe 2>/dev/null"; sleep 0.8; }   # cafe 3    카페의 공유기가 3초 동안 지나가는 것을 봐요
found()  { sleep 3; docker exec net28 sh -c "echo \"공유기에 보인 '$1': \$(grep -c '$1' /tmp/cafe)줄\""; }    # found right-9
middle() { docker exec net28 sh /ex/28-07/middle.sh "$1"; }                                                # middle self        카페의 공유기가 가운데에 서요 (self, other, off)
stolen() { docker exec net28 sh -c 'echo "가운데 사람이 받은 것: $(cat /run/middle.log | sort | uniq -c)"'; }
pretend() { docker exec -d net28 sh -c "timeout 3 ip netns exec redis tcpdump -l -nni eth0 'src host 10.0.10.87 and tcp dst port 6379 and tcp[13] = 2' > /tmp/redis 2>/dev/null"; sleep 0.8   # pretend    바깥에서 app인 척 redis를 두드려요
  on stranger ip addr replace 10.0.10.87/32 dev lo; on stranger python3 /ex/28-07/insider.py; sleep 2.5; docker exec net28 sh -c 'echo "redis에 닿은 패킷: $(grep -c IP /tmp/redis)개"'; }
honest() { on inet nft -f /ex/28-07/honest.nft; }                                                        # honest             통신사가 손님 대역이 아닌 출발지를 버려요
strict() { on fw sysctl -w net.ipv4.conf.wan.rp_filter=$1; }                                                # strict 1           회사 방화벽이 돌아가는 길을 확인해요 (0이면 안 해요)
pin()    { docker exec net28 sh -c 'printf "sha256//"; openssl x509 -in /run/pki/shop.crt -pubkey -noout | openssl pkey -pubin -outform der | openssl dgst -sha256 -binary | base64'; }   # pin   진짜 가게의 공개 키 지문
