# 44장: Pod 4개를 새 버전으로 바꾸는 네 가지 방법. 몇 개까지 늘고, 몇 개까지 줄고, 요청은 어떻게 되나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=roll-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev python:3.12-alpine
cat > "$TMP/app.yaml" <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 4
#region strategy
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 25%             # 4개의 25% = 1개 더. 안 나누어떨어지면 올려요
      maxUnavailable: 25%       # 4개의 25% = 1개까지 빠져요. 안 나누어떨어지면 버려요
  minReadySeconds: 5            # 준비되고 5초는 버텨야 쓸 수 있는 것으로 세요
#endregion strategy
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      terminationGracePeriodSeconds: 30
      containers:
        - name: app
          image: lab/labapp:dev
          env: [ { name: SERVER_SHUTDOWN, value: graceful } ]
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
          lifecycle: { preStop: { sleep: { seconds: 5 } } }
EOF
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k create service clusterip ride --tcp=80:8080 > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; k cp "$LAB/scripts/inside/steady.py" client:/steady.py > /dev/null
gone() { [ "$(k get pod -l app=ride --no-headers 2>/dev/null | grep -c .)" = "$1" ]; }
try() { k delete deploy ride > /dev/null 2>&1; until_ok 200 "gone 0" > /dev/null
  $PY - "$2" "$3" > "$TMP/a.yaml" <<'EOF'
import os, re, sys
s = open(os.environ["TMP_APP"]).read(); a, b = sys.argv[1:]
print(s.replace("maxSurge: 25%", "maxSurge: " + a).replace("maxUnavailable: 25%", "maxUnavailable: " + b) if a != "-" else re.sub(r"type: RollingUpdate\n    rollingUpdate:\n.*\n.*\n", "type: Recreate\n", s))
EOF
  k apply -f "$TMP/a.yaml" > /dev/null; k rollout status deploy/ride --timeout=200s > /dev/null; sleep 2; rm -f "$TMP/stop"
  k exec client -- python /steady.py http://ride/who 40 70 > "$TMP/new" 2>&1 & local l=$!
  $PY "$LAB/scripts/inside/podwatch.py" app=ride "$TMP/stop" > "$TMP/pods" & local w=$!
  sleep 2; local t=$(date +%s); k rollout restart deploy/ride > /dev/null; k rollout status deploy/ride --timeout=200s > /dev/null; t=$(( $(date +%s) - t )); touch "$TMP/stop"; wait $l $w
  read -r top every low < "$TMP/pods"; printf '%s\t%s개\t%s개\t%s개\t%s초\t%s\n' "$1" $top $every $low $t "$(awk '$2 != 200 {b++} END {printf "%d/%d", b, NR}' "$TMP/new")"; }
export TMP_APP=$TMP/app.yaml
{ printf '더 띄울 / 빠질 수\t최대\t끝나는 중까지\t받는 수 최소\t걸린 시간\t요청 실패\n'
  try "1 / 0 (먼저 띄우고 뺌)" 1 0; try "25% / 25% (기본값)" 25% 25%; try "0 / 1 (먼저 빼고 띄움)" 0 1; try "Recreate (다 끄고 다시)" - -; } | table
