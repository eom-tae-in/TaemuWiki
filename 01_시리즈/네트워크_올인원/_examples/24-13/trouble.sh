#!/bin/bash
# 신고마다의 고장. 답이 적혀 있어요: 먼저 풀어 본 뒤에 읽으세요(answer가 하나씩 보여 줘요)
in_() { local n=$1; shift; ip netns exec "$n" "$@"; }
cd /run/town
d=$1; [ "$d" = 아무거나 ] && d=$(shuf -n 1 -e 노트북만 모두멈춤 바로오류 안전경고 큰파일만 우리집만 가끔멈춤 늦은오류 새벽작업)
case $d in
노트북만) echo "신고: 제 노트북만 안 열려요. 같은 방의 휴대전화는 돼요."
    echo "nameserver 192.0.2.54" > /etc/netns/laptop/resolv.conf ;;
모두멈춤) echo "신고: 아무도 못 들어와요. 한참 기다리다 실패해요."
    in_ lb nft "add table inet guard; add chain inet guard in { type filter hook input priority 0; }; add rule inet guard in tcp dport 443 drop" ;;
바로오류) echo "신고: 바로 오류 화면이 떠요."
    kill $(in_ app ss -ltnpH 'sport = 8080' | grep -o 'pid=[0-9]*' | cut -d= -f2) ;;
안전경고) echo "신고: 어제까지 됐는데 오늘부터 모두 안전하지 않다고 나와요."
    openssl ecparam -name prime256v1 -genkey -noout -out api.key 2> /dev/null
    openssl req -new -key api.key -subj "/CN=api.example.com" -out old.csr 2> /dev/null; : > index.txt; echo 1000 > serial
    openssl ca -batch -config <(printf '%s\n' '[ca]' 'default_ca=c' '[c]' 'database=/run/town/index.txt' 'serial=/run/town/serial' 'new_certs_dir=/run/town' 'default_md=sha256' 'policy=p' '[p]' 'commonName=supplied') \
      -cert mid.crt -keyfile mid.key -startdate "$(date -u -d '-90 days' +%Y%m%d%H%M%SZ)" -enddate "$(date -u -d '-3 hours' +%Y%m%d%H%M%SZ)" \
      -extfile <(echo "subjectAltName=DNS:api.example.com") -in old.csr -out old.crt -notext 2> /dev/null
    cat old.crt mid.crt > chain.crt; in_ lb nginx -c /run/town/nginx.conf -s reload 2> /dev/null; sleep 0.5 ;;
큰파일만) echo "신고: 목록은 되는데 큰 파일만 안 받아져요."
    ip -n isp link set up0 mtu 1400; ip -n cloud link set edge0 mtu 1400
    in_ lb nft "add table inet guard; add chain inet guard in { type filter hook input priority 0; }; add rule inet guard in icmp type destination-unreachable drop" ;;
우리집만) echo "신고: 우리 집은 어떤 기기도 인터넷이 안 돼요. 옆집은 돼요."
    in_ router nft flush chain ip nat out ;;
가끔멈춤) echo "신고: 가끔 몇 초씩 멈췄다가 열려요."
    { cat /town/dns.conf; echo "host-record=api.example.com,198.51.100.21"; } > dns2.conf; kill $(ip netns pids dns); sleep 0.3
    in_ dns dnsmasq --conf-file=/run/town/dns2.conf --log-facility=/run/town/dns.log ;;
늦은오류) echo "신고: 열리는 데 한참 걸리다가 오류 화면이 떠요."
    kill -STOP $(in_ app ss -ltnpH 'sport = 8080' | grep -o 'pid=[0-9]*' | cut -d= -f2) ;;
새벽작업) echo "신고: 새벽 작업 뒤로 아무도 못 들어와요."
    sed 's/^host-record=api.*/host-record=api.example.com,198.51.100.21/' /town/dns.conf > dns2.conf; kill $(ip netns pids dns); sleep 0.3
    in_ dns dnsmasq --conf-file=/run/town/dns2.conf --log-facility=/run/town/dns.log ;;
esac
declare -A a=(
  [노트북만]="노트북의 resolv.conf가 없는 DNS 서버(192.0.2.54)를 가리켜요. on laptop cat /etc/resolv.conf"
  [모두멈춤]="로드밸런서의 방화벽이 443을 말없이 버려요. on lb nft list ruleset"
  [바로오류]="대여 서비스가 꺼져서 로드밸런서가 거절당해요. on app ss -ltn"
  [안전경고]="인증서가 세 시간 전에 끝났어요. openssl x509 -noout -dates"
  [큰파일만]="긴 선은 1400바이트까지인데, 그것을 알리는 ICMP를 로드밸런서가 버려요. on lb nft list ruleset"
  [우리집만]="공유기에서 주소를 바꾸는 규칙(masquerade)이 없어졌어요. on router nft list ruleset"
  [가끔멈춤]="DNS가 답하는 주소 둘 가운데 198.51.100.21에는 서버가 없어요. on laptop dig +short api.example.com"
  [늦은오류]="대여 서비스가 켜져 있지만 멈춰 있어요. 5초를 기다린 로드밸런서가 504를 줘요. on app ss -tn 의 Recv-Q(안 읽힌 요청)"
  [새벽작업]="DNS가 서버가 없는 옛 주소(198.51.100.21)를 알려 줘요. on laptop dig +short api.example.com"
)
echo "${a[$d]}" > answer
