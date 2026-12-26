# 57장: 노드를 비우는 동안 이용자가 몇 번 실패하나. 여섯 가지 준비로 같은 노드를 비워 봐요
. "$(dirname "$0")/../common.sh"; use_cluster lab; image ride > /dev/null; "$LAB/cluster" load lab/ride-api:build-001 python:3.12-slim; W=if-lab-worker; undo "kubectl uncordon $W ${W}2"; k uncordon $W ${W}2 > /dev/null 2>&1; ns=drain-$$; new_ns $ns
k run client --image=python:3.12-slim --overrides='{"spec":{"nodeName":"if-lab-control-plane","tolerations":[{"operator":"Exists"}]}}' --command -- sleep 3600 > /dev/null; k wait pod/client --for=condition=Ready --timeout=90s > /dev/null
cat > "$TMP/ask.py" <<'EOF'
import http.client, sys, time, threading      # 0.1초마다 새로 이어 물어봐요
host, stop, bad = sys.argv[1], '/tmp/stop', []; import os
if os.path.exists(stop): os.remove(stop)
end = time.time() + float(sys.argv[2])
while time.time() < end and not os.path.exists(stop):
    t = time.time()
    try: c = http.client.HTTPConnection(host, timeout=1); c.request('GET', '/api/bikes/B17'); ok = c.getresponse().status == 200
    except Exception: ok = False
    if not ok: bad.append(t)
    time.sleep(0.1)
print(f'{bad[-1] - bad[0]:.0f}초' if bad else '없음')
EOF
k cp "$TMP/ask.py" client:/ask.py > /dev/null
app() { local name=$1 n=$2 pin=$3 path=${4:-/actuator/health/readiness}      # pin: 처음에 모두 이 노드에 켜요
  k cordon ${W}2 > /dev/null; [ "$pin" = both ] && k uncordon ${W}2 > /dev/null
  cat <<EOF | k apply -f - > /dev/null
apiVersion: apps/v1
kind: Deployment
metadata: { name: $name }
spec:
  replicas: $n
  selector: { matchLabels: { app: $name } }
  template:
    metadata: { labels: { app: $name } }
    spec:
      terminationGracePeriodSeconds: 20
      topologySpreadConstraints: [ { maxSkew: 1, topologyKey: kubernetes.io/hostname, whenUnsatisfiable: ScheduleAnyway, labelSelector: { matchLabels: { app: $name } } } ]
      containers:
        - name: app
          image: lab/ride-api:build-001
          env: [ { name: RELEASE_ID, value: r1 }, { name: MAP_ENABLED, value: "true" } ]
          lifecycle: { preStop: { sleep: { seconds: 5 } } }
          readinessProbe: { httpGet: { path: $path, port: 8080 }, initialDelaySeconds: 10, periodSeconds: 2, failureThreshold: 2 }      # 켜지는 데 10초 걸리는 보통의 앱처럼
          resources: { requests: { cpu: 100m, memory: 200Mi } }
---
apiVersion: v1
kind: Service
metadata: { name: $name }
spec: { selector: { app: $name }, ports: [ { port: 80, targetPort: 8080 } ] }
EOF
  if [ $path = /actuator/health/readiness ]; then k rollout status deploy/$name --timeout=120s > /dev/null; else sleep 3; fi; k uncordon ${W}2 > /dev/null 2>&1; }
pdb() { printf 'apiVersion: policy/v1\nkind: PodDisruptionBudget\nmetadata: { name: %s }\nspec: { %s, selector: { matchLabels: { app: %s } } }\n' $1 "$2" $1 | k apply -f - > /dev/null; sleep 2; }
empty() { local name=$1 label=$2 t0 t1; k exec client -- python /ask.py $name 90 > "$TMP/hit" & sleep 1; t0=$(date +%s)
  #region drain
  # 이 앱만, 25초 안에 못 비우면 포기해요
  if k drain $W --pod-selector=app=$name --timeout=25s > "$TMP/o" 2>&1
  then r="비워짐"; else r="멈춤"; fi
  #endregion drain
  t1=$(date +%s); [ $r = 비워짐 ] && [ "$3" != no ] && k rollout status deploy/$name --timeout=60s > /dev/null; sleep 2; k exec client -- touch /tmp/stop; wait; printf '%s\t%s\t%s초\t%s\n' "$label" "$r" $((t1 - t0)) "$([ "$3" = no ] && echo - || cat "$TMP/hit")"; k uncordon $W > /dev/null; k delete deploy,svc,pdb --all > /dev/null; until_ok 100 "[ \$(kubectl get pod -l app=$name --no-headers 2>/dev/null | wc -l) = 0 ]"; }
{ printf '준비\t노드 비우기\t걸린 시간\t이용자가 못 쓴 시간\n'
  app one 1 worker; empty one "하나"
  app two 2 worker; empty two "둘, 같은 노드"
  app twop 2 worker; pdb twop "maxUnavailable: 1"; empty twop "둘, 같은 노드 + PDB"
  app spread 2 both; pdb spread "maxUnavailable: 1"; empty spread "둘, 다른 노드 + PDB"
  app tight 2 both; pdb tight "minAvailable: 2"; empty tight "둘 + PDB \"둘은 있어야\""
  app sick 2 both /broken; pdb sick "maxUnavailable: 1"; empty sick "준비 못 된 앱 + PDB" no
  app sick2 2 both /broken; pdb sick2 "maxUnavailable: 1, unhealthyPodEvictionPolicy: AlwaysAllow"; empty sick2 "같은 앱 + 아픈 것은 빼도 됨" no; } | table
