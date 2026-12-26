# 29장의 대본이 함께 쓰는 것: 네임스페이스에 앱을 켜고, 문의 상태와 밖에서 부른 결과를 읽어요
ride_up() { kubectl kustomize "$LAB08/deploy/overlays/lab" | sed "s/infra08-lab/$ns/; s/replicas: 2/replicas: ${1:-1}/" | k apply -f - > /dev/null; k rollout status deploy/ride-api --timeout=120s > /dev/null; }
part() { sed -n "/^#region $1\$/,/^#endregion $1\$/p" "$LAB/k8s/door.yaml"; }
door_up() { part gateway | k apply -f - > /dev/null; part route | k apply -f - > /dev/null; until_ok 300 'at 80 | grep -q 200'; }
cond() { k get "$1" "$2" -o json 2>/dev/null | $PY -c "
import json, sys
s = json.load(sys.stdin).get('status', {}); C = (s.get('parents') or [{}])[0].get('conditions', []) if '$1' == 'httproute' else s.get('conditions', [])
c = next((c for c in C if c['type'] == '$3'), None); print('아직 없음' if not c else c['status'] if c['status'] == 'True' else c['status'] + ' ' + c['reason'])"; }
at() { local p=$(door_port $ns door $1); [ -n "$p" ] || { echo "주소 없음"; return; }; c=$(curl --noproxy '*' -s -m 5 -o "$TMP/body" -w '%{http_code}' -H "Host: ${2:-api.moduta.example}" "http://$(node_ip):$p${3:-/api/bikes/B17}") || { echo "안 닿음"; return; }
  echo "$c $(head -c 60 "$TMP/body" | tr -d '\n')" | sed 's/ *$//'; }
two() { k apply -f - > /dev/null <<EOF
apiVersion: apps/v1
kind: Deployment
metadata: { name: $1 }
spec:
  replicas: ${3:-1}
  selector: { matchLabels: { app: $1 } }
  template:
    metadata: { labels: { app: $1 } }
    spec:
      containers:
        - name: app
          image: lab/labapp:dev
          env: [ { name: RELEASE_ID, value: $2 } ]
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
          lifecycle: { preStop: { sleep: { seconds: 3 } } }
---
apiVersion: v1
kind: Service
metadata: { name: $1 }
spec: { selector: { app: $1 }, ports: [ { port: 80, targetPort: 8080 } ] }
EOF
}      # two 이름 버전 [개수]: 준비 검사가 있는 앱 한 벌과 Service
