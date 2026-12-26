# 11장: Actuator를 어디까지 열었나. 값 가리기와 힙 덤프 (가짜 비밀값만 써요)
. "$(dirname "$0")/../common.sh"; J=$(jar); cd "$TMP"; FAKE=NOT-A-REAL-SECRET-7f3a
start() { local n=$1; shift; (unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; export DEMO_PASSWORD=$FAKE; exec java -Xmx128m -jar "$J" --server.port=0 "$@") > $n.log 2>&1 & eval "$n=$!"; undo "kill ${!n}"; }
port() { until grep -oE 'started on port [0-9]+' $1.log | sed -n "${2:-1}p" | grep -oE '[0-9]+$'; do sleep 0.1; done; }
start a; start b --management.endpoints.web.exposure.include='*'; start c --management.endpoints.web.exposure.include='*' --management.endpoint.heapdump.access=unrestricted
start d --management.server.port=0 --management.server.address=127.0.0.1
A=$(port a); B=$(port b); C=$(port c); D=$(port d); M=$(port d 2)
code() { curl -s -o /dev/null -w '%{http_code}' "localhost:$1$2"; }
{ printf '주소\t이 책의 설정\tinclude=*\t관리 포트를 따로: 업무 포트\t관리 포트\n'
  for u in /api/bikes/B17 /livez /readyz /actuator/health /actuator/prometheus /actuator/env /actuator/heapdump /actuator/loggers /actuator/shutdown; do printf '%s\t%s\t%s\t%s\t%s\n' $u $(code $A $u) $(code $B $u) $(code $D $u) $(code $M $u); done; } | table
say; say "[include=*일 때 env가 보여 주는 값]"; curl -s "localhost:$B/actuator/env/DEMO_PASSWORD" | $PY -c 'import json,sys; print("  DEMO_PASSWORD =", json.load(sys.stdin)["property"]["value"])'
#region dump
curl -s -o heap.hprof "localhost:$C/actuator/heapdump"
say; say "[heapdump를 연 앱에서 받은 파일]"; say "  크기 $(( $(stat -c %s heap.hprof) / 1048576 ))MB, 그 안에 비밀값이 그대로 $(grep -a -c "$FAKE" heap.hprof)줄에서 보여요"
#endregion dump
