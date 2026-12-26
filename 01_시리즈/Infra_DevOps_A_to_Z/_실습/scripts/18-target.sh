# 18장: 대상 하나가 사라질 때 로드 밸런서가 언제 알아채나. 네 가지 방법으로 끄고 놓친 요청을 세요
. "$(dirname "$0")/../common.sh"; I=$(image labapp); docker pull -q haproxy:3.2-alpine > /dev/null
one() { local n=if-18$1-$$ p; docker network create $n > /dev/null; for h in a b; do docker run -d --name $n-$h --network $n --network-alias $h -e RELEASE_ID=$h $I > /dev/null; done
  docker run -d --name $n-lb --network $n -p 127.0.0.1::8080 -v "$LAB/infra/haproxy/lb.conf:/usr/local/etc/haproxy/haproxy.cfg:ro" haproxy:3.2-alpine > /dev/null; p=$(docker port $n-lb 8080 | cut -d: -f2)
  lb() { echo "$*" | docker exec -i $n-lb socat - /tmp/lb.sock; }
  until [ "$(lb show stat | grep -cE '^api,[ab],.*,UP,')" = 2 ]; do sleep 0.5; done
  $PY "$LAB/scripts/inside/steady.py" "http://127.0.0.1:$p/work?ms=300" 20 14 > "$TMP/$1.log" & local c=$!; sleep 3; date +%s.%N > "$TMP/$1.t"; "$1" $n; wait $c
  lb show stat | $PY -c "import csv,sys; r=next(x for x in csv.DictReader(sys.stdin) if x['# pxname']=='api' and x['svname']=='a'); print(r['check_status'].replace('* ',''), r['check_duration'] or '-')" > "$TMP/$1.chk"
  $PY - "$2" "$TMP/$1" > "$TMP/$1.row" <<'P'
import sys
name, f = sys.argv[1:]; t = float(open(f + '.t').read()); r = [l.split() for l in open(f + '.log')]
bad = [(float(a), c) for a, c, _ in r if c != '200']; codes = {}
for _, c in bad: codes[c] = codes.get(c, 0) + 1
print(name, f'{len(bad)} / {len(r)}', f'{max(a for a, _ in bad) - t:.1f}초' if bad else '-', ', '.join(f'{k} {v}번' for k, v in codes.items()) or '-', sep='\t')
P
}
#region ways
# 서버가 갑자기 꺼짐
killed()  { docker kill $1-a > /dev/null; }
# 앱만 얌전히 끔. 문지기에게는 안 알림
stopped() { docker stop -t 10 $1-a > /dev/null; }
# 명단에서 먼저 빼고 끔
drained() { lb set server api/a state drain > /dev/null; sleep 1; stopped $1; }
# 앱의 준비 검사를 내리고, 문지기가 알아챌 시간을 준 뒤 끔
unready() { docker exec $1-a curl -s -X POST "localhost:8080/ready?up=false"
            sleep 5; stopped $1; } > /dev/null
#endregion ways
for w in killed stopped drained unready; do undo "docker rm -fv if-18$w-$$-a if-18$w-$$-b if-18$w-$$-lb; docker network rm if-18$w-$$"; done
one killed "갑자기 꺼짐" & one stopped "앱만 얌전히 끔" & wait; one drained "목록에서 뺀 뒤 끔" & one unready "준비 검사를 내리고 5초 뒤 끔" & wait
{ printf '끄는 방법\t놓친 요청\t마지막 실패까지\t이용자가 받은 코드\n'; cat "$TMP"/{killed,stopped,drained,unready}.row
printf '\n상태 검사 설정\t알아채는 시간\t놓치는 요청\n'
for s in "30 2 기본값" "10 2 이 책의 설정" "5 2 가장 짧은 간격"; do set -- $s; printf '%s초마다, %s번 틀리면 (%s)\t%s초\t%s번\n' $1 $2 "${s#* * }" $(($1 * $2)) $(($1 * $2 * 50)); done; } | table
say; say "꺼진 대상에게 한 마지막 검사: $(cut -d' ' -f1 "$TMP/killed.chk") (L4TOUT은 연결을 기다리다 시간이 다 됐다는 뜻), $(cut -d' ' -f2 "$TMP/killed.chk")ms"
