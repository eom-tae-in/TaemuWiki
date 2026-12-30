# CDN 실습에서 쓰는 짧은 이름들.  cd _examples/16-07 && . ./lib.sh && up
DC="docker compose"; CITY="seoul tokyo mumbai paris oregon sydney"
up() { [ -f ../14-01/certs/web.crt ] || (cd ../14-01 && . ./lib.sh && certs); $DC up -d 2>&1 | grep -i error
  until $DC exec -T near bash -c 'echo delay 100 | socat - TCP:172.28.74.2:7777' 2>/dev/null; do sleep 0.5; done     # 가는 데 100ms, 오는 데 100ms
  until near -f -o /dev/null https://origin.example.com/__log?clear; do sleep 0.5; done; }
near() { $DC exec -T near curl -s --cacert /certs/root.crt --resolve origin.example.com:443:10.99.0.80 "$@"; }        # 손님의 자리에서 불러요
# at 도시 /주소 [curl 옵션]   그 도시의 손님이 www.example.com을 불러요. DNS가 도시마다 다른 주소를 알려 준 셈이에요
at() { local n=11 c; for c in $CITY; do [ $c = $1 ] && break; n=$((n + 1)); done; local u=$2; shift 2
  near --resolve www.example.com:443:127.0.0.$n -D - "https://www.example.com$u" "$@" | tr -d '\r' | awk '/^(x-cache|X-Cache)/ {c = $2 " " $3} /^HTTP/ {s = $2} /^v[0-9]/ {b = $0} END {print c "  " s "  " b}'; }
all() { for c in $CITY; do at $c "$@"; done; }                                     # 여섯 도시에서 한 번씩
O=https://origin.example.com
now() { near "$O/__set?$1"; }; made() { near "$O/__log?clear"; }                   # 원본의 내용 바꾸기, 원본까지 온 요청
# laps 주소 [옵션]   연결, 보안 연결, 첫 바이트까지 걸린 시간
laps() { near --resolve www.example.com:443:127.0.0.11 -o /dev/null -w 'TCP %{time_connect}  TLS %{time_appconnect}  첫 바이트 %{time_starttransfer}초\n' "$@"; }
