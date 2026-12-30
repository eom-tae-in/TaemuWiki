#!/bin/sh
# 주소 하나를 이름, 연결, TLS, 답의 차례로 확인하고, 멈춘 곳과 다음에 볼 것을 말해 줘요. curl만 있으면 돼요(macOS, Linux).
#   sh check.sh https://api.example.com/bikes/123          내 것이거나 허락받은 주소에만 써요
#   sh check.sh https://api.example.com 3                  한 단계에 기다릴 시간(초). 기본은 5
[ $# -ge 1 ] || { sed -n '2,4p' "$0"; exit 2; }
url=$1 limit=${2:-5}
got=$(curl -s -o /dev/null --connect-timeout "$limit" -m $((limit * 2)) \
  -w '%{exitcode}|%{time_namelookup}|%{time_connect}|%{time_appconnect}|%{time_starttransfer}|%{time_total}|%{http_code}|%{remote_ip}|%{errormsg}' "$url")
echo "$got" | awk -F'|' -v url="$url" '
  function ms(v) { return v < 0.01 ? sprintf("%.1fms", v * 1000) : sprintf("%.0fms", v * 1000) }
  function ok(name, v, more) { printf "됨     %s  %s  %s\n", name, ms(v), more }
  function no(name, why, next1, next2) { printf "멈춤   %s  %s\n볼 것  %s\n", name, why, next1; if (next2) printf "       %s\n", next2; exit }
  { code = $1; dns = $2; tcp = $3; tls = $4; first = $5; all = $6; http = $7; ip = $8; why = $9
    split(url, u, "/"); host = u[3]; sub(/:.*/, "", host); secure = url ~ /^https:/
    if (code == 3 || code == 1) no("주소", why, "http:// 나 https:// 로 시작하는지, 글자가 틀리지 않았는지", "")
    if (code == 6 || (code == 28 && dns == 0)) no("이름", why, "dig +short " host, "다른 DNS 서버에도 물어보기: dig @1.1.1.1 " host "  (30-02, 30-03)")
    ok("이름", dns, ip)
    if (tcp == 0) {
      if (why ~ /refused|Could not connect|Couldn.t connect/ && why !~ /time|route/) no("연결", why, "그 기계까지는 갔어요. 서버에서 ss -ltnp 로 그 포트를 누가 여는지", "주소와 포트가 맞는지  (30-05)")
      if (why ~ /route/) no("연결", why, "ip route get 서버의_IP", "같은 망이면 ARP, 다른 망이면 길  (30-10)")
      no("연결", why, "dig +short " host " 의 답이 내가 아는 서버인지", "방화벽과 보안 그룹, 서버가 켜져 있는지  (30-06)") }
    ok("연결", tcp - dns, "")
    if (secure && tls == 0) no("TLS", why, "openssl s_client -connect " host ":443 -servername " host, "날짜, 이름, 중간 인증서  (30-21, 30-22)")
    if (secure) ok("TLS ", tls - tcp, "")
    if (first == 0 || code != 0) no("답  ", why, "요청은 갔어요. 서버가 이미 처리했을 수 있으니 바로 다시 보내지 않기", "서버의 기록과 느린 질의  (30-07, 30-08)")
    ok("답  ", first - (secure ? tls : tcp), http)
    if (http >= 500) printf "볼 것  %s\n", http == 502 ? "앞단은 멀쩡해요. 앱이 꺼졌는지, 답이 이상한지  (30-32)" : http == 503 ? "보낼 서버가 있는지, 상태 확인, 한도  (30-33)" : http == 504 ? "앱이 늦어요. 앱이 무엇을 기다리는지  (30-34)" : "앱의 기록에서 예외  (30-31)"
    else if (http >= 400) printf "볼 것  요청이 거절됐어요. 상태 코드의 장  (12-04)\n"
    else printf "끝     %s 전체\n", ms(all) }'
