# 실습 명령을 짧게 해 줘요. `. ./trip.sh`로 불러와요
on() { docker compose exec -T "$@"; }

# 실습용 인증서를 만들어요. 이미 있으면 그대로 둬요
certs() {
  mkdir -p certs
  [ -f certs/api.crt ] || docker run --rm -v "$PWD/certs:/c" netlab:1 openssl req -x509 -newkey ec \
    -pkeyopt ec_paramgen_curve:P-256 -nodes -days 30 -keyout /c/api.key -out /c/api.crt \
    -subj /CN=api.example.com -addext subjectAltName=DNS:api.example.com 2> /dev/null
}

# 노트북에서 자전거 123번을 물어요. 뒤에 주소를 더 적으면 같은 연결로 이어서 물어요
URL=https://api.example.com/bikes/123
F='\n상태 %{http_code}  새 연결 %{num_connects}  이름 %{time_namelookup}  TCP %{time_connect}  TLS %{time_appconnect}  첫 바이트 %{time_starttransfer}  전체 %{time_total}\n'
ask() { on pc curl -sS -m 5 --cacert /w/certs/api.crt --local-port 53124-53130 -w "$F" $URL "$@"; }

# 노트북, 공유기 바깥, nginx 안쪽에서 동시에 패킷을 잡아요. 끝나면 세 파일이 남아요
watch() {
  on pc ip neigh flush all
  docker compose exec -d pc   tcpdump -Uni eth0 -w /tmp/t.pcap arp or udp or tcp
  docker compose exec -d home tcpdump -Uni eth1 -w /tmp/t.pcap udp or tcp
  docker compose exec -d edge tcpdump -Uni eth1 -w /tmp/t.pcap tcp
  sleep 1; "$@"; sleep 1
  for n in pc home edge; do on $n pkill tcpdump; done
}

# 잡은 것을 짧게 보여 줘요. 사용: seen <pc|home|edge> [필터]
seen() {
  on "$1" tcpdump -Snner /tmp/t.pcap "$2" 2> /dev/null | sed -E 's/^[0-9]+:[0-9]+:([0-9.]+) /\1 /
    s/00:00:5e:00:/…/g; s/ff:ff:ff:ff:ff:ff/모두에게/; s/, ethertype[^:]*, length [0-9]+//; s/, win [0-9]+.*, length/, length/; s/, length 28$//; s/: HTTP.*//'
}
