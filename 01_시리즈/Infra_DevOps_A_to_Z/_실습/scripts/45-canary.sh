# 45장: r2에 5%부터 조금씩. 나쁘면 멈추고 돌아가요. 지도가 꺼진 r2와 멀쩡한 r2 (트래픽은 Envoy Gateway가 무게로 나눠요)
. "$(dirname "$0")/../common.sh"; use_cluster lab; use_gateway; ns=canary-$$; new_ns $ns; . "$LAB/scripts/inside/door.sh"; image ride > /dev/null; "$LAB/cluster" load lab/ride-api:build-001
one() { cat <<EOF
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride-$1 }
spec:
  replicas: 1
  selector: { matchLabels: { app: ride-$1 } }
  template:
    metadata: { labels: { app: ride-$1 } }
    spec:
      containers:
        - name: ride
          image: lab/ride-api:build-001
          env: [ { name: RELEASE_ID, value: $1 }, { name: MAP_ENABLED, value: "$2" } ]
          readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
---
apiVersion: v1
kind: Service
metadata: { name: ride-$1 }
spec: { selector: { app: ride-$1 }, ports: [ { port: 80, targetPort: 8080 } ] }
---
EOF
}
{ one r1 true; one r2 false; part gateway; } | k apply -f - > /dev/null
k apply -f - > /dev/null <<'EOF'
#region route
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute
metadata: { name: ride }
spec:
  parentRefs: [ { name: door } ]
  hostnames: [ api.moduta.example ]
  rules:
    - backendRefs:
        - { name: ride-r1, port: 80, weight: 100 }
        - { name: ride-r2, port: 80, weight: 0 }     # 떠 있지만 아직 아무도 안 와요
#endregion route
EOF
for r in r1 r2; do k rollout status deploy/ride-$r --timeout=120s > /dev/null; done; until_ok 300 'at 80 | grep -q ^200'
D=$(node_ip):$(door_port $ns door 80)
head_ "r2의 설정에서 지도가 꺼져 있을 때"
{ printf 'r2에 보내는 몫\tr2의 실패/요청\tr1의 실패/요청\t판단\n'; $PY "$LAB/scripts/inside/canary.py" "$D" $ns; } | table
k set env deploy/ride-r2 MAP_ENABLED=true > /dev/null; k rollout status deploy/ride-r2 --timeout=120s > /dev/null; until_ok 100 "[ \$(kubectl get pod -l app=ride-r2 --no-headers | wc -l) = 1 ]"
head_ "설정을 고친 r2"
{ printf 'r2에 보내는 몫\tr2의 실패/요청\tr1의 실패/요청\t판단\n'; $PY "$LAB/scripts/inside/canary.py" "$D" $ns; } | table
