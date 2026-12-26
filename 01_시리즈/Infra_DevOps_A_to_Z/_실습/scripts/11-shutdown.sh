# 11장: 종료 신호를 받은 앱. 하던 요청, 새 요청, 종료 코드, 걸린 시간 (A06)
. "$(dirname "$0")/../common.sh"; J=$LAB/apps/labapp/target/labapp.jar; [ -s "$J" ] || (cd "$LAB/apps/labapp" && mvn -q -B -ntp clean package) || exit 1; cd "$TMP"
ms() { echo $(( $(date +%s%N) / 1000000 )); }
# 뒤에서 켠(&) 프로세스는 Ctrl+C(INT)를 무시하도록 물려받아요. 그것을 처음 상태로 돌려놓고 자바를 켜요
FRESH='import os, signal, sys; signal.signal(signal.SIGINT, signal.SIG_DFL); os.execvp(sys.argv[1], sys.argv[1:])'
#region one
one() {    # one 번호 신호 요청의길이ms 앱인자...
  local n=$1 sig=$2 long=$3 p a t; shift 3
  (unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; exec $PY -c "$FRESH" java -Xmx128m -jar "$J" --server.port=0 "$@") > $n.log 2>&1 & p=$!
  until a=$(grep -oE 'started on port [0-9]+' $n.log | grep -oE '[0-9]+$'); do sleep 0.1; done
  curl -s "localhost:$a/work?ms=10" > /dev/null
  curl -s -o $n.body -w '%{http_code} %{errormsg}' "localhost:$a/work?ms=$long" > $n.code & local c=$!
  sleep 0.5; t=$(ms); kill -$sig $p                                   # 요청을 처리하는 도중에 신호를 보내요
  sleep 0.5; curl -s -m 2 -o /dev/null -w '%{http_code} %{errormsg}' "localhost:$a/who" > $n.new
  wait $p; local code=$?; t=$(( $(ms) - t )); wait $c
  printf '%s\t%s\t%s\t%s\n' "$(cat $n.code | sed -E 's/^000 .*/끊김/; s/ $//')" "$(sed -E "s/^000 .*(refused|Could not connect|Couldn.t connect).*/연결 거절/; s/^000 .*/끊김/; s/ $//" $n.new)" "$code" "$(awk "BEGIN{printf \"%.1f\", $t/1000}")초" > $n.row
}
#endregion one
{ one a TERM 3000 & one b TERM 3000 --server.shutdown=immediate & one c TERM 6000 --spring.lifecycle.timeout-per-shutdown-phase=2s & one d KILL 3000 & one e INT 3000 & wait; } 2> /dev/null
{ printf '보낸 것\t하던 요청\t새 요청\t코드\t끝나기까지\n'
  for x in "a:TERM, 기다림, 3초짜리 요청" "b:TERM, 바로 끊음, 3초짜리 요청" "c:TERM, 2초만 기다림, 6초짜리 요청" "d:KILL, 3초짜리 요청" "e:INT(Ctrl+C), 3초짜리 요청"; do printf '%s\t%s\n' "${x#*:}" "$(cat ${x%%:*}.row)"; done; } | table
say; say "[기다린 앱의 로그]"; grep -oE '(Commencing graceful|Graceful shutdown complete).*' a.log | sed 's/^/  /'
say "[2초만 기다린 앱의 로그]"; grep -oE '(Commencing graceful|Graceful shutdown (complete|aborted)).*' c.log | sed 's/^/  /'
