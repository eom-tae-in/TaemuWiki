# 33장: 요청이 몰릴 때 HPA가 몇 초에 몇 개로 바꾸나 (F02, F04)
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_metrics; ns=hpa-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev python:3.12-alpine
k apply -f - > /dev/null <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      containers:
        - name: app
          image: lab/labapp:dev
          resources: { requests: { cpu: 250m, memory: 320Mi }, limits: { memory: 512Mi } }
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
---
#region hpa
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata: { name: ride }
spec:
  scaleTargetRef: { apiVersion: apps/v1, kind: Deployment, name: ride }
  minReplicas: 2
  maxReplicas: 6
  metrics:
    - type: Resource
      resource: { name: cpu, target: { type: Utilization, averageUtilization: 65 } }
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 60      # 1분 동안의 가장 큰 값을 따라요. 기본은 300초
#endregion hpa
EOF
k create service clusterip ride --tcp=80:8080 > /dev/null; k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k wait pod/client --for=condition=Ready > /dev/null; k cp scripts/inside/steady.py client:/steady.py > /dev/null
until_ok 400 "kubectl get hpa ride --no-headers | grep -qE '[0-9]+%/65%'"; until_ok 200 '[ "$(kubectl get deploy ride -o jsonpath={.status.readyReplicas})" = 2 ]'; sleep 15
look() { k get hpa ride -o json | $PY -c "
import json, sys; h = json.load(sys.stdin); s = h['status']; m = (s.get('currentMetrics') or [{}])[0].get('resource', {}).get('current', {}); print(m.get('averageUtilization', '-'), s.get('desiredReplicas', '-'), sep='%\t')"; }
row() { printf '%s초\t%s\t%s개\t%s\n' "$1" "$(look | sed 's/$/개/')" "$(k get deploy ride -o jsonpath='{.status.readyReplicas}')" "$2"; }
t0=$(date +%s); at() { sleep $(( t0 + $1 - $(date +%s) )) 2>/dev/null; }
{ printf '지난 시간\t평균 사용률\t원하는 수\t준비된 Pod\t\n'; row 0 "요청이 몰려요"
  k exec client -- python /steady.py "http://ride/burn?ms=50" 14 100 > "$TMP/calls" & sleep 0.1
  for t in 15 30 45 60 75 90; do at $t; row $t ""; done; at 102; row 102 "요청이 끊겨요"; for t in 130 160 190 220; do at $t; row $t ""; done; } | table
say; say "HPA가 남긴 말"; k get events --field-selector involvedObject.kind=HorizontalPodAutoscaler,reason=SuccessfulRescale -o jsonpath='{range .items[*]}{.message}{"\n"}{end}' | sed 's/^/  /'
