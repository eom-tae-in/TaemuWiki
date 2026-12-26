# 31장: Pod를 새것으로 바꾸는 동안 새 요청과 하던 요청이 어떻게 되나. 끝내는 방법 넷 (E06)
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=drain-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev python:3.12-alpine
cat > "$TMP/app.yaml" <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 3
  strategy: { rollingUpdate: { maxSurge: 1, maxUnavailable: 0 } }
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      terminationGracePeriodSeconds: 30
      containers:
        - name: app
          image: lab/labapp:dev
          env: [ { name: SERVER_SHUTDOWN, value: HOW }, { name: DRAIN, value: 20s } ]
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
EOF
cat > "$TMP/pause.yaml" <<'EOF'
#region pause
          lifecycle:
            preStop: { sleep: { seconds: 5 } }     # 명단이 퍼질 때까지 앱을 그냥 둬요
#endregion pause
EOF
cat "$LAB/scripts/inside/steady.py" > "$TMP/steady.py"
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k create service clusterip ride --tcp=80:8080 > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; k cp "$TMP/steady.py" client:/steady.py > /dev/null
gone() { [ "$(k get pod -l app=ride --no-headers 2>/dev/null | grep -c .)" = "$1" ]; }
try() { local name=$1 how=$2 pause=$3 grace=$4
  k delete deploy ride > /dev/null 2>&1; until_ok 200 "gone 0" > /dev/null; sed "s/HOW/$how/; s/Seconds: 30/Seconds: $grace/" "$TMP/app.yaml" > "$TMP/a.yaml"; [ "$pause" = yes ] && cat "$TMP/pause.yaml" >> "$TMP/a.yaml"
  k apply -f "$TMP/a.yaml" > /dev/null; k rollout status deploy/ride --timeout=120s > /dev/null; sleep 2
  k exec client -- python /steady.py http://ride/who 80 45 > "$TMP/new" 2>&1 &              # 짧은 새 요청: 1초에 80번
  k exec client -- python /steady.py "http://ride/work?ms=12000" 2 38 30 > "$TMP/long" 2>&1 &   # 12초 걸리는 요청: 1초에 2번
  sleep 4; k rollout restart deploy/ride > /dev/null; wait
  bad() { awk '$2 != 200 {b++} END {printf "%d/%d", b, NR}' "$1"; }; printf '%s\t%s\t%s\n' "$name" "$(bad "$TMP/new")" "$(bad "$TMP/long")"; }
{ printf '끝내는 방법\t짧은 요청의 실패\t12초짜리 요청의 실패\n'
  try "바로 끝내기" immediate no 30
  try "하던 일은 마치기 (graceful)" graceful no 30
  try "5초 있다가 마치기 (preStop + graceful)" graceful yes 30
  try "같은 방법, 유예 시간만 7초" graceful yes 7
} | table
