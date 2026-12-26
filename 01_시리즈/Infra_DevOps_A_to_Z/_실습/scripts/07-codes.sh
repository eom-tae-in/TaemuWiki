# 07장: 같은 코드라도 만든 곳이 달라요. 요청 번호로 손님, 앞문, 앱의 기록을 이어요 (B06)
. "$(dirname "$0")/../common.sh"; . "$LAB/nginx-common.sh"; A=$(free_port); D=$(free_port); G=$(free_port); E=$(free_port); echo_app r1 $A
$PY - $G > /dev/null 2>&1 <<'P' &
import socket, sys
s = socket.create_server(('127.0.0.1', int(sys.argv[1])))
while True: c, _ = s.accept(); c.recv(4096); c.close()
P
undo "kill $!"
sed "s/@A@/$A/g; s/@D@/$D/; s/@G@/$G/; s/@E@/$E/; s#@T@#$TMP#; s/@temp@/$temp/" "$LAB/nginx/codes.conf" | edge; U=http://127.0.0.1:$E
i=0; what=(); seen=()
one() { i=$((i+1)); what[$i]=$1; seen[$i]=$(curl -s -o /dev/null -w '%{http_code}' -H "X-Lab: $i" "${@:3}" "$U$2"); }
one "앞문에 없는 주소" /nope
one "앱에 없는 주소" /api/none
one "앱이 꺼짐" /down/x
one "앱이 답하기 전에 끊음" /hang/x
one "앱이 거절함" "/api/map?code=503"
curl -s -o /dev/null $U/few/x
one "앞문이 거절함(너무 잦음)" /few/x
one "앱이 2초 걸림" "/api/rent?wait=2000"
one "손님이 0.5초 만에 포기" "/api/ride?wait=900" --max-time 0.5
one "정상" /api/bikes/B17
sleep 1.6
{ printf '한 일\t손님\t앞문\tupstream\t앞문의 시간\t앱의 기록\n'
for n in $(seq $i); do read -r _ st us _ rt id <<< "$(grep "^$n " "$TMP/access.log")"; [ "${seen[$n]}" = 000 ] && c='없음' || c=${seen[$n]}
  printf '%s\t%s\t%s\t%s\t%.1f초\t%s\n' "${what[$n]}" "$c" "$st" "$us" "$rt" "$(awk -v id="$id" '$2 == id {print $4 ", " $5 ", " $6; f = 1} END {if (!f) print "없음"}' "$TMP/r1.log")"; done; } > "$TMP/t"
echo "[같은 요청 번호로 세 곳의 기록을 이었어요]"; table < "$TMP/t"
echo; echo "[앞문의 오류 기록에서 까닭만]"; grep -oE '(connect\(\) failed \([0-9]+: [A-Za-z ]+\)|upstream (prematurely|timed out)[^,]*|limiting requests, excess: [0-9.]+)[^,]*' "$TMP/error.log" | sed 's/^/  /'
echo; echo "[요청 하나를 번호로 따라가기]"; n=7; id=$(awk -v n=$n '$1 == n {print $6}' "$TMP/access.log"); echo "앞문  $(sed "s/$A/앱/" <<< "$(grep "$id" "$TMP/access.log")")"; echo "앱    $(grep "$id" "$TMP/r1.log")"
