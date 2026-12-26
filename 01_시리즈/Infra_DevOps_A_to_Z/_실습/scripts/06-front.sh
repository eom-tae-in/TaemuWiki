# 06장: 앞문이 주소를 고르고 바꾸는 법, 머리글, 제한 시간의 뜻, 나눠 보내기
. "$(dirname "$0")/../common.sh"; . "$LAB/nginx-common.sh"; A=$(free_port); B=$(free_port); E=$(free_port); P=$(free_port); echo_app r1 $A; echo_app r2 $B
sed "s/@A@/$A/g; s/@B@/$B/g; s/@E@/$E/g; s/@P@/$P/; s/@temp@/$temp/; s,@H@,$LAB/nginx/headers.conf," "$LAB/nginx/front.conf" | edge
got() { curl -s "$@" | sed -E "s/127.0.0.1:$A/앱의주소/; s/127.0.0.1:$E/앞문의주소/"; }; U=http://127.0.0.1:$E
say "[어느 location이 받나]"; for p in /api/bikes/B17 /api/bikes /api/bikes/B17.png /img/B17.png /nowhere; do printf '%s\t%s\n' "$p" "$(curl -s http://127.0.0.1:$P$p)"; done | table
say; say "[proxy_pass 끝의 주소]"; for p in /a/bikes/B17 /b/bikes/B17 /c/bikes/B17; do printf '%s\t%s\n' "$p" "$(got $U$p | grep -o '받은 주소=[^ ]*')"; done | table
say; say "[앱이 보는 Host와 손님의 주소]"
printf '%s\t%s\n' "기본값 그대로" "$(got $U/raw/x | grep -o 'Host.*')" "머리글을 채워 넘김" "$(got -H 'Host: ride.example' $U/api/bikes/B17 | grep -o 'Host.*')" "손님이 거짓말을 함" "$(got -H 'X-Forwarded-For: 1.2.3.4' $U/api/bikes/B17 | grep -o 'XFF.*')" "앞문이 덮어씀" "$(got -H 'X-Forwarded-For: 1.2.3.4' $U/clean/x | grep -o 'XFF.*')" | table
say; say "[읽기 제한 시간 1초의 뜻]"
t() { local t0=$(date +%s%N) c; c=$(curl -s -o "$TMP/o" -w '%{http_code}' "$1"); echo "$c, $(( ($(date +%s%N) - t0) / 100000000 ))" | sed -E 's/([0-9]+)([0-9])$/\1.\2초/; s/, ([0-9])$/, 0.\1초/'; }
printf '%s\t%s\n' "2초 동안 아무 말이 없음" "$(t "$U/slow/x?wait=2000")" "0.6초마다 한 글자씩 다섯 번" "$(t "$U/slow/x?drip=5")" | table
say; say "[둘에게 나눠 보내기]"; ask() { for _ in $(seq "$1"); do curl -s $U/both/x | cut -d' ' -f1; done | sort | uniq -c | awk '{printf "%s %s번  ", $2, $1}'; echo; }
say "둘 다 멀쩡할 때 20번: $(ask 20)"; kill $PID_r2; sleep 0.5; say "r2를 끄고 20번:      $(ask 20)"; say "앞문의 오류 기록: $(grep -c 'Connection refused' "$TMP/error.log")건, 이용자가 본 오류: 0건"
