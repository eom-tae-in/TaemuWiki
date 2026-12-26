# 31장: 느린 시작, 준비 실패, 생존 실패를 따로 일으켜요. 다시 켜지나, 명단에서 빠지나, 요청은 어떻게 되나 (E05)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=probe-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev
cat > "$TMP/app.yaml" <<'EOF'
#region three
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 2
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      containers:
        - name: app
          image: lab/labapp:dev
          ports: [ { name: http, containerPort: 8080 } ]
          startupProbe:                    # 다 켜졌나. 끝날 때까지 아래 둘은 쉬어요
            httpGet: { path: /livez, port: http }
            periodSeconds: 2
            failureThreshold: 30
          readinessProbe:                  # 지금 새 요청을 받아도 되나
            httpGet: { path: /readyz, port: http }
            periodSeconds: 2
            failureThreshold: 2
          livenessProbe:                   # 다시 켜야 낫는 고장인가
            httpGet: { path: /livez, port: http }
            periodSeconds: 5
            failureThreshold: 3
#endregion three
EOF
k apply -f "$TMP/app.yaml" > /dev/null; k expose deploy ride --port=80 --target-port=http > /dev/null; k run client --image=busybox:1.37 -- sleep 3600 > /dev/null; k rollout status deploy/ride --timeout=120s > /dev/null; k wait pod/client --for=condition=Ready > /dev/null
ends() { k get endpointslice -l kubernetes.io/service-name=ride -o json | $PY -c "
import json, sys; E = [e for s in json.load(sys.stdin)['items'] for e in s.get('endpoints') or []]; print(sum(e['conditions'].get('ready', False) for e in E))"; }
restarts() { k get pod "$1" -o jsonpath='{.status.containerStatuses[0].restartCount}' 2>/dev/null; }
cat > "$TMP/calls.sh" <<'P'
ok=0; bad=0; end=$(( $(date +%s) + $1 )); while [ $(date +%s) -lt $end ]; do wget -qO- -T 2 http://ride/who > /dev/null 2>&1 && ok=$((ok+1)) || bad=$((bad+1)); done; echo "$bad/$((ok+bad))"
P
k cp "$TMP/calls.sh" client:/calls.sh > /dev/null
calls() { k exec client -- sh /calls.sh "$1" > "$TMP/calls"; }
watch_() { local min=9 e; calls "$1" & local c=$!; while kill -0 $c 2>/dev/null; do e=$(ends); [ "$e" -lt "$min" ] && min=$e; sleep 0.2; done; echo "$min" > "$TMP/min"; }   # 부르는 동안 명단이 가장 적었을 때
post() { k exec client -- wget -qO- --post-data= "http://$(k get pod "$1" -o jsonpath='{.status.podIP}'):8080$2" > /dev/null; }
pick() { until_ok 100 '[ "$(ends)" = 2 ] && [ "$(k get pod -l app=ride --no-headers | grep -c .)" = 2 ]'; k get pod -l app=ride -o name | head -1 | cut -d/ -f2; }
{ printf '일으킨 일\t다시 켜짐\t명단에\t실패한 요청\t그다음\n'
  k scale deploy ride --replicas=1 > /dev/null; sleep 3; k set env deploy/ride START_DELAY=20s > /dev/null; sleep 2; new=$(k get pod -l app=ride --sort-by=.metadata.creationTimestamp -o name | tail -1 | cut -d/ -f2); watch_ 12
  printf '켜지는 데 20초 (새 Pod)\t%s번\t%s개\t%s\t%s\n' "$(restarts "$new")" "$(cat "$TMP/min")" "$(cat "$TMP/calls")" "$(k rollout status deploy/ride --timeout=90s > /dev/null && echo '새것은 켜지면 넣어요')"
  k set env deploy/ride START_DELAY- > /dev/null; k scale deploy ride --replicas=2 > /dev/null; k rollout status deploy/ride --timeout=90s > /dev/null
  p=$(pick); post "$p" '/ready?up=false'; watch_ 20; r=$(restarts "$p"); post "$p" '/ready?up=true'; sleep 6; printf '준비 검사 실패\t%s번\t%s개\t%s\t%s\n' "$r" "$(cat "$TMP/min")" "$(cat "$TMP/calls")" "준비되면 넣어요 ($(ends)개)"
  p=$(pick); post "$p" /break; watch_ 35; printf '생존 검사 실패\t%s번\t%s개\t%s\t%s\n' "$(restarts "$p")" "$(cat "$TMP/min")" "$(cat "$TMP/calls")" "컨테이너만 다시 켜요 ($(ends)개)"
} | table
