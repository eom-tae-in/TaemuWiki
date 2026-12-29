#!/bin/bash
# 컨테이너 두 개(client, api)를 띄워 요청 한 건을 여러 층에서 관찰해요.
# 사용법: bash lab.sh  (작은 조각을 바로 보내려면 NODELAY=1 bash lab.sh). 끝나면 만든 컨테이너와 네트워크를 모두 지워요.
set -u
cd "$(dirname "$0")"
W=$(mktemp -d); trap 'docker rm -f cs06-api cs06-client >/dev/null 2>&1; docker network rm cs06 >/dev/null 2>&1; rm -rf "$W"' EXIT
docker network create --subnet 172.28.106.0/24 cs06 >/dev/null
chmod 777 "$W"
docker run --rm -v "$W":/w eclipse-temurin:25-jdk sh -c '
  keytool -genkeypair -alias api -keyalg EC -groupname secp256r1 -dname CN=api.lab -ext san=dns:api.lab -validity 2 \
          -storetype PKCS12 -keystore /w/api.p12 -storepass changeit 2>/dev/null
  keytool -exportcert -rfc -alias api -keystore /w/api.p12 -storepass changeit > /w/api.pem 2>/dev/null; chmod 644 /w/*'
docker run -d --name cs06-api --network cs06 --network-alias api.lab --ip 172.28.106.10 -e LC_ALL=C.UTF-8 \
  -v "$PWD":/lab:ro -v "$W":/w:ro eclipse-temurin:25-jdk java ${NODELAY:+-Dsun.net.httpserver.nodelay=true} /lab/ApiServer.java /w/api.p12 >/dev/null
docker run -d --name cs06-client --network cs06 --ip 172.28.106.20 --cap-add NET_ADMIN -v "$W":/w nicolaka/netshoot sleep 600 >/dev/null
until docker logs cs06-api 2>&1 | grep -q 준비됨; do sleep 0.3; done
c() { docker exec cs06-client "$@"; }
api() { docker logs --since "$1" cs06-api 2>&1; }

c sh -c 'for i in $(seq 30); do curl -s -o /dev/null --cacert /w/api.pem https://api.lab:8443/stations/S01; done'   # JVM 워밍업

echo "[1] 이름을 주소로 (DNS)"
c dig +noall +answer api.lab
echo; echo "[2] 어디로 보낼까 (라우팅)와 옆 컴퓨터의 하드웨어 주소 (ARP)"
c ip route
c ping -c1 -W1 api.lab >/dev/null; c ip neigh | grep 172.28.106.10

echo; echo "[3] HTTPS 요청의 단계별 시간. 같은 연결로 두 번"
FMT='  이름찾기 %{time_namelookup}  연결 %{time_connect}  TLS %{time_appconnect}  첫 바이트 %{time_starttransfer}  끝 %{time_total}  새 연결 %{num_connects}개\n'
c curl -s -o /dev/null -w "$FMT" --cacert /w/api.pem https://api.lab:8443/stations/S01 https://api.lab:8443/stations/S01 -o /dev/null
echo "  합의한 것: $(c sh -c 'openssl s_client -brief -connect api.lab:8443 -servername api.lab -verify_hostname api.lab -CAfile /w/api.pem </dev/null 2>&1' | grep -E 'Protocol|Ciphersuite|Verification' | paste -sd, | sed 's/,/, /g')"
echo "  인증서를 믿지 않으면: $(c curl -sS https://api.lab:8443/stations/S01 2>&1 | head -1)"

echo; echo "[4] 패킷으로 보기. HTTP 요청 한 건 (S 연결, P 데이터, F 종료, . 수신 확인)"
docker exec -d cs06-client sh -c 'tcpdump -i eth0 -nn -t -S -l tcp port 8080 > /w/dump.txt 2>/dev/null'
sleep 1.2
c curl -s -o /dev/null -X POST -H 'Idempotency-Key: k0' -d '{"bike_id":"B18"}' http://api.lab:8080/v1/tenants/A/rental-approvals
sleep 1.2; c pkill tcpdump; sleep 0.3
python3 - "$W/dump.txt" <<'P'
import re, sys
base = {}
for line in open(sys.argv[1]):
    m = re.match(r"IP (\S+)\.(\d+) > (\S+)\.(\d+): Flags \[(\S+?)\](.*?)length (\d+)", line)
    if not m: continue
    src, sp, dst, dp, fl, rest, n = m.groups()
    who = "client → api" if dp == "8080" else "api → client"
    s = re.search(r"seq (\d+)(?::(\d+))?", rest); a = re.search(r"ack (\d+)", rest)
    me, you = (sp, dp), (dp, sp)
    if "S" in fl: base[sp] = int(s.group(1))
    seq = f"seq {int(s.group(1)) - base[sp]}" if s else ""
    ack = f"ack {int(a.group(1)) - base[dp]}" if a and dp in base else ""
    print(f"  {who}  [{fl:<2}]  {seq:<8} {ack:<8} 데이터 {n}바이트")
P

echo; echo "[5] T2. 커밋 뒤에 응답이 사라짐"
T=$(date -u +%Y-%m-%dT%H:%M:%S.%NZ)
echo "  1번째: $(c curl -sS -X POST -H 'Idempotency-Key: k1' -H 'X-Lab: lost' -d '{"bike_id":"B17"}' -w '상태코드 %{http_code}' http://api.lab:8080/v1/tenants/A/rental-approvals 2>&1 | tr '\n' ' ')"
echo "  2번째: $(c curl -sS -X POST -H 'Idempotency-Key: k1' -H 'X-Lab: lost' -d '{"bike_id":"B17"}' -w ' 상태코드 %{http_code}' http://api.lab:8080/v1/tenants/A/rental-approvals 2>&1)"
api "$T" | sed 's/^/  /'

echo; echo "[6] 바뀌지 않았으면 본문을 안 보냄 (조건부 요청)"
c curl -s -o /dev/null -w '  처음        상태 %{http_code}, 본문 %{size_download}바이트\n' http://api.lab:8080/stations/S01
c curl -s -o /dev/null -w '  버전표 제시 상태 %{http_code}, 본문 %{size_download}바이트\n' -H 'If-None-Match: "v7"' http://api.lab:8080/stations/S01

echo; echo "[7] 연결을 닫은 뒤 남는 상태"
c ss -tan state time-wait | tail -n +2 | awk '{print "  TIME-WAIT  " $3 " → " $4}' | sed -E 's/:[0-9]{5}/:<임시 포트>/' | sort | uniq -c
